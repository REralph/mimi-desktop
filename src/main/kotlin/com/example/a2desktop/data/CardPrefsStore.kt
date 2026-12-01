package com.example.a2desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a2desktop.link.CrashLog
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class CardPrefsFile(val fullSize: Boolean = true)

/**
 * How the Supplements and Skin care cards are shown (2026-11-26): **full size** (the whole list is always there and there is no arrow) or **minimised** (a row for the part of the
 * day still to do, with an arrow that opens the card up for this visit). One choice for both cards, made in the cards' settings window (the ⚙ on either card) and kept in
 * `card-prefs.json` in `%APPDATA%\a2-desktop`. [file] null keeps it in memory (previews, tests). With no file yet the cards are full size — the user's choice — unless [initialFullSize]
 * says otherwise (the tests pass what the build's `a2desktop.cards` property says).
 */
class CardPrefsStore(private val file: File? = null, initialFullSize: Boolean = true) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** True: the cards are always shown full size. False: they start minimised and the arrow opens them. */
    var fullSize by mutableStateOf(file?.let { f -> runCatching { json.decodeFromString<CardPrefsFile>(f.readText()).fullSize }.getOrNull() } ?: initialFullSize)
        private set

    /** Chooses full size (true) or minimised (false), and keeps the choice. */
    @Synchronized
    fun chooseFullSize(value: Boolean) {
        if (value == fullSize) return
        fullSize = value
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val temp = File(f.parentFile, f.name + ".tmp")
            temp.writeText(json.encodeToString(CardPrefsFile(value)))
            Files.move(temp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { CrashLog.record("Couldn't save how the cards are shown (card-prefs.json)", it) }
    }

    companion object {
        /** The real file, next to the pairing in `%APPDATA%\a2-desktop`. */
        fun default(): CardPrefsStore = CardPrefsStore(File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "card-prefs.json"))
    }
}
