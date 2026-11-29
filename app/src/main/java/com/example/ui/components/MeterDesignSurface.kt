package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.util.VendorLogoRenderer.MeterBackgroundDesign
import com.example.util.VendorLogoRenderer.MeterFontOption

/**
 * Resolves the bundled genuine Compose [FontFamily] for each of the 6 [MeterFontOption] values.
 */
@Composable
fun rememberMeterFontFamily(option: MeterFontOption): FontFamily {
    return remember(option) {
        FontFamily(
            Font(option.fontResId, FontWeight.Normal),
            Font(option.fontResId, FontWeight.Medium),
            Font(option.fontResId, FontWeight.Bold),
            Font(option.fontResId, FontWeight.Black)
        )
    }
}

/**
 * Renders any of the 6 visually distinct premium meter-background designs using native Compose
 * Canvas drawing, gradients, geometric textures, glassmorphism panels, and instrument details.
 */
@Composable
fun MeterDesignBackgroundBox(
    design: MeterBackgroundDesign,
    modifier: Modifier = Modifier,
    overlayAlpha: Float = 1f,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawMeterBackgroundDesign(design, overlayAlpha)
        }
        content()
    }
}

fun DrawScope.drawMeterBackgroundDesign(
    design: MeterBackgroundDesign,
    alphaMultiplier: Float = 1f
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val topColor = Color(design.bgTopInt).copy(alpha = alphaMultiplier)
    val midColor = Color(design.bgMiddleInt).copy(alpha = alphaMultiplier)
    val botColor = Color(design.bgBottomInt).copy(alpha = alphaMultiplier)
    val primaryAccent = Color(design.primaryAccentInt)
    val secondaryAccent = Color(design.secondaryAccentInt)

    // Base vertical gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(topColor, midColor, botColor)
        ),
        size = size
    )

    when (design) {
        MeterBackgroundDesign.PREMIUM_CHARCOAL -> {
            // Dark geometric carbon/diamond texture with subtle yellow/gold highlights
            val step = (w / 10f).coerceAtLeast(24f)
            var x = -h
            while (x < w + h) {
                drawLine(
                    color = Color.White.copy(alpha = 0.035f * alphaMultiplier),
                    start = Offset(x, 0f),
                    end = Offset(x + h, h),
                    strokeWidth = 1.2f
                )
                drawLine(
                    color = primaryAccent.copy(alpha = 0.045f * alphaMultiplier),
                    start = Offset(x + h, 0f),
                    end = Offset(x, h),
                    strokeWidth = 1.2f
                )
                x += step
            }
            // Top & bottom subtle gold accent trim bars
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        primaryAccent.copy(alpha = 0.55f * alphaMultiplier),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(w * 0.1f, 0f),
                size = Size(w * 0.8f, 3.5f)
            )
            drawRoundRect(
                color = primaryAccent.copy(alpha = 0.22f * alphaMultiplier),
                topLeft = Offset(8f, 8f),
                size = Size((w - 16f).coerceAtLeast(1f), (h - 16f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 1.5f)
            )
        }

        MeterBackgroundDesign.GLASS_PREMIUM -> {
            // Layered translucent panels, glassmorphism depth, and diagonal specular reflections
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.22f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, h * 0.18f),
                    radius = w * 0.55f
                ),
                center = Offset(w * 0.82f, h * 0.18f),
                radius = w * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryAccent.copy(alpha = 0.18f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.82f),
                    radius = w * 0.50f
                ),
                center = Offset(w * 0.18f, h * 0.82f),
                radius = w * 0.50f
            )
            // Frosted inner glass pane
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f * alphaMultiplier),
                        Color.White.copy(alpha = 0.04f * alphaMultiplier)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                ),
                topLeft = Offset(10f, 10f),
                size = Size((w - 20f).coerceAtLeast(1f), (h - 20f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(26f, 26f)
            )
            // Diagonal glass reflection sheen
            val sheenPath = Path().apply {
                moveTo(w * 0.12f, 0f)
                lineTo(w * 0.36f, 0f)
                lineTo(w * 0.14f, h)
                lineTo(0f, h)
                close()
            }
            drawPath(
                path = sheenPath,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.10f * alphaMultiplier),
                        Color.Transparent
                    )
                )
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f * alphaMultiplier),
                topLeft = Offset(10f, 10f),
                size = Size((w - 20f).coerceAtLeast(1f), (h - 20f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(26f, 26f),
                style = Stroke(width = 1.5f)
            )
        }

        MeterBackgroundDesign.DIGITAL_SPORT -> {
            // Futuristic automotive dashboard: deep navy/black, electric blue & cyan instrument telemetry
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryAccent.copy(alpha = 0.24f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.35f),
                    radius = w * 0.65f
                ),
                center = Offset(w * 0.5f, h * 0.35f),
                radius = w * 0.65f
            )
            // Precision instrument grid lines
            val gridCols = 8
            for (i in 1 until gridCols) {
                val gx = (w / gridCols) * i
                drawLine(
                    color = primaryAccent.copy(alpha = 0.055f * alphaMultiplier),
                    start = Offset(gx, 0f),
                    end = Offset(gx, h),
                    strokeWidth = 1f
                )
            }
            val gridRows = 6
            for (j in 1 until gridRows) {
                val gy = (h / gridRows) * j
                drawLine(
                    color = secondaryAccent.copy(alpha = 0.065f * alphaMultiplier),
                    start = Offset(0f, gy),
                    end = Offset(w, gy),
                    strokeWidth = 1f
                )
            }
            // Top electric-cyan tachometer bar ticks
            val tickCount = 24
            val marginX = w * 0.08f
            val usableW = (w - marginX * 2f).coerceAtLeast(10f)
            for (t in 0..tickCount) {
                val tx = marginX + (usableW / tickCount) * t
                val isMajor = t % 4 == 0
                val tickH = if (isMajor) 10f else 5f
                drawLine(
                    color = if (t > tickCount * 0.75) primaryAccent.copy(alpha = 0.7f * alphaMultiplier)
                    else secondaryAccent.copy(alpha = 0.45f * alphaMultiplier),
                    start = Offset(tx, 6f),
                    end = Offset(tx, 6f + tickH),
                    strokeWidth = if (isMajor) 2.2f else 1.2f
                )
            }
            // Corner HUD bracket reticles
            val bLen = 22f.coerceAtMost(w * 0.1f)
            val pad = 8f
            val hudColor = primaryAccent.copy(alpha = 0.75f * alphaMultiplier)
            // Top-left
            drawLine(hudColor, Offset(pad, pad), Offset(pad + bLen, pad), strokeWidth = 2.5f)
            drawLine(hudColor, Offset(pad, pad), Offset(pad, pad + bLen), strokeWidth = 2.5f)
            // Top-right
            drawLine(hudColor, Offset(w - pad - bLen, pad), Offset(w - pad, pad), strokeWidth = 2.5f)
            drawLine(hudColor, Offset(w - pad, pad), Offset(w - pad, pad + bLen), strokeWidth = 2.5f)
            // Bottom-left
            drawLine(hudColor, Offset(pad, h - pad), Offset(pad + bLen, h - pad), strokeWidth = 2.5f)
            drawLine(hudColor, Offset(pad, h - pad - bLen), Offset(pad, h - pad), strokeWidth = 2.5f)
            // Bottom-right
            drawLine(hudColor, Offset(w - pad - bLen, h - pad), Offset(w - pad, h - pad), strokeWidth = 2.5f)
            drawLine(hudColor, Offset(w - pad, h - pad - bLen), Offset(w - pad, h - pad), strokeWidth = 2.5f)
        }

        MeterBackgroundDesign.PLATINUM_MINIMAL -> {
            // Clean light silver appearance with subtle brushed metallic lines and crisp contrast frame
            val lineCount = 10
            for (i in 1 until lineCount) {
                val ly = (h / lineCount) * i
                drawLine(
                    color = Color(0xFFCBD5E1).copy(alpha = 0.35f * alphaMultiplier),
                    start = Offset(16f, ly),
                    end = Offset(w - 16f, ly),
                    strokeWidth = 1f
                )
            }
            drawRoundRect(
                color = Color(0xFF94A3B8).copy(alpha = 0.55f * alphaMultiplier),
                topLeft = Offset(8f, 8f),
                size = Size((w - 16f).coerceAtLeast(1f), (h - 16f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(22f, 22f),
                style = Stroke(width = 1.5f)
            )
            // Subtle cobalt top accent strip
            drawRect(
                color = primaryAccent.copy(alpha = 0.85f * alphaMultiplier),
                topLeft = Offset(w * 0.25f, 0f),
                size = Size(w * 0.5f, 3.5f)
            )
        }

        MeterBackgroundDesign.MIDNIGHT_NEON -> {
            // Dark premium background with glowing cyan + magenta neon outlines & synth horizon rays
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryAccent.copy(alpha = 0.22f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.2f, h * 0.25f),
                    radius = w * 0.55f
                ),
                center = Offset(w * 0.2f, h * 0.25f),
                radius = w * 0.55f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.20f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.8f, h * 0.75f),
                    radius = w * 0.55f
                ),
                center = Offset(w * 0.8f, h * 0.75f),
                radius = w * 0.55f
            )
            // Dual neon outer/inner illuminated rings
            drawRoundRect(
                color = secondaryAccent.copy(alpha = 0.55f * alphaMultiplier),
                topLeft = Offset(6f, 6f),
                size = Size((w - 12f).coerceAtLeast(1f), (h - 12f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(26f, 26f),
                style = Stroke(width = 2.0f)
            )
            drawRoundRect(
                color = primaryAccent.copy(alpha = 0.65f * alphaMultiplier),
                topLeft = Offset(12f, 12f),
                size = Size((w - 24f).coerceAtLeast(1f), (h - 24f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(22f, 22f),
                style = Stroke(width = 1.4f)
            )
        }

        MeterBackgroundDesign.EXECUTIVE_GOLD -> {
            // Premium black and gold combination with double-line executive frame & diamond corner crests
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryAccent.copy(alpha = 0.16f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.25f),
                    radius = w * 0.6f
                ),
                center = Offset(w * 0.5f, h * 0.25f),
                radius = w * 0.6f
            )
            drawRoundRect(
                color = primaryAccent.copy(alpha = 0.65f * alphaMultiplier),
                topLeft = Offset(7f, 7f),
                size = Size((w - 14f).coerceAtLeast(1f), (h - 14f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(24f, 24f),
                style = Stroke(width = 2.0f)
            )
            drawRoundRect(
                color = secondaryAccent.copy(alpha = 0.30f * alphaMultiplier),
                topLeft = Offset(13f, 13f),
                size = Size((w - 26f).coerceAtLeast(1f), (h - 26f).coerceAtLeast(1f)),
                cornerRadius = CornerRadius(19f, 19f),
                style = Stroke(width = 1.0f)
            )
            // Gold top crown bar
            drawRect(
                brush = Brush.horizontalGradient(
                    listOf(
                        Color.Transparent,
                        secondaryAccent.copy(alpha = 0.8f * alphaMultiplier),
                        Color.Transparent
                    )
                ),
                topLeft = Offset(w * 0.15f, 0f),
                size = Size(w * 0.7f, 3.5f)
            )
        }
    }
}
