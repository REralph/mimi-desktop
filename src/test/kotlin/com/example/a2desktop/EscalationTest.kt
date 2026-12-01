package com.example.a2desktop

import com.example.a2desktop.logic.CONSISTENCY_DAYS_BEFORE
import com.example.a2desktop.logic.GYM_POWER_UP
import com.example.a2desktop.logic.STREAK_CAP_DAYS
import com.example.a2desktop.logic.STREAK_STEP_POINTS
import com.example.a2desktop.logic.ScoredHabit
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.consistencyCap
import com.example.a2desktop.logic.consistencyMultiplier
import com.example.a2desktop.logic.escalated
import com.example.a2desktop.logic.gymPointsOn
import com.example.a2desktop.logic.habitPointsByDay
import com.example.a2desktop.logic.streakPointsByDay
import com.example.a2desktop.logic.streakPointsOn
import com.example.a2desktop.logic.streakRun
import com.example.a2desktop.logic.timesBefore
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Points that climb with repetition (2026-12-01, the user: "escalate 1, 2, 3 — the second day times two — depending on the habit, by what it costs and what my goal is"): the same rule as the phone's
 * (ConsistencyTest there), now in the desktop's record too so the two apps score alike — and Streak, which climbs the longer a run goes on.
 */
class EscalationTest {
    private val today = LocalDate.of(2026, 12, 1)
    private fun day(back: Int) = today.minusDays(back.toLong())

    @Test fun theStepsAreOnceThenTwiceThenThreeTimesUpToACeilingThatDependsOnTheSize() {
        assertEquals(listOf(1, 2, 3, 3), (0..3).map { consistencyMultiplier(it) })
        assertEquals(1, consistencyMultiplier(-4), "never below the usual")
        assertEquals(3, consistencyCap(11))
        assertEquals(4, consistencyCap(12))
        assertEquals(4, consistencyCap(-15), "a bad habit that costs the usual 15 climbs as far as four times")
        assertEquals(5, consistencyCap(20))
        assertEquals(5, consistencyCap(-30))
    }

    @Test fun aGoodThingClimbsAndABadOneFallsByTheSameSteps() {
        assertEquals(listOf(10, 20, 30, 30), (0..3).map { escalated(10, it) })
        assertEquals(listOf(-15, -30, -45, -60, -60), (0..4).map { escalated(-15, it) })
        assertEquals(listOf(20, 40, 60, 80, 100, 100), (0..5).map { escalated(20, it) })
        assertEquals(0, escalated(0, 3))
    }

    @Test fun onlyTheSixDaysBeforeADayCountAndTheDayItselfDoesNot() {
        assertEquals(6, CONSISTENCY_DAYS_BEFORE)
        val done = listOf(day(0), day(1), day(6), day(7), day(20))
        assertEquals(2, timesBefore(day(0), done), "yesterday and six days back: the seventh day back is out, and the day itself is not counted")
        assertEquals(0, timesBefore(day(20), done))
    }

    @Test fun eachDayOfARunOfABadHabitCostsMoreThanTheDayBefore() {
        val sweets = ScoredHabit(4, "🍬 Sweets", -15)
        val run = (5 downTo 0).map { day(it) }
        val points = habitPointsByDay(listOf(sweets), mapOf(4L to run), today)
        assertEquals(listOf(-15, -30, -45, -60, -60, -60), run.map { points.getValue(it).getValue("🍬 Sweets") })
    }

    @Test fun aHabitDoneOnceAWeekNeverClimbsAndOneThatIsNotScoredHasNoFigure() {
        val scrolling = ScoredHabit(3, "📱 Doomscrolling", -15)
        val weekly = listOf(day(14), day(7), day(0))
        val points = habitPointsByDay(listOf(scrolling), mapOf(3L to weekly), today)
        assertEquals(listOf(-15, -15, -15), weekly.map { points.getValue(it).getValue("📱 Doomscrolling") })
        assertTrue(habitPointsByDay(listOf(ScoredHabit(9, "📖 Reading", 0)), mapOf(9L to listOf(day(0))), today).isEmpty())
    }

    @Test fun aGymDayClimbsWithTheGymDaysOfTheWeekBefore() {
        assertEquals(GYM_POWER_UP, gymPointsOn(today, emptyList()))
        assertEquals(20, gymPointsOn(today, listOf(day(2))))
        assertEquals(30, gymPointsOn(today, listOf(day(1), day(3))))
        assertEquals(30, gymPointsOn(today, listOf(day(1), day(2), day(3), day(4))), "and stops at three times")
        assertEquals(GYM_POWER_UP, gymPointsOn(today, listOf(day(8))), "a session over a week ago doesn't count")
    }

    @Test fun eachStreakDayInARunIsWorthTwoMoreUpToTheFifthAndThenItStaysThere() {
        assertEquals(2, STREAK_STEP_POINTS)
        assertEquals(5, STREAK_CAP_DAYS)
        assertEquals(listOf(0, 2, 4, 6, 8, 10, 10, 10), (0..7).map { streakPointsOn(it) })
    }

    @Test fun aStreakRunIsTheDaysInARowAndABreakStartsItAgain() {
        val streak = setOf(day(6), day(5), day(4), day(2), day(1), day(0))
        assertEquals(3, streakRun(day(4), streak))
        assertEquals(0, streakRun(day(3), streak), "a day that is not Streak has no run")
        assertEquals(3, streakRun(day(0), streak), "the break on day 3 started it again")
        val points = streakPointsByDay(streak, today)
        assertEquals(listOf(2, 4, 6, 2, 4, 6), listOf(day(6), day(5), day(4), day(2), day(1), day(0)).map { points.getValue(it) })
        assertTrue(day(3) !in points)
    }

    @Test fun theStreakPointsCoverTheWindowButCountTheDaysBeforeIt() {
        val streak = (0..9).map { day(it) }.toSet()
        val short = streakPointsByDay(streak, today, windowDays = 3)
        assertEquals(setOf(day(0), day(1), day(2)), short.keys)
        assertEquals(10, short.getValue(day(0)), "the tenth day of the run, though only three days are in the window")
        assertEquals(VITALITY_DAYS, streakPointsByDay((0..99).map { day(it) }.toSet(), today).size, "the usual window is the last 60")
    }
}
