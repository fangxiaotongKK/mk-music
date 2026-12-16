package com.mk.music.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mk.music.data.cloud.CloudAccountInfo
import com.mk.music.data.cloud.CloudSyncClient
import com.mk.music.data.cloud.CloudSyncStats
import com.mk.music.data.local.LocalMusicScanner
import com.mk.music.data.local.MkStorage
import com.mk.music.data.model.AppSettings
import com.mk.music.data.model.EqPreset
import com.mk.music.data.model.InstalledPlugin
import com.mk.music.data.model.LyricLine
import com.mk.music.data.model.OnlineAlbum
import com.mk.music.data.model.OnlineChart
import com.mk.music.data.model.OnlinePlaylist
import com.mk.music.data.model.OnlineZoneTag
import com.mk.music.data.model.PersistedStore
import com.mk.music.data.model.PluginType
import com.mk.music.data.model.PodcastSearchResult
import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioEpisode
import com.mk.music.data.model.RadioStation
import com.mk.music.data.model.ThemeMode
import com.mk.music.data.model.Track
import com.mk.music.data.model.TrackSourceType
import com.mk.music.data.model.UpdateCheckResult
import com.mk.music.data.model.UserPlaylist
import com.mk.music.data.plugin.JsPluginEngine
import com.mk.music.data.plugin.LxCatalogClient
import com.mk.music.data.plugin.UrlResolveResult
import com.mk.music.data.radio.BuiltInRadios
import com.mk.music.data.radio.RadioRepository
import com.mk.music.data.update.AppUpdateChecker
import com.mk.music.player.PlaybackUiState
import com.mk.music.player.PlayerController
import com.mk.music.ui.components.deterministicArtPalette
import com.mk.music.ui.components.radioMorandiPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

sealed interface ActiveSheet {
    data object None : ActiveSheet
    data object Search : ActiveSheet
    data object Settings : ActiveSheet
    data object SourcePicker : ActiveSheet
    data object PluginManager : ActiveSheet
    data object RadioImport : ActiveSheet
    data object MorePlayerActions : ActiveSheet
    data object Queue : ActiveSheet
    data object Favorites : ActiveSheet
    data object PlayHistory : ActiveSheet
    data object Playlists : ActiveSheet
    data class PodcastEpisodes(val station: RadioStation) : ActiveSheet
    data class ChartDetail(val chart: OnlineChart) : ActiveSheet
    data class OnlinePlaylistDetail(val playlist: OnlinePlaylist) : ActiveSheet
    data class OnlineAlbumDetail(val album: OnlineAlbum) : ActiveSheet
    data class AddToPlaylist(val track: Track) : ActiveSheet
    data class UserPlaylistDetail(val playlistId: String) : ActiveSheet
}

data class CloudSyncChoicePrompt(
    val displayName: String,
    val localStats: CloudSyncStats,
    val cloudStats: CloudSyncStats
)

data class MkUiState(
    val settings: AppSettings = AppSettings(),
    val localTracks: List<Track> = emptyList(),
    val isScanningLocal: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val favoriteIds: Set<String> = emptySet(),
    val favoriteRadioIds: Set<String> = emptySet(),
    val historyIds: List<String> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val plugins: List<InstalledPlugin> = emptyList(),
    val activeOnlinePluginId: String? = null,
    val onlineZones: List<OnlineZoneTag> = emptyList(),
    val activeZoneIndex: Int = 0,
    val onlinePlaylists: List<OnlinePlaylist> = emptyList(),
    val onlinePlaylistTracks: List<Track> = emptyList(),
    val isLoadingPlaylistTracks: Boolean = false,
    val onlineCharts: List<OnlineChart> = emptyList(),
    val isLoadingOnline: Boolean = false,
    val selectedRadioCategory: RadioCategory = RadioCategory.DOMESTIC_FM,
    val builtInRadios: List<RadioStation> = BuiltInRadios.stations,
    val customRadios: List<RadioStation> = emptyList(),
    val domesticDirectoryRadios: List<RadioStation> = emptyList(),
    val isLoadingDomesticFm: Boolean = false,
    val podcastEpisodes: List<RadioEpisode> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val podcastSearchQuery: String = "",
    val podcastSearchResults: List<PodcastSearchResult> = emptyList(),
    val isSearchingPodcasts: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<Track> = emptyList(),
    val searchAlbums: List<OnlineAlbum> = emptyList(),
    val searchPlaylists: List<OnlinePlaylist> = emptyList(),
    val isSearching: Boolean = false,
    val searchScope: String = "全部",
    val isNowPlayingOpen: Boolean = false,
    val homeSheetStack: List<ActiveSheet> = emptyList(),
    val playerSheetStack: List<ActiveSheet> = emptyList(),
    val cacheSizeMb: Double = 0.0,
    val isCheckingUpdate: Boolean = false,
    val updateResult: UpdateCheckResult? = null,
    val updateDownloadProgress: Int? = null,
    val downloadedUpdateApkPath: String? = null,
    val batchPluginStatus: String? = null,
    val cloudAccount: CloudAccountInfo? = null,
    val isCloudSyncing: Boolean = false,
    val isCloudAuthBusy: Boolean = false,
    val cloudAuthError: String? = null,
    val pendingCloudSyncChoice: CloudSyncChoicePrompt? = null,
    val toastMessage: String? = null
)

class MkViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = MkStorage(application)
    private val cloudSync = CloudSyncClient(application)
    private val radioRepo = RadioRepository()
    private val pluginEngine = JsPluginEngine()
    private val lxCatalog = LxCatalogClient()
    val playerController = PlayerController(application)

    private val _ui = MutableStateFlow(MkUiState())
    val ui: StateFlow<MkUiState> = _ui.asStateFlow()
    val playback: StateFlow<PlaybackUiState> = playerController.state

    private var storeCache = PersistedStore()
    @Volatile private var isStoreLoaded = false
    private var sessionSaveJob: Job? = null
    private var autoBackupJob: Job? = null
    private var cloudPushJob: Job? = null
    private var cloudPullLoopJob: Job? = null
    @Volatile private var isInForeground = true
    private var importPluginsJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var searchJob: Job? = null
    private var podcastSearchJob: Job? = null

    init {
        playerController.connect()
        playerController.onRequestResolveUrl = { track -> resolveTrackUrl(track) }
        playerController.onTrackChangedForLyrics = { track -> loadTrackLyrics(track) }
        playerController.onTrackStarted = { track ->
            refreshAmbientFromArtwork(track)
            recordPlayHistory(track)
        }
        playerController.onSessionChanged = { scheduleSessionSave() }

        viewModelScope.launch {
            storeCache = storage.load()
            isStoreLoaded = true
            // Auto-migrate previously saved obfuscated LX scripts that were misclassified as MusicFree
            var migrated = false
            val rawFixedPlugins = storeCache.plugins.map { p ->
                val cleanName = p.name.trim()
                if (p.type == PluginType.MUSICFREE && pluginEngine.isLikelyLxScript(p.scriptContent)) {
                    migrated = true
                    p.copy(
                        name = cleanName,
                        type = PluginType.LX_SOURCE,
                        supportedSources = p.supportedSources.ifEmpty { listOf("kw", "wy", "kg", "tx", "mg") }
                    )
                } else if (cleanName != p.name) {
                    migrated = true
                    p.copy(name = cleanName)
                } else {
                    p
                }
            }
            val fixedPlugins = dedupePlugins(rawFixedPlugins)
            if (fixedPlugins.size != rawFixedPlugins.size) migrated = true
            val fixedSettings = if (storeCache.settings.updateCheckUrl.contains("mk-music/mk-music-android")) {
                migrated = true
                storeCache.settings.copy(
                    updateCheckUrl = "https://api.github.com/repos/fangxiaotongKK/mk-music/releases/latest"
                )
            } else {
                storeCache.settings
            }
            if (migrated) {
                storeCache = storeCache.copy(plugins = fixedPlugins, settings = fixedSettings)
                storage.save(storeCache)
            }
            val activePluginId = storeCache.settings.activeOnlinePluginId
                ?: storeCache.plugins.firstOrNull { it.enabled }?.id

            _ui.update {
                it.copy(
                    settings = storeCache.settings,
                    favoriteIds = storeCache.favoriteIds.toSet(),
                    favoriteRadioIds = storeCache.favoriteRadioIds.toSet(),
                    historyIds = storeCache.historyIds,
                    playlists = storeCache.playlists,
                    plugins = storeCache.plugins,
                    customRadios = storeCache.customRadios,
                    activeOnlinePluginId = activePluginId,
                    cacheSizeMb = storage.getAudioCacheSizeMb(),
                    cloudAccount = cloudSync.getAccount()
                )
            }
            // Silently pull latest cloud data on launch + start foreground lightweight auto-pull loop
            if (cloudSync.getAccount() != null) {
                launch { performCloudSync(mode = "auto", showFeedback = false) }
                startCloudForegroundPullLoop()
            }
            // Restore last play queue, track, playMode & progress seamlessly on launch!
            if (storeCache.lastPlayback.queue.isNotEmpty()) {
                playerController.restoreSession(storeCache.lastPlayback)
            }
            if (activePluginId != null) {
                refreshOnlineFromActivePlugin()
            }
            refreshRadioMetadataAndDirectory()
            if (storeCache.settings.localFolderUris.isNotEmpty()) {
                scanLocalMusic()
            }
            // Low-power periodic checkpoint every 45s while playing (immediate saves already run on track/pause/stop!)
            launch {
                while (true) {
                    delay(45_000L)
                    if (playerController.state.value.isPlaying) {
                        savePlaybackSessionAsync()
                    }
                }
            }
        }
    }

    /** Permission only enriches metadata now — we NEVER auto-scan the whole phone. */
    fun onPermissionChanged(granted: Boolean) {
        _ui.update { it.copy(hasAudioPermission = granted) }
        if (granted && _ui.value.settings.localFolderUris.isNotEmpty() && _ui.value.localTracks.isEmpty()) {
            scanLocalMusic()
        }
    }

    fun addLocalFolder(treeUri: String) {
        val current = _ui.value.settings.localFolderUris
        if (treeUri in current) {
            _ui.update { it.copy(toastMessage = "该文件夹已添加") }
            scanLocalMusic()
            return
        }
        val updated = _ui.value.settings.copy(localFolderUris = current + treeUri)
        _ui.update { it.copy(settings = updated, toastMessage = "已添加文件夹：${LocalMusicScanner.folderDisplayName(treeUri)}") }
        persist { copy(settings = updated) }
        scanLocalMusic()
    }

    fun removeLocalFolder(treeUri: String) {
        val updated = _ui.value.settings.copy(localFolderUris = _ui.value.settings.localFolderUris - treeUri)
        _ui.update { it.copy(settings = updated) }
        persist { copy(settings = updated) }
        runCatching {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                android.net.Uri.parse(treeUri),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        scanLocalMusic()
    }

    fun scanLocalMusic() {
        viewModelScope.launch {
            val folders = _ui.value.settings.localFolderUris
            if (folders.isEmpty()) {
                _ui.update { it.copy(localTracks = emptyList(), isScanningLocal = false) }
                return@launch
            }
            _ui.update { it.copy(isScanningLocal = true) }
            val tracks = LocalMusicScanner.scanSelectedFolders(
                getApplication(),
                folders,
                useMediaStore = _ui.value.hasAudioPermission
            )
            _ui.update { it.copy(localTracks = tracks, isScanningLocal = false) }
        }
    }

    // ==================== Playback Actions ====================

    /** Legacy entry: plays [track] inside [listContext] (replaces queue). */
    fun playTrack(track: Track, listContext: List<Track>? = null) {
        if (listContext != null && listContext.isNotEmpty()) {
            val idx = listContext.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            playerController.playTrackList(listContext, idx)
        } else {
            playerController.playSingleTrack(track)
        }
    }

    /** Single tap on one song: add it to the CURRENT queue (right after the playing song) and play it. */
    fun addToQueueAndPlay(track: Track) {
        playerController.addToQueueAndPlay(track)
    }

    /** Tap `+` icon beside a song: append to current play queue WITHOUT playing or interrupting current track. */
    fun enqueueTrackWithoutPlaying(track: Track) {
        val added = playerController.enqueueWithoutPlaying(track)
        _ui.update {
            it.copy(toastMessage = if (added) "已加入播放列表：${track.title}" else "「${track.title}」已在播放列表中")
        }
    }

    /** "一键添加": replace the whole queue with this album / playlist / chart and auto-play track #1. */
    fun replaceQueueAndPlay(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        playerController.replaceQueueAndPlay(tracks, 0)
        _ui.update { it.copy(toastMessage = "已替换播放列表 · 共 ${tracks.size} 首") }
    }

    private var ambientJob: Job? = null

    /**
     * Upgrades missing/thumbnail artwork to 700x700/800x800 HD AND extracts soft ambient background
     * colors from the CURRENT track's cover (works reliably for both manual skips and background auto-next!).
     */
    private fun refreshAmbientFromArtwork(track: Track) {
        ambientJob?.cancel()
        ambientJob = viewModelScope.launch {
            var art = track.artworkUri
            if (track.sourceType == TrackSourceType.PLUGIN_LX || track.sourceType == TrackSourceType.PLUGIN_MUSICFREE) {
                val hdArt = lxCatalog.fetchHdArtworkUrl(track)
                if (!hdArt.isNullOrBlank() && hdArt != art) {
                    art = hdArt
                    playerController.updateTrackArtwork(track.id, hdArt)
                }
            }
            if (art.isNullOrBlank()) {
                if (track.sourceType != TrackSourceType.RADIO_LIVE && playback.value.currentTrack?.id == track.id) {
                    val (c1, c2) = deterministicArtPalette(track.title)
                    playerController.updateAmbientColors(c1, c2)
                }
                return@launch
            }
            val colors = withContext(Dispatchers.IO) {
                runCatching {
                    val ctx = getApplication<Application>()
                    val req = coil.request.ImageRequest.Builder(ctx)
                        .data(art)
                        .allowHardware(false)
                        .size(160)
                        .build()
                    val result = coil.Coil.imageLoader(ctx).execute(req)
                    val bmp = (result.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap
                        ?: return@runCatching null
                    val pal = androidx.palette.graphics.Palette.from(bmp).maximumColorCount(8).generate()
                    val fallback = deterministicArtPalette(track.title)
                    val c1 = pal.getVibrantColor(
                        pal.getLightVibrantColor(
                            pal.getDominantColor(fallback.first.toArgb())
                        )
                    )
                    val c2 = pal.getMutedColor(pal.getDarkMutedColor(fallback.second.toArgb()))
                    Color(c1) to Color(c2)
                }.getOrNull()
            }
            if (playback.value.currentTrack?.id != track.id) return@launch
            val (p, s) = colors ?: deterministicArtPalette(track.title)
            playerController.updateAmbientColors(p, s)
        }
    }

    fun playRadioStation(station: RadioStation) {
        if (station.isRssPodcast) {
            openPodcastEpisodes(station)
            return
        }
        val track = Track(
            id = station.id,
            title = station.name,
            artist = station.subtitle,
            album = station.category.label,
            artworkUri = station.coverUrl,
            streamUri = station.streamUrl,
            sourceType = TrackSourceType.RADIO_LIVE,
            qualityLabel = "LIVE 直播电台",
            isLiveStream = true
        )
        val (aura1, aura2) = radioMorandiPalette(station.id + station.name)
        playerController.updateAmbientColors(aura1, aura2)
        playerController.playSingleTrack(track)
    }

    fun playRadioEpisode(episode: RadioEpisode, allEpisodes: List<RadioEpisode>) {
        val tracks = allEpisodes.map { ep ->
            Track(
                id = ep.id,
                title = ep.title,
                artist = ep.stationName,
                album = ep.pubDate,
                durationMs = ep.durationMs,
                artworkUri = ep.coverUrl,
                streamUri = ep.audioUrl,
                sourceType = TrackSourceType.PODCAST_RSS,
                qualityLabel = "RSS 播客音频",
                isLiveStream = false
            )
        }
        val idx = tracks.indexOfFirst { it.id == episode.id }.coerceAtLeast(0)
        playerController.playTrackList(tracks, idx)
        _ui.update { it.copy(isNowPlayingOpen = true) }
    }

    private suspend fun resolveTrackUrl(track: Track): UrlResolveResult {
        if (!track.streamUri.isNullOrBlank()) return UrlResolveResult(url = track.streamUri)
        val enabledPlugins = _ui.value.plugins.filter { it.enabled }
        if (enabledPlugins.isEmpty()) return UrlResolveResult(errorDetail = "未启用任何在线音源，请在设置中导入")

        val key = track.pluginSourceKey?.lowercase()
        fun supports(p: InstalledPlugin) =
            key == null || p.supportedSources.isEmpty() || p.supportedSources.any { it.equals(key, ignoreCase = true) }

        val active = enabledPlugins.firstOrNull { it.id == _ui.value.activeOnlinePluginId && supports(it) }
            ?: enabledPlugins.firstOrNull { it.id == track.pluginId && supports(it) }

        // 1) Currently selected source first (10s cap for background network resilience)
        var lastError: String? = null
        if (active != null) {
            val res = withTimeoutOrNull(10_000L) {
                pluginEngine.resolvePlayableUrlDetailed(active, track, verifyPlayable = false)
            }
            if (!res?.url.isNullOrBlank()) return res!!
            lastError = res?.errorDetail ?: "${active.name}：解析超时"
        }

        // 2) Race up to 5 other enabled sources IN PARALLEL — first playable URL wins cleanly
        val allOthers = enabledPlugins.filter { it.id != active?.id && supports(it) }
        if (allOthers.isEmpty()) return UrlResolveResult(errorDetail = lastError ?: "音源未能解析播放地址")

        val wave1 = allOthers.take(5)
        val raced1 = raceResolve(wave1, track, timeoutMs = 14_000L)
        if (!raced1.url.isNullOrBlank()) return raced1
        lastError = raced1.errorDetail ?: lastError

        // 3) If user has > 5 enabled sources, try a second parallel wave of remaining sources
        val wave2 = allOthers.drop(5).take(5)
        if (wave2.isNotEmpty()) {
            val raced2 = raceResolve(wave2, track, timeoutMs = 12_000L)
            if (!raced2.url.isNullOrBlank()) return raced2
            lastError = raced2.errorDetail ?: lastError
        }
        return UrlResolveResult(errorDetail = lastError ?: "所有音源均未能解析")
    }

    private suspend fun raceResolve(
        plugins: List<InstalledPlugin>,
        track: Track,
        timeoutMs: Long
    ): UrlResolveResult = coroutineScope {
        val winner = kotlinx.coroutines.CompletableDeferred<UrlResolveResult>()
        val remaining = java.util.concurrent.atomic.AtomicInteger(plugins.size)
        val lastErr = java.util.concurrent.atomic.AtomicReference<String?>(null)
        val jobs = plugins.map { p ->
            launch {
                val r = runCatching { pluginEngine.resolvePlayableUrlDetailed(p, track) }
                    .getOrElse { UrlResolveResult(errorDetail = it.message) }
                if (!r.url.isNullOrBlank()) {
                    winner.complete(r)
                } else {
                    r.errorDetail?.let { lastErr.set(it) }
                    if (remaining.decrementAndGet() == 0) {
                        winner.complete(UrlResolveResult(errorDetail = lastErr.get()))
                    }
                }
            }
        }
        val result = withTimeoutOrNull(timeoutMs) { winner.await() }
            ?: UrlResolveResult(errorDetail = lastErr.get() ?: "解析超时")
        jobs.forEach { it.cancel() }
        result
    }

    fun testPlugin(plugin: InstalledPlugin) {
        viewModelScope.launch {
            _ui.update { it.copy(toastMessage = "正在测试「${plugin.name}」...") }
            val resultMsg = pluginEngine.testPluginSource(plugin)
            _ui.update { it.copy(toastMessage = resultMsg) }
        }
    }

    private suspend fun loadTrackLyrics(track: Track): List<LyricLine> {
        if (track.sourceType == TrackSourceType.LOCAL) {
            return LocalMusicScanner.loadLocalLrc(getApplication(), track.localPath)
        }
        if (track.sourceType == TrackSourceType.RADIO_LIVE) {
            return emptyList()
        }
        if (track.sourceType == TrackSourceType.PODCAST_RSS) {
            val stream = track.streamUri.orEmpty()
            if (stream.contains("/ai-daily-podcast/episodes/") && stream.endsWith(".mp3", ignoreCase = true)) {
                val lrcUrl = stream.dropLast(4) + ".lrc"
                val rawLrc = radioRepo.fetchRawText(lrcUrl)
                if (!rawLrc.isNullOrBlank()) {
                    return LocalMusicScanner.parseLrc(rawLrc)
                }
            }
            return emptyList()
        }
        val plugin = _ui.value.plugins.firstOrNull { it.id == track.pluginId && it.enabled }
        val pluginLrc = if (plugin != null && plugin.type == PluginType.MUSICFREE) {
            pluginEngine.fetchPluginLyric(plugin, track)
        } else null
        val raw = pluginLrc ?: lxCatalog.fetchOnlineLrc(track) ?: return emptyList()
        return LocalMusicScanner.parseLrc(raw)
    }

    // ==================== Radio & Domestic FM Directory ====================

    fun selectRadioCategory(category: RadioCategory) {
        _ui.update { it.copy(selectedRadioCategory = category) }
        if (category == RadioCategory.DOMESTIC_FM &&
            _ui.value.domesticDirectoryRadios.isEmpty() && !_ui.value.isLoadingDomesticFm
        ) {
            refreshRadioMetadataAndDirectory()
        }
    }

    fun refreshRadioMetadataAndDirectory() {
        viewModelScope.launch {
            _ui.update { it.copy(isLoadingDomesticFm = true) }
            val currentBuiltIn = _ui.value.builtInRadios
            val currentCustom = _ui.value.customRadios
            val allBase = currentBuiltIn + currentCustom
            val existingUrls = allBase.map { it.streamUrl }.toSet()
            val existingNames = allBase.map { it.name }.toSet()

            // Run RSS latest-episode enrichment and CN live FM directory discovery in parallel!
            val cnJob = launch {
                val cnDir = radioRepo.fetchDomesticCnFmDirectory(
                    existingUrls = existingUrls,
                    existingNames = existingNames,
                    limit = 100
                )
                _ui.update { it.copy(domesticDirectoryRadios = cnDir) }
            }
            val enrichJob = launch {
                val enrichedBuiltIn = radioRepo.enrichPodcastLatestMeta(currentBuiltIn)
                val enrichedCustom = radioRepo.enrichPodcastLatestMeta(currentCustom)
                _ui.update { it.copy(builtInRadios = enrichedBuiltIn, customRadios = enrichedCustom) }
            }
            cnJob.join()
            enrichJob.join()
            _ui.update { it.copy(isLoadingDomesticFm = false) }
        }
    }

    fun openPodcastEpisodes(station: RadioStation) {
        _ui.update {
            it.copy(
                homeSheetStack = it.homeSheetStack + ActiveSheet.PodcastEpisodes(station),
                podcastEpisodes = emptyList(),
                isLoadingEpisodes = true
            )
        }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val eps = radioRepo.fetchPodcastEpisodes(station)
            val waitMore = 390L - (System.currentTimeMillis() - startedAt)
            if (waitMore > 0L) delay(waitMore)
            _ui.update { it.copy(podcastEpisodes = eps, isLoadingEpisodes = false) }
        }
    }

    fun addCustomRadio(name: String, url: String, category: RadioCategory, isRss: Boolean) {
        if (name.isBlank() || url.isBlank()) return
        val rawUrl = url.trim()
        // Auto-convert Ximalaya album page URLs (`.../album/12345`) to official RSS `.xml`
        val ximalayaAlbumRegex = Regex("^https?://(?:www\\.|m\\.)?ximalaya\\.com/album/(\\d+)/?(?:\\?.*)?$", RegexOption.IGNORE_CASE)
        val ximalayaMatch = ximalayaAlbumRegex.find(rawUrl)
        val finalUrl = if (ximalayaMatch != null) {
            "https://www.ximalaya.com/album/${ximalayaMatch.groupValues[1]}.xml"
        } else {
            rawUrl
        }
        val finalIsRss = isRss || ximalayaMatch != null ||
            finalUrl.endsWith(".xml", ignoreCase = true) ||
            finalUrl.endsWith("/rss", ignoreCase = true) ||
            finalUrl.endsWith("/feed", ignoreCase = true)
        val station = RadioStation(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            subtitle = if (finalIsRss) "自定义 RSS 播客源" else "自定义直播电台",
            category = category,
            streamUrl = finalUrl,
            isRssPodcast = finalIsRss,
            isCustom = true
        )
        val updated = listOf(station) + _ui.value.customRadios
        _ui.update {
            it.copy(
                customRadios = updated,
                homeSheetStack = it.homeSheetStack.dropLast(1),
                toastMessage = "已添加电台：${station.name}"
            )
        }
        persist { copy(customRadios = updated) }
    }

    fun searchOnlinePodcasts(query: String) {
        val trimmed = query.trim()
        _ui.update { it.copy(podcastSearchQuery = query) }
        podcastSearchJob?.cancel()
        if (trimmed.isBlank()) {
            _ui.update { it.copy(podcastSearchResults = emptyList(), isSearchingPodcasts = false) }
            return
        }
        podcastSearchJob = viewModelScope.launch {
            _ui.update { it.copy(isSearchingPodcasts = true) }
            val results = radioRepo.searchOnlinePodcasts(trimmed)
            _ui.update { it.copy(podcastSearchResults = results, isSearchingPodcasts = false) }
        }
    }

    fun toggleSubscribeOnlinePodcast(item: PodcastSearchResult, overrideCategory: RadioCategory?) {
        val targetKey = radioRepo.canonicalStreamKey(item.feedUrl)
        // If already in built-in library, let the user know
        val builtInMatch = _ui.value.builtInRadios.firstOrNull {
            radioRepo.canonicalStreamKey(it.streamUrl) == targetKey
        }
        if (builtInMatch != null) {
            _ui.update { it.copy(toastMessage = "内置频道已收录（${builtInMatch.category.label}）：${builtInMatch.name}") }
            return
        }

        // If already subscribed in customRadios, toggle unsubscribe cleanly
        val existingCustom = _ui.value.customRadios.firstOrNull {
            radioRepo.canonicalStreamKey(it.streamUrl) == targetKey
        }
        if (existingCustom != null) {
            val updated = _ui.value.customRadios.filterNot { it.id == existingCustom.id }
            _ui.update {
                it.copy(
                    customRadios = updated,
                    toastMessage = "已取消订阅：${existingCustom.name}"
                )
            }
            persist { copy(customRadios = updated) }
            return
        }

        val cat = overrideCategory ?: item.suggestedCategory
        val subtitle = listOf(item.artist, item.genre)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { "在线订阅播客" }
        val station = RadioStation(
            id = "pod_${item.id}_${UUID.randomUUID().toString().take(4)}",
            name = item.name,
            subtitle = subtitle,
            category = cat,
            streamUrl = item.feedUrl,
            isRssPodcast = true,
            coverUrl = item.coverUrl,
            isCustom = true,
            regionLabel = "全国"
        )
        val updated = listOf(station) + _ui.value.customRadios
        _ui.update {
            it.copy(
                customRadios = updated,
                toastMessage = "已订阅并加入「${cat.label}」：${station.name}"
            )
        }
        persist { copy(customRadios = updated) }

        // Background-enrich latest episode title & timestamp right away
        viewModelScope.launch {
            val enriched = radioRepo.enrichPodcastLatestMeta(listOf(station)).firstOrNull() ?: return@launch
            _ui.update { cur ->
                cur.copy(customRadios = cur.customRadios.map { if (it.id == station.id) enriched else it })
            }
        }
    }

    fun previewOnlinePodcast(item: PodcastSearchResult) {
        val tempStation = RadioStation(
            id = "preview_${item.id}",
            name = item.name,
            subtitle = listOf(item.artist, item.genre).filter { it.isNotBlank() }.joinToString(" · "),
            category = item.suggestedCategory,
            streamUrl = item.feedUrl,
            isRssPodcast = true,
            coverUrl = item.coverUrl
        )
        openPodcastEpisodes(tempStation)
    }

    fun removeCustomRadio(stationId: String) {
        val target = _ui.value.customRadios.firstOrNull { it.id == stationId } ?: return
        val updated = _ui.value.customRadios.filterNot { it.id == stationId }
        val updatedFavs = _ui.value.favoriteRadioIds - stationId
        _ui.update { cur ->
            val topIsThis = (cur.homeSheetStack.lastOrNull() as? ActiveSheet.PodcastEpisodes)?.station?.id == stationId
            cur.copy(
                customRadios = updated,
                favoriteRadioIds = updatedFavs,
                homeSheetStack = if (topIsThis) cur.homeSheetStack.dropLast(1) else cur.homeSheetStack,
                toastMessage = "已取消订阅：${target.name}"
            )
        }
        persist { copy(customRadios = updated, favoriteRadioIds = updatedFavs.toList()) }
    }

    // ==================== Plugin Engine + Live LX Catalog ====================

    fun importPluginScript(rawScript: String, fallbackName: String, sourceUrl: String? = null) {
        viewModelScope.launch {
            runCatching {
                val plugin = pluginEngine.inspectAndBuildPlugin(rawScript, sourceUrl, fallbackName)
                val updated = listOf(plugin) + _ui.value.plugins
                _ui.update {
                    it.copy(
                        plugins = updated,
                        activeOnlinePluginId = plugin.id,
                        toastMessage = "已导入${if (plugin.type == PluginType.LX_SOURCE) "洛雪音源" else "插件"}：${plugin.name}"
                    )
                }
                persist {
                    copy(
                        plugins = updated,
                        settings = settings.copy(activeOnlinePluginId = plugin.id)
                    )
                }
                refreshOnlineFromActivePlugin()
            }.onFailure { err ->
                _ui.update { it.copy(toastMessage = "导入失败：${err.message}") }
            }
        }
    }

    private fun dedupePlugins(list: List<InstalledPlugin>): List<InstalledPlugin> {
        val seenNames = HashSet<String>()
        val seenUrls = HashSet<String>()
        // Keep enabled plugins first when removing duplicates
        val sorted = list.sortedByDescending { it.enabled }
        val result = ArrayList<InstalledPlugin>(sorted.size)
        for (p in sorted) {
            val cleanName = p.name.trim().lowercase()
            val cleanUrl = p.sourceUrl?.takeIf { it.isNotBlank() }?.let(pluginEngine::canonicalScriptUrl)
            if (cleanName in seenNames || (cleanUrl != null && cleanUrl in seenUrls)) continue
            seenNames.add(cleanName)
            if (cleanUrl != null) seenUrls.add(cleanUrl)
            result.add(p.copy(name = p.name.trim()))
        }
        return result
    }

    fun importPluginFromUrl(rawInput: String) {
        if (rawInput.isBlank()) return
        if (importPluginsJob?.isActive == true) {
            _ui.update { it.copy(toastMessage = "正在导入中，请稍候...") }
            return
        }
        importPluginsJob = viewModelScope.launch {
            _ui.update { it.copy(batchPluginStatus = "正在解析链接...") }
            runCatching {
                val urls = pluginEngine.resolveBatchScriptUrls(rawInput)
                if (urls.isEmpty()) {
                    _ui.update {
                        it.copy(
                            batchPluginStatus = null,
                            toastMessage = "未在链接中发现有效的 .js 音源脚本"
                        )
                    }
                    return@launch
                }

                // Single URL fast path
                if (urls.size == 1) {
                    val u = urls.first()
                    _ui.update { it.copy(batchPluginStatus = "正在拉取音源脚本...") }
                    val script = pluginEngine.downloadScriptFromUrl(u)
                    val name = u.substringAfterLast('/').substringBefore('?').removeSuffix(".js").ifBlank { "网络音源" }
                    _ui.update { it.copy(batchPluginStatus = null) }
                    importPluginScript(script, name, u)
                    return@launch
                }

                // Streaming Semaphore(6) pipeline with live per-item progress (NO chunked(4) 0/17 stall!)
                val existingUrls = java.util.Collections.synchronizedSet(
                    _ui.value.plugins.mapNotNull { it.sourceUrl?.let(pluginEngine::canonicalScriptUrl) }.toMutableSet()
                )
                val existingNames = java.util.Collections.synchronizedSet(
                    _ui.value.plugins.map { it.name.trim().lowercase() }.toMutableSet()
                )
                val newlyImported = java.util.Collections.synchronizedList(mutableListOf<InstalledPlugin>())
                val completedCount = java.util.concurrent.atomic.AtomicInteger(0)
                val sem = kotlinx.coroutines.sync.Semaphore(permits = 6)

                _ui.update { it.copy(batchPluginStatus = "正在批量导入 (0/${urls.size})...") }
                coroutineScope {
                    urls.map { u ->
                        async(Dispatchers.IO) {
                            sem.acquire()
                            try {
                                val canon = pluginEngine.canonicalScriptUrl(u)
                                if (canon !in existingUrls) {
                                    val plugin = withTimeoutOrNull(10_000L) {
                                        runCatching {
                                            val script = runCatching { pluginEngine.downloadScriptFromUrl(u) }
                                                .getOrElse {
                                                    if (u.startsWith("https://gh-proxy.org/")) {
                                                        pluginEngine.downloadScriptFromUrl("https://" + u.removePrefix("https://gh-proxy.org/"))
                                                    } else throw it
                                                }
                                            if (script.isBlank()) return@runCatching null
                                            val fallback = u.substringBeforeLast('/').substringAfterLast('/')
                                                .ifBlank { u.substringAfterLast('/').removeSuffix(".js") }
                                            pluginEngine.inspectAndBuildPlugin(script, u, fallback)
                                        }.getOrNull()
                                    }
                                    if (plugin != null) {
                                        val cleanName = plugin.name.trim().lowercase()
                                        val canonUrl = plugin.sourceUrl?.let(pluginEngine::canonicalScriptUrl)
                                        if (existingNames.add(cleanName)) {
                                            if (canonUrl != null) existingUrls.add(canonUrl)
                                            newlyImported.add(plugin.copy(name = plugin.name.trim()))
                                        }
                                    }
                                }
                            } finally {
                                sem.release()
                                val done = completedCount.incrementAndGet()
                                _ui.update { it.copy(batchPluginStatus = "正在批量导入 ($done/${urls.size})...") }
                            }
                        }
                    }.awaitAll()
                }

                if (newlyImported.isEmpty()) {
                    _ui.update {
                        it.copy(
                            batchPluginStatus = null,
                            toastMessage = "未发现新的可导入音源（可能均已存在）"
                        )
                    }
                    return@launch
                }

                val merged = dedupePlugins(newlyImported + _ui.value.plugins)
                val activeId = _ui.value.activeOnlinePluginId ?: merged.first().id
                _ui.update {
                    it.copy(
                        plugins = merged,
                        activeOnlinePluginId = activeId,
                        batchPluginStatus = null,
                        toastMessage = "批量导入成功：新增 ${newlyImported.size} 个音源（可点「一键测活」筛选可用源）"
                    )
                }
                persist {
                    copy(
                        plugins = merged,
                        settings = settings.copy(activeOnlinePluginId = activeId)
                    )
                }
                refreshOnlineFromActivePlugin()
            }.onFailure { err ->
                _ui.update {
                    it.copy(
                        batchPluginStatus = null,
                        toastMessage = "导入失败：${err.message}"
                    )
                }
            }
        }
    }

    /**
     * One-tap batch probe: tests all installed sources concurrently, keeps alive ones enabled at top,
     * automatically disables dead sources, and switches active source to the first working one!
     */
    fun batchTestAndFilterPlugins() {
        val current = _ui.value.plugins
        if (current.isEmpty()) {
            _ui.update { it.copy(toastMessage = "请先导入音源") }
            return
        }
        viewModelScope.launch {
            val statusMap = java.util.concurrent.ConcurrentHashMap<String, Boolean>()
            val errorMap = java.util.concurrent.ConcurrentHashMap<String, String>()
            val firstError = java.util.concurrent.atomic.AtomicReference<String?>(null)
            val doneCount = java.util.concurrent.atomic.AtomicInteger(0)
            val semaphore = kotlinx.coroutines.sync.Semaphore(permits = 4)

            // Pass 1: Fast parallel screen (4 workers prevents CPU & shared-server rate-limit contention)
            _ui.update { it.copy(batchPluginStatus = "正在一键测活 (0/${current.size})...") }
            coroutineScope {
                current.map { p ->
                    async(Dispatchers.IO) {
                        semaphore.acquire()
                        try {
                            val (alive, err) = pluginEngine.isPluginAliveDetailed(p, kwTimeoutMs = 8_500L, wyTimeoutMs = 6_500L)
                            statusMap[p.id] = alive
                            if (!alive && !err.isNullOrBlank()) {
                                errorMap[p.id] = err
                                firstError.compareAndSet(null, err)
                            }
                        } finally {
                            semaphore.release()
                            val d = doneCount.incrementAndGet()
                            _ui.update { it.copy(batchPluginStatus = "正在一键测活 ($d/${current.size})...") }
                        }
                    }
                }.awaitAll()
            }

            // Pass 2: Calm low-concurrency re-verify for any source that failed from momentary concurrency/timeout/rate-limit
            val retryList = current.filter { p ->
                statusMap[p.id] != true && (errorMap[p.id].orEmpty().let { e ->
                    !e.contains("未注册") && !e.contains("未实现") && !e.contains("404")
                })
            }
            if (retryList.isNotEmpty()) {
                delay(350L)
                val retrySem = kotlinx.coroutines.sync.Semaphore(permits = 2)
                val retryDone = java.util.concurrent.atomic.AtomicInteger(0)
                _ui.update { it.copy(batchPluginStatus = "正在复核可疑音源 (0/${retryList.size})...") }
                coroutineScope {
                    retryList.map { p ->
                        async(Dispatchers.IO) {
                            retrySem.acquire()
                            try {
                                val (alive, _) = pluginEngine.isPluginAliveDetailed(p, kwTimeoutMs = 11_000L, wyTimeoutMs = 8_500L)
                                if (alive) statusMap[p.id] = true
                            } finally {
                                retrySem.release()
                                val rd = retryDone.incrementAndGet()
                                _ui.update { it.copy(batchPluginStatus = "正在复核可疑音源 ($rd/${retryList.size})...") }
                            }
                        }
                    }.awaitAll()
                }
            }

            val updated = current
                .map { p -> p.copy(enabled = statusMap[p.id] == true) }
                .sortedByDescending { it.enabled }
            val aliveCount = updated.count { it.enabled }
            val deadCount = updated.size - aliveCount
            val bestActiveId = updated.firstOrNull { it.enabled }?.id ?: _ui.value.activeOnlinePluginId

            _ui.update {
                it.copy(
                    plugins = updated,
                    activeOnlinePluginId = bestActiveId,
                    batchPluginStatus = null,
                    toastMessage = if (aliveCount > 0) {
                        "测活完成：$aliveCount 个可用，已自动停用 $deadCount 个失效源"
                    } else {
                        "测活完成：$deadCount 个源暂不可用${firstError.get()?.let { e -> "（$e）" }.orEmpty()}"
                    }
                )
            }
            persist {
                copy(
                    plugins = updated,
                    settings = settings.copy(activeOnlinePluginId = bestActiveId)
                )
            }
            if (aliveCount > 0) refreshOnlineFromActivePlugin()
        }
    }

    fun togglePluginEnabled(pluginId: String) {
        val updated = _ui.value.plugins.map {
            if (it.id == pluginId) it.copy(enabled = !it.enabled) else it
        }
        val activeId = _ui.value.activeOnlinePluginId?.takeIf { id -> updated.any { it.id == id && it.enabled } }
            ?: updated.firstOrNull { it.enabled }?.id
        _ui.update { it.copy(plugins = updated, activeOnlinePluginId = activeId) }
        persist { copy(plugins = updated, settings = settings.copy(activeOnlinePluginId = activeId)) }
        refreshOnlineFromActivePlugin()
    }

    fun deletePlugin(pluginId: String) {
        val updated = _ui.value.plugins.filterNot { it.id == pluginId }
        val nextActive = if (_ui.value.activeOnlinePluginId == pluginId) {
            updated.firstOrNull { it.enabled }?.id
        } else _ui.value.activeOnlinePluginId
        _ui.update { it.copy(plugins = updated, activeOnlinePluginId = nextActive) }
        persist { copy(plugins = updated, settings = settings.copy(activeOnlinePluginId = nextActive)) }
        refreshOnlineFromActivePlugin()
    }

    fun selectActiveOnlinePlugin(pluginId: String) {
        val pluginName = _ui.value.plugins.firstOrNull { it.id == pluginId }?.name
        _ui.update {
            it.copy(
                activeOnlinePluginId = pluginId,
                activeZoneIndex = 0,
                homeSheetStack = if (it.homeSheetStack.lastOrNull() is ActiveSheet.SourcePicker) {
                    it.homeSheetStack.dropLast(1)
                } else it.homeSheetStack,
                toastMessage = pluginName?.let { n -> "已切换至「$n」" }
            )
        }
        persist { copy(settings = settings.copy(activeOnlinePluginId = pluginId)) }
        refreshOnlineFromActivePlugin()
    }

    fun cycleActiveOnlinePlugin() {
        val enabled = _ui.value.plugins.filter { it.enabled }
        if (enabled.size <= 1) {
            openSheet(ActiveSheet.PluginManager)
            return
        }
        val curIdx = enabled.indexOfFirst { it.id == _ui.value.activeOnlinePluginId }.coerceAtLeast(0)
        val next = enabled[(curIdx + 1) % enabled.size]
        selectActiveOnlinePlugin(next.id)
        _ui.update { it.copy(toastMessage = "已切换音源：${next.name}") }
    }

    fun refreshOnlineFromActivePlugin() {
        val plugin = _ui.value.plugins.firstOrNull { it.id == _ui.value.activeOnlinePluginId && it.enabled }
            ?: _ui.value.plugins.firstOrNull { it.enabled }
        if (plugin == null) {
            _ui.update {
                it.copy(
                    onlineZones = emptyList(),
                    onlinePlaylists = emptyList(),
                    onlineCharts = emptyList(),
                    isLoadingOnline = false
                )
            }
            return
        }

        viewModelScope.launch {
            _ui.update { it.copy(isLoadingOnline = true) }
            if (plugin.type == PluginType.LX_SOURCE) {
                val zones = lxCatalog.fetchCategoryTags(plugin.id)
                val playlists = lxCatalog.fetchPlaylistsByTag(zones.firstOrNull()?.id ?: "hot", plugin.id)
                val charts = lxCatalog.fetchHotCharts(plugin.id)
                _ui.update {
                    it.copy(
                        onlineZones = zones,
                        onlinePlaylists = playlists,
                        onlineCharts = charts,
                        activeZoneIndex = 0,
                        isLoadingOnline = false
                    )
                }
            } else {
                // MusicFree plugin with graceful fallback to LX catalog if plugin doesn't implement tags/charts
                val zones = pluginEngine.fetchDynamicZones(plugin).ifEmpty { lxCatalog.fetchCategoryTags(plugin.id) }
                val charts = pluginEngine.fetchTopCharts(plugin).ifEmpty { lxCatalog.fetchHotCharts(plugin.id) }
                val playlists = lxCatalog.fetchPlaylistsByTag(zones.firstOrNull()?.id ?: "hot", plugin.id)
                _ui.update {
                    it.copy(
                        onlineZones = zones,
                        onlinePlaylists = playlists,
                        onlineCharts = charts,
                        activeZoneIndex = 0,
                        isLoadingOnline = false
                    )
                }
            }
        }
    }

    fun selectOnlineZone(index: Int) {
        val zone = _ui.value.onlineZones.getOrNull(index) ?: return
        _ui.update { it.copy(activeZoneIndex = index, isLoadingOnline = true) }
        viewModelScope.launch {
            val playlists = lxCatalog.fetchPlaylistsByTag(zone.id, zone.pluginId)
            _ui.update { it.copy(onlinePlaylists = playlists, isLoadingOnline = false) }
        }
    }

    fun openOnlinePlaylist(playlist: OnlinePlaylist) {
        _ui.update {
            it.copy(
                homeSheetStack = it.homeSheetStack + ActiveSheet.OnlinePlaylistDetail(playlist),
                onlinePlaylistTracks = emptyList(),
                isLoadingPlaylistTracks = true
            )
        }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val tracks = lxCatalog.fetchPlaylistTracks(
                playlistId = playlist.id,
                pluginId = playlist.pluginId,
                sourceKey = playlist.sourceKey
            )
            val waitMore = 390L - (System.currentTimeMillis() - startedAt)
            if (waitMore > 0L) delay(waitMore)
            _ui.update { it.copy(onlinePlaylistTracks = tracks, isLoadingPlaylistTracks = false) }
        }
    }

    fun openOnlineAlbum(album: OnlineAlbum) {
        _ui.update {
            it.copy(
                homeSheetStack = it.homeSheetStack + ActiveSheet.OnlineAlbumDetail(album),
                onlinePlaylistTracks = emptyList(),
                isLoadingPlaylistTracks = true
            )
        }
        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val tracks = lxCatalog.fetchAlbumTracks(
                albumId = album.id,
                pluginId = album.pluginId,
                sourceKey = album.sourceKey
            )
            val waitMore = 390L - (System.currentTimeMillis() - startedAt)
            if (waitMore > 0L) delay(waitMore)
            _ui.update { it.copy(onlinePlaylistTracks = tracks, isLoadingPlaylistTracks = false) }
        }
    }

    // ==================== Fast Concurrent Search (Songs / Albums / Playlists / Local) ====================

    fun updateSearchQuery(query: String) {
        _ui.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.isBlank()) {
            _ui.update {
                it.copy(
                    searchResults = emptyList(),
                    searchAlbums = emptyList(),
                    searchPlaylists = emptyList(),
                    isSearching = false
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            delay(280L)
            performSearchInternal(query.trim(), _ui.value.searchScope)
        }
    }

    fun updateSearchScope(scope: String) {
        _ui.update { it.copy(searchScope = scope) }
        val q = _ui.value.searchQuery.trim()
        if (q.isNotBlank()) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                performSearchInternal(q, scope)
            }
        }
    }

    private suspend fun performSearchInternal(query: String, scope: String) {
        _ui.update { it.copy(isSearching = true) }
        try {
            val enabledPlugins = _ui.value.plugins.filter { it.enabled }
            val activePlugin = enabledPlugins.firstOrNull { it.id == _ui.value.activeOnlinePluginId }
                ?: enabledPlugins.firstOrNull()
            val lxPlugin = activePlugin?.takeIf { it.type == PluginType.LX_SOURCE }
                ?: enabledPlugins.firstOrNull { it.type == PluginType.LX_SOURCE }
            val catalogPluginId = lxPlugin?.id ?: activePlugin?.id ?: "catalog"
            val catalogSources = lxPlugin?.supportedSources.orEmpty()

            val needOnlineSongs = (scope == "全部" || scope == "歌曲") && enabledPlugins.isNotEmpty()
            val needAlbums = (scope == "全部" || scope == "专辑") && enabledPlugins.isNotEmpty()
            val needPlaylists = (scope == "全部" || scope == "歌单") && enabledPlugins.isNotEmpty()
            val needLocal = scope == "全部" || scope == "本地"

            val (tracks, albums, playlists) = coroutineScope {
                val mfJob = if (needOnlineSongs) {
                    val mfPlugins = enabledPlugins.filter { it.type == PluginType.MUSICFREE }
                    if (mfPlugins.isNotEmpty()) {
                        async {
                            mfPlugins.take(3).map { plugin ->
                                async {
                                    withTimeoutOrNull(4500L) {
                                        runCatching { pluginEngine.searchTracks(plugin, query) }.getOrDefault(emptyList())
                                    }.orEmpty()
                                }
                            }.awaitAll().flatten()
                        }
                    } else null
                } else null

                val lxSongsJob = if (needOnlineSongs && lxPlugin != null) {
                    async {
                        withTimeoutOrNull(5000L) {
                            runCatching { lxCatalog.searchTracks(query, lxPlugin.id, lxPlugin.supportedSources) }.getOrDefault(emptyList())
                        }.orEmpty()
                    }
                } else null

                val albumsJob = if (needAlbums) {
                    async {
                        withTimeoutOrNull(5000L) {
                            runCatching { lxCatalog.searchAlbums(query, catalogPluginId, catalogSources) }.getOrDefault(emptyList())
                        }.orEmpty()
                    }
                } else null

                val playlistsJob = if (needPlaylists) {
                    async {
                        withTimeoutOrNull(5000L) {
                            runCatching { lxCatalog.searchPlaylists(query, catalogPluginId, catalogSources) }.getOrDefault(emptyList())
                        }.orEmpty()
                    }
                } else null

                val songList = mutableListOf<Track>()
                mfJob?.let { songList += it.await() }
                lxSongsJob?.let { songList += it.await() }
                if (needLocal) {
                    songList += _ui.value.localTracks.filter {
                        it.title.contains(query, ignoreCase = true) ||
                            it.artist.contains(query, ignoreCase = true) ||
                            it.album.contains(query, ignoreCase = true)
                    }
                }
                Triple(
                    songList.distinctBy { it.id },
                    albumsJob?.await().orEmpty(),
                    playlistsJob?.await().orEmpty()
                )
            }

            _ui.update {
                it.copy(
                    searchResults = tracks,
                    searchAlbums = albums,
                    searchPlaylists = playlists,
                    isSearching = false
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            _ui.update { it.copy(isSearching = false) }
        }
    }

    // ==================== Favorites, Playlists, Settings, Updates ====================

    fun isTrackFavorited(track: Track?): Boolean {
        if (track == null) return false
        return if (track.sourceType == TrackSourceType.RADIO_LIVE || track.sourceType == TrackSourceType.PODCAST_RSS) {
            val stationId = track.id.substringBefore("_ep_")
            stationId in _ui.value.favoriteRadioIds
        } else {
            track.id in _ui.value.favoriteIds
        }
    }

    fun toggleFavorite(track: Track) {
        if (track.sourceType == TrackSourceType.RADIO_LIVE || track.sourceType == TrackSourceType.PODCAST_RSS) {
            val stationId = track.id.substringBefore("_ep_")
            toggleFavoriteRadio(stationId)
            return
        }
        val current = _ui.value.favoriteIds
        val added = track.id !in current
        val updated = if (added) current + track.id else current - track.id
        val cached = (storeCache.cachedTracks + track).distinctBy { it.id }
        _ui.update {
            it.copy(
                favoriteIds = updated,
                toastMessage = if (added) "已加入红心收藏" else "已取消红心收藏"
            )
        }
        persist { copy(favoriteIds = updated.toList(), cachedTracks = cached) }
    }

    fun toggleFavoriteRadio(stationId: String) {
        val current = _ui.value.favoriteRadioIds
        val added = stationId !in current
        val updated = if (added) current + stationId else current - stationId
        _ui.update {
            it.copy(
                favoriteRadioIds = updated,
                toastMessage = if (added) "已加入电台收藏" else "已取消电台收藏"
            )
        }
        persist { copy(favoriteRadioIds = updated.toList()) }
    }

    fun removeTrackFromQueue(trackId: String) {
        if (playerController.removeTrackFromQueue(trackId)) {
            val emptyNow = playback.value.queue.isEmpty()
            _ui.update {
                it.copy(
                    playerSheetStack = if (emptyNow) emptyList() else it.playerSheetStack,
                    isNowPlayingOpen = if (emptyNow) false else it.isNowPlayingOpen,
                    toastMessage = "已从播放列表移除"
                )
            }
        }
    }

    fun clearPlayQueue() {
        playerController.clearQueue()
        _ui.update {
            it.copy(
                playerSheetStack = emptyList(),
                isNowPlayingOpen = false,
                toastMessage = "已清空播放列表"
            )
        }
    }

    fun getFavoriteTracks(): List<Track> {
        val allKnown = (_ui.value.localTracks + storeCache.cachedTracks + playback.value.queue).associateBy { it.id }
        return _ui.value.favoriteIds
            .mapNotNull { allKnown[it] }
            .filter { it.sourceType != TrackSourceType.RADIO_LIVE && it.sourceType != TrackSourceType.PODCAST_RSS }
    }

    private fun recordPlayHistory(track: Track) {
        if (track.sourceType == TrackSourceType.RADIO_LIVE) return
        val nextHistory = (listOf(track.id) + storeCache.historyIds.filterNot { it == track.id }).take(200)
        val cached = (listOf(track) + storeCache.cachedTracks.filterNot { it.id == track.id })
        _ui.update { it.copy(historyIds = nextHistory) }
        persist { copy(historyIds = nextHistory, cachedTracks = cached) }
    }

    fun getHistoryTracks(): List<Track> {
        val allKnown = (_ui.value.localTracks + storeCache.cachedTracks + playback.value.queue).associateBy { it.id }
        return _ui.value.historyIds
            .mapNotNull { allKnown[it] }
            .filter { it.sourceType != TrackSourceType.RADIO_LIVE }
    }

    fun removeTrackFromHistory(trackId: String) {
        val updated = _ui.value.historyIds.filterNot { it == trackId }
        _ui.update { it.copy(historyIds = updated, toastMessage = "已删除播放记录") }
        persist { copy(historyIds = updated) }
    }

    fun clearPlayHistory() {
        _ui.update { it.copy(historyIds = emptyList(), toastMessage = "已清空播放历史") }
        persist { copy(historyIds = emptyList()) }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        val pl = UserPlaylist(id = "pl_${UUID.randomUUID().toString().take(8)}", name = name.trim())
        val updated = listOf(pl) + _ui.value.playlists
        _ui.update { it.copy(playlists = updated, toastMessage = "已创建歌单：${pl.name}") }
        persist { copy(playlists = updated) }
    }

    fun createPlaylistAndAddTrack(name: String, track: Track) {
        if (name.isBlank()) return
        val pl = UserPlaylist(
            id = "pl_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            trackIds = listOf(track.id)
        )
        val updated = listOf(pl) + _ui.value.playlists
        val cached = (storeCache.cachedTracks + track).distinctBy { it.id }
        _ui.update {
            it.copy(
                playlists = updated,
                homeSheetStack = if (!it.isNowPlayingOpen) it.homeSheetStack.dropLast(1) else it.homeSheetStack,
                playerSheetStack = if (it.isNowPlayingOpen) it.playerSheetStack.dropLast(1) else it.playerSheetStack,
                toastMessage = "已创建「${pl.name}」并加入：${track.title}"
            )
        }
        persist { copy(playlists = updated, cachedTracks = cached) }
    }

    fun toggleTrackInPlaylist(playlistId: String, track: Track) {
        val target = _ui.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val alreadyIn = track.id in target.trackIds
        val updated = _ui.value.playlists.map { pl ->
            if (pl.id != playlistId) pl
            else if (alreadyIn) pl.copy(trackIds = pl.trackIds - track.id)
            else pl.copy(trackIds = pl.trackIds + track.id)
        }
        val cached = if (alreadyIn) storeCache.cachedTracks else (storeCache.cachedTracks + track).distinctBy { it.id }
        _ui.update {
            it.copy(
                playlists = updated,
                toastMessage = if (alreadyIn) "已从「${target.name}」移出" else "已添加到歌单「${target.name}」"
            )
        }
        persist { copy(playlists = updated, cachedTracks = cached) }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        val target = _ui.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val updated = _ui.value.playlists.map { pl ->
            if (pl.id == playlistId) pl.copy(trackIds = pl.trackIds - trackId) else pl
        }
        _ui.update { it.copy(playlists = updated, toastMessage = "已从「${target.name}」移出") }
        persist { copy(playlists = updated) }
    }

    fun deletePlaylist(playlistId: String) {
        val target = _ui.value.playlists.firstOrNull { it.id == playlistId } ?: return
        val updated = _ui.value.playlists.filterNot { it.id == playlistId }
        _ui.update {
            it.copy(
                playlists = updated,
                homeSheetStack = it.homeSheetStack.filterNot { s ->
                    s is ActiveSheet.UserPlaylistDetail && s.playlistId == playlistId
                },
                toastMessage = "已删除歌单：${target.name}"
            )
        }
        persist { copy(playlists = updated) }
    }

    fun getTracksForUserPlaylist(playlistId: String): List<Track> {
        val pl = _ui.value.playlists.firstOrNull { it.id == playlistId } ?: return emptyList()
        val allKnown = (_ui.value.localTracks + storeCache.cachedTracks + playback.value.queue).associateBy { it.id }
        return pl.trackIds.mapNotNull { allKnown[it] }
    }

    fun setThemeMode(mode: ThemeMode) {
        val updated = _ui.value.settings.copy(themeMode = mode)
        _ui.update { it.copy(settings = updated) }
        persist { copy(settings = updated) }
    }

    fun setEqPreset(preset: EqPreset) {
        playerController.applyEqualizerPreset(preset)
        val updated = _ui.value.settings.copy(eqPreset = preset)
        _ui.update { it.copy(settings = updated) }
        persist { copy(settings = updated) }
    }

    fun clearCache() {
        viewModelScope.launch {
            storage.clearAudioCache()
            _ui.update { it.copy(cacheSizeMb = storage.getAudioCacheSizeMb(), toastMessage = "已清空边听边存缓存") }
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    isCheckingUpdate = true,
                    downloadedUpdateApkPath = null,
                    updateDownloadProgress = null
                )
            }
            val result = AppUpdateChecker.checkForUpdates(_ui.value.settings.updateCheckUrl)
            _ui.update { it.copy(isCheckingUpdate = false, updateResult = result, toastMessage = result.message) }
        }
    }

    fun startUpdateDownload() {
        val upd = _ui.value.updateResult ?: return
        val url = upd.downloadUrl ?: return
        if (updateDownloadJob?.isActive == true) return
        updateDownloadJob = viewModelScope.launch {
            _ui.update {
                it.copy(
                    updateDownloadProgress = 0,
                    downloadedUpdateApkPath = null,
                    toastMessage = "开始在应用内下载 v${upd.latestVersion}..."
                )
            }
            val file = AppUpdateChecker.downloadApk(
                context = getApplication(),
                primaryUrl = url,
                version = upd.latestVersion,
                onProgress = { pct ->
                    _ui.update { s -> s.copy(updateDownloadProgress = pct) }
                }
            )
            if (file != null && file.exists()) {
                _ui.update {
                    it.copy(
                        updateDownloadProgress = null,
                        downloadedUpdateApkPath = file.absolutePath,
                        toastMessage = "新版本 v${upd.latestVersion} 下载完成，请点击「立即安装」"
                    )
                }
            } else {
                _ui.update {
                    it.copy(
                        updateDownloadProgress = null,
                        toastMessage = "下载失败，请检查网络后重试"
                    )
                }
            }
        }
    }

    fun buildBackupJson(): String = storage.serializeBackup(storeCache)

    fun notifyBackupExported(ok: Boolean, autoSyncUri: String? = null) {
        if (ok && !autoSyncUri.isNullOrBlank()) {
            val updatedSettings = _ui.value.settings.copy(autoBackupUri = autoSyncUri)
            storeCache = storeCache.copy(settings = updatedSettings)
            viewModelScope.launch { storage.save(storeCache) }
            _ui.update {
                it.copy(
                    settings = updatedSettings,
                    toastMessage = "已导出并开启自动同步，后续收藏/歌单变更将自动更新该文件"
                )
            }
        } else {
            _ui.update {
                it.copy(toastMessage = if (ok) "备份已导出，重装或换机后可一键恢复" else "导出备份失败")
            }
        }
    }

    /** Event-driven debounced auto-backup: ONLY runs when user modifies library data (ZERO idle battery drain). */
    private fun scheduleAutoBackup() {
        val uriStr = storeCache.settings.autoBackupUri ?: return
        autoBackupJob?.cancel()
        autoBackupJob = viewModelScope.launch(Dispatchers.IO) {
            delay(1500L)
            val snapshotJson = storage.serializeBackup(storeCache)
            val ok = runCatching {
                val uri = Uri.parse(uriStr)
                getApplication<Application>().contentResolver
                    .openOutputStream(uri, "wt")
                    ?.bufferedWriter(Charsets.UTF_8)
                    ?.use { it.write(snapshotJson) }
                    ?: error("Stream unavailable")
                true
            }.getOrDefault(false)
            // If user deleted/moved the external backup file, cleanly detach URI without crashing
            if (!ok) {
                val cleared = storeCache.settings.copy(autoBackupUri = null)
                storeCache = storeCache.copy(settings = cleared)
                storage.save(storeCache)
                _ui.update { it.copy(settings = cleared) }
            }
        }
    }

    fun restoreBackupJson(raw: String) {
        viewModelScope.launch {
            val parsed = storage.parseBackup(raw)
            if (parsed == null) {
                _ui.update { it.copy(toastMessage = "备份文件格式无效") }
                return@launch
            }
            val mergedFavs = (storeCache.favoriteIds + parsed.favoriteIds).distinct()
            val mergedRadioFavs = (storeCache.favoriteRadioIds + parsed.favoriteRadioIds).distinct()
            val mergedHistory = (parsed.historyIds + storeCache.historyIds).distinct().take(200)
            val mergedCached = (parsed.cachedTracks + storeCache.cachedTracks).distinctBy { it.id }
            val mergedPlaylists = (parsed.playlists + storeCache.playlists).distinctBy { it.id }
            val mergedPlugins = dedupePlugins(parsed.plugins + storeCache.plugins)
            val mergedRadios = (parsed.customRadios + storeCache.customRadios).distinctBy { it.streamUrl }
            val activeId = parsed.settings.activeOnlinePluginId
                ?: mergedPlugins.firstOrNull { it.enabled }?.id

            storeCache = storeCache.copy(
                settings = parsed.settings.copy(
                    activeOnlinePluginId = activeId,
                    autoBackupUri = storeCache.settings.autoBackupUri
                ),
                favoriteIds = mergedFavs,
                favoriteRadioIds = mergedRadioFavs,
                historyIds = mergedHistory,
                cachedTracks = mergedCached,
                playlists = mergedPlaylists,
                plugins = mergedPlugins,
                customRadios = mergedRadios
            )
            storage.save(storeCache)
            _ui.update {
                it.copy(
                    settings = storeCache.settings,
                    favoriteIds = mergedFavs.toSet(),
                    favoriteRadioIds = mergedRadioFavs.toSet(),
                    historyIds = mergedHistory,
                    playlists = mergedPlaylists,
                    plugins = mergedPlugins,
                    customRadios = mergedRadios,
                    activeOnlinePluginId = activeId,
                    toastMessage = "已恢复：${mergedFavs.size} 首收藏 · ${mergedPlaylists.size} 个歌单 · ${mergedPlugins.size} 个音源"
                )
            }
            if (activeId != null) refreshOnlineFromActivePlugin()
        }
    }

    fun openNowPlaying() = _ui.update { it.copy(isNowPlayingOpen = true) }

    fun closeNowPlaying() = _ui.update {
        it.copy(isNowPlayingOpen = false, playerSheetStack = emptyList())
    }

    /** Pushes a sheet onto whichever layer is currently active (Home layer OR Now Playing layer). */
    fun openSheet(sheet: ActiveSheet) {
        if (sheet is ActiveSheet.None) return
        _ui.update { s ->
            if (s.isNowPlayingOpen) {
                val next = if (s.playerSheetStack.lastOrNull() == sheet) s.playerSheetStack else s.playerSheetStack + sheet
                s.copy(playerSheetStack = next)
            } else {
                val next = if (s.homeSheetStack.lastOrNull() == sheet) s.homeSheetStack else s.homeSheetStack + sheet
                s.copy(homeSheetStack = next)
            }
        }
    }

    /** Pops ONLY the topmost sheet of the active layer so Back always returns strictly one level! */
    fun popTopSheet() {
        _ui.update { s ->
            when {
                s.playerSheetStack.isNotEmpty() -> s.copy(playerSheetStack = s.playerSheetStack.dropLast(1))
                s.isNowPlayingOpen -> s.copy(isNowPlayingOpen = false)
                s.homeSheetStack.isNotEmpty() -> s.copy(homeSheetStack = s.homeSheetStack.dropLast(1))
                else -> s
            }
        }
    }

    fun popHomeSheet() = _ui.update { it.copy(homeSheetStack = it.homeSheetStack.dropLast(1)) }
    fun popPlayerSheet() = _ui.update { it.copy(playerSheetStack = it.playerSheetStack.dropLast(1)) }
    fun consumeToast() = _ui.update { it.copy(toastMessage = null) }

    private fun scheduleSessionSave() {
        if (!isStoreLoaded) return
        sessionSaveJob?.cancel()
        sessionSaveJob = viewModelScope.launch {
            delay(350L)
            savePlaybackSessionAsync()
        }
    }

    private suspend fun savePlaybackSessionAsync() {
        if (!isStoreLoaded) return
        val snap = playerController.snapshotSession()
        if (snap == storeCache.lastPlayback) return
        storeCache = storeCache.copy(lastPlayback = snap)
        storage.save(storeCache)
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        isInForeground = inForeground
        playerController.setAppForeground(inForeground)
        if (inForeground && cloudSync.getAccount() != null) {
            viewModelScope.launch { performCloudSync(mode = "pull", showFeedback = false) }
            startCloudForegroundPullLoop()
        } else if (!inForeground) {
            cloudPullLoopJob?.cancel()
            cloudPullLoopJob = null
        }
    }

    private fun startCloudForegroundPullLoop() {
        cloudPullLoopJob?.cancel()
        cloudPullLoopJob = viewModelScope.launch {
            while (isInForeground && cloudSync.getAccount() != null) {
                delay(12_000L)
                val acc = cloudSync.getAccount()
                if (isInForeground && acc != null && acc.lastSyncedAtMs > 0L && _ui.value.pendingCloudSyncChoice == null && !_ui.value.isCloudSyncing) {
                    performCloudSync(mode = "pull", showFeedback = false)
                }
            }
        }
    }

    fun savePlaybackSessionNow() {
        if (!isStoreLoaded) return
        val snap = playerController.snapshotSession()
        if (snap == storeCache.lastPlayback) return
        storeCache = storeCache.copy(lastPlayback = snap)
        storage.saveNow(storeCache)
    }

    private fun persist(transform: PersistedStore.() -> PersistedStore) {
        storeCache = storeCache.transform()
        viewModelScope.launch { storage.save(storeCache) }
        scheduleAutoBackup()
        scheduleCloudPush()
    }

    private fun scheduleCloudPush() {
        if (cloudSync.getAccount() == null) return
        cloudPushJob?.cancel()
        cloudPushJob = viewModelScope.launch {
            delay(2_200L)
            performCloudSync(mode = "push", showFeedback = false)
        }
    }

    fun clearCloudAuthError() {
        _ui.update { it.copy(cloudAuthError = null) }
    }

    fun cloudSignIn(account: String, password: String) {
        if (_ui.value.isCloudAuthBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(isCloudAuthBusy = true, cloudAuthError = null) }
            val res = cloudSync.signIn(account, password)
            if (!res.ok || res.account == null) {
                _ui.update { it.copy(isCloudAuthBusy = false, cloudAuthError = res.error ?: "登录失败") }
                return@launch
            }
            _ui.update { it.copy(isCloudAuthBusy = false, cloudAccount = res.account, cloudAuthError = null) }
            val inspect = cloudSync.inspectConflict(storeCache)
            if (inspect.ok && inspect.hasCloudData && inspect.hasLocalData) {
                // Both local and cloud have data -> ask user whether to merge or overwrite local with cloud!
                _ui.update {
                    it.copy(
                        pendingCloudSyncChoice = CloudSyncChoicePrompt(
                            displayName = res.account.displayName,
                            localStats = inspect.localStats,
                            cloudStats = inspect.cloudStats
                        )
                    )
                }
                return@launch
            }
            val syncMode = if (inspect.ok && inspect.hasCloudData) "overwrite" else "push"
            performCloudSync(mode = syncMode, showFeedback = true, greeting = "欢迎回来，${res.account.displayName}")
            startCloudForegroundPullLoop()
        }
    }

    fun resolveCloudSyncChoice(mergeWithLocal: Boolean) {
        val prompt = _ui.value.pendingCloudSyncChoice ?: return
        _ui.update { it.copy(pendingCloudSyncChoice = null) }
        viewModelScope.launch {
            val mode = if (mergeWithLocal) "merge" else "overwrite"
            val msg = if (mergeWithLocal) {
                "已将本地与云端合并去重（${prompt.displayName}）"
            } else {
                "已以云端数据覆盖本地（${prompt.displayName}）"
            }
            performCloudSync(mode = mode, showFeedback = true, greeting = msg)
            startCloudForegroundPullLoop()
        }
    }

    fun cloudSignUp(account: String, password: String) {
        if (_ui.value.isCloudAuthBusy) return
        viewModelScope.launch {
            _ui.update { it.copy(isCloudAuthBusy = true, cloudAuthError = null) }
            val res = cloudSync.signUp(account, password)
            if (!res.ok || res.account == null) {
                _ui.update { it.copy(isCloudAuthBusy = false, cloudAuthError = res.error ?: "注册失败") }
                return@launch
            }
            _ui.update { it.copy(isCloudAuthBusy = false, cloudAccount = res.account, cloudAuthError = null) }
            performCloudSync(mode = "push", showFeedback = true, greeting = "注册成功，${res.account.displayName}")
            startCloudForegroundPullLoop()
        }
    }

    fun cloudSignOut() {
        cloudPushJob?.cancel()
        cloudPullLoopJob?.cancel()
        cloudSync.signOut()
        _ui.update { it.copy(cloudAccount = null, isCloudSyncing = false, cloudAuthError = null, toastMessage = "已退出云账号") }
    }

    fun cloudSyncNow() {
        if (_ui.value.isCloudSyncing) return
        viewModelScope.launch {
            performCloudSync(mode = "auto", showFeedback = true)
        }
    }

    private suspend fun performCloudSync(mode: String, showFeedback: Boolean, greeting: String? = null) {
        if (mode != "pull") _ui.update { it.copy(isCloudSyncing = true) }
        val res = cloudSync.syncStore(storeCache, mode, ::dedupePlugins)
        if (res.action == "noop") {
            if (mode != "pull") _ui.update { it.copy(isCloudSyncing = false) }
            return
        }
        if (!res.ok) {
            _ui.update {
                it.copy(
                    isCloudSyncing = false,
                    cloudAccount = res.account ?: it.cloudAccount,
                    toastMessage = if (showFeedback) (res.error ?: "云同步失败") else it.toastMessage
                )
            }
            return
        }
        val nextStore = res.store
        if (nextStore != null && (res.action == "pulled" || res.action == "merged")) {
            storeCache = nextStore
            storage.save(storeCache)
            val activeId = storeCache.settings.activeOnlinePluginId
                ?: storeCache.plugins.firstOrNull { it.enabled }?.id
            _ui.update {
                it.copy(
                    settings = storeCache.settings,
                    favoriteIds = storeCache.favoriteIds.toSet(),
                    favoriteRadioIds = storeCache.favoriteRadioIds.toSet(),
                    historyIds = storeCache.historyIds,
                    playlists = storeCache.playlists,
                    plugins = storeCache.plugins,
                    customRadios = storeCache.customRadios,
                    activeOnlinePluginId = activeId,
                    cloudAccount = res.account,
                    isCloudSyncing = false,
                    toastMessage = if (showFeedback) {
                        if (greeting != null) "$greeting（已同步云端数据）" else "已同步云端最新数据"
                    } else it.toastMessage
                )
            }
            if (activeId != null && _ui.value.onlineCharts.isEmpty()) {
                refreshOnlineFromActivePlugin()
            }
        } else {
            _ui.update {
                it.copy(
                    cloudAccount = res.account,
                    isCloudSyncing = false,
                    toastMessage = if (showFeedback) {
                        if (greeting != null) "$greeting（已同步至云端）" else "已同步至云端"
                    } else it.toastMessage
                )
            }
        }
    }

    override fun onCleared() {
        savePlaybackSessionNow()
        playerController.release()
        super.onCleared()
    }
}
