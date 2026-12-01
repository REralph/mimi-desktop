package com.example.a2desktop

import com.example.a2desktop.data.DayOffTimerStore
import com.example.a2desktop.link.LinkWorkShift
import com.example.a2desktop.logic.CountdownKind
import com.example.a2desktop.logic.DEFAULT_DAY_OFF_TIME
import com.example.a2desktop.logic.DayOffCountdown
import com.example.a2desktop.logic.TODAY_IS_OFF_NOTE
import com.example.a2desktop.logic.UNTIL_SUNDAY_NOTE
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.buildWorkSchedule
import com.example.a2desktop.logic.clockTimeText
import com.example.a2desktop.logic.automaticDayOff
import com.example.a2desktop.logic.countdownText
import com.example.a2desktop.logic.dayOffChipText
import com.example.a2desktop.logic.dayOffCountdown
import com.example.a2desktop.logic.dayOffDetail
import com.example.a2desktop.logic.dayOffHeadline
import com.example.a2desktop.logic.dayOffNote
import java.nio.file.Files
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The Day off countdown: which moment it counts to, from the work times the phone shares. The test rota is Mon–Thu at work and Fri–Sun off,
 * two weeks of it (Mon 9 – Sun 22 November 2026), all of it "read" by the phone.
 */
class DayOffCountdownTest {
    private val london = ZoneId.of("Europe/London")
    private fun nov(day: Int) = LocalDate.of(2026, 11, day)
    private fun at(day: Int, hour: Int, minute: Int = 0, second: Int = 0) = ZonedDateTime.of(2026, 11, day, hour, minute, second, 0, london)

    private fun shift(day: LocalDate) = LinkWorkShift(day.toEpochDay(), 9 * 60, 17 * 60)

    /** Mon 9 – Thu 12 and Mon 16 – Thu 19 at work; Fri 13 – Sun 15 and Fri 20 – Sun 22 off; every day from 9 to 22 read. */
    private val rota: WorkSchedule = buildWorkSchedule(
        listOf(9, 10, 11, 12, 16, 17, 18, 19).map { shift(nov(it)) },
        (9..22).map { nov(it).toEpochDay() },
    )

    private fun counting(now: ZonedDateTime, time: LocalTime = DEFAULT_DAY_OFF_TIME, schedule: WorkSchedule = rota) =
        assertIs<DayOffCountdown.Counting>(dayOffCountdown(schedule, now, time))

    // ---- which moment it counts to ----

    @Test fun theDefaultTimeIsHalfPastEight() {
        assertEquals(LocalTime.of(8, 30), DEFAULT_DAY_OFF_TIME)
    }

    @Test fun midWeekItCountsToHalfPastEightOnTheFirstDayOff() {
        val c = counting(at(11, 14, 0)) // Wednesday 14:00
        assertEquals(at(13, 8, 30), c.target, "Friday 13th, 08:30")
        assertEquals(42 * 60 + 30L, c.minutesLeft, "Wed 14:00 to Fri 08:30 is 42 h 30 min")
        assertFalse(c.todayIsOff)
    }

    @Test fun onTheFirstDayOffBeforeTheTimeItCountsToToday() {
        val c = counting(at(13, 7, 0))
        assertEquals(at(13, 8, 30), c.target)
        assertEquals(90L, c.minutesLeft)
        assertFalse(c.todayIsOff, "today is the day being counted to")
    }

    @Test fun onTheFirstDayOffAfterTheTimeItGoesOnToTheNextDaysOff() {
        val c = counting(at(13, 9, 0))
        assertEquals(at(20, 8, 30), c.target)
        assertTrue(c.todayIsOff, "you are already off: the panel says so")
    }

    @Test fun inTheMiddleOfDaysOffItDoesNotCountToTheNextDayOfTheSameRun() {
        val c = counting(at(14, 3, 0)) // Saturday, small hours: the run began on Friday
        assertEquals(at(20, 8, 30), c.target, "the next run, not Sunday")
        assertTrue(c.todayIsOff)
        assertEquals(at(20, 8, 30), counting(at(15, 23, 0)).target)
    }

    @Test fun theMomentItArrivesItMovesOnToTheNextRun() {
        assertEquals(1L, counting(at(13, 8, 29, 1)).minutesLeft)
        assertEquals(at(20, 8, 30), counting(at(13, 8, 30)).target, "exactly 08:30 is no longer ahead")
    }

