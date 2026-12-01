package com.example.a2desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a2desktop.link.CrashLog
import com.example.a2desktop.logic.defaultBadHabitIds
import com.example.a2desktop.model.Habit
import java.io.File
import java.time.LocalDate
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * A bonus thing: something that isn't required but earns bonus points (see BONUS_POINTS) on every day it is done — a massage, the sauna. [everyMonths] is how often it is meant to come round
 * (0 = whenever: no schedule, never due, like the gym), [startedOn] the day the schedule began counting when it has never been done, and [doneOn] the days it was done (epoch days). Kept on this PC only.
 */
@Serializable
data class BonusThing(
    val id: String,
    val name: String,
    val emoji: String,
    val everyMonths: Int = 0,
    val startedOn: Long? = null,
    val doneOn: List<Long> = emptyList(),
)

/**
 * How much of the Vitality card is showing (2026-11-26): **one row** (the face, the score, the blue days and the rank — the old "folded" card), a **summary** (the companion with its animation, the points tally, what
 * has been skipped, what is needed now and the last fortnight's squares) or the **full** card. The user chooses which one the card OPENS as, in its settings; the arrow on the card steps through the three for that visit.
 */
enum class VitalityLevel {
    ONE_ROW, SUMMARY, FULL;

    /** The next one up, and from the full card back round to one row — what the arrow does. */
    fun next(): VitalityLevel = entries[(ordinal + 1) % entries.size]
}

/** What is saved: the habits the user said are bad (by id) — absent until they choose, when the habits that break the streak are the bad ones — whether the card is folded down to one line, and the bonus things. */
@Serializable
internal data class VitalityFile(
    val bad: List<Long>? = null,
    /** Older files only said whether the card was folded to one row; still written (true for one row) so an older app reads it. */
    val collapsed: Boolean = false,
    /** How much of the card opens showing ([VitalityLevel] by name); absent in older files, where [collapsed] says it. */
    val level: String? = null,
    val bonus: List<BonusThing> = emptyList(),
    /** Whether the starter bonus things have been put in once (so taking one away doesn't bring it back). */
    val bonusSeeded: Boolean = false,
    /** The points the user gave to supplements, by the name the card shows; a name that isn't here has its usual points. */
    val points: Map<String, Int> = emptyMap(),
    /** What the user set for a habit, by habit id: how many points it costs (a bad habit) or earns (a good one) — the size only; the sign follows whether it is bad. A habit that isn't here has its usual value. */
    val habitPoints: Map<Long, Int> = emptyMap(),
    /** Which stretch the score is read over ([com.example.a2desktop.logic.VitalityPeriod] by name); absent in older files, where it is the week. */
    val period: String? = null,
)

/**
 * The Vitality card's settings: whether it is folded down to one line, and which habits count as bad (each one logged on a day costs that day's score). Until the user chooses, the bad habits are the ones that break the
 * streak habit's streak — the phone's own link — and once they choose, their list is the list. Kept on this PC only, in `vitality.json` beside the pairing in
 * `%APPDATA%\a2-desktop`. [file] null keeps it in memory (previews, tests, demo mode); a missing or unreadable file just means the default.
 */
class VitalityStore(private val file: File? = null) {
    private val json = Json { ignoreUnknownKeys = true }

    private val saved: VitalityFile? = file?.let { f -> runCatching { json.decodeFromString<VitalityFile>(f.readText()) }.getOrNull() }

    /** How much of the card opens showing: what the user chose in its settings, else (older files) one row if it was folded, else everything. Kept for next time. */
    var level: VitalityLevel by mutableStateOf(saved?.level?.let { name -> VitalityLevel.entries.firstOrNull { it.name == name } } ?: if (saved?.collapsed == true) VitalityLevel.ONE_ROW else VitalityLevel.FULL)
        private set

    /** Whether the card opens folded down to a single row. */
    val collapsed: Boolean get() = level == VitalityLevel.ONE_ROW

    /** Makes the card open as [value] from now on, and keeps the choice. */
    @Synchronized
    fun chooseLevel(value: VitalityLevel) {
        if (value == level) return
        level = value
        save()
    }

    /** Folds the card to one row, or opens it in full (the older two-way fold; the arrow on the card now steps through [VitalityLevel] for the visit and does not save). */
    fun toggleCollapsed() = chooseLevel(if (level == VitalityLevel.ONE_ROW) VitalityLevel.FULL else VitalityLevel.ONE_ROW)

