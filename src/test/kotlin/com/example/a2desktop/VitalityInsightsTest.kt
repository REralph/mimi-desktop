package com.example.a2desktop

import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.DEFAULT_DOSE_POINTS
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.FALLBACK_DOSE_POINTS
import com.example.a2desktop.logic.INSIGHT_MIN_DAYS
import com.example.a2desktop.logic.MAX_DOSE_POINTS
import com.example.a2desktop.logic.PartKind
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.VitalityRank
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.dosePointsOf
import com.example.a2desktop.logic.insightsOf
import com.example.a2desktop.logic.pointShares
import com.example.a2desktop.logic.recommendationsOf
import com.example.a2desktop.logic.supplementNote
import com.example.a2desktop.logic.tallyOf
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The points a dose is worth, the tally, the notes on each supplement and what the recorded days say (2026-11-27): how many points each dose has and what the user can change, that a missed dose earns nothing and a taken one
 * counts once, what the tally adds up, and — the part that must stay honest — that nothing is claimed without enough recorded days, nothing says one thing causes another, and nothing is said about what isn't recorded.
 */
class VitalityInsightsTest {
    private val today = LocalDate.of(2026, 11, 26)

    private fun outcomes(taken: List<String> = emptyList(), missed: List<String> = emptyList()) =
        taken.map { DoseOutcome(it, DoseState.TAKEN) } + missed.map { DoseOutcome(it, DoseState.NOT_TAKEN) }

    private fun day(back: Int, taken: List<String> = emptyList(), missed: List<String> = emptyList(), points: Map<String, Int> = emptyMap(), gym: Boolean = false, bad: List<String> = emptyList()): DayVitality {
        val names = taken + missed
        return dayVitality(today.minusDays(back.toLong()), today, outcomes(taken, missed), bad, gym, dosePoints = names.associateWith { dosePointsOf(it, points) })
    }

    // ---- how many points each dose is worth ----

    @Test fun everyBuiltInSupplementHasUsualPointsAndAnUnknownOneHasTheFallback() {
        Supplement.entries.forEach { assertNotNull(DEFAULT_DOSE_POINTS[it.short], "${it.short} has usual points") }
        assertEquals(5, dosePointsOf("Vitamin D3", emptyMap()))
        assertEquals(FALLBACK_DOSE_POINTS, dosePointsOf("Ashwagandha", emptyMap()), "something the user added has the fallback until they change it")
    }

    @Test fun theUsersOwnPointsWinAndStayBetweenNothingAndTheMaximum() {
        assertEquals(1, dosePointsOf("Zinc", mapOf("Zinc" to 1)))
        assertEquals(0, dosePointsOf("Zinc", mapOf("Zinc" to -4)), "never below nothing")
        assertEquals(MAX_DOSE_POINTS, dosePointsOf("Zinc", mapOf("Zinc" to 99)), "never above the maximum")
    }

    // ---- the points are only earned when the dose is taken, and count once ----

    @Test fun aDoseIsWorthItsPointsOfTheVitaminHalfAndOnlyWhenItWasTaken() {
        val bothTaken = day(1, taken = listOf("Zinc", "Amino acids"))
        val zincOnly = day(1, taken = listOf("Zinc"), missed = listOf("Amino acids"))
        val aminoOnly = day(1, taken = listOf("Amino acids"), missed = listOf("Zinc"))
        assertEquals(100, bothTaken.score)
        // Zinc is worth 4 and amino acids 2: 4 of the 6 points are 67%, 2 of the 6 are 33%.
        assertEquals(67, zincOnly.vitaminPercent)
        assertEquals(33, aminoOnly.vitaminPercent)
        assertTrue(zincOnly.score!! > aminoOnly.score!!, "the heavier dose earns more: ${zincOnly.score} vs ${aminoOnly.score}")
    }

    @Test fun missingAnEarningDoseEarnsNothingForIt() {
        val none = day(1, missed = listOf("Zinc", "Vitamin D3"))
        assertEquals(0, none.score)
        assertEquals(0, none.vitaminPercent)
    }

    @Test fun changingADosesPointsRecalculatesTheDayAndNothingIsCountedTwice() {
        val usual = day(1, taken = listOf("Zinc"), missed = listOf("Vitamin D3"))
        val raised = day(1, taken = listOf("Zinc"), missed = listOf("Vitamin D3"), points = mapOf("Zinc" to 10))
        assertTrue(raised.vitaminPercent > usual.vitaminPercent, "Zinc worth more: ${raised.vitaminPercent} vs ${usual.vitaminPercent}")
        // A day is worth at most 100 whatever the points are: all taken with every dose at the maximum is still 100, never more.
        val maxed = day(1, taken = listOf("Zinc", "Creatine", "Omega-3"), points = mapOf("Zinc" to 10, "Creatine" to 10, "Omega-3" to 10))
        assertEquals(100, maxed.score)
        assertEquals(100, maxed.pointShares().single { it.kind == PartKind.VITAMINS }.earned, "the vitamins part never earns more than its share")
        // Working it out again from the same record gives the same answer: a tick is a state, not an event that adds up.
        assertEquals(raised.score, day(1, taken = listOf("Zinc"), missed = listOf("Vitamin D3"), points = mapOf("Zinc" to 10)).score)
    }

