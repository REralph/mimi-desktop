package com.example.a2desktop

import com.example.a2desktop.logic.ChangeKind
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.StatusTone
import com.example.a2desktop.logic.VitalityBand
import com.example.a2desktop.logic.bandAWeekAgo
import com.example.a2desktop.logic.bandFraction
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.projectWeek
import com.example.a2desktop.logic.statusHeading
import com.example.a2desktop.logic.statusLines
import com.example.a2desktop.logic.toneOfStatusLine
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Vitality card's newer pieces as plain rules (2026-12-01): what a day was like line by line, where a score sits in its mood, what he looked like a week ago, and the week as it could be with the biggest losses put right.
 */
class VitalityProjectionTest {
    private val today = LocalDate.of(2026, 12, 1)

    private fun doses(taken: List<String>, missed: List<String> = emptyList()) =
        taken.map { DoseOutcome(it, DoseState.TAKEN) } + missed.map { DoseOutcome(it, DoseState.NOT_TAKEN) }

    private fun day(back: Int, taken: List<String> = listOf("A", "B", "C", "D"), missed: List<String> = emptyList(), bad: List<String> = emptyList(), gym: Boolean = false): DayVitality =
        dayVitality(today.minusDays(back.toLong()), today, doses(taken, missed), bad, gym)

    @Test fun theHeadingNamesTodayYesterdayAndTomorrowAndGivesTheDate() {
        assertEquals("Today · Tue 1 Dec", statusHeading(today, today))
        assertEquals("Yesterday · Mon 30 Nov", statusHeading(today.minusDays(1), today))
        assertEquals("Tomorrow · Wed 2 Dec", statusHeading(today.plusDays(1), today))
        assertEquals("Sat 28 Nov", statusHeading(today.minusDays(3), today))
    }

    @Test fun whatEarnedPointsIsAGainWhatWasMissedOrBadIsALossAndTheRestIsNeutral() {
        assertEquals(StatusTone.GAIN, toneOfStatusLine("💊 4 of 4 taken · +100 of 100"))
        assertEquals(StatusTone.NEUTRAL, toneOfStatusLine("💊 0 of 4 taken · +0 of 100"))
        assertEquals(StatusTone.LOSS, toneOfStatusLine("Missed: Zinc, K2"))
        assertEquals(StatusTone.LOSS, toneOfStatusLine("Bad habits: 🍬 Sweets (−15)"))
        assertEquals(StatusTone.LOSS, toneOfStatusLine("🧴 Skin care not done · +0 of 30"))
        assertEquals(StatusTone.GAIN, toneOfStatusLine("🧴 Skin care not done (forgiven) · +30 of 30"), "a miss the allowance forgave still earns its share")
        assertEquals(StatusTone.GAIN, toneOfStatusLine("⚡ Power-up: gym (+10)"))
        assertEquals(StatusTone.GAIN, toneOfStatusLine("Good habits: 📖 Reading (+5)"))
        assertEquals(StatusTone.NEUTRAL, toneOfStatusLine("Excused: Zinc (free miss 1 of 2)"))
    }

    @Test fun aDayWithAMissAndABadHabitHasLossLinesAndAPerfectDayHasNone() {
        val bad = day(2, missed = listOf("Zinc"), bad = listOf("🍬 Sweets"))
        val lines = statusLines(bad, bad.date, today)
        assertTrue(lines.any { it.tone == StatusTone.LOSS && it.text.startsWith("Missed") }, lines.toString())
        assertTrue(lines.any { it.tone == StatusTone.LOSS && it.text.startsWith("Bad habits") }, lines.toString())
        val perfect = day(3)
        assertTrue(statusLines(perfect, perfect.date, today).none { it.tone == StatusTone.LOSS })
        assertEquals(listOf("Still to come."), statusLines(null, today.plusDays(2), today).map { it.text })
        assertEquals(listOf("No record for this day."), statusLines(null, today.minusDays(400), today).map { it.text })
    }

    @Test fun whereAScoreSitsInItsMoodRunsFromTheBottomOfItToTheTop() {
        assertEquals(0.5f, bandFraction(null))
        assertEquals(0f, bandFraction(90), 0.001f, "the bottom of Radiant")
        assertEquals(0f, bandFraction(75), 0.001f, "the bottom of Strong")
        assertTrue(bandFraction(89) > 0.9f, "the top of Strong: ${bandFraction(89)}")
        assertTrue(bandFraction(100) in 0.85f..1f)
        assertEquals(0f, bandFraction(0), 0.001f)
        assertTrue(bandFraction(82) in 0.3f..0.7f, "the middle of Strong")
    }

    @Test fun whatHeWasAWeekAgoIsTheMoodOfTheWeekBeforeTheLastSevenDaysAndNothingWithoutOne() {
        val tenDays = (9 downTo 0).map { day(it) }
        assertNull(bandAWeekAgo(tenDays.takeLast(7)), "no week before to look at")
        val twoWeeks = (13 downTo 0).map { back -> if (back >= 7) day(back, taken = listOf("A"), missed = listOf("B", "C", "D")) else day(back) }
        assertEquals(VitalityBand.DRAINED, bandAWeekAgo(twoWeeks), "the week before was a quarter of the doses: Drained")
    }

    @Test fun theFutureHimIsTheWeekWithTheBiggestLossesPutRight() {
        val week = (6 downTo 0).map { back ->
            if (back % 2 == 0) day(back, taken = listOf("A", "B", "C"), missed = listOf("Zinc"), bad = if (back == 2) listOf("🍬 Sweets") else emptyList()) else day(back)
        }
        val projection = assertNotNull(projectWeek(week))
        assertTrue(projection.changes.isNotEmpty() && projection.changes.size <= 3)
        assertTrue(projection.changes.any { it.kind == ChangeKind.START && it.label.contains("Zinc") }, projection.changes.toString())
        assertTrue(projection.changes.any { it.kind == ChangeKind.STOP && it.label.contains("Sweets") }, projection.changes.toString())
        assertTrue(projection.average > 0 && projection.gainPerDay > 0 && projection.average <= 100)
        assertTrue(projection.changes.zipWithNext().all { (a, b) -> a.points >= b.points }, "biggest first")
    }

    @Test fun aWeekWithNothingLostHasNoFutureToShow() {
        assertNull(projectWeek((6 downTo 0).map { day(it) }))
        assertNull(projectWeek(emptyList()))
    }
}
