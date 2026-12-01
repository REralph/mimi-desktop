package com.example.a2desktop.diag

import com.example.a2desktop.link.LinkStorage
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Where a line of the activity log goes (a fake one in tests). */
fun interface LogSink {
    fun log(level: String, kind: String, detail: String, fields: List<Pair<String, Any?>>)
}

/**
 * The activity log: one line per thing worth knowing about how the app is running and being used, kept at `%APPDATA%\a2-desktop\activity.log`
 * (on this PC only), so a problem in the packaged app — which has no console — and the way it is used can be looked at afterwards (see
 * `scripts\log-report.ps1`, which sums it up). It sits beside `crash.log`, which keeps the full stack traces; every error recorded there is
 * mirrored here as one line so there is a single timeline.
 *
 * A line is `2026-11-16T21:50:30.123 LEVEL kind detail key=value key="a value"`; a line that starts with two spaces continues the one before
 * it (a stack trace). It records what happened and how long it took — never what the user typed or stored: no titles, dream text, notes,
 * e-mail or job names, and no pairing key or phone address. It never throws (logging a problem must not cause another one), and the file is
 * trimmed when it grows past ~1 MB. Off (and writing nothing) in the demo, which touches nothing on this PC.
 */
object AppLog : LogSink {
    private const val MAX_BYTES = 1_000_000L

    /** False in the demo and while a test doesn't want any writing: nothing is written at all. */
    @Volatile var enabled: Boolean = true

    /** Tests point the log at their own folder here; otherwise it is the app's data folder (or `a2desktop.logDir`, which the tests set). */
    @Volatile internal var dirOverride: File? = null

    /** The time now (a fake one in tests). */
    @Volatile internal var clock: () -> LocalDateTime = LocalDateTime::now

    val dir: File get() = dirOverride ?: System.getProperty("a2desktop.logDir")?.let(::File) ?: LinkStorage.defaultDir()
    val file: File get() = File(dir, "activity.log")

    private val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS")

    fun info(kind: String, detail: String = "", vararg fields: Pair<String, Any?>) = log("INFO", kind, detail, fields.toList())

    fun warn(kind: String, detail: String = "", vararg fields: Pair<String, Any?>) = log("WARN", kind, detail, fields.toList())

    /** An error: one line here (what and which exception); the stack trace itself goes to crash.log (see [com.example.a2desktop.link.CrashLog]). */
    fun error(what: String, error: Throwable? = null) {
        val why = error?.let { "${it::class.simpleName}: ${it.message?.lineSequence()?.firstOrNull()?.take(160) ?: ""}".trimEnd(' ', ':') }
        log("ERROR", "error", what, listOfNotNull(why?.let { "exception" to it }))
    }

    override fun log(level: String, kind: String, detail: String, fields: List<Pair<String, Any?>>) = write(level, kind, detail, fields, emptyList())

    /** A line followed by indented lines (a thread's stack at the moment of a freeze). */
    fun logWithLines(level: String, kind: String, detail: String, fields: List<Pair<String, Any?>>, lines: List<String>) = write(level, kind, detail, fields, lines)

    /** The text of a line, without writing it (what the tests look at). */
    internal fun format(time: LocalDateTime, level: String, kind: String, detail: String, fields: List<Pair<String, Any?>>, lines: List<String>): String {
        val head = StringBuilder(stamp.format(time)).append(' ').append(level).append(' ').append(kind.replace(' ', '-'))
        if (detail.isNotBlank()) head.append(' ').append(detail.replace(Regex("""\s*\R\s*"""), " ⏎ ").trim())
        fields.forEach { (key, value) ->
            val text = value?.toString().orEmpty().replace(Regex("""\s*\R\s*"""), " ")
            head.append(' ').append(key).append('=').append(if (text.any { it.isWhitespace() } || text.isEmpty()) "\"${text.replace('"', '\'')}\"" else text)
        }
        lines.forEach { head.append("\n  ").append(it.trimEnd()) }
        return head.toString()
    }

    @Synchronized
    private fun write(level: String, kind: String, detail: String, fields: List<Pair<String, Any?>>, lines: List<String>) {
        if (!enabled) return
        runCatching {
            val target = file
            target.parentFile?.mkdirs()
            if (target.exists() && target.length() > MAX_BYTES) trim(target)
            target.appendText(format(clock(), level, kind, detail, fields, lines) + "\n")
        }
    }

    /** Keeps the newer half, starting at a line that begins a record (not in the middle of a stack). */
    private fun trim(target: File) {
        val text = target.readText()
        val tail = text.takeLast((MAX_BYTES / 2).toInt())
        val firstRecord = Regex("""(?m)^\d{4}-\d\d-\d\dT""").find(tail)?.range?.first ?: 0
        target.writeText(tail.substring(firstRecord))
    }
}
