package com.mk.music.player

import android.content.ComponentName
import android.content.Context
import android.media.audiofx.Equalizer
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.mk.music.data.model.EqPreset
import com.mk.music.data.model.LyricLine
import com.mk.music.data.model.PlayMode
import com.mk.music.data.model.SavedPlaybackSession
import com.mk.music.data.model.Track
import com.mk.music.data.plugin.UrlResolveResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playMode: PlayMode = PlayMode.LOOP_ALL,
    val lyrics: List<LyricLine> = emptyList(),
    val activeLyricIndex: Int = -1,
    val sleepTimerRemainingSec: Int = 0,
    val eqPreset: EqPreset = EqPreset.PURE,
    val ambientPrimary: Color = Color(0xFF7B93B0),
    val ambientSecondary: Color = Color(0xFF4F5D75),
    val statusMessage: String? = null
)

/**
 * High-reliability Media3 playback bridge with background screen-off protection:
 * 1. Pre-resolves the next song 2s after current song starts AND directly appends its MediaItem
 *    into the Foreground PlaybackService's ExoPlayer queue -> gapless, zero-wait auto-next even
 *    when the phone screen has been locked/off for minutes!
 * 2. Acquires short-lived CPU Partial WakeLock + Wi-Fi Lock during background URL resolution so
 *    Android Doze / OEM battery savers never freeze QuickJS or OkHttp sockets mid-transition.
 * 3. Supports full queue workflow: replaceQueueAndPlay (一键添加), addToQueueAndPlay (单点播放),
 *    and enqueueWithoutPlaying (加号排队不打断当前播放).
 */
