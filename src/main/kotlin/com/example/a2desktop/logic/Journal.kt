package com.example.a2desktop.logic

import com.example.a2desktop.model.UpcomingItem
import com.example.a2desktop.model.UpcomingKind
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// The Calendar's Journal card (it was the Tasks card): the row of recurring things to tick off, and the Upcoming list under it. A recurring thing stays OUT of the Upcoming list until it is
// a few days away (its "lead": 2 days for the bed sheets, 3 for the water change, 4 for the haircut, 3 for anything else), then appears dimly and brightens as the day comes, and is at full
// strength on the day and after it ("N days overdue"). Anything that does not recur is always shown at full strength. Ticking a recurring thing sends it on to its next date. Plain functions
// of plain values, unit-tested.

/** Whether the phone's Upcoming list says [item] comes round again (any label but "One-time" and none at all — see [labelRepeats]). */
fun UpcomingItem.recurs(): Boolean = labelRepeats(repeat)

/**
 * The recurring things for the row of emoji: each title once (the one due soonest when the phone holds several of the same name), the soonest due first. [dueOf] is the day
 * an item is shown on the Upcoming list (its own due date, or the smart day inside its period).
 */
fun recurringItems(upcoming: List<UpcomingItem>, dueOf: (UpcomingItem) -> LocalDate): List<UpcomingItem> =
    upcoming.filter { it.recurs() }
        .sortedBy(dueOf)
        .distinctBy { titleKey(it.title) }

/** The weekday a bare weekday label ("Tuesday") names — what the phone sends for a weekly task pinned to a weekday — or null for any other label. */
private fun weekdayOf(label: String?): DayOfWeek? =
    DayOfWeek.entries.firstOrNull { label?.trim().equals(it.getDisplayName(TextStyle.FULL, Locale.ENGLISH), ignoreCase = true) }

/** Whether the PC can work out when [item] is next due once it has been done: its label says how often ("Every 6 weeks"), or it names a weekday ("Tuesday"). */
fun canCountNext(item: UpcomingItem): Boolean = parseRepeatLabel(item.repeat) != null || weekdayOf(item.repeat) != null

/**
 * The day [item] is next due: when its current occurrence was ticked off ([doneOn]) it is counted from THAT day by the repeat ("every 6 weeks", done on the 8th: the 6 weeks after the 8th),
 * so something done a few days early or late is next due that long after it was really done — a weekly task pinned to a weekday ("Tuesday") is next due on the first such weekday after the day it was
 * done; otherwise it is [shownDue], the day it is listed on now. A repeat the label doesn't spell out any other way can't be counted, so it stays on [shownDue].
 */
fun nextDueDate(item: UpcomingItem, doneOn: LocalDate?, shownDue: LocalDate): LocalDate {
    if (doneOn == null) return shownDue
    parseRepeatLabel(item.repeat)?.let { return doneOn.plus(it.interval.toLong(), it.unit) }
    weekdayOf(item.repeat)?.let { return doneOn.with(TemporalAdjusters.next(it)) }
    return shownDue
}

/** How many days before it is due a recurring thing first shows in the Upcoming list when nothing was chosen for it. */
const val DEFAULT_LEAD_DAYS = 3

/** The most days ahead a recurring thing can be set to show (past it, "always": see [ALWAYS_LEAD_DAYS]). */
const val MAX_LEAD_DAYS = 30

/** The lead that means "always": the thing never leaves the To do list (2026-12-01, "10% Water Change must continuously stay in the list"); it rests dimly until a week before it is due, then brightens. */
const val ALWAYS_LEAD_DAYS = 365

/** How strong an "always" thing is while it is further off than [ALWAYS_BRIGHTEN_DAYS]. */
const val ALWAYS_RESTING_STRENGTH = 0.55f

/** How many days before it is due an "always" thing starts to brighten. */
const val ALWAYS_BRIGHTEN_DAYS = 7

/** An event (a friend, an errand, sport, a massage, homework) first shows this many days ahead — about two and a half weeks (2026-12-01) — dim, and is at full strength from [EVENT_FULL_DAYS] before. */
const val EVENT_SHOW_DAYS = 17

/** From this many days before it, an event is at full strength: a week. */
const val EVENT_FULL_DAYS = 7

/** How strong a row is the day it first appears (the day its lead begins): dim but readable, rising to full strength on the day it is due. */
const val LEAD_FLOOR_STRENGTH = 0.35f

private val BED = Regex("""\bbed\b""")

