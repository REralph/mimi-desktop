package com.example.a2desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a2desktop.logic.DEFAULT_DAY_OFF_TIME
import com.example.a2desktop.logic.clockTimeText
import com.example.a2desktop.link.CrashLog
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** What is saved: the time of day the day-off countdown aims at, as "08:30", and the date picked by hand ("2026-11-21"), if there is one. */
@Serializable
internal data class DayOffTimerFile(val time: String = clockTimeText(DEFAULT_DAY_OFF_TIME), val picked: String? = null)

/**
 * The settings of the day-off countdown: the time of day it counts down to (08:30 until changed), and optionally a date picked by hand — with one
 * picked it counts to that date at that time instead of to the next days off. Kept in `day-off-timer.json` beside the pairing in
 * `%APPDATA%\a2-desktop`. [file] null keeps it in memory only (previews, tests, demo mode); a missing or unreadable file just means the defaults.
 */
class DayOffTimerStore(private val file: File? = null) {
    private val json = Json { ignoreUnknownKeys = true }

    private val saved: DayOffTimerFile? = file?.let { f -> runCatching { json.decodeFromString<DayOffTimerFile>(f.readText()) }.getOrNull() }

    var time by mutableStateOf(saved?.time?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: DEFAULT_DAY_OFF_TIME)
        private set

    /** The date the user picked to count to, or null while it counts to the next days off by itself. */
    var pickedDate: LocalDate? by mutableStateOf(saved?.picked?.let { runCatching { LocalDate.parse(it) }.getOrNull() })
        private set

    /** Aims the countdown at [value] (to the minute) from now on, and keeps it. */
    fun changeTime(value: LocalTime) {
        val next = LocalTime.of(value.hour, value.minute)
        if (next == time) return
        time = next
        save()
    }

    /** Counts to [date] at [at] (to the minute) from now on, and keeps it. */
    fun pick(date: LocalDate, at: LocalTime) {
        time = LocalTime.of(at.hour, at.minute)
        pickedDate = date
        save()
    }

    /** Goes back to counting to the next days off by itself (the time of day stays). */
    fun useAutomatic() {
        if (pickedDate == null) return
        pickedDate = null
        save()
    }

    private fun save() {
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val temp = File(f.parentFile, f.name + ".tmp")
            temp.writeText(json.encodeToString(DayOffTimerFile(clockTimeText(time), pickedDate?.toString())))
            Files.move(temp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { CrashLog.record("Couldn't save the day-off time (day-off-timer.json)", it) }
    }

    companion object {
        /** The real file, next to the pairing in `%APPDATA%\a2-desktop`. */
        fun default(): DayOffTimerStore =
            DayOffTimerStore(File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "day-off-timer.json"))
    }
}
