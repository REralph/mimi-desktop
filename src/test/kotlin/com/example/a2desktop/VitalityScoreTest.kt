package com.example.a2desktop

import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.BONUS_POINTS
import com.example.a2desktop.logic.ChoreOutcome
import com.example.a2desktop.logic.ChoreState
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.GYM_POWER_UP
import com.example.a2desktop.logic.MoveKind
import com.example.a2desktop.logic.PartKind
import com.example.a2desktop.logic.PointMove
import com.example.a2desktop.logic.PointMoves
import com.example.a2desktop.logic.SKIN_KEY
import com.example.a2desktop.logic.VITALITY_RECENT_DAYS
import com.example.a2desktop.logic.VitalityBand
import com.example.a2desktop.logic.VitalityPeriod
import com.example.a2desktop.logic.cellPoints
import com.example.a2desktop.logic.periodScore
import com.example.a2desktop.logic.runningTotals
import com.example.a2desktop.logic.bankedPoints
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.ladderAlpha
import com.example.a2desktop.logic.moodHints
import com.example.a2desktop.logic.moodLadder
import com.example.a2desktop.logic.moodTrail
import com.example.a2desktop.logic.movesSummary
import com.example.a2desktop.logic.parts
import com.example.a2desktop.logic.pointMoves
import com.example.a2desktop.logic.pointMovesOver
import com.example.a2desktop.logic.pointShares
import com.example.a2desktop.logic.pointSharesSoFar
import com.example.a2desktop.logic.scoreText
import com.example.a2desktop.logic.toEarn
import com.example.a2desktop.logic.trailAlpha
import com.example.a2desktop.logic.vitalityTotal
import com.example.a2desktop.logic.weekBanked
import com.example.a2desktop.logic.withAllowance
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Vitality SCORE and where its points go (2026-11-30): a day banks what it has really earned (today only so far), the score adds the days up and is never a percentage, the lists of gains and losses add up to exactly what the
 * day banked, and the companion's trail and ladder of moods. Plain numbers.
 */
class VitalityScoreTest {
    private val today = LocalDate.of(2026, 11, 25)

    /** [n] doses named D0..D(n-1), the first [taken] taken, the next [missed] missed, the rest still planned (to take today). */
    private fun doses(n: Int, taken: Int, missed: Int = 0): List<DoseOutcome> =
        (0 until n).map { DoseOutcome("D$it", when { it < taken -> DoseState.TAKEN; it < taken + missed -> DoseState.NOT_TAKEN; else -> DoseState.PLANNED }) }

    private fun day(
        date: LocalDate = today, n: Int = 10, taken: Int = n, missed: Int = 0, skin: DoseState? = null, chores: List<ChoreOutcome> = emptyList(),
        bad: List<String> = emptyList(), good: List<String> = emptyList(), gym: Boolean = false, bonus: List<String> = emptyList(),
        points: Map<String, Int> = emptyMap(), habitPoints: Map<String, Int> = emptyMap(),
    ): DayVitality = dayVitality(date, today, doses(n, taken, missed), bad, gym, skin, chores, bonus, points, good, habitPoints)

    // ---- a day's points so far ----

    @Test fun aDayGoneByBanksExactlyItsScore() {
        val d = day(date = today.minusDays(1), n = 10, taken = 8, missed = 2, skin = DoseState.TAKEN, bad = listOf("🍕 Takeaway"), gym = true)
        assertEquals(d.score, d.bankedPoints())
        assertEquals(0, d.toEarn())
    }

    @Test fun todayBanksOnlyWhatIsDoneAndTheRestIsStillToEarn() {
        val d = day(n = 10, taken = 4) // six still to take
        assertEquals(40, d.bankedPoints(), "four of ten doses of a vitamins-only day: 40 of the 100")
        assertEquals(100, d.score, "the mood and the squares still count the six as coming")
        assertEquals(60, d.toEarn())
    }

