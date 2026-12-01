package com.example.a2desktop

import com.example.a2desktop.logic.KEYPAD_DIGIT_ROWS
import com.example.a2desktop.logic.isWholeClock
import com.example.a2desktop.logic.keypadBack
import com.example.a2desktop.logic.keypadDigit
import com.example.a2desktop.logic.parseClock
import com.example.a2desktop.logic.typedClock
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Typing a time of day in the 👾 card's time box, from the keyboard or the number pad: the rules, as plain text in and plain text out. */
class ClockEntryTest {
    @Test fun theColonGoesInByItselfAsTheDigitsCome() {
        assertEquals("", typedClock(""))
        assertEquals("8", typedClock("8"))
        assertEquals("17", typedClock("17"))
        assertEquals("8:30", typedClock("830"))
        assertEquals("08:30", typedClock("0830"))
        assertEquals("17:30", typedClock("1730"))
        assertEquals("9:45", typedClock("945"), "three digits whose first two can't be an hour: 9:45")
        assertEquals("2:45", typedClock("245"), "24 is not an hour either")
        assertEquals("17:3", typedClock("173"), "three digits that could be an hour wait for the fourth")
    }

    @Test fun onlyDigitsAreKeptAndOnlyFour() {
        assertEquals("17", typedClock("a1b7"))
        assertEquals("08:30", typedClock("08:30"), "an already laid-out time stays")
        assertEquals("12:34", typedClock("12345"), "a fifth digit is dropped")
        assertEquals("", typedClock(":"))
        assertEquals("25:99", typedClock("2599"), "it lays out what it is given; whether it is a time is another question")
    }

    @Test fun aWholeTimeIsOneOrTwoHourDigitsAColonAndTwoMinuteDigits() {
        assertTrue(isWholeClock("8:30"))
        assertTrue(isWholeClock("08:30"))
        assertTrue(isWholeClock("25:99"), "whole in shape, even if it is no time of day")
        assertFalse(isWholeClock("17"))
        assertFalse(isWholeClock("17:3"))
        assertFalse(isWholeClock(""))
        assertFalse(isWholeClock("8:3a"))
    }

    @Test fun parsingAcceptsTheWaysAPersonWritesATime() {
        assertEquals(LocalTime.of(8, 30), parseClock("8:30"))
        assertEquals(LocalTime.of(8, 30), parseClock("08:30"))
        assertEquals(LocalTime.of(8, 30), parseClock("830"))
        assertEquals(LocalTime.of(8, 30), parseClock("0830"))
        assertEquals(LocalTime.of(8, 30), parseClock("8.30"))
        assertEquals(LocalTime.of(8, 30), parseClock("8 30"))
        assertEquals(LocalTime.of(17, 0), parseClock("17"), "an hour alone is on the hour")
        assertEquals(LocalTime.of(8, 5), parseClock("8:5"))
        assertEquals(LocalTime.of(0, 0), parseClock("0:00"))
        assertEquals(LocalTime.of(23, 59), parseClock("23:59"))
    }

    @Test fun parsingRefusesWhatIsNoTimeOfDay() {
        assertNull(parseClock(""))
        assertNull(parseClock("abc"))
        assertNull(parseClock("24:00"))
        assertNull(parseClock("12:60"))
        assertNull(parseClock("25:99"))
        assertNull(parseClock("12345"))
        assertNull(parseClock("1:2:3"))
    }

    @Test fun theKeypadHasSevenEightNineOnTopLikeACalculatorAndEveryDigitButZeroOnce() {
        assertEquals(listOf("789", "456", "123"), KEYPAD_DIGIT_ROWS)
        assertEquals("123456789".toSet(), KEYPAD_DIGIT_ROWS.joinToString("").toSet())
        assertEquals(9, KEYPAD_DIGIT_ROWS.sumOf { it.length }, "0 sits in the bottom row, drawn by the pad itself")
    }

    @Test fun digitsPressedOnTheKeypadBuildATimeOneAtATime() {
        var shown = ""
        val steps = listOf('1' to "1", '7' to "17", '3' to "17:3", '0' to "17:30")
        steps.forEach { (digit, expected) ->
            shown = keypadDigit(shown, digit)
            assertEquals(expected, shown)
        }
    }

    @Test fun aDigitPressedOnAWholeTimeStartsANewOneInsteadOfBeingLostOffTheEnd() {
        assertEquals("2", keypadDigit("17:30", '2'))
        assertEquals("9", keypadDigit("08:30", '9'))
        assertEquals("1", keypadDigit("8:30", '1'), "the short way of writing a whole time too")
        assertEquals("1", keypadDigit("25:99", '1'), "and a whole one that is no time of day: start again")
        assertEquals("08:3", keypadDigit("08", '3'), "but a part-typed time goes on")
    }

    @Test fun backTakesTheLastDigitOffAndEndsEmpty() {
        assertEquals("17:3", keypadBack("17:30"))
        assertEquals("17", keypadBack("17:3"))
        assertEquals("1", keypadBack("17"))
        assertEquals("", keypadBack("1"))
        assertEquals("", keypadBack(""), "nothing left to take off")
    }
}
