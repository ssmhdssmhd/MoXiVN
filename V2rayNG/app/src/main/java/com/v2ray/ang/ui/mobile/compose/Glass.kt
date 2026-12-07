package com.v2ray.ang.ui.mobile.compose

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Luxe palette: deep plum shadows lifted by rose, champagne gold, amethyst and ice blue.
 * Accent colours stay saturated so the dark glass panels read as jewellery, not as flat grey.
 */
object LuxeTokens {
    val rose = Color(0xFFE9A0B4)
    val wine = Color(0xFF8A2946)
    val champagne = Color(0xFFE7C9A9)
    val gold = Color(0xFFD7B58A)
    val violet = Color(0xFF9C7FD4)
    val ice = Color(0xFF8FB8D9)
    val magenta = Color(0xFFD4438E)
    val teal = Color(0xFF6FD3C7)

    val rainbow = listOf(rose, champagne, violet, ice, magenta, teal)

    /** Stable accent per item, so each row keeps its own jewel tone while scrolling. */
    fun accentFor(key: String): Color = rainbow[(key.hashCode() and 0x7FFFFFFF) % rainbow.size]

    fun iridescentBrush(darkTheme: Boolean): Brush {
        val alpha = if (darkTheme) 0.55f else 0.42f
        return Brush.linearGradient(
            listOf(
                rose.copy(alpha = alpha),
                gold.copy(alpha = alpha * 0.75f),
                violet.copy(alpha = alpha * 0.85f),
                ice.copy(alpha = alpha * 0.75f),
                rose.copy(alpha = alpha)
            )
        )
    }
}

private object GlassTokens {
    val darkAurora = listOf(
        LuxeTokens.magenta,
        LuxeTokens.champagne,
        LuxeTokens.violet,
        LuxeTokens.ice,
        LuxeTokens.wine,
        LuxeTokens.teal
    )
    val lightAurora = listOf(
        LuxeTokens.rose,
        LuxeTokens.champagne,
        LuxeTokens.violet,
        LuxeTokens.ice,
        LuxeTokens.magenta,
        LuxeTokens.teal
    )
}

private data class Sparkle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val paletteIndex: Int
)

/**
 * Starry aurora backdrop: a deep plum base, large drifting light pools in five colours, a soft
 * top spotlight and a dusting of twinkling stars. Glass panels above it pick up the moving colour.
 */
@Composable
fun GlassBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = LocalDarkTheme.current
) {
    val transition = rememberInfiniteTransition(label = "glassBackground")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 30000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )
    val counter by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 42000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "counter"
    )
    val twinkle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle"
    )
    val sparkles = remember {
        val random = Random(20261208)
        List(56) {
            Sparkle(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radius = 0.5f + random.nextFloat() * 1.6f,
                phase = random.nextFloat(),
                paletteIndex = random.nextInt(LuxeTokens.rainbow.size)
            )
        }
    }

    val base = if (darkTheme) listOf(Color(0xFF0C0812), Color(0xFF07050B), Color(0xFF050308))
    else listOf(Color(0xFFFDF9F7), Color(0xFFF7EDF0), Color(0xFFF2E7EC))
    val aurora = if (darkTheme) GlassTokens.darkAurora else GlassTokens.lightAurora
    val blobAlpha = if (darkTheme) 0.34f else 0.30f
    val blend = if (darkTheme) BlendMode.Screen else BlendMode.SrcOver

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(brush = Brush.verticalGradient(base))

        val width = size.width
        val height = size.height
        val minSide = size.minDimension

        drawAuroraBlob(
            color = aurora[0],
            center = Offset(width * (0.12f + 0.18f * drift), height * (0.10f + 0.08f * drift)),
            radius = minSide * 0.78f,
            alpha = blobAlpha,
            blendMode = blend
        )
        drawAuroraBlob(
            color = aurora[1],
            center = Offset(width * (0.92f - 0.22f * counter), height * (0.20f + 0.12f * counter)),
            radius = minSide * 0.86f,
            alpha = blobAlpha * 0.92f,
            blendMode = blend
        )
        drawAuroraBlob(
            color = aurora[2],
            center = Offset(width * (0.18f + 0.26f * counter), height * (0.62f - 0.14f * drift)),
            radius = minSide * 0.82f,
            alpha = blobAlpha * 0.78f,
            blendMode = blend
        )
        drawAuroraBlob(
            color = aurora[3],
            center = Offset(width * (0.86f - 0.16f * drift), height * (0.74f + 0.10f * counter)),
            radius = minSide * 0.72f,
            alpha = blobAlpha * 0.70f,
            blendMode = blend
        )
        drawAuroraBlob(
            color = aurora[4],
            center = Offset(width * (0.55f + 0.14f * counter), height * (0.94f - 0.10f * drift)),
            radius = minSide * 0.60f,
            alpha = blobAlpha * 0.62f,
            blendMode = blend
        )
        drawAuroraBlob(
            color = aurora[5],
            center = Offset(width * (0.04f + 0.10f * drift), height * (0.44f + 0.16f * counter)),
            radius = minSide * 0.52f,
            alpha = blobAlpha * 0.48f,
            blendMode = blend
        )

        // Soft spotlight falling from the top, like light through a window.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (darkTheme) 0.07f else 0.55f),
                    Color.Transparent
                ),
                startY = 0f,
                endY = height * 0.62f
            )
        )

        // Vignette keeps the edges moody and pushes the centre forward.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = if (darkTheme) 0.55f else 0.10f)
                ),
                center = Offset(width * 0.5f, height * 0.42f),
                radius = width * 1.05f
            )
        )

        sparkles.forEach { sparkle ->
            val pulse = abs(sin((twinkle + sparkle.phase) * 2f * PI.toFloat()))
            val starColor = LuxeTokens.rainbow[sparkle.paletteIndex]
            val alpha = (0.10f + 0.55f * pulse) * if (darkTheme) 1f else 0.45f
            drawCircle(
                color = starColor.copy(alpha = alpha),
                radius = sparkle.radius.dp.toPx(),
                center = Offset(width * sparkle.x, height * sparkle.y)
            )
        }
    }
}

