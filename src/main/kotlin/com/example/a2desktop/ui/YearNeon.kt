package com.example.a2desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

// The Month Overview's squares as neon (2026-11-29, "keep the same format and colours, but make the colour inside each square more neon"), ONE file carried by both apps (the phone's page 0.7 and the desktop's year page): the
// grid, the colours and the numbers are exactly as they were, only each day's square is now a neon TUBE round a see-through middle — a thin crisp tube along the edge with a white-hot hairline inside it, light falling inwards from
// it, and a little glow in the clear space round it, the same make-up as the neon lines on the Calendar's day cells. Plain Compose drawing (no blur filters, no platform classes), so it looks the same on every phone and the desktop's
// tests can draw it. Everything is kept INSIDE the square (clipped to it): a neighbour's glow never washes over a square, and a column of days in a row reads as a string of lit tubes.
//
// Reworked the same evening ("I don't like the black line between the habits when there are several — connect the neon together — and take the middle out, make it transparent"): a day with several habits is now ONE tube, its
// colour running from one habit's to the next's along the way round (no gap, no divider), and the middle of the square is see-through (the first version filled each band with a dim body and a sheen).

/** The clear space, in dp, between the tube and the edge of its square — so two days in a row are separate lit tubes, and the glow has a little room. */
const val YEAR_NEON_EDGE_DP = 1.6f

/**
 * The light falling inwards from the tube: ten strokes centred on the tube's edge, widest and faintest first — (width in dp, strength) — so it fades smoothly towards the see-through middle (a few strokes show as rings on a phone's
 * screen). Only the inner half of each shows, so the light reaches 7 dp in at the most. The strengths are worked out so that, laid over each other, the light is 60% at the tube and falls away like a real glow (40% at 1.8 dp in, 20%
 * at 3.5 dp, 4% at 7 dp).
 */
val YEAR_NEON_HAZE: List<Pair<Float, Float>> = listOf(
    14f to 0.040f, 12f to 0.031f, 10f to 0.043f, 8.4f to 0.045f, 7f to 0.059f,
    5.8f to 0.075f, 4.6f to 0.095f, 3.6f to 0.119f, 2.6f to 0.153f, 1.8f to 0.200f,
)

/** The bloom spilling out of the tube into the clear space round it: strokes centred on the tube's edge, widest and faintest first — (width in dp, strength). Kept to about a dp, so it has faded away before the square's own edge cuts it off (a wider one showed as a lit box). */
val YEAR_NEON_BLOOM: List<Pair<Float, Float>> = listOf(2.8f to 0.08f, 1.8f to 0.16f)

/** The tube along the edge: its thickness in dp and how far its colour is brightened toward white (0 = the habit's own colour, 1 = white). */
const val YEAR_NEON_TUBE_DP = 1.7f
const val YEAR_NEON_TUBE_WHITENESS = 0.12f

/** The hot hairline inside the tube, like the white-hot middle of a real neon tube: thickness in dp (never under one pixel) and its whiteness. */
const val YEAR_NEON_CORE_DP = 0.8f
const val YEAR_NEON_CORE_WHITENESS = 0.80f

/** The corners of the tube are rounded by this fraction of its shorter side, never more than [YEAR_NEON_CORNER_MAX_DP]. */
const val YEAR_NEON_CORNER = 0.28f
const val YEAR_NEON_CORNER_MAX_DP = 5f

/** How much of a habit's share of the tube the colours of two neighbouring habits blend over, on each side of where they meet (0.35: a third of a share each way), so the tube runs from one colour to the next with no seam. */
const val YEAR_NEON_BLEND = 0.35f

/** A number's glow: how wide it spreads, as a fraction of the number's own size. */
const val YEAR_NEON_NUMBER_GLOW = 0.75f

/** The very faint wash of the habit's colour over the whole of the see-through middle: its strength, 0 (none) to 1. */
const val YEAR_NEON_TINT = 0.09f