    /** The stretch the score is read over (today, 3 days, a week, a month, 3 months, all): what the user chose under the number, else the week. Kept for next time. */
    var period: com.example.a2desktop.logic.VitalityPeriod by mutableStateOf(saved?.period?.let { name -> com.example.a2desktop.logic.VitalityPeriod.entries.firstOrNull { it.name == name } } ?: com.example.a2desktop.logic.VitalityPeriod.DEFAULT)
        private set

    /** Reads the score over [value] from now on, and keeps the choice. */
    @Synchronized
    fun choosePeriod(value: com.example.a2desktop.logic.VitalityPeriod) {
        if (value == period) return
        period = value
        save()
    }

    /** The points the user gave to supplements, by name (see [com.example.a2desktop.logic.dosePointsOf]): only what differs from the usual is kept. */
    var points: Map<String, Int> by mutableStateOf(saved?.points ?: emptyMap())
        private set

    /** Gives the supplement called [name] [value] points (0 to [com.example.a2desktop.logic.MAX_DOSE_POINTS]); the usual value takes the choice back. */
    @Synchronized
    fun setPoints(name: String, value: Int) {
        val v = value.coerceIn(0, com.example.a2desktop.logic.MAX_DOSE_POINTS)
        points = if (v == (com.example.a2desktop.logic.DEFAULT_DOSE_POINTS[name] ?: com.example.a2desktop.logic.FALLBACK_DOSE_POINTS)) points - name else points + (name to v)
        save()
    }

    /** Puts every supplement back to its usual points. */
    @Synchronized
    fun useUsualPoints() {
        if (points.isEmpty()) return
        points = emptyMap()
        save()
    }

    /** The bonus things (a massage, the sauna ...): what earns bonus points when done, and when each was done. */
    var bonus: List<BonusThing> by mutableStateOf(saved?.bonus ?: emptyList())
        private set

    private var bonusSeeded: Boolean = saved?.bonusSeeded ?: false

    /**
     * Puts the starter bonus things in, once: a **massage** every 2 months (counting from [today], as nothing says when the last one was) and the **sauna**, which has no schedule and was last done on
     * 20 November 2026. Only the real store does this (see [default]); previews, demo mode and tests start empty.
     */
    @Synchronized
    fun seedStarters(today: LocalDate) {
        if (bonusSeeded) return
        bonusSeeded = true
        bonus = bonus + listOf(
            BonusThing("massage", "Massage", "💆", everyMonths = 2, startedOn = today.toEpochDay()),
            BonusThing("sauna", "Sauna", "🧖", everyMonths = 0, doneOn = listOf(LocalDate.of(2026, 11, 20).toEpochDay())),
        ).filter { starter -> bonus.none { it.id == starter.id } }
        save()
    }

    /** Whether [thing] was done on [date]. */
    fun isDone(thing: BonusThing, date: LocalDate): Boolean = date.toEpochDay() in thing.doneOn

    /** The latest day [thing] was done, or null if it never was. */
    fun lastDone(thing: BonusThing): LocalDate? = thing.doneOn.maxOrNull()?.let(LocalDate::ofEpochDay)

    /** The names (with their emoji) of the bonus things done on [date]: "🧖 Sauna". */
    fun doneNames(date: LocalDate): List<String> = bonus.filter { isDone(it, date) }.map { "${it.emoji} ${it.name}" }

    /** The emoji of the bonus things done on [date], in full colour, for the Calendar's day cells. */
    fun emojisOn(date: LocalDate): List<DayEmoji> = bonus.filter { isDone(it, date) }.map { DayEmoji(it.emoji, true) }

    /** Marks [thing] done on [date], or takes that back when it already was. */
    @Synchronized
    fun toggleDone(id: String, date: LocalDate) {
        val day = date.toEpochDay()
        bonus = bonus.map { if (it.id == id) it.copy(doneOn = if (day in it.doneOn) it.doneOn - day else (it.doneOn + day).sorted()) else it }
        save()
    }

    /** Sets how often [id] comes round, in months (0 = whenever), from 0 to [MAX_BONUS_MONTHS]; a schedule begun now counts from [today]. */
    @Synchronized
    fun setEvery(id: String, months: Int, today: LocalDate = LocalDate.now()) {
        val every = months.coerceIn(0, MAX_BONUS_MONTHS)
        bonus = bonus.map { if (it.id == id) it.copy(everyMonths = every, startedOn = it.startedOn ?: if (every > 0) today.toEpochDay() else null) else it }
        save()
    }

