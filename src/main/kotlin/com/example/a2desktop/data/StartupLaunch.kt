package com.example.a2desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a2desktop.link.CrashLog
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.TimeUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Windows' per-user "start when I sign in" list (the registry's `Run` key — the same list Task Manager's Startup tab shows, which is also where the user can switch it off). Only this user's
 * list is touched, never the whole PC's, and never anything but the one value Mimi owns.
 */
interface RunAtSignIn {
    /** The command stored under [name], or null when there is none. */
    fun get(name: String): String?

    /** Stores [command] under [name]; false if Windows refused. */
    fun set(name: String, command: String): Boolean

    /** Takes [name] out; false only if Windows refused (it is fine for it not to be there). */
    fun remove(name: String): Boolean
}

/** The real list, through Windows' own `reg.exe` (no extra library). [key] is the registry key; tests use a throwaway one of their own. */
class RegistryRunAtSignIn(private val key: String = RUN_KEY) : RunAtSignIn {
    override fun get(name: String): String? {
        val (code, out) = reg("query", key, "/v", name) ?: return null
        if (code != 0) return null
        // "    Mimi    REG_SZ    "C:\...\Mimi.exe"" — the value is everything after the type.
        val line = out.lineSequence().firstOrNull { it.trimStart().startsWith(name, ignoreCase = true) && "REG_SZ" in it } ?: return null
        return line.substringAfter("REG_SZ").trim().ifEmpty { null }
    }

    // The quotes round the path are part of the value (a path with a space needs them), so each is escaped for reg.exe's own command-line reading.
    override fun set(name: String, command: String): Boolean = reg("add", key, "/v", name, "/t", "REG_SZ", "/d", command.replace("\"", "\\\""), "/f")?.first == 0

    override fun remove(name: String): Boolean {
        if (get(name) == null) return true
        return reg("delete", key, "/v", name, "/f")?.first == 0
    }

    /** Runs `reg.exe` with [args] and returns its exit code and output, or null if it could not be run at all. */
    private fun reg(vararg args: String): Pair<Int, String>? = runCatching {
        val process = ProcessBuilder(listOf("reg") + args).redirectErrorStream(true).start()
        val text = process.inputStream.bufferedReader().readText()
        if (!process.waitFor(10, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return null
        }
        process.exitValue() to text
    }.getOrNull()

    companion object {
        const val RUN_KEY = "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Run"
    }
}

/** A list that lives only in memory (previews, the demo and tests: nothing there ever touches the real Windows list). */
class InMemoryRunAtSignIn : RunAtSignIn {
    val entries = linkedMapOf<String, String>()
    override fun get(name: String): String? = entries[name]
    override fun set(name: String, command: String): Boolean { entries[name] = command; return true }
    override fun remove(name: String): Boolean { entries.remove(name); return true }
}

/** What is saved: whether Mimi should start when Windows does. */
@Serializable
internal data class StartupFile(val enabled: Boolean = true)

/**
 * "Start with Windows": whether Mimi opens by itself when the user signs in to Windows. It is **on** until the user switches it off (the switch in the top bar), and the choice is kept in
 * `startup.json` beside the pairing. Switching it on puts `"<path to Mimi.exe>"` in Windows' per-user start list under the name Mimi; switching it off takes it out. At every start the list is
 * made to match the choice again ([apply]), so the entry follows the program if it is ever installed somewhere else and comes back if something removed it. It only works for the installed
 * program ([exePath] is its Mimi.exe, null when the app is run any other way — then the switch is shown but cannot do anything).
 *
 * [file] null keeps the choice in memory only (previews, tests, the demo).
 */
class StartupLaunch(
    private val file: File?,
    private val list: RunAtSignIn,
    private val exePath: () -> String?,
    private val name: String = NAME,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val saved: StartupFile? = file?.let { f -> runCatching { json.decodeFromString<StartupFile>(f.readText()) }.getOrNull() }

    /** Whether the choice is "start with Windows" (on until the user says otherwise). */
    var enabled: Boolean by mutableStateOf(saved?.enabled ?: true)
        private set

    /** Whether this copy of the app can register itself: it is the installed Mimi.exe. */
    val available: Boolean get() = exePath() != null

    /** The command Windows runs at sign-in: the program's path in quotes, or null when this is not the installed program. */
    fun command(): String? = exePath()?.let { "\"$it\"" }

    /** What Windows' list holds for Mimi right now. */
    fun registered(): String? = list.get(name)

    /** Whether Windows' list holds the right command for this copy of the program. */
    fun isRegistered(): Boolean = command()?.let { it.equals(registered(), ignoreCase = true) } ?: false

    /**
     * Makes Windows' list match the choice: with it on, Mimi's entry is there and points at this program; with it off, it is gone. Safe to call at every start. Does nothing when this is not the
     * installed program (a copy run from the build must not register itself), and keeps the choice on disk the first time so it is written down.
     */
    @Synchronized
    fun apply() {
        if (file != null && !file.exists()) save()
        val command = command() ?: return
        if (enabled) {
            if (!command.equals(list.get(name), ignoreCase = true) && !list.set(name, command)) CrashLog.record("Couldn't add Mimi to Windows' start-up list", IllegalStateException("registry write refused"))
        } else if (list.get(name) != null) {
            list.remove(name)
        }
    }

    /** The user's switch, the quick half: remembers the choice (and keeps it on disk). The screen uses this and then [apply]s in the background, as Windows' list takes a moment to change. */
    @Synchronized
    fun choose(on: Boolean) {
        enabled = on
        save()
    }

    /** The user's switch in one go: [choose]s and then [apply]s (what the tests press). */
    fun turn(on: Boolean) {
        choose(on)
        apply()
    }

    private fun save() {
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val temp = File(f.parentFile, f.name + ".tmp")
            temp.writeText(json.encodeToString(StartupFile(enabled)))
            Files.move(temp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { CrashLog.record("Couldn't save the start-up choice (startup.json)", it) }
    }

    companion object {
        /** The name Mimi's entry has in Windows' start list. */
        const val NAME = "Mimi"

        /** The real thing: the choice in `%APPDATA%\a2-desktop\startup.json`, Windows' own list, and the path of the Mimi.exe that is running. */
        fun default(): StartupLaunch =
            StartupLaunch(File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "startup.json"), RegistryRunAtSignIn(), ::runningExe)

        /** Nothing real: for previews, tests and the demo. */
        fun inMemory(exe: String? = null): StartupLaunch = StartupLaunch(null, InMemoryRunAtSignIn(), { exe })

        /**
         * The path of the installed Mimi.exe this process was started from, or null when it was started some other way (from Gradle, an IDE or a plain `java`): jpackage's launcher says where it
         * is in `jpackage.app-path`, and failing that the running process itself is named Mimi.exe.
         */
        fun runningExe(): String? {
            val fromLauncher = System.getProperty("jpackage.app-path")?.takeIf { it.endsWith(".exe", ignoreCase = true) && File(it).isFile }
            if (fromLauncher != null) return fromLauncher
            val command = ProcessHandle.current().info().command().orElse(null) ?: return null
            return command.takeIf { File(it).name.equals("Mimi.exe", ignoreCase = true) && File(it).isFile }
        }
    }
}
