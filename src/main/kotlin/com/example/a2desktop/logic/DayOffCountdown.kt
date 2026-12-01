package com.example.a2desktop.logic

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// The countdown to the user's next days off (👾). Which days are off comes from the work times the phone shares (see [WorkSchedule]) — a day the
// phone's rota read hasn't covered is neither work nor a day off. When the rota gives no day off to count to, it counts to Sunday instead, and says
// so. A date and time picked by hand beats both. Plain functions of plain values, unit-tested.

/** The time of day the countdown aims at on the first day off, until the user changes it. */
val DEFAULT_DAY_OFF_TIME: LocalTime = LocalTime.of(8, 30)

/** What the countdown is counting to. */
enum class CountdownKind {
    /** The first day of the next run of days off, from the phone's work times. */
    NEXT_DAYS_OFF,

    /** Sunday — used when the work times give no day off to count to (none shared yet, or none ahead in the days they cover). */
    UNTIL_SUNDAY,

    /** A date and time the user picked by hand. */
    PICKED_DATE,
}

/**
 * The day the Calendar marks for the 👾 countdown (the green ring and the 👾 in its corner): [target] unless that day has already gone (2026-12-01: the ring stayed round the 30th long after the day it counted to) — then
 * nothing is marked and the calendar is plain again. Today still counts.
 */
fun liveDayOffTarget(target: LocalDate?, today: LocalDate): LocalDate? = target?.takeUnless { it.isBefore(today) }

/** What the day-off card has to say. */
sealed interface DayOffCountdown {
    /**
     * Counting down to [target]. [minutesLeft] is rounded UP to whole minutes (4 h 19 min 58 s is "4 hours 20 minutes"), so it only reaches 0 when the
     * moment itself arrives. [todayIsOff] is true when today is a day off but not the day being counted to — you are already off, and this is the
     * next time off after it (only for [CountdownKind.NEXT_DAYS_OFF]).
     */
    data class Counting(
        val target: ZonedDateTime,
        val minutesLeft: Long,
        val todayIsOff: Boolean,
        val kind: CountdownKind = CountdownKind.NEXT_DAYS_OFF,
    ) : DayOffCountdown

    /** The date and time the user picked has gone by ([target]); nothing is counted until they pick another or go back to automatic. */
    data class PickedPassed(val target: ZonedDateTime) : DayOffCountdown
}

private fun minutesUntil(now: ZonedDateTime, target: ZonedDateTime): Long = (Duration.between(now, target).toMillis() + 59_999L) / 60_000L

/**
 * What to count to: the date and time [picked] (at [at]) if one is picked; otherwise [at] on the first day of the next run of days off (the first
 * day off after a day's work — [DayPick.FIRST_DAY_OFF]) that is still ahead of [now]; otherwise [at] on the next Sunday. Today counts while [at]
 * hasn't passed yet. Only days the rota read covers are looked at for a day off, so a rota that stops short falls back to Sunday (labelled as such)
 * rather than a made-up day off.
 */
fun dayOffCountdown(schedule: WorkSchedule, now: ZonedDateTime, at: LocalTime, picked: LocalDate? = null): DayOffCountdown {
    if (picked != null) {
        val target = picked.atTime(at).atZone(now.zone)
        return if (target.isAfter(now)) {
            DayOffCountdown.Counting(target, minutesUntil(now, target), todayIsOff = false, kind = CountdownKind.PICKED_DATE)
        } else {
            DayOffCountdown.PickedPassed(target)
        }
    }
    val today = now.toLocalDate()
    val lastRead = if (schedule.received) schedule.coveredDays.maxOrNull() else null
    var day = today
    while (lastRead != null && !day.isAfter(lastRead)) {
        if (DayPick.FIRST_DAY_OFF.matches(day, schedule)) {
            val target = day.atTime(at).atZone(now.zone)
            if (target.isAfter(now)) {
                return DayOffCountdown.Counting(target, minutesUntil(now, target), todayIsOff = day != today && schedule.isOff(today))
            }
        }
        day = day.plusDays(1)
    }
    // Nothing to count to in the rota: the next Sunday at [at] (today, if it is Sunday and [at] is still ahead).
    var sunday = today
    while (sunday.dayOfWeek != DayOfWeek.SUNDAY || !sunday.atTime(at).atZone(now.zone).isAfter(now)) sunday = sunday.plusDays(1)
    val target = sunday.atTime(at).atZone(now.zone)
    return DayOffCountdown.Counting(target, minutesUntil(now, target), todayIsOff = false, kind = CountdownKind.UNTIL_SUNDAY)
}

