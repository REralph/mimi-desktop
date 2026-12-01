package com.example.a2desktop

import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.LOW_BELOW_PERCENT
import com.example.a2desktop.logic.LOW_MAX_ITEMS
import com.example.a2desktop.logic.LOW_MIN_DAYS
import com.example.a2desktop.logic.LOW_WINDOW_DAYS
import com.example.a2desktop.logic.LowKind
import com.example.a2desktop.logic.RecurringNeed
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.habitEffect
import com.example.a2desktop.logic.lowSections
import com.example.a2desktop.logic.supplementEffect
import com.example.a2desktop.logic.upkeepEffect
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** "Where I'm low": which sections are low from the last 30 days, and how being low can affect you. */
class LowSpotsTest {
    private val today = LocalDate.of(2026, 11, 26)

    /** A day [back] days ago with the doses [taken] and [missed] by name, optionally skin care, gym and bad habits. */
    private fun day(back: Int, taken: List<String> = emptyList(), missed: List<String> = emptyList(), skin: DoseState? = null, gym: Boolean = false, bad: List<String> = emptyList()): DayVitality =
        dayVitality(
            today.minusDays(back.toLong()), today,
            taken.map { DoseOutcome(it, DoseState.TAKEN) } + missed.map { DoseOutcome(it, DoseState.NOT_TAKEN) }, bad, gym, skin,
        )

    /** [n] days (oldest first, ending yesterday) built by [make] from the number of days back. */
    private fun days(n: Int, make: (Int) -> DayVitality): List<DayVitality> = (n downTo 1).map(make)

    private fun sections(days: List<DayVitality>, overdue: List<RecurringNeed> = emptyList(), gymKnown: Boolean = false) = lowSections(days, overdue, gymKnown)

    // ---- vitamins and supplements, one by one ----

    @Test fun aSupplementTakenOnTooFewOfItsDaysIsListedWithTheNumbersAndHowItCanAffectYou() {
        val d = days(20) { back -> if (back <= 5) day(back, taken = listOf("Zinc", "Creatine")) else day(back, taken = listOf("Creatine"), missed = listOf("Zinc")) }
        val vitamins = sections(d).single { it.kind == LowKind.VITAMINS }
        val zinc = vitamins.items.single()
        assertEquals("Zinc", zinc.name)
        assertEquals("taken 5 of 20 days (25%)", zinc.stat)
        assertTrue("immune" in zinc.effect, zinc.effect)
        assertEquals("💊", vitamins.emoji)
        assertEquals("Vitamins & supplements", vitamins.title)
        assertEquals("63% of doses taken", vitamins.stat, "25 of 40 doses: 5 zinc + 20 creatine")
    }

    @Test fun aSupplementTakenOftenEnoughIsNotLowAndNothingLowMeansNoSections() {
        val d = days(20) { back -> if (back % 4 == 0) day(back, missed = listOf("Zinc")) else day(back, taken = listOf("Zinc")) } // 75% taken
        assertTrue(sections(d).isEmpty())
        assertEquals(75, 75.also { assertTrue(it >= LOW_BELOW_PERCENT) })
    }

    @Test fun theEdgeOfLowIsSeventyPercent() {
        fun lowAt(taken: Int, of: Int) = sections(days(of) { back -> if (back <= taken) day(back, taken = listOf("K2")) else day(back, missed = listOf("K2")) }).isNotEmpty()
        assertFalse(lowAt(7, 10), "70% is not low")
        assertTrue(lowAt(6, 10), "60% is")
    }

    @Test fun aSupplementWithTooFewDaysCountedIsNotJudgedYet() {
        val d = days(LOW_MIN_DAYS - 1) { back -> day(back, missed = listOf("Zinc")) }
        assertTrue(sections(d).isEmpty(), "three misses in three days is not yet a pattern")
        assertEquals(1, sections(days(LOW_MIN_DAYS) { back -> day(back, missed = listOf("Zinc")) }).size, "four is")
    }