    /** Adds a bonus thing called [name] with [emoji] (whenever, no schedule); a name already there, whatever the capitals, is not added twice. Returns whether it was added. */
    @Synchronized
    fun addBonus(name: String, emoji: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty() || bonus.any { it.name.equals(clean, ignoreCase = true) }) return false
        val id = generateSequence(1) { it + 1 }.map { "bonus-$it" }.first { candidate -> bonus.none { it.id == candidate } }
        bonus = bonus + BonusThing(id, clean, emoji.trim().ifEmpty { "⭐" })
        save()
        return true
    }

    /** Takes a bonus thing away (with the days it was done). */
    @Synchronized
    fun removeBonus(id: String) {
        bonus = bonus.filterNot { it.id == id }
        save()
    }

    /** The user's own list of bad habit ids, or null while they haven't chosen. */
    var chosen: Set<Long>? by mutableStateOf(saved?.bad?.toSet())
        private set

    /** The ids of the bad habits among [habits]: the user's list if they made one, else the habits that break the streak. */
    fun badIds(habits: List<Habit>): Set<Long> = (chosen ?: defaultBadHabitIds(habits)).filter { id -> habits.any { it.id == id && !it.isStreak } }.toSet()

    /** Whether [habit] counts as a bad habit among [habits]. */
    fun isBad(habit: Habit, habits: List<Habit>): Boolean = habit.id in badIds(habits)

    /** Says whether [habit] is a bad habit from now on, and keeps the list. */
    @Synchronized
    fun setBad(habit: Habit, bad: Boolean, habits: List<Habit>) {
        val now = badIds(habits)
        val next = if (bad) now + habit.id else now - habit.id
        if (next == now && chosen != null) return
        chosen = next
        save()
    }

    /** The size of the points the user gave each habit, by habit id (a habit that isn't here has its usual: [com.example.a2desktop.logic.BAD_HABIT_DAMAGE] if bad, nothing if good). */
    var habitMagnitudes: Map<Long, Int> by mutableStateOf(saved?.habitPoints ?: emptyMap())
        private set

    /** What [habit] is worth when it is logged: negative for a bad habit (what it costs), positive for a good one (what it earns), 0 when it isn't scored. */
    fun habitPoints(habit: Habit, habits: List<Habit>): Int = com.example.a2desktop.logic.habitPointsOf(isBad(habit, habits), habitMagnitudes[habit.id])

    /**
     * Gives [habit] [signed] points: negative makes it a bad habit that costs that many, positive a good one that earns that many, 0 leaves it not scored. The number is kept within
     * ±[com.example.a2desktop.logic.MAX_HABIT_POINTS]; the usual value for its kind takes the choice back.
     */
    @Synchronized
    fun setHabitPoints(habit: Habit, signed: Int, habits: List<Habit>) {
        val v = signed.coerceIn(-com.example.a2desktop.logic.MAX_HABIT_POINTS, com.example.a2desktop.logic.MAX_HABIT_POINTS)
        val wasBad = isBad(habit, habits)
        val bad = if (v < 0) true else if (v > 0) false else wasBad
        if (bad != wasBad) {
            val ids = badIds(habits)
            chosen = if (bad) ids + habit.id else ids - habit.id
        }
        val usual = if (bad) com.example.a2desktop.logic.BAD_HABIT_DAMAGE else 0
        habitMagnitudes = if (kotlin.math.abs(v) == usual) habitMagnitudes - habit.id else habitMagnitudes + (habit.id to kotlin.math.abs(v))
        save()
    }

    /** Goes back to the default (the habits that break the streak, each worth its usual points). */
    @Synchronized
    fun useDefault() {
        if (chosen == null && habitMagnitudes.isEmpty()) return
        chosen = null
        habitMagnitudes = emptyMap()
        save()
    }

    private fun save() {
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val temp = File(f.parentFile, f.name + ".tmp")
            temp.writeText(json.encodeToString(VitalityFile(chosen?.sorted(), collapsed, level.name, bonus, bonusSeeded, points, habitMagnitudes, period.name)))
            Files.move(temp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { CrashLog.record("Couldn't save the vitality settings (vitality.json)", it) }
    }

    companion object {
        /** The real file, next to the pairing in `%APPDATA%\a2-desktop`, with the starter bonus things put in the first time. */
        fun default(): VitalityStore =
            VitalityStore(File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "vitality.json")).also { it.seedStarters(LocalDate.now()) }

        /** The most months a bonus thing can be set to come round every. */
        const val MAX_BONUS_MONTHS = 24
    }
}
