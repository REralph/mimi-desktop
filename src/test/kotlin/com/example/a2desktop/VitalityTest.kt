package com.example.a2desktop

import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.BLUE_DAY_SCORE
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.CustomSupplement
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.GYM_POWER_UP
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.SquareTone
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.VitalityBand
import com.example.a2desktop.logic.blueDays
import com.example.a2desktop.logic.blueRun
import com.example.a2desktop.logic.companionSays
import com.example.a2desktop.logic.damage
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.defaultBadHabitIds
import com.example.a2desktop.logic.describeDay
import com.example.a2desktop.logic.mostSkipped
import com.example.a2desktop.logic.outcomesOf
import com.example.a2desktop.logic.powerUps
import com.example.a2desktop.logic.toneOf
import com.example.a2desktop.logic.vitaminEntries
import com.example.a2desktop.logic.vitalityScore
import com.example.a2desktop.model.Habit
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Vitality card's rules: how a day is scored, what the companion's mood is, the 60-day record, and which habits are bad. */
class VitalityTest {
    private val today = LocalDate.of(2026, 11, 25)
    private val yesterday = today.minusDays(1)

    private fun doses(taken: Int = 0, missed: Int = 0, planned: Int = 0, presumed: Int = 0): List<DoseOutcome> =
        List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) } +
            List(planned) { DoseOutcome("P$it", DoseState.PLANNED) } + List(presumed) { DoseOutcome("S$it", DoseState.PRESUMED) }

    private fun day(date: LocalDate = yesterday, taken: Int = 0, missed: Int = 0, planned: Int = 0, presumed: Int = 0, bad: List<String> = emptyList(), gym: Boolean = false) =
        dayVitality(date, today, doses(taken, missed, planned, presumed), bad, gym)

    private fun scored(score: Int, date: LocalDate = yesterday, gym: Boolean = false): DayVitality {
        // A day that scores exactly [score] with no habits: 100 doses, [score] of them taken.
        return dayVitality(date, today, doses(taken = score, missed = 100 - score), emptyList(), gym)
    }

    // ---- one day ----

    @Test fun aDayScoresTheShareOfItsDosesThatWereTaken() {
        assertEquals(80, day(taken = 8, missed = 2).score)
        assertEquals(100, day(taken = 10).score)
        assertEquals(0, day(missed = 10).score)
        assertEquals(67, day(taken = 2, missed = 1).score, "rounded to a whole percent")
    }

    @Test fun eachBadHabitTakesDamageOffAndAGymDayGivesPowerBack() {
        assertEquals(100 - BAD_HABIT_DAMAGE, day(taken = 10, bad = listOf("🍕 Takeaway")).score)
        assertEquals(100 - 3 * BAD_HABIT_DAMAGE, day(taken = 10, bad = listOf("a", "b", "c")).score)
        assertEquals(80 + GYM_POWER_UP, day(taken = 8, missed = 2, gym = true).score)
        assertEquals(100 - BAD_HABIT_DAMAGE + GYM_POWER_UP, day(taken = 10, bad = listOf("x"), gym = true).score, "the gym wins some of it back")
    }

    @Test fun aScoreNeverGoesOutsideZeroToOneHundred() {
        assertEquals(100, day(taken = 10, gym = true).score, "a full day plus the gym is still 100")
        assertEquals(0, day(taken = 1, missed = 9, bad = listOf("a", "b", "c", "d")).score, "and a bad one stops at 0")
    }

    @Test fun dosesOnlyPresumedTakenBeforeTickingBeganGiveNoRecordAndNoScore() {
        val d = day(presumed = 6)
        assertFalse(d.hasRecord)
        assertNull(d.score)
        assertEquals(SquareTone.NONE, toneOf(d.score))
        assertNull(day().score, "and a day with nothing on the plan has none either")
    }

    @Test fun todayIsScoredByWhatCanStillBeTakenSoItDoesNotStartTheDayAtZero() {
        val d = day(date = today, taken = 2, planned = 8)
        assertTrue(d.hasRecord)
        assertEquals(100, d.score, "nothing has been missed yet")
        assertEquals(0.2f, d.progress, 0.001f, "the ring shows what has really been taken")
        assertEquals(8, d.pending.size)
        assertEquals(80, day(date = today, taken = 2, missed = 2, planned = 6).score, "a dose whose slot has gone by and was missed counts against today at once")
    }

    @Test fun aPlannedDoseOnAPastDayIsNotStillToCome() {
        val d = day(date = yesterday, taken = 3, planned = 2)
        assertTrue(d.pending.isEmpty())
        assertEquals(3, d.due)
    }

    @Test fun aDayToComeHasNoRecordAndNoDamage() {
        val d = dayVitality(today.plusDays(2), today, doses(planned = 5), listOf("🍕"), gym = true)
        assertFalse(d.hasRecord)
        assertNull(d.score)
        assertTrue(d.badHabits.isEmpty() && !d.gym)
    }

    // ---- the mood ----

    @Test fun theBandsChangeAtTheirEdges() {
        assertEquals(VitalityBand.RADIANT, VitalityBand.of(100))
        assertEquals(VitalityBand.RADIANT, VitalityBand.of(90))
        assertEquals(VitalityBand.STRONG, VitalityBand.of(89))
        assertEquals(VitalityBand.STRONG, VitalityBand.of(75))
        assertEquals(VitalityBand.STEADY, VitalityBand.of(74))
        assertEquals(VitalityBand.STEADY, VitalityBand.of(55))
        assertEquals(VitalityBand.RUN_DOWN, VitalityBand.of(54))
        assertEquals(VitalityBand.RUN_DOWN, VitalityBand.of(35))
        assertEquals(VitalityBand.DRAINED, VitalityBand.of(34))
        assertEquals(VitalityBand.DRAINED, VitalityBand.of(15))
        assertEquals(VitalityBand.OUT_COLD, VitalityBand.of(14))
        assertEquals(VitalityBand.OUT_COLD, VitalityBand.of(0))
        assertEquals(VitalityBand.entries.size, VitalityBand.entries.map { it.emoji }.toSet().size, "each mood has its own face")
    }

    @Test fun theSquaresChangeShadeAtTheirEdges() {
        assertEquals(SquareTone.BLUE, toneOf(BLUE_DAY_SCORE))
        assertEquals(SquareTone.SOFT, toneOf(BLUE_DAY_SCORE - 1))
        assertEquals(SquareTone.SOFT, toneOf(70))
        assertEquals(SquareTone.VIOLET, toneOf(69))
        assertEquals(SquareTone.VIOLET, toneOf(40))
        assertEquals(SquareTone.RED, toneOf(39))
        assertEquals(SquareTone.RED, toneOf(0))
        assertEquals(SquareTone.NONE, toneOf(null))
    }

    @Test fun theCompanionsScoreIsTheAverageOfTheLastSevenDaysThatHaveOne() {
        val days = (0 until 10).map { scored(if (it < 3) 0 else 80, date = today.minusDays(9L - it)) }
        assertEquals(80, vitalityScore(days), "the three old zeros are outside the last seven")
        val withGap = days.takeLast(5) + listOf(day(presumed = 3, date = yesterday), scored(60, date = today))
        assertEquals(77, vitalityScore(withGap), "five 80s and a 60 average to 77: the day without a record is skipped, not counted as 0")
        assertNull(vitalityScore(listOf(day(presumed = 3))), "no record at all: the companion is asleep")
        assertNull(vitalityScore(emptyList()))
    }

    @Test fun theCompanionSaysSomethingForEveryMoodAndMentionsTheGymAndTheBadHabits() {
        assertTrue(companionSays(null, false, 0, null).startsWith("Zzz"), "asleep it asks for the first tick")
        val lines = VitalityBand.entries.map { companionSays(it, false, 0, "Zinc") }
        assertEquals(VitalityBand.entries.size, lines.toSet().size, "a different line for each mood")
        assertTrue(companionSays(VitalityBand.RUN_DOWN, false, 0, "Zinc").contains("Zinc"), "running low it names the dose that keeps being missed")
        assertTrue(!companionSays(VitalityBand.RUN_DOWN, false, 0, null).contains("null"))
        assertTrue(companionSays(VitalityBand.STRONG, true, 0, null).contains("gym"), "a gym day is mentioned")
        assertTrue(companionSays(VitalityBand.STRONG, false, 2, null).contains("bad habits"), "so are bad habits")
        assertEquals(companionSays(VitalityBand.STRONG, true, 2, null), companionSays(VitalityBand.STRONG, true, 0, null), "the gym line wins over the damage line")
    }

    // ---- the 60-day record ----

    @Test fun blueDaysAndTheRunOfThemAreCounted() {
        val days = listOf(95, 50, 92, 100, 91).mapIndexed { i, s -> scored(s, date = today.minusDays(4L - i)) }
        assertEquals(4, blueDays(days))
        assertEquals(3, blueRun(days), "the three most recent in a row")
        assertEquals(0, blueRun(days.dropLast(1) + scored(60, date = today)), "a day below blue ends the run")
        assertEquals(0, blueDays(emptyList()))
    }

    @Test fun powerUpsAndDamageAreCountedOverTheLastWeekOnly() {
        val days = (0 until 12).map { i -> day(date = today.minusDays(11L - i), taken = 10, gym = i % 2 == 0, bad = if (i == 0 || i == 11) listOf("🍕") else emptyList()) }
        assertEquals(3, powerUps(days), "gym on every other day: i = 6, 8, 10 fall in the last seven (5..11)")
        assertEquals(1, damage(days), "the bad habit on the first day is old news")
    }

    @Test fun theMostSkippedCountsEachMissedDoseMostFirstThenByName() {
        val days = listOf(
            dayVitality(yesterday, today, listOf(DoseOutcome("Zinc", DoseState.NOT_TAKEN), DoseOutcome("Omega-3", DoseState.NOT_TAKEN), DoseOutcome("K2", DoseState.TAKEN)), emptyList(), false),
            dayVitality(yesterday.minusDays(1), today, listOf(DoseOutcome("Zinc", DoseState.NOT_TAKEN), DoseOutcome("Beef organs", DoseState.NOT_TAKEN)), emptyList(), false),
            dayVitality(yesterday.minusDays(2), today, listOf(DoseOutcome("Zinc", DoseState.NOT_TAKEN), DoseOutcome("Omega-3", DoseState.NOT_TAKEN), DoseOutcome("Beef organs", DoseState.NOT_TAKEN)), emptyList(), false),
        )
        assertEquals(listOf("Zinc" to 3, "Beef organs" to 2, "Omega-3" to 2), mostSkipped(days))
        assertEquals(listOf("Zinc" to 3), mostSkipped(days, limit = 1))
        assertEquals(emptyList(), mostSkipped(listOf(day(taken = 5))))
    }

    @Test fun theRecordHasSixtyDaysAndTheCardsRulesHoldForThem() {
        assertEquals(60, VITALITY_DAYS)
        assertEquals(90, BLUE_DAY_SCORE)
    }

    // ---- what is a bad habit ----

    private fun habit(id: Long, name: String, streak: Boolean = false, breaks: Long? = null) = Habit(id, "•", name, 0xFFFFFFFF.toInt(), isStreak = streak, breaksStreakOfHabitId = breaks)

    @Test fun byDefaultTheBadHabitsAreTheOnesThatBreakTheStreak() {
        val habits = listOf(habit(1, "Streak", streak = true), habit(2, "Gym"), habit(3, "Takeaway", breaks = 1), habit(4, "Late night", breaks = 1))
        assertEquals(setOf(3L, 4L), defaultBadHabitIds(habits))
        assertEquals(emptySet(), defaultBadHabitIds(habits.take(2)))
    }

    @Test fun theStoreStartsWithTheDefaultAndOnceChosenTheUsersListIsTheList() {
        val habits = listOf(habit(1, "Streak", streak = true), habit(2, "Gym"), habit(3, "Takeaway", breaks = 1), habit(4, "Late night"))
        val store = VitalityStore(null)
        assertEquals(setOf(3L), store.badIds(habits))
        store.setBad(habits[3], true, habits)
        assertEquals(setOf(3L, 4L), store.badIds(habits), "Late night added to the default")
        store.setBad(habits[2], false, habits)
        assertEquals(setOf(4L), store.badIds(habits), "and Takeaway taken off — their list now")
        assertTrue(store.isBad(habits[3], habits) && !store.isBad(habits[2], habits))
        store.useDefault()
        assertEquals(setOf(3L), store.badIds(habits), "back to the default")
    }

    @Test fun theStreakHabitItselfIsNeverBadAndAnUnknownIdIsIgnored() {
        val habits = listOf(habit(1, "Streak", streak = true), habit(2, "Gym"))
        val store = VitalityStore(null)
        store.setBad(habits[0], true, habits)
        store.setBad(habits[1], true, habits)
        assertEquals(setOf(2L), store.badIds(habits))
        assertEquals(emptySet(), store.badIds(listOf(habits[0])), "a saved id with no such habit now is ignored")
    }

    @Test fun theChoiceIsKeptForNextTime() {
        val f = Files.createTempDirectory("a2-vitality").resolve("vitality.json").toFile()
        val habits = listOf(habit(1, "Streak", streak = true), habit(2, "Gym"), habit(3, "Takeaway", breaks = 1))
        assertFalse(f.exists())
        val first = VitalityStore(f)
        assertEquals(setOf(3L), first.badIds(habits))
        assertFalse(f.exists(), "nothing is written until the user chooses")
        first.setBad(habits[1], true, habits)
        assertEquals(setOf(2L, 3L), VitalityStore(f).badIds(habits))
        VitalityStore(f).useDefault()
        assertEquals(setOf(3L), VitalityStore(f).badIds(habits), "the way back to the default is kept too")
        f.writeText("not json at all")
        assertEquals(setOf(3L), VitalityStore(f).badIds(habits), "an unreadable file just means the default")
    }

    @Test fun theCardCanBeFoldedDownAndItStaysFoldedNextTime() {
        val f = Files.createTempDirectory("a2-vitality-fold").resolve("vitality.json").toFile()
        val habits = listOf(habit(1, "Streak", streak = true), habit(2, "Gym"), habit(3, "Takeaway", breaks = 1))
        val store = VitalityStore(f)
        assertFalse(store.collapsed, "open to start with")
        store.toggleCollapsed()
        assertTrue(VitalityStore(f).collapsed, "folded, and it stays so")
        VitalityStore(f).setBad(habits[1], true, habits)
        assertTrue(VitalityStore(f).collapsed, "choosing the bad habits doesn't unfold it")
        assertEquals(setOf(2L, 3L), VitalityStore(f).badIds(habits), "and folding it didn't lose the choice")
        val again = VitalityStore(f)
        again.toggleCollapsed()
        assertFalse(VitalityStore(f).collapsed, "unfolded again")
        assertEquals(setOf(2L, 3L), VitalityStore(f).badIds(habits))
    }

    // ---- from the real plan ----

    @Test fun theDosesOfADayComeFromTheBuiltInPlanAndWhatWasAdded() {
        val vitamins = VitaminStore(null)
        val entries = vitaminEntries(yesterday, today, vitamins.settings, false, vitamins.zincPlan(today), emptyMap(), null)
        val added = CustomSupplement("c1", "Clove water", emptyList(), listOf(Slot.MORNING), yesterday.minusDays(3), "CLOVE_WATER")
        val out = outcomesOf(entries, listOf(CustomDose(added, 0) to DoseState.TAKEN, CustomDose(added.copy(id = "c2", name = "Later one"), 0) to DoseState.NONE))
        assertTrue(out.any { it.name == "Morning shot" }, "a built-in tablet, by its short name (the creatine is the Morning shot since 2026-11-29): ${out.map { it.name }}")
        assertTrue(DoseOutcome("Clove water", DoseState.TAKEN) in out, "what was added, by the name on the card")
        assertTrue(out.none { it.name == "Later one" }, "one not on the plan that day is left out")
        assertTrue(out.none { it.state == DoseState.NONE })
    }

    // ---- what the card says about a day ----

    @Test fun aDayIsDescribedLineByLine() {
        val full = dayVitality(yesterday, today, doses(taken = 8, missed = 2).mapIndexed { i, d -> if (d.state == DoseState.NOT_TAKEN) DoseOutcome(if (i == 8) "Zinc" else "Omega-3", d.state) else d }, listOf("🍕 Takeaway"), gym = true)
        assertEquals(
            listOf("Tue 24 Nov · 75 points", "💊 8 of 10 taken · +80 of 100", "Missed: Zinc, Omega-3", "Bad habits: 🍕 Takeaway (−$BAD_HABIT_DAMAGE each)", "⚡ Power-up: gym (+$GYM_POWER_UP)"),
            describeDay(full, today),
        )
        assertEquals(listOf("Wed 25 Nov · today · 20 points so far · 80 still to earn", "💊 2 of 10 taken so far · 8 to go · +20 of 100"), describeDay(day(date = today, taken = 2, planned = 8), today), "today says what has been banked so far, and what can still be earned")
        assertEquals(listOf("Mon 2 Nov", "No record for this day."), describeDay(day(date = LocalDate.of(2026, 11, 2), presumed = 4), today))
        assertEquals(listOf("Fri 27 Nov", "Still to come."), describeDay(dayVitality(today.plusDays(2), today, doses(planned = 3), emptyList(), false), today))
        assertEquals(listOf("Tue 24 Nov · 100 points", "💊 5 of 5 taken · +100 of 100"), describeDay(day(taken = 5), today), "nothing missed, no habits: just the two lines")
    }

    @Test fun aDayWithAllItsDosesTakenAndNothingBadIsABlueDay() {
        assertTrue(day(taken = 9).isBlue)
        assertTrue(day(taken = 9, missed = 1).isBlue, "90% is the edge")
        assertFalse(day(taken = 8, missed = 2).isBlue)
        assertFalse(day(taken = 10, bad = listOf("x", "y")).isBlue, "bad habits can spoil a perfect vitamin day")
        assertTrue(day(taken = 8, missed = 2, gym = true).isBlue, "and the gym can rescue one")
    }
}
