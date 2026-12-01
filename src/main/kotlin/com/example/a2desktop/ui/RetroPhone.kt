package com.example.a2desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The retro "jelly" mobile phone (2026-11-27): a chunky 90s handset in translucent candy plastic — a stub aerial, a speaker slot, a little green LCD and a grid of keys — drawn with plain shapes, so it
// looks the same on every device and in the tests. It shows whether the phone and the PC are connected: connected, a NEON GREEN glow lights up the background behind it and its screen is lit with signal
// bars; otherwise the plastic is dull, there is no glow and the screen is dark. The same file is on the PC and on the phone (only the package line differs; a test checks it).

/** The neon the connected phone glows with. */
internal val JellyNeon = Color(0xFF39FF14)

/** The lit LCD, and its dark ink. */
private val LcdLit = Color(0xFF9DFF8F)
private val LcdInk = Color(0xFF0E3B12)
private val LcdOff = Color(0xFF26332B)

/** The jelly plastic, top to bottom: translucent violet to blue when connected, a dull grey when not. */
private val JellyOnTop = Color(0xE08B6BFF)
private val JellyOnBottom = Color(0xE04FA3FF)
private val JellyOffTop = Color(0xB07F7A95)
private val JellyOffBottom = Color(0xB05E6C80)

/**
 * The jelly phone, [size] square (the phone stands in the middle with room round it for the glow). [connected] lights it: a neon glow behind it, a lit screen with signal bars, brighter plastic;
 * not connected it is dull, with a dark screen and no glow.
 */
@Composable
fun RetroPhone(connected: Boolean, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension / 48f // one unit of the 48 x 48 drawing
        fun x(v: Float) = v * s
        fun round(left: Float, top: Float, width: Float, height: Float, radius: Float, fill: Brush? = null, color: Color = Color.Unspecified, stroke: Float? = null) {
            val tl = Offset(x(left), x(top))
            val sz = Size(x(width), x(height))
            val cr = CornerRadius(x(radius))
            when {
                stroke != null -> drawRoundRect(color, tl, sz, cr, style = Stroke(x(stroke)))
                fill != null -> drawRoundRect(fill, tl, sz, cr)
                else -> drawRoundRect(color, tl, sz, cr)
            }
        }

        if (connected) drawGlow(s)

        // The stub aerial, then the body in jelly plastic.
        val top = if (connected) JellyOnTop else JellyOffTop
        val bottom = if (connected) JellyOnBottom else JellyOffBottom
        round(28f, 2.5f, 3.6f, 8f, 1.8f, color = top)
        round(12f, 7f, 22f, 38f, 6.5f, fill = Brush.verticalGradient(listOf(top, bottom), startY = x(7f), endY = x(45f)))

        // The works showing through the plastic, and its shine.
        round(15f, 22.5f, 16f, 20f, 3f, color = Color.Black.copy(alpha = 0.18f))
        round(13.4f, 10f, 2.6f, 30f, 1.3f, color = Color.White.copy(alpha = if (connected) 0.30f else 0.18f))
        round(14.5f, 8.1f, 15f, 2.6f, 1.3f, color = Color.White.copy(alpha = if (connected) 0.24f else 0.14f))
        round(12f, 7f, 22f, 38f, 6.5f, color = Color.White.copy(alpha = if (connected) 0.50f else 0.26f), stroke = 1.1f)

        // The speaker slot and the screen.
        round(21f, 9.6f, 6f, 1.2f, 0.6f, color = Color.Black.copy(alpha = 0.45f))
        round(15.5f, 12.5f, 15f, 8.5f, 1.8f, color = if (connected) LcdLit else LcdOff)
        round(15.5f, 12.5f, 15f, 8.5f, 1.8f, color = Color.Black.copy(alpha = 0.5f), stroke = 0.8f)
        if (connected) {
            // Signal bars, growing taller from the left.
            for (i in 0 until 4) {
                val h = 1.6f + i * 1.0f
                round(17.4f + i * 2.3f, 19.6f - h, 1.4f, h, 0.3f, color = LcdInk)
            }
        } else {
            // A dash: nothing is coming in.
            round(19f, 16.3f, 8f, 1f, 0.5f, color = Color.White.copy(alpha = 0.18f))
        }

        // The keys: three across, four down.
        for (row in 0 until 4) for (col in 0 until 3) {
            round(16.1f + col * 5.8f, 24.6f + row * 4.2f, 4.2f, 2.7f, 1.2f, color = Color.White.copy(alpha = if (connected) 0.62f else 0.34f))
        }
    }
}

/** The neon behind the phone: a soft round glow and, hugging the body, wider and wider strokes that fade — the same way the neon tick glows. */
private fun DrawScope.drawGlow(s: Float) {
    val centre = Offset(23f * s, 26f * s)
    drawCircle(
        brush = Brush.radialGradient(listOf(JellyNeon.copy(alpha = 0.55f), JellyNeon.copy(alpha = 0.20f), Color.Transparent), center = centre, radius = 24f * s),
        radius = 24f * s,
        center = centre,
    )
    for ((width, alpha) in listOf(9f to 0.10f, 6f to 0.16f, 3.5f to 0.28f)) {
        drawRoundRect(JellyNeon.copy(alpha = alpha), Offset((12f - width / 2f) * s, (7f - width / 2f) * s), Size((22f + width) * s, (38f + width) * s), CornerRadius((6.5f + width / 2f) * s), style = Stroke(width * s))
    }
}
