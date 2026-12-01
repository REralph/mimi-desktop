package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.CardPrefsStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.logic.DayRoutine
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.Product
import com.example.a2desktop.logic.SKIN_WEIGHT
import com.example.a2desktop.logic.UvBasis
import com.example.a2desktop.logic.UvLookup
import com.example.a2desktop.logic.UvReading
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.availableKinds
import com.example.a2desktop.logic.eveningProducts
import com.example.a2desktop.logic.skinNoteFor
import com.example.a2desktop.theme.GlassCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

private val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

/** The date beside "Today" on tonight's row: "28 Nov". */
private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM")
private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

/** The width of the day column of the rows: "Today 28 Nov" and "Fri 27 Nov" on one line, with room for the "!" after the product's name ("Niacinamide" must not break across two lines). */
internal const val SKIN_DATE_COLUMN_DP = 83

/** The room the points tag ("+30") has beside an evening's tick — the same for every row, so the ticks stay in a straight line. */
private const val SKIN_POINTS_SLOT_DP = 26

/** The colours of the evening markers on the Calendar and on the Skin care page. */
internal val GlycolicColor = Color(0xFFEF8FA8)
internal val TonerColor = Color(0xFFB993F5)
internal val CalmColor = Color(0xFF63C7C1)
internal val BrightenColor = Color(0xFFF2B866)
internal val BothColor = Color(0xFFA3C77B)
internal val RestColor = Color(0xFF9AA0B4)

internal fun EveningKind.color(): Color = when (this) {
    EveningKind.GLYCOLIC -> GlycolicColor
    EveningKind.TONER -> TonerColor
    EveningKind.CALM -> CalmColor
    EveningKind.BRIGHTEN -> BrightenColor
    EveningKind.BOTH -> BothColor
    EveningKind.REST -> RestColor
}

/** A short code in a small coloured square: G(lycolic treatment), T(oner), N(iacinamide), C (Vitamin C), NC (both serums), R(est). */
internal fun EveningKind.letter(): String = when (this) {
    EveningKind.GLYCOLIC -> "G"
    EveningKind.TONER -> "T"
    EveningKind.CALM -> "N"
    EveningKind.BRIGHTEN -> "C"
    EveningKind.BOTH -> "NC"
    EveningKind.REST -> "R"
}

/** What an evening's row says: the products in order, or that nothing active goes on. */
internal fun eveningText(kind: EveningKind): String =
    if (kind == EveningKind.REST) "Rest night — nothing active" else eveningProducts(kind).joinToString(" · ") { it.short }

private fun List<Product>.short() = joinToString(" · ") { it.short }

/** A small coloured code that says which product an evening is — on the Calendar's days, in the lists and in the legend. */
@Composable
internal fun EveningChip(kind: EveningKind, modifier: Modifier = Modifier, strength: Float = 1f, small: Boolean = false) {
    // [small]: the chip of an evening already gone on the Skin care card — 13 dp instead of 16.
    val side = if (small) 13 else 16
    Box(
        modifier = modifier.size(if (kind == EveningKind.BOTH) (side * 3 / 2).dp else side.dp, side.dp).background(kind.color().copy(alpha = 0.9f * strength), RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Text(kind.letter(), fontSize = if (small) (if (kind == EveningKind.BOTH) 7.sp else 8.sp) else if (kind == EveningKind.BOTH) 9.sp else 10.sp, lineHeight = if (small) 10.sp else 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF101018).copy(alpha = strength.coerceAtLeast(0.6f)))
    }
}

/** How many evenings AFTER tonight the Calendar's Skin care card lists: the next two (since 2026-11-26; it was four, and before 2026-11-21 the next seven days from today). */
internal const val SKIN_DAYS_AHEAD = 2

/** How many evenings BEFORE tonight the card lists: the last two (since 2026-11-26; it was just last night), so a tick that was forgotten can still be given late. */
internal const val SKIN_DAYS_BEFORE = 2

/** How bright the rows of the evenings already gone are drawn (they are also smaller, so tonight and what is coming stand out). */
internal const val SKIN_PAST_ALPHA = 0.75f

/** How one row of the card looks: its brightness, the padding above and below it, the side of its coloured chip and the size its ✓ is drawn at (dp). */
internal data class SkinRowLook(val alpha: Float, val verticalPadding: Int, val chip: Int, val tick: Int)

/**
 * The look of a row: an evening already gone ([past]) is fainter and smaller than the rows from tonight on, and in the minimised card ([tiny]) the evenings either side of tonight are very small (and at the same fainter
 * brightness) so tonight stands out.
 */
