package com.mk.music.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mk.music.BuildConfig
import com.mk.music.data.model.EqPreset
import com.mk.music.data.model.OnlineAlbum
import com.mk.music.data.model.OnlinePlaylist
import com.mk.music.data.model.PluginType
import com.mk.music.data.model.PodcastSearchResult
import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioEpisode
import com.mk.music.data.model.RadioStation
import com.mk.music.data.model.ThemeMode
import com.mk.music.data.model.Track
import com.mk.music.data.model.TrackSourceType
import com.mk.music.ui.ActiveSheet
import com.mk.music.ui.MkUiState
import com.mk.music.ui.components.ArtworkImage
import com.mk.music.ui.components.BorderlessFrostedBox
import com.mk.music.ui.components.RadioCardArtBackdrop
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.components.formatDuration
import com.mk.music.ui.theme.LocalMkColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.launch

/** Lightweight playback snapshot for sheets — completely isolated from 350ms progress ticks! */
data class SheetPlaybackSnapshot(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val sleepTimerRemainingSec: Int = 0
)

private data class SheetLayerEntry(val key: String, val sheet: ActiveSheet)

private fun sheetLayerKey(sheet: ActiveSheet): String = when (sheet) {
    ActiveSheet.None -> "none"
    ActiveSheet.Search -> "search"
    ActiveSheet.Settings -> "settings"
    ActiveSheet.SourcePicker -> "source_picker"
    ActiveSheet.PluginManager -> "plugin_manager"
    ActiveSheet.RadioImport -> "radio_import"
    ActiveSheet.MorePlayerActions -> "more_actions"
    ActiveSheet.Queue -> "queue"
    ActiveSheet.Favorites -> "favorites"
    ActiveSheet.PlayHistory -> "play_history"
    ActiveSheet.Playlists -> "playlists"
    is ActiveSheet.PodcastEpisodes -> "podcast_${sheet.station.id}"
    is ActiveSheet.ChartDetail -> "chart_${sheet.chart.id}"
    is ActiveSheet.OnlinePlaylistDetail -> "playlist_${sheet.playlist.id}"
    is ActiveSheet.OnlineAlbumDetail -> "album_${sheet.album.id}"
    is ActiveSheet.AddToPlaylist -> "add_to_pl_${sheet.track.id}"
    is ActiveSheet.UserPlaylistDetail -> "user_pl_${sheet.playlistId}"
}

/**
 * Unified, 120fps GPU-accelerated, interruptible multi-layer bottom sheet stack:
 * - Every sheet in [sheetStack] animates independently (e.g. AlbumDetail slides smoothly over Search
 *   and glides off revealing Search already intact underneath — ZERO snap, ZERO double bounce!)
 * - Driven strictly in Draw/GPU phase (`drawBehind` + `graphicsLayer { translationY }`) for ZERO
 *   per-frame Compose recompositions.
 * - Immediately click-through & interruptible the millisecond dismiss begins!
 */
@Composable
fun OverlaySheetStackContainer(
    sheetStack: List<ActiveSheet>,
    ui: MkUiState,
    playback: SheetPlaybackSnapshot,
    favoriteTracks: List<Track>,
    historyTracks: List<Track>,
    onToggleFavorite: (Track) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onRemoveFromHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onUpdateSearchScope: (String) -> Unit,
    onOpenOnlineAlbum: (OnlineAlbum) -> Unit,
    onOpenOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onAddToQueueAndPlay: (Track) -> Unit,
    onEnqueueWithoutPlaying: (Track) -> Unit,
    onReplaceQueue: (List<Track>) -> Unit,
    hazeState: HazeState? = null,
    onPlayPodcastEpisode: (RadioEpisode, List<RadioEpisode>) -> Unit,
    onPickPluginFile: () -> Unit,
    onImportPluginUrl: (String) -> Unit,
    onTogglePlugin: (String) -> Unit,
    onDeletePlugin: (String) -> Unit,
    onSelectPlugin: (String) -> Unit,
    onTestPlugin: (com.mk.music.data.model.InstalledPlugin) -> Unit,
    onBatchTestPlugins: () -> Unit,
    onAddCustomRadio: (String, String, RadioCategory, Boolean) -> Unit,
    onPlayRadioStation: (RadioStation) -> Unit,
    onRemoveCustomRadio: (String) -> Unit,
    onSearchOnlinePodcasts: (String) -> Unit,
    onToggleSubscribePodcast: (PodcastSearchResult, RadioCategory?) -> Unit,
    onPreviewOnlinePodcast: (PodcastSearchResult) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onToggleTrackInPlaylist: (String, Track) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    getUserPlaylistTracks: (String) -> List<Track>,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetEqPreset: (EqPreset) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onClearCache: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCloudSignIn: (String, String) -> Unit,
    onCloudSignUp: (String, String) -> Unit,
    onCloudSignOut: () -> Unit,
    onCloudSyncNow: () -> Unit,
    onClearCloudAuthError: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit
) {
    val renderedEntries = remember { mutableStateListOf<SheetLayerEntry>() }
    val activeKeys = remember(sheetStack) { sheetStack.map(::sheetLayerKey).toSet() }
    val topActiveKey = sheetStack.lastOrNull()?.let(::sheetLayerKey)

    // Synchronize active stack entries synchronously so Frame 0 already renders the incoming sheet
    sheetStack.forEach { s ->
        val k = sheetLayerKey(s)
        val idx = renderedEntries.indexOfFirst { it.key == k }
        if (idx < 0) {
            renderedEntries.add(SheetLayerEntry(k, s))
        } else if (renderedEntries[idx].sheet != s) {
            renderedEntries[idx] = SheetLayerEntry(k, s)
        }
    }

    if (renderedEntries.isEmpty()) return

    Box(modifier = Modifier.fillMaxSize()) {
        renderedEntries.forEachIndexed { layerIdx, entry ->
            key(entry.key) {
                val isPresent = entry.key in activeKeys
                val isTopActive = isPresent && entry.key == topActiveKey
                val isCoveredByAnother = isPresent && !isTopActive
                val maxScrim = if (layerIdx == 0) 0.40f else 0.16f

                AnimatedSheetLayer(
                    layerKey = entry.key,
                    isPresent = isPresent,
                    isTopActive = isTopActive,
                    isCovered = isCoveredByAnother,
                    maxScrimAlpha = maxScrim,
                    hazeState = hazeState,
                    onDismiss = onDismiss,
                    onExited = {
                        if (entry.key !in activeKeys) {
                            renderedEntries.removeAll { it.key == entry.key }
                        }
                    }
                ) {
                    SheetContentRouter(
                        activeContent = entry.sheet,
                        ui = ui,
                        playback = playback,
                        favoriteTracks = favoriteTracks,
                        historyTracks = historyTracks,
                        onToggleFavorite = onToggleFavorite,
                        onRemoveFromQueue = onRemoveFromQueue,
                        onRemoveFromHistory = onRemoveFromHistory,
                        onClearHistory = onClearHistory,
                        onDismiss = onDismiss,
                        onOpenSheet = onOpenSheet,
                        onUpdateSearchQuery = onUpdateSearchQuery,
                        onUpdateSearchScope = onUpdateSearchScope,
                        onOpenOnlineAlbum = onOpenOnlineAlbum,
                        onOpenOnlinePlaylist = onOpenOnlinePlaylist,
                        onPlayTrack = onPlayTrack,
                        onAddToQueueAndPlay = onAddToQueueAndPlay,
                        onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                        onReplaceQueue = onReplaceQueue,
                        onPlayPodcastEpisode = onPlayPodcastEpisode,
                        onPickPluginFile = onPickPluginFile,
                        onImportPluginUrl = onImportPluginUrl,
                        onTogglePlugin = onTogglePlugin,
                        onDeletePlugin = onDeletePlugin,
                        onSelectPlugin = onSelectPlugin,
                        onTestPlugin = onTestPlugin,
                        onBatchTestPlugins = onBatchTestPlugins,
                        onAddCustomRadio = onAddCustomRadio,
                        onPlayRadioStation = onPlayRadioStation,
                        onRemoveCustomRadio = onRemoveCustomRadio,
                        onSearchOnlinePodcasts = onSearchOnlinePodcasts,
                        onToggleSubscribePodcast = onToggleSubscribePodcast,
                        onPreviewOnlinePodcast = onPreviewOnlinePodcast,
                        onCreatePlaylist = onCreatePlaylist,
                        onCreatePlaylistAndAdd = onCreatePlaylistAndAdd,
                        onToggleTrackInPlaylist = onToggleTrackInPlaylist,
                        onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist,
                        onDeletePlaylist = onDeletePlaylist,
                        getUserPlaylistTracks = getUserPlaylistTracks,
                        onSetThemeMode = onSetThemeMode,
                        onSetEqPreset = onSetEqPreset,
                        onSetSleepTimer = onSetSleepTimer,
                        onClearQueue = onClearQueue,
                        onClearCache = onClearCache,
                        onExportBackup = onExportBackup,
                        onImportBackup = onImportBackup,
                        onCloudSignIn = onCloudSignIn,
                        onCloudSignUp = onCloudSignUp,
                        onCloudSignOut = onCloudSignOut,
                        onCloudSyncNow = onCloudSyncNow,
                        onClearCloudAuthError = onClearCloudAuthError,
                        onCheckUpdates = onCheckUpdates,
                        onDownloadUpdate = onDownloadUpdate,
                        onOpenUpdateUrl = onOpenUpdateUrl
                    )
                }
            }
        }
    }
}