    @Test fun tonightsSkinCareEarnsNothingUntilItIsDone() {
        val before = day(n = 4, taken = 4, skin = DoseState.PLANNED)
        val after = day(n = 4, taken = 4, skin = DoseState.TAKEN)
        assertTrue(before.bankedPoints()!! < after.bankedPoints()!!, "ticking tonight's skin care adds points")
        assertEquals(after.score, after.bankedPoints())
        assertEquals((before.score ?: 0) - (before.bankedPoints() ?: 0), before.toEarn())
        assertEquals(100 - before.pointSharesSoFar().first { it.kind == PartKind.SKIN }.possible, before.bankedPoints(), "all of it except the skin care's share")
    }

    @Test fun aDayWithNoRecordBanksNothingAndHasNoMoves() {
        val d = dayVitality(today.minusDays(2), today, emptyList(), emptyList(), false)
        assertNull(d.bankedPoints())
        assertEquals(0, d.pointMoves().gained.size + d.pointMoves().lost.size + d.pointMoves().toEarn.size)
        assertEquals(0, vitalityTotal(listOf(d)))
    }

    @Test fun theSharesSoFarAgreeWithTheDaysUsualSharesWhereNothingIsPendingExceptThatNoPartIsGivenAStrayPoint() {
        var differed = 0
        for (taken in 0..8) for (skin in listOf(null, DoseState.TAKEN, DoseState.NOT_TAKEN)) for (chore in listOf(null, ChoreState.ON_TIME, ChoreState.LATE, ChoreState.MISSED)) {
            val chores = chore?.let { listOf(ChoreOutcome("Bed sheets", it, if (it == ChoreState.LATE) 2 else 0)) } ?: emptyList()
            val d = day(date = today.minusDays(1), n = 8, taken = taken, missed = 8 - taken, skin = skin, chores = chores)
            val usual = d.pointShares()
            val now = d.pointSharesSoFar()
            assertEquals(usual.map { it.possible }, now.map { it.possible }, "what each part could give: taken $taken, skin $skin, chore $chore")
            usual.zip(now).zip(d.parts).forEach { (pair, part) ->
                val (u, n) = pair
                if (u.earned != n.earned) {
                    differed++
                    assertTrue(part.earned == 0.0 && n.earned == 0 && u.earned > 0, "only a stray point on a part that earned nothing may differ: $u against $n (taken $taken, skin $skin, chore $chore)")
                }
            }
        }
        assertTrue(differed >= 1, "the stray-point case does come up in this grid ($differed times)")
    }

    @Test fun aPartThatEarnedNothingIsNeverHandedAStrayPointByTheRounding() {
        // 62.5 and 37.5 round to 63 and 37; the skin care's 37.5 earned rounds to 38, one more than its 37 — that point must not land on the vitamins, none of which were taken.
        val d = day(date = today.minusDays(1), n = 8, taken = 0, missed = 8, skin = DoseState.TAKEN)
        val shares = d.pointSharesSoFar().associateBy { it.kind }
        assertEquals(0, shares.getValue(PartKind.VITAMINS).earned)
        assertEquals(37, shares.getValue(PartKind.SKIN).earned)
        assertEquals(37, d.bankedPoints())
        assertEquals(d.score, d.bankedPoints(), "the day's score is worked out the same way")
    }

    // ---- the score ----

    @Test fun theScoreIsEveryDaysBankedPointsAddedUpNotAPercentage() {
        val days = listOf(day(today.minusDays(2), n = 5, taken = 5), day(today.minusDays(1), n = 5, taken = 3, missed = 2), day(today, n = 5, taken = 1))
        assertEquals(100 + 60 + 20, vitalityTotal(days))
        assertEquals(100 + 60 + 20, weekBanked(days))
    }

    @Test fun theScoreCanGrowPastAThousandAndIsWrittenWithACommaAndNeverAPercentSign() {
        assertEquals("1,874", scoreText(1874))
        assertEquals("10,000", scoreText(10_000))
        assertEquals("0", scoreText(0))
        assertEquals("−12", scoreText(-12))
        assertTrue((0..40).map { day(today.minusDays(40L - it), n = 5, taken = 5) }.let { vitalityTotal(it) } > 1000, "forty perfect days is over a thousand")
        assertTrue(scoreText(123456).none { it == '%' })
    }

