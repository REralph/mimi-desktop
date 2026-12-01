package com.example.a2desktop.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect

/**
 * How bright the whole neon frame is, from 0 (gone) to 1 (as bright as it was first drawn). It was turned down to half, then 10% lower
 * again (0.5 x 0.9): the glow and the tube are each drawn at full strength into one layer, and the layer is then shown at this fraction,
 * so everything is exactly this much as bright (not just each part's own strength, which would change how they add up).
 */
internal const val NEON_BRIGHTNESS = 0.45f

/** The red of the neon tube: strong and a little pink, like a red neon sign. */
internal val NeonRed = Color(0xFFFF1F2E)

/** What a neon tube looks like at its hottest, in the middle of the line: a very pale pink. */
internal val NeonCore = Color(0xFFFFD2CC)

/**
 * The glow of a red neon frame (or of another [color], 2026-11-26: the settings drop-down and the phone button wear one in their own colour), drawn *behind* the thing it frames and a little outside its
 * edges as well as inside them (so put it before any `clip`): a wide soft halo and a tighter, brighter one, both centred on the edge. With [enabled] false it does nothing.
 */
internal fun Modifier.neonGlow(
    corner: Dp,
    enabled: Boolean = true,
    color: Color = NeonRed,
    /** How bright the whole glow is (the layer's strength): [NEON_BRIGHTNESS] unless a frame has to stand out more (today's white one). */
    brightness: Float = NEON_BRIGHTNESS,
    /** 1 = the usual width of the glow; more makes it thicker (today's white one is 1.5). */
    thickness: Float = 1f,
): Modifier = if (!enabled) this else drawBehind {
    val radius = corner.toPx()
    val reach = 40.dp.toPx() // how far outside the edges the glow can spill: the layer must be big enough to hold it
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-reach, -reach, size.width + reach, size.height + reach), androidx.compose.ui.graphics.Paint().apply { alpha = brightness })
        // (stroke width, blur spread, strength) of each layer, dp: the wide one is the haze, the narrow one the bright rim.
        listOf(Triple(12.dp * thickness, 11.dp * thickness, 0.80f), Triple(6.dp * thickness, 4.dp * thickness, 0.95f)).forEach { (width, spread, strength) ->
            Paint().use { paint ->
                paint.isAntiAlias = true
                paint.mode = PaintMode.STROKE
                paint.strokeWidth = width.toPx()
                paint.color = color.copy(alpha = strength).toArgb()
                paint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, spread.toPx())
                canvas.nativeCanvas.drawRRect(RRect.makeXYWH(0f, 0f, size.width, size.height, radius), paint)
            }
        }
        canvas.restore()
    }
}

/**
 * The tube itself: a thin crisp red line (or [color]) along the edge with a paler, hotter line ([core]) inside it, drawn over the content (inside the `clip`, so
 * it is the last thing drawn within the shape). With [enabled] false it does nothing.
 */
internal fun Modifier.neonLine(
    corner: Dp,
    enabled: Boolean = true,
    color: Color = NeonRed,
    core: Color = NeonCore,
    /** How bright the whole tube is: [NEON_BRIGHTNESS] unless the frame has to stand out more (today's white one). */
    brightness: Float = NEON_BRIGHTNESS,
    /** 1 = the usual tube (3 dp with a 1.4 dp core); more makes it thicker (today's white one is 1.8). */
    thickness: Float = 1f,
): Modifier = if (!enabled) this else drawWithContent {
    drawContent()
    val radius = corner.toPx()
    val outer = 3.dp.toPx() * thickness
    val inner = 1.4.dp.toPx() * thickness
    drawIntoCanvas { it.saveLayer(Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint().apply { alpha = brightness }) }
    drawRoundRect(
        color, topLeft = Offset(outer / 2, outer / 2), size = Size(size.width - outer, size.height - outer),
        cornerRadius = CornerRadius(radius - outer / 2), style = Stroke(outer),
    )
    drawRoundRect(
        core, topLeft = Offset(outer / 2, outer / 2), size = Size(size.width - outer, size.height - outer),
        cornerRadius = CornerRadius(radius - outer / 2), style = Stroke(inner),
    )
    drawIntoCanvas { it.restore() }
}

/** The neon of the settings drop-down: a cool blue-white tube with a very pale core. */
internal val NeonSettings = Color(0xFF6FD6FF)
internal val NeonSettingsCore = Color(0xFFE3F8FF)

/** The neon green of a connected phone (the same green as the jelly phone's glow). */
internal val NeonConnected = Color(0xFF39FF14)

