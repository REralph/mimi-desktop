package com.example.a2desktop

import com.example.a2desktop.data.CopyDataStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.link.LinkHabit
import com.example.a2desktop.link.LinkHabitLog
import com.example.a2desktop.link.LinkSnapshot
import com.example.a2desktop.logic.CopyDataInput
import com.example.a2desktop.logic.DEFAULT_COPY_PROMPT
import com.example.a2desktop.logic.buildDataOnly
import com.example.a2desktop.logic.buildPromptWithData
import com.example.a2desktop.model.CalendarEvent
import com.example.a2desktop.model.ExerciseSet
import com.example.a2desktop.model.Habit
import com.example.a2desktop.model.HabitDisplayValue
import com.example.a2desktop.model.LoggedExercise
import com.example.a2desktop.model.WorkoutSession
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Settings → Copy data (2026-12-01): the text the PC copies is the phone's own "Copy data" / "Copy with prompt and data" text, in its shortest form, made from what the PC holds.
 */
class InsightsPromptTest {
    private val today = LocalDate.of(2026, 12, 1)
    private fun d(s: String) = LocalDate.parse(s)

    private val streak = Habit(id = 1, emoji = "🔥", name = "Daily streak", colorArgb = 0, isStreak = true, displayValues = setOf(HabitDisplayValue.STREAK, HabitDisplayValue.TOTAL))
    private val sweets = Habit(id = 2, emoji = "🍬", name = "Sweets", colorArgb = 0, breaksStreakOfHabitId = 1)
    private val gym = Habit(id = 3, emoji = "🏋️", name = "Gym", colorArgb = 0, linkedToCalendar = false)

    /** Streak counts for every day from 20 Nov to today except the 25th (sweets that day); gym on two days. */
    private val days: Map<LocalDate, Set<Long>> = buildMap {
        var day = d("2026-11-20")
        while (!day.isAfter(today)) {
            put(day, if (day == d("2026-11-25")) setOf(2L) else setOf(1L))
            day = day.plusDays(1)
        }
        put(d("2026-11-22"), setOf(1L, 3L))
        put(d("2026-11-29"), setOf(1L, 3L))
    }

    private val events = listOf(
        CalendarEvent(1, d("2026-12-03"), "Dentist", "09:30"),
        CalendarEvent(2, d("2026-11-28"), "Birthday", null),
        CalendarEvent(3, d("2026-12-03"), "Gym class", "18:00"),
    )

    private val sessions = listOf(
        WorkoutSession(1, d("2026-11-20"), "Push", null, listOf(LoggedExercise("Bench", listOf(ExerciseSet(8, 30.0), ExerciseSet(8, 30.0), ExerciseSet(6, 32.5)), plannedSets = "3×8"))),
        WorkoutSession(2, d("2026-11-27"), "Push", null, listOf(LoggedExercise("Bench", listOf(ExerciseSet(8, 32.5), ExerciseSet(8, 32.5), ExerciseSet(8, 32.5)), notes = "felt good"))),
        WorkoutSession(3, d("2026-11-29"), null, null, emptyList(), runSummary = "5 km • 25:00 • 5:00/km"),
    )

    private fun input(habits: List<Habit> = listOf(streak, sweets, gym)) = CopyDataInput(today, habits, days, events, sessions)

    // ---- Copy data: the data alone ----

    @Test fun theDataAloneHasTheNumberedSectionsAndNoPrompt() {
        val text = buildDataOnly(input())
        assertFalse(text.contains("1. AI Prompt"), "no prompt in the data-only copy")
        assertFalse(text.contains("You are analysing"), text)
        assertTrue(text.startsWith("2. Calendar Habit Data"), text.take(80))
        val order = listOf("2. Calendar Habit Data", "3. Habit Summary", "5. Events", "6. Gym Workout Data").map { text.indexOf(it) }
        assertTrue(order.all { it >= 0 } && order == order.sorted(), "the sections come in the phone's order: $order")
        assertFalse(text.contains("4. Habit Notes") || text.contains("7. Mobility"), "the two sections the PC has no data for are not there")
    }

