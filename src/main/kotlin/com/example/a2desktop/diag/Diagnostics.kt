package com.example.a2desktop.diag

import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.swing.SwingUtilities

// What the activity log watches for besides plain events: whether the phone link keeps answering ([SyncJournal]), whether the window freezes
// ([FreezeDetector] and [UiWatchdog]) and whether the app was closed properly ([AppLifecycle]). Plain logic where it can be, unit-tested.

private val ADDRESS = Regex("""\d{1,3}(?:\.\d{1,3}){3}(?::\d+)?""")

/** A reason from the phone link with the phone's network address taken out (the log never holds it). */
internal fun withoutAddress(reason: String): String = reason.replace(ADDRESS, "<phone address>").take(200)

/**
 * Turns the stream of "sync worked" / "sync failed" into a few lines that say what happened: the phone coming back or going away (with how long it
 * was away and how many tries it took), a new reason for not answering, and a reminder every [REMIND_EVERY_MS] while it stays away — not one line
 * for every attempt, which would be hundreds an hour while the phone is off. A sync that takes more than [SLOW_MS] is noted too.
 */
class SyncJournal(private val sink: LogSink = AppLog, private val now: () -> Long = System::currentTimeMillis) {
    private var up: Boolean? = null
    private var lastReason: String? = null
    private var downSince = 0L
    private var attempts = 0
    private var lastNote = 0L

    @Synchronized
    fun succeeded(durationMs: Long, waiting: Int) {
        if (up != true) {
            val away = if (up == false) minutes(now() - downSince) else null
            sink.log(
                "INFO", "sync", "phone reachable",
                listOfNotNull(away?.let { "was_away_min" to it }, if (up == false) "tries" to attempts else null, "waiting" to waiting),
            )
        }
        up = true
        lastReason = null
        attempts = 0
        if (durationMs > SLOW_MS) sink.log("WARN", "slow-sync", "a sync took ${durationMs / 1000.0} s", listOf("ms" to durationMs))
    }

    @Synchronized
    fun failed(reason: String, waiting: Int) {
        val clean = withoutAddress(reason)
        attempts++
        val t = now()
        when {
            up != false -> {
                up = false
                downSince = t
                lastNote = t
                lastReason = clean
                sink.log("WARN", "sync", "phone unreachable: $clean", listOf("waiting" to waiting))
            }
            clean != lastReason -> {
                lastReason = clean
                lastNote = t
                sink.log("WARN", "sync", "still unreachable, reason changed: $clean", listOf("away_min" to minutes(t - downSince), "tries" to attempts))
            }
            t - lastNote >= REMIND_EVERY_MS -> {
                lastNote = t
                sink.log("INFO", "sync", "still unreachable", listOf("away_min" to minutes(t - downSince), "tries" to attempts, "waiting" to waiting))
            }
        }
    }

    private fun minutes(ms: Long) = ms / 60_000

    companion object {
        const val REMIND_EVERY_MS = 15 * 60_000L
        const val SLOW_MS = 5_000L
    }
}

/** Decides from how long the window's thread has gone without answering when a freeze starts, carries on and ends. */
class FreezeDetector(private val thresholdMs: Long = 3_000, private val repeatMs: Long = 10_000) {
    sealed interface Change {
        /** The window stopped answering [stalledMs] ago. */
        data class Started(val stalledMs: Long) : Change

        /** Still frozen, [totalMs] in — said again every [repeatMs]. */
        data class Continues(val totalMs: Long) : Change

        /** Answering again after [totalMs]. */
        data class Ended(val totalMs: Long) : Change
    }

    private var frozenSince: Long? = null
    private var lastReported = 0L

    /** [stalledMs] is how long it has been since the window's thread last answered, at time [nowMs]. */
    fun update(stalledMs: Long, nowMs: Long): Change? {
        val since = frozenSince
        if (stalledMs >= thresholdMs) {
            if (since == null) {
                frozenSince = nowMs - stalledMs
                lastReported = nowMs
                return Change.Started(stalledMs)
            }
            if (nowMs - lastReported >= repeatMs) {
                lastReported = nowMs
                return Change.Continues(nowMs - since)
            }
            return null
        }
        if (since != null) {
            frozenSince = null
            return Change.Ended(nowMs - since)
        }
        return null
    }
}

