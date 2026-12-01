package com.example.a2desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.DayOffTimerStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.logic.DayOffCountdown
import com.example.a2desktop.logic.clockTimeText
import com.example.a2desktop.logic.dayOffChipText
import com.example.a2desktop.logic.dayOffCountdown
import com.example.a2desktop.logic.dayOffDetail
import com.example.a2desktop.logic.dayOffHeadline
import com.example.a2desktop.logic.dayOffNote
import com.example.a2desktop.theme.GlassCard
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.composed
import androidx.compose.runtime.State
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot

/** The size of the countdown's big line, in sp: 20 (it was 30; "I don't need it to be that big in the text", 2026-11-29). */
internal const val DAY_OFF_HEADLINE_SP = 20

/** How wide the small time button is, in dp (it sits right of "Pick your own date"): room for "🕒 08:30". */
internal const val DAY_OFF_TIME_BUTTON_DP = 70

/** How wide "Pick your own date" is, in dp: room for "📅 Pick your own date" in full (Automatic takes what is left of the row). */
internal const val DAY_OFF_PICK_BUTTON_DP = 156

/**
 * The 👾 countdown card (PC1.14), at the top of the Calendar's right-hand column. It says the hours and minutes left until your next days off (or the moment you
 * picked) and what that is, and under it there are just two buttons: **Automatic** (count to your next days off, from the work times the phone shares) and **Pick
 * your own date**. Pick your own date no longer drops a calendar down (until 2026-11-26 it did, three rows of weeks): it arms **the main calendar** — [picking] —
 * so the date is picked straight on the month grid, which scrolls as always; the next day pressed there is the date — and it STAYS armed (2026-11-27), so the next day
 * pressed is the new date, at once, until Automatic is pressed, the Pick button is pressed again or the card is closed — and the only thing that drops down in the card
 * is the **time**: a floating box to type it in and a round key that drops a number pad. Automatic goes back to the next days off and puts the drop-down away. The time
 * of day is the one the countdown aims at on the days off and on a picked date alike. [clock] is the time now (a fake one in tests); the card looks at it again every second.
 * [picking] / [onPicking] are the card's half of the arming (the Calendar page holds the state and takes the pressed day).
 */
