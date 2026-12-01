package com.example.a2desktop.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.theme.GlassCard
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

// The month wheel (2026-11-29): while the Calendar's month grid is scrolled, a small card slides in between the Supplements and the Skin care and names the months as they go past, like a wheel turning —
// the month in the middle at full brightness, the one above it (and below) a little dimmer (80%) and the ones further away fading out — and goes again five seconds after the scrolling stops. The helpers
// here are plain functions of dates and numbers; the card is a small composable.

/** How long the wheel stays after the scrolling stops, in milliseconds (a variable only so the tests need not wait five seconds). */
internal var WHEEL_HIDE_MS = 5_000L

/**
 * Where a date is on the months' number line: the month's index (year x 12 + month) and how far through the month the date is (0 at its start, 1 at its end) — the middle of a month is its index + 0.5. The
 * wheel turns continuously as this moves.
 */
internal fun monthPosition(date: LocalDate): Float = (date.year * 12 + date.monthValue - 1) + (date.dayOfMonth - 0.5f) / date.lengthOfMonth()

/**
 * The wheel's position when the month grid has row [topRow] first in view and is scrolled [fraction] (0..1) of the way to the next row: the reading line is the Thursday of the third row — the same one the
 * month's name above the grid goes by (see [monthShownAt]) — so the wheel and that name always agree.
 */
internal fun monthPositionAt(anchor: LocalDate, topRow: Int, fraction: Float): Float {
    val days = fraction.coerceIn(0f, 1f) * 7f
    val whole = floor(days).toLong()
    val date = gridRowMonday(anchor, topRow + 2).plusDays(3).plusDays(whole)
    return monthPosition(date) + (days - whole) / date.lengthOfMonth()
}

/** The month with number [index] on the line (see [monthPosition]). */
internal fun monthOfIndex(index: Int): YearMonth = YearMonth.of(Math.floorDiv(index, 12), Math.floorMod(index, 12) + 1)

/** One month on the wheel: which [month], how many months from the middle it sits ([offset]: negative above the middle, positive below) and how bright it is ([alpha]). */
internal data class WheelMonth(val month: YearMonth, val offset: Float, val alpha: Float)

/**
 * How bright a month [distance] months from the middle of the wheel is: full in the middle, 80% a whole month away (the month above and the month below), then fading to nothing by about two months
 * out ("slightly dimmer at the top, brighter as it comes in, most in the middle, and slowly fading away").
 */
internal fun wheelAlpha(distance: Float): Float {
    val d = abs(distance)
    return when {
        d <= 1f -> 1f - 0.2f * d
        d >= 2.2f -> 0f
        else -> 0.8f * (2.2f - d) / 1.2f
    }
}

/** The months on the wheel when it is at [position]: every month that is bright enough to see, top to bottom. */
internal fun wheelMonths(position: Float): List<WheelMonth> {
    val first = floor(position - 2.2f).toInt()
    val last = ceil(position + 2.2f).toInt()
    return (first..last).mapNotNull { index ->
        val offset = (index + 0.5f) - position
        val alpha = wheelAlpha(offset)
        if (alpha <= 0.01f) null else WheelMonth(monthOfIndex(index), offset, alpha)
    }
}

/** How tall one row of months is on the card, and how many rows tall the card's window is. */
private const val MONTH_WHEEL_ROW_DP = 28
private const val MONTH_WHEEL_ROWS = 5

/** The wheel's card (PC1.18): a window five rows tall with the months turning through it, the one at [position] in the middle. */
@Composable
internal fun MonthWheelCard(position: Float, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier.fillMaxWidth().devRef("1.18", "Month wheel card"), contentPadding = 10.dp) {
        Box(modifier = Modifier.fillMaxWidth().height((MONTH_WHEEL_ROW_DP * MONTH_WHEEL_ROWS).dp).clipToBounds()) {
            wheelMonths(position).forEach { wheel ->
                val middle = abs(wheel.offset) < 0.5f
                Text(
                    wheel.month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + wheel.month.year,
                    fontSize = if (middle) 18.sp else 14.sp,
                    fontWeight = if (middle) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.Center).offset(y = (MONTH_WHEEL_ROW_DP * wheel.offset).dp).alpha(wheel.alpha).padding(horizontal = 6.dp),
                )
            }
        }
    }
}
