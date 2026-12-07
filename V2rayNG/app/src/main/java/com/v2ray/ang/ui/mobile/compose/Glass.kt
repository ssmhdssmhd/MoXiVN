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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Liquid-glass palette: soft aurora lights that drift behind translucent panels.
 */
object GlassTokens {
    val lightAurora = listOf(
        Color(0xFF8FB8FF),
        Color(0xFFCDB4FF),
        Color(0xFF9BE7D2),
        Color(0xFFFFD3B0)
    )
    val darkAurora = listOf(
        Color(0xFF2B3F8F),
        Color(0xFF5B3AA0),
        Color(0xFF0F6B72),
        Color(0xFF7A3B62)
    )
}

/**
 * Animated aurora backdrop. Draws a soft vertical base plus a few large, slowly drifting radial
 * highlights so glass panels above it pick up moving light and colour.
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
            animation = tween(durationMillis = 26000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )
    val counter by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 34000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "counter"
    )

    val base = if (darkTheme) Color(0xFF090B11) else Color(0xFFF3F5FB)
    val top = if (darkTheme) Color(0xFF111420) else Color(0xFFFFFFFF)
    val aurora = if (darkTheme) GlassTokens.darkAurora else GlassTokens.lightAurora
    val blobAlpha = if (darkTheme) 0.50f else 0.40f

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(brush = Brush.verticalGradient(listOf(top, base)))

        val width = size.width
        val height = size.height
        val minSide = size.minDimension

        drawAuroraBlob(
            color = aurora[0],
            center = Offset(width * (0.16f + 0.16f * drift), height * (0.12f + 0.06f * drift)),
            radius = minSide * 0.64f,
            alpha = blobAlpha
        )
        drawAuroraBlob(
            color = aurora[1],
            center = Offset(width * (0.88f - 0.20f * counter), height * (0.24f + 0.10f * counter)),
            radius = minSide * 0.72f,
            alpha = blobAlpha * 0.92f
        )
        drawAuroraBlob(
            color = aurora[2],
            center = Offset(width * (0.22f + 0.22f * counter), height * (0.84f - 0.10f * drift)),
            radius = minSide * 0.66f,
            alpha = blobAlpha * 0.82f
        )
        drawAuroraBlob(
            color = aurora[3],
            center = Offset(width * (0.80f - 0.12f * drift), height * (0.92f - 0.08f * counter)),
            radius = minSide * 0.55f,
            alpha = blobAlpha * 0.62f
        )
    }
}

private fun DrawScope.drawAuroraBlob(
    color: Color,
    center: Offset,
    radius: Float,
    alpha: Float
) {
    if (radius <= 0f) return
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                color.copy(alpha = alpha),
                color.copy(alpha = alpha * 0.35f),
                Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

/**
 * Frosted liquid-glass panel: translucent tinted fill, a soft drop shadow and a light-catching
 * gradient edge. The fill stays translucent so the aurora backdrop shows through.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(22.dp),
    tint: Color = MaterialTheme.colorScheme.surface,
    tintAlpha: Float = 0.62f,
    shadowElevation: Dp = 10.dp,
    borderWidth: Dp = 1.dp,
    highlight: Color = Color.White
): Modifier {
    val darkTheme = LocalDarkTheme.current
    val fill = Brush.verticalGradient(
        colors = listOf(
            tint.copy(alpha = tintAlpha),
            tint.copy(alpha = (tintAlpha * 0.72f).coerceAtLeast(0.12f))
        )
    )
    val edge = Brush.linearGradient(
        colors = listOf(
            highlight.copy(alpha = if (darkTheme) 0.38f else 0.85f),
            highlight.copy(alpha = if (darkTheme) 0.05f else 0.12f),
            highlight.copy(alpha = if (darkTheme) 0.20f else 0.42f)
        )
    )
    return this
        .shadow(elevation = shadowElevation, shape = shape, clip = false)
        .clip(shape)
        .background(brush = fill, shape = shape)
        .border(width = borderWidth, brush = edge, shape = shape)
}

/**
 * Translucent bar surface with a light-catching bottom hairline, used by app bars.
 */
@Composable
fun Modifier.glassBar(
    startAlpha: Float? = null,
    endAlpha: Float? = null
): Modifier {
    val darkTheme = LocalDarkTheme.current
    val surface = MaterialTheme.colorScheme.surface
    val top = startAlpha ?: if (darkTheme) 0.88f else 0.94f
    val bottom = endAlpha ?: if (darkTheme) 0.62f else 0.68f
    val hairline = if (darkTheme) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.70f)
    return this.drawWithContent {
        drawRect(
            brush = Brush.verticalGradient(
                listOf(surface.copy(alpha = top), surface.copy(alpha = bottom))
            )
        )
        drawContent()
        val stroke = 1.dp.toPx()
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, hairline, Color.Transparent)
            ),
            start = Offset(0f, size.height - stroke / 2f),
            end = Offset(size.width, size.height - stroke / 2f),
            strokeWidth = stroke
        )
    }
}
