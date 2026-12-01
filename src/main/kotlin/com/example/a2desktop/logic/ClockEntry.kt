package com.example.a2desktop.logic

import java.time.LocalTime

// Typing a time of day in the 👾 card's time box, from the keyboard or from its on-screen number pad. Plain functions of plain text, unit-tested. The box
// lays the time out as the digits come ("830" -> "8:30"), so a whole time is there the moment its last digit goes in.

/**
 * What is typed in the time box, laid out as a time as the digits come: only digits are kept (at most four) and the colon goes in by itself — "830" becomes
 * "8:30", "0830" becomes "08:30", "17" stays "17". Three digits whose first two are a possible hour ("173") wait for the fourth: "17:3".
 */
fun typedClock(typed: String): String {
    val digits = typed.filter { it.isDigit() }.take(4)
    return when (digits.length) {
        3 -> if (digits.substring(0, 2).toInt() <= 23) "${digits.substring(0, 2)}:${digits[2]}" else "${digits[0]}:${digits.substring(1)}"
        4 -> "${digits.substring(0, 2)}:${digits.substring(2)}"
        else -> digits
    }
}

/** Whether [text] is a whole time as the box lays it out — one or two hour digits, a colon and two minute digits — so it can be used the moment it is typed. */
fun isWholeClock(text: String): Boolean = Regex("""\d{1,2}:\d{2}""").matches(text)

/** The time [text] means, or null if it isn't one: "8:30", "08:30", "830", "0830", "8.30", "8 30", "17" (17:00), "8:5" (08:05). Hours 0–23, minutes 0–59. */
fun parseClock(text: String): LocalTime? {
    val parts = text.trim().split(Regex("[:.\\s]+")).filter { it.isNotEmpty() }
    val (hour, minute) = when {
        parts.size == 2 && parts.all { it.length in 1..2 && it.all(Char::isDigit) } -> parts[0].toInt() to parts[1].toInt()
        parts.size == 1 && parts[0].all(Char::isDigit) -> when (parts[0].length) {
            1, 2 -> parts[0].toInt() to 0
            3 -> parts[0].substring(0, 1).toInt() to parts[0].substring(1).toInt()
            4 -> parts[0].substring(0, 2).toInt() to parts[0].substring(2).toInt()
            else -> return null
        }
        else -> return null
    }
    return if (hour in 0..23 && minute in 0..59) LocalTime.of(hour, minute) else null
}

/**
 * The number pad's rows, top to bottom, like a calculator's: 7 8 9, 4 5 6, 1 2 3 (the bottom row — back, 0, done — is drawn by the pad itself). One place, so the
 * order is easy to turn upside down (1 2 3 on top, like a phone) if that is what is wanted.
 */
val KEYPAD_DIGIT_ROWS: List<String> = listOf("789", "456", "123")

/**
 * What the time box says after [digit] is pressed on the number pad while it says [shown]. When [shown] is a whole time (08:30) that is already in use, the digit
 * starts a new time rather than being tacked on the end — pressing 1 gives "1", then 7 "17", then 3 "17:3", then 0 "17:30".
 */
fun keypadDigit(shown: String, digit: Char): String =
    typedClock((if (isWholeClock(shown)) "" else shown.filter { it.isDigit() }) + digit)

/** What the time box says after the pad's back key: the last digit goes, "17:30" -> "17:3" -> "17" -> "1" -> "". */
fun keypadBack(shown: String): String = typedClock(shown.filter { it.isDigit() }.dropLast(1))
