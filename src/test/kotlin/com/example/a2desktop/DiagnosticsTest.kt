package com.example.a2desktop

import com.example.a2desktop.diag.AppLifecycle
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.diag.ExitGuard
import com.example.a2desktop.diag.FreezeDetector
import com.example.a2desktop.diag.LogSink
import com.example.a2desktop.diag.SyncJournal
import com.example.a2desktop.diag.UiWatchdog
import com.example.a2desktop.diag.liveThreadSummary
import com.example.a2desktop.link.CrashLog
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The activity log and what feeds it: the line format (and that it never holds more than it should), trimming, the phone link's up/down journal
 * (a few lines, not one per attempt), freeze detection (with a fake window thread and a fake clock), the "was the app closed properly" marker, and
 * that errors recorded in crash.log also appear in the timeline.
 */
class DiagnosticsTest {
    private lateinit var dir: File

    @BeforeTest fun pointTheLogAtAFolderOfItsOwn() {
        dir = Files.createTempDirectory("a2-activity").toFile()
        AppLog.dirOverride = dir
        AppLog.enabled = true
        AppLog.clock = { LocalDateTime.of(2026, 11, 16, 21, 50, 30, 123_000_000) }
    }

    @AfterTest fun putTheLogBack() {
        AppLog.dirOverride = null
        AppLog.clock = LocalDateTime::now
        AppLog.enabled = true
    }

    private fun lines(): List<String> = AppLog.file.takeIf { it.exists() }?.readLines().orEmpty()

    private class Capture : LogSink {
        val lines = mutableListOf<String>()
        override fun log(level: String, kind: String, detail: String, fields: List<Pair<String, Any?>>) {
            lines += "$level $kind $detail" + fields.joinToString("") { " ${it.first}=${it.second}" }
        }
    }

    // ---- the line format ----

    @Test fun aLineHasTheTimeTheLevelTheKindTheDetailAndItsFields() {
        AppLog.info("page", "Calendar")
        AppLog.warn("sync", "phone unreachable: timed out", "waiting" to 3, "note" to "a value with spaces")
        assertEquals(
            listOf(
                "2026-11-16T21:50:30.123 INFO page Calendar",
                "2026-11-16T21:50:30.123 WARN sync phone unreachable: timed out waiting=3 note=\"a value with spaces\"",
            ),
            lines(),
        )
    }

    @Test fun aLineStaysOneLineAndAStackContinuesItIndented() {
        AppLog.logWithLines("WARN", "freeze", "window not responding\nsecond line", listOf("stalled_s" to 4.2), listOf("a.B.c(B.kt:1)", "d.E.f(E.kt:2)"))
        assertEquals(
            listOf("2026-11-16T21:50:30.123 WARN freeze window not responding ⏎ second line stalled_s=4.2", "  a.B.c(B.kt:1)", "  d.E.f(E.kt:2)"),
            lines(),
        )
    }

    @Test fun anErrorIsOneLineWithTheExceptionAndNoStack() {
        AppLog.error("Couldn't save the jobs list (jobs.json)", java.io.IOException("disk full\nsecond line"))
        assertEquals(listOf("2026-11-16T21:50:30.123 ERROR error Couldn't save the jobs list (jobs.json) exception=\"IOException: disk full\""), lines())
    }

    @Test fun anErrorRecordedInTheCrashLogIsAlsoInTheTimeline() {
        CrashLog.record("Sync failed unexpectedly", IllegalStateException("boom"))
        assertTrue(lines().single().contains("ERROR error Sync failed unexpectedly"), lines().toString())
        assertTrue(lines().single().contains("IllegalStateException: boom"))
    }

    @Test fun nothingIsWrittenWhenItIsOff() {
        AppLog.enabled = false
        AppLog.info("page", "Calendar")
        AppLog.error("x", null)
        AppLifecycle.start()
        AppLifecycle.stop()
        assertFalse(AppLog.file.exists(), "the demo writes nothing")
        assertFalse(File(dir, "running.marker").exists())
    }

    @Test fun loggingNeverThrowsEvenWhenTheFolderCannotBeUsed() {
        val notAFolder = File(dir, "file").also { it.writeText("x") }
        AppLog.dirOverride = File(notAFolder, "inside") // a folder can't be made under a file
        AppLog.info("page", "Calendar") // must not throw
        AppLog.error("x", RuntimeException("y"))
    }