    @Test fun theTimeLeftIsRoundedUpToWholeMinutes() {
        assertEquals(1L, counting(at(13, 8, 29, 59)).minutesLeft, "1 second left still reads 1 minute")
        assertEquals(2L, counting(at(13, 8, 28, 30)).minutesLeft, "1 min 30 s reads 2 minutes")
        assertEquals(1L, counting(at(13, 8, 29, 0)).minutesLeft, "exactly a minute")
        assertEquals(240L, counting(at(13, 4, 30, 0)).minutesLeft)
        assertEquals(240L, counting(at(13, 4, 30, 20)).minutesLeft, "3 h 59 min 40 s reads 4 hours")
    }

    @Test fun aDifferentTimeMovesTheTarget() {
        assertEquals(at(13, 7, 0), counting(at(11, 14, 0), LocalTime.of(7, 0)).target)
        val evening = counting(at(13, 9, 0), LocalTime.of(22, 0))
        assertEquals(at(13, 22, 0), evening.target, "22:00 on the 13th hasn't passed at 09:00")
        assertFalse(evening.todayIsOff)
    }

    @Test fun theClockChangeIsAccountedFor() {
        // Clocks go forward on Sunday 28 March 2027 (01:00 -> 02:00), so Sat 12:00 to Mon 08:30 is an hour less than the wall clock says.
        fun day(d: Int) = LocalDate.of(2027, 3, d)
        val schedule = buildWorkSchedule(
            listOf(27, 28).map { shift(day(it)) },
            (27..30).map { day(it).toEpochDay() },
        )
        val now = ZonedDateTime.of(2027, 3, 27, 12, 0, 0, 0, london)
        val c = assertIs<DayOffCountdown.Counting>(dayOffCountdown(schedule, now, LocalTime.of(8, 30)))
        assertEquals(ZonedDateTime.of(2027, 3, 29, 8, 30, 0, 0, london), c.target)
        assertEquals(43 * 60 + 30L, c.minutesLeft, "44 h 30 min on the wall clock, 43 h 30 min really")
    }

    // ---- nothing is guessed: no day off in the rota means Sunday, and it says so ----

    /** [dayOffCountdown] as the Sunday fallback: what it counts to, and that it was labelled as Sunday. */
    private fun sunday(schedule: WorkSchedule, now: ZonedDateTime, time: LocalTime = DEFAULT_DAY_OFF_TIME): DayOffCountdown.Counting {
        val c = assertIs<DayOffCountdown.Counting>(dayOffCountdown(schedule, now, time))
        assertEquals(CountdownKind.UNTIL_SUNDAY, c.kind, "no day off in the rota: counts to Sunday")
        assertEquals(DayOfWeek.SUNDAY, c.target.dayOfWeek)
        assertFalse(c.todayIsOff)
        return c
    }

    @Test fun withNoWorkTimesFromThePhoneItCountsToSunday() {
        val c = sunday(WorkSchedule.EMPTY, at(11, 14)) // Wednesday 14:00
        assertEquals(at(15, 8, 30), c.target)
        assertEquals(90 * 60 + 30L, c.minutesLeft, "Wed 14:00 to Sun 08:30 is 90 h 30 min")
        assertEquals(UNTIL_SUNDAY_NOTE, dayOffNote(c))
    }

    @Test fun aRotaWithNoDayOffAheadCountsToSundayToo() {
        assertEquals(at(22, 8, 30), sunday(rota, at(21, 12)).target, "the 20th's run has begun and the rota ends on the 22nd: Sunday the 22nd")
        assertEquals(ZonedDateTime.of(2026, 12, 6, 8, 30, 0, 0, london), sunday(rota, ZonedDateTime.of(2026, 12, 5, 12, 0, 0, 0, london)).target, "an old rota: nothing is made up for later, just Sunday")
    }

    @Test fun onASundayItCountsToTodayUntilTheTimePassesThenToNextSunday() {
        assertEquals(at(15, 8, 30), sunday(WorkSchedule.EMPTY, at(15, 7, 0)).target)
        assertEquals(90L, sunday(WorkSchedule.EMPTY, at(15, 7, 0)).minutesLeft)
        assertEquals(at(22, 8, 30), sunday(WorkSchedule.EMPTY, at(15, 8, 30)).target, "exactly 08:30 is no longer ahead")
        assertEquals(at(22, 8, 30), sunday(WorkSchedule.EMPTY, at(15, 9, 0)).target)
        assertEquals(at(15, 12, 0), sunday(WorkSchedule.EMPTY, at(15, 9, 0), LocalTime.NOON).target, "a later time of day is still ahead at 09:00")
    }

