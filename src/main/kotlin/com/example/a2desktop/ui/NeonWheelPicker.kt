package com.example.a2desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as DateTextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// The neon scroll wheels for picking when the 👾 countdown counts to: a date wheel (today onwards, each day tinted red where you work and green where you
// are off), a month wheel, an hour wheel and a minute wheel. Desktop and phone carry this same file — only the package line differs, and a test fails if
// they ever do. Plain Compose and Material3 only. Each wheel shows five rows with the chosen one in the middle: the rows ahead and behind glow in a
// softer, shaded neon and the chosen one burns brighter with a little more glow. Scroll the mouse wheel over a wheel, drag it, or tap a row to bring it
// to the middle.

/** How many rows a wheel shows, and how tall each is. */
const val WHEEL_ROWS = 5
const val WHEEL_ROW_DP = 34

/** The dates the date wheel offers: today and the 730 days after it. And the months the month wheel offers: this one and the 35 after it. */
const val WHEEL_DAYS = 731
const val WHEEL_MONTHS = 36

val WheelGreen = Color(0xFF39FF7E)
val WheelRed = Color(0xFFFF3355)
val WheelNeutral = Color(0xFFC3CCDD)

/** What a day is for the date wheel's colours: a day with a shift, a day off, or one the work times don't cover. */
enum class DayTone { WORK, OFF, UNKNOWN }

/** The neon colour of a [DayTone]: red for work, green for a day off, a cool white where nothing is known. */
fun neonOf(tone: DayTone): Color = when (tone) {
    DayTone.WORK -> WheelRed
    DayTone.OFF -> WheelGreen
    DayTone.UNKNOWN -> WheelNeutral
}

/** Where [date] sits on the date wheel: 0 is today. A date before today (or beyond the wheel) is brought to the nearest end. */
fun dateIndex(today: LocalDate, date: LocalDate): Int = ChronoUnit.DAYS.between(today, date).toInt().coerceIn(0, WHEEL_DAYS - 1)

/** The date at [index] on the date wheel. */
fun dateAt(today: LocalDate, index: Int): LocalDate = today.plusDays(index.toLong())

/** Where [date]'s month sits on the month wheel: 0 is this month. */
fun monthIndex(today: LocalDate, date: LocalDate): Int =
    ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(date)).toInt().coerceIn(0, WHEEL_MONTHS - 1)

/**
 * [date] moved to the month at [index] on the month wheel, keeping the day of the month where the month is long enough (31 March -> 30 April), and
 * never earlier than [today].
 */
fun dateWithMonthIndex(today: LocalDate, date: LocalDate, index: Int): LocalDate {
    val moved = date.plusMonths((index - monthIndex(today, date)).toLong())
    return if (moved.isBefore(today)) today else moved
}

private val dayFormat = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH)

/** "Wed 11" — a row of the date wheel. */
fun dateLabel(date: LocalDate): String = date.format(dayFormat)

/** "Nov", or "Jan ’27" for a month in a later year than [today]'s — a row of the month wheel. */
fun monthLabel(today: LocalDate, month: YearMonth): String =
    month.month.getDisplayName(DateTextStyle.SHORT, Locale.ENGLISH) + if (month.year != today.year) " ’${(month.year % 100).toString().padStart(2, '0')}" else ""

/** "08" — a row of the hour or minute wheel. */
fun twoDigits(n: Int): String = n.toString().padStart(2, '0')

/**
 * How a row looks at [distance] rows from the middle (fractions count: a row half-way between two positions while the wheel moves). [emphasis] is 1 for
 * the chosen row and 0 from a whole row away — how much of the full neon colour it has; [glow] is the strength of its halo, softer for the rows ahead
 * and behind (they are "already shining") and a little stronger in the middle (not too much); [alpha] fades the rows away from the middle.
 */
data class WheelLook(val alpha: Float, val scale: Float, val emphasis: Float, val glow: Float)

fun wheelLook(distance: Float): WheelLook {
    val d = abs(distance)
    val emphasis = (1f - d).coerceIn(0f, 1f)
    return WheelLook(
        alpha = (1f - 0.22f * d).coerceIn(0.12f, 1f),
        scale = (1.12f - 0.1f * d).coerceIn(0.8f, 1.12f),
        emphasis = emphasis,
        glow = 0.35f + 0.65f * emphasis,
    )
}

/** The neon colour of a row: [tone] at full strength in the middle, shaded towards dark for the rows around it. */
fun wheelColor(tone: Color, emphasis: Float): Color = lerp(lerp(tone, Color(0xFF10141C), 0.35f), tone, emphasis)

