package com.example.a2desktop.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asSkiaPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import org.jetbrains.skia.Paint as SkiaPaint

// The Calendar's month grid scrolls: one long list of week rows (Monday to Sunday) from five years back to five years ahead, drawn lazily, so the mouse wheel moves
// smoothly down through the months instead of a button flipping one month at a time. Where a month begins a neon line (a white neon, softly faded like the glow round the app's boxes) is drawn between its days and the days of the month
// before — a staircase along the cell edges, since a week row usually holds the end of one month and the start of the next. The helpers here are plain functions of dates.

/** How many years before this one the grid goes back, and how many years after it goes on. */
internal const val GRID_YEARS_BACK = 5
internal const val GRID_YEARS_AHEAD = 5

/** The Monday of the week [date] is in — the grid starts its rows on Mondays, like every calendar in the app. */
internal fun mondayOf(date: LocalDate): LocalDate = date.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))

/** The Monday of the first week row of the grid: the week with 1 January, [GRID_YEARS_BACK] years before [today]'s year. */
internal fun gridAnchor(today: LocalDate): LocalDate = mondayOf(LocalDate.of(today.year - GRID_YEARS_BACK, 1, 1))

/** How many week rows the grid has: through the week with 31 December, [GRID_YEARS_AHEAD] years after [today]'s year. */
internal fun gridWeeks(today: LocalDate): Int =
    ChronoUnit.WEEKS.between(gridAnchor(today), mondayOf(LocalDate.of(today.year + GRID_YEARS_AHEAD, 12, 31))).toInt() + 1

/** The row of the grid that holds [date]. */
internal fun gridRowOf(anchor: LocalDate, date: LocalDate): Int = ChronoUnit.WEEKS.between(anchor, mondayOf(date)).toInt()

/** The row that holds the 1st of [month]: put at the top of the grid it shows that month from its first day, as the grid always did. */
internal fun monthStartRow(anchor: LocalDate, month: YearMonth): Int = gridRowOf(anchor, month.atDay(1))

/** The Monday that row [row] of the grid starts on. */
internal fun gridRowMonday(anchor: LocalDate, row: Int): LocalDate = anchor.plusWeeks(row.toLong())

/**
 * The month the grid is showing when row [topRow] is the first in view: the month of the Thursday of the third row — six rows are in view, so that is the month
 * most of them belong to. With a month's first row at the top (the grid's resting place for a month) it is always that month.
 */
internal fun monthShownAt(anchor: LocalDate, topRow: Int): YearMonth = YearMonth.from(gridRowMonday(anchor, topRow + 2).plusDays(3))

/** Where in the week starting [monday] a new month begins: the column (0 = Monday … 6 = Sunday) of the 1st, or null when no 1st falls in that week. */
internal fun firstOfMonthColumn(monday: LocalDate): Int? = (0..6).firstOrNull { monday.plusDays(it.toLong()).dayOfMonth == 1 }

/** Asks the grid to scroll to a month ([nonce] is new each time, so asking for the same month twice still scrolls). */
internal data class MonthJump(val month: YearMonth, val nonce: Int)

/**
 * How much room, in dp, the cells next to the white month line give up on the side that faces it (2026-12-01: "keep a gap at the line between the months … make both boxes smaller"): the last days of a month and
 * the first days of the next are smaller by this much on the edge toward the line, so the line has air on both sides of it. (The user said "2 centimetres" each side, which can't be meant literally; this is about
 * 2 mm on the screen. One number to change if it should be more or less.) The phone's file has its own number for its own cell size.
 */
internal const val MONTH_LINE_MARGIN_DP = 5

/** Which edges of a day's cell face the white month line. */
internal data class MonthLineEdges(val top: Boolean = false, val bottom: Boolean = false, val start: Boolean = false, val end: Boolean = false) {
    val any: Boolean get() = top || bottom || start || end
}