    @Test fun theWeekIsTheLastSevenDaysOnly() {
        val days = (0 until 12).map { day(today.minusDays(11L - it), n = 4, taken = 4) }
        assertEquals(VITALITY_RECENT_DAYS * 100, weekBanked(days))
        assertEquals(1200, vitalityTotal(days))
    }

    // ---- the stretches the score is read over (2026-11-30) ----

    /** [n] days ending today, the last [recorded] of them with a record (all doses taken) and the rest before ticking began. */
    private fun record(n: Int, recorded: Int = n, score: Int = 100): List<DayVitality> = (0 until n).map { i ->
        val back = n - 1 - i
        val date = today.minusDays(back.toLong())
        if (i < n - recorded) dayVitality(date, today, listOf(DoseOutcome("T", DoseState.PRESUMED)), emptyList(), false)
        else dayVitality(date, today, doses(100, score, 100 - score), emptyList(), false)
    }

    @Test fun everyStretchIsOutOfAHundredADayAndTheNumberOfDaysItHolds() {
        val perfect = record(120)
        fun possible(p: VitalityPeriod) = periodScore(perfect, p).possible
        assertEquals(100, possible(VitalityPeriod.DAY))
        assertEquals(300, possible(VitalityPeriod.THREE_DAYS))
        assertEquals(700, possible(VitalityPeriod.WEEK))
        assertEquals(3_000, possible(VitalityPeriod.MONTH))
        assertEquals(9_000, possible(VitalityPeriod.THREE_MONTHS))
        assertEquals(12_000, possible(VitalityPeriod.ALL), "all: every day since the record began")
        VitalityPeriod.entries.forEach { assertEquals(periodScore(perfect, it).possible, periodScore(perfect, it).gathered, "a perfect record gathers everything it could: ${it.label}") }
    }

    @Test fun aDayWithNoRecordIsNotCountedAgainstYou() {
        val started10DaysAgo = record(60, recorded = 10, score = 80)
        val month = periodScore(started10DaysAgo, VitalityPeriod.MONTH)
        assertEquals(10, month.recordedDays)
        assertEquals(1_000, month.possible, "ten days of a month: out of 1,000, not 3,000")
        assertEquals(800, month.gathered)
        assertEquals(started10DaysAgo[50].date, month.since, "since the first recorded day")
        assertEquals(0, periodScore(record(30, recorded = 0), VitalityPeriod.WEEK).possible, "nothing recorded: nothing to be out of")
    }

    @Test fun todayCountsWhatIsDoneAndSaysWhatIsLeftToEarn() {
        val days = record(7, score = 100).dropLast(1) + day(n = 10, taken = 4) // today: four of ten taken, six to take
        val week = periodScore(days, VitalityPeriod.WEEK)
        assertEquals(600 + 40, week.gathered)
        assertEquals(700, week.possible, "today is worth its 100 in full")
        assertEquals(60, week.toEarn)
        assertEquals(0, periodScore(days.dropLast(1), VitalityPeriod.WEEK).toEarn, "a stretch that ends on a finished day has nothing left to earn")
    }

    @Test fun theStretchTheCardOpensOnIsTheWeek() {
        assertEquals(VitalityPeriod.WEEK, VitalityPeriod.DEFAULT)
        assertEquals(listOf("Today", "3 days", "Week", "Month", "3 months", "All"), VitalityPeriod.entries.map { it.label })
        assertEquals(listOf(1, 3, 7, 30, 90, null), VitalityPeriod.entries.map { it.days })
    }