/**
 * A line of white neon along the bottom edge of what it is on (the Reference mode button when it is on, 2026-11-26): a short bright core with a soft glow round it, spilling a little below. Drawn behind the
 * content, outside any clip. With [enabled] false it does nothing.
 */
internal fun Modifier.neonUnderline(enabled: Boolean = true, color: Color = Color.White): Modifier = if (!enabled) this else drawBehind {
    val reach = 12.dp.toPx()
    val inset = size.width * 0.14f
    val y = size.height - 1.dp.toPx()
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-reach, -reach, size.width + reach, size.height + reach), androidx.compose.ui.graphics.Paint().apply { alpha = 0.9f })
        // The haze: wide and blurred, then a tighter bright one.
        listOf(Triple(7.dp, 6.dp, 0.55f), Triple(3.dp, 2.5.dp, 0.85f)).forEach { (width, spread, strength) ->
            Paint().use { paint ->
                paint.isAntiAlias = true
                paint.mode = PaintMode.STROKE
                paint.strokeWidth = width.toPx()
                paint.strokeCap = org.jetbrains.skia.PaintStrokeCap.ROUND
                paint.color = color.copy(alpha = strength).toArgb()
                paint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, spread.toPx())
                canvas.nativeCanvas.drawLine(inset, y, size.width - inset, y, paint)
            }
        }
        canvas.restore()
    }
    // The tube: a crisp line with a hotter middle.
    drawLine(color.copy(alpha = 0.95f), Offset(inset, y), Offset(size.width - inset, y), strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
}

/**
 * How bright a habit's neon is on a day's cell: well below the red neon of today, so the colours read as a quiet glow and never shout. The whole of it — tube and haze — is drawn into one layer shown at
 * this strength, so it is exactly this bright. (2026-11-27: the lines are thin, and they were asked to be "a bit lower" than the rings were.)
 */
internal const val HABIT_NEON_BRIGHTNESS = 0.5f

/** The most habit colours a cell's lines share between them (a seventh would be too crowded to tell apart). */
internal const val HABIT_NEON_MAX = 6

/**
 * The hot core down the middle of each habit line (2026-11-28: "a thin line, ever so thin, in the middle of the neon, where the light is really bright, and around it the faded neon colour"): a hairline this thin, in dp,
 * drawn at FULL strength over the faded line (the line and its haze stay at [HABIT_NEON_BRIGHTNESS]) — like the white-hot centre of a real neon tube.
 */
internal const val HABIT_CORE_DP = 0.8f

/** How far the core's colour is brightened toward white (0 = the habit's own colour, 1 = pure white): bright, but still a hint of the habit's colour. */
internal const val HABIT_CORE_WHITENESS = 0.6f

/** The core's colours along the line: [habitLineStops] with each colour brightened toward white by [HABIT_CORE_WHITENESS], so the core follows the shares the line gives each habit. Plain numbers, unit-tested. */
internal fun habitCoreStops(colors: List<Color>): List<Pair<Float, Color>> =
    habitLineStops(colors).map { (position, color) -> position to lerp(color, Color.White, HABIT_CORE_WHITENESS) }

/**
 * How the colours of the habits done on a day are laid along a line (2026-11-27): top to bottom, each colour gets the same share of the line, as (position 0..1, colour) stops for a gradient. Each colour
 * holds its own share and only blends into the next over a short stretch where they meet (15% of a share on each side), so one habit is a plain line in its colour and several are bands of equal length,
 * never one colour crowding the others out. A repeated colour is a share of its own — each habit done counts. At most [HABIT_NEON_MAX] are laid out. Plain numbers, unit-tested.
 */
internal fun habitLineStops(colors: List<Color>): List<Pair<Float, Color>> {
    val shown = colors.take(HABIT_NEON_MAX)
    if (shown.isEmpty()) return emptyList()
    val n = shown.size
    val blend = 0.15f / n // half of the stretch where two neighbours blend: 15% of one share
    return shown.flatMapIndexed { i, color ->
        val start = if (i == 0) 0f else i.toFloat() / n + blend
        val end = if (i == n - 1) 1f else (i + 1).toFloat() / n - blend
        listOf(start to color, end to color)
    }
}

/**
 * A day's habits as neon (2026-11-27, redesigned): not a ring round the edge but two thin vertical tubes INSIDE the cell, one near its left edge and one near its right, in the colour of the habit(s) done that
 * day — green habit, green lines. With several habits each line is shared out equally, top to bottom, between their colours (see [habitLineStops]). A crisp tube with a soft haze that glows into the cell;
 * everything is shown at [HABIT_NEON_BRIGHTNESS]. They stop short of the rounded corners. Drawn over the content, inside the `clip` (so nothing spills into the next cell); [inset] moves them further in
 * from the edge, to keep clear of another line there (today's white frame, the selected day's border). [fade] dims them for a day outside the month. With no [colors] it does nothing.
 */