/**
 * How many days ahead a recurring thing called [title] first shows by default: the bed sheets (or bed cover) 2, the water change 3, the haircut 4, anything else [DEFAULT_LEAD_DAYS]. Found by
 * words in the title, whatever the capitals; the user's own choice for a title (see the Journal's lead window) overrides it.
 */
fun defaultLeadDays(title: String): Int {
    val t = title.lowercase(Locale.ROOT)
    return when {
        "haircut" in t || "hair cut" in t -> 4
        "water change" in t -> 3
        BED.containsMatchIn(t) -> 2
        else -> DEFAULT_LEAD_DAYS
    }
}

/**
 * How strongly a recurring thing's row is drawn when it is [daysAway] days from being due and shows [lead] days ahead: 0 while it is further off than that (it is out of the list),
 * [LEAD_FLOOR_STRENGTH] on the first day it shows, rising a step each day, and 1 on the day it is due and after.
 */
fun leadStrength(daysAway: Long, lead: Int): Float = when {
    daysAway <= 0L -> 1f
    lead >= ALWAYS_LEAD_DAYS -> if (daysAway <= ALWAYS_BRIGHTEN_DAYS) ALWAYS_RESTING_STRENGTH + (1f - ALWAYS_RESTING_STRENGTH) * (1f - daysAway.toFloat() / ALWAYS_BRIGHTEN_DAYS) else ALWAYS_RESTING_STRENGTH
    daysAway > lead -> 0f
    else -> LEAD_FLOOR_STRENGTH + (1f - LEAD_FLOOR_STRENGTH) * (1f - daysAway.toFloat() / lead)
}

/** How strong an event is [daysAway] days before it: 0 while it is further off than [EVENT_SHOW_DAYS] (out of the list), dim ([LEAD_FLOOR_STRENGTH]) on the first day, brighter each day, full from [EVENT_FULL_DAYS] before it and after. */
fun eventStrength(daysAway: Long): Float = when {
    daysAway <= EVENT_FULL_DAYS -> 1f
    daysAway > EVENT_SHOW_DAYS -> 0f
    else -> LEAD_FLOOR_STRENGTH + (1f - LEAD_FLOOR_STRENGTH) * (EVENT_SHOW_DAYS - daysAway).toFloat() / (EVENT_SHOW_DAYS - EVENT_FULL_DAYS)
}

/** How an Upcoming row looks: the day it is due, how strongly it is drawn (0..1), what its right-hand label says and whether it is overdue. */
data class UpcomingShow(val due: LocalDate, val strength: Float, val label: String, val overdue: Boolean)

/**
 * What the Upcoming list does with [item] when the day looked at is [reference]: null when it is not listed, else how it is drawn. A thing that doesn't recur is always listed at full
 * strength, until it has been ticked off (then it is gone). A recurring thing is due on [nextDueDate]; once ticked off it moves to its next date, and it is only listed when that is within
 * [lead] days of [reference] — dim at first, brighter each day, full strength from the day it is due. One that was ticked off but whose next date can't be counted is gone too.
 */
fun upcomingShow(item: UpcomingItem, doneOn: LocalDate?, shownDue: LocalDate, reference: LocalDate, lead: Int): UpcomingShow? {
    val recurring = item.recurs()
    if (doneOn != null && (!recurring || !canCountNext(item))) return null
    val due = if (recurring) nextDueDate(item, doneOn, shownDue) else shownDue
    val away = ChronoUnit.DAYS.between(reference, due)
    val strength = when {
        recurring -> leadStrength(away, lead)
        item.kind == UpcomingKind.EVENT -> eventStrength(away)
        else -> 1f
    }
    if (strength <= 0f) return null
    return UpcomingShow(due, strength, dueLabel(due, reference), away < 0L)
}

/** "Today", "Tomorrow", "in 4 days", "1 day overdue", "9 days overdue": how far [due] is from [reference] — no date. */
fun dueLabel(due: LocalDate, reference: LocalDate): String {
    val days = ChronoUnit.DAYS.between(reference, due)
    return when {
        days == 0L -> "Today"
        days == 1L -> "Tomorrow"
        days > 1L -> "in $days days"
        days == -1L -> "1 day overdue"
        else -> "${-days} days overdue"
    }
}

/** "today", "yesterday", "5 days ago": when something was last done, as far back from [today] — no date. */
fun doneAgo(done: LocalDate, today: LocalDate): String {
    val days = ChronoUnit.DAYS.between(done, today)
    return when {
        days <= 0L -> "today"
        days == 1L -> "yesterday"
        else -> "$days days ago"
    }
}
