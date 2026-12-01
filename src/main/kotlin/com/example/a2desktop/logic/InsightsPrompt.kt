package com.example.a2desktop.logic

import com.example.a2desktop.model.CalendarEvent
import com.example.a2desktop.model.Habit
import com.example.a2desktop.model.HabitDisplayValue
import com.example.a2desktop.model.LoggedExercise
import com.example.a2desktop.model.WorkoutSession
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// What Settings -> Copy data puts on the clipboard (2026-12-01): the habit data the phone's menu copies ("Copy data" and "Copy with prompt and data"), made from what this PC holds — the habits, the days each was
// recorded, the events and the workouts the phone sent. A PORT of the phone project's ui/insights/InsightsPrompt.kt in its shortest form (the phone's COMPACT format: every habit's dates on ONE line): the same numbered
// sections and wording, and the four analysis texts and the habit-by-habit instructions are the phone's WORD FOR WORD (the interop test fails if they ever differ). Two of the phone's sections are not here because the
// PC has no data for them: 4. Habit Notes (off by default on the phone too) and 7. Mobility. Plain functions of plain data, unit-tested.

private const val GENERAL_INSTRUCTIONS = """
You are analysing my personal habit and workout tracking data. Follow these rules for the whole response:
- Give direct answers — do not hedge or pad with disclaimers.
- Keep the response concise and focused on useful information.
- Analyse the numbers and dates in the Calendar Habit Data, Habit Summary and Gym Workout Data sections rather than simply repeating them back to me.
- Compare the current week with previous weeks wherever the data allows it.
- Identify concrete improvements and negative trends, not just current totals.
- Consider all of my habits together, not in isolation — a change in one often relates to another.
- Explain relevant evidence-based effects on the body and mind, distinguishing established evidence from speculation.
- Give practical next steps.
- Never invent dates, amounts, frequency or effects that aren't in the data below — if there isn't enough information for a meaningful assessment, say exactly: "Not enough data to determine."

A habit's day only counts for its streak if it was explicitly recorded — an unrecorded day breaks the streak exactly the same as a day where one of that habit's configured "breaking" habits was recorded, and the streak isn't assumed to continue just because time has passed with nothing logged. Use the Habit Summary's streak figures as the source of truth rather than estimating them. You have been given the actual recorded dates for everything, not just pre-calculated "days ago" figures — recalculate any day-count yourself from today's date and the actual dates so it can't go stale.
"""

private const val WORKOUT_ANALYSIS_INSTRUCTIONS = """
Workout Analysis
Compare workouts across dates rather than simply listing them. Analyse: weight progression; rep progression; set progression; training frequency; training volume; rest periods; exercise frequency; whether performance is improving or declining; possible plateaus; changes in workout structure; whether an exercise should be replaced or modified; whether more or less volume may be appropriate; and whether recovery appears sufficient based on the recorded training pattern.
For example, if Bench Press was previously 24 kg × 8 and is now 30 kg × 8, identify this as an increase in training load and assess the progression in context with the rest of the workout history. Do not assume an increase in weight automatically means better progress — also consider reps, sets, technique/notes if recorded, rest periods and consistency.
"""

private const val CORRELATION_INSTRUCTIONS = """
Habit + Workout Correlation
Compare the habit dates against the workout dates and identify patterns such as: how a habit's use relates to the workout performance that follows it; whether a longer streak on the Streak habit relates to training consistency; whether a streak on a habit that breaks it relates to workout frequency or performance; or whether a habit's use relates to training on the days after it. Present these strictly as correlations or patterns, never as proven cause-and-effect. If there isn't enough data to identify a meaningful relationship, say exactly: "Not enough data to determine."
"""

private const val WEEKLY_STATUS_INSTRUCTIONS = """
Overall Weekly Status
After analysing everything above, close with a very short overall summary in exactly this format:

This Week
Improving: [what is improving]
Concern: [most important negative pattern, if any]
Body / Mind: [brief evidence-based summary]
Next: [most important action]

Combine the different habits when judging the overall week — recognise, where the data supports it, things like: streaks getting longer, a habit becoming less frequent, breaks becoming longer, multiple habits improving at once, a negative habit becoming more frequent, or training/gym consistency changing alongside the habits.

Then give me: direct answers; important trends; progression; problems; improvements; habit/workout relationships; and what I should do next. Be quick and direct — do not repeat the entire dataset back to me and do not give a long generic health lecture. Use the actual recorded dates and data above, never invented or estimated information.
"""

/** The request the copy starts with until it is edited (the pencil) — the phone's default, word for word. */
const val DEFAULT_COPY_PROMPT =
    "Analyse my habits this week. Tell me directly what is improving, what is getting worse, " +
        "what is happening based on my current streaks and usage, and what I should do next."

/**
 * Everything a copy is made from: the habits (in the phone's order), every day each counts for up to [today] — the streak habit derived the way the Calendar shows it — the events and the workouts.
 */
data class CopyDataInput(
    val today: LocalDate,
    val habits: List<Habit>,
    val habitsByDate: Map<LocalDate, Set<Long>>,
    val events: List<CalendarEvent>,
    val sessions: List<WorkoutSession>,
)