    @Test fun everyHabitsRecordedDatesAreOneLineEachInTheShortestForm() {
        val text = buildDataOnly(input())
        val sorted = days.filterValues { 1L in it }.keys.sorted().joinToString(", ")
        assertTrue(text.contains("🔥 Daily streak\n$sorted\n"), "Streak's days (the streak habit derived, the 25th missing) on ONE line")
        assertFalse(sorted.contains("2026-11-25"))
        assertTrue(text.contains("🍬 Sweets\n2026-11-25\n"), text)
        assertTrue(text.contains("🏋️ Gym\n2026-11-22, 2026-11-29\n"), text)
    }

    @Test fun aHabitNeverRecordedSaysSo() {
        val text = buildDataOnly(input(listOf(streak, Habit(id = 9, emoji = "📖", name = "Reading", colorArgb = 0))))
        assertTrue(text.contains("📖 Reading\nNever recorded.\n"), text)
        assertTrue(text.contains("📖 Reading — Never recorded • Total: 0"), text)
    }

    @Test fun theSummaryHasAStreakForTheStreakHabitAndLastTimeAndTotalForTheRest() {
        val text = buildDataOnly(input())
        assertTrue(text.contains("🔥 Daily streak — Current streak: 6 day(s) • Total: 11"), "the 26th to the 1st is a streak of 6; 12 days less the 25th is 11")
        assertTrue(text.contains("🍬 Sweets — Last time: 6 days ago • Total: 1"), text)
        assertTrue(text.contains("🏋️ Gym — Last time: 2 days ago • Total: 2"), text)
    }

    @Test fun progressFiguresAppearOnlyForTheHabitsThatShowThem() {
        val withGoal = streak.copy(displayValues = setOf(HabitDisplayValue.TWO_WEEK_PROGRESS, HabitDisplayValue.NINETY_DAY_PROGRESS))
        val text = buildDataOnly(input(listOf(withGoal, sweets, gym)))
        assertTrue(text.contains("🔥 Daily streak — Current streak: 6 day(s) • Total: 11 • 2 Week: 6/14 • 8 days remaining • 90 Day: 6/90 • 84 days remaining"), text)
        assertFalse(text.lines().first { it.startsWith("🏋️ Gym —") }.contains("2 Week"))
    }

    @Test fun eventsAreMostRecentFirstWithTheirTimeWhenTheyHaveOne() {
        val lines = buildDataOnly(input()).substringAfter("5. Events\n").substringBefore("\n\n6. Gym Workout Data").lines()
        assertEquals(listOf("2026-12-03 18:00 — Gym class", "2026-12-03 09:30 — Dentist", "2026-11-28 — Birthday"), lines)
    }

    @Test fun workoutsListEachSetsWeightThePreviousWeightAndTheNotes() {
        val text = buildDataOnly(input())
        val gymPart = text.substringAfter("6. Gym Workout Data\n")
        assertEquals(
            "\n2026-11-29\nRun — 5 km • 25:00 • 5:00/km\n" +
                "\n2026-11-27 — Push\nBench — Weight 32.5 × 32.5 × 32.5 — Previous Weight 30 × 30 × 32.5\n  Notes: felt good\n" +
                "\n2026-11-20 — Push\nBench — Weight 30 × 30 × 32.5 — 3×8 — Previous Weight —",
            gymPart.trimEnd(),
        )
    }

    @Test fun withNothingRecordedEverySectionSaysSo() {
        val text = buildDataOnly(CopyDataInput(today, emptyList(), emptyMap(), emptyList(), emptyList()))
        assertEquals(
            listOf(
                "2. Calendar Habit Data", "No habits configured yet.", "",
                "3. Habit Summary", "No habits configured yet.", "",
                "5. Events", "No events recorded.", "",
                "6. Gym Workout Data", "No workout sessions recorded yet.",
            ).joinToString("\n"),
            text,
        )
    }

    // ---- Copy with prompt and data ----