/** The thin lines standing inside the middle (see [YearMiddle]): how many on each side, how far apart and how far in from the edge to the first (dp), and how bright they are against the tube (0..1). */
const val YEAR_NEON_LINES_PER_SIDE = 2
const val YEAR_NEON_LINE_SPACING_DP = 5.5f
const val YEAR_NEON_LINE_INSET_DP = 5f
const val YEAR_NEON_LINE_BRIGHTNESS = 0.55f

/** The light round one of the middle's lines: strokes centred on the line, widest and faintest first — (width in dp, strength). */
val YEAR_NEON_LINE_HAZE: List<Pair<Float, Float>> = listOf(4.6f to 0.07f, 3.2f to 0.11f, 2.0f to 0.17f)

/** A middle line's tube and its hot hairline (dp, never under one pixel), and the gap between the inside of the tube and the ends of a line (dp). */
const val YEAR_NEON_LINE_DP = 1.1f
const val YEAR_NEON_LINE_CORE_DP = 0.6f
const val YEAR_NEON_LINE_END_GAP_DP = 1.6f

/** How near the middle of a square a line may stand (dp): the room the number takes there — half of two digits at the biggest size, with a little to spare — so a line never runs through a number. */
const val YEAR_NEON_LINE_CLEAR_DP = 9.5f

/**
 * What fills the see-through middle of a square besides its number (2026-11-30, "the neon lights are looking good ... in the middle add multiple lines inside each to give it a better neon, or a slight, very transparent shade of the
 * colour"): a very faint [tint] of the habit's colour over the whole middle, and [linesPerSide] thin neon lines standing inside it on each side of the number, [spacingDp] apart, the first [insetDp] in from the edge — like the two
 * lines in the Calendar's day cells. A line is dimmer than the tube ([brightness], with a hot hairline) and takes the colour of the habit(s) at its place along the square (see [yearTubeStops]). Every square of a table is drawn
 * the same way, whatever it holds.
 */
@Immutable
class YearMiddle(
    val tint: Float = YEAR_NEON_TINT,
    val linesPerSide: Int = YEAR_NEON_LINES_PER_SIDE,
    val spacingDp: Float = YEAR_NEON_LINE_SPACING_DP,
    val insetDp: Float = YEAR_NEON_LINE_INSET_DP,
    val brightness: Float = YEAR_NEON_LINE_BRIGHTNESS,
)

/** One habit's part of a day's square: its colour, and the small number printed in it (null for none). */
class YearBand(val color: Color, val number: Int? = null)

/**
 * How the colours of the habits of one day are laid along the width of its tube, as (position 0..1, colour) stops for a gradient: each habit gets an equal share, holds its own colour in the middle of it and blends into the next
 * habit's over [YEAR_NEON_BLEND] of a share on each side of where they meet — one tube, no gap between the habits. One habit is simply its own colour all the way. Plain numbers, unit-tested.
 */
fun yearTubeStops(colors: List<Color>): List<Pair<Float, Color>> {
    if (colors.isEmpty()) return emptyList()
    val n = colors.size
    val blend = YEAR_NEON_BLEND / n
    return colors.flatMapIndexed { i, color ->
        val start = if (i == 0) 0f else i.toFloat() / n + blend
        val end = if (i == n - 1) 1f else (i + 1).toFloat() / n - blend
        listOf(start to color, end to color)
    }
}

/**
 * One day's square: ONE neon tube round a see-through middle, in the colour of the habit recorded that day — or, with several, running from one habit's colour to the next along its width with no gap (see [yearTubeStops]); nothing
 * at all if there are none (a day with no habit, or a date that doesn't exist). The habits share the width equally, and each one's [YearBand.number] is printed in white in the middle of its share with a glow in its colour, sized to
 * fit (see [overviewNumberSizeDp], never above [maxNumberDp]).
 */