    @Test fun theStretchChosenIsKeptForNextTime() {
        val file = java.nio.file.Files.createTempDirectory("a2-vit-period").resolve("vitality.json").toFile()
        val store = com.example.a2desktop.data.VitalityStore(file)
        assertEquals(VitalityPeriod.WEEK, store.period, "the week until chosen")
        store.choosePeriod(VitalityPeriod.THREE_MONTHS)
        assertEquals(VitalityPeriod.THREE_MONTHS, com.example.a2desktop.data.VitalityStore(file).period, "kept")
        file.writeText(file.readText().replace("THREE_MONTHS", "FORTNIGHT"))
        assertEquals(VitalityPeriod.WEEK, com.example.a2desktop.data.VitalityStore(file).period, "a name it doesn't know is the week")
    }

    // ---- the points in a day's cell ----

    @Test fun aCellSaysWhatTheDayBankedAndWhatItWasShortOf() {
        assertEquals(com.example.a2desktop.logic.CellPoints(100, 0), day(date = today.minusDays(1), n = 5, taken = 5).cellPoints())
        assertEquals(com.example.a2desktop.logic.CellPoints(80, 20), day(date = today.minusDays(1), n = 5, taken = 4, missed = 1).cellPoints(), "one of five doses missed: 80 banked, 20 short")
        assertEquals(com.example.a2desktop.logic.CellPoints(85, 15), day(date = today.minusDays(1), n = 5, taken = 5, bad = listOf("🍕 Takeaway")).cellPoints(), "a bad habit takes 15 off")
        assertEquals(com.example.a2desktop.logic.CellPoints(0, 100), day(date = today.minusDays(1), n = 5, taken = 0, missed = 5).cellPoints(), "nothing done: nothing banked, all of it lost")
    }

    @Test fun todaysCellHasWhatIsBankedAndWhatHasGoneButNotWhatIsStillToEarn() {
        val d = day(n = 10, taken = 4) // six still to take
        assertEquals(com.example.a2desktop.logic.CellPoints(40, 0), d.cellPoints(), "the other 60 are not lost: they can still be earned")
        val withMiss = day(n = 10, taken = 4, missed = 2) // two missed, four still to take
        assertEquals(40, withMiss.cellPoints()!!.plus)
        assertEquals(20, withMiss.cellPoints()!!.minus, "the two missed are gone")
    }

    @Test fun aDayWithNoRecordOrStillToComeHasNoPointsInItsCell() {
        assertNull(dayVitality(today.minusDays(3), today, emptyList(), emptyList(), false).cellPoints())
        assertNull(dayVitality(today.plusDays(2), today, doses(3, 0), emptyList(), false).cellPoints())
    }

    @Test fun whatIsBankedPlusWhatIsShortPlusWhatIsLeftToEarnIsAlwaysTheHundred() {
        varied().filter { it.hasRecord }.forEach { d ->
            val cell = d.cellPoints()!!
            val left = d.toEarn()
            assertEquals(maxOf(100, cell.plus + left), cell.plus + cell.minus + left, "banked ${cell.plus} + short ${cell.minus} + to earn $left for $d")
        }
    }

    @Test fun theRunningScoreAddsTheDaysUpAndTheLastIsTheWholeScore() {
        val days = listOf(day(today.minusDays(2), n = 5, taken = 5), day(today.minusDays(1), n = 5, taken = 3, missed = 2), day(today, n = 5, taken = 1))
        val running = runningTotals(days)
        assertEquals(listOf(100, 160, 180), days.map { running.getValue(it.date) })
        assertEquals(vitalityTotal(days), running.getValue(today))
    }

    // ---- where the points go ----

    /** A grid of days (including today in progress) whose moves must always agree with the points banked. */
    private fun varied(): List<DayVitality> = buildList {
        for (taken in listOf(0, 3, 6, 8)) for (skin in listOf(null, DoseState.TAKEN, DoseState.NOT_TAKEN, DoseState.PLANNED)) for (bad in listOf(0, 1, 3)) for (gym in listOf(false, true)) for (bonus in listOf(0, 2)) for (chore in listOf(null, ChoreState.ON_TIME, ChoreState.MISSED)) {
            val chores = chore?.let { listOf(ChoreOutcome("Bed sheets", it)) } ?: emptyList()
            add(day(n = 8, taken = taken, missed = if (taken < 8) (8 - taken) / 2 else 0, skin = skin, chores = chores, bad = List(bad) { "😈 Bad$it" }, gym = gym, bonus = List(bonus) { "⭐ B$it" }))
            add(day(date = today.minusDays(1), n = 8, taken = taken, missed = 8 - taken, skin = skin?.takeIf { it != DoseState.PLANNED }, chores = chores, bad = List(bad) { "😈 Bad$it" }, gym = gym, bonus = List(bonus) { "⭐ B$it" }))
        }
    }

