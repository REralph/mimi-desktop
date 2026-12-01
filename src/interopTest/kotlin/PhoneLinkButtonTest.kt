package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2.ui.calendar.PHONE_LINK_BUTTON_DP
import com.example.a2.ui.calendar.PhoneLinkButton
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The jelly phone button on the phone's Calendar top row (2026-11-27), the phone's own file drawn and pressed here: it glows neon green behind the phone while the phone is connected to the PC, is dull when it isn't, and pressing it
 * opens the Desktop link page.
 */
class PhoneLinkButtonTest {
    private fun greenPixels(connected: Boolean, onClick: () -> Unit = {}): Pair<Int, Int> {
        val size = PHONE_LINK_BUTTON_DP
        val scene = ImageComposeScene(width = size, height = size, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF18191C))) { PhoneLinkButton(connected = connected, onClick = onClick) }
        }
        try {
            val bmp = Bitmap.makeFromImage(scene.render(0))
            var green = 0
            for (y in 0 until size) for (x in 0 until size) {
                val c = bmp.getColor(x, y)
                if (((c shr 8) and 0xFF) - ((c shr 16) and 0xFF) > 40) green++
            }
            return green to size
        } finally {
            scene.close()
        }
    }

    @Test fun itGlowsGreenWhileConnectedAndNotWhenNot() {
        val on = greenPixels(true).first
        val off = greenPixels(false).first
        assertTrue(on > 150, "a neon glow while connected: $on green pixels")
        assertEquals(0, off, "none when it isn't")
    }

    @Test fun noRingOfNeonRunsRoundTheButtonAnyMoreAndTheJellyPhoneIsSmallerThanTheButton() {
        val size = PHONE_LINK_BUTTON_DP
        fun ringAt(connected: Boolean): Int {
            val scene = ImageComposeScene(width = size, height = size, density = Density(1f)) {
                Box(Modifier.fillMaxSize().background(Color(0xFF18191C))) { PhoneLinkButton(connected = connected, onClick = {}) }
            }
            try {
                val bmp = Bitmap.makeFromImage(scene.render(0))
                // The ring is 3 dp in from the edge: read a few points on its circle (top, bottom, left, right) for the neon green.
                val c = size / 2
                val r = size / 2 - 3
                return listOf(c to c - r, c to c + r - 1, c - r to c, c + r - 1 to c).count { (x, y) ->
                    val p = bmp.getColor(x, y)
                    ((p shr 8) and 0xFF) > 150 && ((p shr 16) and 0xFF) < 140
                }
            } finally {
                scene.close()
            }
        }
        assertEquals(0, ringAt(true), "no ring round the button while connected (2026-12-01: only the glow behind the phone is left)")
        assertEquals(0, ringAt(false), "and none when not")
        assertTrue(com.example.a2.ui.calendar.PHONE_LINK_ICON_DP < PHONE_LINK_BUTTON_DP, "the jelly phone is a little smaller than its button")
    }

    @Test fun pressingItCallsBack() {
        var presses = 0
        val size = PHONE_LINK_BUTTON_DP
        val scene = ImageComposeScene(width = size, height = size, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color(0xFF18191C))) { PhoneLinkButton(connected = true, onClick = { presses++ }) }
        }
        try {
            var time = 0L
            fun render() { time += 50_000_000; scene.render(time) }
            render()
            val at = Offset(size / 2f, size / 2f)
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            render()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            render()
            assertEquals(1, presses)
        } finally {
            scene.close()
        }
    }
}