@Composable
internal fun DayOffCard(
    store: DesktopStore,
    timer: DayOffTimerStore,
    clock: () -> ZonedDateTime,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    picking: Boolean = false,
    onPicking: (Boolean) -> Unit = {},
    // The day the pointer is over on the calendar while it is armed (2026-11-29): the countdown shows the time left to THAT day, as a preview, until the pointer leaves it.
    previewDate: LocalDate? = null,
) {
    val currentClock by rememberUpdatedState(clock)
    var now by remember { mutableStateOf(clock()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = currentClock()
        }
    }
    val schedule = store.workSchedule
    // A day that has gone can't be counted to (pressing one only looks at it), so the pointer over one previews nothing — the same as on the chip.
    val previewing = if (picking) previewDate?.takeIf { !it.isBefore(now.toLocalDate()) } else null
    val state = dayOffCountdown(schedule, now, timer.time, previewing ?: timer.pickedDate)

    // The time is a small button right of "Pick your own date" (2026-11-29): the box and the number pad only drop down when it is pressed, so the card stays short. Once open, a date pressed on the grid
    // hands the keyboard to the time box, so the time can be typed at once.
    var timeOpen by remember { mutableStateOf(false) }
    val showTime = timeOpen
    val timeBoxFocus = remember { FocusRequester() }
    var seenPick by remember { mutableStateOf(timer.pickedDate) }
    LaunchedEffect(timer.pickedDate) {
        if (timeOpen && timer.pickedDate != null && timer.pickedDate != seenPick) runCatching { timeBoxFocus.requestFocus() }
        seenPick = timer.pickedDate
    }

    GlassCard(modifier = modifier.fillMaxWidth().devRef("1.14", "Day-off countdown card"), contentPadding = 18.dp) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f).devRef("1.14.1", "Time left")) {
                // Smaller than it was (2026-11-29: "I don't need it to be that big in the text"): 20 sp, it was 30. While a day is being looked at on the calendar it is dimmer and says so.
                Text(
                    dayOffHeadline(state),
                    fontSize = if (state is DayOffCountdown.Counting) DAY_OFF_HEADLINE_SP.sp else 15.sp,
                    lineHeight = if (state is DayOffCountdown.Counting) (DAY_OFF_HEADLINE_SP + 5).sp else 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state is DayOffCountdown.Counting) WheelGreen.copy(alpha = if (previewing != null) 0.7f else 1f) else MaterialTheme.colorScheme.onSurface,
                )
                Text(dayOffDetail(state), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                dayOffNote(state)?.let { note ->
                    Spacer(Modifier.height(4.dp))
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
                }
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onClose)
                    .semantics { role = Role.Button; contentDescription = "Close" }
                    .devRef("1.14.13", "Close button"),
                contentAlignment = Alignment.Center,
            ) { Text("✕", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(14.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeButton(
                label = "👾 Automatic",
                description = "Automatic: count to my next days off",
                selected = timer.pickedDate == null,
                modifier = Modifier.weight(1f).devRef("1.14.8", "Automatic button"),
            ) {
                timer.useAutomatic()
                onPicking(false)
                AppLog.info("action", "day-off automatic chosen")
            }
            ModeButton(
                label = if (picking) "📅 Press a day…" else "📅 Pick your own date",
                description = if (picking) "Pick your own date: stop picking on the calendar" else "Pick your own date: pick it on the calendar",
                selected = picking || timer.pickedDate != null,
                modifier = Modifier.width(DAY_OFF_PICK_BUTTON_DP.dp).devRef("1.14.9", "Pick your own date button"),
            ) {
                onPicking(!picking)
                AppLog.info("action", "day-off pick " + if (!picking) "armed" else "put down")
            }
            // The time the countdown aims at, as a small button on the right of Pick your own date: it opens the box and the number pad under the buttons (and shuts them again).
            ModeButton(
                label = "🕒 " + clockTimeText(timer.time),
                description = "The time of day to count to: " + clockTimeText(timer.time) + " — press to change it",
                selected = timeOpen,
                modifier = Modifier.width(DAY_OFF_TIME_BUTTON_DP.dp).devRef("1.14.16", "Time button"),
            ) {
                timeOpen = !timeOpen
                AppLog.info("action", "day-off time " + if (timeOpen) "opened" else "closed")
            }
        }
        AnimatedVisibility(visible = showTime, enter = expandVertically(tween(160)), exit = shrinkVertically(tween(120))) {
            Column {
                Spacer(Modifier.height(12.dp))
                DayOffTimeEntry(
                    time = timer.time,
                    onTime = { time ->
                        timer.pickedDate?.let { timer.pick(it, time) } ?: timer.changeTime(time)
                        AppLog.info("action", "day-off time typed")
                    },
                    boxFocus = timeBoxFocus,
                )
            }
        }
    }
}

/**
 * The 👾 on the Habits card (PC1.6.1, 2026-11-29 — it was a button in the top bar, PC0.5, which is retired): the emoji with the time left in small type beside it ("17h 05m"), at the right of the card's title.
 * Pressing it shows and hides the countdown card; it is lit while that is showing. While a day is being looked at on the armed calendar ([previewDate]) it counts to that day, a little dimmer.
 */