private fun matchesAny(habit: Habit, vararg keywords: String): Boolean {
    val haystack = "${habit.name} ${habit.nickname}".lowercase()
    return keywords.any { haystack.contains(it) }
}

/**
 * "Copy with prompt and data": "1. AI Prompt" (the analysis instructions, then the user's own [request] — the pencil's text, left out when blank), followed by [buildDataOnly]'s sections. No network, no key:
 * only text put together from what is on screen.
 */
fun buildPromptWithData(input: CopyDataInput, request: String): String = buildString {
    appendLine("1. AI Prompt")
    append(buildAnalysisInstructions(input.habits).trim())
    appendLine()
    appendLine()
    if (request.isNotBlank()) appendLine("My specific request: ${request.trim()}")
    append(buildDataSections(input))
}

/** "Copy data": exactly the data sections [buildPromptWithData] uses, just without "1. AI Prompt" — one function builds both, so the two can never become two different formats. */
fun buildDataOnly(input: CopyDataInput): String = buildDataSections(input).trim()

private fun buildDataSections(input: CopyDataInput): String = buildString {
    appendLine()
    appendLine("2. Calendar Habit Data")
    append(buildCalendarHabitDataSection(input.habits, input.habitsByDate))

    appendLine()
    appendLine("3. Habit Summary")
    append(buildHabitSummarySection(input.habits, input.habitsByDate, input.today))

    appendLine()
    appendLine("5. Events")
    append(buildEventsSection(input.events))

    appendLine()
    appendLine("6. Gym Workout Data")
    append(buildGymWorkoutDataSection(input.sessions))
}

/** Every day [habit] counts for, oldest first. */
private fun datesOf(habit: Habit, habitsByDate: Map<LocalDate, Set<Long>>): List<LocalDate> = habitsByDate.filterValues { habit.id in it }.keys.sorted()

/** Every habit, with every exact date it was recorded on, in one comma-separated line (not a calculated "days ago" figure) — the raw data the Habit Summary and any AI analysis are worked out from. */
private fun buildCalendarHabitDataSection(habits: List<Habit>, habitsByDate: Map<LocalDate, Set<Long>>): String = buildString {
    if (habits.isEmpty()) {
        appendLine("No habits configured yet.")
        return@buildString
    }
    habits.forEach { habit ->
        appendLine()
        appendLine("${habit.emoji} ${habit.name}")
        val dates = datesOf(habit, habitsByDate)
        if (dates.isEmpty()) appendLine("Never recorded.") else appendLine(dates.joinToString(", "))
    }
}

/**
 * One compact line per habit — current streak or last-time, Total (its configured period), and (where the habit has the display value switched on) 2 Week / 90 Day Progress and Goal Progress — worked out from the dates
 * above with the same functions the Information card uses ([totalForPeriod], [goalElapsedDays], [goalProgress]), so these figures can't drift from what the Calendar shows.
 */
private fun buildHabitSummarySection(habits: List<Habit>, habitsByDate: Map<LocalDate, Set<Long>>, today: LocalDate): String = buildString {
    if (habits.isEmpty()) {
        appendLine("No habits configured yet.")
        return@buildString
    }
    habits.forEach { habit ->
        val dates = datesOf(habit, habitsByDate)
        val total = totalForPeriod(dates, today, habit.totalPeriodMonths)
        val lastDate = dates.maxOrNull()
        val streakDays = if (habit.isStreak) {
            val breakingIds = habits.streakConflictingIds(habit.id)
            val streaks = computeHabitStreaks(habitsByDate, habit.id, breakingIds)
            currentHabitStreakLength(streaks, habitsByDate, habit.id, breakingIds)
        } else {
            null
        }

        val summary = if (habit.isStreak) {
            "Current streak: $streakDays day(s) • Total: $total"
        } else {
            val lastText = if (lastDate == null) {
                "Never recorded"
            } else {
                val daysAgo = ChronoUnit.DAYS.between(lastDate, today)
                "Last time: " + if (daysAgo == 1L) "1 day ago" else "$daysAgo days ago"
            }
            "$lastText • Total: $total"
        }

        val extras = mutableListOf<String>()
        if (HabitDisplayValue.TWO_WEEK_PROGRESS in habit.displayValues) extras += goalProgress("2 Week", 14, streakDays ?: 0)
        if (HabitDisplayValue.NINETY_DAY_PROGRESS in habit.displayValues) extras += goalProgress("90 Day", 90, streakDays ?: 0)
        if (HabitDisplayValue.GOAL_PROGRESS in habit.displayValues) {
            val elapsed = goalElapsedDays(habit.goalStartMode, habit.goalStartDateEpochDay, streakDays ?: 0, lastDate, today)
            val completionDate = habit.goalCompletionDateEpochDay?.let(LocalDate::ofEpochDay)
            extras += if (elapsed == null) "Goal: Not started" else goalDisplaySegment(elapsed, habit.goalDurationDays, completionDate, today)
        }

        val extraText = if (extras.isEmpty()) "" else " • " + extras.joinToString(" • ")
        appendLine("${habit.emoji} ${habit.name} — $summary$extraText")
    }
}