/**
 * One scroll wheel of [count] rows ([circular]: it comes round, like the hours, instead of stopping at its ends). [selected] is the row in the middle;
 * [onSelect] is told whenever the wheel is moved by the user onto another row (never for a move the caller itself asked for by changing [selected]).
 * [label] says what row [i] reads and [tone] is its neon colour.
 */
@Composable
fun NeonWheel(
    count: Int,
    selected: Int,
    circular: Boolean,
    onSelect: (Int) -> Unit,
    label: (Int) -> String,
    tone: (Int) -> Color,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val rowPx = with(density) { WHEEL_ROW_DP.dp.toPx() }
    val scope = rememberCoroutineScope()
    // Where the wheel is, in rows from the first row (it can sit between two): the middle row is the one nearest it. A circular wheel's is unbounded.
    val position = remember { Animatable(selected.toFloat()) }
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestLabel by rememberUpdatedState(label)
    val latestTone by rememberUpdatedState(tone)
    val state = remember { WheelState() }
    var reported by remember { mutableIntStateOf(selected) }
    var interacting by remember { mutableStateOf(false) }

    fun valueOf(absolute: Int) = if (circular) absolute.mod(count) else absolute.coerceIn(0, count - 1)
    fun clampPosition(p: Float) = if (circular) p else p.coerceIn(0f, (count - 1).toFloat())

    // Tells the caller each time the user's moving brings another row to the middle.
    LaunchedEffect(Unit) {
        snapshotFlow { position.value.roundToInt() }.collect { absolute ->
            if (!state.programmatic) {
                val value = valueOf(absolute)
                if (value != reported) {
                    reported = value
                    latestOnSelect(value)
                }
            }
        }
    }

    // A change made by the caller (the date wheel moved the month, the clock rolled over midnight) rolls the wheel there — quietly — once the user lets go.
    LaunchedEffect(selected, interacting) {
        if (interacting) return@LaunchedEffect
        val base = position.value.roundToInt()
        if (valueOf(base) != selected) {
            val target = if (circular) base + ((selected - base.mod(count) + count / 2).mod(count) - count / 2) else selected
            state.programmatic = true
            try {
                position.animateTo(target.toFloat(), tween(280))
            } finally {
                state.programmatic = false
            }
        }
        reported = selected
    }

    fun nudge(rows: Int) {
        val generation = ++state.generation
        interacting = true
        val base = position.targetValue.roundToInt()
        val goal = if (circular) base + rows else (base + rows).coerceIn(0, count - 1)
        scope.launch {
            try {
                position.animateTo(goal.toFloat(), tween(140))
            } finally {
                if (generation == state.generation) interacting = false
            }
        }
    }

    fun settle() {
        val generation = ++state.generation
        scope.launch {
            try {
                position.animateTo(position.value.roundToInt().toFloat(), spring(stiffness = Spring.StiffnessMedium))
            } finally {
                if (generation == state.generation) interacting = false
            }
        }
    }

    val p = position.value
    val middle = p.roundToInt()
    Box(
        modifier = modifier
            .height((WHEEL_ROW_DP * WHEEL_ROWS).dp)
            .clipToBounds()
            // The wheel of a mouse over it: down = the rows further on. (Fractions, from a touchpad, are added up until they make a whole row.)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Scroll) {
                            state.wheelRemainder += event.changes.first().scrollDelta.y
                            val rows = state.wheelRemainder.toInt()
                            if (rows != 0) {
                                state.wheelRemainder -= rows
                                nudge(rows)
                            }
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
            // Dragging it (a finger, or the mouse): up = the rows further on. The wheel follows the drag and settles on the nearest row when let go.
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { state.generation++; interacting = true },
                    onDragEnd = { settle() },
                    onDragCancel = { settle() },
                ) { change, dy ->
                    change.consume()
                    scope.launch { position.snapTo(clampPosition(position.value - dy / rowPx)) }
                }
            }
            // A tap on a row brings it to the middle.
            .pointerInput(Unit) {
                detectTapGestures { at ->
                    val rows = ((at.y - size.height / 2f) / rowPx).roundToInt()
                    if (rows != 0) nudge(rows)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // The band the chosen row sits in.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(WHEEL_ROW_DP.dp)
                .background(WheelGreen.copy(alpha = 0.06f), RoundedCornerShape(10.dp))
                .border(1.dp, WheelGreen.copy(alpha = 0.20f), RoundedCornerShape(10.dp)),
        )
        for (k in (middle - 3)..(middle + 3)) {
            if (!circular && (k < 0 || k >= count)) continue
            val value = valueOf(k)
            val distance = k - p
            val look = wheelLook(distance)
            val colour = wheelColor(latestTone(value), look.emphasis)
            Text(
                text = latestLabel(value),
                maxLines = 1,
                style = TextStyle(
                    color = colour,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    shadow = Shadow(
                        color = latestTone(value).copy(alpha = 0.40f + 0.40f * look.emphasis),
                        offset = Offset.Zero,
                        blurRadius = look.glow * with(density) { 12.dp.toPx() },
                    ),
                ),
                modifier = Modifier.graphicsLayer {
                    translationY = distance * rowPx
                    alpha = look.alpha
                    scaleX = look.scale
                    scaleY = look.scale
                },
            )
        }
    }
}

