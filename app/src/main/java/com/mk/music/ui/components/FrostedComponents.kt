package com.mk.music.ui.components

import android.graphics.drawable.BitmapDrawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.mk.music.R
import com.mk.music.ui.theme.LocalMkColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Q-bounce tactile press scale modifier using damped spring physics.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.945f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bouncy_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            enabled = enabled,
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
}

/**
 * Battery-friendly static ambient aura mesh (smoothly crossfades ONLY when cover palette changes).
 */
@Composable
fun AmbientAuraBackground(
    primaryAura: Color,
    secondaryAura: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalMkColors.current
    val animPrimary by animateColorAsState(
        targetValue = primaryAura,
        animationSpec = tween(durationMillis = 850),
        label = "aura_primary"
    )
    val animSecondary by animateColorAsState(
        targetValue = secondaryAura,
        animationSpec = tween(durationMillis = 850),
        label = "aura_secondary"
    )
    val alphaFactor = if (colors.isDark) 0.34f else 0.28f

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = colors.background)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animPrimary.copy(alpha = alphaFactor), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.08f),
                radius = size.width * 0.92f
            ),
            radius = size.width * 0.92f,
            center = Offset(size.width * 0.12f, size.height * 0.08f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animSecondary.copy(alpha = alphaFactor * 0.85f), Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.48f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.92f, size.height * 0.48f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(animPrimary.copy(alpha = alphaFactor * 0.55f), Color.Transparent),
                center = Offset(size.width * 0.25f, size.height * 0.95f),
                radius = size.width * 0.78f
            ),
            radius = size.width * 0.78f,
            center = Offset(size.width * 0.25f, size.height * 0.95f)
        )
    }
}

/**
 * Borderless frosted surface — ZERO white outline, relies on pure tonal translucency,
 * optional real-time GPU Gaussian backdrop blur (`HazeState`), and soft diffused elevation.
 */
@Composable
fun BorderlessFrostedBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(30.dp),
    containerColor: Color = LocalMkColors.current.glassSurface,
    elevation: Dp = 0.dp,
    hazeState: HazeState? = null,
    blurRadius: Dp = 18.dp,
    tintAlphaOverride: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalMkColors.current
    val shadowTint = if (colors.isDark) Color.Black.copy(alpha = 0.62f) else Color(0xFF141A29).copy(alpha = 0.16f)
    val surfaceModifier = if (hazeState != null) {
        val tintAlpha = tintAlphaOverride ?: if (colors.isDark) 0.68f else 0.76f
        Modifier.hazeChild(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = colors.background,
                tint = HazeTint(containerColor.copy(alpha = tintAlpha)),
                blurRadius = blurRadius,
                noiseFactor = 0f
            )
        )
    } else {
        Modifier.background(containerColor)
    }
    // NEVER draw hardware drop-shadow behind translucent glass cards (Android reveals shadow bounds
    // through translucent fills as a rectangular ghost block in both Light & Dark modes!).
    val canCastCleanShadow = elevation > 0.dp && (hazeState != null || containerColor.alpha >= 0.90f)
    val shadowModifier = if (canCastCleanShadow) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = shadowTint,
            spotColor = shadowTint
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .then(surfaceModifier),
        content = content
    )
}

@Composable
fun FrostedCircleIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    containerColor: Color = LocalMkColors.current.glassSurface,
    hazeState: HazeState? = null,
    blurRadius: Dp = 18.dp,
    tintAlphaOverride: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    BorderlessFrostedBox(
        modifier = modifier
            .size(size)
            .bouncyClickable(onClick = onClick),
        shape = CircleShape,
        containerColor = containerColor,
        elevation = 14.dp,
        hazeState = hazeState,
        blurRadius = blurRadius,
        tintAlphaOverride = tintAlphaOverride
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center, content = content)
    }
}

/**
 * Q-Bounce Elastic Worm Pager Indicator:
 * As you drag between hero cards, the active capsule stretches fluidly like a liquid droplet
 * bridging to the next dot, then rebounds with elastic spring tension.
 */