internal fun skinRowLook(past: Boolean, tiny: Boolean = false): SkinRowLook = when {
    tiny -> SkinRowLook(SKIN_PAST_ALPHA, 0, 12, 11)
    past -> SkinRowLook(SKIN_PAST_ALPHA, 1, 13, 12)
    else -> SkinRowLook(1f, 3, 16, 15)
}

/**
 * The evenings the card lists, in order, ROUND THE DAY SELECTED on the Calendar (2026-11-29: it follows the day you press, as the Supplements card does; it used to sit round today and only mark the selected day, with a row of its own
 * at the top for an older one): minimised (the way it always starts) it is the night before, the selected day's and the night after; opened up with the ▾ it is the [SKIN_DAYS_BEFORE] nights before, the selected day's and the
 * [SKIN_DAYS_AHEAD] after. With today selected (as the app opens) that is exactly what it always showed: last night, tonight and tomorrow night, or the last two nights, tonight and the next two. Only the evenings the routine has
 * a plan for are listed — none before the day it began.
 */
internal fun skinWindowRows(routine: List<DayRoutine>, selected: LocalDate, expanded: Boolean): List<DayRoutine> {
    val before = if (expanded) SKIN_DAYS_BEFORE else 1
    val after = if (expanded) SKIN_DAYS_AHEAD else 1
    val first = selected.minusDays(before.toLong())
    val last = selected.plusDays(after.toLong())
    return routine.filter { !it.date.isBefore(first) && !it.date.isAfter(last) }
}

/**
 * The Calendar's Skin care card: a short window of evenings round the day selected on the Calendar (tonight, until another day is pressed) — the [SKIN_DAYS_BEFORE] nights before it (smaller, at [SKIN_PAST_ALPHA] brightness), its own and the [SKIN_DAYS_AHEAD] after it — each as its day and what goes on,
 * so it is plain which days skincare is to be done (a rest night is a quiet line: nothing to do) — and the one place the routine is confirmed. Last night
 * is only there once the routine has a night before tonight (a routine that began today has none).
 *
 * A night with something to do has a round tick at its end, from last night to tonight (a night still to come has none). Tick it
 * once you've done it; tap a ticked night to take the tick back. A night with no tick was not done, and the plan moves on
 * without it (see [planRoutine]): tonight shows faded on the Calendar until it is ticked, and one that passes unticked drops
 * off the next day, so the nights after it are planned again.
 *
 * The day selected on the Calendar is the middle row, picked out, and its date is at the top of the card (TODAY, or "Fri 27 Nov"), as on the Supplements card: press another day and the card moves to it (2026-11-29). An evening
 * that is gone can still be ticked late, whichever day the card is on; one still to come cannot. The Skin care page (left menu) keeps the
 * long version with the reasons, the weather and the notes. Lives on this PC only — see [SkinCareStore].
 */
@Composable
fun SkinCareCard(
    skin: SkinCareStore,
    work: WorkSchedule,
    uv: UvLookup,
    today: LocalDate,
    selected: LocalDate,
    // How the card is shown (full size always, or minimised with an arrow) — chosen in the settings window (the ⚙ here or on the Supplements card).
    prefs: CardPrefsStore = remember { CardPrefsStore(null, cardsStartExpanded()) },
    // What the settings window's Supplements part works on (the same stores the Supplements card uses).
    vitamins: VitaminStore = remember { VitaminStore() },
    mine: CustomSupplementStore = remember { CustomSupplementStore() },
) {
    val log = skin.log
    val confirmFrom = skin.confirmFrom
    // The plan reaches the [SKIN_DAYS_AHEAD] nights past the day selected, which may be far ahead of today (as far as the month grid's own plan, [GRID_PLAN_DAYS], at the most).
    val ahead = (ChronoUnit.DAYS.between(today, selected).toInt() + SKIN_DAYS_AHEAD).coerceIn(SKIN_DAYS_AHEAD, GRID_PLAN_DAYS)
    val routine = remember(today, ahead, skin.startedOn, confirmFrom, log, skin.retired, work, uv) {
        skin.plan(today, ahead, work, uv)
    }
    // Minimised (the night before, the selected day's and the night after) until the arrow is pressed, unless the settings say full size always.
    var opened by remember { mutableStateOf(false) }
    val expanded = prefs.fullSize || opened
    val rows = skinWindowRows(routine, selected, expanded)

    var settings by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<EveningKind?>(null) }

    GlassCard(modifier = Modifier.fillMaxWidth().devRef("1.5", "Skin care card"), contentPadding = 14.dp) {
        CardTitle("🧴 Skin care", trailing = {
            // The day the evenings are round: TODAY, or the day selected on the Calendar — the same small label as the Supplements card's.
            Text(
                if (selected == today) "TODAY" else selected.format(dayFmt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(end = 8.dp).devRef("1.5.16", "Skin care day label"),
            )
            if (!prefs.fullSize) {
                ExpandToggle(expanded, if (expanded) "Fold the card down to the selected evening and the ones either side" else "Show the two nights before the selected day and the two after", modifier = Modifier.devRef("1.5.13", "Skin care expand button")) { opened = !opened }
                Spacer(Modifier.width(6.dp))
            }
            SkinSettingsButton { settings = true }
        })
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            rows.forEachIndexed { index, day -> ScheduleRow(day, routine, skin, today, selected, index + 1, tiny = !expanded && day.date != selected, onInfo = { info = it }) }
            if (rows.isEmpty()) {
                Text(
                    "No skin-care plan for this day",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp).devRef("1.5.17", "Skin care: no plan for this day"),
                )
            }
        }
        skin.problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }
    }

    CardSettings(open = settings, startTab = CardSettingsTab.SKIN_CARE, prefs = prefs, vitamins = vitamins, mine = mine, skin = skin, today = today, onClose = { settings = false })
    info?.let { SkinInfoDialog(it, skin, onClose = { info = null }) }
}

