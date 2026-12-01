package com.example.a2desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.CopyDataStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.StartupLaunch
import com.example.a2desktop.logic.ClipboardAccess
import com.example.a2desktop.logic.ClipboardRead
import com.example.a2desktop.logic.buildDataOnly
import com.example.a2desktop.logic.buildPromptWithData
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.SettingsDropdown
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Settings → Copy data (PC0.10.1, 2026-12-01): the drop-down in the settings panel with "Copy with prompt and data" (and its pencil) and "Copy data", pressed with real pointer events on the real panel.
 */
class CopyDataUiTest {
    private val today = LocalDate.of(2026, 10, 15)

    private class FakeClipboard(var works: Boolean = true) : ClipboardAccess {
        val writes = mutableListOf<String>()
        override fun read() = ClipboardRead.Empty
        override fun write(text: String): Boolean {
            if (!works) return false
            writes += text
            return true
        }
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        fun frames(n: Int = 8) = repeat(n) { time += 50_000_000; scene.render(time) }
        fun where(id: String): Rect? = dev.groups[id]?.bounds
        fun at(id: String): Rect = assertNotNull(where(id), "number $id is on screen (have ${dev.groups.keys.sorted()})")
        fun click(id: String) {
            val at: Offset = at(id).center
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            frames(8)
        }
    }

    private fun withData(): DesktopStore = DesktopStore(today).also { it.loadSampleData() }

    private fun rig(store: DesktopStore, copyData: CopyDataStore, clipboard: FakeClipboard): Rig {
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 700, height = 800, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    SettingsDropdown(open = true, startup = StartupLaunch.inMemory(), onClose = {}, store = store, copyData = copyData, clipboard = clipboard)
                }
            }
        }
        return Rig(scene, dev).also { it.frames(14) }
    }

    @Test fun copyDataIsADropDownThatOpensToTwoRowsAndAPencilAtTheEndOfTheFirst() {
        val r = rig(withData(), CopyDataStore(null), FakeClipboard())
        try {
            assertNotNull(r.where("0.10.1"), "Copy data is a row of the settings panel")
            assertNotNull(r.where("0.7"), "beside Start with Windows")
            assertNull(r.where("0.10.2"), "shut: only its title shows")
            r.click("0.10.1")
            val with = r.at("0.10.2")
            val pencil = r.at("0.10.3")
            val only = r.at("0.10.4")
            assertTrue(pencil.left >= with.right - 1f, "the pencil is at the end of the first row, right after its words")
            assertTrue(pencil.center.y in with.top - 8f..with.bottom + 8f, "level with it")
            assertTrue(only.top >= with.bottom - 1f, "Copy data is the row below")
            assertTrue(r.at("0.10.1").bottom <= with.top + 1f, "and both are under the title")
            r.click("0.10.1")
            assertNull(r.where("0.10.2"), "pressing the title again puts the rows away")
        } finally {
            r.scene.close()
        }
    }

    @Test fun copyDataPutsOnlyTheDataOnTheClipboardAndSaysSo() {
        val store = withData()
        val clipboard = FakeClipboard()
        val r = rig(store, CopyDataStore(null), clipboard)
        try {
            r.click("0.10.1")
            assertNull(r.where("0.10.5"), "nothing said before a copy")
            r.click("0.10.4")
            val text = clipboard.writes.single()
            assertEquals(buildDataOnly(store.copyDataInput()), text)
            assertTrue(text.startsWith("2. Calendar Habit Data"), text.take(60))
            assertFalse(text.contains("1. AI Prompt") || text.contains("My specific request"), "no prompt in this one")
            assertNotNull(r.where("0.10.5"), "and it says it copied")
        } finally {
            r.scene.close()
        }
    }

    @Test fun copyWithPromptAndDataPutsTheInstructionsTheRequestAndTheData() {
        val store = withData()
        val copyData = CopyDataStore(null).also { it.savePrompt("How did my week go?") }
        val clipboard = FakeClipboard()
        val r = rig(store, copyData, clipboard)
        try {
            r.click("0.10.1")
            r.click("0.10.2")
            val text = clipboard.writes.single()
            assertEquals(buildPromptWithData(store.copyDataInput(), "How did my week go?"), text)
            assertTrue(text.startsWith("1. AI Prompt\nYou are analysing"), text.take(60))
            assertTrue(text.contains("My specific request: How did my week go?"))
            assertNotNull(r.where("0.10.5"))
        } finally {
            r.scene.close()
        }
    }

    @Test fun thePencilOpensTheRequestWindowWithoutCopyingAndDoneClosesIt() {
        val clipboard = FakeClipboard()
        val r = rig(withData(), CopyDataStore(null), clipboard)
        try {
            r.click("0.10.1")
            assertNull(r.where("0.10.6"), "the window is not open yet")
            r.click("0.10.3")
            assertNotNull(r.where("0.10.6"), "the pencil opens the window that edits the request")
            assertNotNull(r.where("0.10.7"), "with a box to type in")
            assertTrue(clipboard.writes.isEmpty(), "pressing the pencil copies nothing")
            r.click("0.10.99")
            assertNull(r.where("0.10.6"), "Done puts it away")
        } finally {
            r.scene.close()
        }
    }

    @Test fun withNothingFromThePhoneYetNothingIsCopiedAndItSaysWhy() {
        val clipboard = FakeClipboard()
        val r = rig(DesktopStore(today), CopyDataStore(null), clipboard)
        try {
            r.click("0.10.1")
            r.click("0.10.4")
            assertTrue(clipboard.writes.isEmpty(), "an empty copy would only hide that the phone hasn't sent anything")
            assertNotNull(r.where("0.10.5"), "it says so instead")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aClipboardThatRefusesIsReportedNotHidden() {
        val clipboard = FakeClipboard(works = false)
        val r = rig(withData(), CopyDataStore(null), clipboard)
        try {
            r.click("0.10.1")
            r.click("0.10.2")
            assertTrue(clipboard.writes.isEmpty())
            assertNotNull(r.where("0.10.5"), "it says it couldn't")
        } finally {
            r.scene.close()
        }
    }
}