@Composable
fun ElasticWormPagerIndicator(
    pagerState: PagerState,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    if (pageCount <= 1) return
    val colors = LocalMkColors.current
    val dotDiameter = 6.dp
    val activeWidth = 22.dp
    val spacing = 7.dp

    val totalWidth = dotDiameter * (pageCount - 1) + activeWidth + spacing * (pageCount - 1)

    Canvas(
        modifier = modifier
            .width(totalWidth)
            .height(10.dp)
    ) {
        val dotPx = dotDiameter.toPx()
        val activePx = activeWidth.toPx()
        val gapPx = spacing.toPx()
        val centerY = size.height / 2f
        val radius = dotPx / 2f

        val rawPos = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
            .coerceIn(0f, (pageCount - 1).toFloat())

        // Draw subtle background dots first
        for (i in 0 until pageCount) {
            val baseX = i * (dotPx + gapPx) + (activePx - dotPx) * 0.5f
            drawCircle(
                color = colors.textSoft,
                radius = radius,
                center = Offset(baseX + radius, centerY)
            )
        }

        // Elastic stretching worm pill
        val floorIdx = rawPos.toInt().coerceIn(0, pageCount - 1)
        val frac = (rawPos - floorIdx).coerceIn(0f, 1f)
        val stretchFactor = 1f - abs(frac - 0.5f) * 2f // peaks at 0.5 mid-drag

        val headProgress = (frac * 1.45f).coerceIn(0f, 1f)
        val tailProgress = ((frac - 0.35f) / 0.65f).coerceIn(0f, 1f)

        val step = dotPx + gapPx
        val startX = floorIdx * step + tailProgress * step
        val endX = floorIdx * step + activePx + headProgress * step + stretchFactor * (gapPx * 0.45f)
        val pillH = dotPx * (1f - stretchFactor * 0.16f)

        drawRoundRect(
            color = colors.textPrimary,
            topLeft = Offset(startX, centerY - pillH / 2f),
            size = Size((endX - startX).coerceAtLeast(dotPx), pillH),
            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
        )
    }
}

/**
 * Editorial artwork renderer backed by 12 curated high-aesthetic default cover artworks
 * (anime, landscapes, portraits, neon night, pastel ocean, cozy lo-fi, aurora, vintage vinyl, etc.)
 * with exact per-cover palette sync for progress bars & ambient glow.
 */
