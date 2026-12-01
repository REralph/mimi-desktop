package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.ui.calendar.CountdownGreen
import com.example.a2.ui.calendar.DayOffChip
import com.example.a2.ui.calendar.DayOffFlight
import com.example.a2.ui.calendar.DayOffFlightState
import com.example.a2.ui.calendar.DayOffMarker
import com.example.a2.ui.calendar.LocalDayOffFlight
import com.example.a2.ui.calendar.dayOffGlow
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The phone's 👾 pieces (2026-11-29), drawn here with the phone's own code (the files are copied into this build): the chip on the Habits section (the emoji and the time left in small type, lit while the
 * section is down), the 👾 that flies to the day the countdown goes to and pops into its cell, and the green neon ring round that day's cell. The flight itself is one file carried by both apps (checked below).
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneDayOffChipTest {
    private val background = Color(0xFF101418)
    private var flightBefore: String? = null

    @BeforeTest fun letItFly() {
        flightBefore = System.getProperty("a2desktop.flight")
        System.setProperty("a2desktop.flight", "on")
    }

    @AfterTest fun putTheSwitchBack() {
        if (flightBefore == null) System.clearProperty("a2desktop.flight") else System.setProperty("a2desktop.flight", flightBefore!!)
    }

    private fun scene(content: @Composable BoxScope.() -> Unit) = ImageComposeScene(width = 300, height = 200, density = Density(1f)) {
        MaterialTheme { Box(Modifier.fillMaxSize().background(background)) { content() } }
    }

    private fun ImageComposeScene.frames(from: Long, count: Int, step: Long = 50_000_000L): Bitmap {
        var image: org.jetbrains.skia.Image? = null
        repeat(count) { i ->
            image?.close()
            image = render(from + (i + 1) * step)
        }
        return Bitmap.makeFromImage(image!!)
    }

    private fun Bitmap.red(x: Int, y: Int) = (getColor(x, y) shr 16) and 0xFF
    private fun Bitmap.green(x: Int, y: Int) = (getColor(x, y) shr 8) and 0xFF
    private fun Bitmap.blue(x: Int, y: Int) = getColor(x, y) and 0xFF

    /** How many pixels are purple (red and blue well above green: the glow behind the 👾 while the countdown is showing). */
    private fun Bitmap.purplish(): Int {
        var n = 0
        for (y in 0 until height) for (x in 0 until width) if (red(x, y) - green(x, y) > 25 && blue(x, y) - green(x, y) > 40) n++
        return n
    }

    /** How many pixels of the picture are noticeably greener than red (the countdown's green, or a tint of it over the dark background). */
    private fun Bitmap.greenish(): Int {
        var n = 0
        for (y in 0 until height) for (x in 0 until width) if (green(x, y) - red(x, y) > 14 && green(x, y) > 50) n++
        return n
    }

    private fun Bitmap.inkIn(left: Int, top: Int, right: Int, bottom: Int): Int {
        var n = 0
        for (y in top until bottom) for (x in left until right) {
            if (kotlin.math.abs(red(x, y) - 0x10) + kotlin.math.abs(green(x, y) - 0x14) + kotlin.math.abs(blue(x, y) - 0x18) > 40) n++
        }
        return n
    }

    // ---- the chip ----

    @Test fun theChipHasAPurpleGlowBehindTheAlienWhileTheSectionIsDownAndNoGreenBoxOrOutline() {
        fun chip(open: Boolean): Bitmap {
            val s = scene { DayOffChip(text = "17h 05m", open = open, onClick = {}, modifier = Modifier.align(Alignment.Center)) }
            try {
                return s.frames(0, 6)
            } finally {
                s.close()
            }
        }
        val closed = chip(open = false)
        val open = chip(open = true)
        assertTrue(closed.greenish() in 20..1_100, "the closed chip is just the emoji and the green time: ${closed.greenish()} greenish pixels")
        assertTrue(open.greenish() <= closed.greenish() * 1.2, "open it has no green box or outline any more (2026-12-01): ${open.greenish()} greenish pixels against ${closed.greenish()}")
        assertTrue(open.purplish() > closed.purplish() + 150, "but a purple glow comes up behind the 👾: ${open.purplish()} purple pixels against ${closed.purplish()}")
    }

    @Test fun theChipSaysTheTimeLeft() {
        fun chip(text: String): Bitmap {
            val s = scene { DayOffChip(text = text, open = false, onClick = {}, modifier = Modifier.align(Alignment.Center)) }
            try {
                return s.frames(0, 6)
            } finally {
                s.close()
            }
        }
        val a = chip("17h 05m")
        val b = chip("17h 04m")
        var differs = false
        for (y in 0 until a.height) for (x in 0 until a.width) if (a.getColor(x, y) != b.getColor(x, y)) differs = true
        assertTrue(differs, "a minute less is drawn")
    }

    @Test fun pressingTheChipPressesIt() {
        var pressed = 0
        val s = scene { DayOffChip(text = "17h 05m", open = false, onClick = { pressed++ }, modifier = Modifier.align(Alignment.Center)) }
        try {
            s.frames(0, 4)
            val at = Offset(150f, 100f)
            s.sendPointerEvent(PointerEventType.Move, at)
            s.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            s.render(300_000_000L).close()
            s.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            s.render(320_000_000L).close()
            assertEquals(1, pressed, "one press, one tap")
        } finally {
            s.close()
        }
    }

    @Test fun theChipTellsThePageWhereItIs() {
        val state = DayOffFlightState()
        val s = scene { CompositionLocalProvider(LocalDayOffFlight provides state) { DayOffChip(text = "17h 05m", open = false, onClick = {}, modifier = Modifier.align(Alignment.Center)) } }
        try {
            s.frames(0, 4)
            val chip = assertNotNull(state.chip, "the flight starts from the chip, so the chip says where it is")
            assertTrue(chip.center.x in 100f..200f && chip.center.y in 70f..130f, "in the middle of the picture, where it was put: $chip")
        } finally {
            s.close()
        }
    }

    // ---- the 👾 on the day ----

    @Test fun theMarkerIsInTheCornerOfItsCellAndHiddenWhileAFlightIsOnItsWay() {
        val state = DayOffFlightState()
        val s = scene {
            CompositionLocalProvider(LocalDayOffFlight provides state) {
                Box(Modifier.size(100.dp).align(Alignment.Center)) { DayOffMarker(Modifier.align(Alignment.BottomEnd)) }
            }
        }
        try {
            // The cell is 100 x 100 at (100, 50): its bottom-right corner is the 40 x 40 square at (160, 110).
            state.flying = true
            val hidden = s.frames(0, 40).inkIn(160, 110, 200, 150)
            assertEquals(0, hidden, "a flight is on its way: the day's own 👾 waits")
            assertNotNull(state.marker, "but it has told the flight where it is")
            state.flying = false
            val landed = s.frames(2_000_000_000L, 70).inkIn(160, 110, 200, 150)
            assertTrue(landed > 30, "the flight has landed: the 👾 sits in the corner: $landed pixels")
        } finally {
            s.close()
        }
    }

    @Test fun withNoFlightAtAllTheMarkerIsSimplyThereAndPopsIn() {
        val s = scene { Box(Modifier.size(100.dp).align(Alignment.Center)) { DayOffMarker(Modifier.align(Alignment.BottomEnd)) } }
        try {
            val settled = s.frames(0, 70).inkIn(160, 110, 200, 150)
            assertTrue(settled > 30, "the 👾 is in the corner: $settled pixels")
        } finally {
            s.close()
        }
    }

    // ---- the flight ----

    @Test fun theFlyingAlienGoesFromTheChipToTheCellAndThenStopsAndTheMarkerComesUp() {
        val state = DayOffFlightState()
        state.chip = Rect(10f, 150f, 50f, 180f) // bottom-left of the picture
        state.marker = Rect(240f, 20f, 270f, 50f) // top-right
        val s = scene { CompositionLocalProvider(LocalDayOffFlight provides state) { DayOffFlight(state, glow = CountdownGreen) } }
        try {
            s.frames(0, 2)
            state.launch()
            assertTrue(state.flying)
            val start = s.frames(100_000_000L, 4) // a fifth of a second in: only just off the chip
            val middle = s.frames(500_000_000L, 4) // about half way
            val near = (0 until 300).flatMap { x -> (0 until 200).map { y -> x to y } }
            fun centreOfInk(b: Bitmap): Pair<Float, Float>? {
                var sx = 0L; var sy = 0L; var n = 0
                for ((x, y) in near) if (b.greenish(x, y)) { sx += x; sy += y; n++ }
                return if (n > 40) (sx / n.toFloat()) to (sy / n.toFloat()) else null
            }
            val a = assertNotNull(centreOfInk(start), "the 👾 is in the air near the chip")
            val m = assertNotNull(centreOfInk(middle), "and half way across")
            assertTrue(a.first < 120f && a.second > 100f, "just off the chip at the bottom left: $a")
            assertTrue(m.first > a.first + 30f && m.second < a.second - 20f, "half way it has gone up and to the right: $m after $a")
            val after = s.frames(2_000_000_000L, 40) // well past the 850 ms flight
            assertNull(centreOfInk(after), "it has landed: the overlay is empty")
            assertTrue(!state.flying, "and the day's own 👾 is allowed to show")
        } finally {
            s.close()
        }
    }

    private fun Bitmap.greenish(x: Int, y: Int) = green(x, y) - red(x, y) > 14 && green(x, y) > 50

    @Test fun calledBackTheFlightStopsAtOnce() {
        val state = DayOffFlightState()
        state.chip = Rect(10f, 150f, 50f, 180f)
        state.marker = Rect(240f, 20f, 270f, 50f)
        val s = scene { CompositionLocalProvider(LocalDayOffFlight provides state) { DayOffFlight(state, glow = CountdownGreen) } }
        try {
            s.frames(0, 2)
            state.launch()
            s.frames(100_000_000L, 6)
            state.stop()
            val after = s.frames(500_000_000L, 4)
            assertEquals(0, after.greenish(), "nothing is left in the air")
            assertTrue(!state.flying)
        } finally {
            s.close()
        }
    }

    // ---- the ring ----

    @Test fun theRingIsGreenOnTheEdgeOfTheCellAndLeavesTheMiddleAlone() {
        fun cell(on: Boolean): Bitmap {
            val s = scene { Box(Modifier.size(80.dp).align(Alignment.Center).dayOffGlow(8.dp, enabled = on)) }
            try {
                return s.frames(0, 4)
            } finally {
                s.close()
            }
        }
        val ring = cell(on = true)
        val plain = cell(on = false)
        assertEquals(0, plain.greenish(), "no ring: nothing green")
        // The cell is 80 x 80 at (110, 60): look along its left edge, halfway up.
        val edge = (110..112).maxOf { ring.green(it, 100) - ring.red(it, 100) }
        assertTrue(edge > 40, "a bright green line on the edge: $edge")
        assertEquals(plain.getColor(150, 100), ring.getColor(150, 100), "the middle of the cell is untouched")
        assertTrue(ring.greenish() > 300, "and there is a glow round it: ${ring.greenish()} greenish pixels")
    }

    @Test fun noRingWhenItIsNotThatDay() {
        val s = scene { Box(Modifier.size(80.dp).align(Alignment.Center).dayOffGlow(8.dp, enabled = false)) }
        try {
            assertEquals(0, s.frames(0, 4).greenish())
        } finally {
            s.close()
        }
    }

    // ---- the one file both apps carry ----

    private fun code(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("//") && !it.startsWith("package ") }

    @Test fun thePhoneAndTheDesktopCarryTheSameFlightFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/calendar/DayOffFlight.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/DayOffFlight.kt"),
            "DayOffFlight.kt has drifted between the phone and desktop projects",
        )
    }
}
