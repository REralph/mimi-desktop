package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.NAV_BAR_DP
import com.example.a2desktop.ui.Page
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.Bitmap

/**
 * The top bar (2026-11-26): slim (46 dp), the Reference mode button — a plain button with a line of white neon under it while it is on — and the ⚙ at the far right that drops the settings panel down
 * (Start with Windows is the one setting in it so far), as tall as its items, with a neon tube round it.
 */
@OptIn(ExperimentalComposeUiApi::class)
class TopBarTest {
    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        fun settle(frames: Int = 14): Bitmap {
            var last: org.jetbrains.skia.Image? = null
            repeat(frames) {
                time += 50_000_000
                last?.close()
                last = scene.render(time)
            }
            return Bitmap.makeFromImage(last!!).also { last!!.close() }
        }

        /** Where group [id] is (Reference mode is only switched on while looking, so its labels never catch a click or tint a picture). */
        fun where(id: String): Rect? {
            val wasOn = dev.enabled
            if (!wasOn) dev.toggle()
            settle(3)
            val bounds = dev.groups[id]?.bounds
            if (!wasOn) dev.toggle()
            settle(3)
            return bounds
        }

        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000).close()
            time += 16_000_000
            settle()
        }

        fun clickGroup(id: String) = click(assertNotNull(where(id), "group $id").center)

        /** Saves what is on screen to build/test-shots, to look at. */
        fun shot(name: String) {
            val bitmap = settle()
            java.io.File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(bitmap).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        }
    }

    private fun rig(page: Page = Page.CALENDAR): Rig {
        val store = DesktopStore().also { it.loadSampleData() }
        val link = LinkController(store, LinkStorage(Files.createTempDirectory("a2-topbar").toFile()), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val scene = ImageComposeScene(width = 1360, height = 860, density = Density(1f)) { A2Theme { A2App(store, link, page, dev = dev) } }
        return Rig(scene, dev).also { it.settle() }
    }

    /** How many pixels of [area] satisfy [test] (a pixel's red, green and blue as 0..255). */
    private fun Bitmap.count(area: Rect, test: (Int, Int, Int) -> Boolean): Int {
        var n = 0
        for (y in area.top.toInt().coerceAtLeast(0) until area.bottom.toInt().coerceAtMost(height)) for (x in area.left.toInt().coerceAtLeast(0) until area.right.toInt().coerceAtMost(width)) {
            val c = getColor(x, y)
            if (test((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)) n++
        }
        return n
    }

    // ---- the bar ----

    @Test fun theBarIsSlimAndEveryButtonInItFitsInsideIt() {
        val r = rig()
        try {
            assertEquals(46, NAV_BAR_DP, "slimmed from 64 on 2026-11-26")
            val bar = assertNotNull(r.where("0.1"), "the navigation bar")
            assertEquals(46f, bar.height, 0.5f)
            listOf("0.2", "0.8", "0.9").forEach { id ->
                val b = assertNotNull(r.where(id), "button $id")
                assertTrue(b.top >= bar.top && b.bottom <= bar.bottom, "$id (${b.top}..${b.bottom}) is inside the bar (${bar.top}..${bar.bottom})")
            }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSettingsButtonIsAtTheFarRightOfTheBarAfterThePhoneButton() {
        val r = rig()
        try {
            val phone = assertNotNull(r.where("0.8"), "the phone icon")
            val settings = assertNotNull(r.where("0.9"), "the settings button (PC0.9)")
            val bar = assertNotNull(r.where("0.1"))
            assertTrue(settings.left >= phone.right, "after the phone")
            assertTrue(bar.right - settings.right < 40f, "all the way to the right (${bar.right - settings.right} dp from the edge)")
            assertEquals(bar.center.y, settings.center.y, 6f, "centred in the bar")
            assertNull(r.where("0.7"), "Start with Windows is no longer in the bar")
        } finally {
            r.scene.close()
        }
    }

    @Test fun thePhoneButtonIsJustTheBigJellyPhoneWithNoWordUnderItAndNoRingRoundIt() {
        val r = rig()
        try {
            val bar = assertNotNull(r.where("0.1"), "the navigation bar")
            val phone = assertNotNull(r.where("0.8"), "the phone icon (PC0.8)")
            assertTrue(phone.height >= 38f, "the phone fills the bar from top to bottom (it was 22 dp with a word under it): ${phone.height} dp")
            assertTrue(bar.height - phone.height < 8f, "with only a sliver of bar left over (${bar.height} against ${phone.height}), so there is no room for a word under it")
            assertTrue(phone.top >= bar.top && phone.bottom <= bar.bottom, "and it is inside the bar")
            r.shot("topbar_phone_button")
        } finally {
            r.scene.close()
        }
    }

    // ---- the settings drop-down ----

    @Test fun theDropDownDropsFromTheRightAsTallAsItsItemsAndHoldsStartWithWindows() {
        val r = rig()
        try {
            assertNull(r.where("0.10"), "not open yet")
            r.clickGroup("0.9")
            val panel = assertNotNull(r.where("0.10"), "the settings drop-down (PC0.10)")
            val bar = r.where("0.1")!!
            assertTrue(panel.top >= bar.bottom - 8f && panel.top <= bar.bottom + 8f, "it hangs from the bar (${panel.top} vs the bar's bottom ${bar.bottom})")
            assertTrue(1360f - panel.right < 24f, "on the right side (${1360f - panel.right} dp from the edge)")
            assertTrue(panel.width in 240f..340f, "narrow: ${panel.width} dp")
            assertTrue(panel.height < 210f, "as tall as its two items need (Start with Windows and the shut Copy data drop-down), not the whole window: ${panel.height} dp")
            val row = assertNotNull(r.where("0.7"), "Start with Windows (PC0.7)")
            assertTrue(row.left >= panel.left && row.right <= panel.right && row.top >= panel.top && row.bottom <= panel.bottom, "it is a row of the panel")
            assertNotNull(r.where("0.7.1"), "with its switch")
            val copy = assertNotNull(r.where("0.10.1"), "Copy data (PC0.10.1), added 2026-12-01")
            assertTrue(copy.left >= panel.left && copy.right <= panel.right && copy.top >= row.bottom && copy.bottom <= panel.bottom, "a row of the panel, under Start with Windows")
            assertNull(r.where("0.10.2"), "shut: its two rows are not showing")
            assertNull(r.where("0.2")?.takeIf { it.top > panel.top && it.bottom < panel.bottom }, "the Reference mode button stays in the bar, not in the panel")
            r.settle()
            val bmp = r.settle()
            java.io.File("build/test-shots").also { it.mkdirs() }.resolve("settings_dropdown.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(bmp).encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes)
        } finally {
            r.scene.close()
        }
    }

    @Test fun theDropDownHasANeonTubeAndHazeRoundIt() {
        val r = rig()
        try {
            r.clickGroup("0.9")
            val panel = r.where("0.10")!!
            val bmp = r.settle()
            // The blue-white neon: more blue than red, and bright. Count it in a band along the panel's edge and in the haze just outside the left edge.
            val neon = { red: Int, green: Int, blue: Int -> blue > 90 && blue - red > 35 && green > 60 } // the tube is drawn at under half strength, so a dim blue-white
            val edge = Rect(panel.left - 2f, panel.top + 8f, panel.left + 6f, panel.bottom - 8f)
            val haze = Rect(panel.left - 14f, panel.top + 8f, panel.left - 3f, panel.bottom - 8f)
            assertTrue(bmp.count(edge, neon) > 30, "the neon tube along the edge (${bmp.count(edge, neon)} pixels)")
            val far = Rect(panel.left - 120f, panel.top + 8f, panel.left - 90f, panel.bottom - 8f)
            assertTrue(bmp.count(haze) { red, green, blue -> blue - red > 12 && blue > 60 } > bmp.count(far) { red, green, blue -> blue - red > 12 && blue > 60 }, "a haze that fades with distance")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aClickElsewherePutsTheDropDownAwayAndSoDoesTheButtonAgain() {
        val r = rig()
        try {
            r.clickGroup("0.9")
            assertNotNull(r.where("0.10"))
            r.click(Offset(400f, 500f)) // somewhere on the page
            r.settle(20)
            assertNull(r.where("0.10"), "a click elsewhere puts it away")
            r.clickGroup("0.9")
            assertNotNull(r.where("0.10"))
            r.clickGroup("0.9")
            r.settle(20)
            assertNull(r.where("0.10"), "and so does the button again")
            r.clickGroup("0.9")
            val panel = r.where("0.10")!!
            r.click(Offset(panel.center.x, panel.top + 8f)) // a blank part of the panel itself
            assertNotNull(r.where("0.10"), "a click on the panel's own blank part leaves it open")
        } finally {
            r.scene.close()
        }
    }

    // ---- the Reference mode button ----

    @Test fun referenceModeIsAPlainButtonWithAWhiteNeonLineUnderItWhileItIsOn() {
        val r = rig()
        try {
            val group = r.where("0.2")!!
            // The button is the left part of the group (the rest is the room kept for "Copy all"); its bottom edge is the group's bottom.
            val strip = Rect(group.left + 20f, group.bottom - 6f, group.left + 80f, group.bottom + 14f)
            val white = { red: Int, green: Int, blue: Int -> red > 215 && green > 215 && blue > 215 }
            val off = r.settle().count(strip, white)
            assertEquals(0, off, "off: no white light under the button")
            r.click(group.center.let { Offset(group.left + 40f, it.y) })
            assertTrue(r.dev.enabled, "pressed once: Reference mode is on (it is a button, not a switch you have to aim)")
            // (Labels are drawn now, but none lies on the strip: they sit on the sections, below the bar.)
            val on = r.settle().count(strip, white)
            assertTrue(on > 15, "on: a line of white neon under it ($on white pixels)")
            r.click(Offset(group.left + 40f, group.center.y))
            assertFalse(r.dev.enabled, "pressed again: off")
            assertEquals(0, r.settle().count(strip, white), "and the light goes out")
        } finally {
            r.scene.close()
        }
    }

    @Test fun referenceModeIsNoLongerASwitchNorItsLabelUnderASwitch() {
        val r = rig()
        try {
            val group = r.where("0.2")!!
            assertTrue(group.height <= 30f, "one button's height, not a switch with its words under it: ${group.height} dp")
            assertEquals(46f, r.where("0.1")!!.height, 0.5f)
        } finally {
            r.scene.close()
        }
    }
}