    @Test fun theCopyWithAPromptStartsWithTheInstructionsThenTheRequestThenTheSameData() {
        val data = input()
        val text = buildPromptWithData(data, "Is my sleep getting better?")
        assertTrue(text.startsWith("1. AI Prompt\nYou are analysing my personal habit and workout tracking data."), text.take(120))
        assertTrue(text.contains("🔥 Daily streak (Streak habit)"), "the streak habit gets its own paragraph")
        assertTrue(text.contains("Every other habit (🍬 Sweets, 🏋️ Gym)"), text)
        assertTrue(text.contains("\n\nMy specific request: Is my sleep getting better?\n"), "the request comes after the instructions")
        assertTrue(text.indexOf("My specific request:") < text.indexOf("2. Calendar Habit Data"), "and before the data")
        assertTrue(text.trim().endsWith(buildDataOnly(data)), "the data is exactly what the data-only copy has")
        assertTrue(text.contains("Overall Weekly Status") && text.contains("Workout Analysis") && text.contains("Habit + Workout Correlation"))
    }

    @Test fun aBlankRequestIsLeftOut() {
        assertFalse(buildPromptWithData(input(), "   ").contains("My specific request"))
    }

    @Test fun theDefaultRequestIsThePhonesDefault() {
        assertTrue(DEFAULT_COPY_PROMPT.startsWith("Analyse my habits this week. Tell me directly what is improving"))
        assertEquals(DEFAULT_COPY_PROMPT, CopyDataStore(null).prompt)
    }

    // ---- made from the store: the streak habit derived the way the Calendar shows it ----

    @Test fun theStoresCopyHasTheStreakDaysTheCalendarDerivesAndNothingAfterToday() {
        val store = DesktopStore(today)
        store.applySnapshot(
            LinkSnapshot(
                generatedAtMillis = 0, todayEpochDay = today.toEpochDay(), deviceName = "Test", earliestTrackedEpochDay = d("2026-11-28").toEpochDay(),
                habits = listOf(
                    LinkHabit(1, "🔥", "Daily streak", "", 0, isStreakHabit = true, linkedToCalendar = false, showInInformation = true, sortOrder = 0, displayValues = listOf("STREAK")),
                    LinkHabit(2, "🍬", "Sweets", "sweets", 0, isStreakHabit = false, breaksStreakOfHabitId = 1, linkedToCalendar = true, showInInformation = true, sortOrder = 1, displayValues = listOf("LAST_TIME")),
                ),
                habitLogs = listOf(LinkHabitLog(2, listOf(d("2026-11-29").toEpochDay(), d("2026-12-05").toEpochDay()))),
            ),
        )
        val text = buildDataOnly(store.copyDataInput())
        assertTrue(text.contains("🔥 Daily streak\n2026-11-28, 2026-11-30, 2026-12-01\n"), "the 28th, then the sweets day (the 29th) breaks it, then the 30th and today: $text")
        assertTrue(text.contains("🍬 Sweets\n2026-11-29\n"), "a record dated after today (the 5th) is not in the copy: $text")
        assertTrue(text.contains("🔥 Daily streak — Current streak: 2 day(s) • Total: 3"), text)
        assertEquals(listOf(1L, 2L), store.copyDataInput().habits.map { it.id }, "the phone's order")
        assertEquals("sweets", store.copyDataInput().habits[1].nickname, "the phone's nickname travels with the habit")
    }

    // ---- the request is kept ----

    @Test fun theRequestIsKeptInAFileAndComesBack() {
        val file = File(Files.createTempDirectory("a2-copy-data").toFile(), "copy-data.json")
        val first = CopyDataStore(file)
        assertEquals(DEFAULT_COPY_PROMPT, first.prompt)
        first.savePrompt("Compare this week with last week.")
        assertEquals("Compare this week with last week.", CopyDataStore(file).prompt, "kept as it is typed")
        first.savePrompt("")
        assertEquals("", CopyDataStore(file).prompt, "a blank request is allowed and kept (it is not put back to the default)")
    }

    @Test fun anUnreadableFileJustMeansTheDefault() {
        val file = File(Files.createTempDirectory("a2-copy-data-bad").toFile(), "copy-data.json").also { it.writeText("not json at all") }
        assertEquals(DEFAULT_COPY_PROMPT, CopyDataStore(file).prompt)
    }
}