/** What one wheel keeps between frames that isn't a picture of anything: which move is the latest, whether a move is the caller's, mouse-wheel fractions. */
private class WheelState {
    var generation = 0
    var programmatic = false
    var wheelRemainder = 0f
}

/**
 * The four wheels in a row — date, month, hour, minute — for choosing a moment: [date] and [time] are what is chosen now (the caller keeps them),
 * [today] is where the date wheel starts, and [dayTone] says whether each date is a work day, a day off or unknown (its colour). Moving the date or month
 * wheel calls [onDate] (the month wheel keeps the day of the month where it can; the date wheel carries the month wheel with it as it passes the end of
 * a month), moving the hour or minute wheel calls [onTime]. The modifiers go on each wheel, for the caller's own labels or tests.
 */
@Composable
fun NeonDayOffPicker(
    date: LocalDate,
    time: LocalTime,
    today: LocalDate,
    dayTone: (LocalDate) -> DayTone,
    onDate: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    dateModifier: Modifier = Modifier,
    monthModifier: Modifier = Modifier,
    hourModifier: Modifier = Modifier,
    minuteModifier: Modifier = Modifier,
) {
    val thisMonth = YearMonth.from(today)
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        NeonWheel(
            count = WHEEL_DAYS, selected = dateIndex(today, date), circular = false,
            onSelect = { onDate(dateAt(today, it)) },
            label = { dateLabel(dateAt(today, it)) },
            tone = { neonOf(dayTone(dateAt(today, it))) },
            modifier = Modifier.weight(2f).then(dateModifier),
        )
        NeonWheel(
            count = WHEEL_MONTHS, selected = monthIndex(today, date), circular = false,
            onSelect = { onDate(dateWithMonthIndex(today, date, it)) },
            label = { monthLabel(today, thisMonth.plusMonths(it.toLong())) },
            tone = { WheelGreen },
            modifier = Modifier.weight(1.4f).then(monthModifier),
        )
        NeonWheel(
            count = 24, selected = time.hour, circular = true,
            onSelect = { onTime(time.withHour(it)) },
            label = { twoDigits(it) },
            tone = { WheelGreen },
            modifier = Modifier.weight(1f).then(hourModifier),
        )
        Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = WheelGreen, modifier = Modifier.padding(bottom = 3.dp))
        NeonWheel(
            count = 60, selected = time.minute, circular = true,
            onSelect = { onTime(time.withMinute(it)) },
            label = { twoDigits(it) },
            tone = { WheelGreen },
            modifier = Modifier.weight(1f).then(minuteModifier),
        )
    }
}

/** How wide the hour wheel and the minute wheel are when they stand alone in [NeonTimePicker] (a two-digit number with room to glow). */
const val WHEEL_TIME_DP = 84

/**
 * Just the hour and minute wheels with the colon between them, in the middle of the row — for choosing a time of day when the date is chosen somewhere
 * else (the phone's 👾 page picks the date on a calendar). [time] is the time chosen now (the caller keeps it); moving either wheel calls [onTime]. The
 * modifiers go on each wheel, for the caller's own labels or tests.
 */
@Composable
fun NeonTimePicker(
    time: LocalTime,
    onTime: (LocalTime) -> Unit,
    modifier: Modifier = Modifier,
    hourModifier: Modifier = Modifier,
    minuteModifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeonWheel(
            count = 24, selected = time.hour, circular = true,
            onSelect = { onTime(time.withHour(it)) },
            label = { twoDigits(it) },
            tone = { WheelGreen },
            modifier = Modifier.width(WHEEL_TIME_DP.dp).then(hourModifier),
        )
        Text(":", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = WheelGreen, modifier = Modifier.padding(bottom = 3.dp))
        NeonWheel(
            count = 60, selected = time.minute, circular = true,
            onSelect = { onTime(time.withMinute(it)) },
            label = { twoDigits(it) },
            tone = { WheelGreen },
            modifier = Modifier.width(WHEEL_TIME_DP.dp).then(minuteModifier),
        )
    }
}