@Composable
fun ArtworkImage(
    artworkUri: String?,
    fallbackSeed: String,
    modifier: Modifier = Modifier,
    gradientOverride: Pair<Color, Color>? = null,
    useMinimalFallback: Boolean = false,
    onPaletteExtracted: ((Color, Color) -> Unit)? = null,
    onImageDimensions: ((Int, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val coverIdx = remember(fallbackSeed) { abs(fallbackSeed.hashCode()) % defaultCoverPresets.size }
    val preset = defaultCoverPresets[coverIdx]
    val fallbackPair = remember(fallbackSeed, gradientOverride) {
        gradientOverride ?: (preset.primary to preset.secondary)
    }

    // Whenever artwork is missing, immediately sync ambient & progress colors to this exact default cover's tone!
    androidx.compose.runtime.LaunchedEffect(artworkUri, fallbackSeed) {
        if (artworkUri.isNullOrBlank()) {
            onPaletteExtracted?.invoke(fallbackPair.first, fallbackPair.second)
            onImageDimensions?.invoke(512, 512)
        }
    }

    Box(modifier = modifier) {
        if (gradientOverride != null || useMinimalFallback) {
            val styleIndex = if (useMinimalFallback) 0 else remember(fallbackSeed) { abs(fallbackSeed.hashCode()) % editorialCoverThemes.size }
            val theme = editorialCoverThemes[styleIndex]
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawEditorialDefaultCover(
                    styleIndex = styleIndex,
                    base = gradientOverride?.first ?: theme.base,
                    mid = gradientOverride?.second ?: theme.mid,
                    glow = theme.glow
                )
            }
        } else {
            Image(
                painter = painterResource(id = preset.drawableRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .crossfade(300)
                    .allowHardware(onPaletteExtracted == null && onImageDimensions == null)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = {
                    onPaletteExtracted?.invoke(fallbackPair.first, fallbackPair.second)
                    onImageDimensions?.invoke(512, 512)
                },
                onSuccess = { success ->
                    val drawable = success.result.drawable
                    val bmp = (drawable as? BitmapDrawable)?.bitmap
                    if (onImageDimensions != null) {
                        val w = bmp?.width ?: drawable.intrinsicWidth
                        val h = bmp?.height ?: drawable.intrinsicHeight
                        if (w > 0 && h > 0) onImageDimensions(w, h)
                    }
                    if (onPaletteExtracted != null && bmp != null) {
                        Palette.from(bmp).maximumColorCount(8).generate { pal ->
                            if (pal != null) {
                                val c1 = pal.getVibrantColor(
                                    pal.getLightVibrantColor(
                                        pal.getDominantColor(fallbackPair.first.toArgb())
                                    )
                                )
                                val c2 = pal.getMutedColor(
                                    pal.getDarkMutedColor(fallbackPair.second.toArgb())
                                )
                                onPaletteExtracted(Color(c1), Color(c2))
                            }
                        }
                    }
                }
            )
        }
    }
}

private data class DefaultCoverPreset(
    val drawableRes: Int,
    val primary: Color,
    val secondary: Color
)

/**
 * 12 Curated high-aesthetic default covers spanning anime, portraits, scenic landscapes, neon night,
 * pastel seascapes, cozy lo-fi, aurora, and vintage film — each paired with its calibrated ambient palette.
 */
private val defaultCoverPresets = listOf(
    DefaultCoverPreset(R.drawable.default_cover_01, Color(0xFFE0966C), Color(0xFF5C6994)), // 二次元天台日落
    DefaultCoverPreset(R.drawable.default_cover_02, Color(0xFF3E7C85), Color(0xFF8CAEB5)), // 晨雾雪山湖泊
    DefaultCoverPreset(R.drawable.default_cover_03, Color(0xFFB85A9E), Color(0xFF3B7A9E)), // 赛博雨夜霓虹
    DefaultCoverPreset(R.drawable.default_cover_04, Color(0xFFD49EA8), Color(0xFF9C92B2)), // 粉紫暮色海面
    DefaultCoverPreset(R.drawable.default_cover_05, Color(0xFFC69754), Color(0xFF7F8654)), // 逆光暖阳人像
    DefaultCoverPreset(R.drawable.default_cover_06, Color(0xFFC89452), Color(0xFF3D5B5C)), // 雨夜黑胶窗台
    DefaultCoverPreset(R.drawable.default_cover_07, Color(0xFFC76B38), Color(0xFF7A4C2E)), // 秋日红枫林路
    DefaultCoverPreset(R.drawable.default_cover_08, Color(0xFF6B78B4), Color(0xFF3B4268)), // 星空月影盐湖
    DefaultCoverPreset(R.drawable.default_cover_09, Color(0xFFA88B68), Color(0xFF7E8F78)), // 晨光复古黑胶
    DefaultCoverPreset(R.drawable.default_cover_10, Color(0xFF5EA8D0), Color(0xFFE2A8BC)), // 樱花海滨站台
    DefaultCoverPreset(R.drawable.default_cover_11, Color(0xFF4AB890), Color(0xFF315266)), // 北欧极光木屋
    DefaultCoverPreset(R.drawable.default_cover_12, Color(0xFF4E9EA8), Color(0xFFC89B66))  // 胶片夏日海岸
)

private data class EditorialCoverTheme(
    val base: Color,
    val mid: Color,
    val glow: Color
)

/**
 * 8 Harmonious, low-saturation Morandi / Frosted-Studio palettes tailored to MK音乐's aesthetic.
 */
private val editorialCoverThemes = listOf(
    // 0: 晨雾蓝灰 · Mist Slate Vinyl
    EditorialCoverTheme(Color(0xFF232D3F), Color(0xFF4F647E), Color(0xFFB3C7DC)),
    // 1: 烟熏松青 · Smoked Sage Waves
    EditorialCoverTheme(Color(0xFF1D2E2B), Color(0xFF42645D), Color(0xFFA2C2B8)),
    // 2: 暮色紫灰 · Dusk Mauve Arch
    EditorialCoverTheme(Color(0xFF2B2436), Color(0xFF5D4E6E), Color(0xFFB8A6C7)),
    // 3: 暖沙陶褐 · Warm Cashmere Horizon
    EditorialCoverTheme(Color(0xFF332A24), Color(0xFF705D50), Color(0xFFCBB6A2)),
    // 4: 雾岚靛青 · Indigo Soundbars
    EditorialCoverTheme(Color(0xFF1E2738), Color(0xFF415475), Color(0xFF9EB5D6)),
    // 5: 暮云玫瑰 · Muted Rose Orbit
    EditorialCoverTheme(Color(0xFF34242C), Color(0xFF6E4E5D), Color(0xFFC7A4B3)),
    // 6: 深海墨青 · Fjord Teal Sonar
    EditorialCoverTheme(Color(0xFF1A2B34), Color(0xFF395B6B), Color(0xFF96BBCB)),
    // 7: 月光银灰 · Moonlight Prism
    EditorialCoverTheme(Color(0xFF252931), Color(0xFF525A69), Color(0xFFB5BDC9))
)

private fun DrawScope.drawEditorialDefaultCover(
    styleIndex: Int,
    base: Color,
    mid: Color,
    glow: Color
) {
    val w = size.width
    val h = size.height
    val m = size.minDimension

    // 1. Rich multi-stop atmospheric base gradient
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(base, mid, base.copy(alpha = 0.94f)),
            start = Offset(0f, 0f),
            end = Offset(w, h)
        )
    )

    // 2. Soft diffused top-right studio aura orb
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(glow.copy(alpha = 0.36f), glow.copy(alpha = 0.08f), Color.Transparent),
            center = Offset(w * 0.74f, h * 0.24f),
            radius = m * 0.76f
        ),
        radius = m * 0.76f,
        center = Offset(w * 0.74f, h * 0.24f)
    )

    // 3. Secondary subtle counter-glow bottom-left
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
            center = Offset(w * 0.22f, h * 0.82f),
            radius = m * 0.56f
        ),
        radius = m * 0.56f,
        center = Offset(w * 0.22f, h * 0.82f)
    )

    val strokeThin = (m * 0.012f).coerceIn(1f, 3.5f)

    // 4. Distinct minimalist acoustic motif per template (0..7)
    when (styleIndex % 8) {
        0 -> {
            // Minimal Vinyl Disc with micro-grooves & frosted spindle (strictly dead-center!)
            val c = Offset(w * 0.5f, h * 0.5f)
            drawCircle(color = Color.White.copy(alpha = 0.10f), radius = m * 0.34f, center = c)
            listOf(0.34f, 0.28f, 0.22f, 0.16f).forEach { r ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.18f),
                    radius = m * r,
                    center = c,
                    style = Stroke(width = strokeThin)
                )
            }
            drawCircle(color = glow.copy(alpha = 0.45f), radius = m * 0.095f, center = c)
            drawCircle(color = base.copy(alpha = 0.85f), radius = m * 0.032f, center = c)
        }
        1 -> {
            // Layered Silk Acoustic Sine Waves
            for (waveIdx in 0..2) {
                val path = Path()
                val baseY = h * (0.44f + waveIdx * 0.12f)
                val amp = m * (0.09f - waveIdx * 0.015f)
                val phase = waveIdx * 1.15f
                val steps = 28
                for (s in 0..steps) {
                    val t = s.toFloat() / steps
                    val x = w * t
                    val y = baseY + sin(t * 2f * PI.toFloat() + phase) * amp
                    if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = Color.White.copy(alpha = 0.26f - waveIdx * 0.06f),
                    style = Stroke(width = strokeThin * 1.8f, cap = StrokeCap.Round)
                )
            }
            drawCircle(color = Color.White.copy(alpha = 0.16f), radius = m * 0.11f, center = Offset(w * 0.72f, h * 0.28f))
        }
        2 -> {
            // Overlapping Frosted Architectural Arches & Harmonic Ring
            drawCircle(color = Color.White.copy(alpha = 0.11f), radius = m * 0.30f, center = Offset(w * 0.38f, h * 0.50f))
            drawCircle(color = glow.copy(alpha = 0.22f), radius = m * 0.24f, center = Offset(w * 0.64f, h * 0.44f))
            drawCircle(
                color = Color.White.copy(alpha = 0.24f),
                radius = m * 0.30f,
                center = Offset(w * 0.38f, h * 0.50f),
                style = Stroke(width = strokeThin)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.20f),
                radius = m * 0.16f,
                center = Offset(w * 0.64f, h * 0.44f),
                style = Stroke(width = strokeThin)
            )
        }
        3 -> {
            // Minimal Bauhaus Sun Horizon & Meridian Arcs
            val sunCenter = Offset(w * 0.50f, h * 0.44f)
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(glow.copy(alpha = 0.52f), Color.White.copy(alpha = 0.10f)),
                    startY = sunCenter.y - m * 0.22f,
                    endY = sunCenter.y + m * 0.22f
                ),
                radius = m * 0.22f,
                center = sunCenter
            )
            drawLine(
                color = Color.White.copy(alpha = 0.26f),
                start = Offset(w * 0.16f, h * 0.60f),
                end = Offset(w * 0.84f, h * 0.60f),
                strokeWidth = strokeThin,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White.copy(alpha = 0.16f),
                start = Offset(w * 0.26f, h * 0.67f),
                end = Offset(w * 0.74f, h * 0.67f),
                strokeWidth = strokeThin,
                cap = StrokeCap.Round
            )
        }
        4 -> {
            // Floating Frosted Equalizer Pillars
            val heights = listOf(0.22f, 0.38f, 0.52f, 0.32f, 0.44f, 0.24f)
            val barW = m * 0.055f
            val gap = m * 0.042f
            val totalW = heights.size * barW + (heights.size - 1) * gap
            val startX = (w - totalW) / 2f
            heights.forEachIndexed { i, ratio ->
                val bh = m * ratio
                val x = startX + i * (barW + gap)
                val y = (h - bh) / 2f
                drawRoundRect(
                    color = Color.White.copy(alpha = if (i == 2 || i == 4) 0.32f else 0.18f),
                    topLeft = Offset(x, y),
                    size = Size(barW, bh),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
        5 -> {
            // Orbital Harmonic Ellipses + Pearl Node
            val c = Offset(w * 0.50f, h * 0.50f)
            listOf(0.36f, 0.25f).forEachIndexed { idx, r ->
                drawOval(
                    color = Color.White.copy(alpha = 0.22f - idx * 0.05f),
                    topLeft = Offset(c.x - m * r, c.y - m * (r * 0.62f)),
                    size = Size(m * r * 2f, m * r * 1.24f),
                    style = Stroke(width = strokeThin * 1.2f)
                )
            }
            drawCircle(color = glow.copy(alpha = 0.62f), radius = m * 0.065f, center = Offset(w * 0.74f, h * 0.36f))
            drawCircle(color = Color.White.copy(alpha = 0.22f), radius = m * 0.11f, center = c)
        }
        6 -> {
            // Expanding Sonar Ripples from Bottom-Right
            val origin = Offset(w * 0.72f, h * 0.66f)
            listOf(0.14f, 0.26f, 0.38f, 0.52f).forEachIndexed { idx, r ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f - idx * 0.055f),
                    radius = m * r,
                    center = origin,
                    style = Stroke(width = strokeThin * 1.2f)
                )
            }
            drawCircle(color = glow.copy(alpha = 0.52f), radius = m * 0.07f, center = origin)
        }
        else -> {
            // Sculptural Diagonal Frosted Glass Prism Ribbons
            val ribbon1 = Path().apply {
                moveTo(w * 0.15f, h)
                lineTo(w * 0.52f, 0f)
                lineTo(w * 0.76f, 0f)
                lineTo(w * 0.39f, h)
                close()
            }
            drawPath(ribbon1, color = Color.White.copy(alpha = 0.10f))
            val ribbon2 = Path().apply {
                moveTo(w * 0.44f, h)
                lineTo(w * 0.80f, 0f)
                lineTo(w * 0.94f, 0f)
                lineTo(w * 0.58f, h)
                close()
            }
            drawPath(ribbon2, color = glow.copy(alpha = 0.16f))
            drawCircle(
                color = Color.White.copy(alpha = 0.24f),
                radius = m * 0.18f,
                center = Offset(w * 0.50f, h * 0.50f),
                style = Stroke(width = strokeThin * 1.3f)
            )
        }
    }
}