internal fun Modifier.habitNeon(colors: List<Color>, corner: Dp, inset: Dp = 0.dp, fade: Float = 1f): Modifier = if (colors.isEmpty()) this else drawWithContent {
    drawContent()
    val stops = habitLineStops(colors)
    val edge = inset.toPx() + 4.dp.toPx() // from the cell's left and right edges to the tube
    val top = corner.toPx() * 0.9f
    val bottom = size.height - top
    if (stops.isEmpty() || bottom - top < 10.dp.toPx() || size.width < 2 * edge + 12.dp.toPx()) return@drawWithContent
    val shown = colors.take(HABIT_NEON_MAX)
    val length = bottom - top
    // Everything is drawn into one layer shown at HABIT_NEON_BRIGHTNESS, so the whole of it is exactly that bright.
    drawIntoCanvas { it.saveLayer(Rect(0f, 0f, size.width, size.height), androidx.compose.ui.graphics.Paint().apply { alpha = HABIT_NEON_BRIGHTNESS * fade }) }
    for (x in listOf(edge, size.width - edge)) {
        // The haze: a wide blurred stroke along the line, in each habit's colour over its equal share of the line (the blur runs neighbours together where they meet), glowing into the cell — the
        // cell's clip keeps it from spilling out.
        shown.forEachIndexed { i, color ->
            val y0 = top + length * i / shown.size
            val y1 = top + length * (i + 1) / shown.size
            drawIntoCanvas { canvas ->
                Paint().use { paint ->
                    paint.isAntiAlias = true
                    paint.mode = PaintMode.STROKE
                    paint.strokeWidth = 6.dp.toPx()
                    paint.strokeCap = org.jetbrains.skia.PaintStrokeCap.ROUND
                    paint.color = color.copy(alpha = 0.6f).toArgb()
                    paint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, 3.5.dp.toPx())
                    canvas.nativeCanvas.drawLine(x, y0, x, y1, paint)
                }
            }
        }
        // The tube itself: thin and crisp, one gradient down the whole line (each colour holds its share, see habitLineStops).
        drawLine(
            Brush.verticalGradient(*stops.toTypedArray(), startY = top, endY = bottom),
            Offset(x, top), Offset(x, bottom), strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round,
        )
    }
    drawIntoCanvas { it.restore() }
    // The hot core: a hairline down the middle of each line, at full strength (outside the dimmed layer above), in the habit colours brightened toward white — it is what makes the line look lit from inside.
    val coreStops = habitCoreStops(colors).toTypedArray()
    val core = maxOf(HABIT_CORE_DP.dp.toPx(), 1f)
    for (x in listOf(edge, size.width - edge)) {
        drawLine(Brush.verticalGradient(*coreStops, startY = top, endY = bottom), Offset(x, top), Offset(x, bottom), strokeWidth = core, cap = StrokeCap.Round, alpha = fade)
    }
}

/**
 * Today's frame when the day has a habit: white, so it cannot be mistaken for (or lost among) the habit colours. Since 2026-11-28 it is a THIN, bright line going round the edge of the cell's border (the tube is 0.6 of the red one's
 * 3 dp, about 1.8 dp, with a 0.84 dp hot core) with a soft glow of 0.9 the usual width — before, it was a thick frame (1.8 times the red tube, a glow 1.5 times as wide) that took up a lot of the cell. Since 2026-11-28 it is also about a third less bright (tube 0.95 -> 0.62, glow 0.5 -> 0.32: "the white light brightness down, slightly a bit less").
 */
internal val NeonTodayWhite = Color(0xFFEAF0FF)
internal val NeonTodayWhiteCore = Color.White
internal const val NEON_TODAY_WHITE_TUBE_BRIGHTNESS = 0.62f
internal const val NEON_TODAY_WHITE_GLOW_BRIGHTNESS = 0.32f
internal const val NEON_TODAY_WHITE_TUBE_THICKNESS = 0.6f
internal const val NEON_TODAY_WHITE_GLOW_THICKNESS = 0.9f

/** How far in from the cell's edge the habit lines move on a day wearing the white frame (the thin frame needs little room). The selected day has no border now (it rises with a light round it instead), so it needs none. */
internal const val HABIT_LINE_INSET_WHITE_TODAY_DP = 2