/**
 * One evening of the schedule: a small line above it (2026-11-28) saying whether it is a rest day and what went on the evening before it ([skinNoteFor]: "Rest day · day before: Vitamin C" — the evenings
 * already gone say what was used, the ones coming what is planned), then its day — tonight's with its date beside "Today" — what goes on (or a quiet "rest"), a pencil to choose another product for it (see
 * [EveningChoices]) and, if it can have been done by now, its tick.
 */
@Composable
private fun ScheduleRow(day: DayRoutine, routine: List<DayRoutine>, skin: SkinCareStore, today: LocalDate, selected: LocalDate, position: Int, tiny: Boolean = false, onInfo: (EveningKind) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val log = skin.log
    val kind = log.usedOn(day.date) ?: day.eveningKind
    val rest = kind == EveningKind.REST
    val dropped = day.missed
    // An evening nobody ticked counts as a rest night (2026-11-29): it reads "rest" like one, but its tick stays, so a forgotten evening can still be given late.
    val restLook = rest || dropped
    val done = log.doneOn(day.date)
    // Something to do, and not still to come: it can be ticked.
    val tickable = !rest && !day.date.isAfter(today)
    // An evening before the one the card is on is drawn smaller and fainter, so that one and the nights after it stand out (the card is on tonight unless another day is selected).
    val past = day.date.isBefore(selected)
    val look = skinRowLook(past, tiny)
    val text = if (tiny) MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp) else if (past) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall
    val note = skinNoteFor(day, routine, log)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (look.alpha < 1f) Modifier.alpha(look.alpha) else Modifier)
            .background(if (day.date == selected) Color.White.copy(alpha = 0.08f) else Color.Transparent, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = look.verticalPadding.dp),
    ) {
    // Smaller than the row under it, and quiet: a rest day, and what the evening before was.
    if (note.isNotEmpty()) {
        Text(
            note,
            fontSize = if (tiny) 8.sp else 9.sp,
            lineHeight = if (tiny) 10.sp else 11.sp,
            color = colors.onSurfaceVariant.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.devRef("1.5.15.$position", "Skin care note (evening $position)"),
        )
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            // Tonight's row says "Today" and, beside it, which date that is; the others give their day and date.
            if (day.date == today) {
                buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (rest) colors.onSurfaceVariant else colors.onSurface)) { append("Today") }
                    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = colors.onSurfaceVariant)) { append(" " + day.date.format(shortDateFmt)) }
                }
            } else {
                buildAnnotatedString { append(day.date.format(dayFmt)) }
            },
            style = text,
            color = if (restLook) colors.onSurfaceVariant else colors.onSurface,
            modifier = Modifier.width(SKIN_DATE_COLUMN_DP.dp), // room for the ! after the name: "Niacinamide" must not break across two lines
            maxLines = 1,
            softWrap = false,
        )
        if (restLook) {
            Text("rest", style = text, color = colors.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.weight(1f))
        } else {
            EveningChip(kind, strength = 1f, small = look.chip < 16)
            Text(
                kind.label,
                style = text,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            InfoButton(
                tip = "What ${kind.label} is and when it is used",
                // No taller than the pencil, so a week of rows stays as short as it was.
                modifier = Modifier.height(EDIT_BUTTON_DP.dp).devRef("1.5.11.$position", "Skin care info (evening $position)"),
            ) { onInfo(kind) }
        }
        var choosing by remember { mutableStateOf(false) }
        Box {
            EditButton(
                tip = if (rest) "Change this evening — put a product on it" else "Change the product for this evening",
                modifier = Modifier.devRef("1.5.7.$position", "Skin care edit (evening $position)"),
            ) { choosing = true }
            EveningChoices(
                expanded = choosing,
                date = day.date,
                current = kind,
                kinds = availableKinds(skin.retired),
                chosen = day.date in log.chosenKinds,
                onChoose = { skin.chooseEvening(day.date, it, today); choosing = false },
                onClose = { choosing = false },
            )
        }
        Spacer(Modifier.width(6.dp))
        // What the evening is worth (its share of the day's 100): a small muted "+30", in a slot of its own so the ticks and pencils stay in straight lines (a rest night has none).
        Box(modifier = Modifier.width(SKIN_POINTS_SLOT_DP.dp), contentAlignment = Alignment.CenterEnd) {
            if (!restLook) PointsTag(SKIN_WEIGHT, Modifier.devRef("1.5.14.$position", "Skin care points (evening $position)"))
        }
        Spacer(Modifier.width(2.dp))
        if (tickable) {
            NeonTick(
                done = done,
                presumed = false,
                small = look.tick < 15,
                tip = when {
                    done -> "Done — tap to take the tick back"
                    day.date == today -> "Tap when you've done tonight's routine"
                    else -> "Not done — tap if you did it"
                },
                // Tonight 1.5.5, last night 1.5.6 and the night before 1.5.6.2 (in the card whenever they are among its rows), an older day picked on the Calendar 1.5.6.1 (the middle row) and any other older row 1.5.6.1.n (n = its position, since 2026-11-29).
                modifier = when (day.date) {
                    today -> Modifier.devRef("1.5.5", "Skin care tick (tonight)")
                    today.minusDays(1) -> Modifier.devRef("1.5.6", "Skin care tick (last night)")
                    today.minusDays(2) -> Modifier.devRef("1.5.6.2", "Skin care tick (the night before last)")
                    selected -> Modifier.devRef("1.5.6.1", "Skin care tick (an older day)")
                    else -> Modifier.devRef("1.5.6.1.$position", "Skin care tick (evening $position)")
                },
            ) { skin.toggleEvening(day.date, day.eveningKind) }
        } else {
            Spacer(Modifier.width(TICK_BUTTON_DP.dp)) // keeps the pencils in a straight line down the card
        }
    }
    }
}