    @Test fun theGainsLessTheBadHabitsCostsAreExactlyWhatTheDayBanked() {
        varied().forEach { d ->
            val moves = d.pointMoves()
            val costs = moves.lost.filter { it.kind == MoveKind.BAD_HABIT }.sumOf { it.points }
            assertEquals(d.bankedPoints(), moves.gainedPoints - costs, "banked vs gained ${moves.gainedPoints} less costs $costs for $d")
        }
    }

    @Test fun theMissedAndStillToEarnPointsMakeUpWhatTheThreePartsCouldGive() {
        varied().filter { it.pointSharesSoFar().isNotEmpty() }.forEach { d ->
            val moves = d.pointMoves()
            val parts = moves.gained.filter { it.kind in setOf(MoveKind.VITAMIN, MoveKind.SKIN, MoveKind.CHORE) }.sumOf { it.points } +
                moves.lost.filter { it.kind in setOf(MoveKind.VITAMIN, MoveKind.SKIN, MoveKind.CHORE) }.sumOf { it.points } + moves.toEarnPoints
            assertEquals(100, parts, "the parts' earned + missed + still to earn is the whole 100 for $d")
        }
    }

    @Test fun aMissedDoseLosesItsSharePointsAndATakenOneGainsThem() {
        val d = day(date = today.minusDays(1), n = 4, taken = 3, missed = 1, points = mapOf("D0" to 5, "D1" to 3, "D2" to 2, "D3" to 10))
        val moves = d.pointMoves()
        assertEquals(listOf("D3"), moves.lost.map { it.label }, "only the missed dose lost points")
        assertEquals(50, moves.lost.single().points, "it was worth 10 of the 20 weight points: half of the 100")
        assertEquals(50, moves.gainedPoints)
        assertEquals(listOf("D0", "D1", "D2"), moves.gained.map { it.label }.sorted())
        assertEquals(25, moves.gained.first { it.label == "D0" }.points)
    }

    @Test fun aForgivenMissCostsNothingAndShowsAsEarned() {
        val days = withAllowance(listOf(day(date = today.minusDays(1), n = 4, taken = 3, missed = 1)))
        val d = days.single()
        assertEquals(100, d.bankedPoints())
        assertTrue(d.pointMoves().lost.isEmpty(), "forgiven: nothing lost")
        assertEquals(100, d.pointMoves().gainedPoints)
    }

    @Test fun theSkinCareAndTheRecurringThingsAreOnTheirOwnLines() {
        val d = day(date = today.minusDays(1), n = 5, taken = 5, skin = DoseState.NOT_TAKEN, chores = listOf(ChoreOutcome("Water change", ChoreState.LATE, 3)))
        val moves = d.pointMoves()
        assertTrue(moves.lost.any { it.kind == MoveKind.SKIN && it.label == SKIN_KEY }, "skin care not done is lost: ${moves.lost}")
        assertTrue(moves.gained.any { it.kind == MoveKind.CHORE && it.label == "Water change" } && moves.lost.any { it.kind == MoveKind.CHORE && it.label == "Water change" }, "a late thing earned half and lost half: ${moves.gained} ${moves.lost}")
    }

    @Test fun tonightsSkinCareIsStillToEarnNotLost() {
        val d = day(n = 5, taken = 5, skin = DoseState.PLANNED)
        val moves = d.pointMoves()
        assertTrue(moves.toEarn.any { it.kind == MoveKind.SKIN }, "tonight's skin care can still be earned")
        assertTrue(moves.lost.none { it.kind == MoveKind.SKIN }, "and is not lost yet")
    }

