package com.example.a2desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a2desktop.link.CrashLog
import com.example.a2desktop.logic.DEFAULT_COPY_PROMPT
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class CopyDataFile(val prompt: String = DEFAULT_COPY_PROMPT)

/**
 * The request at the top of "Copy with prompt and data" (Settings → Copy data → the pencil, 2026-12-01): what the user wants the AI to do with their habit data. It starts as the phone's own default
 * ([DEFAULT_COPY_PROMPT]), is saved as it is typed — the phone's Edit Prompt window works the same way — and is kept in `copy-data.json` in `%APPDATA%\a2-desktop`. It is this PC's own text: the phone keeps its own.
 * [file] null keeps it in memory (previews, tests). A missing or unreadable file just means the default; it never stops the app opening.
 */
class CopyDataStore(private val file: File? = null) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** What goes after "My specific request:" in the copy (nothing is added when it is blank). */
    var prompt by mutableStateOf(file?.let { f -> runCatching { json.decodeFromString<CopyDataFile>(f.readText()).prompt }.getOrNull() } ?: DEFAULT_COPY_PROMPT)
        private set

    /** Keeps [text] as the request — at once, whatever it is (a blank one is allowed: the copy then has the instructions and the data only). */
    @Synchronized
    fun savePrompt(text: String) {
        if (text == prompt) return
        prompt = text
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val temp = File(f.parentFile, f.name + ".tmp")
            temp.writeText(json.encodeToString(CopyDataFile(text)))
            Files.move(temp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { CrashLog.record("Couldn't save the Copy data request (copy-data.json)", it) }
    }

    companion object {
        /** The real file, next to the pairing in `%APPDATA%\a2-desktop`. */
        fun default(): CopyDataStore = CopyDataStore(File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "copy-data.json"))
    }
}
