package com.example.a2desktop

import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.BLUE_DAY_SCORE
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.MAX_HABIT_POINTS
import com.example.a2desktop.logic.ScoreMove
import com.example.a2desktop.logic.coachLine
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.describeDay
import com.example.a2desktop.logic.habitPointsOf
import com.example.a2desktop.logic.scoreMove
import com.example.a2desktop.logic.weekTrend
import com.example.a2desktop.ui.vitalityRecord
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Good habits and bad habits are worth points (2026-11-27): a bad habit costs what it is given (−15 usually), a good one earns what it is given (nothing until it is given some), what the user gave is kept, and the
 * day's score, the day's description and the record all follow it. Also the week's trend and the coach line.
 */
class HabitPointsTest {
    private val today = LocalDate.of(2026, 11, 25)
    private val yesterday = today.minusDays(1)

    private fun doses(taken: Int = 0, missed: Int = 0) = List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) }

    private fun day(
        date: LocalDate = yesterday, taken: Int = 5, missed: Int = 5,
        bad: List<String> = emptyList(), good: List<String> = emptyList(), pts: Map<String, Int> = emptyMap(), gym: Boolean = false,
    ) = dayVitality(date, today, doses(taken, missed), bad, gym, goodHabits = good, habitPoints = pts)

    // ---- what a habit is worth ----

    @Test fun aBadHabitCostsItsPointsAndAGoodOneEarnsThemAndZeroIsNotScored() {
        assertEquals(-BAD_HABIT_DAMAGE, habitPointsOf(bad = true, override = null), "bad: the usual cost")
        assertEquals(-5, habitPointsOf(true, 5))
        assertEquals(0, habitPointsOf(false, null), "good with nothing given: not scored")
        assertEquals(8, habitPointsOf(false, 8))
        assertEquals(0, habitPointsOf(true, 0), "a bad habit set to 0 costs nothing")
        assertEquals(-MAX_HABIT_POINTS, habitPointsOf(true, 999), "never more than the most")
        assertEquals(MAX_HABIT_POINTS, habitPointsOf(false, 999))
    }

    @Test fun theDaysScoreFollowsWhatTheHabitsAreWorth() {
        val base = day()
        assertEquals(50, base.score)
        assertEquals(55, day(good = listOf("📖 Reading"), pts = mapOf("📖 Reading" to 5)).score, "a good habit adds its points")
        assertEquals(35, day(bad = listOf("🍕 Takeaway")).score, "a bad habit with no points given costs the usual 15")
        assertEquals(20, day(bad = listOf("🍕 Takeaway"), pts = mapOf("🍕 Takeaway" to -30)).score, "or what it was given")
        assertEquals(48, day(bad = listOf("🍕 Takeaway"), good = listOf("📖 Reading"), pts = mapOf("🍕 Takeaway" to -12, "📖 Reading" to 10)).score, "both on one day")
        assertEquals(100, day(taken = 10, missed = 0, good = listOf("📖 Reading"), pts = mapOf("📖 Reading" to 20)).score, "never above 100")
        assertEquals(0, day(taken = 0, missed = 10, bad = listOf("🍕 Takeaway"), pts = mapOf("🍕 Takeaway" to -30)).score, "never below 0")
    }

    @Test fun aGoodHabitOnADayStillToComeIsNotCounted() {
        val future = day(date = today.plusDays(2), taken = 0, missed = 0, good = listOf("📖 Reading"), pts = mapOf("📖 Reading" to 5))
        assertTrue(future.goodHabits.isEmpty())
    }

    @Test fun theDaysDescriptionNamesEachHabitWithItsPoints() {
        val usual = describeDay(day(bad = listOf("🍕 Takeaway")), today)
        assertTrue("Bad habits: 🍕 Takeaway (−$BAD_HABIT_DAMAGE each)" in usual, usual.toString())
        val custom = describeDay(day(bad = listOf("🍕 Takeaway", "🌙 Late night"), good = listOf("📖 Reading"), pts = mapOf("🍕 Takeaway" to -20, "🌙 Late night" to -5, "📖 Reading" to 7)), today)
        assertTrue("Bad habits: 🍕 Takeaway (−20), 🌙 Late night (−5)" in custom, custom.toString())
        assertTrue("Good habits: 📖 Reading (+7)" in custom, custom.toString())
    }

    // ---- what is kept ----

    private val sample = DesktopStore(today).also { it.loadSampleData() }
    private val reading get() = sample.habits.first { it.name == "Reading" }
    private val takeaway get() = sample.habits.first { it.name == "Takeaway" }
    private val streak get() = sample.habits.first { it.isStreak }

    /** The sample habits with the takeaway marked as one that breaks the streak (so it is a bad habit until the user says otherwise). */
    private fun habitsWithBreaker() = sample.habits.map { if (it.name == "Takeaway") it.copy(breaksStreakOfHabitId = streak.id) else it }

    @Test fun thePointsGivenToAHabitAreKeptAndTheSignFollowsWhetherItIsBad() {
        val f = File(Files.createTempDirectory("a2-habit-points").toFile(), "vitality.json")
        val store = VitalityStore(f)
        val habits = habitsWithBreaker()
        assertEquals(0, store.habitPoints(reading, habits), "a good habit starts unscored")
        assertEquals(-BAD_HABIT_DAMAGE, store.habitPoints(takeaway, habits), "a habit that breaks the streak starts at the usual cost")
        store.setHabitPoints(reading, 6, habits)
        assertEquals(6, store.habitPoints(reading, habits))
        store.setHabitPoints(takeaway, -25, habits)
        assertEquals(-25, store.habitPoints(takeaway, habits))
        store.setHabitPoints(reading, -4, habits)
        assertEquals(-4, store.habitPoints(reading, habits), "a negative number makes a good habit a bad one")
        assertTrue(store.isBad(reading, habits))
        store.setHabitPoints(reading, 3, habits)
        assertEquals(3, store.habitPoints(reading, habits), "and a positive one makes it good again")
        assertTrue(!store.isBad(reading, habits))
        store.setHabitPoints(reading, 999, habits)
        assertEquals(MAX_HABIT_POINTS, store.habitPoints(reading, habits), "kept within the most")
        val again = VitalityStore(f)
        assertEquals(MAX_HABIT_POINTS, again.habitPoints(reading, habits), "kept for next time")
        assertEquals(-25, again.habitPoints(takeaway, habits))
    }

    @Test fun theUsualValueTakesTheChoiceBackAndZeroLeavesTheHabitUnscoredWithoutChangingItsKind() {
        val store = VitalityStore(null)
        val habits = habitsWithBreaker()
        store.setHabitPoints(takeaway, -9, habits)
        assertEquals(setOf(takeaway.id), store.habitMagnitudes.keys)
        store.setHabitPoints(takeaway, -BAD_HABIT_DAMAGE, habits)
        assertTrue(store.habitMagnitudes.isEmpty(), "back to the usual cost: nothing stored")
        store.setHabitPoints(takeaway, 0, habits)
        assertEquals(0, store.habitPoints(takeaway, habits), "0: not scored")
        assertTrue(store.isBad(takeaway, habits), "…and it is still a bad habit, so + from here makes it good")
        store.setHabitPoints(reading, 0, habits)
        assertTrue(store.habitMagnitudes[reading.id] == null, "a good habit at 0 is the usual: nothing stored")
    }

    @Test fun useTheDefaultPutsEveryHabitBack() {
        val store = VitalityStore(null)
        val habits = habitsWithBreaker()
        store.setHabitPoints(reading, 6, habits)
        store.setHabitPoints(takeaway, -3, habits)
        store.useDefault()
        assertEquals(0, store.habitPoints(reading, habits))
        assertEquals(-BAD_HABIT_DAMAGE, store.habitPoints(takeaway, habits))
        assertNull(store.chosen)
    }

    // ---- the record ----

    private fun record(habitPoints: Map<Long, Int>, badIds: Set<Long> = emptySet()): List<DayVitality> {
        val vitamins = VitaminStore(null).also { it.ensureStarted(today.minusDays(8)) }
        return vitalityRecord(sample, vitamins, CustomSupplementStore(null), badIds, vitamins.zincPlan(today), emptySet(), habitPoints = habitPoints)
    }

    @Test fun aGoodHabitLoggedOnADayEarnsItsPointsInTheRecordAndABadOneCostsItsOwn() {
        val readingDay = sample.habitsOn(today.minusDays(2))
        assertTrue(reading.id in readingDay, "the sample has reading logged two days ago")
        val name = "${reading.emoji} ${reading.name}"
        val withPoints = record(mapOf(reading.id to 7)).first { it.date == today.minusDays(2) }
        assertEquals(listOf(name), withPoints.goodHabits.filter { it == name })
        assertEquals(7, withPoints.habitPoints[name])
        val bad = record(mapOf(reading.id to -9)).first { it.date == today.minusDays(2) }
        assertTrue(name in bad.badHabits && name !in bad.goodHabits, "a negative number makes it bad: ${bad.badHabits}")
        assertEquals(-9, bad.habitPoints[name])
        val unscored = record(mapOf(reading.id to 0)).first { it.date == today.minusDays(2) }
        assertTrue(name !in unscored.badHabits && name !in unscored.goodHabits, "0 is not counted at all")
        val none = record(emptyMap()).first { it.date == today.minusDays(2) }
        assertTrue(name !in none.badHabits && name !in none.goodHabits, "with nothing given a good habit isn't counted")
        val usualBad = record(emptyMap(), badIds = setOf(reading.id)).first { it.date == today.minusDays(2) }
        assertTrue(name in usualBad.badHabits, "a habit chosen as bad with no points given costs the usual: ${usualBad.badHabits}")
        assertEquals(-BAD_HABIT_DAMAGE, usualBad.habitPoints[name])
    }

    @Test fun theCompanionCheersWhenTheScoreGoesUpDroopsWhenItGoesDownAndDoesNothingOtherwise() {
        assertEquals(ScoreMove.UP, scoreMove(50, 51))
        assertEquals(ScoreMove.DOWN, scoreMove(51, 50))
        assertEquals(ScoreMove.SAME, scoreMove(50, 50))
        assertEquals(ScoreMove.SAME, scoreMove(null, 80), "the first showing: nothing to compare with")
        assertEquals(ScoreMove.SAME, scoreMove(80, null))
    }

    // ---- the trend and the coach line ----

    private fun scored(back: Int, taken: Int, missed: Int) = dayVitality(today.minusDays(back.toLong()), today, doses(taken, missed), emptyList(), false)

    @Test fun theTrendIsHowMuchBetterOrWorseThisWeekScoredThanTheLastAndIsSilentWithoutEnoughDays() {
        val up = (13 downTo 0).map { back -> if (back < 7) scored(back, 9, 1) else scored(back, 5, 5) }
        assertEquals(40, weekTrend(up), "90 against 50")
        val down = (13 downTo 0).map { back -> if (back < 7) scored(back, 5, 5) else scored(back, 9, 1) }
        assertEquals(-40, weekTrend(down))
        assertEquals(0, weekTrend((13 downTo 0).map { scored(it, 5, 5) }))
        assertNull(weekTrend((6 downTo 0).map { scored(it, 9, 1) }), "no week before it: nothing to compare")
        assertNull(weekTrend((13 downTo 0).map { back -> if (back < 7) scored(back, 9, 1) else dayVitality(today.minusDays(back.toLong()), today, emptyList(), emptyList(), false) }), "a week with no record: nothing to compare")
    }

    @Test fun theCoachLineNamesTheBiggestDosesStillToTakeThenWhatHeldTheDayBack() {
        val pending = dayVitality(
            today, today, listOf(DoseOutcome("Creatine", DoseState.PLANNED), DoseOutcome("Zinc", DoseState.PLANNED), DoseOutcome("Amino acids", DoseState.PLANNED), DoseOutcome("D3", DoseState.TAKEN)),
            emptyList(), false, dosePoints = mapOf("Creatine" to 3, "Zinc" to 4, "Amino acids" to 2, "D3" to 5),
        )
        assertEquals("Next best: Zinc +4, Creatine +3 pts", coachLine(listOf(pending)))
        val allDoneBad = dayVitality(today, today, listOf(DoseOutcome("Zinc", DoseState.TAKEN)), listOf("🍕 Takeaway"), false, habitPoints = mapOf("🍕 Takeaway" to -20))
        assertEquals("Today's plan is done; a bad habit cost 20 points.", coachLine(listOf(allDoneBad)))
        val perfect = dayVitality(today, today, listOf(DoseOutcome("Zinc", DoseState.TAKEN)), emptyList(), false)
        assertEquals("Everything on today's plan is done — a blue day.", coachLine(listOf(perfect)))
        assertTrue((perfect.score ?: 0) >= BLUE_DAY_SCORE)
        val lowDone = dayVitality(today, today, listOf(DoseOutcome("Zinc", DoseState.TAKEN), DoseOutcome("Creatine", DoseState.NOT_TAKEN)), emptyList(), false)
        assertEquals("Everything on today's plan is done.", coachLine(listOf(lowDone)))
        assertNull(coachLine(listOf(dayVitality(today, today, emptyList(), emptyList(), false))), "nothing recorded today: nothing to say")
        assertNull(coachLine(emptyList()))
    }
}