    @Test fun theWorstSupplementIsFirstAndOnlyTheLatestThirtyDaysCount() {
        val d = days(60) { back ->
            when {
                back > LOW_WINDOW_DAYS -> day(back, missed = listOf("Old miss", "Zinc", "K2")) // outside the window: ignored
                else -> day(back, taken = listOf("Zinc"), missed = listOf("K2", "Creatine")).let { if (back % 2 == 0) day(back, taken = listOf("Zinc", "Creatine"), missed = listOf("K2")) else it }
            }
        }
        val items = sections(d).single { it.kind == LowKind.VITAMINS }.items
        assertEquals(listOf("K2", "Creatine"), items.map { it.name }, "K2 never taken (0%) before Creatine (50%): worst first; Zinc and the old one are fine or out of the window")
    }

    @Test fun onlyTheSixWorstAreListedAndTheRestAreCounted() {
        val names = (1..9).map { "Thing $it" }
        val d = days(10) { back -> day(back, missed = names) }
        val section = sections(d).single { it.kind == LowKind.VITAMINS }
        assertEquals(LOW_MAX_ITEMS, section.items.size)
        assertEquals(3, section.more)
    }

    @Test fun everySupplementIsExplainedAndAnUnknownOneStillSaysSomething() {
        listOf("Zinc", "Vitamin K2", "Creatine", "Vitamin D3 4,000 IU", "Omega-3", "Magnesium + B6", "L-Theanine + Lemon Balm", "Ashwagandha KSM-66", "Beef organs", "Wellman Original", "Vitamin C", "Amino acids", "Clove water", "Chopped garlic", "Cayenne powder")
            .forEach { name -> assertTrue(supplementEffect(name).length > 20, name) }
        val all = listOf("Zinc", "Vitamin K2", "Creatine", "Vitamin D3", "Omega-3", "Magnesium + B6", "L-Theanine", "Ashwagandha", "Beef organs", "Wellman", "Vitamin C", "Amino acids").map(::supplementEffect)
        assertEquals(all.size, all.toSet().size, "each has its own words")
        assertTrue("Supplements card" in supplementEffect("Something new"), "an unknown one points to the ! on the card")
        assertEquals(supplementEffect("zinc"), supplementEffect("ZINC"), "whatever the capitals")
    }

    @Test fun theEffectsAreHedgedLikeGeneralInformation() {
        assertTrue("not medical advice" in com.example.a2desktop.logic.LOW_DISCLAIMER && "not a diagnosis" in com.example.a2desktop.logic.LOW_DISCLAIMER, "the list says what it is not")
        listOf("Zinc", "Vitamin K2", "Creatine", "Vitamin D3", "Omega-3", "Magnesium + B6", "Vitamin C").map(::supplementEffect).forEach {
            assertTrue(listOf("can", "may", "means", "helps", "supports").any { word -> word in it }, it)
            assertFalse("cure" in it.lowercase() || "diagnos" in it.lowercase(), it)
        }
    }

    // ---- skin care ----

    @Test fun skinCareIsLowWhenFewerThanSeventyPercentOfEveningsWereDone() {
        val d = days(10) { back -> day(back, skin = if (back <= 5) DoseState.TAKEN else DoseState.NOT_TAKEN) }
        val skin = sections(d).single { it.kind == LowKind.SKIN }
        assertEquals("done 5 of 10 evenings (50%)", skin.stat)
        assertTrue(skin.items.single().effect.startsWith("Skipping the evening routine"))
        assertTrue(sections(days(10) { back -> day(back, skin = if (back <= 8) DoseState.TAKEN else DoseState.NOT_TAKEN) }).none { it.kind == LowKind.SKIN }, "80% is fine")
        assertTrue(sections(days(3) { back -> day(back, skin = DoseState.NOT_TAKEN) }).isEmpty(), "three evenings are too few to judge")
    }

    @Test fun anEveningStillToDoTonightIsNotCountedAgainstYou() {
        // Exactly 70% of the finished evenings done: not low. Counting tonight's still-planned one as a miss would make it 7 of 11 and tip it over.
        val d = days(10) { back -> day(back, skin = if (back <= 7) DoseState.TAKEN else DoseState.NOT_TAKEN) } + day(0, skin = DoseState.PLANNED)
        assertTrue(sections(d).none { it.kind == LowKind.SKIN })
    }

    // ---- upkeep ----