private fun DrawScope.drawAuroraBlob(
    color: Color,
    center: Offset,
    radius: Float,
    alpha: Float,
    blendMode: BlendMode
) {
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = alpha),
                color.copy(alpha = alpha * 0.42f),
                Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center,
        blendMode = blendMode
    )
}

/**
 * Jewellery-glass panel: translucent plum fill with a top light catch, an iridescent hairline rim
 * and an optional coloured glow so cards feel lit rather than cut out.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    tintAlpha: Float = 0.58f,
    shadowElevation: Dp = 12.dp,
    borderWidth: Dp = 1.dp,
    highlight: Color = Color.White,
    glow: Color? = null
): Modifier {
    val darkTheme = LocalDarkTheme.current
    val fill = Brush.linearGradient(
        colors = listOf(
            highlight.copy(alpha = if (darkTheme) 0.10f else 0.60f),
            tint.copy(alpha = tintAlpha),
            tint.copy(alpha = (tintAlpha * 0.82f).coerceAtLeast(0.16f))
        )
    )
    val edge = if (darkTheme) {
        LuxeTokens.iridescentBrush(true)
    } else {
        Brush.linearGradient(
            listOf(
                highlight.copy(alpha = 0.90f),
                LuxeTokens.rose.copy(alpha = 0.28f),
                highlight.copy(alpha = 0.25f),
                LuxeTokens.violet.copy(alpha = 0.22f),
                highlight.copy(alpha = 0.80f)
            )
        )
    }
    val shaded = if (glow == null) {
        shadow(elevation = shadowElevation, shape = shape, clip = false)
    } else {
        shadow(
            elevation = shadowElevation,
            shape = shape,
            clip = false,
            ambientColor = glow.copy(alpha = 0.55f),
            spotColor = glow.copy(alpha = 0.40f)
        )
    }
    return shaded
        .clip(shape)
        .background(brush = fill, shape = shape)
        .border(width = borderWidth, brush = edge, shape = shape)
}

/**
 * Translucent app-bar surface with an iridescent bottom hairline, used by the top bars.
 */
@Composable
fun Modifier.glassBar(
    startAlpha: Float? = null,
    endAlpha: Float? = null
): Modifier {
    val darkTheme = LocalDarkTheme.current
    val surface = MaterialTheme.colorScheme.surface
    val top = startAlpha ?: if (darkTheme) 0.96f else 0.97f
    val bottom = endAlpha ?: if (darkTheme) 0.76f else 0.82f
    val hairline = if (darkTheme) {
        Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                LuxeTokens.rose.copy(alpha = 0.55f),
                LuxeTokens.champagne.copy(alpha = 0.65f),
                LuxeTokens.violet.copy(alpha = 0.50f),
                Color.Transparent
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color.Transparent,
                LuxeTokens.wine.copy(alpha = 0.35f),
                LuxeTokens.gold.copy(alpha = 0.45f),
                LuxeTokens.violet.copy(alpha = 0.30f),
                Color.Transparent
            )
        )
    }
    return this.drawWithContent {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(surface.copy(alpha = top), surface.copy(alpha = bottom))
            )
        )
        drawContent()
        val stroke = 1.dp.toPx()
        drawLine(
            brush = hairline,
            start = Offset(0f, size.height - stroke / 2f),
            end = Offset(size.width, size.height - stroke / 2f),
            strokeWidth = stroke
        )
    }
}