@Composable
fun YearNeonSquare(bands: List<YearBand>, modifier: Modifier = Modifier, maxNumberDp: Float = OVERVIEW_NUMBER_MAX_DP, middle: YearMiddle = YearMiddle()) {
    if (bands.isEmpty()) {
        Box(modifier)
        return
    }
    val colors = bands.map { it.color }
    Box(modifier.clipToBounds().drawBehind { drawNeonTube(colors, middle) }) {
        Row(Modifier.fillMaxSize()) {
            bands.forEach { band ->
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    band.number?.let { YearNeonNumber(it, band.color, maxNumberDp) }
                }
            }
        }
    }
}

/**
 * Draws one day's tube into the area it is called on ([YEAR_NEON_EDGE_DP] in from the edges): the bloom in the clear space round it, the light falling inwards from it (and nothing in the middle), the tube itself and the white-hot
 * hairline inside it — all in the colours of [colors] laid along the width (see [yearTubeStops]).
 */
internal fun DrawScope.drawNeonTube(colors: List<Color>, middle: YearMiddle = YearMiddle()) {
    val stops = yearTubeStops(colors)
    if (stops.isEmpty()) return
    val edge = YEAR_NEON_EDGE_DP.dp.toPx()
    val width = size.width - 2f * edge
    val height = size.height - 2f * edge
    fun brush(whiteness: Float, from: Float, to: Float) =
        Brush.horizontalGradient(*stops.map { (position, color) -> position to lerp(color, Color.White, whiteness) }.toTypedArray(), startX = from, endX = to)
    if (width < 3f || height < 3f) { // too small for a tube: the plain colours
        drawRect(brush(0f, 0f, size.width))
        return
    }
    val topLeft = Offset(edge, edge)
    val area = Size(width, height)
    val corner = minOf(minOf(width, height) * YEAR_NEON_CORNER, YEAR_NEON_CORNER_MAX_DP.dp.toPx())
    val radius = CornerRadius(corner)
    val plain = brush(0f, edge, edge + width)
    // The bloom first (outside the tube, in the clear space round it).
    for ((strokeWidth, strength) in YEAR_NEON_BLOOM) {
        drawRoundRect(brush = plain, topLeft = topLeft, size = area, cornerRadius = radius, alpha = strength, style = Stroke(strokeWidth.dp.toPx()))
    }
    // The light falling inwards from the tube (the half of each stroke outside the tube is clipped away), then the faint wash of colour and the thin lines of the middle.
    val shape = Path().apply { addRoundRect(RoundRect(Rect(topLeft, area), radius)) }
    val tube = YEAR_NEON_TUBE_DP.dp.toPx()
    clipPath(shape) {
        for ((strokeWidth, strength) in YEAR_NEON_HAZE) {
            drawRoundRect(brush = plain, topLeft = topLeft, size = area, cornerRadius = radius, alpha = strength, style = Stroke(strokeWidth.dp.toPx()))
        }
        if (middle.tint > 0f) drawRoundRect(brush = plain, topLeft = topLeft, size = area, cornerRadius = radius, alpha = middle.tint)
        drawMiddleLines(middle, topLeft, area, tube) { whiteness -> brush(whiteness, edge, edge + width) }
    }
    // The tube along the edge, and the white-hot hairline inside it.
    val inner = Offset(topLeft.x + tube / 2f, topLeft.y + tube / 2f)
    val innerArea = Size(width - tube, height - tube)
    val innerRadius = CornerRadius(maxOf(corner - tube / 2f, 0f))
    drawRoundRect(brush = brush(YEAR_NEON_TUBE_WHITENESS, edge, edge + width), topLeft = inner, size = innerArea, cornerRadius = innerRadius, style = Stroke(tube))
    drawRoundRect(brush = brush(YEAR_NEON_CORE_WHITENESS, edge, edge + width), topLeft = inner, size = innerArea, cornerRadius = innerRadius, style = Stroke(maxOf(YEAR_NEON_CORE_DP.dp.toPx(), 1f)))
}