@Composable
private fun AnimatedSheetLayer(
    layerKey: String,
    isPresent: Boolean,
    isTopActive: Boolean,
    isCovered: Boolean,
    maxScrimAlpha: Float,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    onExited: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = LocalMkColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val defaultHeightPx = with(density) { 460.dp.toPx() }

    // Stored in plain holders — NEVER read in composition to avoid per-frame recompositions!
    val heightHolder = remember { floatArrayOf(defaultHeightPx) }
    val exitVelocityHolder = remember { floatArrayOf(0f) }

    // Normalized GPU progress: 0f = flush offscreen bottom, 1f = fully open
    val progress = remember { Animatable(0f) }
    val recessScale by animateFloatAsState(
        targetValue = if (isCovered) 0.965f else 1f,
        animationSpec = spring(dampingRatio = 0.9f, stiffness = 420f),
        label = "sheet_recess_scale"
    )

    // Unified physics spring — automatically interrupts & smoothly reverses if reopened mid-exit!
    LaunchedEffect(isPresent) {
        if (isPresent) {
            exitVelocityHolder[0] = 0f
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
            )
        } else {
            keyboardController?.hide()
            val v = exitVelocityHolder[0]
            exitVelocityHolder[0] = 0f
            progress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 500f),
                initialVelocity = v
            )
            onExited()
        }
    }

    fun triggerDismiss(flingVelocityY: Float = 0f) {
        val h = heightHolder[0].coerceAtLeast(240f)
        exitVelocityHolder[0] = if (flingVelocityY > 0f) -(flingVelocityY / h).coerceIn(0f, 8f) else 0f
        keyboardController?.hide()
        onDismiss()
    }

    fun settleAfterDrag(velocityY: Float = 0f) {
        val h = heightHolder[0].coerceAtLeast(240f)
        val draggedPx = (1f - progress.value) * h
        if (draggedPx > dismissThresholdPx || velocityY > 750f) {
            triggerDismiss(velocityY)
        } else {
            scope.launch {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
                )
            }
        }
    }

    val sheetNestedScroll = remember(layerKey) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < 0f && progress.value < 1f) {
                    val h = heightHolder[0].coerceAtLeast(240f)
                    val curDrag = (1f - progress.value) * h
                    val nextDrag = (curDrag + available.y).coerceAtLeast(0f)
                    val consumed = nextDrag - curDrag
                    scope.launch { progress.snapTo((1f - nextDrag / h).coerceIn(0f, 1f)) }
                    return Offset(0f, consumed)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0f && source == NestedScrollSource.UserInput) {
                    val h = heightHolder[0].coerceAtLeast(240f)
                    val curDrag = (1f - progress.value) * h
                    val nextDrag = (curDrag + available.y).coerceAtLeast(0f)
                    scope.launch { progress.snapTo((1f - nextDrag / h).coerceIn(0f, 1f)) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (progress.value < 0.999f) {
                    settleAfterDrag(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // Scrim is 100% click-through the millisecond dismiss begins (ZERO swallowed taps!)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val p = progress.value.coerceIn(0f, 1f)
                if (p > 0.002f) {
                    drawRect(Color.Black.copy(alpha = maxScrimAlpha * p))
                }
            }
            .then(
                if (isTopActive) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { triggerDismiss() }
                    )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        val sheetBackdropModifier = if (hazeState != null) {
            val tintAlpha = if (colors.isDark) 0.74f else 0.80f
            Modifier.hazeChild(
                state = hazeState,
                style = HazeStyle(
                    backgroundColor = colors.background,
                    tint = HazeTint(colors.sheetSurface.copy(alpha = tintAlpha)),
                    blurRadius = 16.dp,
                    noiseFactor = 0f
                )
            )
        } else {
            Modifier.background(colors.sheetSurface)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 610.dp)
                .onSizeChanged { if (it.height > 0) heightHolder[0] = it.height.toFloat() }
                .graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    translationY = (1f - p) * size.height
                    scaleX = recessScale
                    scaleY = recessScale
                    alpha = (p * 5f).coerceIn(0f, 1f)
                }
                .clip(sheetShape)
                .then(sheetBackdropModifier)
                .then(if (isTopActive) Modifier.nestedScroll(sheetNestedScroll) else Modifier)
                .then(
                    if (isTopActive) {
                        Modifier
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .pointerInput(layerKey) {
                                detectVerticalDragGestures(
                                    onVerticalDrag = { _, dragAmount ->
                                        val h = heightHolder[0].coerceAtLeast(240f)
                                        val nextP = (progress.value - dragAmount / h).coerceIn(0f, 1f)
                                        scope.launch { progress.snapTo(nextP) }
                                    },
                                    onDragEnd = { settleAfterDrag() },
                                    onDragCancel = { settleAfterDrag() }
                                )
                            }
                    } else {
                        Modifier
                    }
                )
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 14.dp)
        ) {
            // Pull Handle (tap or swipe down to dismiss immediately)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .then(
                        if (isTopActive) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { triggerDismiss() }
                            )
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.textSoft)
                )
            }

            content()
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SheetContentRouter(
    activeContent: ActiveSheet,
    ui: MkUiState,
    playback: SheetPlaybackSnapshot,
    favoriteTracks: List<Track>,
    historyTracks: List<Track>,
    onToggleFavorite: (Track) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    onRemoveFromHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSheet: (ActiveSheet) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onUpdateSearchScope: (String) -> Unit,
    onOpenOnlineAlbum: (OnlineAlbum) -> Unit,
    onOpenOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onPlayTrack: (Track, List<Track>?) -> Unit,
    onAddToQueueAndPlay: (Track) -> Unit,
    onEnqueueWithoutPlaying: (Track) -> Unit,
    onReplaceQueue: (List<Track>) -> Unit,
    onPlayPodcastEpisode: (RadioEpisode, List<RadioEpisode>) -> Unit,
    onPickPluginFile: () -> Unit,
    onImportPluginUrl: (String) -> Unit,
    onTogglePlugin: (String) -> Unit,
    onDeletePlugin: (String) -> Unit,
    onSelectPlugin: (String) -> Unit,
    onTestPlugin: (com.mk.music.data.model.InstalledPlugin) -> Unit,
    onBatchTestPlugins: () -> Unit,
    onAddCustomRadio: (String, String, RadioCategory, Boolean) -> Unit,
    onPlayRadioStation: (RadioStation) -> Unit,
    onRemoveCustomRadio: (String) -> Unit,
    onSearchOnlinePodcasts: (String) -> Unit,
    onToggleSubscribePodcast: (PodcastSearchResult, RadioCategory?) -> Unit,
    onPreviewOnlinePodcast: (PodcastSearchResult) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onCreatePlaylistAndAdd: (String, Track) -> Unit,
    onToggleTrackInPlaylist: (String, Track) -> Unit,
    onRemoveTrackFromPlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    getUserPlaylistTracks: (String) -> List<Track>,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetEqPreset: (EqPreset) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onClearCache: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCloudSignIn: (String, String) -> Unit,
    onCloudSignUp: (String, String) -> Unit,
    onCloudSignOut: () -> Unit,
    onCloudSyncNow: () -> Unit,
    onClearCloudAuthError: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit
) {
    when (activeContent) {
                ActiveSheet.Search -> SearchSheetBody(
                    ui = ui,
                    onQueryChange = onUpdateSearchQuery,
                    onScopeChange = onUpdateSearchScope,
                    onOpenAlbum = onOpenOnlineAlbum,
                    onOpenPlaylist = onOpenOnlinePlaylist,
                    onAddToUserPlaylist = { track -> onOpenSheet(ActiveSheet.AddToPlaylist(track)) },
                    onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                    onPlayTrack = { track ->
                        // Keep Search open underneath Now Playing so returning goes straight back to Search!
                        onAddToQueueAndPlay(track)
                    }
                )

                ActiveSheet.Settings -> SettingsSheetBody(
                    ui = ui,
                    onOpenPlugins = { onOpenSheet(ActiveSheet.PluginManager) },
                    onOpenRadioImport = { onOpenSheet(ActiveSheet.RadioImport) },
                    onSetThemeMode = onSetThemeMode,
                    onClearCache = onClearCache,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onCloudSignIn = onCloudSignIn,
                    onCloudSignUp = onCloudSignUp,
                    onCloudSignOut = onCloudSignOut,
                    onCloudSyncNow = onCloudSyncNow,
                    onClearCloudAuthError = onClearCloudAuthError,
                    onCheckUpdates = onCheckUpdates,
                    onDownloadUpdate = onDownloadUpdate,
                    onOpenUpdateUrl = onOpenUpdateUrl
                )

                ActiveSheet.SourcePicker -> SourcePickerSheetBody(
                    ui = ui,
                    onSelectPlugin = { id ->
                        onSelectPlugin(id)
                    },
                    onTestPlugin = onTestPlugin,
                    onManagePlugins = { onOpenSheet(ActiveSheet.PluginManager) }
                )

                ActiveSheet.PluginManager -> PluginManagerSheetBody(
                    ui = ui,
                    onPickPluginFile = onPickPluginFile,
                    onImportPluginUrl = onImportPluginUrl,
                    onTogglePlugin = onTogglePlugin,
                    onDeletePlugin = onDeletePlugin,
                    onTestPlugin = onTestPlugin,
                    onBatchTestPlugins = onBatchTestPlugins
                )

                ActiveSheet.RadioImport -> RadioImportSheetBody(
                    ui = ui,
                    onAddCustomRadio = onAddCustomRadio,
                    onPlayRadioStation = onPlayRadioStation,
                    onSearchOnlinePodcasts = onSearchOnlinePodcasts,
                    onToggleSubscribePodcast = onToggleSubscribePodcast,
                    onPreviewOnlinePodcast = onPreviewOnlinePodcast
                )

                ActiveSheet.MorePlayerActions -> MorePlayerActionsSheetBody(
                    playback = playback,
                    onAddToUserPlaylist = { track -> onOpenSheet(ActiveSheet.AddToPlaylist(track)) },
                    onSetSleepTimer = onSetSleepTimer,
                    onSetEqPreset = onSetEqPreset
                )

                ActiveSheet.Queue -> TrackListSheetBody(
                    title = "播放队列 · ${playback.queue.size}",
                    tracks = playback.queue,
                    currentId = playback.currentTrack?.id,
                    isLoading = false,
                    onClearAction = if (playback.queue.isNotEmpty()) onClearQueue else null,
                    onAddToUserPlaylist = { t -> onOpenSheet(ActiveSheet.AddToPlaylist(t)) },
                    swipeActionKind = SwipeActionKind.DELETE,
                    onSwipeAction = { t -> onRemoveFromQueue(t.id) },
                    onPlayTrack = { t ->
                        onPlayTrack(t, playback.queue)
                        onDismiss()
                    }
                )

                ActiveSheet.Favorites -> TrackListSheetBody(
                    title = "红心收藏 · ${favoriteTracks.size}",
                    tracks = favoriteTracks,
                    currentId = playback.currentTrack?.id,
                    isLoading = false,
                    onReplaceAll = if (favoriteTracks.isNotEmpty()) {
                        { onReplaceQueue(favoriteTracks) }
                    } else null,
                    onAddToUserPlaylist = { t -> onOpenSheet(ActiveSheet.AddToPlaylist(t)) },
                    onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                    swipeActionKind = SwipeActionKind.UNFAVORITE,
                    onSwipeAction = { t -> onToggleFavorite(t) },
                    onPlayTrack = { t -> onAddToQueueAndPlay(t) }
                )

                ActiveSheet.PlayHistory -> TrackListSheetBody(
                    title = "播放历史 · ${historyTracks.size}",
                    tracks = historyTracks,
                    currentId = playback.currentTrack?.id,
                    isLoading = false,
                    onReplaceAll = if (historyTracks.isNotEmpty()) {
                        { onReplaceQueue(historyTracks) }
                    } else null,
                    onClearAction = if (historyTracks.isNotEmpty()) onClearHistory else null,
                    onAddToUserPlaylist = { t -> onOpenSheet(ActiveSheet.AddToPlaylist(t)) },
                    onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                    swipeActionKind = SwipeActionKind.DELETE,
                    onSwipeAction = { t -> onRemoveFromHistory(t.id) },
                    onPlayTrack = { t -> onAddToQueueAndPlay(t) }
                )

                ActiveSheet.Playlists -> PlaylistsSheetBody(
                    ui = ui,
                    onCreatePlaylist = onCreatePlaylist,
                    onOpenPlaylist = { pl -> onOpenSheet(ActiveSheet.UserPlaylistDetail(pl.id)) },
                    onDeletePlaylist = onDeletePlaylist
                )

                is ActiveSheet.AddToPlaylist -> AddToPlaylistSheetBody(
                    track = activeContent.track,
                    playlists = ui.playlists,
                    onCreateAndAdd = { name -> onCreatePlaylistAndAdd(name, activeContent.track) },
                    onToggleInPlaylist = { plId -> onToggleTrackInPlaylist(plId, activeContent.track) }
                )

                is ActiveSheet.UserPlaylistDetail -> {
                    val pl = ui.playlists.firstOrNull { it.id == activeContent.playlistId }
                    val plTracks = getUserPlaylistTracks(activeContent.playlistId)
                    TrackListSheetBody(
                        title = "${pl?.name ?: "我的歌单"} · ${plTracks.size}",
                        tracks = plTracks,
                        currentId = playback.currentTrack?.id,
                        isLoading = false,
                        onReplaceAll = if (plTracks.isNotEmpty()) {
                            { onReplaceQueue(plTracks) }
                        } else null,
                        onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                        swipeActionKind = SwipeActionKind.DELETE,
                        onSwipeAction = { t -> onRemoveTrackFromPlaylist(activeContent.playlistId, t.id) },
                        onPlayTrack = { t -> onAddToQueueAndPlay(t) }
                    )
                }

                is ActiveSheet.PodcastEpisodes -> PodcastEpisodesSheetBody(
                    station = activeContent.station,
                    episodes = ui.podcastEpisodes,
                    isLoading = ui.isLoadingEpisodes,
                    onPlayEpisode = { ep -> onPlayPodcastEpisode(ep, ui.podcastEpisodes) },
                    onUnsubscribe = if (activeContent.station.isCustom) {
                        { onRemoveCustomRadio(activeContent.station.id) }
                    } else null
                )

                is ActiveSheet.ChartDetail -> TrackListSheetBody(
                    title = activeContent.chart.title,
                    tracks = activeContent.chart.previewTracks,
                    currentId = playback.currentTrack?.id,
                    isLoading = false,
                    onReplaceAll = if (activeContent.chart.previewTracks.isNotEmpty()) {
                        { onReplaceQueue(activeContent.chart.previewTracks) }
                    } else null,
                    onAddToUserPlaylist = { t -> onOpenSheet(ActiveSheet.AddToPlaylist(t)) },
                    onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                    onPlayTrack = { t -> onAddToQueueAndPlay(t) }
                )

                is ActiveSheet.OnlinePlaylistDetail -> TrackListSheetBody(
                    title = activeContent.playlist.title,
                    tracks = ui.onlinePlaylistTracks,
                    currentId = playback.currentTrack?.id,
                    isLoading = ui.isLoadingPlaylistTracks,
                    onReplaceAll = if (ui.onlinePlaylistTracks.isNotEmpty()) {
                        { onReplaceQueue(ui.onlinePlaylistTracks) }
                    } else null,
                    onAddToUserPlaylist = { t -> onOpenSheet(ActiveSheet.AddToPlaylist(t)) },
                    onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                    onPlayTrack = { t -> onAddToQueueAndPlay(t) }
                )

                is ActiveSheet.OnlineAlbumDetail -> TrackListSheetBody(
                    title = "${activeContent.album.title}${if (activeContent.album.artist.isNotBlank()) " · ${activeContent.album.artist}" else ""}",
                    tracks = ui.onlinePlaylistTracks,
                    currentId = playback.currentTrack?.id,
                    isLoading = ui.isLoadingPlaylistTracks,
                    onReplaceAll = if (ui.onlinePlaylistTracks.isNotEmpty()) {
                        { onReplaceQueue(ui.onlinePlaylistTracks) }
                    } else null,
                    onAddToUserPlaylist = { t -> onOpenSheet(ActiveSheet.AddToPlaylist(t)) },
                    onEnqueueWithoutPlaying = onEnqueueWithoutPlaying,
                    onPlayTrack = { t -> onAddToQueueAndPlay(t) }
                )

                ActiveSheet.None -> Unit
            }
}