    @Test fun aDayThePhoneNeverReadIsNotADayOff() {
        // Only Mon 9 - Thu 12 are read: Friday isn't known to be off, so there is no day off to count to — Sunday it is.
        val partial = buildWorkSchedule(listOf(9, 10, 11, 12).map { shift(nov(it)) }, (9..12).map { nov(it).toEpochDay() })
        assertEquals(at(15, 8, 30), sunday(partial, at(10, 9)).target)
    }

    @Test fun aHoleInTheMiddleOfTheRotaIsNotADayOffAndStartsNothing() {
        // Fri 13 was never read (the hole), Sat 14 and Sun 15 were read as off. Friday isn't known to be off, and Saturday only follows an
        // unknown day, not a day's work — so neither starts a run, and the next real one is Friday 20th.
        val covered = (9..12) + (14..22)
        val withHole = buildWorkSchedule(listOf(9, 10, 11, 12, 16, 17, 18, 19).map { shift(nov(it)) }, covered.map { nov(it).toEpochDay() })
        assertEquals(at(20, 8, 30), counting(at(11, 14, 0), schedule = withHole).target)
    }

    @Test fun aRunWhosePreviousDayIsUnknownIsNotCountedAsAStart() {
        // The rota is read from Fri 13 on: whether Thursday was a work day isn't known, so Friday isn't taken as the start of a run.
        val fromFriday = buildWorkSchedule(listOf(16, 17, 18, 19).map { shift(nov(it)) }, (13..22).map { nov(it).toEpochDay() })
        assertEquals(at(20, 8, 30), counting(at(12, 20, 0), schedule = fromFriday).target)
    }

    @Test fun aRotaWithEveryDayOffAndNoShiftsHasNoRunStart() {
        val allOff = buildWorkSchedule(emptyList(), (9..22).map { nov(it).toEpochDay() })
        assertEquals(at(15, 8, 30), sunday(allOff, at(11, 9)).target)
    }

    // ---- a date and time picked by hand ----

    @Test fun aPickedDateIsCountedToAtTheChosenTimeAndBeatsTheRota() {
        val c = assertIs<DayOffCountdown.Counting>(dayOffCountdown(rota, at(11, 14), LocalTime.of(8, 30), picked = nov(14)))
        assertEquals(CountdownKind.PICKED_DATE, c.kind)
        assertEquals(at(14, 8, 30), c.target, "Saturday 14th, not Friday 13th")
        assertEquals(66 * 60 + 30L, c.minutesLeft, "Wed 14:00 to Sat 08:30 is 66 h 30 min")
        assertFalse(c.todayIsOff)
        assertNull(dayOffNote(c), "a picked date needs no note under the countdown: the card says what it counts to, and the button shows it is picked")
        // The same pick with no rota at all still counts to it.
        assertEquals(at(14, 8, 30), assertIs<DayOffCountdown.Counting>(dayOffCountdown(WorkSchedule.EMPTY, at(11, 14), LocalTime.of(8, 30), picked = nov(14))).target)
    }

    @Test fun aPickedMomentLaterTodayIsCountedTo() {
        val c = assertIs<DayOffCountdown.Counting>(dayOffCountdown(rota, at(11, 14, 0), LocalTime.of(20, 0), picked = nov(11)))
        assertEquals(at(11, 20, 0), c.target)
        assertEquals(360L, c.minutesLeft)
    }

    @Test fun aPickedMomentThatHasGoneByIsSaidSoAndNothingIsCountedInsteadOfGuessing() {
        val earlierToday = assertIs<DayOffCountdown.PickedPassed>(dayOffCountdown(rota, at(11, 14, 0), LocalTime.of(8, 30), picked = nov(11)))
        assertEquals(at(11, 8, 30), earlierToday.target)
        assertIs<DayOffCountdown.PickedPassed>(dayOffCountdown(rota, at(11, 14, 0), LocalTime.of(8, 30), picked = nov(10)))
        assertIs<DayOffCountdown.PickedPassed>(dayOffCountdown(rota, at(14, 8, 30), LocalTime.of(8, 30), picked = nov(14)), "the moment itself is no longer ahead")
        assertIs<DayOffCountdown.Counting>(dayOffCountdown(rota, at(14, 8, 29, 59), LocalTime.of(8, 30), picked = nov(14)), "one second before it, it is still ahead")
    }

