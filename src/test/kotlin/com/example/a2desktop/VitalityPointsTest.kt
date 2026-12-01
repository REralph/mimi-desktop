package com.example.a2desktop

import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.CHORE_WEIGHT
import com.example.a2desktop.logic.ChoreOutcome
import com.example.a2desktop.logic.ChoreState
import com.example.a2desktop.logic.ChoreTick
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.FREE_MISSES
import com.example.a2desktop.logic.FREE_MISS_DAYS
import com.example.a2desktop.logic.GYM_POWER_UP
import com.example.a2desktop.logic.LATE_CHORE_CREDIT
import com.example.a2desktop.logic.PartKind
import com.example.a2desktop.logic.SKIN_KEY
import com.example.a2desktop.logic.SKIN_WEIGHT
import com.example.a2desktop.logic.SquareTone
import com.example.a2desktop.logic.VITAMIN_WEIGHT
import com.example.a2desktop.logic.VitalityRank
import com.example.a2desktop.logic.choreOutcomeOf
import com.example.a2desktop.logic.choreOutcomes
import com.example.a2desktop.logic.choreShares
import com.example.a2desktop.logic.choreSharesSoFar
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.describeDay
import com.example.a2desktop.logic.pointShares
import com.example.a2desktop.logic.pointSharesSoFar
import com.example.a2desktop.logic.rankPoints
import com.example.a2desktop.logic.shareOut
import com.example.a2desktop.logic.toneCounts
import com.example.a2desktop.logic.tonePoints
import com.example.a2desktop.logic.withAllowance
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The points behind the Vitality card: how a day's 100 points are shared out between the vitamins, the skin care and the recurring things, what the allowance forgives, what each
 * colour of square is worth and how the rank follows.
 */
class VitalityPointsTest {
    private val today = LocalDate.of(2026, 11, 25)
    private val yesterday = today.minusDays(1)

