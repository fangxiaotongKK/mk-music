package com.mk.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mk.music.player.PlaybackUiState
import com.mk.music.ui.theme.LocalMkColors
import dev.chrisbanes.haze.HazeState

/**
 * Floating Borderless Dual-Island Bottom Dock with live Gaussian backdrop blur:
 * Left: Mini Player Pill (cover + title/artist + single play/pause button + subtle 2dp progress glow)
 * Right: Detached Circular Search Island (the ONLY search entry in the entire app)
 */
@Composable
fun BottomDualDock(
    playback: PlaybackUiState,
    onOpenNowPlaying: () -> Unit,
    onTogglePlay: () -> Unit,
    onOpenSearch: () -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalMkColors.current
    val track = playback.currentTrack
    val progressRatio = if (playback.durationMs > 0L && track?.isLiveStream != true) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(260),
        label = "mini_progress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, colors.background.copy(alpha = 0.86f))
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dockTintAlpha = if (colors.isDark) 0.76f else 0.84f
            val dockSheen = if (colors.isDark) {
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.09f), Color.Black.copy(alpha = 0.14f))
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.52f), Color.White.copy(alpha = 0.12f))
                )
            }

            // Left Wide Mini Player Pill (real frosted Gaussian backdrop blur + crisp lift)
            BorderlessFrostedBox(
                modifier = Modifier
                    .weight(1f)
                    .height(62.dp)
                    .bouncyClickable(enabled = track != null, pressedScale = 0.97f, onClick = onOpenNowPlaying),
                shape = CircleShape,
                containerColor = colors.glassPill,
                elevation = 18.dp,
                hazeState = hazeState,
                blurRadius = 22.dp,
                tintAlphaOverride = dockTintAlpha
            ) {
                Box(modifier = Modifier.fillMaxWidth().fillMaxHeight().background(dockSheen)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .padding(start = 9.dp, end = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ArtworkImage(
                            artworkUri = track?.artworkUri,
                            fallbackSeed = track?.title ?: "MK",
                            useMinimalFallback = track == null,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track?.title ?: "MK音乐",
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (track == null) "点选歌曲开始聆听"
                                else if (track.isLiveStream) "LIVE · ${track.artist}"
                                else track.artist,
                                color = colors.textMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Single Play/Pause Circle (inert & subtly dimmed when queue is empty)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.playButtonBg.copy(alpha = if (track != null) 1f else 0.42f))
                                .bouncyClickable(enabled = track != null, pressedScale = 0.88f, onClick = onTogglePlay),
                            contentAlignment = Alignment.Center
                        ) {
                            if (playback.isBuffering && track != null) {
                                CircularProgressIndicator(
                                    color = colors.playButtonFg,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = if (playback.isPlaying && track != null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "播放暂停",
                                    tint = colors.playButtonFg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }

                    // Ultra-thin 2.5dp comet-tail cover-adaptive luminous gradient progress bar along bottom edge
                    if (track != null && !track.isLiveStream) {
                        val animCoverColor by animateColorAsState(
                            targetValue = playback.ambientPrimary,
                            animationSpec = tween(650),
                            label = "mini_progress_color"
                        )
                        val gradStops = computeAdaptiveProgressColors(
                            coverPrimary = animCoverColor,
                            isDark = colors.isDark,
                            isSlimBar = true
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .height(2.5.dp)
                                .clip(CircleShape)
                                .background(colors.liquidTrack)
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val fillW = (w * animatedProgress).coerceIn(0f, w)
                                if (fillW <= 0.5f) return@Canvas
                                val deepTail = gradStops[0]
                                val softBody = gradStops[1]
                                val vividFront = gradStops[2]
                                val minSpan = minOf(w, 120.dp.toPx())
                                val span = maxOf(fillW, minSpan)
                                val startX = fillW - span
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        0.00f to deepTail,
                                        0.38f to softBody.copy(alpha = 0.44f),
                                        0.72f to lerp(softBody, vividFront, 0.55f).copy(alpha = 0.84f),
                                        0.92f to vividFront.copy(alpha = 0.98f),
                                        1.00f to Color.White.copy(alpha = 0.96f),
                                        startX = startX,
                                        endX = fillW
                                    ),
                                    topLeft = Offset.Zero,
                                    size = Size(fillW, h)
                                )
                            }
                        }
                    }
                }
            }

            // Right Detached Circular Frosted Search Island (ONLY search entry)
            FrostedCircleIconButton(
                onClick = onOpenSearch,
                size = 62.dp,
                containerColor = colors.glassPill,
                hazeState = hazeState,
                blurRadius = 22.dp,
                tintAlphaOverride = dockTintAlpha
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight().background(dockSheen),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "搜索",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}