    @Test fun theBadHabitsCostAndTheGymAndTheBonusThingsEarn() {
        val d = day(date = today.minusDays(1), n = 5, taken = 3, missed = 2, bad = listOf("🍕 Takeaway", "🍺 Drink"), gym = true, bonus = listOf("🧖 Sauna"), habitPoints = mapOf("🍕 Takeaway" to -20))
        val moves = d.pointMoves()
        assertEquals(20, moves.lost.first { it.label == "🍕 Takeaway" }.points, "its own cost")
        assertEquals(BAD_HABIT_DAMAGE, moves.lost.first { it.label == "🍺 Drink" }.points, "the usual cost")
        assertEquals(GYM_POWER_UP, moves.gained.first { it.kind == MoveKind.GYM }.points)
        assertEquals(BONUS_POINTS, moves.gained.first { it.kind == MoveKind.BONUS }.points)
    }

    @Test fun aDayAtTheTopCannotEarnMoreFromTheGymAndTheCostsAreCutAtNought() {
        val full = day(date = today.minusDays(1), n = 5, taken = 5, gym = true, bonus = listOf("🧖 Sauna"))
        assertEquals(100, full.bankedPoints())
        assertEquals(100, full.pointMoves().gainedPoints, "the gym and the sauna had no room to add anything")
        assertTrue(full.pointMoves().gained.none { it.kind == MoveKind.GYM || it.kind == MoveKind.BONUS })
        val wrecked = day(date = today.minusDays(1), n = 5, taken = 0, missed = 5, bad = List(4) { "😈 Bad$it" })
        assertEquals(0, wrecked.bankedPoints())
        assertEquals(0, wrecked.pointMoves().lost.filter { it.kind == MoveKind.BAD_HABIT }.sumOf { it.points }, "nothing earned, so nothing for a bad habit to take off")
    }

    @Test fun theSameDoseOnSeveralDaysIsOneLineWithHowManyDays() {
        val days = (1..3).map { back -> day(date = today.minusDays(back.toLong()), n = 4, taken = 3, missed = 1) } // D3 missed on each
        val lost = pointMovesOver(days).lost
        assertEquals(1, lost.size)
        assertEquals("D3", lost.single().label)
        assertEquals(3, lost.single().times)
        assertEquals(3 * 25, lost.single().points)
        assertEquals(pointMovesOver(days).gained.sortedByDescending { it.points }, pointMovesOver(days).gained, "biggest first")
    }

    @Test fun theWeeksListsAddUpToWhatTheWeekBankedAndTheLineUnderThemSaysSo() {
        val days = (1..7).map { back -> day(date = today.minusDays(back.toLong()), n = 5, taken = 4, missed = 1, bad = if (back % 2 == 0) listOf("🍕 Takeaway") else emptyList(), gym = back == 3) }
        val moves = pointMovesOver(days)
        val costs = moves.lost.filter { it.kind == MoveKind.BAD_HABIT }.sumOf { it.points }
        assertEquals(3 * BAD_HABIT_DAMAGE, costs, "three of the seven days had the bad habit")
        assertEquals(weekBanked(days), moves.gainedPoints - costs, "what was earned less what the bad habits took off is what the week banked")
        assertEquals("${scoreText(moves.gainedPoints)} earned − $costs taken off by bad habits = ${scoreText(weekBanked(days))} banked", movesSummary(moves, weekBanked(days)))
        val clean = listOf(day(date = today.minusDays(1), n = 3, taken = 3))
        assertEquals("100 earned = 100 banked", movesSummary(pointMovesOver(clean), weekBanked(clean)))
        assertEquals("1,200 earned = 1,200 banked", movesSummary(PointMoves(listOf(PointMove(MoveKind.VITAMIN, "x", 1200)), emptyList(), emptyList()), 1200), "thousands get their comma")
    }

    // ---- the trail and the ladder ----