@Composable
internal fun DayOffChip(
    store: DesktopStore,
    timer: DayOffTimerStore,
    clock: () -> ZonedDateTime,
    open: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    previewDate: LocalDate? = null,
) {
    val currentClock by rememberUpdatedState(clock)
    var now by remember { mutableStateOf(clock()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = currentClock()
        }
    }
    val preview = previewDate?.takeIf { !it.isBefore(now.toLocalDate()) }
    val state = dayOffCountdown(store.workSchedule, now, timer.time, preview ?: timer.pickedDate)
    val shape = RoundedCornerShape(14.dp)
    // The flying 👾 starts from here: the chip tells the page where it is.
    val flight = LocalDayOffFlight.current
    Row(
        modifier = modifier
            .onGloballyPositioned { flight?.chip = it.boundsInRoot() }
            .clip(shape)
            .background(if (open) WheelGreen.copy(alpha = 0.14f) else Color.Transparent)
            .border(if (open) 1.dp else 0.dp, if (open) WheelGreen.copy(alpha = 0.7f) else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; selected = open; contentDescription = "Countdown to your days off: " + dayOffChipText(state) + " — press to " + if (open) "hide it" else "show it" }
            .padding(horizontal = 8.dp, vertical = 3.dp)
            .devRef("1.6.1", "Day off button"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("👾", fontSize = 15.sp)
        Text(
            dayOffChipText(state),
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (state is DayOffCountdown.Counting) WheelGreen.copy(alpha = if (preview != null) 0.7f else 1f) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}

/**
 * The 👾 on the day the countdown goes to (2026-11-29), so it is plain where that day is on the month grid: the 👾 flies there from its chip on the Habits card (see DayOffFlight.kt) and, when it lands, pops
 * into the middle of the cell — a little big, settling on a spring — and stays; the cell is ringed in the countdown's green neon, breathing slowly. It is drawn for the day on the Calendar page's grid (see
 * [dayOffGlow] for the ring). While a flight is on its way it is hidden, so there is only ever one 👾.
 */
@Composable
internal fun DayOffMarker(modifier: Modifier = Modifier) {
    val flight = LocalDayOffFlight.current
    val hidden = flight?.flying == true
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(hidden) {
        if (!hidden) {
            pop.snapTo(1f)
            pop.animateTo(0f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = androidx.compose.animation.core.Spring.StiffnessLow))
        }
    }
    var mine by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    Text(
        "👾",
        fontSize = 22.sp,
        modifier = modifier
            .onGloballyPositioned { c ->
                mine = c.boundsInRoot()
                flight?.marker = mine
            }
            .graphicsLayer {
                val p = pop.value.coerceIn(0f, 1f)
                alpha = if (hidden) 0f else 1f - 0.6f * p
                val grow = 1f + 0.9f * p
                scaleX = grow
                scaleY = grow
            }
            .devRef("1.2.2", "Day off marker"),
    )
    // A cell that stops being the day (or scrolls away) takes its place off the page's note, so the flight never aims at a cell that is gone.
    androidx.compose.runtime.DisposableEffect(flight) { onDispose { if (flight != null && flight.marker == mine) flight.marker = null } }
}

/**
 * The countdown's green neon ring round a cell ([enabled] for the day the countdown goes to): a soft glow spilling a little outside the cell and a thin bright line on its edge, breathing slowly (still when
 * the tests switch the pulse off). Put it before the cell's clip so the glow outside shows; [lineOnTop] adds the line over the content.
 */
internal fun Modifier.dayOffGlow(enabled: Boolean, corner: androidx.compose.ui.unit.Dp): Modifier = if (!enabled) this else composed {
    val breathing = System.getProperty("a2desktop.pulse") != "off"
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "dayOffGlow")
    val breathState: State<Float> = if (breathing) transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1_800, easing = androidx.compose.animation.core.FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "breath",
    ) else remember { androidx.compose.runtime.mutableStateOf(1f) }
    this.drawWithContent {
        val breath = breathState.value
        val radius = androidx.compose.ui.geometry.CornerRadius(corner.toPx())
        // The glow: faint strokes, wide to narrow, centred on the edge (the part outside the clip shows).
        for ((width, strength) in listOf(10.dp to 0.05f, 7.dp to 0.08f, 4.5.dp to 0.14f, 2.5.dp to 0.22f)) {
            drawRoundRect(WheelGreen.copy(alpha = strength * breath), size = size, cornerRadius = radius, style = Stroke(width.toPx()))
        }
        drawContent()
        // The line itself, thin and bright, on the very edge.
        val line = 1.4.dp.toPx()
        drawRoundRect(WheelGreen.copy(alpha = 0.9f * breath), topLeft = Offset(line / 2f, line / 2f), size = Size(size.width - line, size.height - line), cornerRadius = androidx.compose.ui.geometry.CornerRadius((corner.toPx() - line / 2f).coerceAtLeast(0f)), style = Stroke(line))
    }
}

/**
 * One of the two buttons under the countdown. [selected] lights it in the countdown's green (it is the way the card is counting now); the text stays on one line.
 * [description] is what it says to the screen reader.
 */
@Composable
private fun ModeButton(label: String, description: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) WheelGreen.copy(alpha = 0.18f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .border(if (selected) 1.5.dp else 1.dp, if (selected) WheelGreen else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f), shape)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; this.selected = selected; contentDescription = description }
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}