    @Test fun aBigLogIsTrimmedToItsNewerHalfAtARecordBoundary() {
        AppLog.file.parentFile.mkdirs()
        val filler = "2026-01-01T00:00:00.000 INFO page Calendar filler=" + "x".repeat(900)
        AppLog.file.writeText((1..1200).joinToString("\n") { "$filler$it" } + "\n")
        assertTrue(AppLog.file.length() > 1_000_000)
        AppLog.info("page", "Gym")
        assertTrue(AppLog.file.length() < 700_000, "trimmed: ${AppLog.file.length()}")
        val all = lines()
        assertTrue(all.first().startsWith("2026-01-01T"), "starts on a whole record: ${all.first().take(40)}")
        assertTrue(all.last().endsWith("INFO page Gym"), "the new line is kept")
    }

    // ---- the phone link's journal ----

    private fun journal(sink: Capture, time: LongArray) = SyncJournal(sink) { time[0] }

    @Test fun theFirstFailureIsWrittenAndTheRepeatsAreNot() {
        val sink = Capture()
        val time = longArrayOf(0)
        val j = journal(sink, time)
        j.failed("Couldn't reach the phone at 192.168.1.50:47321 (timed out).", waiting = 2)
        repeat(200) { time[0] += 8_000; j.failed("Couldn't reach the phone at 192.168.1.50:47321 (timed out).", waiting = 2) }
        val unreachable = sink.lines.filter { it.contains("unreachable") && !it.contains("still") }
        assertEquals(1, unreachable.size, sink.lines.toString())
        assertTrue(unreachable.single().contains("<phone address>") && !unreachable.single().contains("192.168"), "the address is left out: $unreachable")
        assertTrue(sink.lines.size < 8, "200 attempts, a handful of lines: ${sink.lines.size}")
    }

    @Test fun aReminderComesEveryQuarterHourWhileItStaysAway() {
        val sink = Capture()
        val time = longArrayOf(0)
        val j = journal(sink, time)
        j.failed("no answer", 0)
        time[0] += 14 * 60_000; j.failed("no answer", 0)
        assertEquals(1, sink.lines.size)
        time[0] += 2 * 60_000; j.failed("no answer", 0)
        assertEquals(2, sink.lines.size)
        assertTrue(sink.lines.last().contains("still unreachable") && sink.lines.last().contains("away_min=16"), sink.lines.last())
    }

    @Test fun aNewReasonIsWrittenAndComingBackSaysHowLongItWasAway() {
        val sink = Capture()
        val time = longArrayOf(0)
        val j = journal(sink, time)
        j.failed("timed out", 1)
        time[0] += 60_000; j.failed("connection refused", 1)
        assertTrue(sink.lines.last().contains("reason changed: connection refused"))
        time[0] += 9 * 60_000; j.failed("connection refused", 4)
        j.succeeded(300, waiting = 4)
        val back = sink.lines.last()
        assertTrue(back.contains("phone reachable") && back.contains("was_away_min=10") && back.contains("tries=3") && back.contains("waiting=4"), back)
    }

    @Test fun aWorkingSyncIsQuietExceptTheFirstAndASlowOne() {
        val sink = Capture()
        val j = journal(sink, longArrayOf(0))
        j.succeeded(200, 0)
        repeat(50) { j.succeeded(250, 0) }
        assertEquals(1, sink.lines.size, "only 'reachable' once: ${sink.lines}")
        j.succeeded(7_500, 0)
        assertTrue(sink.lines.last().contains("slow-sync") && sink.lines.last().contains("ms=7500"))
    }

    // ---- freezes ----