/**
 * Where the lines of [middle] stand in a square [widthDp] wide (the tube's area, edge to edge): dp in from the left edge, [YearMiddle.linesPerSide] of them from [YearMiddle.insetDp], [YearMiddle.spacingDp] apart — the right
 * side mirrors them. None nearer the middle than [YEAR_NEON_LINE_CLEAR_DP] (where the number is), so a narrow square — the phone's, where two bars either side of a digit would only look like a pause button — has none, and
 * only the faint tint. Plain numbers, unit-tested.
 */
fun yearLineOffsets(widthDp: Float, middle: YearMiddle): List<Float> =
    (0 until maxOf(middle.linesPerSide, 0)).map { middle.insetDp + it * middle.spacingDp }.filter { it < widthDp / 2f - YEAR_NEON_LINE_CLEAR_DP }

/**
 * The thin neon lines of [middle] inside a square (positions: see [yearLineOffsets]), each a faint glow, a crisp tube and a white-hot hairline, standing between the inside of the tube ([tubePx] thick) and a little short of its far
 * side. [brushOf] gives the square's colours (0 = the habit's own, 1 = white) laid along its width, so a line is the colour of whichever habit is at its place.
 */
private fun DrawScope.drawMiddleLines(middle: YearMiddle, topLeft: Offset, area: Size, tubePx: Float, brushOf: (Float) -> Brush) {
    if (middle.brightness <= 0f) return
    val margin = tubePx + YEAR_NEON_LINE_END_GAP_DP.dp.toPx()
    val top = topLeft.y + margin
    val bottom = topLeft.y + area.height - margin
    if (bottom - top < 4.dp.toPx()) return
    val centre = topLeft.x + area.width / 2f
    val lefts = yearLineOffsets(area.width / density, middle).map { topLeft.x + it.dp.toPx() }
    if (lefts.isEmpty()) return
    val plain = brushOf(0f)
    val tube = brushOf(YEAR_NEON_TUBE_WHITENESS)
    val core = brushOf(YEAR_NEON_CORE_WHITENESS)
    for (left in lefts) for (x in listOf(left, 2f * centre - left)) {
        for ((strokeWidth, strength) in YEAR_NEON_LINE_HAZE) {
            drawLine(plain, Offset(x, top), Offset(x, bottom), strokeWidth = strokeWidth.dp.toPx(), cap = StrokeCap.Round, alpha = strength * middle.brightness)
        }
        drawLine(tube, Offset(x, top), Offset(x, bottom), strokeWidth = YEAR_NEON_LINE_DP.dp.toPx(), cap = StrokeCap.Round, alpha = middle.brightness)
        drawLine(core, Offset(x, top), Offset(x, bottom), strokeWidth = maxOf(YEAR_NEON_LINE_CORE_DP.dp.toPx(), 1f), cap = StrokeCap.Round, alpha = minOf(1f, middle.brightness + 0.4f))
    }
}

/** A band's number: white, bold, in the middle, with a glow in the band's colour; sized to fit the band so it never spills (see [overviewNumberSizeDp]). */
@Composable
private fun YearNeonNumber(value: Int, color: Color, maxNumberDp: Float) {
    val text = value.toString()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize().clipToBounds(), contentAlignment = Alignment.Center) {
        val sizeDp = overviewNumberSizeDp(maxWidth.value, maxHeight.value, text.length, maxNumberDp)
        val size = with(density) { sizeDp.dp.toSp() }
        Text(
            text = text,
            color = Color.White,
            style = TextStyle(
                fontSize = size,
                lineHeight = size,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
                shadow = Shadow(color = lerp(color, Color.White, 0.15f), offset = Offset.Zero, blurRadius = with(density) { (sizeDp * YEAR_NEON_NUMBER_GLOW).dp.toPx() }),
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}
