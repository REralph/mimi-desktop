package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.CHEER_MS
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.SLUMP_MS
import com.example.a2desktop.ui.VitalityView
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap

/**
 * The companion cheers when a tick lifts its score and droops when one is taken back (2026-11-27): a ring of light and sparkles opens round it for about a second, or it sinks and dims for a moment — and then it is exactly as
 * still as before. It does nothing at all when the card is first shown, or when nothing changes. The card is drawn still (no breathing), so any difference between two pictures of the companion is the cheer or the droop.
 */
class VitalityCheerUiTest {
    private val today = LocalDate.of(2026, 11, 25)

    private fun doses(taken: Int, missed: Int) = List(taken) { DoseOutcome("T$it", DoseState.TAKEN) } + List(missed) { DoseOutcome("M$it", DoseState.NOT_TAKEN) }

    /** A fortnight of days scoring 50, ending with today scoring [todayTaken] doses out of 10 (so 100 at ten). */
    private fun fortnight(todayTaken: Int): List<DayVitality> = (13 downTo 0).map { back ->
        val date = today.minusDays(back.toLong())
        if (back == 0) dayVitality(date, today, doses(todayTaken, 10 - todayTaken), emptyList(), false) else dayVitality(date, today, doses(5, 5), emptyList(), false)
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val days: MutableState<List<DayVitality>>) {
        var time = 0L
        fun frames(n: Int) { repeat(n) { time += 50_000_000; scene.render(time) } }
        /** The whole scene as a picture, one frame on. */
        fun companion(): Bitmap {
            time += 50_000_000
            return Bitmap.makeFromImage(scene.render(time))
        }
        fun box(): Rect = assertNotNull(dev.groups["1.15.1"], "the companion is on screen").bounds
    }

    private fun rig(start: List<DayVitality>): Rig {
        val dev = DevMode().also { it.enabled = true }
        val state = mutableStateOf(start)
        val scene = ImageComposeScene(width = 450, height = 600, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    Box(Modifier.padding(20.dp).width(410.dp)) {
                        VitalityView(state.value, today, today, onPick = {}, onSettings = {}, animate = false)
                    }
                }
            }
        }
        return Rig(scene, dev, state).also { it.frames(6) }
    }

    /** How many pixels of the companion's box differ between two pictures. */
    private fun differing(a: Bitmap, b: Bitmap, box: Rect): Int {
        var n = 0
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) if (a.getColor(x, y) != b.getColor(x, y)) n++
        return n
    }

    @Test fun aTickThatLiftsTheScoreMakesTheCompanionCheerForAMomentAndThenItIsStillAgain() {
        val moving = rig(fortnight(5))
        val control = rig(fortnight(10))
        try {
            moving.days.value = fortnight(10) // the tick
            moving.frames(2)
            control.frames(2)
            val box = moving.box()
            val during = differing(moving.companion(), control.companion(), box)
            assertTrue(during > 150, "the cheer is on the companion while it lasts: $during pixels differ")
            repeat(2 * CHEER_MS / 50) { moving.frames(1); control.frames(1) }
            val after = differing(moving.companion(), control.companion(), box)
            assertEquals(0, after, "and when it is over the companion is exactly as the one that never cheered")
        } finally {
            moving.scene.close()
            control.scene.close()
        }
    }

    @Test fun aTickTakenBackMakesItDroopForAMomentAndThenItIsStillAgain() {
        val moving = rig(fortnight(10))
        val control = rig(fortnight(5))
        try {
            moving.days.value = fortnight(5)
            moving.frames(2)
            control.frames(2)
            val box = moving.box()
            val during = differing(moving.companion(), control.companion(), box)
            assertTrue(during > 100, "the droop is on the companion while it lasts: $during pixels differ")
            repeat(2 * SLUMP_MS / 50) { moving.frames(1); control.frames(1) }
            assertEquals(0, differing(moving.companion(), control.companion(), box), "and it passes")
        } finally {
            moving.scene.close()
            control.scene.close()
        }
    }

    /** How much greener (G − R, summed over the box) picture [a] is than [b]: the cheer opens a green glow over the companion; the droop adds none. */
    private fun greenShift(a: Bitmap, b: Bitmap, box: Rect): Long {
        var sum = 0L
        for (y in box.top.toInt() until box.bottom.toInt()) for (x in box.left.toInt() until box.right.toInt()) {
            val ca = a.getColor(x, y)
            val cb = b.getColor(x, y)
            sum += ((ca shr 8 and 0xFF) - (ca shr 16 and 0xFF)) - ((cb shr 8 and 0xFF) - (cb shr 16 and 0xFF))
        }
        return sum
    }

    @Test fun theCheerIsALightOfGreenAndBlueAndTheDroopIsNot() {
        val up = rig(fortnight(5)); val upControl = rig(fortnight(10))
        val down = rig(fortnight(10)); val downControl = rig(fortnight(5))
        try {
            up.days.value = fortnight(10); down.days.value = fortnight(5)
            listOf(up, upControl, down, downControl).forEach { it.frames(2) }
            val cheerShift = greenShift(up.companion(), upControl.companion(), up.box())
            val droopShift = greenShift(down.companion(), downControl.companion(), down.box())
            assertTrue(cheerShift > 15_000, "the cheer is green: $cheerShift (the droop's: $droopShift)")
            assertTrue(droopShift < 5_000, "and the droop is not: $droopShift against $cheerShift")
        } finally {
            listOf(up, upControl, down, downControl).forEach { it.scene.close() }
        }
    }

    @Test fun nothingHappensWhenTheScoreIsTheSameOrWhenTheCardIsFirstShown() {
        val a = rig(fortnight(10))
        val b = rig(fortnight(10))
        try {
            // The same days again (a new list with the same scores): no cheer.
            a.days.value = fortnight(10)
            a.frames(2)
            b.frames(2)
            assertEquals(0, differing(a.companion(), b.companion(), a.box()), "an unchanged score doesn't cheer")
        } finally {
            a.scene.close()
            b.scene.close()
        }
    }
}
