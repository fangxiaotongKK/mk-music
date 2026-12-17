package com.mk.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import com.mk.music.data.model.PlayMode
import com.mk.music.player.PlaybackUiState
import com.mk.music.ui.components.ArtworkImage
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.components.computeAdaptiveProgressColors
import com.mk.music.ui.components.formatDuration
import com.mk.music.ui.theme.LocalMkColors

/**
 * V5 Signature Full-Bleed Now Playing Screen:
 * - Upper 64% edge-to-edge full-bleed poster smoothly dissolving into frosted atmosphere (ZERO boxy frame!)
 * - Tap poster to crossfade/blur into Full-Screen Flowing Synced Lyrics Ocean
 * - Zero-Misclick Dedicated Elastic Liquid Progress Pill (expands elastically on drag, ZERO buttons inside)
 * - Physically separated pure 3-icon transport (Prev / PlayPause / Next)
 * - Bottom 3 textless pure icons (Lyrics / PlayMode / Queue), everything else cleanly tucked inside `···`
 */
@Composable
fun NowPlayingScreen(
    playback: PlaybackUiState,
    isFavorite: Boolean,
    isInteractive: Boolean = true,
    onDragDeltaPx: (Float) -> Unit = {},
    onDragSettled: (Float) -> Unit = {},
    onClose: () -> Unit,
    onOpenMore: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleMode: () -> Unit,
    onOpenQueue: () -> Unit,
    onPaletteExtracted: (Color, Color) -> Unit
) {
    val colors = LocalMkColors.current
    val track = playback.currentTrack
    var showLyrics by remember { mutableStateOf(false) }
    var isLowResCover by remember(track?.id, track?.artworkUri) { mutableStateOf(false) }

    val posterScale by animateFloatAsState(
        targetValue = when {
            showLyrics -> 1.16f
            isLowResCover -> 1.10f
            playback.isPlaying -> 1.045f
            else -> 1.0f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "poster_scale"
    )

    // HD covers (>=360px) stay razor-sharp (0dp); genuinely tiny covers (<360px) auto-enable soft artistic Gaussian blur!
    val posterBlur by animateDpAsState(
        targetValue = when {
            showLyrics -> 34.dp
            isLowResCover -> 15.dp
            else -> 0.dp
        },
        animationSpec = tween(420),
        label = "poster_blur"
    )
    val lyricsVeilAlpha by animateFloatAsState(
        targetValue = if (showLyrics) 1f else 0f,
        animationSpec = tween(360),
        label = "lyrics_veil"
    )

    val lyricsListState = rememberLazyListState()
    var lyricsViewportHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    LaunchedEffect(playback.activeLyricIndex, showLyrics, lyricsViewportHeightPx) {
        val activeIdx = playback.activeLyricIndex
        if (!showLyrics || activeIdx < 0 || lyricsViewportHeightPx <= 0) return@LaunchedEffect

        suspend fun centerActiveItem(idx: Int) {
            val info = lyricsListState.layoutInfo
            val viewportH = info.viewportSize.height.takeIf { it > 0 } ?: lyricsViewportHeightPx
            val beforePadPx = info.beforeContentPadding
            val visibleItem = info.visibleItemsInfo.firstOrNull { it.index == idx }
            val itemH = visibleItem?.size ?: run {
                val len = playback.lyrics.getOrNull(idx)?.text?.length ?: 14
                if (len > 26) (viewportH * 0.24f).toInt() else (viewportH * 0.10f).toInt()
            }
            // Place the active line's vertical center right at viewportH / 2,
            // clamping top >= 16px so even an extra-long podcast paragraph is never clipped at top!
            val targetY = ((viewportH - itemH) / 2).coerceAtLeast(16)
            val scrollOffset = beforePadPx - targetY
            lyricsListState.animateScrollToItem(index = idx, scrollOffset = scrollOffset)
        }

        centerActiveItem(activeIdx)
        // Re-settle once after the newly active item expands to bold font size & finishes measuring
        delay(80)
        if (lyricsListState.layoutInfo.visibleItemsInfo.any { it.index == activeIdx }) {
            centerActiveItem(activeIdx)
        }
    }

    // Track simple drag velocity for smooth momentum handoff to parent GPU spring (ZERO per-frame recompositions!)
    val lastDragDelta = remember { floatArrayOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .then(
                if (isInteractive) {
                    Modifier.pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragStart = { lastDragDelta[0] = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                lastDragDelta[0] = dragAmount
                                onDragDeltaPx(dragAmount)
                            },
                            onDragEnd = { onDragSettled(lastDragDelta[0] * 60f) },
                            onDragCancel = { onDragSettled(0f) }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        // 1. Full-Bleed Top 66% Poster dissolving seamlessly into background (clipToBounds prevents scale bleed!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.66f)
                .align(Alignment.TopCenter)
                .clipToBounds()
                .then(
                    if (isInteractive) {
                        Modifier.pointerInput(Unit) { detectTapGestures { showLyrics = !showLyrics } }
                    } else {
                        Modifier
                    }
                )
        ) {
            ArtworkImage(
                artworkUri = track?.artworkUri,
                fallbackSeed = track?.title ?: "MK",
                onPaletteExtracted = onPaletteExtracted,
                onImageDimensions = { w, h ->
                    isLowResCover = minOf(w, h) in 1..359
                },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = posterScale
                        scaleY = posterScale
                    }
                    .blur(posterBlur)
            )

            // Clean frosted-glass overlay ONLY when reading lyrics (lifts pure-black covers so lyrics stay crisp while letting real cover color shine through)
            if (lyricsVeilAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            (if (colors.isDark) Color.Black else Color.White).copy(
                                alpha = (if (colors.isDark) 0.36f else 0.22f) * lyricsVeilAlpha
                            )
                        )
                )
            }

            // Original seamless vertical mist dissolve (ZERO hard edges)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Black.copy(alpha = 0.24f * (1f - lyricsVeilAlpha)),
                                0.24f to Color.Transparent,
                                0.48f to Color.Transparent,
                                0.78f to colors.background.copy(alpha = 0.76f),
                                1.0f to colors.background
                            )
                        )
                    )
            )
        }

        // Subtle ambient cover glow behind bottom controls
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            playback.ambientPrimary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                        )
                    )
                )
        )

        // 2. Foreground Content
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Minimal Pull Indicator + More (dismiss via natural swipe-down, pull bar, or system Back)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.42f))
                        .then(if (isInteractive) Modifier.bouncyClickable(onClick = onClose) else Modifier)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xD4141720))
                            .then(if (isInteractive) Modifier.bouncyClickable(onClick = onOpenMore) else Modifier),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "更多",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Middle Stage: Tap to toggle Full Lyrics Ocean OR subtle single whisper lyric at mist edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(
                        if (isInteractive) {
                            Modifier.pointerInput(Unit) { detectTapGestures { showLyrics = !showLyrics } }
                        } else {
                            Modifier
                        }
                    )
                    .padding(vertical = 12.dp)
                    .onSizeChanged { lyricsViewportHeightPx = it.height }
            ) {
                AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = { fadeIn(tween(340)) togetherWith fadeOut(tween(240)) },
                    label = "lyrics_toggle"
                ) { lyricsVisible ->
                    if (lyricsVisible) {
                        if (playback.lyrics.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (track?.isLiveStream == true) "正在实时直播中" else "纯享音乐 · 暂无歌词",
                                    color = colors.textMuted,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            val verticalPadDp = remember(lyricsViewportHeightPx, density) {
                                with(density) { (lyricsViewportHeightPx * 0.40f).toDp() }.coerceAtLeast(110.dp)
                            }
                            val isPodcastLongScript = remember(playback.lyrics) {
                                playback.lyrics.count { it.text.length > 26 } >= 3
                            }
                            LazyColumn(
                                state = lyricsListState,
                                contentPadding = PaddingValues(vertical = verticalPadDp),
                                verticalArrangement = Arrangement.spacedBy(if (isPodcastLongScript) 16.dp else 18.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(playback.lyrics) { index, line ->
                                    val isActive = index == playback.activeLyricIndex
                                    val activeSize = if (isPodcastLongScript) 21.sp else 25.sp
                                    val inactiveSize = if (isPodcastLongScript) 16.sp else 18.sp
                                    val activeLineH = if (isPodcastLongScript) 30.sp else 34.sp
                                    val inactiveLineH = if (isPodcastLongScript) 24.sp else 26.sp
                                    Text(
                                        text = line.text,
                                        color = if (isActive) colors.textPrimary else colors.textPrimary.copy(alpha = 0.54f),
                                        fontSize = if (isActive) activeSize else inactiveSize,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                        lineHeight = if (isActive) activeLineH else inactiveLineH,
                                        modifier = Modifier.bouncyClickable(pressedScale = 0.98f) {
                                            onSeekTo(line.timeMs)
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                            val whisper = playback.lyrics.getOrNull(playback.activeLyricIndex)?.text
                            if (!whisper.isNullOrBlank()) {
                                Text(
                                    text = whisper,
                                    color = colors.textMuted,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Signature Control Stack (ZERO MISCLICK!)
            Column(modifier = Modifier.fillMaxWidth()) {
                // Title + Artist + Single Heart Icon
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = track?.title ?: "未在播放",
                            color = colors.textPrimary,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = track?.artist ?: "",
                            color = colors.textMuted,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .bouncyClickable(pressedScale = 0.84f, onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "红心",
                            tint = if (isFavorite) colors.heartAccent else colors.textPrimary,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // LAYER 1: Dedicated Zero-Misclick Elastic Liquid Progress Pill
                if (track?.isLiveStream == true) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.liquidTrack),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colors.liveAccent)
                            )
                            Text(
                                text = "LIVE 实时音频流",
                                color = colors.textMuted,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    DedicatedLiquidScrubBar(
                        positionMs = playback.positionMs,
                        durationMs = playback.durationMs,
                        coverPrimary = playback.ambientPrimary,
                        isPlaying = playback.isPlaying,
                        onSeekTo = onSeekTo
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                // LAYER 2: Clean Dedicated 3-Icon Transport (physically separated — 0% accidental scrub!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(38.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .bouncyClickable(pressedScale = 0.86f, onClick = onPrev),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "上一首",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .shadow(
                                elevation = 8.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.22f),
                                spotColor = Color.Black.copy(alpha = 0.16f)
                            )
                            .clip(CircleShape)
                            .background(colors.playButtonBg)
                            .bouncyClickable(pressedScale = 0.88f, onClick = onTogglePlay),
                        contentAlignment = Alignment.Center
                    ) {
                        if (playback.isBuffering) {
                            CircularProgressIndicator(
                                color = colors.playButtonFg,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "播放暂停",
                                tint = colors.playButtonFg,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .bouncyClickable(pressedScale = 0.86f, onClick = onNext),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "下一首",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // LAYER 3: Bottom 3 Pure Icons ONLY (ZERO text labels)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .bouncyClickable(pressedScale = 0.86f) { showLyrics = !showLyrics },
                        contentAlignment = Alignment.Center
                    ) {
                        LyricsGlyphIcon(
                            active = showLyrics,
                            activeBg = colors.playButtonBg,
                            activeFg = colors.playButtonFg,
                            inactiveColor = colors.textMuted,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .bouncyClickable(onClick = onCycleMode),
                        contentAlignment = Alignment.Center
                    ) {
                        val modeIcon = when (playback.playMode) {
                            PlayMode.LOOP_ALL -> Icons.Rounded.Repeat
                            PlayMode.LOOP_ONE -> Icons.Rounded.RepeatOne
                            PlayMode.SHUFFLE -> Icons.Rounded.Shuffle
                        }
                        Icon(
                            imageVector = modeIcon,
                            contentDescription = "播放模式",
                            tint = if (playback.playMode == PlayMode.LOOP_ALL) colors.textMuted else colors.textPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .bouncyClickable(onClick = onOpenQueue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "播放队列",
                            tint = colors.textMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Hand-crafted minimalist geometric vector "词" icon seamlessly integrated with an open-rhythm
 * squircle frame — unified stroke weight matching the Repeat and Play Queue icons beside it.
 */
@Composable
private fun LyricsGlyphIcon(
    active: Boolean,
    activeBg: Color,
    activeFg: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val strokeW = (w * 0.082f).coerceIn(1.5f, 3.2f)
        val glyphColor = if (active) activeFg else inactiveColor
        val strokeStyle = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Outer squircle frame (solid filled when lyrics active, rhythmic rounded outline when inactive)
        val inset = strokeW * 0.65f
        val corner = w * 0.28f
        if (active) {
            drawRoundRect(
                color = activeBg,
                topLeft = Offset(0f, 0f),
                size = Size(w, h),
                cornerRadius = CornerRadius(corner, corner)
            )
        } else {
            // Subtle open-rhythm frame: clean rounded rectangle integrated with the right hook of "词"
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(inset, inset),
                size = Size(w - inset * 2f, h - inset * 2f),
                cornerRadius = CornerRadius(corner, corner),
                style = strokeStyle
            )
        }

        // Stylized geometric "讠" (left speech radical)
        // Top tilted dot
        drawLine(
            color = glyphColor,
            start = Offset(w * 0.25f, h * 0.26f),
            end = Offset(w * 0.32f, h * 0.34f),
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )
        // Horizontal-vertical-hook stroke
        val leftRadical = Path().apply {
            moveTo(w * 0.22f, h * 0.45f)
            lineTo(w * 0.33f, h * 0.45f)
            lineTo(w * 0.33f, h * 0.72f)
            lineTo(w * 0.41f, h * 0.65f)
        }
        drawPath(path = leftRadical, color = glyphColor, style = strokeStyle)

        // Stylized geometric "司" (right phonetic component harmonized with outer frame)
        // Sweeping top + right stem with crisp inner bottom hook
        val rightOuter = Path().apply {
            moveTo(w * 0.46f, h * 0.28f)
            lineTo(w * 0.75f, h * 0.28f)
            lineTo(w * 0.75f, h * 0.73f)
            lineTo(w * 0.67f, h * 0.70f)
        }
        drawPath(path = rightOuter, color = glyphColor, style = strokeStyle)

        // Middle short horizontal bar
        drawLine(
            color = glyphColor,
            start = Offset(w * 0.46f, h * 0.42f),
            end = Offset(w * 0.65f, h * 0.42f),
            strokeWidth = strokeW * 0.92f,
            cap = StrokeCap.Round
        )

        // Compact rounded inner "口"
        drawRoundRect(
            color = glyphColor,
            topLeft = Offset(w * 0.47f, h * 0.53f),
            size = Size(w * 0.16f, h * 0.15f),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            style = Stroke(width = strokeW * 0.88f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private data class LightMoteSeed(
    val phaseOffset: Float,
    val yCenter: Float,
    val yDriftAmp: Float,
    val radiusDp: Float,
    val maxAlpha: Float,
    val reachFactor: Float,
    val speedFactor: Float
)

private val luminousMoteSeeds = listOf(
    LightMoteSeed(0.05f, 0.24f, 0.08f, 1.0f, 0.45f, 1.00f, 1.0f),
    LightMoteSeed(0.14f, 0.72f, 0.10f, 1.8f, 0.78f, 0.72f, 1.0f),
    LightMoteSeed(0.22f, 0.44f, 0.06f, 2.2f, 0.88f, 0.56f, 1.0f),
    LightMoteSeed(0.31f, 0.80f, 0.07f, 1.1f, 0.36f, 0.92f, 1.0f),
    LightMoteSeed(0.39f, 0.30f, 0.09f, 1.6f, 0.70f, 0.68f, 1.0f),
    LightMoteSeed(0.48f, 0.58f, 0.08f, 2.4f, 0.84f, 0.48f, 1.0f),
    LightMoteSeed(0.56f, 0.19f, 0.06f, 0.9f, 0.32f, 0.88f, 1.0f),
    LightMoteSeed(0.64f, 0.66f, 0.09f, 1.5f, 0.62f, 0.76f, 1.0f),
    LightMoteSeed(0.71f, 0.38f, 0.07f, 2.0f, 0.82f, 0.52f, 1.0f),
    LightMoteSeed(0.79f, 0.78f, 0.07f, 1.2f, 0.44f, 0.84f, 1.0f),
    LightMoteSeed(0.86f, 0.50f, 0.08f, 1.7f, 0.74f, 0.62f, 1.0f),
    LightMoteSeed(0.93f, 0.28f, 0.07f, 1.3f, 0.52f, 0.96f, 1.0f),
    LightMoteSeed(0.18f, 0.52f, 0.05f, 1.0f, 0.68f, 0.34f, 1.0f),
    LightMoteSeed(0.62f, 0.46f, 0.06f, 1.4f, 0.76f, 0.38f, 1.0f)
)

@Composable
private fun DedicatedLiquidScrubBar(
    positionMs: Long,
    durationMs: Long,
    coverPrimary: Color,
    isPlaying: Boolean,
    onSeekTo: (Long) -> Unit
) {
    val colors = LocalMkColors.current
    var isDragging by remember { mutableStateOf(false) }
    var dragRatio by remember { mutableFloatStateOf(0f) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    val animCoverColor by animateColorAsState(
        targetValue = coverPrimary,
        animationSpec = tween(650),
        label = "scrub_cover_color"
    )
    val gradStops = computeAdaptiveProgressColors(
        coverPrimary = animCoverColor,
        isDark = colors.isDark,
        isSlimBar = false,
        isDragging = isDragging
    )

    // Gentle drift phase ONLY animates while actively playing (zero idle battery drain when paused)
    val motePhase = if (isPlaying) {
        val infinite = rememberInfiniteTransition(label = "mote_flow")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mote_phase"
        ).value
    } else {
        0.35f
    }

    val actualRatio = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    val shownRatio = if (isDragging) dragRatio else actualRatio

    val animatedHeight by animateDpAsState(
        targetValue = if (isDragging) 26.dp else 20.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquid_bar_h"
    )

    val shownMs = if (isDragging) (durationMs * dragRatio).toLong() else positionMs

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = formatDuration(shownMs),
            color = colors.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / barWidthPx).coerceIn(0f, 1f)
                        onSeekTo((durationMs * ratio).toLong())
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragRatio = (offset.x / barWidthPx).coerceIn(0f, 1f)
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            dragRatio = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            onSeekTo((durationMs * dragRatio).toLong())
                            isDragging = false
                        },
                        onDragCancel = { isDragging = false }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(animatedHeight)
                    .clip(RoundedCornerShape(animatedHeight / 2))
            ) {
                // Pure GPU Canvas: Comet-tail fade-out gradient + anti-compression fixed span + natural cover hue + white frontier
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val fillW = (w * shownRatio).coerceIn(0f, w)

                    // Subtle recessed unplayed rail whose left tip dissolves cleanly behind the comet tail
                    val railColor = if (colors.isDark) Color.White else Color(0xFF14161A)
                    val railAlpha = if (colors.isDark) 0.10f else 0.10f
                    if (fillW > 20f) {
                        val railFadeEnd = minOf(fillW * 0.54f, w * 0.34f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                0.00f to railColor.copy(alpha = 0f),
                                0.38f to railColor.copy(alpha = railAlpha * 0.40f),
                                1.00f to railColor.copy(alpha = railAlpha),
                                startX = 0f,
                                endX = railFadeEnd.coerceAtLeast(1f)
                            ),
                            topLeft = Offset.Zero,
                            size = Size(railFadeEnd, h)
                        )
                        drawRect(
                            color = railColor.copy(alpha = railAlpha),
                            topLeft = Offset(railFadeEnd, 0f),
                            size = Size((w - railFadeEnd).coerceAtLeast(0f), h)
                        )
                    } else {
                        drawRect(
                            color = railColor.copy(alpha = railAlpha),
                            topLeft = Offset.Zero,
                            size = Size(w, h)
                        )
                    }

                    if (fillW <= 1f) return@Canvas

                    val deepTail = gradStops[0]
                    val softBody = gradStops[1]
                    val vividFront = gradStops[2]
                    val midColor = lerp(softBody, vividFront, 0.5f)

                    // 1. Balanced comet-tail gradient anchored to `fillW`:
                    //    - Graceful fade-out on the back third, rich colored middle, wide velvety white transition into the leading tip
                    val minGradSpan = minOf(w, 136.dp.toPx())
                    val gradSpan = maxOf(fillW, minGradSpan)
                    val gradStartX = fillW - gradSpan
                    val whiteZoneFrac = (18.dp.toPx() / gradSpan.coerceAtLeast(1f)).coerceAtMost(0.18f)
                    val stopPositions = floatArrayOf(0.00f, 0.10f, 0.22f, 0.35f, 0.48f, 0.60f, 0.72f, 0.82f, 0.90f, 0.955f, 1.00f)
                    val colorStops = Array(stopPositions.size) { idx ->
                        val sPos = stopPositions[idx]
                        var rgb = if (sPos < 0.30f) {
                            lerp(deepTail.copy(alpha = 1f), softBody, sPos / 0.30f)
                        } else {
                            val vividT = Math.pow(((sPos - 0.30f) / 0.70f).toDouble(), 1.08).toFloat()
                            lerp(softBody, vividFront, vividT)
                        }
                        val whiteStart = (1f - whiteZoneFrac * 1.60f).coerceAtLeast(0.55f)
                        if (sPos > whiteStart) {
                            val wt = ((sPos - whiteStart) / (1f - whiteStart).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                            val easedW = Math.pow((wt * wt * (3f - 2f * wt)).toDouble(), 1.30).toFloat()
                            rgb = lerp(rgb, Color.White, easedW * if (colors.isDark) 0.96f else 0.90f)
                        }
                        val alpha = Math.pow(sPos.toDouble(), 1.15).toFloat().coerceIn(0f, 1f)
                        sPos to rgb.copy(alpha = alpha)
                    }

                    drawRect(
                        brush = Brush.horizontalGradient(
                            colorStops = colorStops,
                            startX = gradStartX,
                            endX = fillW
                        ),
                        topLeft = Offset.Zero,
                        size = Size(fillW, h)
                    )

                    // 2. Crisp concentrated inner volumetric white bloom
                    val bloomRadius = (h * 2.0f).coerceAtLeast(32.dp.toPx())
                    val bloomLeft = (fillW - bloomRadius).coerceAtLeast(0f)
                    if (fillW - bloomLeft > 2f) {
                        drawRect(
                            brush = Brush.radialGradient(
                                0.00f to Color.White.copy(alpha = if (colors.isDark) 0.62f else 0.58f),
                                0.26f to Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.25f),
                                0.55f to vividFront.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                                1.00f to Color.Transparent,
                                center = Offset(fillW, h * 0.5f),
                                radius = bloomRadius
                            ),
                            topLeft = Offset(bloomLeft, 0f),
                            size = Size(fillW - bloomLeft, h)
                        )
                    }

                    // 3. Soft exponential forward luminous spill (dark mode only; light mode stays razor-clean!)
                    if (colors.isDark) {
                        val spillW = (h * 1.35f).coerceAtMost(28.dp.toPx()).coerceAtMost(w - fillW)
                        if (spillW > 1f) {
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to lerp(vividFront, Color.White, 0.30f).copy(alpha = 0.36f),
                                    0.32f to vividFront.copy(alpha = 0.16f),
                                    0.68f to midColor.copy(alpha = 0.04f),
                                    1.00f to Color.Transparent,
                                    startX = fillW,
                                    endX = fillW + spillW
                                ),
                                topLeft = Offset(fillW, 0f),
                                size = Size(spillW, h)
                            )
                        }
                    }

                    // 4. Delicate fine pure-white starlight motes (borderless micro-dust!)
                    val gatherZone = (h * 4.2f).coerceAtMost(fillW)
                    if (gatherZone > 10f) {
                        luminousMoteSeeds.forEach { seed ->
                            val t = (motePhase * seed.speedFactor + seed.phaseOffset) % 1f
                            val easedT = t * t * (3f - 2f * t)
                            val distFromEdge = (1f - easedT) * gatherZone * seed.reachFactor
                            val x = fillW - distFromEdge
                            if (x > 2f && x < fillW - 1f) {
                                val converge = 1f - easedT * 0.28f
                                val yNorm = 0.5f + (seed.yCenter - 0.5f) * converge +
                                    sin((t * 2f * PI + seed.phaseOffset * 6f).toDouble()).toFloat() * seed.yDriftAmp
                                val y = (yNorm * h).coerceIn(h * 0.16f, h * 0.84f)

                                val fadeIn = (t / 0.22f).coerceIn(0f, 1f)
                                val fadeOut = ((1f - t) / 0.10f).coerceIn(0f, 1f)
                                val proximityBoost = 0.55f + 0.45f * easedT
                                val alpha = (seed.maxAlpha * fadeIn * fadeOut * proximityBoost *
                                    if (colors.isDark) 0.92f else 0.84f).coerceIn(0f, 0.90f)

                                val rPx = seed.radiusDp.dp.toPx() * 0.58f * (0.76f + 0.28f * easedT)
                                if (alpha > 0.03f) {
                                    drawCircle(
                                        color = Color.White.copy(alpha = alpha),
                                        radius = rPx,
                                        center = Offset(x, y)
                                    )
                                }
                            }
                        }
                    }

                    // 5. Crisp compact pure-white luminous leading front cap
                    val capSpan = 8.dp.toPx()
                    val capLeft = (fillW - capSpan).coerceAtLeast(0f)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.00f to Color.Transparent,
                            0.42f to Color.White.copy(alpha = if (colors.isDark) 0.54f else 0.50f),
                            1.00f to Color.White.copy(alpha = if (colors.isDark) 0.98f else 0.96f),
                            startX = fillW - capSpan,
                            endX = fillW
                        ),
                        topLeft = Offset(capLeft, 0f),
                        size = Size(fillW - capLeft, h)
                    )
                }
            }
        }

        Text(
            text = formatDuration(durationMs),
            color = colors.textSoft,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