    private fun doses(taken: Int = 0, missed: Int = 0, names: List<String> = emptyList()): List<DoseOutcome> =
        List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } +
            List(missed) { DoseOutcome(names.getOrNull(it) ?: "M$it", DoseState.NOT_TAKEN) }

    private fun day(
        date: LocalDate = yesterday,
        taken: Int = 0,
        missed: Int = 0,
        missedNames: List<String> = emptyList(),
        skin: DoseState? = null,
        chores: List<ChoreOutcome> = emptyList(),
        bad: List<String> = emptyList(),
        gym: Boolean = false,
    ) = dayVitality(date, today, doses(taken, missed, missedNames), bad, gym, skin, chores)

    // ---- how the 100 points are shared out ----

    @Test fun aDayWithOnlyVitaminsGivesThemAllHundredPoints() {
        val d = day(taken = 4)
        assertEquals(listOf(PartKind.VITAMINS), d.pointShares().map { it.kind })
        assertEquals(100, d.pointShares().single().possible)
        assertEquals(100, d.score)
        assertEquals(50, day(taken = 1, missed = 1).score, "half the vitamins: half the day")
    }

    @Test fun theWeightsShareTheHundredBetweenWhatWasOnTheDay() {
        val d = day(taken = 2, skin = DoseState.TAKEN, chores = listOf(ChoreOutcome("Haircut", ChoreState.ON_TIME)))
        val shares = d.pointShares().associateBy { it.kind }
        assertEquals(VITAMIN_WEIGHT, shares.getValue(PartKind.VITAMINS).possible, "vitamins 50")
        assertEquals(SKIN_WEIGHT, shares.getValue(PartKind.SKIN).possible, "skin care 30")
        assertEquals(CHORE_WEIGHT, shares.getValue(PartKind.CHORES).possible, "recurring things 20")
        assertEquals(100, shares.values.sumOf { it.possible })
        assertEquals(100, d.score)
    }

    @Test fun aPartThatWasNotOnTheDayGivesItsShareToTheRest() {
        // Vitamins and skin care only: 50 : 30 shared out of 100 whole.
        val d = day(taken = 2, skin = DoseState.TAKEN)
        val shares = d.pointShares()
        assertEquals(100, shares.sumOf { it.possible }, "the day is still worth 100")
        assertTrue(shares.first { it.kind == PartKind.VITAMINS }.possible in 62..63)
        assertEquals(100, d.score)
    }

    @Test fun missingTheSkinCareCostsItsShareOfTheDay() {
        val d = day(taken = 2, skin = DoseState.NOT_TAKEN)
        assertEquals(63, d.score, "the vitamins' share (62.5 of 100) is all that was earned")
        assertEquals(0, d.pointShares().first { it.kind == PartKind.SKIN }.earned)
    }

    @Test fun aRecurringThingDoneOnTimeEarnsAllItsPointsLateHalfAndMissedNone() {
        fun scoreWith(state: ChoreState, late: Int = 0) = day(chores = listOf(ChoreOutcome("Water change", state, late))).score
        assertEquals(100, scoreWith(ChoreState.ON_TIME))
        assertEquals((100 * LATE_CHORE_CREDIT).toInt(), scoreWith(ChoreState.LATE, 2))
        assertEquals(0, scoreWith(ChoreState.MISSED))
    }

    @Test fun theRecurringThingsOfADayShareTheirTwentyBetweenThem() {
        val d = day(taken = 1, chores = listOf(ChoreOutcome("Bed sheets", ChoreState.ON_TIME), ChoreOutcome("Haircut", ChoreState.MISSED)))
        val each = d.choreShares()
        assertEquals(2, each.size)
        assertEquals(each[0].second, each[0].first, "the one on time earned all of its share")
        assertEquals(0, each[1].first, "the missed one nothing")
        assertEquals(d.pointShares().first { it.kind == PartKind.CHORES }.possible, each.sumOf { it.second })
    }

    @Test fun aSkinCareEveningStillToDoTonightCountsAsDoneUntilTheDayEnds() {
        assertEquals(100, day(date = today, skin = DoseState.PLANNED).score)
        assertNull(day(date = today.plusDays(1), skin = DoseState.PLANNED).skin, "and a night still to come isn't on the record at all")
    }

    @Test fun aDayWithOnlyASkinCareTickHasARecordAndOneWithNothingHasNone() {
        assertTrue(day(skin = DoseState.TAKEN).hasRecord)
        assertTrue(day(chores = listOf(ChoreOutcome("Haircut", ChoreState.ON_TIME))).hasRecord)
        assertFalse(day().hasRecord)
    }

    @Test fun theGymAndTheBadHabitsStillMoveTheScoreFromTheEarnedPoints() {
        val d = day(taken = 1, missed = 1, skin = DoseState.TAKEN, bad = listOf("🍕"), gym = true)
        val earned = d.pointShares().sumOf { it.earned }
        assertEquals(earned - BAD_HABIT_DAMAGE + GYM_POWER_UP, d.score)
    }

    @Test fun theLinesAddUpToTheWholePointsWhateverTheRounding() {
        for (vit in 0..6) for (miss in 0..6) for (skin in listOf(null, DoseState.TAKEN, DoseState.NOT_TAKEN)) for (chores in listOf(emptyList(), listOf(ChoreOutcome("A", ChoreState.LATE, 1)), listOf(ChoreOutcome("A", ChoreState.ON_TIME), ChoreOutcome("B", ChoreState.MISSED), ChoreOutcome("C", ChoreState.LATE, 3)))) {
            val d = day(taken = vit, missed = miss, skin = skin, chores = chores)
            val shares = d.pointSharesSoFar() // the lines the card shows (the score is worked out the same way: no part that earned nothing is handed a stray point by the rounding)
            if (shares.isEmpty()) continue
            assertEquals(100, shares.sumOf { it.possible }, "the day is worth 100 ($vit/$miss/$skin/$chores)")
            assertTrue(shares.all { it.earned in 0..it.possible }, "no part earns more than it is worth: $shares")
            assertEquals(shares.sumOf { it.earned }, d.earnedPointsForTest(), "the score is the lines added")
            if (chores.isNotEmpty()) {
                val parts = d.choreSharesSoFar()
                assertEquals(chores.size, parts.size)
                assertTrue(parts.all { it.first in 0..it.second }, "no recurring thing earns more than it is worth: $parts")
                assertEquals(shares.first { it.kind == PartKind.CHORES }.earned, parts.sumOf { it.first }, "the recurring things' lines add up to their part ($vit/$miss/$skin/$chores)")
                assertEquals(shares.first { it.kind == PartKind.CHORES }.possible, parts.sumOf { it.second })
            }
        }
    }

    private fun DayVitality.earnedPointsForTest(): Int = score!!.let { it } // no bad habits or gym in these days: the score is the earned points

    @Test fun shareOutGivesTheLeftoverToTheBiggestFractionsAndAlwaysAddsUp() {
        assertEquals(listOf(63, 37), shareOut(listOf(62.5, 37.5), 100))
        assertEquals(listOf(34, 33, 33), shareOut(listOf(33.34, 33.33, 33.33), 100))
        assertEquals(listOf(0, 0), shareOut(listOf(0.0, 0.0), 0))
        assertEquals(listOf(14, 0), shareOut(listOf(15.0, 0.0), 14), "when rounding down overshoots, a point is given back")
        assertEquals(listOf(71, 15), shareOut(listOf(71.43, 14.29), 86, caps = listOf(71, 29)), "a part never goes past its cap")
    }

    // ---- the allowance ----

    private fun missing(back: Int, name: String = "Zinc") =
        dayVitality(today.minusDays(back.toLong()), today, listOf(DoseOutcome(name, DoseState.NOT_TAKEN), DoseOutcome("D3", DoseState.TAKEN)), emptyList(), false)

    @Test fun eachThingMayBeMissedTwiceWithinTwoMonthsWithoutCostingAnything() {
        val days = withAllowance(listOf(missing(10), missing(8), missing(6)))
        assertEquals(mapOf("Zinc" to 1), days[0].excused)
        assertEquals(mapOf("Zinc" to 2), days[1].excused)
        assertTrue(days[2].excused.isEmpty(), "the third is not forgiven: ${days[2].excused}")
        assertEquals(100, days[0].score, "a forgiven miss costs nothing")
        assertEquals(100, days[1].score)
        assertEquals(50, days[2].score, "the third costs its share")
        assertEquals(FREE_MISSES, 2)
    }

    @Test fun theAllowanceIsPerThingNotShared() {
        val days = withAllowance(listOf(missing(5, "Zinc"), missing(4, "K2"), missing(3, "Zinc"), missing(2, "K2")))
        assertTrue(days.all { it.excused.isNotEmpty() }, "two of each: all four are forgiven")
        assertEquals(listOf(1, 1, 2, 2), days.map { it.excused.values.single() })
    }

    @Test fun anAllowanceUsedMoreThanTwoMonthsAgoIsGivenBack() {
        val old1 = missing(FREE_MISS_DAYS + 20 - 1)
        val old2 = missing(FREE_MISS_DAYS + 20 - 2)
        val recent = missing(1)
        val days = withAllowance(listOf(old1, old2, recent))
        assertEquals(mapOf("Zinc" to 1), days[2].excused, "the two old ones have rolled out of the window: this is the first free miss again")
        val tight = withAllowance(listOf(missing(30), missing(20), missing(10)))
        assertTrue(tight[2].excused.isEmpty(), "within the 60 days the third is not forgiven")
    }

    @Test fun theSkinCareAndTheRecurringThingsHaveTheAllowanceToo() {
        val skinMiss = { back: Int -> dayVitality(today.minusDays(back.toLong()), today, emptyList(), emptyList(), false, DoseState.NOT_TAKEN) }
        val s = withAllowance(listOf(skinMiss(9), skinMiss(7), skinMiss(5)))
        assertEquals(mapOf(SKIN_KEY to 1), s[0].excused)
        assertEquals(100, s[0].score, "a forgiven skin care miss costs nothing")
        assertEquals(0, s[2].score, "the third one does")
        val choreMiss = { back: Int -> dayVitality(today.minusDays(back.toLong()), today, emptyList(), emptyList(), false, null, listOf(ChoreOutcome("Water change", ChoreState.MISSED))) }
        val c = withAllowance(listOf(choreMiss(9), choreMiss(5), choreMiss(2)))
        assertEquals(mapOf("Water change" to 1), c[0].excused)
        assertTrue(c[2].excused.isEmpty())
    }

    @Test fun aDayThatIsDescribedSaysWhatWasForgiven() {
        val d = withAllowance(listOf(missing(3))).single()
        val lines = describeDay(d, today)
        assertTrue(lines.any { it == "Excused: Zinc (free miss 1 of $FREE_MISSES)" }, lines.toString())
        assertFalse(lines.any { it.startsWith("Missed") }, "and it is not listed as missed: $lines")
    }

    // ---- the day's lines ----

    @Test fun theDayLinesShowEachPartWithItsPoints() {
        val d = day(taken = 3, skin = DoseState.NOT_TAKEN, chores = listOf(ChoreOutcome("Haircut", ChoreState.LATE, 2)))
        val lines = describeDay(d, today)
        assertTrue(lines.any { it.startsWith("💊 3 of 3 taken") && "of 50" in it }, lines.toString())
        assertTrue(lines.contains("🧴 Skin care not done · +0 of 30"), lines.toString())
        assertTrue(lines.any { it.startsWith("🔁 Haircut done 2 days late") }, lines.toString())
        assertTrue(lines.contains("Missed: Skin care"), lines.toString())
    }

    // ---- the recurring things from the tick log ----

    private val recurring = setOf("haircut", "water change")

    @Test fun aTickOnOrBeforeTheDueDayIsOnTimeAndAfterItIsLateByThatManyDays() {
        assertEquals(ChoreState.ON_TIME, choreOutcomeOf(ChoreTick("Haircut", today, today)).state)
        assertEquals(ChoreState.ON_TIME, choreOutcomeOf(ChoreTick("Haircut", today, today.minusDays(3))).state, "early is on time")
        assertEquals(ChoreState.ON_TIME, choreOutcomeOf(ChoreTick("Haircut", null, today)).state, "no due day known: on time")
        val late = choreOutcomeOf(ChoreTick("Haircut", today.minusDays(4), today))
        assertEquals(ChoreState.LATE, late.state)
        assertEquals(4, late.daysLate)
    }

    @Test fun theRecurringThingsOfEachDayComeFromTheTicksAndFromWhatWentOverdue() {
        val from = today.minusDays(59)
        val byDay = choreOutcomes(
            ticks = listOf(ChoreTick("Haircut", today.minusDays(10), today.minusDays(10)), ChoreTick("Water Change", today.minusDays(20), today.minusDays(18)), ChoreTick("Dentist", today, today)),
            overdue = listOf("Bed sheets" to today.minusDays(5), "Haircut" to today.minusDays(3)),
            recurring = recurring + "bed sheets",
            from = from, today = today,
        )
        assertEquals(listOf(ChoreState.ON_TIME), byDay.getValue(today.minusDays(10)).map { it.state })
        assertEquals(listOf(ChoreState.LATE), byDay.getValue(today.minusDays(18)).map { it.state })
        assertEquals(2, byDay.getValue(today.minusDays(18)).single().daysLate)
        assertEquals(listOf(ChoreState.MISSED), byDay.getValue(today.minusDays(4)).map { it.state }, "overdue from the day after its due day (bed sheets due 5 days ago)")
        assertEquals(listOf(ChoreState.MISSED), byDay.getValue(today.minusDays(2)).map { it.state })
        assertFalse(byDay.values.flatten().any { it.name == "Dentist" }, "a one-off (not in the recurring set) doesn't count")
    }

    @Test fun somethingThatWentOverdueBeforeTheRecordBeganIsNotChargedToADayInIt() {
        val byDay = choreOutcomes(emptyList(), listOf("Haircut" to today.minusDays(100)), recurring, today.minusDays(59), today)
        assertTrue(byDay.isEmpty())
    }

    // ---- the store's tick history ----

    @Test fun theStoreKeepsEveryTickWithTheDayItWasJudgedAgainstAndUndoTakesItBack() {
        val store = CalendarEmojiStore(null)
        store.complete("Haircut", today, today.minusDays(40), judgedDue = today.minusDays(40))
        store.complete("Haircut", today, today, judgedDue = today.minusDays(2)) // the next occurrence, same phone date: replaces the mark, history keeps both
        val log = store.choreLog().filter { it.title == "Haircut" }
        assertEquals(2, log.size, "both ticks are in the log: $log")
        assertEquals(today.minusDays(2).toEpochDay(), log.last().dueEpochDay)
        store.undo("Haircut", today)
        assertEquals(1, store.choreLog().count { it.title == "Haircut" }, "Undo takes the latest tick out of the log")
    }

    @Test fun ticksMadeBeforeTheHistoryWasKeptStillCountAsOnTime() {
        val file = java.nio.file.Files.createTempDirectory("a2-hist").resolve("calendar-emojis.json").toFile()
        file.writeText("""{"done":[{"title":"Haircut","dueEpochDay":${today.toEpochDay()},"doneEpochDay":${today.minusDays(5).toEpochDay()}}]}""")
        val log = CalendarEmojiStore(file).choreLog()
        assertEquals(1, log.size)
        assertNull(log.single().dueEpochDay, "no judged day was kept: on time")
    }

    @Test fun theHistoryIsSavedAndFollowsARename() {
        val file = java.nio.file.Files.createTempDirectory("a2-hist2").resolve("calendar-emojis.json").toFile()
        val store = CalendarEmojiStore(file)
        store.complete("Haircut", today, today, judgedDue = today)
        store.renameDone("Haircut", "Barber", today)
        assertEquals(listOf("Barber"), CalendarEmojiStore(file).choreLog().map { it.title }, "saved, with the new name")
    }

    // ---- the rank ----

    @Test fun eachColourOfSquareIsWorthPointsBlueMostAndRedLeast() {
        assertEquals(3, tonePoints(SquareTone.BLUE))
        assertEquals(1, tonePoints(SquareTone.SOFT))
        assertEquals(-1, tonePoints(SquareTone.VIOLET))
        assertEquals(-3, tonePoints(SquareTone.RED))
        assertEquals(0, tonePoints(SquareTone.NONE))
    }

    private fun scored(score: Int, back: Int) = dayVitality(today.minusDays(back.toLong()), today, doses(taken = score, missed = 100 - score), emptyList(), false)

    @Test fun theRankPointsAddUpEverySquaresColour() {
        val days = listOf(scored(95, 5), scored(95, 4), scored(75, 3), scored(50, 2), scored(10, 1)) // blue, blue, soft, violet, red
        assertEquals(3 + 3 + 1 - 1 - 3, rankPoints(days))
        assertEquals(2, toneCounts(days)[SquareTone.BLUE])
        assertEquals(1, toneCounts(days)[SquareTone.RED])
    }

    @Test fun aLotOfRedsAndVioletsTakesTheRankBelowZero() {
        assertTrue(rankPoints(List(10) { scored(10, it) }) < 0)
        assertEquals(VitalityRank.ROOKIE, VitalityRank.of(-30))
    }

    @Test fun theRanksStepUpWithThePointsAndEachKnowsTheNextOne() {
        assertEquals(VitalityRank.ROOKIE, VitalityRank.of(9))
        assertEquals(VitalityRank.BRONZE, VitalityRank.of(10))
        assertEquals(VitalityRank.SILVER, VitalityRank.of(30))
        assertEquals(VitalityRank.GOLD, VitalityRank.of(60))
        assertEquals(VitalityRank.DIAMOND, VitalityRank.of(90))
        assertEquals(VitalityRank.LEGEND, VitalityRank.of(120))
        assertEquals(VitalityRank.GOLD, VitalityRank.SILVER.next)
        assertNull(VitalityRank.LEGEND.next)
        assertTrue(VitalityRank.LEGEND.min <= 3 * 60 && VitalityRank.of(180) == VitalityRank.LEGEND, "the top is reachable inside 60 days (180 at most)")
    }
}