/**
 * 6 Cohesive, low-saturation Morandi palettes for Radio Cards (harmonized with MK音乐's frosted mist theme).
 */
private val radioMorandiThemes = listOf(
    EditorialCoverTheme(Color(0xFF253142), Color(0xFF475C75), Color(0xFFAEC5DE)), // 雾蓝电波
    EditorialCoverTheme(Color(0xFF21322F), Color(0xFF3E5E57), Color(0xFF9EC2B8)), // 青松静谧
    EditorialCoverTheme(Color(0xFF2F283A), Color(0xFF564A68), Color(0xFFB7A8CA)), // 暮紫午夜
    EditorialCoverTheme(Color(0xFF352C26), Color(0xFF66564A), Color(0xFFCBB6A4)), // 暖咖人文
    EditorialCoverTheme(Color(0xFF1F3038), Color(0xFF3B5A68), Color(0xFF9BBDC9)), // 峡湾青灰
    EditorialCoverTheme(Color(0xFF362830), Color(0xFF654B58), Color(0xFFC6A5B3))  // 烟粉柔光
)

fun radioMorandiPalette(seed: String): Pair<Color, Color> {
    val t = radioMorandiThemes[abs(seed.hashCode()) % radioMorandiThemes.size]
    return t.base to t.mid
}