/**
 * The drop-down list of what an evening can be: each product evening (the Findley treatment, the toner, niacinamide, Vitamin C, both
 * serums) and a rest night — the one it is now ticked ✓ — and, once a choice has been made, "Follow the plan" to take it back. Picking
 * one sets that evening and the plan works out the nights after it again at once ([SkinCareStore.setChosen]).
 */
@Composable
internal fun EveningChoices(
    expanded: Boolean,
    date: LocalDate,
    current: EveningKind,
    chosen: Boolean,
    onChoose: (EveningKind?) -> Unit,
    onClose: () -> Unit,
    kinds: List<EveningKind> = EveningKind.entries,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onClose) {
        Text(
            "Evening of " + date.format(dayFmt),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )
        kinds.forEach { kind ->
            DropdownMenuItem(
                text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        EveningChip(kind)
                        Column(modifier = Modifier.padding(start = 10.dp)) {
                            Text(kind.label, fontWeight = if (kind == current) FontWeight.Bold else FontWeight.Normal)
                            Text(eveningText(kind), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (kind == current) Text("  ✓", fontWeight = FontWeight.Bold)
                    }
                },
                onClick = { onChoose(kind) },
                modifier = Modifier.devRef("1.5.8.${kind.ordinal + 1}", "Skin care choice (${kind.label})"),
            )
        }
        if (chosen) {
            DropdownMenuItem(
                text = { Text("Follow the plan again", color = MaterialTheme.colorScheme.primary) },
                onClick = { onChoose(null) },
                modifier = Modifier.devRef("1.5.8.0", "Skin care choice (follow the plan)"),
            )
        }
    }
}

/** "Work 12:30–21:00 · UV 2 · 14°C": the day's work and weather in plain words ("UV low (a guess)" until a town is set). */
internal fun infoLine(work: WorkSchedule, date: LocalDate, reading: UvReading, isPast: Boolean): String {
    val shift = work.shiftOn(date)
    val workText = when {
        shift != null -> "Work ${shift.start.format(timeFmt)}–${shift.end.format(timeFmt)}" + if (shift.endsNextDay) " (+1)" else ""
        work.isOff(date) -> "Day off"
        else -> "Work unknown"
    }
    val weather = when {
        reading.basis == UvBasis.FORECAST -> reading.short() + (reading.tempMaxC?.let { " · ${it.roundToInt()}°C" } ?: "")
        isPast -> "" // nothing is known about the weather on an old day
        else -> "${reading.short()} (a guess)"
    }
    return listOf(workText, weather).filter { it.isNotEmpty() }.joinToString("  ·  ")
}