    @Test fun overdueUpkeepIsListedMostOverdueFirstWithWhatNeglectingItDoes() {
        val overdue = listOf(RecurringNeed("Change Bed Cover", "2 days overdue", true, -2), RecurringNeed("10% Water Change", "45 days overdue", true, -45), RecurringNeed("Haircut", "in 3 days", false, 3))
        val upkeep = sections(emptyList(), overdue).single { it.kind == LowKind.UPKEEP }
        assertEquals(listOf("10% Water Change", "Change Bed Cover"), upkeep.items.map { it.name }, "a thing that isn't overdue isn't low")
        assertEquals("2 overdue", upkeep.stat)
        assertTrue("water" in upkeep.items[0].effect.lowercase())
        assertTrue("bedding" in upkeep.items[1].effect)
        assertTrue(upkeepEffect("Haircut").contains("looks"))
        assertNotEquals(upkeepEffect("Something else"), upkeepEffect("Haircut"))
    }

    // ---- the gym ----

    @Test fun noGymInAWeekIsLowOnlyWhenThePhonesDataIsRecentEnoughToSayAndAGymDayClearsIt() {
        val quiet = days(10) { back -> day(back, taken = listOf("Zinc")) }
        assertTrue(sections(quiet, gymKnown = true).any { it.kind == LowKind.GYM })
        assertTrue(sections(quiet, gymKnown = false).none { it.kind == LowKind.GYM }, "with the phone's data out of date nothing is said about the gym")
        val trained = days(10) { back -> day(back, taken = listOf("Zinc"), gym = back == 3) }
        assertTrue(sections(trained, gymKnown = true).none { it.kind == LowKind.GYM })
        val longAgo = days(10) { back -> day(back, taken = listOf("Zinc"), gym = back == 9) }
        assertTrue(sections(longAgo, gymKnown = true).any { it.kind == LowKind.GYM }, "a session nine days ago doesn't count for the last week")
    }

    // ---- bad habits ----

    @Test fun aBadHabitLoggedMoreThanOnceIsListedWithHowOftenAndWhatItDoes() {
        val d = days(20) { back -> day(back, taken = listOf("Zinc"), bad = if (back % 5 == 0) listOf("🍕 Takeaway") else if (back == 3) listOf("🍬 Sweets") else emptyList()) }
        val habits = sections(d).single { it.kind == LowKind.HABITS }
        assertEquals(listOf("🍕 Takeaway"), habits.items.map { it.name }, "Sweets once is not yet listed")
        assertEquals("4 times in $LOW_WINDOW_DAYS days", habits.items.single().stat)
        assertTrue("energy" in habits.items.single().effect)
    }

    @Test fun eachKindOfBadHabitHasItsOwnWordsAndAnUnknownOneStatesTheCost() {
        assertTrue("energy" in habitEffect("🍬 Sweets"))
        assertTrue("lungs" in habitEffect("Smoking"))
        assertTrue("liver" in habitEffect("Alcohol"))
        assertTrue("sugar" in habitEffect("Pizza"))
        assertTrue("$BAD_HABIT_DAMAGE points" in habitEffect("Doomscrolling"))
    }

    // ---- the whole ----

    @Test fun everythingLowIsListedSectionBySectionAndAQuietMonthListsNothing() {
        val d = days(20) { back ->
            day(back, taken = listOf("Creatine"), missed = listOf("Zinc"), skin = DoseState.NOT_TAKEN, bad = if (back % 3 == 0) listOf("🍕 Takeaway") else emptyList())
        }
        val all = sections(d, listOf(RecurringNeed("10% Water Change", "45 days overdue", true, -45)), gymKnown = true)
        assertEquals(listOf(LowKind.VITAMINS, LowKind.SKIN, LowKind.UPKEEP, LowKind.GYM, LowKind.HABITS), all.map { it.kind })
        assertTrue(all.all { it.items.isNotEmpty() && it.items.all { item -> item.effect.isNotBlank() } }, "every item says how it can affect you")
        val fine = days(20) { back -> day(back, taken = listOf("Zinc"), skin = DoseState.TAKEN, gym = back == 2) }
        assertTrue(sections(fine, emptyList(), gymKnown = true).isEmpty())
    }
}