/**
 * Refined acoustic vector backdrop for Radio cards: harmonious Morandi gradient + subtle right-side
 * broadcast illustration (waves / vinyl / FM dial / equalizer) keeping left text 100% legible.
 */
@Composable
fun RadioCardArtBackdrop(
    seed: String,
    modifier: Modifier = Modifier
) {
    val styleIdx = remember(seed) { abs(seed.hashCode()) % radioMorandiThemes.size }
    val theme = radioMorandiThemes[styleIdx]

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Cohesive horizontal-diagonal Morandi studio gradient
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(theme.base, theme.mid, theme.base.copy(alpha = 0.96f)),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            )
        )

        // Subtle atmospheric light bloom anchored to upper-right
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(theme.glow.copy(alpha = 0.30f), theme.glow.copy(alpha = 0.06f), Color.Transparent),
                center = Offset(w * 0.84f, h * 0.22f),
                radius = h * 1.15f
            ),
            radius = h * 1.15f,
            center = Offset(w * 0.84f, h * 0.22f)
        )

        val strokeW = (h * 0.012f).coerceIn(1.2f, 2.6f)

        when (styleIdx) {
            0 -> {
                // Broadcast Signal Waves radiating from right edge
                val origin = Offset(w * 0.86f, h * 0.50f)
                listOf(0.22f, 0.38f, 0.55f, 0.72f).forEachIndexed { i, r ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.16f - i * 0.03f),
                        radius = h * r,
                        center = origin,
                        style = Stroke(width = strokeW)
                    )
                }
                drawCircle(color = theme.glow.copy(alpha = 0.32f), radius = h * 0.08f, center = origin)
            }
            1 -> {
                // Translucent Vinyl Record peeking from bottom-right
                val center = Offset(w * 0.86f, h * 0.82f)
                drawCircle(color = Color.White.copy(alpha = 0.08f), radius = h * 0.72f, center = center)
                listOf(0.72f, 0.58f, 0.44f, 0.30f).forEach { r ->
                    drawCircle(
                        color = Color.White.copy(alpha = 0.13f),
                        radius = h * r,
                        center = center,
                        style = Stroke(width = strokeW)
                    )
                }
                drawCircle(color = theme.glow.copy(alpha = 0.28f), radius = h * 0.16f, center = center)
            }
            2 -> {
                // Silky Dual FM Frequency Sine Ribbons
                for (row in 0..1) {
                    val path = Path()
                    val baseY = h * (0.44f + row * 0.16f)
                    val amp = h * (0.14f - row * 0.04f)
                    val steps = 36
                    for (s in 0..steps) {
                        val t = s.toFloat() / steps
                        val x = w * (0.28f + t * 0.74f)
                        val y = baseY + sin(t * 2.5f * PI.toFloat() + row * 1.3f) * amp
                        if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = Color.White.copy(alpha = 0.16f - row * 0.05f),
                        style = Stroke(width = strokeW * 1.5f, cap = StrokeCap.Round)
                    )
                }
            }
            3 -> {
                // Subtle Acoustic Equalizer Bars along bottom-right
                val bars = listOf(0.24f, 0.44f, 0.62f, 0.36f, 0.54f, 0.72f, 0.42f, 0.28f)
                val barW = h * 0.055f
                val gap = h * 0.045f
                val startX = w * 0.56f
                bars.forEachIndexed { idx, ratio ->
                    val bh = h * ratio * 0.68f
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.11f else 0.16f),
                        topLeft = Offset(startX + idx * (barW + gap), h - bh - h * 0.10f),
                        size = Size(barW, bh),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            4 -> {
                // Vintage Minimal FM Tuner Dial Arcs & Fine Tick Marks
                val center = Offset(w * 0.85f, h * 0.56f)
                val dialR = h * 0.58f
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = dialR,
                    center = center,
                    style = Stroke(width = strokeW)
                )
                for (deg in 120..240 step 15) {
                    val rad = deg * PI / 180.0
                    val inner = dialR * 0.82f
                    val outer = dialR * 0.96f
                    drawLine(
                        color = Color.White.copy(alpha = if (deg % 30 == 0) 0.22f else 0.11f),
                        start = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat()),
                        end = Offset(center.x + (cos(rad) * outer).toFloat(), center.y + (sin(rad) * outer).toFloat()),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }
            else -> {
                // Overlapping Frosted Glass Circles & Soft Diagonal Veil
                drawCircle(color = Color.White.copy(alpha = 0.08f), radius = h * 0.54f, center = Offset(w * 0.76f, h * 0.36f))
                drawCircle(color = theme.glow.copy(alpha = 0.14f), radius = h * 0.42f, center = Offset(w * 0.92f, h * 0.68f))
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = h * 0.42f,
                    center = Offset(w * 0.92f, h * 0.68f),
                    style = Stroke(width = strokeW)
                )
            }
        }
    }
}

