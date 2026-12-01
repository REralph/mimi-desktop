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
import com.example.a2desktop.link.LinkSnapshot
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.WHEEL_HIDE_MS
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The month wheel (PC1.18, 2026-11-29) on the real Calendar page: scrolling the month grid slides a card in between the Supplements (PC1.8) and the Skin care (PC1.5) that names the months going past, the
 * Supplements fold themselves down to make room, and a moment after the scrolling stops the card goes again — leaving the Supplements folded. Found by Reference-mode numbers.
 */
@OptIn(ExperimentalComposeUiApi::class)
class MonthWheelUiTest {
    private val today = LocalDate.of(2026, 11, 11)

    // The build starts the Skin care and Supplements cards full size in the tests (older tests expect the whole card); the Supplements only fold themselves when they are minimised-with-an-arrow (the user's own
    // setting), so these tests start them that way.
    private var cardsBefore: String? = null

    @BeforeTest fun startMinimised() {
        cardsBefore = System.getProperty("a2desktop.cards")
        System.setProperty("a2desktop.cards", "minimised")
    }

    @AfterTest fun putTheSwitchBack() {
        if (cardsBefore == null) System.clearProperty("a2desktop.cards") else System.setProperty("a2desktop.cards", cardsBefore!!)
    }

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
    }

    private fun rig(): Rig {
        val store = DesktopStore(today)
        store.applySnapshot(LinkSnapshot(generatedAtMillis = 1, todayEpochDay = today.toEpochDay(), deviceName = "Phone"))
        val dir = Files.createTempDirectory("a2-month-wheel").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode()
        val scene = ImageComposeScene(width = 1360, height = 1000, density = Density(1f)) { A2Theme { A2App(store, link, Page.CALENDAR, dev = dev) } }
        return Rig(scene, dev).also { it.settle() }
    }

    private fun Rig.settle(frames: Int = 16): Image {
        var image: Image? = null
        repeat(frames) {
            time += 50_000_000
            image?.close()
            image = scene.render(time)
        }
        return image!!
    }

    private fun Rig.where(id: String): Rect? {
        dev.enabled = true
        settle(3)
        val bounds = dev.groups[id]?.bounds
        dev.toggle()
        settle(3)
        return bounds
    }

    private fun Rig.click(at: Offset) {
        time += 100_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(time).close()
        scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
        scene.render(time + 16_000_000).close()
        time += 16_000_000
        settle()
    }

    private fun Rig.wheel(at: Offset, notches: Float) {
        time += 20_000_000
        scene.sendPointerEvent(PointerEventType.Move, at)
        scene.sendPointerEvent(PointerEventType.Scroll, at, scrollDelta = Offset(0f, notches))
        time += 16_000_000
        scene.render(time).close()
        settle(6)
    }

    private fun Rig.shot(name: String) {
        File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(settle().encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }

    /** Opens the Supplements card if it is folded (its arrow, PC1.8.12), so there is something for the wheel to fold. */
    private fun Rig.openSupplements() {
        if (where("1.8.1") == null) click(assertNotNull(where("1.8.12"), "the Supplements arrow (PC1.8.12)").center)
        assertNotNull(where("1.8.1"), "the Supplements list is open")
    }

    @Test fun scrollingTheMonthGridBringsTheWheelUpBetweenTheSupplementsAndTheSkinCareAndFoldsTheSupplements() {
        val r = rig()
        try {
            r.openSupplements()
            assertNull(r.where("1.18"), "no wheel while nothing is scrolling")
            val supplementsBefore = assertNotNull(r.where("1.8"))
            val grid = assertNotNull(r.where("1.2.1"), "the scrolling weeks")
            r.wheel(grid.center, 3f)
            val wheel = assertNotNull(r.where("1.18"), "the month wheel (PC1.18) comes up while the grid scrolls")
            val supplements = assertNotNull(r.where("1.8"))
            val skin = assertNotNull(r.where("1.5"))
            assertTrue(supplements.bottom <= wheel.top + 1f && wheel.bottom <= skin.top + 1f, "it sits between the Supplements ($supplements) and the Skin care ($skin): $wheel")
            assertNull(r.where("1.8.1"), "and the Supplements have folded themselves down")
            assertTrue(supplements.height < supplementsBefore.height, "so the card is shorter: ${supplements.height} against ${supplementsBefore.height}")
            r.shot("month_wheel_up")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theWheelGoesAfterTheScrollingStopsAndTheSupplementsStayFolded() {
        val before = WHEEL_HIDE_MS
        WHEEL_HIDE_MS = 300L
        val r = rig()
        try {
            r.openSupplements()
            r.wheel(assertNotNull(r.where("1.2.1")).center, 3f)
            assertNotNull(r.where("1.18"), "up while scrolling")
            Thread.sleep(700)
            r.settle(40)
            assertNull(r.where("1.18"), "gone once the scrolling has stopped for a moment")
            assertNull(r.where("1.8.1"), "and the Supplements are still folded: they stay as they were left")
        } finally {
            WHEEL_HIDE_MS = before
            r.scene.close()
        }
    }

    @Test fun withFullSizeAlwaysTheSupplementsStayOpenWhileTheWheelComesUp() {
        System.setProperty("a2desktop.cards", "expanded") // the user's setting "full size always": the card has no arrow and nothing folds it (put back by putTheSwitchBack)
        val r = rig()
        try {
            assertNotNull(r.where("1.8.1"), "the Supplements list is open from the start")
            assertNull(r.where("1.8.12"), "and there is no arrow to fold it")
            r.wheel(assertNotNull(r.where("1.2.1")).center, 3f)
            assertNotNull(r.where("1.18"), "the wheel comes up all the same")
            assertNotNull(r.where("1.8.1"), "and the Supplements stay as the setting says: full size")
        } finally {
            r.scene.close()
        }
    }

    @Test fun scrollingAgainBringsItBackAndKeepsItWhileTheScrollingGoesOn() {
        val before = WHEEL_HIDE_MS
        WHEEL_HIDE_MS = 700L
        val r = rig()
        try {
            val grid = assertNotNull(r.where("1.2.1")).center
            r.wheel(grid, 2f)
            assertNotNull(r.where("1.18"))
            // Another turn of the wheel inside the five seconds (here 0.7 s) keeps it up past the first one's end.
            Thread.sleep(400)
            r.wheel(grid, 2f)
            Thread.sleep(400)
            r.settle(4)
            assertNotNull(r.where("1.18"), "still there: the second scroll started the wait again")
            Thread.sleep(1_000)
            r.settle(40)
            assertNull(r.where("1.18"), "and gone once it has really stopped")
            assertEquals(null, r.where("1.18"))
        } finally {
            WHEEL_HIDE_MS = before
            r.scene.close()
        }
    }
}
