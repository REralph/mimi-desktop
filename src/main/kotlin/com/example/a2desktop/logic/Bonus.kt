package com.example.a2desktop.logic

import java.time.LocalDate
import java.time.temporal.ChronoUnit

// The Vitality card's "What's needed" list and the bonus things. A bonus thing (a massage, the sauna) is never required: it only adds BONUS_POINTS to a day it was done, so it can make up
// for a miss but is never itself missed. The needed list is what to do now to earn the day's points: the vitamins still to take, tonight's skin care, the recurring things that are overdue or
// coming up — and, last, the bonus things that are there to be done. Plain functions of plain values, unit-tested.

/** What each bonus thing done on a day adds to that day's score (never above 100). */
const val BONUS_POINTS = 10

/** A bonus thing within this many days of its next date is listed as something to do; further off it stays out of the way. */
const val BONUS_LEAD_DAYS = 14

/** The day a bonus thing that comes round every [everyMonths] months is next due: that long after it was last done (or after the schedule began); null for one with no schedule. */
fun bonusNextDue(everyMonths: Int, lastDone: LocalDate?, startedOn: LocalDate?, today: LocalDate): LocalDate? =
    if (everyMonths <= 0) null else (lastDone ?: startedOn ?: today).plusMonths(everyMonths.toLong())

/** When a bonus thing is next due, in words: "any day" without a schedule, else "due now", "in 9 days", "in 5 weeks", "in 3 months". */
fun bonusWhen(next: LocalDate?, today: LocalDate): String = bonusWhenIn(next?.let { ChronoUnit.DAYS.between(today, it) })

/** The same from the number of days to go ([days] null: no schedule). */
fun bonusWhenIn(days: Long?): String {
    if (days == null) return "any day"
    return when {
        days <= 0L -> "due now"
        days == 1L -> "tomorrow"
        days < 14L -> "in $days days"
        days < 60L -> "in ${days / 7} weeks"
        else -> "in ${days / 30} months"
    }
}

/** A recurring thing that is on the Upcoming list now (overdue, due, or inside its lead): its title, how far off in words and whether it is overdue. */
data class RecurringNeed(val title: String, val label: String, val overdue: Boolean, val daysAway: Long)

/** A bonus thing for the needed list: its emoji and name, how many days to its next date (null: no schedule) and whether it has been done today. */
data class BonusNeed(val emoji: String, val name: String, val daysAway: Long?, val doneToday: Boolean)

/** One line of the needed list: what to do, and whether it is urgent (overdue, or something that costs points if left) or just a bonus on offer. */
data class Need(val kind: NeedKind, val text: String, val urgent: Boolean)

enum class NeedKind { RECURRING, VITAMINS, SKIN, BONUS }

/**
 * What is needed now, most pressing first: the recurring things that are overdue (the longest first), the vitamins still to take today, tonight's skin care, the recurring things that
 * are due today or soon, and then the bonus things worth doing — those with no schedule always, a scheduled one once it is within [BONUS_LEAD_DAYS] days of its date; none already done today.
 * Empty when there is nothing to do.
 */
fun neededNow(today: DayVitality?, recurring: List<RecurringNeed>, bonus: List<BonusNeed>): List<Need> {
    val out = mutableListOf<Need>()
    recurring.filter { it.overdue }.sortedBy { it.daysAway }.forEach { out += Need(NeedKind.RECURRING, "🔁 ${it.title} — ${it.label}", urgent = true) }
    val pending = today?.pending.orEmpty()
    if (pending.isNotEmpty()) {
        val names = pending.take(3).joinToString(", ") + if (pending.size > 3) " +${pending.size - 3} more" else ""
        out += Need(NeedKind.VITAMINS, "💊 ${pending.size} to take today: $names", urgent = false)
    }
    if (today?.skin == DoseState.PLANNED) out += Need(NeedKind.SKIN, "🧴 Skin care tonight", urgent = false)
    recurring.filter { !it.overdue }.sortedBy { it.daysAway }.forEach { out += Need(NeedKind.RECURRING, "🔁 ${it.title} — ${it.label}", urgent = false) }
    bonus.filter { !it.doneToday && (it.daysAway == null || it.daysAway <= BONUS_LEAD_DAYS) }.forEach {
        out += Need(NeedKind.BONUS, "⭐ ${it.emoji} ${it.name} — ${bonusWhenIn(it.daysAway)} · +$BONUS_POINTS", urgent = false)
    }
    return out
}