/**
 * Which sides of [date]'s cell face the month line (a staircase along the cell edges between the last days of a month and the first of the next, so a cell has none, one or two): the top of a day in the first seven
 * days of its month (the cell above it is last month's), the bottom of one in the last seven, the left of the 1st and the right of the month's last day (unless that is the edge of the week, where the line is the one
 * above or below). Plain function of the date: the phone's MonthScroll.kt has the same one.
 */
internal fun monthLineEdges(date: LocalDate): MonthLineEdges {
    val column = date.dayOfWeek.value - 1
    val length = date.lengthOfMonth()
    return MonthLineEdges(
        top = date.dayOfMonth <= 7,
        bottom = date.dayOfMonth > length - 7,
        start = date.dayOfMonth == 1 && column > 0,
        end = date.dayOfMonth == length && column < 6,
    )
}

/**
 * Draws the soft white neon line for a month that begins in the week row at [top] (its y in the grid, [height] tall), between its cells and the cells of the month before:
 * if the 1st is a Monday, straight across the top of the row; otherwise along the top of the new month's cells to the right of the 1st, down the edge between the last day
 * of the old month and the 1st, and along the bottom of the old month's cells to its left. [gap] is the space between cells (the line runs down the middle of it).
 */
internal fun DrawScope.drawMonthLine(column: Int, top: Float, height: Float, gap: Float) {
    val cellWidth = (size.width - 6 * gap) / 7f
    val yTop = top - gap / 2f
    val yBottom = top + height + gap / 2f
    val xEdge = column * (cellWidth + gap) - gap / 2f
    val path = Path().apply {
        if (column == 0) {
            moveTo(0f, yTop)
            lineTo(size.width, yTop)
        } else {
            moveTo(size.width, yTop)
            lineTo(xEdge, yTop)
            lineTo(xEdge, yBottom)
            lineTo(0f, yBottom)
        }
    }
    // The same soft fade as the glow round the app's boxes (see whiteGlow in theme/Theme.kt), in the same snowy white: blurred strokes, wide and faint under narrow and bright, so the light falls away smoothly on
    // both sides of a thin bright rim instead of in steps. They are drawn at full strength into one layer, and the layer is shown at NEON_LINE_STRENGTH (half) so the overlap doesn't add up.
    val skiaPath = path.asSkiaPath()
    val reach = 16.dp.toPx()
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(-reach, -reach, size.width + reach, size.height + reach), androidx.compose.ui.graphics.Paint().apply { alpha = NEON_LINE_STRENGTH })
        // (stroke width, blur spread, strength) of each layer, dp: the haze, a soft middle, and the rim.
        listOf(Triple(6.dp, 3.5.dp, 0.75f), Triple(2.6.dp, 1.4.dp, 0.9f), Triple(1.5.dp, 0.4.dp, 1f)).forEach { (width, spread, strength) ->
            SkiaPaint().use { paint ->
                paint.isAntiAlias = true
                paint.mode = PaintMode.STROKE
                paint.strokeWidth = width.toPx()
                paint.strokeCap = PaintStrokeCap.ROUND
                paint.strokeJoin = PaintStrokeJoin.ROUND
                paint.color = NEON_LINE.copy(alpha = strength).toArgb()
                paint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, spread.toPx())
                canvas.nativeCanvas.drawPath(skiaPath, paint)
            }
        }
        canvas.restore()
    }
}

/** The colour of the line between months: a white neon, the pale cold white of the glow round the boxes (it was a plain white, then an electric blue from 2026-11-25 to 2026-11-26) — and how bright the whole faded line is, half. */
internal val NEON_LINE = Color(0xFFE4EEFF)
internal const val NEON_LINE_STRENGTH = 0.5f

/** How many days ahead of today the skin-care plan is worked out for the grid's evening codes (about three years; further on, days show no code). */
internal const val GRID_PLAN_DAYS = 3 * 366
