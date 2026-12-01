package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.ui.theme.NeonTick
import com.example.a2.ui.theme.WHITE_GLOW_REACH_DP
import com.example.a2.ui.theme.whiteGlow
import com.example.a2desktop.theme.GlassCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The phone's own files for the neon tick and the white glow round the cards (ui/theme/NeonTick.kt, ui/theme/WhiteGlow.kt), compiled here and driven with real pointer events and drawn at phone size — the
 * glow is also compared with the desktop's own, which it has to match. (The swipe between months that was tested here until 2026-11-28 is gone: the month grid scrolls now, see PhoneMonthScrollTest.)
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneThemeTest {
    private var time = 0L

    private fun ImageComposeScene.frames(n: Int = 4): Bitmap {
        repeat(n) { time += 50_000_000; render(time) }
        return Bitmap.makeFromImage(render(time + 50_000_000))
    }

    private fun ImageComposeScene.drag(from: Offset, to: Offset, steps: Int = 8) {
        time += 100_000_000
        sendPointerEvent(PointerEventType.Move, from)
        sendPointerEvent(PointerEventType.Press, from, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        render(time)
        for (i in 1..steps) {
            val at = from + (to - from) * (i / steps.toFloat())
            time += 16_000_000
            sendPointerEvent(PointerEventType.Move, at, buttons = PointerButtons(isPrimaryPressed = true))
            render(time)
        }
        sendPointerEvent(PointerEventType.Release, to, button = PointerButton.Primary)
        render(time + 16_000_000)
        time += 16_000_000
    }

    private fun ImageComposeScene.tap(at: Offset) = drag(at, at, steps = 1)

    // ---- the neon tick ----

    private class TickRig(val done: Boolean, val presumed: Boolean = false, val small: Boolean = false) {
        var clicks = 0
        val scene = ImageComposeScene(width = 100, height = 100, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = androidx.compose.ui.Alignment.Center) {
                NeonTick(done = done, presumed = presumed, small = small, onClick = { clicks++ })
            }
        }
    }

    private fun Bitmap.count(test: (Int, Int, Int) -> Boolean): Int {
        var n = 0
        for (y in 0 until height) for (x in 0 until width) {
            val c = getColor(x, y)
            if (test((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)) n++
        }
        return n
    }

    @Test fun aTickedTickIsNeonGreenWithAGlowAndAnUntickedOneIsDimWhiteWithNoGreen() {
        val on = TickRig(done = true)
        val off = TickRig(done = false)
        val presumed = TickRig(done = false, presumed = true)
        try {
            val neon = on.scene.frames().count { r, g, b -> g > 220 && r < 120 && b < 100 }
            val glow = on.scene.frames().count { r, g, b -> g in 25..150 && r < 70 && g > r + 20 }
            assertTrue(neon > 15, "the ✓ is the bright neon green ($neon pixels)")
            assertTrue(glow > neon, "with a softer glow round it ($glow pixels of glow)")
            assertEquals(0, off.scene.frames().count { r, g, b -> g > r + 30 }, "unticked: no green at all")
            assertTrue(off.scene.frames().count { r, g, b -> r > 60 && g > 60 && b > 60 } > 10, "unticked: a dim white ✓ is there")
            val soft = presumed.scene.frames().count { r, g, b -> g > r + 20 && g > 120 }
            assertTrue(soft > 10 && soft < on.scene.frames().count { r, g, b -> g > r + 20 && g > 120 } + 1, "presumed: a soft green one")
        } finally {
            listOf(on, off, presumed).forEach { it.scene.close() }
        }
    }

    @Test fun theTickIsSmallerWhenAskedAndStillPressable() {
        val big = TickRig(done = true)
        val small = TickRig(done = true, small = true)
        try {
            val bigPixels = big.scene.frames().count { r, g, b -> g > 220 && r < 120 && b < 100 }
            val smallPixels = small.scene.frames().count { r, g, b -> g > 220 && r < 120 && b < 100 }
            assertTrue(smallPixels in 1 until bigPixels, "the small ✓ is drawn smaller ($smallPixels against $bigPixels)")
            small.scene.tap(Offset(50f, 50f))
            small.scene.tap(Offset(40f, 40f))
            assertEquals(2, small.clicks, "but the pressable square is the same: both presses land")
            // A press right at the edge of the 30 dp square still counts, one outside it does not.
            big.scene.tap(Offset(50f + 14f, 50f))
            assertEquals(1, big.clicks)
            big.scene.tap(Offset(50f + 22f, 50f))
            assertEquals(1, big.clicks, "outside the square nothing is pressed")
        } finally {
            big.scene.close()
            small.scene.close()
        }
    }

    @Test fun aTickDrawsItselfInWhenItIsTickedButIsSimplyThereWhenItStartsTicked() {
        var done by mutableStateOf(false)
        val scene = ImageComposeScene(width = 100, height = 100, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = androidx.compose.ui.Alignment.Center) { NeonTick(done = done, onClick = {}) }
        }
        val startsTicked = TickRig(done = true)
        try {
            val green = { b: Bitmap -> b.count { r, g, bl -> g > 200 && r < 140 && bl < 120 } }
            assertEquals(0, green(scene.frames()), "not ticked: no green")
            done = true
            val first = green(scene.frames(1))
            val later = green(scene.frames(12))
            assertTrue(later > 15, "ticked: neon green ($later)")
            assertTrue(first < later, "it draws itself in over a moment: $first then $later")
            assertTrue(green(startsTicked.scene.frames(1)) >= later - 2, "one that starts ticked is simply there, whole, on the first frame")
            done = false
            val gone = green(scene.frames(14))
            assertEquals(0, gone, "taken back it runs out again")
        } finally {
            scene.close()
            startsTicked.scene.close()
        }
    }

    // ---- the white glow ----

    /** The brightest channel along a line going out from the middle of the left edge of a 200 x 120 box at x = 100 ... the box's left edge. */
    private fun outwardProfile(bitmap: Bitmap, boxLeft: Int, y: Int): List<Int> =
        (1..WHITE_GLOW_REACH_DP).map { d -> val c = bitmap.getColor(boxLeft - d, y); maxOf((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF) }

    private fun glowScene(phone: Boolean): Bitmap {
        val scene = ImageComposeScene(width = 300, height = 220, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                val box = Modifier.padding(50.dp).size(200.dp, 120.dp)
                if (phone) {
                    Box(box.whiteGlow(RoundedCornerShape(20.dp)).background(Color(0xFF18191C), RoundedCornerShape(20.dp)))
                } else {
                    Box(box) { GlassCard(modifier = Modifier.fillMaxSize()) {} }
                }
            }
        }
        try {
            return scene.frames()
        } finally {
            scene.close()
        }
    }

    @Test fun thePhonesWhiteGlowMatchesTheDesktopsOutsideTheBoxAndLeavesTheInsideAlone() {
        val desktop = glowScene(phone = false)
        val phone = glowScene(phone = true)
        val d = outwardProfile(desktop, 50, 110)
        val p = outwardProfile(phone, 50, 110)
        // Both are a pale halo that fades away outward: compare them step by step (the two are drawn differently — a blur and a stack of outlines — so they agree closely, not exactly).
        d.zip(p).forEachIndexed { i, (a, b) -> assertTrue(kotlin.math.abs(a - b) <= 5, "${i + 1} px out: desktop $a, phone $b (desktop $d, phone $p)") }
        assertTrue(p.first() > p.last() + 8, "it is brightest at the edge and fades: $p")
        // Nothing is painted inside the box by the glow: the box's own colour is untouched in the middle.
        val c = phone.getColor(150, 110)
        assertEquals(0x18, (c shr 16) and 0xFF)
        assertFalse(p.any { it > 80 }, "never a bright rim: $p")
    }
}