    private fun scored(back: Int, taken: Int, missed: Int): DayVitality = day(date = today.minusDays(back.toLong()), n = 10, taken = taken, missed = missed)

    @Test fun theTrailIsTheMoodOnEachOfTheLastDaysAndEndsOnTheMoodHeHasNow() {
        val days = (9 downTo 0).map { back -> scored(back, taken = if (back > 4) 0 else 10, missed = if (back > 4) 10 else 0) }
        val trail = moodTrail(days)
        assertEquals(VITALITY_RECENT_DAYS, trail.size)
        assertEquals(days.takeLast(VITALITY_RECENT_DAYS).map { it.date }, trail.map { it.date })
        assertEquals(VitalityBand.of(com.example.a2desktop.logic.vitalityScore(days)!!), trail.last().band)
        val order = trail.map { it.band!!.ordinal }
        assertEquals(order.sortedDescending(), order, "bad days at first, good days later: the mood only improves along the trail")
        assertTrue(trail.first().band!!.ordinal > trail.last().band!!.ordinal)
    }

    @Test fun aTrailDayWithNothingRecordedHeIsAsleep() {
        val days = listOf(dayVitality(today.minusDays(1), today, emptyList(), emptyList(), false), dayVitality(today, today, emptyList(), emptyList(), false))
        assertTrue(moodTrail(days).all { it.band == null })
    }

    @Test fun theLadderRunsFromTheWorstToTheBestWithEachMoodsDistanceFromHis() {
        val ladder = moodLadder(VitalityBand.STEADY)
        assertEquals(VitalityBand.entries.reversed(), ladder.map { it.band })
        assertEquals(listOf(-3, -2, -1, 0, 1, 2), ladder.map { it.offset }, "three worse, his own, two better")
        assertEquals(0, ladder.single { it.band == VitalityBand.STEADY }.offset)
        assertEquals(1, ladder.single { it.band == VitalityBand.STRONG }.offset, "one better")
        assertEquals(-1, ladder.single { it.band == VitalityBand.RUN_DOWN }.offset, "one worse")
        assertTrue(moodLadder(null).all { it.offset == 0 })
    }

    @Test fun theFurtherARungIsFromHisTheFainterItIsDrawnBetterAndWorseAlike() {
        assertEquals(1f, ladderAlpha(0))
        assertTrue(ladderAlpha(1) < ladderAlpha(0) && ladderAlpha(2) < ladderAlpha(1) && ladderAlpha(3) < ladderAlpha(2) && ladderAlpha(4) < ladderAlpha(3))
        assertEquals(ladderAlpha(2), ladderAlpha(-2), "worse fades the same as better")
        assertTrue(ladderAlpha(0, asleep = true) < 0.5f, "asleep, every rung is faint")
    }

    @Test fun theTrailFadesIntoThePastAndTodayIsInFull() {
        val alphas = (0 until 7).map { trailAlpha(it, 7) }
        assertEquals(1f, alphas.last(), 0.0001f)
        assertTrue(alphas.zipWithNext().all { (older, newer) -> older < newer }, "each day before is fainter than the one after it: $alphas")
        assertTrue(alphas.first() > 0.2f, "but the oldest can still be seen")
        assertEquals(1f, trailAlpha(0, 1))
    }

    @Test fun theHintsSayHowFarToTheNextMoodUpAndHowMuchRoomThereIsBeforeTheOneBelow() {
        val hints = moodHints(72, VitalityBand.STEADY)
        assertEquals("🙂 Strong from an average of 75 a day — 3 more a day to get there", hints.better)
        assertEquals("😕 Run down under 55 a day — you are 18 above that", hints.worse)
        assertNull(moodHints(95, VitalityBand.RADIANT).better, "nothing better than the best")
        assertNotNull(moodHints(95, VitalityBand.RADIANT).worse)
        assertNull(moodHints(2, VitalityBand.OUT_COLD).worse, "nothing worse than the worst")
        val asleep = moodHints(null, null)
        assertTrue(asleep.better == null && asleep.worse == null, "asleep: nothing to say")
    }
}