/**
 * Pings the window's thread and writes down when it stops answering: [tick] (once a second) asks the thread to note the time and looks at how
 * long ago it last did; the first sign of a freeze is written with the thread's stack, so the log says what it was stuck in. Also notes now and then
 * when the memory is nearly full, and keeps the "still running" marker fresh ([AppLifecycle.heartbeat]).
 */
class UiWatchdog(
    private val post: (Runnable) -> Unit = { SwingUtilities.invokeLater(it) },
    private val uiStack: () -> List<String> = ::windowThreadStack,
    private val sink: AppLog = AppLog,
    private val clock: () -> Long = System::currentTimeMillis,
    private val heap: () -> Pair<Long, Long> = ::heapUse,
    private val heartbeat: () -> Unit = AppLifecycle::heartbeat,
    private val detector: FreezeDetector = FreezeDetector(),
) {
    @Volatile private var lastBeat = clock()
    @Volatile private var pingOut = false
    private var ticks = 0

    fun tick() {
        val now = clock()
        if (!pingOut) {
            pingOut = true
            post(Runnable {
                lastBeat = clock()
                pingOut = false
            })
        }
        when (val change = detector.update(now - lastBeat, now)) {
            is FreezeDetector.Change.Started ->
                sink.logWithLines("WARN", "freeze", "window not responding", listOf("stalled_s" to change.stalledMs / 1000.0), uiStack().take(STACK_LINES))
            is FreezeDetector.Change.Continues ->
                sink.logWithLines("WARN", "freeze", "still not responding", listOf("total_s" to change.totalMs / 1000.0), uiStack().take(STACK_LINES))
            is FreezeDetector.Change.Ended -> sink.info("freeze-ended", "window answering again", "total_s" to change.totalMs / 1000.0)
            null -> {}
        }
        ticks++
        if (ticks % HEARTBEAT_EVERY == 0) heartbeat()
        if (ticks % MEMORY_EVERY == 0) {
            val (used, max) = heap()
            if (max > 0 && used * 100 / max >= MEMORY_WARN_PERCENT) sink.warn("memory", "memory nearly full", "used_mb" to used / MB, "max_mb" to max / MB)
        }
    }

    /** Starts the checking on its own thread (once a second) for the life of the app. */
    fun start() {
        Thread({
            while (true) {
                runCatching { tick() }
                try { Thread.sleep(1_000) } catch (_: InterruptedException) { return@Thread }
            }
        }, "mimi-watchdog").apply { isDaemon = true }.start()
    }

    companion object {
        private const val STACK_LINES = 18
        private const val HEARTBEAT_EVERY = 30
        private const val MEMORY_EVERY = 60
        private const val MEMORY_WARN_PERCENT = 85
        private const val MB = 1024 * 1024
    }
}

/** (used, maximum) bytes of the Java heap. */
internal fun heapUse(): Pair<Long, Long> = Runtime.getRuntime().let { (it.totalMemory() - it.freeMemory()) to it.maxMemory() }

/** The window thread's stack, one frame a line ("com.example.Foo.bar(Foo.kt:12)"), or nothing if it can't be found. */
internal fun windowThreadStack(): List<String> =
    Thread.getAllStackTraces().entries.firstOrNull { it.key.name.startsWith("AWT-EventQueue") }?.value?.map { it.toString() }.orEmpty()

/**
 * Whether the app was closed properly. While it runs there is a small `running.marker` file in the data folder (kept fresh every half minute);
 * a normal exit deletes it. If one is found at the next start, the last run ended some other way — a crash, a freeze that was killed, the PC
 * switched off — and that is written down with when the app was last seen alive.
 */
object AppLifecycle {
    private val markerFile: File get() = File(AppLog.dir, "running.marker")
    private var startedAt = System.currentTimeMillis()