/** Every event the phone sent, most recent first: date, start time where set, title. (The phone's own copy also has an end time and a description; the PC isn't sent those.) */
private fun buildEventsSection(events: List<CalendarEvent>): String = buildString {
    val sorted = events.sortedWith(compareByDescending<CalendarEvent> { it.date }.thenByDescending { it.time ?: "" })
    if (sorted.isEmpty()) {
        appendLine("No events recorded.")
        return@buildString
    }
    sorted.forEach { event ->
        appendLine("${event.date}" + (event.time?.let { " $it" } ?: "") + " — ${event.title}")
    }
}

/** A weight the way the phone writes it: "30", "32.5". */
private fun weightText(weight: Double): String = if (weight == Math.rint(weight)) weight.toLong().toString() else weight.toString()

/** The weight of every set of an exercise, in order: "30 × 30 × 32.5" ("?" for a set with no weight). */
private fun setsSeries(exercise: LoggedExercise): String = exercise.sets.joinToString(" × ") { set -> set.weightKg?.let(::weightText) ?: "?" }

/**
 * Every workout, most recent first. A strength day lists each exercise's weight for every set, its planned sets, and the weight it was last time — looked up from the same list, so the AI doesn't have to scan the history for
 * it. A run lists its distance, time and pace. (The phone's own copy also has the rest time and "New Weight"; the PC isn't sent those.)
 */
private fun buildGymWorkoutDataSection(sessions: List<WorkoutSession>): String = buildString {
    val newestFirst = sessions.sortedWith(compareByDescending<WorkoutSession> { it.date }.thenByDescending { it.id })
    if (newestFirst.isEmpty()) {
        appendLine("No workout sessions recorded yet.")
        return@buildString
    }
    newestFirst.forEach { session ->
        appendLine()
        appendLine("${session.date}" + (session.label?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""))
        val run = session.runSummary
        when {
            run != null -> appendLine("Run — $run")
            session.exercises.isEmpty() -> appendLine("(no exercises logged)")
            else -> session.exercises.forEach { e ->
                val weight = if (e.sets.isNotEmpty()) setsSeries(e) else e.plannedWeight.ifBlank { "?" }
                val previous = previousExerciseFor(newestFirst, e.name, session)
                val previousText = previous?.let { p -> if (p.sets.isNotEmpty()) setsSeries(p) else p.plannedWeight.ifBlank { null } }

                val parts = mutableListOf("Weight $weight")
                if (e.plannedSets.isNotBlank()) parts += e.plannedSets
                parts += "Previous Weight " + (previousText ?: "—")
                appendLine("${e.name} — ${parts.joinToString(" — ")}")
                if (e.notes.isNotBlank()) appendLine("  Notes: ${e.notes}")
            }
        }
    }
}

/** The most recent earlier (or same-day, other) workout's exercise of this name — the phone's own lookup, over the list already in hand. [newestFirst] is sorted newest first. */
private fun previousExerciseFor(newestFirst: List<WorkoutSession>, exerciseName: String, current: WorkoutSession): LoggedExercise? =
    newestFirst
        .filter { it.id != current.id && !it.date.isAfter(current.date) }
        .firstNotNullOfOrNull { s -> s.exercises.firstOrNull { e -> e.name == exerciseName } }

/**
 * Builds the analysis-instructions half of "1. AI Prompt": the streak habit gets its own paragraph and
 * every other habit a short generic instruction, so a renamed or extra habit doesn't fall through unnoticed.
 */
private fun buildAnalysisInstructions(customHabits: List<Habit>): String = buildString {
    append(GENERAL_INSTRUCTIONS.trim())
    appendLine()

    val streakHabit = customHabits.firstOrNull { it.isStreak }
    val genericHabits = customHabits.filterNot { it == streakHabit }

    if (streakHabit != null) {
        appendLine()
        appendLine("${streakHabit.emoji} ${streakHabit.name} (Streak habit)")
        appendLine(
            "Using its Habit Summary streak figure, quickly explain: the current streak; whether the current " +
                "pattern is improving; how this week compares with previous periods; what the combination of my other " +
                "habits suggests; possible improvements in focus, energy, sleep, mood and general wellbeing; and what " +
                "I should do next. Focus on the overall pattern, not just the current number — do not claim that a " +
                "specific number of days guarantees a particular physical or mental outcome.",
        )
    }

    if (genericHabits.isNotEmpty()) {
        appendLine()
        appendLine("Every other habit (" + genericHabits.joinToString(", ") { "${it.emoji} ${it.name}" } + ")")
        appendLine(
            "For each, briefly note how many times it was recorded, when it was last recorded, and whether frequency " +
                "is increasing, decreasing or steady — keep this short.",
        )
    }

    appendLine()
    append(WORKOUT_ANALYSIS_INSTRUCTIONS.trim())
    appendLine()
    appendLine()
    append(CORRELATION_INSTRUCTIONS.trim())
    appendLine()
    appendLine()
    append(WEEKLY_STATUS_INSTRUCTIONS.trim())
}
