package com.example.a2desktop.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect

// Same dark palette as the phone app (ui/theme/Color.kt): pure black behind translucent glass.
val DarkBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF18191C)
val DarkSurfaceVariant = Color(0xFF232429)
val DarkOnBackground = Color(0xFFF2F2F4)
val DarkOnSurfaceVariant = Color(0xFFAAAEB6)
val DarkPrimary = Color(0xFFAEBBFF)
val DarkOnPrimary = Color(0xFF141A5E)
val DarkPrimaryContainer = Color(0xFF3B4696)
val DarkOnPrimaryContainer = Color(0xFFE3E6FF)
val DarkTertiary = Color(0xFFF0AC72)

private val colorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    tertiary = DarkTertiary,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnBackground,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
)

@Composable
fun A2Theme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, content = content)
}

/**
 * How bright the snowy-white glow around the app's boxes is, from 0 (gone) to 1 (full strength): a quarter. As with the red neon (see
 * NEON_BRIGHTNESS in ui/NeonFrame.kt), the glow is drawn at full strength into one layer and the layer is shown at this fraction.
 */
const val WHITE_GLOW_BRIGHTNESS = 0.25f

/** The snowy white of the glow: very pale, with a hint of cold blue (the same white as the Life grid's still-to-come months). */
val SnowWhite = Color(0xFFE4EEFF)

/**
 * A soft snowy-white neon glow around a box of [shape], on the OUTSIDE only — the part of the glow that would fall inside the box is cut away, so
 * the box itself looks exactly as it did and there is only a halo around it. Drawn behind whatever follows it in the modifier chain, like the red
 * neon on today's Calendar cell. With [brightness] 0 it does nothing.
 */
fun Modifier.whiteGlow(shape: Shape, brightness: Float = WHITE_GLOW_BRIGHTNESS): Modifier = if (brightness <= 0f) this else drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    val radius = (outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
    val box = when (outline) {
        is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
        is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        is Outline.Generic -> outline.path
    }
    val reach = 40.dp.toPx() // how far outside the edges the glow can spill: the layer must be big enough to hold it
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.clipPath(box, ClipOp.Difference) // everything but the box itself
        canvas.saveLayer(Rect(-reach, -reach, size.width + reach, size.height + reach), androidx.compose.ui.graphics.Paint().apply { alpha = brightness })
        // (stroke width, blur spread, strength) of each layer, dp: the wide one is the haze, the narrow one the brighter rim.
        listOf(Triple(12.dp, 11.dp, 0.80f), Triple(6.dp, 4.dp, 0.95f)).forEach { (width, spread, strength) ->
            org.jetbrains.skia.Paint().use { paint ->
                paint.isAntiAlias = true
                paint.mode = PaintMode.STROKE
                paint.strokeWidth = width.toPx()
                paint.color = SnowWhite.copy(alpha = strength).toArgb()
                paint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, spread.toPx())
                canvas.nativeCanvas.drawRRect(RRect.makeXYWH(0f, 0f, size.width, size.height, radius), paint)
            }
        }
        canvas.restore() // the layer
        canvas.restore() // the cut-out
    }
}

/** The phone app's glass surface: translucent surface over black, thin soft border, faint top-down
 * white sheen (see the phone project's ui/theme/Glass.kt), with a snowy-white glow around it ([glow], see [whiteGlow]; 0 for none). */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    alpha: Float = 0.85f,
    color: Color = MaterialTheme.colorScheme.surface,
    glow: Float = WHITE_GLOW_BRIGHTNESS,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = shape,
        color = color.copy(alpha = alpha),
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 1.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
        modifier = modifier.whiteGlow(shape, glow),
    ) {
        Box(
            modifier = Modifier.drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.07f), Color.White.copy(alpha = 0f)),
                    ),
                )
            },
        ) {
            content()
        }
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    contentPadding: Dp = 16.dp,
    color: Color = MaterialTheme.colorScheme.surface,
    glow: Float = WHITE_GLOW_BRIGHTNESS,
    content: @Composable ColumnScope.() -> Unit,
) {
    GlassSurface(modifier = modifier, shape = shape, color = color, glow = glow) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}
