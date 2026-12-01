package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

// The month calendar on the 👾 page: the Calendar page's month grid (rounded day cells, the day number on the left, the shift's start and end underneath or
// OFF) drawn from plain values, with a 👾 on the day the countdown would go off by itself and the day it counts to filled in. Only Compose and Material3
// here (no Android classes, no app theme), so the desktop project can compile this very file and draw it at phone size — see its DayOffCountdownContentTest.

/** What a day cell says about work: a shift's start and end (already formatted), or OFF. */
data class CellWork(val start: String? = null, val end: String? = null, val off: Boolean = false) {
    val hasShift: Boolean get() = start != null
}

/** How tall a day cell is: the number row (16 dp) plus two lines of work times (2 x 11 dp), and a little air — the same as on the Calendar page. */
internal val DayOffCellHeight = 46.dp

/**
 * The calendar for choosing the day the countdown counts to. [chosen] is the day it counts to now (filled in); [automatic] is the day it counts to when
 * nothing is picked, the next days off from the work times (carries the 👾); [work] says what each day's cell shows of work. Tapping a day today or later
 * calls [onDate] — earlier days stay in view, dimmed, because they can't be counted to. The arrows move by month (not before this month, not past
 * three years ahead); the month shown follows [chosen] whenever that changes.
 */
@Composable
fun DayOffCalendar(
    today: LocalDate,
    chosen: LocalDate,
    automatic: LocalDate,
    work: (LocalDate) -> CellWork?,
    onDate: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstMonth = YearMonth.from(today)
    val lastMonth = firstMonth.plusMonths((WHEEL_MONTHS - 1).toLong())
    var shown by remember { mutableStateOf(YearMonth.from(chosen)) }
    LaunchedEffect(chosen) { shown = YearMonth.from(chosen) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            MonthArrow("‹", "Previous month", enabled = shown.isAfter(firstMonth)) { shown = shown.minusMonths(1) }
            Text(
                text = "${shown.month.getDisplayName(TextStyle.FULL, Locale.getDefault()).uppercase()} ${shown.year}",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            MonthArrow("›", "Next month", enabled = shown.isBefore(lastMonth)) { shown = shown.plusMonths(1) }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
            listOf(
                DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY,
            ).forEach { day ->
                Text(
                    text = day.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val leadingBlanks = (shown.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value + 7) % 7
        val totalCells = leadingBlanks + shown.lengthOfMonth()
        val paddedTotal = ((totalCells + 6) / 7) * 7
        (0 until paddedTotal).chunked(7).forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                week.forEach { index ->
                    if (index < leadingBlanks || index >= totalCells) {
                        Box(modifier = Modifier.weight(1f).height(DayOffCellHeight))
                    } else {
                        val date = shown.atDay(index - leadingBlanks + 1)
                        DayOffCell(
                            date = date,
                            isToday = date == today,
                            isChosen = date == chosen,
                            isAutomatic = date == automatic,
                            past = date.isBefore(today),
                            work = work(date),
                            onClick = { onDate(date) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthArrow(symbol: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { role = Role.Button; contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f))
    }
}

/**
 * One day, as on the Calendar page: the number on the left (today's in the accent colour), underneath the shift's start (accent) and end (dimmer) or a
 * small OFF. The day the countdown counts to is filled with the accent colour at 30% and outlined; the [isAutomatic] day carries the 👾 on the right.
 * A [past] day is dimmed and can't be tapped.
 */
@Composable
internal fun DayOffCell(
    date: LocalDate,
    isToday: Boolean,
    isChosen: Boolean,
    isAutomatic: Boolean,
    past: Boolean,
    work: CellWork?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val fill = when {
        isChosen -> colors.primary.copy(alpha = 0.30f)
        work?.hasShift == true -> colors.onSurface.copy(alpha = 0.06f)
        else -> Color.Transparent
    }
    val outline = when {
        isChosen -> colors.onSurface
        isToday -> colors.primary
        else -> null
    }
    val said = buildString {
        append(date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())).append(' ').append(date.dayOfMonth).append(' ')
        append(date.month.getDisplayName(TextStyle.FULL, Locale.getDefault()))
        when {
            work?.start != null -> append(", work ${work.start}${work.end?.let { " to $it" } ?: ""}")
            work?.off == true -> append(", day off")
        }
        if (isAutomatic) append(", your next days off")
        if (isChosen) append(", counting to this day")
    }
    Box(
        modifier = modifier
            .padding(1.5.dp)
            .height(DayOffCellHeight)
            .alpha(if (past) 0.4f else 1f)
            .clip(shape)
            .background(fill)
            .then(if (outline != null) Modifier.border(if (isChosen) 1.5.dp else 1.dp, outline, shape) else Modifier)
            .clickable(enabled = !past, onClick = onClick)
            .semantics { contentDescription = said },
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(start = 5.dp, end = 4.dp, top = 3.dp)) {
            Row(modifier = Modifier.fillMaxWidth().height(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = date.dayOfMonth.toString(),
                    color = if (isToday) colors.primary else colors.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (isToday) FontWeight.Black else FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                if (isAutomatic) Text("👾", fontSize = 13.sp, lineHeight = 15.sp)
            }
            when {
                work == null -> Unit
                work.start != null -> {
                    Text(work.start, color = colors.primary, fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    if (work.end != null) Text(work.end, color = colors.onSurfaceVariant, fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1)
                }
                work.off -> Text(
                    "OFF",
                    color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
