package com.example.a2desktop.logic

import java.time.LocalDate
import java.time.LocalDateTime

// The day the Supplements and the Skin care count as "today" (2026-11-28). It starts at 03:00, not at midnight: someone who is still awake at 00:30 is still in the evening of the day before, and the supplements and the skin care
// they do then belong to THAT day — the tick must not land on the new date (where it would show tomorrow's evening as done before it has begun), and the cards must not jump to the new date while it is still "tonight".
// At 03:00 the cards move on to the new day by themselves. The phone and the desktop carry this same file (only the package line differs), and a test fails if the two ever differ.

/** The hour the care day begins: from midnight until then the day before is still "today" for the supplements and the skin care. */
const val CARE_DAY_STARTS_AT_HOUR = 3

/** The care day [now] belongs to: the calendar day, except from 00:00 to 02:59, when it is still the day before. */
fun careDayOf(now: LocalDateTime): LocalDate = now.minusHours(CARE_DAY_STARTS_AT_HOUR.toLong()).toLocalDate()

/**
 * The day that should be selected when the care day moves on from [was] to [now] (03:00): the new care day if [selected] was the care day that has just ended — nobody had picked another — else [selected] unchanged, so a day
 * picked by hand stays where it is.
 */
fun followCareDay(selected: LocalDate, was: LocalDate, now: LocalDate): LocalDate = if (selected == was) now else selected