    @Test fun aPickedDateRespectsTheClockChange() {
        // Clocks go forward on Sunday 28 March 2027 (01:00 -> 02:00): Sat 27th 12:00 to Sun 28th 12:00 is 23 hours, not 24.
        val now = ZonedDateTime.of(2027, 3, 27, 12, 0, 0, 0, london)
        val c = assertIs<DayOffCountdown.Counting>(dayOffCountdown(WorkSchedule.EMPTY, now, LocalTime.NOON, picked = LocalDate.of(2027, 3, 28)))
        assertEquals(23 * 60L, c.minutesLeft)
    }

    // ---- the words ----

    @Test fun hoursAndMinutesAreSaidTheWayThePanelShowsThem() {
        assertEquals("Now", countdownText(0))
        assertEquals("Now", countdownText(-5))
        assertEquals("1 minute", countdownText(1))
        assertEquals("20 minutes", countdownText(20))
        assertEquals("1 hour", countdownText(60))
        assertEquals("1 hour 1 minute", countdownText(61))
        assertEquals("4 hours 20 minutes", countdownText(260))
        assertEquals("42 hours 30 minutes", countdownText(42 * 60 + 30))
        assertEquals("3 hours", countdownText(180))
    }

    @Test fun theAutomaticDayIsTheFirstDayOffWhateverIsPickedAndSundayWhenThereIsNone() {
        assertEquals(nov(13), automaticDayOff(rota, at(11, 14, 0), DEFAULT_DAY_OFF_TIME), "Wednesday: Friday 13th, where the 👾 sits")
        assertEquals(nov(13), automaticDayOff(rota, at(13, 7, 0), DEFAULT_DAY_OFF_TIME), "on the first day off before the time: today")
        assertEquals(nov(20), automaticDayOff(rota, at(13, 9, 0), DEFAULT_DAY_OFF_TIME), "already off, the time gone: the next run, Fri 20")
        assertEquals(nov(15), automaticDayOff(WorkSchedule.EMPTY, at(11, 14, 0), DEFAULT_DAY_OFF_TIME), "no work times: the next Sunday")
        // Picking a date doesn't move it — it is a function of the work times and the time of day, never of a pick.
        val picked = assertIs<DayOffCountdown.Counting>(dayOffCountdown(rota, at(11, 14, 0), DEFAULT_DAY_OFF_TIME, picked = nov(20)))
        assertEquals(nov(20), picked.target.toLocalDate())
        assertEquals(nov(13), automaticDayOff(rota, at(11, 14, 0), DEFAULT_DAY_OFF_TIME))
    }

    @Test fun theHeadlineAndDetailSayWhatTheyCountToOrThatItHasPassed() {
        val c = counting(at(11, 14, 0))
        assertEquals("42 hours 30 minutes", dayOffHeadline(c))
        assertEquals("until Friday 13 November at 08:30", dayOffDetail(c))
        assertNull(dayOffNote(c), "the usual case needs no note")
        val passed = DayOffCountdown.PickedPassed(at(10, 8, 30))
        assertEquals("That time has passed", dayOffHeadline(passed))
        assertTrue(dayOffDetail(passed).contains("Tue 10 Nov at 08:30"))
        assertEquals(TODAY_IS_OFF_NOTE, dayOffNote(counting(at(13, 9, 0))), "already off: says so")
    }

    @Test fun aTimeIsShownWithTwoDigitsEach() {
        assertEquals("08:30", clockTimeText(LocalTime.of(8, 30)))
        assertEquals("00:05", clockTimeText(LocalTime.of(0, 5)))
        assertEquals("19:45", clockTimeText(LocalTime.of(19, 45)))
    }

    // ---- the setting ----

    @Test fun theSettingStartsAtHalfPastEightAndKeepsWhatItIsChangedTo() {
        val file = Files.createTempDirectory("a2-dayoff").resolve("day-off-timer.json").toFile()
        val store = DayOffTimerStore(file)
        assertEquals(LocalTime.of(8, 30), store.time)
        assertFalse(file.exists(), "nothing is written until it is changed")
        store.changeTime(LocalTime.of(7, 45, 59))
        assertEquals(LocalTime.of(7, 45), store.time, "to the minute")
        assertEquals(LocalTime.of(7, 45), DayOffTimerStore(file).time, "kept for next time")
        assertTrue(file.readText().contains("07:45"))
    }