    @Test fun aFreezeStartsContinuesAndEnds() {
        val d = FreezeDetector(thresholdMs = 3_000, repeatMs = 10_000)
        assertNull(d.update(900, 1_000))
        assertNull(d.update(2_900, 3_000), "just under the threshold")
        assertEquals(FreezeDetector.Change.Started(3_000), d.update(3_000, 4_000))
        assertNull(d.update(4_000, 5_000), "said once, not every second")
        assertNull(d.update(12_000, 13_000))
        // It stopped answering at t=1,000 (3 s before it was noticed at t=4,000), so at t=14,000 it has been frozen for 13 s.
        assertEquals(FreezeDetector.Change.Continues(13_000), d.update(13_000, 14_000), "again after ten seconds")
        assertEquals(FreezeDetector.Change.Ended(15_000), d.update(200, 16_000))
        assertNull(d.update(100, 17_000), "and quiet again")
        assertEquals(FreezeDetector.Change.Started(5_000), d.update(5_000, 30_000), "a second freeze is a new one")
    }

    @Test fun theWatchdogWritesAFreezeWithWhereItWasStuckAndWhenItEnded() {
        var now = 0L
        val pings = ArrayDeque<Runnable>()
        val watchdog = UiWatchdog(
            post = { pings.addLast(it) },
            uiStack = { listOf("com.example.a2desktop.ui.Slow.compute(Slow.kt:42)", "androidx.compose.ui.Foo.bar(Foo.kt:1)") },
            sink = AppLog,
            clock = { now },
            heap = { 100L to 1000L },
            heartbeat = {},
        )
        // A responsive window: every ping is answered at once.
        repeat(5) { now += 1_000; watchdog.tick(); while (pings.isNotEmpty()) pings.removeFirst().run() }
        assertTrue(lines().isEmpty(), "nothing to say while it answers: ${lines()}")
        // It stops answering: the pings pile up unanswered.
        repeat(5) { now += 1_000; watchdog.tick() }
        assertEquals(1, pings.size, "only one ping is left waiting, not one every second")
        val text = lines().joinToString("\n")
        assertTrue(text.contains("WARN freeze window not responding") && text.contains("stalled_s="), text)
        assertTrue(text.contains("  com.example.a2desktop.ui.Slow.compute(Slow.kt:42)"), "the stack says where it was stuck:\n$text")
        // And it answers again.
        now += 1_000; pings.removeFirst().run(); watchdog.tick()
        assertTrue(lines().last().contains("INFO freeze-ended window answering again"), lines().last())
    }

    @Test fun theWatchdogNotesNearlyFullMemoryOnlyWhenItIs() {
        var now = 0L
        var used = 100L
        val watchdog = UiWatchdog(post = { it.run() }, uiStack = { emptyList() }, sink = AppLog, clock = { now }, heap = { used to 1000L }, heartbeat = {})
        repeat(60) { now += 1_000; watchdog.tick() }
        assertTrue(lines().isEmpty(), "10% used: nothing")
        used = 900L
        repeat(60) { now += 1_000; watchdog.tick() }
        assertTrue(lines().single().contains("WARN memory memory nearly full") && lines().single().contains("used_mb="), lines().toString())
    }

    @Test fun theWatchdogKeepsTheRunningMarkerFreshEveryHalfMinute() {
        var beats = 0
        var now = 0L
        val watchdog = UiWatchdog(post = { it.run() }, uiStack = { emptyList() }, sink = AppLog, clock = { now }, heap = { 1L to 1000L }, heartbeat = { beats++ })
        repeat(90) { now += 1_000; watchdog.tick() }
        assertEquals(3, beats)
    }

    // ---- was the app closed properly ----

    @Test fun aNormalStartAndExitLeaveNoMarkerAndNoComplaint() {
        AppLifecycle.start("test")
        assertTrue(File(dir, "running.marker").exists(), "while it runs")
        AppLifecycle.stop()
        assertFalse(File(dir, "running.marker").exists(), "a clean exit takes it away")
        assertTrue(lines().any { it.contains("INFO start test") } && lines().any { it.contains("INFO exit clean") }, lines().toString())
        AppLifecycle.start("test")
        assertTrue(lines().none { it.contains("did not exit cleanly") }, "the next start has nothing to report")
        AppLifecycle.stop()
    }

