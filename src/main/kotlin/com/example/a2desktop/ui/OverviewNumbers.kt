package com.example.a2desktop.ui

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * The small numbers on Month Overview (page 0.7), worked out from the habit records alone — nothing here is
 * stored anywhere, so adding, editing or deleting a record changes every number after it the next time this
 * runs. Returns, for the dates of [year] that have one, habit id -> the number to print inside that habit's square:
 *
 *  - Streak ([streakHabitId]): on the LAST day of each run of consecutive Streak days, how long that run is, counted
 *    from its first day even if that was in an earlier year. A run that carries on past 31 December has its number
 *    in the next year's table (the last square of the year isn't the last square of the run). Streak days after
 *    [today] never count — a day that hasn't happened isn't a streak day — and [recordedDates] for Streak is
 *    already the derived Streak days (see [HabitStatsTracker.recordedDatesPerHabit]).
 *  - Every other habit: on each occurrence, the number of calendar days since the PREVIOUS occurrence of that same
 *    habit (11 September to 26 October is 45), whatever other habits did in between. The first occurrence ever has
 *    no previous one, so no number. Real calendar dates are used, so month ends, year ends and leap days are exact.
 *
 * A number of 1 is never returned — a habit recorded the day after its previous occurrence, or a Streak run of a single day,
 * shows nothing ([OVERVIEW_NUMBER_MIN_SHOWN]); every number from 2 up is. Only what is shown changes: the records, and which
 * occurrence counts as the previous one, are exactly as before.
 *
 * [recordedDates] is every date each habit was recorded, full history — never just the year on screen, or the first
 * occurrence in January would wrongly count as a first-ever.
 */
fun habitOverviewNumbers(
    recordedDates: Map<Long, List<LocalDate>>,
    streakHabitId: Long?,
    year: Int,
    today: LocalDate,
): Map<LocalDate, Map<Long, Int>> {
    val firstDay = LocalDate.of(year, 1, 1)
    val lastDay = LocalDate.of(year, 12, 31)
    val numbers = HashMap<LocalDate, MutableMap<Long, Int>>()
    fun put(day: LocalDate, habitId: Long, value: Int) {
        if (value < OVERVIEW_NUMBER_MIN_SHOWN || day.isBefore(firstDay) || day.isAfter(lastDay)) return
        numbers.getOrPut(day) { HashMap() }[habitId] = value
    }

    recordedDates.forEach { (habitId, dates) ->
        if (habitId == streakHabitId) {
            val days = dates.filter { !it.isAfter(today) }.toHashSet()
            var runLength = 0
            var previous: LocalDate? = null
            for (day in days.sorted()) {
                runLength = if (previous != null && previous.plusDays(1) == day) runLength + 1 else 1
                previous = day
                if (day.plusDays(1) !in days) put(day, habitId, runLength)
            }
        } else {
            val sorted = dates.distinct().sorted()
            for (i in 1 until sorted.size) {
                put(sorted[i], habitId, ChronoUnit.DAYS.between(sorted[i - 1], sorted[i]).toInt())
            }
        }
    }
    return numbers
}

/** The smallest number worth printing in a square: a 1 (a streak of one day, or a habit repeated the very next day) is left out. */
const val OVERVIEW_NUMBER_MIN_SHOWN = 2

/** The widest a digit is, as a fraction of the font size, with a little to spare (the default font's digits are ~0.56 em). */
private const val DIGIT_WIDTH_EM = 0.62f

/** Smaller than this and the digits stop being readable; a square too narrow for it clips the number instead. */
const val OVERVIEW_NUMBER_MIN_DP = 5f

/** Larger than this looks shouty inside a square, however big the screen. */
const val OVERVIEW_NUMBER_MAX_DP = 11f

/**
 * The font size (in dp, so it doesn't grow with the user's font scale and spill out of the square) for a number of
 * [digits] digits inside a square [widthDp] x [heightDp]: as big as fits across (a square shared by two or three
 * habits is narrow) and about half the square's height, never below [OVERVIEW_NUMBER_MIN_DP] nor above [maxDp] ([OVERVIEW_NUMBER_MAX_DP] unless a bigger page, such as the desktop's, says otherwise).
 */
fun overviewNumberSizeDp(widthDp: Float, heightDp: Float, digits: Int, maxDp: Float = OVERVIEW_NUMBER_MAX_DP): Float {
    val byWidth = (widthDp - 2f) / (digits.coerceAtLeast(1) * DIGIT_WIDTH_EM)
    val byHeight = heightDp * 0.55f
    return minOf(byWidth, byHeight, maxDp).coerceAtLeast(OVERVIEW_NUMBER_MIN_DP)
}