@Composable
private fun SettingsSheetBody(
    ui: MkUiState,
    onOpenPlugins: () -> Unit,
    onOpenRadioImport: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onClearCache: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onCloudSignIn: (String, String) -> Unit,
    onCloudSignUp: (String, String) -> Unit,
    onCloudSignOut: () -> Unit,
    onCloudSyncNow: () -> Unit,
    onClearCloudAuthError: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onOpenUpdateUrl: (String) -> Unit
) {
    val colors = LocalMkColors.current
    val ctx = LocalContext.current
    val shortThemeLabel: (ThemeMode) -> String = { mode ->
        when (mode) {
            ThemeMode.SYSTEM -> "系统"
            ThemeMode.LIGHT -> "浅色"
            ThemeMode.DARK -> "深色"
        }
    }

    fun launchApkInstaller(apkPath: String) {
        val file = File(apkPath)
        if (!file.exists()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${ctx.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { ctx.startActivity(permIntent) }
            return
        }
        val apkUri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { ctx.startActivity(installIntent) }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Borderless top brand & in-app update header (NO outer card box, NO browser jump!)
        item {
            val upd = ui.updateResult
            val dlPct = ui.updateDownloadProgress
            val readyApk = ui.downloadedUpdateApkPath

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MK音乐",
                            color = colors.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} · 极简纯净无广告",
                            color = colors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.playButtonBg)
                            .bouncyClickable(enabled = dlPct == null) {
                                when {
                                    readyApk != null -> launchApkInstaller(readyApk)
                                    upd != null && upd.hasUpdate && !upd.downloadUrl.isNullOrBlank() -> {
                                        if (upd.downloadUrl.endsWith(".apk", ignoreCase = true)) {
                                            onDownloadUpdate()
                                        } else {
                                            onOpenUpdateUrl(upd.downloadUrl)
                                        }
                                    }
                                    else -> onCheckUpdates()
                                }
                            }
                            .padding(horizontal = 15.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = when {
                                readyApk != null -> "立即安装"
                                dlPct != null -> "下载中 $dlPct%"
                                ui.isCheckingUpdate -> "检查中..."
                                upd == null -> "检查更新"
                                upd.hasUpdate -> "新版本 ${upd.latestVersion}"
                                else -> "已是最新版本"
                            },
                            color = colors.playButtonFg,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Inline download progress bar or ready-to-install reminder banner
                if (dlPct != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.liquidTrack)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((dlPct / 100f).coerceIn(0f, 1f))
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(colors.playButtonBg)
                            )
                        }
                        Text(
                            text = "正在应用内下载 v${upd?.latestVersion.orEmpty()} · $dlPct%",
                            color = colors.textMuted,
                            fontSize = 11.5.sp
                        )
                    }
                } else if (readyApk != null) {
                    BorderlessFrostedBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyClickable(pressedScale = 0.98f) { launchApkInstaller(readyApk) },
                        shape = RoundedCornerShape(18.dp),
                        containerColor = colors.glassElevated,
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "新版本 v${upd?.latestVersion.orEmpty()} 已下载完成",
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "点此安装",
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Minimalist Cloud Account & Cross-Device Auto-Sync Card
        item {
            var authExpanded by remember { mutableStateOf(false) }
            var isRegister by remember { mutableStateOf(false) }
            var accountInput by remember { mutableStateOf("") }
            var passwordInput by remember { mutableStateOf("") }
            var confirmPasswordInput by remember { mutableStateOf("") }
            var showPassword by remember { mutableStateOf(false) }
            var showConfirmPassword by remember { mutableStateOf(false) }
            var localAuthError by remember { mutableStateOf<String?>(null) }
            val acc = ui.cloudAccount

            LaunchedEffect(acc) {
                if (acc != null) {
                    authExpanded = false
                    passwordInput = ""
                    confirmPasswordInput = ""
                    showPassword = false
                    showConfirmPassword = false
                    localAuthError = null
                }
            }

            BorderlessFrostedBox(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                elevation = 0.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (acc != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = acc.displayName,
                                    color = colors.textPrimary,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (ui.isCloudSyncing) "云端同步中..." else "已开启手机/电脑云同步",
                                    color = colors.liveAccent,
                                    fontSize = 11.5.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.playButtonBg)
                                        .bouncyClickable { if (!ui.isCloudSyncing) onCloudSyncNow() }
                                        .padding(horizontal = 13.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = if (ui.isCloudSyncing) "同步中" else "立即同步",
                                        color = colors.playButtonFg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(colors.chipInactive)
                                        .bouncyClickable(onClick = onCloudSignOut)
                                        .padding(horizontal = 13.dp, vertical = 6.dp)
                                ) {
                                    Text("退出", color = colors.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text("云账号同步", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("登录后与电脑端自动同步歌单和音源", color = colors.textMuted, fontSize = 11.5.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (authExpanded) colors.chipInactive else colors.playButtonBg)
                                    .bouncyClickable {
                                        onClearCloudAuthError()
                                        authExpanded = !authExpanded
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = if (authExpanded) "收起" else "登录 / 注册",
                                    color = if (authExpanded) colors.textPrimary else colors.playButtonFg,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (authExpanded) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(false to "登录", true to "注册新账号").forEach { (reg, label) ->
                                    val sel = isRegister == reg
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (sel) colors.chipActiveBg else colors.chipInactive)
                                            .bouncyClickable {
                                                isRegister = reg
                                                localAuthError = null
                                                onClearCloudAuthError()
                                            }
                                            .padding(horizontal = 12.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (sel) colors.chipActiveFg else colors.textMuted,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.chipInactive)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                if (accountInput.isEmpty()) {
                                    Text("用户名（字母/数字）或邮箱", color = colors.textSoft, fontSize = 13.sp)
                                }
                                BasicTextField(
                                    value = accountInput,
                                    onValueChange = { accountInput = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                                    cursorBrush = SolidColor(colors.textPrimary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.chipInactive)
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    if (passwordInput.isEmpty()) {
                                        Text("密码（至少 6 位）", color = colors.textSoft, fontSize = 13.sp)
                                    }
                                    BasicTextField(
                                        value = passwordInput,
                                        onValueChange = {
                                            passwordInput = it
                                            localAuthError = null
                                        },
                                        singleLine = true,
                                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                                        cursorBrush = SolidColor(colors.textPrimary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .bouncyClickable { showPassword = !showPassword },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = if (showPassword) "隐藏密码" else "查看密码",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            if (isRegister) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.chipInactive)
                                        .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (confirmPasswordInput.isEmpty()) {
                                            Text("再次输入密码确认", color = colors.textSoft, fontSize = 13.sp)
                                        }
                                        BasicTextField(
                                            value = confirmPasswordInput,
                                            onValueChange = {
                                                confirmPasswordInput = it
                                                localAuthError = null
                                            },
                                            singleLine = true,
                                            visualTransformation = if (showConfirmPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
                                            cursorBrush = SolidColor(colors.textPrimary),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .bouncyClickable { showConfirmPassword = !showConfirmPassword },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (showConfirmPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = if (showConfirmPassword) "隐藏密码" else "查看密码",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            (localAuthError ?: ui.cloudAuthError)?.let { err ->
                                Text(text = err, color = colors.heartAccent, fontSize = 12.sp)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(colors.playButtonBg)
                                    .bouncyClickable {
                                        if (!ui.isCloudAuthBusy) {
                                            localAuthError = null
                                            if (isRegister) {
                                                if (passwordInput.length < 6) {
                                                    localAuthError = "密码至少需要 6 位"
                                                } else if (passwordInput != confirmPasswordInput) {
                                                    localAuthError = "两次输入的密码不一致"
                                                } else {
                                                    onCloudSignUp(accountInput, passwordInput)
                                                }
                                            } else {
                                                onCloudSignIn(accountInput, passwordInput)
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = when {
                                        ui.isCloudAuthBusy -> "请稍候..."
                                        isRegister -> "注册并登录"
                                        else -> "登录并同步"
                                    },
                                    color = colors.playButtonFg,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            SettingsRowCard(
                title = "音源插件管理",
                value = "已装 ${ui.plugins.size} 个",
                onClick = onOpenPlugins
            )
        }

        item {
            SettingsRowCard(
                title = "添加自定义电台",
                value = "内置 ${ui.builtInRadios.size} + 自定义 ${ui.customRadios.size}",
                onClick = onOpenRadioImport
            )
        }

        // Single-row compact Appearance Theme switcher
        item {
            BorderlessFrostedBox(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                elevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("外观主题", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = ui.settings.themeMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) colors.chipActiveBg else colors.chipInactive)
                                    .bouncyClickable { onSetThemeMode(mode) }
                                    .padding(horizontal = 13.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = shortThemeLabel(mode),
                                    color = if (selected) colors.chipActiveFg else colors.textMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        // One-tap Local Backup & Restore (keeps favorites, playlists, and sources across reinstalls!)
        item {
            BorderlessFrostedBox(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                elevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("数据备份与恢复", color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (ui.settings.autoBackupUri != null) {
                                "自动同步已开启 · 变更时静默更新"
                            } else {
                                "导出一次后，后续变更自动同步"
                            },
                            color = colors.textMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.chipInactive)
                                .bouncyClickable(onClick = onExportBackup)
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text("导出", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.playButtonBg)
                                .bouncyClickable(onClick = onImportBackup)
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text("恢复", color = colors.playButtonFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            val ctx = LocalContext.current
            val pm = remember(ctx) { ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager }
            val isUnrestricted = remember(ctx, ui.homeSheetStack.size) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
                } else true
            }
            SettingsRowCard(
                title = "后台防断播保护",
                value = if (isUnrestricted) "已开启" else "未开启 · 点此设置",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                            data = Uri.parse("package:${ctx.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { ctx.startActivity(intent) }.onFailure {
                            runCatching {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }

        item {
            SettingsRowCard(
                title = "清理边听边存缓存",
                value = "%.1f MB / %d MB".format(ui.cacheSizeMb, ui.settings.maxCacheMb),
                onClick = onClearCache
            )
        }
    }
}

@Composable
private fun SettingsRowCard(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    val colors = LocalMkColors.current
    BorderlessFrostedBox(
        modifier = Modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.98f, onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        elevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(text = value, color = colors.textMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SourcePickerSheetBody(
    ui: MkUiState,
    onSelectPlugin: (String) -> Unit,
    onTestPlugin: (com.mk.music.data.model.InstalledPlugin) -> Unit,
    onManagePlugins: () -> Unit
) {
    val colors = LocalMkColors.current
    val enabledPlugins = ui.plugins.filter { it.enabled }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("切换音源", color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.chipInactive)
                    .bouncyClickable(onClick = onManagePlugins)
                    .padding(horizontal = 13.dp, vertical = 6.dp)
            ) {
                Text("管理 / 导入", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        if (enabledPlugins.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("暂未启用任何音源", color = colors.textMuted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 360.dp)
            ) {
                items(enabledPlugins, key = { it.id }) { plugin ->
                    val isSelected = plugin.id == ui.activeOnlinePluginId
                    BorderlessFrostedBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyClickable(pressedScale = 0.98f) { onSelectPlugin(plugin.id) },
                        shape = RoundedCornerShape(22.dp),
                        containerColor = if (isSelected) colors.glassElevated else colors.glassSurface,
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = plugin.name,
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "当前音源",
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                val platforms = plugin.supportedSources.joinToString(" · ") { it.uppercase() }
                                Text(
                                    text = listOf(
                                        if (plugin.type == PluginType.LX_SOURCE) "洛雪音源" else "MusicFree",
                                        platforms.takeIf { it.isNotBlank() }
                                    ).filterNotNull().joinToString(" | "),
                                    color = colors.textMuted,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.chipInactive)
                                    .bouncyClickable { onTestPlugin(plugin) }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text("测试", color = colors.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PluginManagerSheetBody(
    ui: MkUiState,
    onPickPluginFile: () -> Unit,
    onImportPluginUrl: (String) -> Unit,
    onTogglePlugin: (String) -> Unit,
    onDeletePlugin: (String) -> Unit,
    onTestPlugin: (com.mk.music.data.model.InstalledPlugin) -> Unit,
    onBatchTestPlugins: () -> Unit
) {
    val colors = LocalMkColors.current
    var urlInput by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("音源插件管理", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ui.plugins.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.chipInactive)
                            .bouncyClickable(onClick = onBatchTestPlugins)
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text("一键测活", color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.playButtonBg)
                        .bouncyClickable(onClick = onPickPluginFile)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = colors.playButtonFg, modifier = Modifier.size(14.dp))
                    Text("导入文件", color = colors.playButtonFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Smart Batch Import Box: accepts GitHub repo URL, JSON subscription, or multiple pasted .js URLs!
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(colors.glassSurface)
                .padding(start = 15.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                maxLines = 3,
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp, lineHeight = 18.sp),
                cursorBrush = SolidColor(colors.textPrimary),
                decorationBox = { inner ->
                    if (urlInput.isEmpty()) {
                        Text("粘贴 GitHub 仓库链接 / JSON / 多条 .js 批量导入...", color = colors.textMuted, fontSize = 12.5.sp)
                    }
                    inner()
                },
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.playButtonBg)
                    .bouncyClickable {
                        if (urlInput.isNotBlank()) {
                            onImportPluginUrl(urlInput)
                            urlInput = ""
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text("导入", color = colors.playButtonFg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        if (!ui.batchPluginStatus.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.glassElevated)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = colors.textPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Text(ui.batchPluginStatus, color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
        }

        if (ui.plugins.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "暂未安装音源插件\n支持直接导入洛雪自定义源 .js 或 MusicFree 插件",
                    color = colors.textMuted,
                    fontSize = 12.5.sp,
                    lineHeight = 19.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.heightIn(max = 320.dp)
            ) {
                items(ui.plugins, key = { it.id }) { plugin ->
                    BorderlessFrostedBox(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(plugin.name, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${if (plugin.type == PluginType.LX_SOURCE) "洛雪音源" else "MusicFree"} · v${plugin.version}",
                                    color = colors.textMuted,
                                    fontSize = 11.5.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.chipInactive)
                                    .bouncyClickable { onTestPlugin(plugin) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text("测试", color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                            Switch(
                                checked = plugin.enabled,
                                onCheckedChange = { onTogglePlugin(plugin.id) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.playButtonFg,
                                    checkedTrackColor = colors.playButtonBg
                                )
                            )
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除",
                                tint = colors.textMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .bouncyClickable { onDeletePlugin(plugin.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSheetBody(
    ui: MkUiState,
    onQueryChange: (String) -> Unit,
    onScopeChange: (String) -> Unit,
    onOpenAlbum: (OnlineAlbum) -> Unit,
    onOpenPlaylist: (OnlinePlaylist) -> Unit,
    onAddToUserPlaylist: (Track) -> Unit,
    onEnqueueWithoutPlaying: (Track) -> Unit,
    onPlayTrack: (Track) -> Unit
) {
    val colors = LocalMkColors.current
    val scopes = listOf("全部", "歌曲", "专辑", "歌单", "本地")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(colors.glassSurface)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(19.dp))
            BasicTextField(
                value = ui.searchQuery,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = colors.textPrimary, fontSize = 14.sp),
                cursorBrush = SolidColor(colors.textPrimary),
                decorationBox = { inner ->
                    if (ui.searchQuery.isEmpty()) {
                        Text("搜索歌曲、专辑、歌单或本地音乐...", color = colors.textMuted, fontSize = 14.sp)
                    }
                    inner()
                },
                modifier = Modifier.weight(1f)
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(scopes) { sc ->
                val active = sc == ui.searchScope
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) colors.chipActiveBg else colors.chipInactive)
                        .bouncyClickable { onScopeChange(sc) }
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(sc, color = if (active) colors.chipActiveFg else colors.textMuted, fontSize = 12.5.sp)
                }
            }
        }

        val hasAnyResult = when (ui.searchScope) {
            "专辑" -> ui.searchAlbums.isNotEmpty()
            "歌单" -> ui.searchPlaylists.isNotEmpty()
            "歌曲", "本地" -> ui.searchResults.isNotEmpty()
            else -> ui.searchResults.isNotEmpty() || ui.searchAlbums.isNotEmpty() || ui.searchPlaylists.isNotEmpty()
        }

        if (ui.isSearching) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.textPrimary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
            }
        } else if (ui.searchQuery.isBlank()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSoft, modifier = Modifier.size(28.dp))
                    Text("输入歌名、歌手或专辑开始搜索", color = colors.textMuted, fontSize = 13.sp)
                }
            }
        } else if (ui.searchQuery.isNotBlank() && !hasAnyResult) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    text = if (ui.plugins.none { it.enabled } && ui.searchScope != "本地") {
                        "未启用在线音源，请在设置中导入或开启音源"
                    } else {
                        "未找到相关${if (ui.searchScope == "全部") "内容" else ui.searchScope}，试试换个关键词"
                    },
                    color = colors.textMuted,
                    fontSize = 13.sp
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 390.dp)
            ) {
                // === 1. Albums section (in 全部 preview OR full 专辑 tab) ===
                if (ui.searchScope == "全部" && ui.searchAlbums.isNotEmpty()) {
                    item(key = "sec_albums_hdr") {
                        SearchSectionHeader(title = "专辑", onMore = { onScopeChange("专辑") })
                    }
                    item(key = "sec_albums_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(ui.searchAlbums.take(8), key = { "alb_p_${it.sourceKey}_${it.id}" }) { album ->
                                Column(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .bouncyClickable(pressedScale = 0.96f) { onOpenAlbum(album) }
                                ) {
                                    ArtworkImage(
                                        artworkUri = album.coverUrl,
                                        fallbackSeed = album.title,
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = album.title,
                                        color = colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = album.artist,
                                        color = colors.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else if (ui.searchScope == "专辑") {
                    items(ui.searchAlbums, key = { "alb_${it.sourceKey}_${it.id}" }) { album ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.glassSurface)
                                .bouncyClickable(pressedScale = 0.98f) { onOpenAlbum(album) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = album.coverUrl,
                                fallbackSeed = album.title,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = album.title,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                val meta = listOfNotNull(
                                    album.artist.takeIf { it.isNotBlank() },
                                    album.trackCount.takeIf { it > 0 }?.let { "${it}首" },
                                    album.publishDate.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                Text(meta, color = colors.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = "专辑 · ${album.sourceKey.uppercase()}",
                                color = colors.textSoft,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // === 2. Playlists section (in 全部 preview OR full 歌单 tab) ===
                if (ui.searchScope == "全部" && ui.searchPlaylists.isNotEmpty()) {
                    item(key = "sec_pl_hdr") {
                        SearchSectionHeader(title = "歌单", onMore = { onScopeChange("歌单") })
                    }
                    item(key = "sec_pl_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(ui.searchPlaylists.take(8), key = { "pl_p_${it.sourceKey}_${it.id}" }) { pl ->
                                Column(
                                    modifier = Modifier
                                        .width(104.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .bouncyClickable(pressedScale = 0.96f) { onOpenPlaylist(pl) }
                                ) {
                                    ArtworkImage(
                                        artworkUri = pl.coverUrl,
                                        fallbackSeed = pl.title,
                                        modifier = Modifier
                                            .size(104.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = pl.title,
                                        color = colors.textPrimary,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = pl.subtitle,
                                        color = colors.textMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                } else if (ui.searchScope == "歌单") {
                    items(ui.searchPlaylists, key = { "pl_${it.sourceKey}_${it.id}" }) { pl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.glassSurface)
                                .bouncyClickable(pressedScale = 0.98f) { onOpenPlaylist(pl) }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = pl.coverUrl,
                                fallbackSeed = pl.title,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pl.title,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(pl.subtitle, color = colors.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                text = "歌单 · ${pl.sourceKey.uppercase()}",
                                color = colors.textSoft,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                // === 3. Songs section (全部 / 歌曲 / 本地) ===
                if (ui.searchScope == "全部" || ui.searchScope == "歌曲" || ui.searchScope == "本地") {
                    if (ui.searchScope == "全部" && ui.searchResults.isNotEmpty() && (ui.searchAlbums.isNotEmpty() || ui.searchPlaylists.isNotEmpty())) {
                        item(key = "sec_songs_hdr") {
                            SearchSectionHeader(title = "单曲", onMore = { onScopeChange("歌曲") })
                        }
                    }
                    itemsIndexed(ui.searchResults, key = { idx, t -> "sr_${t.id}_$idx" }) { _, track ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .bouncyClickable(pressedScale = 0.98f) { onPlayTrack(track) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = track.artworkUri,
                                fallbackSeed = track.title,
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val sub = listOfNotNull(
                                    track.artist.takeIf { it.isNotBlank() },
                                    track.album.takeIf { it.isNotBlank() }
                                ).joinToString(" · ")
                                Text(sub, color = colors.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (track.qualityLabel.isNotBlank()) {
                                Text(track.qualityLabel, color = colors.textSoft, fontSize = 11.sp)
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .bouncyClickable(pressedScale = 0.84f) {
                                        onAddToUserPlaylist(track)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                    contentDescription = "收藏到歌单",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(colors.chipInactive)
                                    .bouncyClickable(pressedScale = 0.84f) {
                                        onEnqueueWithoutPlaying(track)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "加入播放列表",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchSectionHeader(
    title: String,
    onMore: () -> Unit
) {
    val colors = LocalMkColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
        Text(
            text = "更多",
            color = colors.textMuted,
            fontSize = 12.sp,
            modifier = Modifier
                .clip(CircleShape)
                .bouncyClickable(onClick = onMore)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun MorePlayerActionsSheetBody(
    playback: SheetPlaybackSnapshot,
    onAddToUserPlaylist: (Track) -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSetEqPreset: (EqPreset) -> Unit
) {
    val colors = LocalMkColors.current
    val track = playback.currentTrack

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (track != null && track.sourceType != TrackSourceType.RADIO_LIVE && track.sourceType != TrackSourceType.PODCAST_RSS) {
            BorderlessFrostedBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyClickable(pressedScale = 0.98f) { onAddToUserPlaylist(track) },
                shape = RoundedCornerShape(22.dp),
                containerColor = colors.glassElevated,
                elevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "添加到我的歌单",
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = track.title,
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.width(120.dp)
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.Timer, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(16.dp))
                Text(
                    text = if (playback.sleepTimerRemainingSec > 0) "定时关闭（剩余 ${playback.sleepTimerRemainingSec / 60} 分）" else "定时关闭",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "关闭", 15 to "15分", 30 to "30分", 60 to "60分").forEach { (min, label) ->
                    val active = (min == 0 && playback.sleepTimerRemainingSec == 0) ||
                        (min > 0 && playback.sleepTimerRemainingSec in ((min - 1) * 60 + 1)..(min * 60))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (active) colors.chipActiveBg else colors.chipInactive)
                            .bouncyClickable { onSetSleepTimer(min) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (active) colors.chipActiveFg else colors.textMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        if (track != null) {
            BorderlessFrostedBox(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), elevation = 0.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("音源信息", color = colors.textMuted, fontSize = 12.5.sp)
                    Text(
                        text = track.qualityLabel.ifBlank {
                            when (track.sourceType) {
                                TrackSourceType.LOCAL -> "本地音频"
                                TrackSourceType.RADIO_LIVE -> "实时电台流"
                                TrackSourceType.PODCAST_RSS -> "RSS 播客"
                                else -> "在线插件音源"
                            }
                        },
                        color = colors.textPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun PodcastEpisodesSheetBody(
    station: RadioStation,
    episodes: List<RadioEpisode>,
    isLoading: Boolean,
    onPlayEpisode: (RadioEpisode) -> Unit,
    onUnsubscribe: (() -> Unit)? = null
) {
    val colors = LocalMkColors.current
    val isXyzRestricted = remember(station.streamUrl) {
        station.streamUrl.contains("xyzfm.space", ignoreCase = true)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = station.name,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val channelDesc = remember(episodes, station.subtitle) {
                    episodes.firstOrNull()?.channelDescription?.takeIf { it.isNotBlank() } ?: station.subtitle
                }
                Text(
                    text = channelDesc,
                    color = colors.textMuted,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onUnsubscribe != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.chipInactive)
                        .bouncyClickable(onClick = onUnsubscribe)
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text("取消订阅", color = colors.textMuted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Crossfade(
            targetState = isLoading,
            animationSpec = tween(220),
            modifier = Modifier.fillMaxWidth().weight(1f),
            label = "podcast_load_fade"
        ) { loading ->
            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.textPrimary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            } else if (episodes.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 20.dp)
                    ) {
                        Text(
                            text = if (isXyzRestricted) {
                                "该播客托管于小宇宙（xyzfm.space），平台开启了 IP 访问限制，国内非官方客户端无法直接拉取单集"
                            } else {
                                "暂未拉取到最新节目，该源可能已关闭公开访问或网络波动"
                            },
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        if (onUnsubscribe != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.chipInactive)
                                    .bouncyClickable(onClick = onUnsubscribe)
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text("从我的电台移除", color = colors.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(episodes, key = { it.id }) { ep ->
                        BorderlessFrostedBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .bouncyClickable(pressedScale = 0.98f) { onPlayEpisode(ep) },
                            shape = RoundedCornerShape(20.dp),
                            elevation = 0.dp
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ep.title, color = colors.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = listOf(ep.pubDate, if (ep.durationMs > 0) formatDuration(ep.durationMs) else "").filter { it.isNotBlank() }.joinToString(" · "),
                                        color = colors.textMuted,
                                        fontSize = 11.5.sp
                                    )
                                }
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioImportSheetBody(
    ui: MkUiState,
    onAddCustomRadio: (String, String, RadioCategory, Boolean) -> Unit,
    onPlayRadioStation: (RadioStation) -> Unit,
    onSearchOnlinePodcasts: (String) -> Unit,
    onToggleSubscribePodcast: (PodcastSearchResult, RadioCategory?) -> Unit,
    onPreviewOnlinePodcast: (PodcastSearchResult) -> Unit
) {
    val colors = LocalMkColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    var mode by remember { mutableStateOf(0) } // 0 = 搜电台与播客, 1 = 手动加链接
    var query by remember { mutableStateOf(ui.podcastSearchQuery) }
    var targetCat by remember { mutableStateOf<RadioCategory?>(null) } // null = 自动归类

    // Manual tab states
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var isRss by remember { mutableStateOf(false) }
    var selectedCat by remember { mutableStateOf(RadioCategory.AI_TECH) }

    // Real-time local FM & podcast station matches (instant 0ms filtering!)
    val localMatches = remember(query, ui.customRadios, ui.builtInRadios, ui.domesticDirectoryRadios) {
        val q = query.trim().lowercase()
        if (q.isBlank()) {
            emptyList()
        } else {
            (ui.customRadios + ui.builtInRadios + ui.domesticDirectoryRadios)
                .distinctBy { it.id }
                .filter { st ->
                    st.name.lowercase().contains(q) ||
                        st.subtitle.lowercase().contains(q) ||
                        st.regionLabel.lowercase().contains(q) ||
                        st.category.label.lowercase().contains(q)
                }
                .take(15)
        }
    }

    // Canonical URL sets for instant "已订阅 / 内置" badge detection
    val subscribedKeys = remember(ui.customRadios) {
        ui.customRadios.map { it.streamUrl.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("?") }.toSet()
    }
    val builtInKeys = remember(ui.builtInRadios) {
        ui.builtInRadios.map { it.streamUrl.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore("?") }.toSet()
    }

    val hotKeywords = remember {
        listOf("交通", "音乐", "AI大模型", "商业财经", "故事", "脱口秀", "历史人文", "助眠")
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header + 2-mode pill toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (mode == 0) "搜电台与播客" else "手动添加源",
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.chipInactive)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(0 to "搜索", 1 to "填链接").forEach { (idx, label) ->
                    val active = mode == idx
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.chipActiveBg else Color.Transparent)
                            .bouncyClickable { mode = idx }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.chipActiveFg else colors.textMuted,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (mode == 0) {
            // Search box + trigger button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    FrostedInputBox(
                        value = query,
                        placeholder = "搜省市电台、FM 频率或全网播客名称",
                        onValueChange = { query = it },
                        imeAction = ImeAction.Search,
                        onSubmit = {
                            keyboard?.hide()
                            onSearchOnlinePodcasts(query)
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.playButtonBg)
                        .bouncyClickable {
                            keyboard?.hide()
                            onSearchOnlinePodcasts(query)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "搜索电台与播客",
                        tint = colors.playButtonFg,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Target category selector (defaults to 自动归类)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "pod_cat_auto") {
                    val active = targetCat == null
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.chipActiveBg else colors.chipInactive)
                            .bouncyClickable { targetCat = null }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text("自动归类", color = if (active) colors.chipActiveFg else colors.textMuted, fontSize = 11.5.sp)
                    }
                }
                items(
                    listOf(
                        RadioCategory.AI_TECH,
                        RadioCategory.NEWS,
                        RadioCategory.CULTURE,
                        RadioCategory.COMEDY,
                        RadioCategory.SLEEP,
                        RadioCategory.CN_MUSIC,
                        RadioCategory.DOMESTIC_FM
                    )
                ) { cat ->
                    val active = targetCat == cat
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.chipActiveBg else colors.chipInactive)
                            .bouncyClickable { targetCat = cat }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(cat.label, color = if (active) colors.chipActiveFg else colors.textMuted, fontSize = 11.5.sp)
                    }
                }
            }

            // Unified Search Body: instant local FM/podcast matches + online podcast directory
            val hasAnyResults = localMatches.isNotEmpty() || ui.podcastSearchResults.isNotEmpty()
            Crossfade(
                targetState = Triple(ui.isSearchingPodcasts && localMatches.isEmpty(), !hasAnyResults, query.isBlank()),
                animationSpec = tween(180),
                modifier = Modifier.fillMaxWidth().weight(1f),
                label = "podcast_search_fade"
            ) { (onlyLoading, noResults, blankQuery) ->
                when {
                    onlyLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = colors.textPrimary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                                Text("正在搜索全网公开播客...", color = colors.textMuted, fontSize = 12.sp)
                            }
                        }
                    }

                    noResults -> {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = if (blankQuery) "热门发现 · 点一下立刻搜" else "未找到相关电台或公开播客，换个关键词试试",
                                color = colors.textMuted,
                                fontSize = 12.sp
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(hotKeywords) { kw ->
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(colors.chipInactive)
                                            .bouncyClickable {
                                                query = kw
                                                keyboard?.hide()
                                                onSearchOnlinePodcasts(kw)
                                            }
                                            .padding(horizontal = 13.dp, vertical = 7.dp)
                                    ) {
                                        Text(kw, color = colors.textPrimary, fontSize = 12.5.sp)
                                    }
                                }
                            }
                            Text(
                                text = "输入关键词可实时筛选站内 FM 直播电台，点搜索按钮可同时检索全网公开播客并一键订阅。",
                                color = colors.textSoft,
                                fontSize = 11.5.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (localMatches.isNotEmpty()) {
                                item(key = "sec_local_radios") {
                                    Text(
                                        text = "站内电台与播客 · ${localMatches.size}",
                                        color = colors.textSoft,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                                    )
                                }
                                items(localMatches, key = { "loc_${it.id}" }) { st ->
                                    BorderlessFrostedBox(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bouncyClickable(pressedScale = 0.98f) {
                                                keyboard?.hide()
                                                onPlayRadioStation(st)
                                            },
                                        shape = RoundedCornerShape(18.dp),
                                        containerColor = colors.glassSurface
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                RadioCardArtBackdrop(seed = st.id + st.name, modifier = Modifier.fillMaxSize())
                                                Icon(
                                                    imageVector = if (st.isRssPodcast) Icons.Rounded.Podcasts else Icons.Rounded.Radio,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                if (!st.coverUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = st.coverUrl,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = st.name,
                                                    color = colors.textPrimary,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "${st.category.label} · ${st.subtitle}",
                                                    color = colors.textMuted,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.chipInactive),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PlayArrow,
                                                    contentDescription = "播放",
                                                    tint = colors.textPrimary,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (ui.isSearchingPodcasts) {
                                item(key = "sec_online_loading") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(color = colors.textMuted, strokeWidth = 1.6.dp, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("正在检索全网公开播客...", color = colors.textMuted, fontSize = 11.5.sp)
                                    }
                                }
                            } else if (ui.podcastSearchResults.isNotEmpty()) {
                                item(key = "sec_online_podcasts") {
                                    Text(
                                        text = "全网公开播客 · ${ui.podcastSearchResults.size}",
                                        color = colors.textSoft,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                                    )
                                }
                                items(ui.podcastSearchResults, key = { "psr_${it.id}_${it.feedUrl}" }) { item ->
                                    val key = item.feedUrl.trim().lowercase()
                                        .removePrefix("https://").removePrefix("http://").substringBefore("?")
                                    val isSubscribed = key in subscribedKeys
                                    val isBuiltIn = key in builtInKeys
                                    val isXyzRestricted = item.feedUrl.contains("xyzfm.space", ignoreCase = true)

                                    BorderlessFrostedBox(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .bouncyClickable(pressedScale = 0.98f) {
                                                onPreviewOnlinePodcast(item)
                                            },
                                        shape = RoundedCornerShape(18.dp),
                                        containerColor = colors.glassSurface
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                RadioCardArtBackdrop(seed = item.id + item.name, modifier = Modifier.fillMaxSize())
                                                Icon(
                                                    imageVector = Icons.Rounded.Podcasts,
                                                    contentDescription = null,
                                                    tint = Color.White.copy(alpha = 0.8f),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                if (!item.coverUrl.isNullOrBlank()) {
                                                    AsyncImage(
                                                        model = item.coverUrl,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.width(10.dp))

                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        text = item.name,
                                                        color = colors.textPrimary,
                                                        fontSize = 13.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (isXyzRestricted) {
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(5.dp))
                                                                .background(colors.chipInactive)
                                                                .padding(horizontal = 4.5.dp, vertical = 1.dp)
                                                        ) {
                                                            Text("平台受限", color = colors.textSoft, fontSize = 9.sp)
                                                        }
                                                    }
                                                }
                                                Spacer(modifier = Modifier.height(2.dp))
                                                val meta = buildList {
                                                    if (item.artist.isNotBlank()) add(item.artist)
                                                    if (item.genre.isNotBlank()) add(item.genre)
                                                    if (item.episodeCount > 0) add("${item.episodeCount}期")
                                                }.joinToString(" · ").ifBlank { item.suggestedCategory.label }
                                                Text(
                                                    text = meta,
                                                    color = colors.textMuted,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(8.dp))

                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            isBuiltIn || isSubscribed -> colors.chipInactive
                                                            else -> colors.playButtonBg
                                                        }
                                                    )
                                                    .bouncyClickable(pressedScale = 0.90f) {
                                                        onToggleSubscribePodcast(item, targetCat)
                                                    }
                                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = when {
                                                        isBuiltIn -> "已内置"
                                                        isSubscribed -> "已订阅"
                                                        else -> "+ 订阅"
                                                    },
                                                    color = when {
                                                        isBuiltIn || isSubscribed -> colors.textMuted
                                                        else -> colors.playButtonFg
                                                    },
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Manual live stream / RSS / Ximalaya / self-hosted RSSHub form
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FrostedInputBox(value = name, placeholder = "名称（例如：深夜电台 / 科技新闻）", onValueChange = { name = it })
                FrostedInputBox(value = url, placeholder = "直播流 / 播客 RSS / 喜马拉雅专辑 / 自建 RSSHub 链接", onValueChange = { url = it })

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "直播流", true to "RSS 播客").forEach { (flag, label) ->
                        val active = isRss == flag
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(if (active) colors.chipActiveBg else colors.chipInactive)
                                .bouncyClickable { isRss = flag }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (active) colors.chipActiveFg else colors.textMuted, fontSize = 12.5.sp)
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            RadioCategory.DOMESTIC_FM,
                            RadioCategory.AI_TECH,
                            RadioCategory.CN_MUSIC,
                            RadioCategory.NEWS,
                            RadioCategory.CULTURE,
                            RadioCategory.COMEDY,
                            RadioCategory.SLEEP,
                            RadioCategory.GLOBAL
                        )
                    ) { cat ->
                        val active = selectedCat == cat
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) colors.chipActiveBg else colors.chipInactive)
                                .bouncyClickable { selectedCat = cat }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(cat.label, color = if (active) colors.chipActiveFg else colors.textMuted, fontSize = 12.sp)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.playButtonBg)
                        .bouncyClickable { onAddCustomRadio(name, url, selectedCat, isRss) }
                        .padding(vertical = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("保存并加入电台列表", color = colors.playButtonFg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun PlaylistsSheetBody(
    ui: MkUiState,
    onCreatePlaylist: (String) -> Unit,
    onOpenPlaylist: (com.mk.music.data.model.UserPlaylist) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    val colors = LocalMkColors.current
    var newName by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("我的歌单", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                FrostedInputBox(value = newName, placeholder = "新建歌单名称...", onValueChange = { newName = it })
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.playButtonBg)
                    .bouncyClickable {
                        if (newName.isNotBlank()) {
                            onCreatePlaylist(newName)
                            newName = ""
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "新建", tint = colors.playButtonFg)
            }
        }

        if (ui.playlists.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                Text("暂无自建歌单，输入名称即可创建", color = colors.textMuted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 340.dp)) {
                items(ui.playlists, key = { it.id }) { pl ->
                    BorderlessFrostedBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyClickable(pressedScale = 0.98f) { onOpenPlaylist(pl) },
                        shape = RoundedCornerShape(20.dp),
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                artworkUri = null,
                                fallbackSeed = pl.id + pl.name,
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(13.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text("${pl.trackIds.size} 首歌曲 · 点击查看播放", color = colors.textMuted, fontSize = 11.5.sp)
                            }
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "删除歌单",
                                tint = colors.textMuted,
                                modifier = Modifier
                                    .size(20.dp)
                                    .bouncyClickable(pressedScale = 0.84f) { onDeletePlaylist(pl.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddToPlaylistSheetBody(
    track: Track,
    playlists: List<com.mk.music.data.model.UserPlaylist>,
    onCreateAndAdd: (String) -> Unit,
    onToggleInPlaylist: (String) -> Unit
) {
    val colors = LocalMkColors.current
    var newName by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text("添加到歌单", color = colors.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.title} · ${track.artist}",
                color = colors.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Quick create playlist & immediately add this track!
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) {
                FrostedInputBox(value = newName, placeholder = "新建歌单并直接加入此歌...", onValueChange = { newName = it })
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.playButtonBg)
                    .bouncyClickable {
                        if (newName.isNotBlank()) {
                            onCreateAndAdd(newName)
                            newName = ""
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "新建并加入", tint = colors.playButtonFg)
            }
        }

        if (playlists.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                Text("还没有自建歌单，在上方输入名称即可新建并加入", color = colors.textMuted, fontSize = 12.5.sp)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.heightIn(max = 320.dp)) {
                items(playlists, key = { it.id }) { pl ->
                    val alreadyIn = track.id in pl.trackIds
                    BorderlessFrostedBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .bouncyClickable(pressedScale = 0.98f) { onToggleInPlaylist(pl.id) },
                        shape = RoundedCornerShape(20.dp),
                        containerColor = if (alreadyIn) colors.glassElevated else colors.glassSurface,
                        elevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ArtworkImage(
                                artworkUri = null,
                                fallbackSeed = pl.id + pl.name,
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = colors.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${pl.trackIds.size} 首", color = colors.textMuted, fontSize = 11.5.sp)
                            }
                            if (alreadyIn) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "已加入",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "加入此歌单",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class SwipeActionKind {
    DELETE,
    UNFAVORITE
}

@Composable
private fun SwipeRevealTrackRow(
    itemKey: String,
    revealedKey: String?,
    actionKind: SwipeActionKind,
    onRevealChanged: (String?) -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (isRevealed: Boolean, onCloseReveal: () -> Unit) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val revealWidthPx = with(density) { 74.dp.toPx() }
    val rightOverscrollMaxPx = with(density) { 22.dp.toPx() }
    val leftOverscrollMaxPx = revealWidthPx * 1.48f
    val pillSlideInPx = with(density) { 18.dp.toPx() }

    val offsetX = remember(itemKey) { Animatable(0f) }
    val rowAlpha = remember(itemKey) { Animatable(1f) }
    var isDragging by remember(itemKey) { mutableStateOf(false) }
    var isClosingBySelf by remember(itemKey) { mutableStateOf(false) }
    var isActionExiting by remember(itemKey) { mutableStateOf(false) }

    // Only auto-close when ANOTHER row takes focus; never cancel our own velocity-driven right-swipe spring!
    LaunchedEffect(revealedKey) {
        if (revealedKey != itemKey && !isDragging && !isClosingBySelf && !isActionExiting && offsetX.value != 0f) {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f)
            )
        }
    }

    val closeSelfWithVelocity: (Float) -> Unit = { velocity ->
        isClosingBySelf = true
        if (revealedKey == itemKey) onRevealChanged(null)
        scope.launch {
            try {
                offsetX.animateTo(
                    targetValue = 0f,
                    initialVelocity = velocity.coerceIn(-1200f, 3600f),
                    animationSpec = spring(dampingRatio = 0.60f, stiffness = 360f)
                )
            } finally {
                isClosingBySelf = false
            }
        }
    }

    val dragState = rememberDraggableState { delta ->
        if (isActionExiting) return@rememberDraggableState
        if (delta < -1f && revealedKey != itemKey) {
            onRevealChanged(itemKey)
        }
        val cur = offsetX.value
        val dampedDelta = when {
            cur < -revealWidthPx && delta < 0f -> {
                val excess = ((-cur - revealWidthPx) / (leftOverscrollMaxPx - revealWidthPx)).coerceIn(0f, 1f)
                delta * (0.34f * (1f - excess * 0.72f))
            }
            cur > 0f && delta > 0f -> {
                val excess = (cur / rightOverscrollMaxPx).coerceIn(0f, 1f)
                delta * (0.28f * (1f - excess * 0.75f))
            }
            else -> delta
        }
        val next = (cur + dampedDelta).coerceIn(-leftOverscrollMaxPx, rightOverscrollMaxPx)
        scope.launch { offsetX.snapTo(next) }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = rowAlpha.value }
    ) {
        // Revealed right-side action button with Q-elastic pop & over-pull squash-and-stretch
        val rawProgress = -offsetX.value / revealWidthPx
        val clamped = rawProgress.coerceIn(0f, 1f)
        val overPull = (rawProgress - 1f).coerceIn(0f, 0.5f)
        if (clamped > 0.015f) {
            val pillBg = if (actionKind == SwipeActionKind.UNFAVORITE) Color(0xFFEB576C) else Color(0xFFE5484D)
            val iconVec = if (actionKind == SwipeActionKind.UNFAVORITE) Icons.Rounded.Favorite else Icons.Rounded.DeleteOutline
            val desc = if (actionKind == SwipeActionKind.UNFAVORITE) "取消收藏" else "删除"
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .size(width = 60.dp, height = 46.dp)
                    .graphicsLayer {
                        translationX = (1f - clamped) * pillSlideInPx
                        scaleX = 0.58f + 0.42f * clamped + overPull * 0.16f
                        scaleY = 0.68f + 0.32f * clamped - overPull * 0.06f
                        alpha = (clamped * 1.45f).coerceIn(0f, 1f)
                    }
                    .clip(RoundedCornerShape(15.dp))
                    .background(pillBg)
                    .bouncyClickable(pressedScale = 0.86f) {
                        if (isActionExiting) return@bouncyClickable
                        isActionExiting = true
                        scope.launch {
                            launch {
                                offsetX.animateTo(
                                    targetValue = -revealWidthPx * 2.4f,
                                    animationSpec = tween(durationMillis = 150)
                                )
                            }
                            rowAlpha.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = 140)
                            )
                            onRevealChanged(null)
                            onActionClick()
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconVec,
                    contentDescription = desc,
                    tint = Color.White,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        // Foreground track row sliding smoothly with momentum-preserving Q-bounce spring
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX.value }
                .draggable(
                    state = dragState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        isDragging = true
                        isClosingBySelf = false
                        scope.launch { offsetX.stop() }
                    },
                    onDragStopped = { velocity ->
                        isDragging = false
                        if (isActionExiting) return@draggable
                        val open = when {
                            velocity > 240f -> false
                            velocity < -320f -> true
                            else -> -offsetX.value > revealWidthPx * 0.38f
                        }
                        if (open) {
                            isClosingBySelf = false
                            onRevealChanged(itemKey)
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = -revealWidthPx,
                                    initialVelocity = velocity.coerceIn(-2800f, 1200f),
                                    animationSpec = spring(dampingRatio = 0.58f, stiffness = 350f)
                                )
                            }
                        } else {
                            closeSelfWithVelocity(velocity)
                        }
                    }
                )
        ) {
            content(revealedKey == itemKey && offsetX.value < -8f) { closeSelfWithVelocity(0f) }
        }
    }
}

@Composable
private fun TrackListSheetBody(
    title: String,
    tracks: List<Track>,
    currentId: String?,
    isLoading: Boolean,
    onReplaceAll: (() -> Unit)? = null,
    onClearAction: (() -> Unit)? = null,
    onAddToUserPlaylist: ((Track) -> Unit)? = null,
    onEnqueueWithoutPlaying: ((Track) -> Unit)? = null,
    swipeActionKind: SwipeActionKind? = null,
    onSwipeAction: ((Track) -> Unit)? = null,
    onPlayTrack: (Track) -> Unit
) {
    val colors = LocalMkColors.current
    var revealedRowKey by remember(title) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 10.dp)
            )
            if (onReplaceAll != null && !isLoading) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.playButtonBg)
                        .bouncyClickable(pressedScale = 0.9f, onClick = onReplaceAll)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = "一键替换到播放列表",
                        tint = colors.playButtonFg,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "一键添加",
                        color = colors.playButtonFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            if (onClearAction != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.chipInactive)
                        .bouncyClickable(pressedScale = 0.86f, onClick = onClearAction),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = "清空列表",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        Crossfade(
            targetState = isLoading,
            animationSpec = tween(220),
            modifier = Modifier.fillMaxWidth().weight(1f),
            label = "tracklist_load_fade"
        ) { loading ->
            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.textPrimary, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                }
            } else if (tracks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("列表为空", color = colors.textMuted, fontSize = 13.sp)
                }
            } else {
                // Stable duplicate-safe keys so deleting/unfavoriting an item smoothly Q-slides remaining items up!
                val stableRowKeys = remember(tracks) {
                    val seen = HashMap<String, Int>(tracks.size)
                    tracks.map { track ->
                        val occ = seen[track.id] ?: 0
                        seen[track.id] = occ + 1
                        "tl_${track.id}_#$occ"
                    }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                itemsIndexed(tracks, key = { idx, _ -> stableRowKeys[idx] }) { idx, t ->
                    val rowKey = stableRowKeys[idx]
                    val isCurrent = t.id == currentId
                    val itemAnimModifier = Modifier.animateItem(
                        fadeInSpec = tween(200),
                        fadeOutSpec = tween(150),
                        placementSpec = spring(dampingRatio = 0.68f, stiffness = 380f)
                    )
                    val rowContent: @Composable (Boolean, () -> Unit) -> Unit = { isRevealed, closeReveal ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isCurrent) colors.glassElevated else Color.Transparent)
                                .bouncyClickable(pressedScale = 0.98f) {
                                    if (isRevealed) {
                                        closeReveal()
                                    } else {
                                        revealedRowKey = null
                                        onPlayTrack(t)
                                    }
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ArtworkImage(
                                artworkUri = t.artworkUri,
                                fallbackSeed = t.title,
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(t.title, color = colors.textPrimary, fontSize = 14.sp, fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.artist, color = colors.textMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(formatDuration(t.durationMs), color = colors.textSoft, fontSize = 11.sp)
                            if (onAddToUserPlaylist != null && t.sourceType != TrackSourceType.RADIO_LIVE && t.sourceType != TrackSourceType.PODCAST_RSS) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .bouncyClickable(pressedScale = 0.84f) {
                                            revealedRowKey = null
                                            onAddToUserPlaylist(t)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = "收藏到歌单",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (onEnqueueWithoutPlaying != null) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(colors.chipInactive)
                                        .bouncyClickable(pressedScale = 0.84f) {
                                            revealedRowKey = null
                                            onEnqueueWithoutPlaying(t)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "加入播放列表",
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (swipeActionKind != null && onSwipeAction != null) {
                        SwipeRevealTrackRow(
                            itemKey = rowKey,
                            revealedKey = revealedRowKey,
                            actionKind = swipeActionKind,
                            onRevealChanged = { revealedRowKey = it },
                            onActionClick = { onSwipeAction(t) },
                            modifier = itemAnimModifier,
                            content = rowContent
                        )
                    } else {
                        Box(modifier = itemAnimModifier) {
                            rowContent(false) {}
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun FrostedInputBox(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    imeAction: ImeAction = ImeAction.Done,
    onSubmit: (() -> Unit)? = null
) {
    val colors = LocalMkColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(CircleShape)
            .background(colors.glassSurface)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.5.sp),
            cursorBrush = SolidColor(colors.textPrimary),
            keyboardOptions = KeyboardOptions(imeAction = imeAction),
            keyboardActions = KeyboardActions(
                onSearch = { onSubmit?.invoke() },
                onDone = { onSubmit?.invoke() }
            ),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, color = colors.textMuted, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                inner()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