    @Test fun aMarkerLeftBehindIsReportedAtTheNextStartWithWhenItWasLastAlive() {
        val marker = File(dir, "running.marker").also { it.writeText("2026-11-16T20:00:00\n") }
        marker.setLastModified(java.time.ZonedDateTime.of(2026, 11, 16, 20, 31, 0, 0, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())
        AppLifecycle.start()
        val warning = lines().single { it.contains("did not exit cleanly") }
        assertTrue(warning.contains("WARN lifecycle") && warning.contains("last_alive=2026-11-16T20:31") && warning.contains("started=2026-11-16T20:00:00"), warning)
        AppLifecycle.stop()
    }

    @Test fun anExitAfterACrashIsSaidSoAndKeepsTheMarkerForTheNextStart() {
        AppLifecycle.start()
        AppLifecycle.markCrashed()
        AppLifecycle.stop()
        assertTrue(lines().any { it.contains("WARN exit closed after a crash") })
        assertTrue(File(dir, "running.marker").exists(), "left so the next start reports it")
        File(dir, "running.marker").delete()
    }

    // ---- really ending when told to close (2026-11-30: Mimi stayed running ~1 min after "exit clean" while Windows tried to shut down) ----

    @Test fun theExitGuardEndsAProgramThatIsStillRunningAfterTheGracePeriodAndSaysWhatItWasWaitingOn() {
        var halted = 0
        val slept = mutableListOf<Long>()
        val guard = ExitGuard.arm(
            graceMs = 3_000, sleep = { slept += it },
            threads = { listOf("Thread-7 [WAITING]: sun.awt.windows.WToolkit.shutdown | java.lang.Thread.run") },
            halt = { halted++ },
        )
        guard.join(5_000)
        assertEquals(listOf(3_000L), slept, "it waits the grace period first")
        assertEquals(1, halted, "and then ends the program, once")
        assertTrue(guard.isDaemon, "the guard itself must never keep a closing program alive")
        val text = lines().joinToString("\n")
        assertTrue(text.contains("WARN exit still running after the shutdown hooks, ending it") && text.contains("waited_s=3.0"), text)
        assertTrue(text.contains("  Thread-7 [WAITING]: sun.awt.windows.WToolkit.shutdown"), "the log says what it was waiting on:\n$text")
    }

    @Test fun theExitGuardDoesNothingIfTheProgramEndsByItself() {
        var halted = 0
        val sleeping = java.util.concurrent.CountDownLatch(1)
        val guard = ExitGuard.arm(graceMs = 60_000, sleep = { sleeping.countDown(); Thread.sleep(it) }, threads = { emptyList() }, halt = { halted++ })
        assertTrue(sleeping.await(5, java.util.concurrent.TimeUnit.SECONDS), "it is waiting")
        guard.interrupt() // what the end of the program does to a daemon thread, near enough: it never gets to the end of its wait
        guard.join(5_000)
        assertEquals(0, halted)
        assertTrue(lines().none { it.contains("exit still running") }, lines().toString())
    }

    @Test fun theExitGuardIsPartOfTheShutdownHookInMain() {
        val main = File("src/main/kotlin/com/example/a2desktop/Main.kt").readText()
        assertTrue(Regex("""addShutdownHook\(Thread \{[^}]*AppLifecycle\.stop\(\)[^}]*ExitGuard\.arm\(\)""").containsMatchIn(main), "the hook that writes 'exit clean' also starts the guard")
    }

    @Test fun theThreadSummaryNamesTheWindowAndHookThreadsButNotTheOthers() {
        val release = java.util.concurrent.CountDownLatch(1)
        val waiting = java.util.concurrent.CountDownLatch(2)
        fun parked(name: String) = Thread({ waiting.countDown(); runCatching { release.await() } }, name).apply { isDaemon = true; start() }
        val window = parked("AWT-Test-Toolkit")
        val pool = parked("pool-9-thread-1")
        try {
            assertTrue(waiting.await(5, java.util.concurrent.TimeUnit.SECONDS))
            Thread.sleep(50) // let both settle into the wait
            val summary = liveThreadSummary()
            val line = summary.firstOrNull { it.startsWith("AWT-Test-Toolkit [") }
            assertTrue(line != null && line.contains("CountDownLatch"), "the window thread is listed with where it waits: $summary")
            assertTrue(summary.none { it.startsWith("pool-9-thread-1") }, "pool threads are left out: $summary")
        } finally {
            release.countDown()
            window.join(2_000); pool.join(2_000)
        }
    }
}
