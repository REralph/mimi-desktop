package com.example.a2desktop.logic

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.min

// Points that climb with repetition (2026-12-01; first made on the phone on 2026-11-27 as x1, x1.5, x2, x2.5). The user, voice: "the points should escalate 1, 2, 3 — the second day times two — depending on the habit, by what it costs
// and what my goal is". So the more often something is done within the week, the more it is worth — and the more a bad habit costs: the first time is its usual points, the second TWICE that, the third three times, and so on up to
// a ceiling that depends on how big the thing is (small things stop at x3; the heavy ones, the ones that cost or earn 12 or more, climb to x4 and, at 20 or more, x5). It works both ways: a good habit worth +10 climbs +10, +20, +30;
// a bad one that costs 15 falls -15, -30, -45, -60. Streak climbs the same way, a little each day it goes on (see streakPointsOn). Plain functions of plain values, unit-tested; nothing here draws and nothing here is stored —
// every figure is worked out from the days that were recorded, so changing a habit's points changes the whole record at once. The desktop has the same file (Escalation.kt) so the two apps score alike.

/** The days a repeat counts for: a habit done again within this many days before a day (the week before it) makes that day's figure bigger. */
const val CONSISTENCY_DAYS_BEFORE = 6

/** How far a thing's points may climb, as a multiple of its usual points: x3 for a small thing, x4 from 12 points, x5 from 20 ("based on the cost"). */
fun consistencyCap(usual: Int): Int = when {
    abs(usual) >= 20 -> 5
    abs(usual) >= 12 -> 4
    else -> 3
}

/** What the usual points are multiplied by when the thing was already done [timesBefore] times in the week before: x1 the first time, x2 the second, x3 the third ... up to [cap]. */
fun consistencyMultiplier(timesBefore: Int, cap: Int = 3): Int = (timesBefore + 1).coerceIn(1, cap.coerceAtLeast(1))

/** How many times something was done in the [CONSISTENCY_DAYS_BEFORE] days before [date] (the day itself is not counted): [done] are the days it was done. */
fun timesBefore(date: LocalDate, done: Collection<LocalDate>): Int {
    val from = date.minusDays(CONSISTENCY_DAYS_BEFORE.toLong())
    return done.count { !it.isBefore(from) && it.isBefore(date) }
}

/** [points] (positive for something good, negative for something bad) made bigger for [timesBefore] earlier repeats in the week: x1, x2, x3 ... as far as [consistencyCap] allows, the sign kept. */
fun escalated(points: Int, timesBefore: Int): Int = if (points == 0) 0 else points * consistencyMultiplier(timesBefore, consistencyCap(points))

/** One habit as the points need it: its id, the name the card writes it by ("🍬 Sweets") and its usual points (negative for a bad habit, 0 when it isn't scored). */
data class ScoredHabit(val id: Long, val label: String, val usual: Int)

/**
 * What each habit logged on each of the last [windowDays] days was worth that day: its usual points made bigger by how many times it was already logged in the week before ([recorded] are the days each habit
 * was logged, by id, however far back). A habit that isn't scored (0) is left out. The result is by day, then by the name the card shows.
 */
fun habitPointsByDay(habits: List<ScoredHabit>, recorded: Map<Long, Collection<LocalDate>>, today: LocalDate, windowDays: Int = VITALITY_DAYS): Map<LocalDate, Map<String, Int>> {
    val from = today.minusDays((windowDays - 1).toLong())
    val out = mutableMapOf<LocalDate, MutableMap<String, Int>>()
    habits.filter { it.usual != 0 }.forEach { habit ->
        val days = recorded[habit.id].orEmpty()
        days.filter { !it.isBefore(from) && !it.isAfter(today) }.forEach { day ->
            out.getOrPut(day) { linkedMapOf() }[habit.label] = escalated(habit.usual, timesBefore(day, days))
        }
    }
    return out
}

/** What a habit would be worth if it were logged on [date]: the same figure the day's record uses, so the button and the score agree. */
fun habitPointsOn(habit: ScoredHabit, date: LocalDate, recorded: Collection<LocalDate>): Int = escalated(habit.usual, timesBefore(date, recorded))

/** What a gym day is worth on [date], by how many gym days there were in the week before: [GYM_POWER_UP] to start, then twice, three times that. */
fun gymPointsOn(date: LocalDate, trained: Collection<LocalDate>): Int = escalated(GYM_POWER_UP, timesBefore(date, trained))

// ---- Streak ----

/** What each day of a Streak run adds (2026-12-01, "when I'm streak the points should increase over time"): 2 for the first day, 4 for the second, 6, 8 and 10 — and 10 a day from the fifth day on. */
const val STREAK_STEP_POINTS = 2

/** The day of a run from which Streak stops climbing. */
const val STREAK_CAP_DAYS = 5

/** How many Streak days in a row end on [day] (0 when [day] itself is not a Streak day): [streakDays] are the days Streak holds. */
fun streakRun(day: LocalDate, streakDays: Set<LocalDate>): Int {
    var n = 0
    var d = day
    while (d in streakDays) {
        n++
        d = d.minusDays(1)
    }
    return n
}

/** What the [run]th Streak day in a row is worth. */
fun streakPointsOn(run: Int): Int = min(run.coerceAtLeast(0), STREAK_CAP_DAYS) * STREAK_STEP_POINTS

/** What each Streak day of the last [windowDays] days was worth, by day: its place in the run it belongs to sets the points (a day that is not Streak isn't in the map). */
fun streakPointsByDay(streakDays: Collection<LocalDate>, today: LocalDate, windowDays: Int = VITALITY_DAYS): Map<LocalDate, Int> {
    val all = streakDays.toSet()
    val from = today.minusDays((windowDays - 1).toLong())
    return all.filter { !it.isBefore(from) && !it.isAfter(today) }.associateWith { streakPointsOn(streakRun(it, all)) }
}