    /** Notes the start (and whether the last run ended badly) and puts the marker down. */
    fun start(note: String = "") {
        if (!AppLog.enabled) return
        startedAt = System.currentTimeMillis()
        crashed = false
        val marker = markerFile
        runCatching {
            if (marker.exists()) {
                val lastAlive = LocalDateTime.ofInstant(Instant.ofEpochMilli(marker.lastModified()), ZoneId.systemDefault())
                AppLog.warn("lifecycle", "previous run did not exit cleanly", "last_alive" to lastAlive.withNano(0), "started" to marker.readText().lineSequence().firstOrNull().orEmpty())
            }
            marker.parentFile?.mkdirs()
            marker.writeText("${LocalDateTime.now().withNano(0)}\n")
        }
        AppLog.info(
            "start", note,
            "java" to System.getProperty("java.version"), "os" to System.getProperty("os.name"),
            "heap_max_mb" to Runtime.getRuntime().maxMemory() / (1024 * 1024),
        )
    }

    /** Keeps the marker's time fresh, so an unclean exit can say when the app was last alive. */
    fun heartbeat() {
        if (!AppLog.enabled) return
        runCatching { markerFile.takeIf { it.exists() }?.setLastModified(System.currentTimeMillis()) }
    }

    @Volatile private var crashed = false

    /** Called when the app is about to close because of an error it can't carry on from: the exit is then not a clean one. */
    fun markCrashed() {
        crashed = true
    }

    /** A proper exit: written down, and the marker taken away. After a crash it is written down as that and the marker stays, so the next start says so. */
    fun stop() {
        if (!AppLog.enabled) return
        val uptime = (System.currentTimeMillis() - startedAt) / 1000
        if (crashed) {
            AppLog.warn("exit", "closed after a crash", "uptime_s" to uptime)
            return
        }
        AppLog.info("exit", "clean", "uptime_s" to uptime)
        runCatching { markerFile.delete() }
    }
}

/**
 * Makes sure Mimi really ends once it has said it is closing. When Windows shuts down, restarts or logs off it tells every program to stop, and Mimi writes "exit clean" and should be gone a second later. On 21 Nov, 22 Nov and 30 Nov 2026
 * it was not: the program was still running a minute or two later — the log shows `freeze still not responding` lines after `exit clean`, the window's thread stuck in a Windows call while the desktop was being taken down, and Java's own
 * shutdown waiting on it — so Windows had to wait for it ("this app is preventing shutdown"), and on 30 Nov the shutdown was given up after a minute. So the shutdown hook calls [arm]: a small daemon thread that, if the program is still
 * running [GRACE_MS] later, writes down which threads it is waiting on and ends it with `Runtime.halt` (which does not wait for the other shutdown hooks or the stuck window). A normal exit is over in far less, and the thread goes with it.
 */
object ExitGuard {
    const val GRACE_MS = 3_000L

    /** Starts the guard (and returns its thread). [sleep], [threads], [sink] and [halt] are what the tests replace. */
    fun arm(
        graceMs: Long = GRACE_MS,
        sleep: (Long) -> Unit = Thread::sleep,
        threads: () -> List<String> = ::liveThreadSummary,
        sink: AppLog = AppLog,
        halt: () -> Unit = { Runtime.getRuntime().halt(0) },
    ): Thread = Thread({
        try { sleep(graceMs) } catch (_: InterruptedException) { return@Thread }
        runCatching { sink.logWithLines("WARN", "exit", "still running after the shutdown hooks, ending it", listOf("waited_s" to graceMs / 1000.0), threads()) }
        halt()
    }, "mimi-exit-guard").apply { isDaemon = true; start() }
}

private const val SUMMARY_FRAMES = 5

/**
 * The threads an exit could be waiting on, one line each ("name [STATE]: frame | frame | …", the top few frames, no line numbers): the main thread, the window and toolkit threads ("AWT-…"), the shutdown hooks (default-named
 * "Thread-n", or sitting in Java's shutdown code). Pool threads and the JVM's own are left out, so the line count stays small.
 */
internal fun liveThreadSummary(): List<String> =
    Thread.getAllStackTraces().entries
        .filter { (thread, frames) ->
            thread.name != "mimi-exit-guard" && frames.isNotEmpty() &&
                (thread.name == "main" || thread.name.startsWith("AWT-") || thread.name.startsWith("Thread-") ||
                    frames.any { it.className.startsWith("java.lang.Shutdown") || it.className.startsWith("java.lang.ApplicationShutdownHooks") })
        }
        .sortedBy { it.key.name }
        .map { (thread, frames) -> "${thread.name} [${thread.state}]: " + frames.take(SUMMARY_FRAMES).joinToString(" | ") { "${it.className}.${it.methodName}" } }