/** "4 hours 20 minutes", "1 hour", "20 minutes", "Now" — whole hours (not days) and minutes, as the panel shows them. */
fun countdownText(minutesLeft: Long): String {
    val minutes = minutesLeft.coerceAtLeast(0)
    if (minutes == 0L) return "Now"
    val h = minutes / 60
    val m = minutes % 60
    val hours = "$h ${if (h == 1L) "hour" else "hours"}"
    val mins = "$m ${if (m == 1L) "minute" else "minutes"}"
    return when {
        h == 0L -> mins
        m == 0L -> hours
        else -> "$hours $mins"
    }
}

/** The countdown as the small 👾 chip on the Habits card says it (2026-11-29): the whole hours and the minutes — "17h 05m", "42m", "now" — or "passed" for a picked moment that has gone by. */
fun dayOffChipText(state: DayOffCountdown): String = when (state) {
    is DayOffCountdown.Counting -> {
        val minutes = state.minutesLeft.coerceAtLeast(0)
        val h = minutes / 60
        val m = minutes % 60
        when {
            minutes == 0L -> "now"
            h == 0L -> "${m}m"
            else -> "${h}h ${"%02d".format(m)}m"
        }
    }
    is DayOffCountdown.PickedPassed -> "passed"
}

/**
 * The day the countdown goes to by itself — the first day of the next days off from the work times (else Sunday), at [at] — whatever date is picked.
 * The 👾 card's calendar puts the 👾 on it, so it stays visible while another day is picked.
 */
fun automaticDayOff(schedule: WorkSchedule, now: ZonedDateTime, at: LocalTime): LocalDate =
    (dayOffCountdown(schedule, now, at, picked = null) as DayOffCountdown.Counting).target.toLocalDate()

private val longDay = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)
private val shortDay = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

/** The big line of the panel: the time left, or (for a picked moment that has gone by) a short word on that. */
fun dayOffHeadline(state: DayOffCountdown): String = when (state) {
    is DayOffCountdown.Counting -> countdownText(state.minutesLeft)
    is DayOffCountdown.PickedPassed -> "That time has passed"
}

/** The line under the big one: what it counts to. */
fun dayOffDetail(state: DayOffCountdown): String = when (state) {
    is DayOffCountdown.Counting -> "until ${state.target.format(longDay)} at ${clockTimeText(state.target.toLocalTime())}"
    is DayOffCountdown.PickedPassed -> "The date and time you picked (${state.target.format(shortDay)} at ${clockTimeText(state.target.toLocalTime())}) has gone by."
}

/** Said under the countdown when today is already a day off: this is the next time off after it. */
const val TODAY_IS_OFF_NOTE = "Today is a day off too — this counts to your next days off."

/** Said under the countdown when there was no day off to count to, so it counts to Sunday. */
const val UNTIL_SUNDAY_NOTE = "No day off found in the work times Mimi has, so this counts to Sunday."

/** The small note under the countdown, if there is one for it. */
fun dayOffNote(state: DayOffCountdown): String? = when {
    state is DayOffCountdown.Counting && state.kind == CountdownKind.UNTIL_SUNDAY -> UNTIL_SUNDAY_NOTE
    state is DayOffCountdown.Counting && state.todayIsOff -> TODAY_IS_OFF_NOTE
    else -> null
}

/** "08:30" — how a time is shown and kept in its file. */
fun clockTimeText(time: LocalTime): String = "%02d:%02d".format(time.hour, time.minute)