fun deterministicArtPalette(seed: String): Pair<Color, Color> {
    val preset = defaultCoverPresets[abs(seed.hashCode()) % defaultCoverPresets.size]
    return preset.primary to preset.secondary
}

/**
 * Computes a 3-tone cover-adaptive luminous palette `[deepTail, softBody, vividFront]` calibrated for
 * both Dark and Light modes: calm deeper tail -> gentle eye-comfortable body -> high-saturation vivid front.
 */
fun computeAdaptiveProgressColors(
    coverPrimary: Color,
    isDark: Boolean,
    isSlimBar: Boolean = false,
    isDragging: Boolean = false
): List<Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(coverPrimary.toArgb(), hsl)
    val rawSat = hsl[1]
    val rawLit = hsl[2]
    // Preserve warm/muted Morandi hues (sand, rose, sage, mauve) down to 0.06 sat instead of snapping them to blue!
    val isMono = rawSat < 0.06f
    val hue = if (isMono) 212f else hsl[0]

    val softBody = if (isMono) {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (isDark) 0.14f else 0.15f, if (isDark) 0.68f else 0.64f)))
    } else if (isDark) {
        Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    hue,
                    (rawSat * 0.86f).coerceIn(0.14f, 0.44f),
                    (rawLit + 0.12f).coerceIn(0.58f, 0.72f)
                )
            )
        )
    } else {
        Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    hue,
                    (rawSat * 0.80f).coerceIn(0.14f, 0.38f),
                    (rawLit + 0.08f).coerceIn(0.58f, 0.68f)
                )
            )
        )
    }

    // Keep front saturation naturally proportional to the cover (NEVER force soft Morandi/silver covers into neon,
    // and in Light Mode lift lightness so the colored band glides smoothly into the white edge without a dark dip!)
    val vividFront = if (isMono) {
        Color(ColorUtils.HSLToColor(floatArrayOf(hue, if (isDark) 0.28f else 0.24f, if (isDark) 0.76f else 0.70f)))
    } else if (isDark) {
        val targetS = if (rawSat < 0.24f) (rawSat * 1.28f).coerceIn(0.18f, 0.40f)
        else (rawSat * 1.18f).coerceIn(0.38f, 0.66f)
        Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    hue,
                    targetS,
                    (rawLit + 0.15f).coerceIn(0.62f, 0.74f)
                )
            )
        )
    } else {
        val targetS = if (rawSat < 0.24f) (rawSat * 1.12f).coerceIn(0.18f, 0.36f)
        else (rawSat * 1.05f).coerceIn(0.32f, 0.56f)
        Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    hue,
                    targetS,
                    (rawLit + 0.14f).coerceIn(0.64f, 0.74f)
                )
            )
        )
    }

    val deepScale = if (isDark) 0.72f else 0.94f
    val deepTail = Color(
        red = (softBody.red * deepScale).coerceIn(0f, 1f),
        green = (softBody.green * deepScale).coerceIn(0f, 1f),
        blue = (softBody.blue * (deepScale + 0.02f).coerceAtMost(1f)).coerceIn(0f, 1f),
        alpha = 1f
    )

    val dragBoost = if (isDragging && !isSlimBar) 0.08f else 0f
    val tailAlpha = ((if (isDark) 0.08f else 0.14f) + dragBoost).coerceAtMost(0.30f)
    return listOf(
        deepTail.copy(alpha = tailAlpha),
        softBody,
        vividFront
    )
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%02d:%02d".format(min, sec)
}
