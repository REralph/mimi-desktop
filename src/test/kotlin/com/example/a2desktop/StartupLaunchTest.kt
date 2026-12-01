package com.example.a2desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.InMemoryRunAtSignIn
import com.example.a2desktop.data.RegistryRunAtSignIn
import com.example.a2desktop.data.StartupLaunch
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.SettingsDropdown
import java.nio.file.Files
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Assume.assumeTrue

/** "Start with Windows": the choice, what it puts in Windows' start list, the real registry through reg.exe, and the switch in the top bar. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class StartupLaunchTest {
    private val exe = """C:\Users\Someone\AppData\Local\Programs\Mimi\Mimi.exe"""

    private fun launch(list: InMemoryRunAtSignIn = InMemoryRunAtSignIn(), path: String? = exe, file: java.io.File? = null) = StartupLaunch(file, list, { path })

    @Test fun itIsOnUntilTheUserSwitchesItOffAndWindowsIsToldAtStart() {
        val list = InMemoryRunAtSignIn()
        val startup = launch(list)
        assertTrue(startup.enabled, "on by default")
        assertNull(list.get("Mimi"), "nothing is changed until the app applies it")
        startup.apply()
        assertEquals("\"$exe\"", list.get("Mimi"), "the path of Mimi.exe, in quotes, under the name Mimi")
        assertTrue(startup.isRegistered())
    }

    @Test fun switchingItOffTakesTheEntryOutAndSwitchingItOnPutsItBack() {
        val list = InMemoryRunAtSignIn()
        val startup = launch(list).also { it.apply() }
        startup.turn(false)
        assertFalse(startup.enabled)
        assertNull(list.get("Mimi"), "gone from Windows' list")
        assertFalse(startup.isRegistered())
        startup.turn(true)
        assertTrue(startup.enabled)
        assertEquals("\"$exe\"", list.get("Mimi"))
    }

    @Test fun anEntryThatWentMissingOrPointsAtAnOldPlaceIsMadeRightAtEveryStart() {
        val list = InMemoryRunAtSignIn()
        val startup = launch(list)
        list.entries["Mimi"] = "\"D:\\old place\\Mimi.exe\""
        startup.apply()
        assertEquals("\"$exe\"", list.get("Mimi"), "it follows the program to where it is now")
        list.entries.clear()
        startup.apply()
        assertEquals("\"$exe\"", list.get("Mimi"), "and comes back if something took it out")
    }

    @Test fun withTheSwitchOffAnEntryLeftBehindIsRemovedAtStart() {
        val list = InMemoryRunAtSignIn()
        val startup = launch(list)
        startup.choose(false)
        list.entries["Mimi"] = "\"$exe\""
        startup.apply()
        assertNull(list.get("Mimi"))
    }

    @Test fun aCopyThatIsNotTheInstalledProgramNeverRegistersItself() {
        val list = InMemoryRunAtSignIn()
        val startup = launch(list, path = null)
        assertFalse(startup.available)
        startup.apply()
        startup.turn(true)
        assertTrue(list.entries.isEmpty(), "run from a build or an IDE, it leaves Windows' list alone")
        assertNull(startup.command())
    }

    @Test fun otherEntriesInWindowsListAreNeverTouched() {
        val list = InMemoryRunAtSignIn().also { it.entries["OneDrive"] = "\"C:\\x\\OneDrive.exe\"" }
        val startup = launch(list)
        startup.apply()
        startup.turn(false)
        assertEquals(mapOf("OneDrive" to "\"C:\\x\\OneDrive.exe\""), list.entries)
    }

    @Test fun theChoiceIsKeptForNextTimeAndWrittenDownTheFirstTime() {
        val f = Files.createTempDirectory("a2-startup").resolve("startup.json").toFile()
        val first = launch(file = f)
        assertFalse(f.exists(), "nothing is written just by looking")
        first.apply()
        assertTrue(f.exists(), "the first start writes the default down")
        assertTrue(launch(file = f).enabled)
        first.turn(false)
        assertFalse(launch(file = f).enabled, "off stays off after a restart")
        assertTrue(f.readText().contains("false"))
        f.writeText("not json at all")
        assertTrue(launch(file = f).enabled, "an unreadable file just means the default")
    }

    @Test fun theInMemoryOneNeverTouchesWindows() {
        val startup = StartupLaunch.inMemory(exe)
        startup.apply()
        startup.turn(false)
        assertTrue(RegistryRunAtSignIn().get("MimiNeverRegisteredByTests") == null)
        assertNull(StartupLaunch.runningExe(), "a test run isn't the installed Mimi.exe")
    }

    // ---- the real registry, through reg.exe, in a throwaway key ----

    @Test fun theRealWindowsListKeepsTheQuotedPathExactlyAndOnlyMimisEntry() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows", ignoreCase = true))
        val key = "HKCU\\Software\\MimiTests\\Run-${UUID.randomUUID()}"
        val list = RegistryRunAtSignIn(key)
        try {
            assertNull(list.get("Mimi"), "nothing there yet")
            val spaced = "\"C:\\Program Files\\My Apps\\Mimi.exe\""
            assertTrue(list.set("Mimi", spaced))
            assertEquals(spaced, list.get("Mimi"), "the quotes (a path with a space needs them) come back exactly")
            val plain = "\"$exe\""
            assertTrue(list.set("Mimi", plain), "setting again replaces it")
            assertEquals(plain, list.get("Mimi"))
            assertTrue(list.set("Other", "\"C:\\x\\Other.exe\""))
            assertTrue(list.remove("Mimi"))
            assertNull(list.get("Mimi"))
            assertNotNull(list.get("Other"), "only Mimi's own entry was removed")
            assertTrue(list.remove("Mimi"), "taking out what isn't there is fine")
        } finally {
            ProcessBuilder("reg", "delete", key, "/f").redirectErrorStream(true).start().also { it.inputStream.readBytes(); it.waitFor() }
        }
    }

    @Test fun theWholeThingThroughTheRealRegistryWithAThrowawayKey() {
        assumeTrue(System.getProperty("os.name").startsWith("Windows", ignoreCase = true))
        val key = "HKCU\\Software\\MimiTests\\Run-${UUID.randomUUID()}"
        val real = RegistryRunAtSignIn(key)
        try {
            val startup = StartupLaunch(null, real, { exe })
            startup.apply()
            assertEquals("\"$exe\"", real.get("Mimi"))
            startup.turn(false)
            assertNull(real.get("Mimi"))
        } finally {
            ProcessBuilder("reg", "delete", key, "/f").redirectErrorStream(true).start().also { it.inputStream.readBytes(); it.waitFor() }
        }
    }

    // ---- the switch (a row of the settings drop-down since 2026-11-26) ----

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        fun settle(frames: Int = 6) = repeat(frames) { time += 50_000_000; scene.render(time) }
        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            time += 16_000_000
        }
        fun group(id: String) = assertNotNull(dev.groups[id], "group $id is on screen").bounds
    }

    /** The settings drop-down (open) with Start with Windows in it: the switch is PC0.7.1 (the row is PC0.7). */
    private fun rig(startup: StartupLaunch): Rig {
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 500, height = 300, density = Density(1f)) {
            A2Theme { CompositionLocalProvider(LocalDevMode provides dev) { SettingsDropdown(open = true, startup = startup, onClose = {}) } }
        }
        return Rig(scene, dev).also { it.settle(14) }
    }

    @Test fun theSwitchTurnsItOffAndOnAndChangesWindowsListInTheBackground() {
        val list = InMemoryRunAtSignIn()
        val startup = StartupLaunch(null, list, { exe }).also { it.apply() }
        val r = rig(startup)
        try {
            r.click(r.group("0.7.1").center)
            assertFalse(startup.enabled, "one press: off")
            waitFor { list.get("Mimi") == null }
            assertNull(list.get("Mimi"), "and Windows' list loses it")
            r.click(r.group("0.7.1").center)
            assertTrue(startup.enabled, "pressed again: on")
            waitFor { list.get("Mimi") != null }
            assertEquals("\"$exe\"", list.get("Mimi"))
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSwitchDoesNothingInACopyThatIsNotTheInstalledProgram() {
        val list = InMemoryRunAtSignIn()
        val startup = StartupLaunch(null, list, { null })
        val r = rig(startup)
        try {
            r.click(r.group("0.7.1").center)
            assertTrue(startup.enabled, "greyed out: a press changes nothing")
            assertTrue(list.entries.isEmpty())
        } finally {
            r.scene.close()
        }
    }

    private fun waitFor(timeoutMs: Long = 3000, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!condition() && System.currentTimeMillis() < end) Thread.sleep(25)
    }
}