    @Test fun aDoseWorthNothingNeverDividesByZero() {
        val allZero = day(1, taken = listOf("Zinc"), missed = listOf("Creatine"), points = mapOf("Zinc" to 0, "Creatine" to 0))
        assertEquals(50, allZero.vitaminPercent, "with every dose at 0 points they count the same, by number")
        assertNotNull(allZero.score)
    }

    // ---- the store keeps what the user changed ----

    @Test fun theStoreKeepsTheUsersPointsAndTheUsualValueTakesTheChoiceBack() {
        val dir = Files.createTempDirectory("a2-points").toFile()
        val f = File(dir, "vitality.json")
        val store = VitalityStore(f)
        assertTrue(store.points.isEmpty())
        store.setPoints("Zinc", 9)
        store.setPoints("Creatine", 99)
        assertEquals(9, store.points["Zinc"])
        assertEquals(MAX_DOSE_POINTS, store.points["Creatine"], "clamped")
        store.setPoints("Zinc", DEFAULT_DOSE_POINTS.getValue("Zinc"))
        assertNull(store.points["Zinc"], "back to the usual value: nothing stored")
        val again = VitalityStore(f)
        assertEquals(mapOf("Creatine" to MAX_DOSE_POINTS), again.points, "kept for next time")
        again.useUsualPoints()
        assertTrue(VitalityStore(f).points.isEmpty(), "'Use the usual' puts every dose back")
    }

    // ---- the tally ----

    @Test fun theTallyAddsUpTodayTheWeekAndTheBlueRun() {
        val days = (59 downTo 0).map { back -> day(back, taken = listOf("Zinc", "Creatine")) } // 60 perfect days
        val tally = tallyOf(days)
        assertEquals(100, tally.today)
        assertEquals(700, tally.weekPoints)
        assertEquals(7, tally.weekDays)
        assertEquals(6000, tally.totalPoints)
        assertEquals(60, tally.recordedDays)
        assertEquals(60, tally.blueRun)
        assertEquals(10, tally.bluesInLastTen)
        assertEquals(VitalityRank.of(180), tally.rank, "60 blue days are worth 3 each")
        assertTrue(tally.progress in 0f..1f)
    }

    @Test fun theTallyOfNothingRecordedHasNoTodayAndNoRunAndDoesNotCrash() {
        val empty = tallyOf(emptyList())
        assertNull(empty.today)
        assertEquals(0, empty.weekPoints)
        assertEquals(0, empty.blueRun)
        val noRecord = tallyOf((6 downTo 0).map { back -> dayVitality(today.minusDays(back.toLong()), today, emptyList(), emptyList(), false) })
        assertNull(noRecord.today, "a day with nothing recorded has no score")
        assertEquals(0, noRecord.recordedDays)
        assertTrue(noRecord.progress in 0f..1f)
    }

    @Test fun aBadDayBreaksTheBlueRun() {
        val days = (9 downTo 0).map { back -> if (back == 3) day(back, missed = listOf("Zinc", "Creatine")) else day(back, taken = listOf("Zinc", "Creatine")) }
        assertEquals(3, tallyOf(days).blueRun)
    }

    // ---- the notes on each supplement ----

    @Test fun everyBuiltInSupplementHasACompleteNote() {
        Supplement.entries.forEach { s ->
            val n = assertNotNull(supplementNote(s.short), "a note for ${s.short}")
            listOf(n.what, n.evidence, n.watch, n.timing, n.together, n.missing).forEach { assertTrue(it.isNotBlank(), "${s.short}: every line has something in it") }
        }
        assertNotNull(supplementNote("Wellman"))
        assertNotNull(supplementNote("Ashwagandha"))
        assertNull(supplementNote("A made-up thing"), "nothing is invented for a supplement the card has no note on")
    }

    @Test fun theNotesNeverClaimToCureOrDiagnose() {
        val banned = listOf("cure", "cures", "treat ", "treats", "diagnos", "prevents disease", "guarantee")
        Supplement.entries.mapNotNull { supplementNote(it.short) }.forEach { n ->
            val all = listOf(n.what, n.evidence, n.watch, n.timing, n.together, n.missing).joinToString(" ").lowercase()
            banned.forEach { assertFalse(it in all, "${n.key} says '$it'") }
        }
    }

    // ---- what the recorded days say ----

    private fun week(count: Int, take: (Int) -> Pair<List<String>, List<String>>, gym: (Int) -> Boolean = { false }): List<DayVitality> =
        (count - 1 downTo 0).map { back -> val (t, m) = take(back); day(back, taken = t, missed = m, gym = gym(back)) }