class PlayerController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var equalizer: Equalizer? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    var onRequestResolveUrl: (suspend (Track) -> UrlResolveResult)? = null
    var onTrackChangedForLyrics: (suspend (Track) -> List<LyricLine>)? = null
    var onTrackStarted: ((Track) -> Unit)? = null
    var onSessionChanged: (() -> Unit)? = null

    private val resolvedUrlCache = ConcurrentHashMap<String, Pair<String, Long>>()
    private val urlCacheTtlMs = 3 * 60_000L
    private var prefetchJob: Job? = null
    private var resolveJob: Job? = null
    @Volatile private var isSwitchingTrack = false
    @Volatile private var isAppInForeground = true
    private var pendingResumePositionMs: Long = 0L
    private var errorRetryTrackId: String? = null
    private var consecutiveResolveFailures = 0
    private var plannedShuffleNextIndex: Int? = null
    private var bufferingSinceMs: Long = 0L
    private var liveReconnectAttempts = 0

    private val powerManager: PowerManager? by lazy {
        context.applicationContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    private val wifiManager: WifiManager? by lazy {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }

    private fun cachedUrlFor(track: Track): String? {
        val hit = resolvedUrlCache[track.id] ?: return null
        return if (System.currentTimeMillis() - hit.second < urlCacheTtlMs) hit.first else {
            resolvedUrlCache.remove(track.id)
            null
        }
    }

    private suspend fun <T> withBackgroundResolveWakeLock(block: suspend () -> T): T {
        val wl = runCatching {
            powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MKMusic:UrlResolve")?.apply {
                setReferenceCounted(false)
                acquire(25_000L)
            }
        }.getOrNull()
        val wifiLock = runCatching {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiManager?.createWifiLock(mode, "MKMusic:WifiResolve")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()
        return try {
            block()
        } finally {
            runCatching { if (wl?.isHeld == true) wl.release() }
            runCatching { if (wifiLock?.isHeld == true) wifiLock.release() }
        }
    }

    fun connect() {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching {
                    val mc = future.get()
                    controller = mc
                    mc.addListener(playerListener)
                    applyPlayModeToPlayer(_state.value.playMode)
                    startProgressTicker()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                liveReconnectAttempts = 0
                consecutiveResolveFailures = 0
                bufferingSinceMs = 0L
                isSwitchingTrack = false
                ensureProgressTickerRunning()
            }
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    isBuffering = if (isPlaying) false else it.isBuffering
                )
            }
            if (!isPlaying) {
                onSessionChanged?.invoke()
                if (controller?.playbackState != Player.STATE_BUFFERING) {
                    stopProgressTicker()
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (isSwitchingTrack || mediaItem == null) return
            val newId = mediaItem.mediaId
            if (newId.isBlank() || newId == _state.value.currentTrack?.id) return

            val queue = _state.value.queue
            val newIdx = queue.indexOfFirst { it.id == newId }
            if (newIdx < 0) return
            val nextTrack = queue[newIdx]
            errorRetryTrackId = null

            // Trim finished previous item from ExoPlayer so internal index stays lean at 0
            controller?.let { mc ->
                runCatching {
                    while (mc.currentMediaItemIndex > 0 && mc.mediaItemCount > 1) {
                        mc.removeMediaItem(0)
                    }
                }
            }

            _state.update {
                it.copy(
                    currentIndex = newIdx,
                    currentTrack = nextTrack,
                    isBuffering = controller?.playbackState == Player.STATE_BUFFERING,
                    positionMs = 0L,
                    durationMs = controller?.duration?.takeIf { d -> d > 0 } ?: nextTrack.durationMs,
                    lyrics = emptyList(),
                    activeLyricIndex = -1,
                    statusMessage = null
                )
            }
            onTrackStarted?.invoke(nextTrack)
            onSessionChanged?.invoke()

            // Load lyrics & pre-attach the NEXT-next song seamlessly!
            scope.launch {
                val loadedLyrics = onTrackChangedForLyrics?.invoke(nextTrack).orEmpty()
                if (_state.value.currentTrack?.id == nextTrack.id) {
                    _state.update { it.copy(lyrics = loadedLyrics) }
                }
            }
            prefetchNext(newIdx)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                isSwitchingTrack = false
                bufferingSinceMs = 0L
            } else if (playbackState == Player.STATE_BUFFERING && bufferingSinceMs == 0L) {
                bufferingSinceMs = System.currentTimeMillis()
                ensureProgressTickerRunning()
            } else if (playbackState != Player.STATE_BUFFERING) {
                bufferingSinceMs = 0L
            }
            val mc = controller
            val stillResolving = isSwitchingTrack && (mc == null || mc.mediaItemCount == 0)
            val buffering = when (playbackState) {
                Player.STATE_BUFFERING -> true
                Player.STATE_READY -> false
                else -> stillResolving
            }
            val dur = mc?.duration?.takeIf { it > 0 } ?: _state.value.durationMs
            _state.update { it.copy(isBuffering = buffering, durationMs = dur) }
            if (playbackState == Player.STATE_ENDED) {
                val activeId = _state.value.currentTrack?.id
                if (isSwitchingTrack || mc == null || mc.mediaItemCount == 0 || mc.currentMediaItem?.mediaId != activeId) {
                    return
                }
                if (_state.value.currentTrack?.isLiveStream == true && liveReconnectAttempts < 3) {
                    liveReconnectAttempts++
                    scope.launch {
                        delay(1200L)
                        controller?.prepare()
                        controller?.play()
                    }
                    return
                }
                if (_state.value.playMode == PlayMode.LOOP_ONE) {
                    seekTo(0L)
                    controller?.play()
                } else {
                    // Fallback if next track wasn't pre-attached yet
                    skipNext(userInitiated = false)
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            bufferingSinceMs = 0L
            val track = _state.value.currentTrack
            if (track?.isLiveStream == true && liveReconnectAttempts < 3) {
                liveReconnectAttempts++
                scope.launch {
                    delay(1500L)
                    controller?.prepare()
                    controller?.play()
                }
                return
            }
            // Online track: signed CDN URL expired or mid-song TCP socket dropped -> re-resolve & resume at exact position!
            if (track != null && track.streamUri.isNullOrBlank() && errorRetryTrackId != track.id) {
                errorRetryTrackId = track.id
                resolvedUrlCache.remove(track.id)
                val idx = _state.value.currentIndex
                val resumeAt = (controller?.currentPosition ?: _state.value.positionMs).coerceAtLeast(0L)
                scope.launch {
                    delay(450L)
                    if (_state.value.currentTrack?.id == track.id) {
                        playIndexInternal(idx, startPositionMs = resumeAt, userInitiated = false)
                    }
                }
                return
            }
            consecutiveResolveFailures++
            val canSkip = _state.value.queue.size > 1 && consecutiveResolveFailures < minOf(_state.value.queue.size, 5)
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusMessage = if (canSkip) {
                        "《${track?.title ?: "当前歌曲"}》播放中断，自动跳到下一首"
                    } else {
                        "连续播放中断，请检查网络或音源"
                    }
                )
            }
            if (canSkip) {
                scope.launch {
                    delay(1100L)
                    if (_state.value.currentTrack?.id == track?.id) skipNext(userInitiated = false)
                }
            }
        }
    }

    /** Restores last saved queue, track, playMode & position on cold launch (paused, ready to resume). */
    fun restoreSession(session: SavedPlaybackSession) {
        if (session.queue.isEmpty() || _state.value.queue.isNotEmpty()) return
        val safeIdx = session.currentIndex.coerceIn(0, session.queue.lastIndex)
        val track = session.queue[safeIdx]
        val resumeMs = if (!track.isLiveStream) session.positionMs.coerceAtLeast(0L) else 0L
        pendingResumePositionMs = resumeMs
        _state.update {
            it.copy(
                queue = session.queue,
                currentIndex = safeIdx,
                currentTrack = track,
                isPlaying = false,
                isBuffering = false,
                positionMs = resumeMs,
                durationMs = track.durationMs.coerceAtLeast(resumeMs),
                playMode = session.playMode,
                lyrics = emptyList(),
                activeLyricIndex = -1
            )
        }
        applyPlayModeToPlayer(session.playMode)
        onTrackStarted?.invoke(track)
        scope.launch {
            val loadedLyrics = onTrackChangedForLyrics?.invoke(track).orEmpty()
            if (_state.value.currentTrack?.id == track.id) {
                val activeIdx = if (loadedLyrics.isNotEmpty()) {
                    loadedLyrics.indexOfLast { it.timeMs <= resumeMs }
                } else -1
                _state.update { it.copy(lyrics = loadedLyrics, activeLyricIndex = activeIdx) }
            }
        }
    }

    fun snapshotSession(): SavedPlaybackSession {
        val s = _state.value
        return SavedPlaybackSession(
            queue = s.queue.take(1000),
            currentIndex = s.currentIndex,
            positionMs = if (s.currentTrack?.isLiveStream == true) 0L else s.positionMs.coerceAtLeast(0L),
            playMode = s.playMode
        )
    }

    /** Replaces the entire play queue with [tracks] and starts playing from [startIndex] (一键添加). */
    fun replaceQueueAndPlay(tracks: List<Track>, startIndex: Int = 0) = playTrackList(tracks, startIndex)

    fun playTrackList(tracks: List<Track>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        _state.update {
            it.copy(
                queue = tracks,
                currentIndex = safeIdx,
                currentTrack = tracks[safeIdx],
                positionMs = 0L,
                durationMs = tracks[safeIdx].durationMs,
                lyrics = emptyList(),
                activeLyricIndex = -1
            )
        }
        playIndexInternal(safeIdx)
    }

    fun playSingleTrack(track: Track) = addToQueueAndPlay(track)

    /**
     * Single-tap on a song: keeps the existing queue, inserts the song right after the current song
     * (or jumps to it if already queued) and plays it immediately.
     */
    fun addToQueueAndPlay(track: Track) {
        val queue = _state.value.queue
        val existing = queue.indexOfFirst { it.id == track.id }
        if (existing >= 0) {
            playIndexInternal(existing)
            return
        }
        if (queue.isEmpty()) {
            playTrackList(listOf(track), 0)
            return
        }
        val insertAt = (_state.value.currentIndex + 1).coerceIn(0, queue.size)
        val updated = queue.toMutableList().apply { add(insertAt, track) }
        _state.update { it.copy(queue = updated) }
        playIndexInternal(insertAt)
    }

    /**
     * Tapping the `+` button beside a song: appends [track] to the end of the current play queue
     * WITHOUT interrupting current playback. Returns true if added, false if already in queue.
     */
    fun enqueueWithoutPlaying(track: Track): Boolean {
        val queue = _state.value.queue
        if (queue.any { it.id == track.id }) return false
        val updated = queue + track
        val wasEmpty = queue.isEmpty()
        _state.update {
            if (wasEmpty) {
                it.copy(queue = updated, currentIndex = 0, currentTrack = track, durationMs = track.durationMs)
            } else {
                it.copy(queue = updated)
            }
        }
        // If this song just became the immediate next song, pre-resolve & attach it!
        val curIdx = _state.value.currentIndex
        if (!wasEmpty && updated.size == curIdx + 2) {
            prefetchNext(curIdx)
        }
        onSessionChanged?.invoke()
        return true
    }

    /** Updates HD artwork URI for a track already in the queue / currently playing. */
    fun updateTrackArtwork(trackId: String, hdArtworkUri: String) {
        _state.update { s ->
            val updatedQueue = s.queue.map { if (it.id == trackId) it.copy(artworkUri = hdArtworkUri) else it }
            val updatedCur = if (s.currentTrack?.id == trackId) s.currentTrack.copy(artworkUri = hdArtworkUri) else s.currentTrack
            s.copy(queue = updatedQueue, currentTrack = updatedCur)
        }
    }

    private fun buildMediaItem(track: Track, url: String): MediaItem {
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(Uri.parse(url))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .setArtworkUri(track.artworkUri?.let(Uri::parse))
                    .build()
            )
            .build()
    }

    private fun playIndexInternal(
        index: Int,
        startPositionMs: Long = 0L,
        userInitiated: Boolean = true
    ) {
        val queue = _state.value.queue
        val track = queue.getOrNull(index) ?: return
        if (userInitiated) {
            consecutiveResolveFailures = 0
            errorRetryTrackId = null
        } else if (errorRetryTrackId != null && errorRetryTrackId != track.id) {
            errorRetryTrackId = null
        }
        val resumeAt = if (!track.isLiveStream) startPositionMs.coerceAtLeast(0L) else 0L
        pendingResumePositionMs = 0L
        plannedShuffleNextIndex = null
        bufferingSinceMs = 0L

        isSwitchingTrack = true
        resolveJob?.cancel()
        prefetchJob?.cancel()
        // NEVER call clearMediaItems() before resolving — dropping to 0 items while paused causes
        // Android/ColorOS to demote PlaybackService out of foreground and throttle background network!
        if (userInitiated) {
            controller?.pause()
        }

        _state.update {
            it.copy(
                currentIndex = index,
                currentTrack = track,
                isPlaying = false,
                isBuffering = true,
                positionMs = resumeAt,
                durationMs = track.durationMs.coerceAtLeast(resumeAt),
                lyrics = emptyList(),
                activeLyricIndex = -1,
                statusMessage = null
            )
        }
        onTrackStarted?.invoke(track)
        onSessionChanged?.invoke()

        resolveJob = scope.launch {
            val resolved: UrlResolveResult = when {
                !track.streamUri.isNullOrBlank() -> UrlResolveResult(url = track.streamUri)
                cachedUrlFor(track) != null -> UrlResolveResult(url = cachedUrlFor(track))
                else -> withBackgroundResolveWakeLock {
                    val resolver = onRequestResolveUrl
                    var res = resolver?.invoke(track) ?: UrlResolveResult(errorDetail = "未启用在线音源插件")
                    if (res.url.isNullOrBlank() && resolver != null && _state.value.currentTrack?.id == track.id) {
                        delay(700L)
                        res = resolver.invoke(track)
                    }
                    res
                }
            }

            if (_state.value.currentTrack?.id != track.id) return@launch

            if (resolved.url.isNullOrBlank()) {
                isSwitchingTrack = false
                consecutiveResolveFailures++
                val latestQueue = _state.value.queue
                val canAutoSkip = latestQueue.size > 1 && consecutiveResolveFailures < minOf(latestQueue.size, 5)
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        positionMs = 0L,
                        statusMessage = when {
                            canAutoSkip -> "《${track.title}》解析失败，自动跳到下一首"
                            consecutiveResolveFailures >= 5 -> "连续多首解析失败，请检查网络或音源"
                            else -> resolved.errorDetail ?: "未能解析播放地址，请检查音源是否可用"
                        }
                    )
                }
                if (canAutoSkip) {
                    delay(1000L)
                    if (_state.value.currentTrack?.id == track.id) {
                        skipNext(userInitiated = false)
                    }
                }
                return@launch
            }
            if (track.streamUri.isNullOrBlank()) {
                resolvedUrlCache[track.id] = resolved.url to System.currentTimeMillis()
            }

            val mediaItem = buildMediaItem(track, resolved.url)
            controller?.let { mc ->
                if (resumeAt > 0L) {
                    mc.setMediaItem(mediaItem, resumeAt)
                } else {
                    mc.setMediaItem(mediaItem)
                }
                mc.prepare()
                mc.play()
            }

            // Load lyrics asynchronously without blocking audio start
            launch {
                val loadedLyrics = onTrackChangedForLyrics?.invoke(track).orEmpty()
                if (_state.value.currentTrack?.id == track.id) {
                    _state.update { it.copy(lyrics = loadedLyrics) }
                }
            }

            // Schedule just-in-time prefetch ~28s before this song finishes (fresh signed URL + gapless next!)
            prefetchNext(index)
        }
    }

    /**
     * Just-In-Time Prefetch for BOTH Loop-All AND Shuffle modes:
     * Waits until ~28 seconds before the current song ends so signed CDN URLs are 100% FRESH
     * right when ExoPlayer gaplessly transitions inside the active Foreground Service!
     */
    private fun prefetchNext(currentIndex: Int) {
        prefetchJob?.cancel()
        val queue = _state.value.queue
        val mode = _state.value.playMode
        if (queue.size < 2 || mode == PlayMode.LOOP_ONE) return
        val curTrack = queue.getOrNull(currentIndex) ?: return
        if (curTrack.isLiveStream) return

        val nextIdx = if (mode == PlayMode.SHUFFLE) {
            (queue.indices - currentIndex).random().also { plannedShuffleNextIndex = it }
        } else {
            plannedShuffleNextIndex = null
            (currentIndex + 1) % queue.size
        }
        val next = queue.getOrNull(nextIdx) ?: return
        if (next.id == curTrack.id || next.isLiveStream) return

        prefetchJob = scope.launch {
            delay(3000L)
            // Wait until within ~28 seconds of track end (so signed CDN tokens never expire before handoff!)
            while (_state.value.currentTrack?.id == curTrack.id && _state.value.playMode == mode) {
                val mc = controller
                val dur = mc?.duration?.takeIf { it > 0L } ?: _state.value.durationMs
                val pos = mc?.currentPosition?.coerceAtLeast(0L) ?: _state.value.positionMs
                if (dur <= 45_000L || dur - pos <= 28_000L) break
                val sleepMs = ((dur - pos - 28_000L) / 2L).coerceIn(1500L, 6000L)
                delay(sleepMs)
            }
            if (_state.value.currentTrack?.id != curTrack.id || _state.value.playMode != mode) return@launch

            val url = when {
                !next.streamUri.isNullOrBlank() -> next.streamUri
                cachedUrlFor(next) != null -> cachedUrlFor(next)
                else -> withBackgroundResolveWakeLock {
                    runCatching { onRequestResolveUrl?.invoke(next)?.url }.getOrNull()
                }
            }
            if (url.isNullOrBlank()) return@launch
            if (next.streamUri.isNullOrBlank()) {
                resolvedUrlCache[next.id] = url to System.currentTimeMillis()
            }

            // Attach directly into ExoPlayer's playlist inside Foreground PlaybackService!
            val mc = controller ?: return@launch
            if (_state.value.currentTrack?.id == curTrack.id &&
                _state.value.playMode == mode &&
                mc.currentMediaItem?.mediaId == curTrack.id
            ) {
                val nextItem = buildMediaItem(next, url)
                val trailingStart = mc.currentMediaItemIndex + 1
                while (mc.mediaItemCount > trailingStart) {
                    mc.removeMediaItem(mc.mediaItemCount - 1)
                }
                mc.addMediaItem(nextItem)
            }
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            val needReload = mc.playbackState == Player.STATE_IDLE ||
                mc.playbackState == Player.STATE_ENDED ||
                mc.mediaItemCount == 0
            if (needReload && _state.value.currentIndex >= 0) {
                val resumeMs = pendingResumePositionMs
                pendingResumePositionMs = 0L
                playIndexInternal(_state.value.currentIndex, resumeMs, userInitiated = true)
            } else {
                mc.play()
            }
        }
    }

    fun skipNext(userInitiated: Boolean = true) {
        val queue = _state.value.queue
        if (queue.isEmpty()) return
        val nextIdx = when (_state.value.playMode) {
            PlayMode.SHUFFLE -> if (queue.size > 1) {
                plannedShuffleNextIndex?.takeIf { it in queue.indices && it != _state.value.currentIndex }
                    ?: (queue.indices - _state.value.currentIndex).random()
            } else 0
            else -> (_state.value.currentIndex + 1) % queue.size
        }
        plannedShuffleNextIndex = null
        playIndexInternal(nextIdx, userInitiated = userInitiated)
    }

    fun skipPrevious() {
        val queue = _state.value.queue
        if (queue.isEmpty()) return
        val currentPos = controller?.currentPosition ?: 0L
        if (currentPos > 4000L && _state.value.currentTrack?.isLiveStream != true) {
            seekTo(0L)
            return
        }
        val prevIdx = (_state.value.currentIndex - 1 + queue.size) % queue.size
        playIndexInternal(prevIdx)
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        val mc = controller
        if (mc == null || mc.mediaItemCount == 0) {
            pendingResumePositionMs = clamped
        } else {
            mc.seekTo(clamped)
        }
        _state.update { it.copy(positionMs = clamped) }
        onSessionChanged?.invoke()
    }

    fun cyclePlayMode() {
        val next = when (_state.value.playMode) {
            PlayMode.LOOP_ALL -> PlayMode.LOOP_ONE
            PlayMode.LOOP_ONE -> PlayMode.SHUFFLE
            PlayMode.SHUFFLE -> PlayMode.LOOP_ALL
        }
        _state.update { it.copy(playMode = next) }
        applyPlayModeToPlayer(next)
        onSessionChanged?.invoke()
    }

    private fun applyPlayModeToPlayer(mode: PlayMode) {
        val mc = controller ?: return
        mc.repeatMode = when (mode) {
            PlayMode.LOOP_ONE -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        val trailingStart = mc.currentMediaItemIndex + 1
        while (mc.mediaItemCount > trailingStart) {
            mc.removeMediaItem(mc.mediaItemCount - 1)
        }
        if (mode != PlayMode.LOOP_ONE && _state.value.currentIndex >= 0) {
            prefetchNext(_state.value.currentIndex)
        }
    }

    fun updateAmbientColors(primary: Color, secondary: Color) {
        _state.update { it.copy(ambientPrimary = primary, ambientSecondary = secondary) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            _state.update { it.copy(sleepTimerRemainingSec = 0) }
            return
        }
        var remain = minutes * 60
        _state.update { it.copy(sleepTimerRemainingSec = remain) }
        sleepJob = scope.launch {
            while (remain > 0) {
                delay(1000L)
                remain -= 1
                _state.update { it.copy(sleepTimerRemainingSec = remain) }
            }
            controller?.pause()
        }
    }

    fun applyEqualizerPreset(preset: EqPreset) {
        _state.update { it.copy(eqPreset = preset) }
        runCatching {
            val eq = equalizer ?: Equalizer(0, 0).also {
                it.enabled = true
                equalizer = it
            }
            val bands = eq.numberOfBands.toInt()
            for (b in 0 until minOf(bands, preset.bandLevelsMb.size)) {
                eq.setBandLevel(b.toShort(), preset.bandLevelsMb[b])
            }
        }
    }

    fun removeTrackFromQueue(trackId: String): Boolean {
        val curState = _state.value
        val queue = curState.queue
        val removeIdx = queue.indexOfFirst { it.id == trackId }
        if (removeIdx < 0) return false

        val updated = queue.toMutableList().apply { removeAt(removeIdx) }
        if (updated.isEmpty()) {
            clearQueue()
            return true
        }

        val curIdx = curState.currentIndex
        val wasPlaying = curState.isPlaying || controller?.isPlaying == true
        when {
            removeIdx < curIdx -> {
                val nextCurIdx = (curIdx - 1).coerceAtLeast(0)
                _state.update { it.copy(queue = updated, currentIndex = nextCurIdx) }
                onSessionChanged?.invoke()
            }
            removeIdx == curIdx -> {
                val nextCurIdx = removeIdx.coerceAtMost(updated.lastIndex)
                val nextTrack = updated[nextCurIdx]
                resolveJob?.cancel()
                prefetchJob?.cancel()
                _state.update {
                    it.copy(
                        queue = updated,
                        currentIndex = nextCurIdx,
                        currentTrack = nextTrack,
                        positionMs = 0L,
                        durationMs = nextTrack.durationMs,
                        lyrics = emptyList(),
                        activeLyricIndex = -1
                    )
                }
                if (wasPlaying) {
                    playIndexInternal(nextCurIdx, startPositionMs = 0L, userInitiated = true)
                } else {
                    isSwitchingTrack = true
                    controller?.pause()
                    controller?.clearMediaItems()
                    _state.update { it.copy(isPlaying = false, isBuffering = false) }
                    onSessionChanged?.invoke()
                }
            }
            else -> {
                _state.update { it.copy(queue = updated) }
                if (removeIdx == curIdx + 1) {
                    prefetchJob?.cancel()
                    controller?.let { mc ->
                        runCatching {
                            while (mc.mediaItemCount > mc.currentMediaItemIndex + 1) {
                                mc.removeMediaItem(mc.mediaItemCount - 1)
                            }
                        }
                    }
                    prefetchNext(curIdx)
                }
                onSessionChanged?.invoke()
            }
        }
        return true
    }

    fun clearQueue() {
        resolveJob?.cancel()
        prefetchJob?.cancel()
        isSwitchingTrack = true
        controller?.pause()
        controller?.clearMediaItems()
        _state.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                currentIndex = -1,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                lyrics = emptyList(),
                activeLyricIndex = -1
            )
        }
        pendingResumePositionMs = 0L
        onSessionChanged?.invoke()
    }

    fun clearStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun setAppForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
        val mc = controller ?: return
        if (inForeground) {
            // Immediately sync UI progress & lyrics on return to foreground
            val activeId = _state.value.currentTrack?.id
            if (activeId != null && mc.currentMediaItem?.mediaId == activeId) {
                val pos = mc.currentPosition.coerceAtLeast(0L)
                val dur = mc.duration.takeIf { it > 0 } ?: _state.value.durationMs
                val lyrics = _state.value.lyrics
                val activeIdx = if (lyrics.isNotEmpty()) lyrics.indexOfLast { it.timeMs <= pos } else -1
                _state.update { it.copy(positionMs = pos, durationMs = dur, activeLyricIndex = activeIdx) }
            }
            if (mc.isPlaying || mc.playbackState == Player.STATE_BUFFERING) {
                startProgressTicker()
            }
        }
    }

    private fun ensureProgressTickerRunning() {
        if (tickerJob?.isActive == true) return
        startProgressTicker()
    }

    private fun stopProgressTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    private fun startProgressTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                val mc = controller
                val activeId = _state.value.currentTrack?.id
                if (mc != null && mc.isPlaying && activeId != null && mc.currentMediaItem?.mediaId == activeId) {
                    bufferingSinceMs = 0L
                    if (isAppInForeground) {
                        val pos = mc.currentPosition.coerceAtLeast(0L)
                        val dur = mc.duration.takeIf { it > 0 } ?: _state.value.durationMs
                        val lyrics = _state.value.lyrics
                        val activeIdx = if (lyrics.isNotEmpty()) {
                            lyrics.indexOfLast { it.timeMs <= pos }
                        } else -1
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                positionMs = pos,
                                durationMs = dur,
                                activeLyricIndex = activeIdx
                            )
                        }
                    }
                } else if (mc != null &&
                    mc.playbackState == Player.STATE_BUFFERING &&
                    mc.playWhenReady &&
                    !isSwitchingTrack &&
                    activeId != null &&
                    bufferingSinceMs > 0L &&
                    System.currentTimeMillis() - bufferingSinceMs > 18_000L
                ) {
                    // Stuck-buffering watchdog: dead background socket -> re-resolve & resume seamlessly!
                    bufferingSinceMs = 0L
                    val track = _state.value.currentTrack
                    if (track != null && track.streamUri.isNullOrBlank()) {
                        resolvedUrlCache.remove(track.id)
                        val resumeAt = (mc.currentPosition.takeIf { it > 0 } ?: _state.value.positionMs).coerceAtLeast(0L)
                        if (errorRetryTrackId != track.id) {
                            errorRetryTrackId = track.id
                            playIndexInternal(_state.value.currentIndex, startPositionMs = resumeAt, userInitiated = false)
                        } else if (_state.value.queue.size > 1) {
                            skipNext(userInitiated = false)
                        }
                    }
                } else if (mc == null || (!mc.isPlaying && mc.playbackState != Player.STATE_BUFFERING)) {
                    // Zero idle wakeups when paused or stopped!
                    break
                }
                // Foreground: silky 350ms lyrics/progress ticks; Background/screen-off: 4s low-power watchdog (91% fewer wakeups!)
                delay(if (isAppInForeground) 350L else 4000L)
            }
        }
    }

    fun release() {
        tickerJob?.cancel()
        sleepJob?.cancel()
        resolveJob?.cancel()
        prefetchJob?.cancel()
        runCatching { equalizer?.release() }
        controller?.release()
        controller = null
    }
}