    @Test fun anUnreadableFileMeansTheDefaultNotACrash() {
        val dir = Files.createTempDirectory("a2-dayoff").toFile()
        listOf("", "not json", """{"time":"banana"}""", """{"time":"25:99"}""", """{"other":1}""").forEach { text ->
            val file = dir.resolve("t.json").also { it.writeText(text) }
            assertEquals(DEFAULT_DAY_OFF_TIME, DayOffTimerStore(file).time, "file: $text")
        }
        assertEquals(DEFAULT_DAY_OFF_TIME, DayOffTimerStore(dir.resolve("missing.json")).time)
    }

    @Test fun aMemoryOnlyStoreWritesNothing() {
        val store = DayOffTimerStore(null)
        store.changeTime(LocalTime.of(6, 15))
        assertEquals(LocalTime.of(6, 15), store.time)
        store.pick(nov(20), LocalTime.of(7, 0))
        assertEquals(nov(20), store.pickedDate)
    }

    @Test fun aPickedDateAndItsTimeAreKeptUntilUseAutomaticGoesBack() {
        val file = Files.createTempDirectory("a2-dayoff").resolve("day-off-timer.json").toFile()
        val store = DayOffTimerStore(file)
        assertNull(store.pickedDate, "nothing picked until the user picks")
        store.pick(nov(21), LocalTime.of(14, 5, 59))
        assertEquals(nov(21), store.pickedDate)
        assertEquals(LocalTime.of(14, 5), store.time, "the pick brings its time with it, to the minute")
        val again = DayOffTimerStore(file)
        assertEquals(nov(21), again.pickedDate, "kept for next time")
        assertEquals(LocalTime.of(14, 5), again.time)
        again.useAutomatic()
        assertNull(again.pickedDate)
        assertEquals(LocalTime.of(14, 5), again.time, "the time stays when it goes back to automatic")
        val last = DayOffTimerStore(file)
        assertNull(last.pickedDate, "and the going back is kept too")
        assertEquals(LocalTime.of(14, 5), last.time)
    }

    @Test fun anOldFileWithNoPickedDateOrAnUnreadableOneMeansNothingPicked() {
        val dir = Files.createTempDirectory("a2-dayoff").toFile()
        listOf("""{"time":"07:45"}""", """{"time":"07:45","picked":"banana"}""", """{"time":"07:45","picked":"2026-13-45"}""", """{"time":"07:45","picked":null}""").forEach { text ->
            val store = DayOffTimerStore(dir.resolve("t.json").also { it.writeText(text) })
            assertNull(store.pickedDate, "file: $text")
            assertEquals(LocalTime.of(7, 45), store.time, "file: $text")
        }
    }

    // ---- the chip on the Habits card (2026-11-29) ----

    @Test fun theChipSaysWholeHoursAndMinutesAndOnlyMinutesUnderAnHour() {
        fun chip(now: ZonedDateTime, picked: LocalDate? = null, time: LocalTime = DEFAULT_DAY_OFF_TIME) = dayOffChipText(dayOffCountdown(rota, now, time, picked))
        assertEquals("42h 30m", chip(at(11, 14)), "Wed 14:00 to Fri 08:30")
        assertEquals("42h 29m", chip(at(11, 14, 1)), "a minute later")
        assertEquals("42h 30m", chip(at(11, 14, 0, 30)), "half a minute later is still 42 h 30 m (rounded up)")
        assertEquals("1h 00m", chip(at(13, 7, 30)), "a whole hour left keeps its zero minutes")
        assertEquals("42m", chip(at(13, 7, 48)), "under an hour: just the minutes")
        assertEquals("1m", chip(at(13, 8, 29, 1)), "a second short of the moment is a whole minute, never 0m")
    }

    @Test fun theChipSaysNowAtTheMomentAndPassedForAPickedMomentThatHasGone() {
        fun chip(now: ZonedDateTime, picked: LocalDate) = dayOffChipText(dayOffCountdown(rota, now, DEFAULT_DAY_OFF_TIME, picked))
        assertEquals("passed", chip(at(11, 14), nov(10)), "a picked day that went by")
        assertEquals("passed", chip(at(13, 8, 30), nov(13)), "the moment itself arriving ends the count: it has passed")
        assertEquals("1m", chip(at(13, 8, 29), nov(13)))
    }

    @Test fun theChipCountsToThePickedDayAtTheTimeSet() {
        assertEquals("7h 30m", dayOffChipText(dayOffCountdown(rota, at(11, 14), LocalTime.of(21, 30), nov(11))), "tonight at 21:30")
        assertEquals("162h 30m", dayOffChipText(dayOffCountdown(rota, at(11, 14), LocalTime.of(8, 30), nov(18))), "past a week of hours is still hours")
    }
}