    @Test fun withTooFewRecordedDaysItSaysSoAndSuggestsNothing() {
        val few = week(INSIGHT_MIN_DAYS - 1, { listOf("Zinc") to listOf("Creatine") }) // a dose missed every day: there would be something to say with more days
        val said = insightsOf(few, gymKnown = true)
        assertEquals(1, said.size)
        assertTrue("Not enough days" in said.single(), said.single())
        assertTrue(recommendationsOf(few).isEmpty(), "no suggestions from a handful of days")
        assertTrue(insightsOf(emptyList(), gymKnown = false).single().startsWith("Not enough days recorded"))
    }

    @Test fun aSupplementMissedOnMostDaysIsNamedWithTheNumbersAndNothingMoreIsClaimed() {
        // The last week: zinc missed every day, creatine taken. The week before: both taken.
        val days = (13 downTo 0).map { back -> if (back < 7) day(back, taken = listOf("Creatine"), missed = listOf("Zinc")) else day(back, taken = listOf("Creatine", "Zinc")) }
        val said = insightsOf(days, gymKnown = false)
        assertTrue(said.any { it.startsWith("Zinc was missed on") && "of the last" in it }, said.toString())
        val rec = recommendationsOf(days)
        assertTrue(rec.isNotEmpty() && rec.size <= 3, "at most three suggestions: $rec")
        assertTrue(rec.first().startsWith("Zinc is the one missed most"), rec.first())
    }

    @Test fun theInsightsOnlyDescribeAndNeverSayOneThingCausesAnother() {
        val days = week(14, { listOf("Creatine") to listOf("Zinc") }, gym = { true })
        val all = (insightsOf(days, gymKnown = true) + recommendationsOf(days)).joinToString(" ").lowercase()
        listOf("because of", "caused by", "is causing", "due to your", "you have a deficiency", "you are deficient", "diagnos").forEach { assertFalse(it in all, "says '$it': $all") }
        assertTrue("doesn't say one causes the other" in all, "the gym pattern is flagged as only a pattern: $all")
    }

    @Test fun theGymAndHabitsAreOnlyMentionedWhenThePhoneDataIsUpToDate() {
        val days = week(14, { listOf("Creatine", "Zinc") to emptyList() }, gym = { false })
        assertTrue(insightsOf(days, gymKnown = true).any { it.startsWith("No gym recorded") })
        assertFalse(insightsOf(days, gymKnown = false).any { "gym" in it.lowercase() }, "a stale copy of the phone's data isn't judged")
        val habits = (13 downTo 0).map { back -> day(back, taken = listOf("Zinc"), bad = if (back < 5) listOf("🍕 Takeaway") else emptyList()) }
        val said = insightsOf(habits, gymKnown = true)
        assertTrue(said.any { "bad habits logged in the last 14 days" in it && "$BAD_HABIT_DAMAGE points" in it }, said.toString())
        assertFalse(insightsOf(habits, gymKnown = false).any { "bad habits" in it })
    }

    @Test fun itAlwaysSaysSleepFoodAndRunningAreNotRecordedAndNeverGuessesAboutThem() {
        val days = week(14, { listOf("Creatine", "Zinc") to emptyList() })
        val said = insightsOf(days, gymKnown = true)
        assertTrue(said.last().startsWith("Sleep, food and running aren't recorded"), said.last())
        said.dropLast(1).forEach { line -> listOf("sleep", "diet", "food", "running", "stress", "mood", "energy").forEach { assertFalse(it in line.lowercase(), "'$line' guesses about $it") } }
    }

    @Test fun aSteadyRoutineGetsNoSuggestionsToFix() {
        val days = week(30, { listOf("Creatine", "Zinc") to emptyList() })
        assertTrue(recommendationsOf(days).isEmpty(), "nothing is missed, so nothing is suggested: ${recommendationsOf(days)}")
    }

    @Test fun theWeekComparisonSaysBetterWorseOrTheSameFromTheRecordedScoresOnly() {
        val worse = (13 downTo 0).map { back -> if (back < 7) day(back, taken = listOf("Zinc"), missed = listOf("Creatine")) else day(back, taken = listOf("Zinc", "Creatine")) }
        assertTrue(insightsOf(worse, false).any { it.startsWith("The last week scored lower than the week before") })
        val better = (13 downTo 0).map { back -> if (back < 7) day(back, taken = listOf("Zinc", "Creatine")) else day(back, taken = listOf("Zinc"), missed = listOf("Creatine")) }
        assertTrue(insightsOf(better, false).any { it.startsWith("The last week scored better than the week before") })
        val same = (13 downTo 0).map { day(it, taken = listOf("Zinc", "Creatine")) }
        assertTrue(insightsOf(same, false).any { it.startsWith("The last week is about the same") })
    }
}
