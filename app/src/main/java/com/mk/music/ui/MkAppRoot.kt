package com.mk.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mk.music.ui.components.AmbientAuraBackground
import com.mk.music.ui.components.BorderlessFrostedBox
import com.mk.music.ui.components.BottomDualDock
import com.mk.music.ui.components.FrostedCircleIconButton
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.screens.LibrarySpace
import com.mk.music.ui.screens.NowPlayingScreen
import com.mk.music.ui.screens.OnlineSpace
import com.mk.music.ui.screens.OverlaySheetStackContainer
import com.mk.music.ui.screens.RadioSpace
import com.mk.music.ui.screens.SheetPlaybackSnapshot
import com.mk.music.ui.theme.LocalMkColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.haze
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun MkAppRoot(
    viewModel: MkViewModel,
    onPickLocalFolder: () -> Unit,
    onPickPluginFile: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val colors = LocalMkColors.current
    val scope = rememberCoroutineScope()

    // Isolate high-frequency 350ms playback progress ticks from Home pager so Online <-> Radio switching is silky 120fps!
    val currentPlayingId by remember(viewModel) {
        viewModel.playback.map { it.currentTrack?.id }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)

    val ambientPair by remember(viewModel) {
        viewModel.playback.map { it.ambientPrimary to it.ambientSecondary }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = Color(0xFF7B93B0) to Color(0xFF4F5D75))

    val playbackStatusMessage by remember(viewModel) {
        viewModel.playback.map { it.statusMessage }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = null)

    val spaceTitles = remember { listOf("音乐", "电台", "曲库") }
    val spacePagerState = rememberPagerState(initialPage = 0, pageCount = { spaceTitles.size })
    val homeHazeState = remember { HazeState() }
    val playerHazeState = remember { HazeState() }
    val density = LocalDensity.current
    val npDismissThresholdPx = with(density) { 108.dp.toPx() }
    val npHeightHolder = remember { floatArrayOf(with(density) { 820.dp.toPx() }) }
    val npExitVelocityHolder = remember { floatArrayOf(0f) }

    // Unified GPU progress (0f = offscreen bottom, 1f = full screen) — 100% interruptible & 120fps!
    val nowPlayingProgress = remember { Animatable(0f) }
    var keepNowPlayingMounted by remember { mutableStateOf(false) }

    LaunchedEffect(ui.isNowPlayingOpen) {
        if (ui.isNowPlayingOpen) {
            keepNowPlayingMounted = true
            npExitVelocityHolder[0] = 0f
            nowPlayingProgress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
            )
        } else if (keepNowPlayingMounted) {
            val v = npExitVelocityHolder[0]
            npExitVelocityHolder[0] = 0f
            nowPlayingProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 1.0f, stiffness = 500f),
                initialVelocity = v
            )
            keepNowPlayingMounted = false
        }
    }

    // Strict 1-level-at-a-time Back Navigation:
    // Player Sheet Stack -> Now Playing -> Home Sheet Stack (e.g. Album -> Search) -> Home!
    val canGoBack = ui.playerSheetStack.isNotEmpty() || ui.isNowPlayingOpen || ui.homeSheetStack.isNotEmpty()
    BackHandler(enabled = canGoBack) {
        viewModel.popTopSheet()
    }

    // Auto-dismiss quiet frosted toast
    val activeToast = ui.toastMessage ?: playbackStatusMessage
    LaunchedEffect(activeToast) {
        if (activeToast != null) {
            delay(2600L)
            viewModel.consumeToast()
            viewModel.playerController.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // ==================== BLUR-SOURCE BACKDROP + HOME CONTENT ====================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .haze(state = homeHazeState)
        ) {
            // Static low-power ambient aura canvas (crossfades smoothly on EVERY track change including auto-next!)
            AmbientAuraBackground(
                primaryAura = ambientPair.first,
                secondaryAura = ambientPair.second
            )

            // Home Pager layer (recedes smoothly 1:1 in GPU graphicsLayer as Now Playing slides!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = nowPlayingProgress.value.coerceIn(0f, 1f)
                        val s = 1f - 0.065f * p
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.50f * p
                    }
            ) {
                HorizontalPager(
                    state = spacePagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 66.dp),
                    beyondViewportPageCount = 1
                ) { page ->
                    when (page) {
                        0 -> OnlineSpace(
                            ui = ui,
                            onOpenSourcePicker = { viewModel.openSheet(ActiveSheet.SourcePicker) },
                            onSelectZone = viewModel::selectOnlineZone,
                            onOpenOnlinePlaylist = viewModel::openOnlinePlaylist,
                            onOpenPluginManager = { viewModel.openSheet(ActiveSheet.PluginManager) },
                            onOpenChart = { chart -> viewModel.openSheet(ActiveSheet.ChartDetail(chart)) }
                        )

                        1 -> RadioSpace(
                            ui = ui,
                            currentPlayingId = currentPlayingId,
                            onSelectCategory = viewModel::selectRadioCategory,
                            onRefreshRadios = viewModel::refreshRadioMetadataAndDirectory,
                            onPlayStation = { station ->
                                viewModel.playRadioStation(station)
                                if (!station.isRssPodcast) viewModel.openNowPlaying()
                            },
                            onToggleFavoriteRadio = viewModel::toggleFavoriteRadio,
                            onOpenCustomRadioImport = { viewModel.openSheet(ActiveSheet.RadioImport) }
                        )

                        2 -> LibrarySpace(
                            ui = ui,
                            currentPlayingId = currentPlayingId,
                            onOpenFavorites = { viewModel.openSheet(ActiveSheet.Favorites) },
                            onOpenHistory = { viewModel.openSheet(ActiveSheet.PlayHistory) },
                            onOpenPlaylists = { viewModel.openSheet(ActiveSheet.Playlists) },
                            onPickLocalFolder = onPickLocalFolder,
                            onRemoveLocalFolder = viewModel::removeLocalFolder,
                            onScanLocal = viewModel::scanLocalMusic,
                            onReplaceLocalQueue = { list ->
                                viewModel.replaceQueueAndPlay(list)
                                viewModel.openNowPlaying()
                            },
                            onAddToQueueAndPlay = { track ->
                                viewModel.addToQueueAndPlay(track)
                                viewModel.openNowPlaying()
                            },
                            onEnqueueWithoutPlaying = viewModel::enqueueTrackWithoutPlaying,
                            onAddToUserPlaylist = { track -> viewModel.openSheet(ActiveSheet.AddToPlaylist(track)) }
                        )
                    }
                }
            }
        }

        // ==================== FLOATING FROSTED TOP BAR & BOTTOM DOCK (BLUR OVER HOME) ====================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = nowPlayingProgress.value.coerceIn(0f, 1f)
                    val s = 1f - 0.065f * p
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.50f * p
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TopSegmentedSpaceBar(
                    titles = spaceTitles,
                    currentIndex = spacePagerState.currentPage,
                    onSelect = { target ->
                        scope.launch {
                            spacePagerState.animateScrollToPage(
                                page = target,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    }
                )

                FrostedCircleIconButton(
                    onClick = { viewModel.openSheet(ActiveSheet.Settings) },
                    size = 42.dp
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "设置与音源",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            // Floating Borderless Dual-Island Dock at VERY BOTTOM (pauses progress recompositions while hidden behind Now Playing!)
            BottomDockHost(
                viewModel = viewModel,
                hazeState = homeHazeState,
                isCoveredByNowPlaying = ui.isNowPlayingOpen,
                onOpenSearch = {
                    if (spacePagerState.currentPage == 1) {
                        viewModel.openSheet(ActiveSheet.RadioImport)
                    } else {
                        viewModel.openSheet(ActiveSheet.Search)
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }

        // ==================== LAYER 2: HOME SHEETS (Multi-layer stack: Album slides smoothly over Search!) ====================
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            OverlaySheetHost(
                sheetStack = ui.homeSheetStack,
                viewModel = viewModel,
                ui = ui,
                hazeState = homeHazeState,
                onDismiss = viewModel::popHomeSheet,
                onPickPluginFile = onPickPluginFile,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onOpenUrl = onOpenUrl
            )
        }

        // ==================== LAYER 3: FULL-SCREEN NOW PLAYING (Unified 120fps GPU spring + instant click-through on exit!) ====================
        if (ui.isNowPlayingOpen || keepNowPlayingMounted) {
            val npClipShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { if (it.height > 0) npHeightHolder[0] = it.height.toFloat() }
                    .graphicsLayer {
                        val p = nowPlayingProgress.value.coerceIn(0f, 1f)
                        translationY = (1f - p) * size.height
                        alpha = (p * 5f).coerceIn(0f, 1f)
                        shape = npClipShape
                        clip = p < 0.995f
                    }
                    .haze(state = playerHazeState)
            ) {
                NowPlayingHost(
                    viewModel = viewModel,
                    isInteractive = ui.isNowPlayingOpen,
                    onDragDeltaPx = { dragAmount ->
                        val h = npHeightHolder[0].coerceAtLeast(400f)
                        val nextP = (nowPlayingProgress.value - dragAmount / h).coerceIn(0f, 1f)
                        scope.launch { nowPlayingProgress.snapTo(nextP) }
                    },
                    onDragSettled = { velocityY ->
                        val h = npHeightHolder[0].coerceAtLeast(400f)
                        val draggedPx = (1f - nowPlayingProgress.value) * h
                        if (draggedPx > npDismissThresholdPx || velocityY > 750f) {
                            npExitVelocityHolder[0] = if (velocityY > 0f) -(velocityY / h).coerceIn(0f, 8f) else 0f
                            viewModel.closeNowPlaying()
                        } else {
                            scope.launch {
                                nowPlayingProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 420f)
                                )
                            }
                        }
                    }
                )
            }
        }

        // ==================== LAYER 4: NOW PLAYING SHEETS (Queue / More / AddToPlaylist — live blur over Now Playing!) ====================
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            OverlaySheetHost(
                sheetStack = ui.playerSheetStack,
                viewModel = viewModel,
                ui = ui,
                hazeState = playerHazeState,
                onDismiss = viewModel::popPlayerSheet,
                onPickPluginFile = onPickPluginFile,
                onExportBackup = onExportBackup,
                onImportBackup = onImportBackup,
                onOpenUrl = onOpenUrl
            )
        }

        // ==================== CLOUD LOGIN SYNC CHOICE MODAL ====================
        ui.pendingCloudSyncChoice?.let { choice ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(horizontal = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                BorderlessFrostedBox(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    containerColor = colors.sheetSurface,
                    elevation = 18.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "同步方式选择",
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "检测到本地与云端账号（${choice.displayName}）均有数据，是否将本地收藏、歌单和音源与云端合并去重？",
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                        BorderlessFrostedBox(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            elevation = 0.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "本地：${choice.localStats.favs} 首收藏 · ${choice.localStats.playlists} 个歌单 · ${choice.localStats.plugins} 个音源",
                                    color = colors.textMuted,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "云端：${choice.cloudStats.favs} 首收藏 · ${choice.cloudStats.playlists} 个歌单 · ${choice.cloudStats.plugins} 个音源",
                                    color = colors.textMuted,
                                    fontSize = 12.sp
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(colors.playButtonBg)
                                .bouncyClickable { viewModel.resolveCloudSyncChoice(mergeWithLocal = true) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "合并去重并更新云端",
                                color = colors.playButtonFg,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(colors.chipInactive)
                                .bouncyClickable { viewModel.resolveCloudSyncChoice(mergeWithLocal = false) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "仅以云端为准（覆盖本地）",
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Quiet Floating Toast Pill
        AnimatedVisibility(
            visible = activeToast != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 66.dp)
        ) {
            if (activeToast != null) {
                BorderlessFrostedBox(
                    shape = CircleShape,
                    containerColor = colors.playButtonBg,
                    elevation = 14.dp
                ) {
                    Text(
                        text = activeToast,
                        color = colors.playButtonFg,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomDockHost(
    viewModel: MkViewModel,
    hazeState: HazeState,
    isCoveredByNowPlaying: Boolean,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Freeze 350ms progress ticks on the hidden Mini Player when full-screen Now Playing covers it (saves GPU blur power!)
    val playback by remember(viewModel, isCoveredByNowPlaying) {
        if (isCoveredByNowPlaying) {
            viewModel.playback.map { it.copy(positionMs = 0L, activeLyricIndex = -1) }.distinctUntilChanged()
        } else {
            viewModel.playback
        }
    }.collectAsStateWithLifecycle(initialValue = viewModel.playback.value)
    BottomDualDock(
        playback = playback,
        onOpenNowPlaying = viewModel::openNowPlaying,
        onTogglePlay = viewModel.playerController::togglePlayPause,
        onOpenSearch = onOpenSearch,
        hazeState = hazeState,
        modifier = modifier
    )
}

@Composable
private fun NowPlayingHost(
    viewModel: MkViewModel,
    isInteractive: Boolean,
    onDragDeltaPx: (Float) -> Unit,
    onDragSettled: (Float) -> Unit
) {
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val currentTrack = playback.currentTrack
    val isFav = viewModel.isTrackFavorited(currentTrack)
    NowPlayingScreen(
        playback = playback,
        isFavorite = isFav,
        isInteractive = isInteractive,
        onDragDeltaPx = onDragDeltaPx,
        onDragSettled = onDragSettled,
        onClose = viewModel::closeNowPlaying,
        onOpenMore = { viewModel.openSheet(ActiveSheet.MorePlayerActions) },
        onToggleFavorite = { currentTrack?.let(viewModel::toggleFavorite) },
        onSeekTo = viewModel.playerController::seekTo,
        onPrev = viewModel.playerController::skipPrevious,
        onTogglePlay = viewModel.playerController::togglePlayPause,
        onNext = { viewModel.playerController.skipNext() },
        onCycleMode = viewModel.playerController::cyclePlayMode,
        onOpenQueue = { viewModel.openSheet(ActiveSheet.Queue) },
        onPaletteExtracted = viewModel.playerController::updateAmbientColors
    )
}

@Composable
private fun OverlaySheetHost(
    sheetStack: List<ActiveSheet>,
    viewModel: MkViewModel,
    ui: MkUiState,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    onPickPluginFile: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    // Isolate all sheets from 350ms playback position ticks -> ZERO unnecessary blur recompositions!
    val playbackSnapshot by remember(viewModel) {
        viewModel.playback.map {
            SheetPlaybackSnapshot(
                currentTrack = it.currentTrack,
                queue = it.queue,
                sleepTimerRemainingSec = it.sleepTimerRemainingSec
            )
        }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = SheetPlaybackSnapshot())

    OverlaySheetStackContainer(
        sheetStack = sheetStack,
        ui = ui,
        playback = playbackSnapshot,
        favoriteTracks = viewModel.getFavoriteTracks(),
        historyTracks = viewModel.getHistoryTracks(),
        onToggleFavorite = viewModel::toggleFavorite,
        onRemoveFromQueue = viewModel::removeTrackFromQueue,
        onRemoveFromHistory = viewModel::removeTrackFromHistory,
        onClearHistory = viewModel::clearPlayHistory,
        onDismiss = onDismiss,
        onOpenSheet = viewModel::openSheet,
        onUpdateSearchQuery = viewModel::updateSearchQuery,
        onUpdateSearchScope = viewModel::updateSearchScope,
        onOpenOnlineAlbum = viewModel::openOnlineAlbum,
        onOpenOnlinePlaylist = viewModel::openOnlinePlaylist,
        onPlayTrack = { track, list ->
            viewModel.playTrack(track, list)
            viewModel.openNowPlaying()
        },
        onAddToQueueAndPlay = { track ->
            viewModel.addToQueueAndPlay(track)
            viewModel.openNowPlaying()
        },
        onEnqueueWithoutPlaying = viewModel::enqueueTrackWithoutPlaying,
        onReplaceQueue = { list ->
            viewModel.replaceQueueAndPlay(list)
            viewModel.openNowPlaying()
        },
        hazeState = hazeState,
        onPlayPodcastEpisode = { ep, all -> viewModel.playRadioEpisode(ep, all) },
        onPickPluginFile = onPickPluginFile,
        onImportPluginUrl = viewModel::importPluginFromUrl,
        onTogglePlugin = viewModel::togglePluginEnabled,
        onDeletePlugin = viewModel::deletePlugin,
        onSelectPlugin = viewModel::selectActiveOnlinePlugin,
        onTestPlugin = viewModel::testPlugin,
        onBatchTestPlugins = viewModel::batchTestAndFilterPlugins,
        onAddCustomRadio = viewModel::addCustomRadio,
        onPlayRadioStation = { station ->
            viewModel.playRadioStation(station)
            if (!station.isRssPodcast) viewModel.openNowPlaying()
        },
        onRemoveCustomRadio = viewModel::removeCustomRadio,
        onSearchOnlinePodcasts = viewModel::searchOnlinePodcasts,
        onToggleSubscribePodcast = viewModel::toggleSubscribeOnlinePodcast,
        onPreviewOnlinePodcast = viewModel::previewOnlinePodcast,
        onCreatePlaylist = viewModel::createPlaylist,
        onCreatePlaylistAndAdd = viewModel::createPlaylistAndAddTrack,
        onToggleTrackInPlaylist = viewModel::toggleTrackInPlaylist,
        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
        onDeletePlaylist = viewModel::deletePlaylist,
        getUserPlaylistTracks = viewModel::getTracksForUserPlaylist,
        onSetThemeMode = viewModel::setThemeMode,
        onSetEqPreset = viewModel::setEqPreset,
        onSetSleepTimer = viewModel.playerController::setSleepTimerMinutes,
        onClearQueue = viewModel::clearPlayQueue,
        onClearCache = viewModel::clearCache,
        onExportBackup = onExportBackup,
        onImportBackup = onImportBackup,
        onCloudSignIn = viewModel::cloudSignIn,
        onCloudSignUp = viewModel::cloudSignUp,
        onCloudSignOut = viewModel::cloudSignOut,
        onCloudSyncNow = viewModel::cloudSyncNow,
        onClearCloudAuthError = viewModel::clearCloudAuthError,
        onCheckUpdates = viewModel::checkForUpdates,
        onDownloadUpdate = viewModel::startUpdateDownload,
        onOpenUpdateUrl = onOpenUrl
    )
}

@Composable
private fun TopSegmentedSpaceBar(
    titles: List<String>,
    currentIndex: Int,
    onSelect: (Int) -> Unit
) {
    val colors = LocalMkColors.current
    val itemWidth = 64.dp
    val indicatorOffset by animateDpAsState(
        targetValue = itemWidth * currentIndex,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "seg_offset"
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(colors.segmentedTrack)
            .padding(4.dp)
    ) {
        // Sliding Q-bounce frosted pill indicator
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(itemWidth)
                .height(34.dp)
                .then(
                    if (!colors.isDark) {
                        Modifier.shadow(
                            elevation = 6.dp,
                            shape = CircleShape,
                            ambientColor = Color.Black.copy(alpha = 0.14f),
                            spotColor = Color.Black.copy(alpha = 0.14f)
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(colors.segmentedActive)
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            titles.forEachIndexed { idx, label ->
                val selected = idx == currentIndex
                Box(
                    modifier = Modifier
                        .width(itemWidth)
                        .height(34.dp)
                        .clip(CircleShape)
                        .bouncyClickable(pressedScale = 0.94f) { onSelect(idx) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) colors.textPrimary else colors.textMuted,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
