package com.example.a2desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.random.Random
import kotlinx.coroutines.delay

// Finding today in the month grid (2026-11-27: "sometimes I struggle finding what is the current date"). Today's cell is ALWAYS a little bigger than the others (2026-11-28: "it should already be slightly bigger"),
// and every ten to fifteen seconds — a different wait each time — it swells a little more, the two cells beside it in its week give way a little, and it sways gently, then everything settles back. Since 2026-11-28
// the pulse is slow and soft ("much slower, not too intrusive to the eye"): about four and a half seconds instead of one, a third of the swell and a much smaller, slower sway. It is the same cell the white or red
// neon frame is on; the pulse only draws the eye to it. Nothing here changes the layout (it is all drawn with a graphics layer), so nothing else on the page moves. The numbers are in one place so they are easy to
// turn up or down.

/** The part a day's cell plays in the pulse: today's own, or one of the two cells beside it in the same week. */
internal enum class PulseRole { NONE, TODAY, BEFORE, AFTER }

/** The part cell [column] (0 = Monday) of a week plays when today is in column [todayColumn] of that week (null: today is not in this week). */
internal fun pulseRole(column: Int, todayColumn: Int?): PulseRole = when {
    todayColumn == null -> PulseRole.NONE
    column == todayColumn -> PulseRole.TODAY
    column == todayColumn - 1 -> PulseRole.BEFORE
    column == todayColumn + 1 -> PulseRole.AFTER
    else -> PulseRole.NONE
}

/** How much wider and taller than the other cells today's cell ALWAYS is, pulse or no pulse (4% and 3%). */
internal const val TODAY_REST_GROW_X = 0.04f
internal const val TODAY_REST_GROW_Y = 0.03f

/**
 * How much wider and taller today's cell swells at the pulse's biggest, on top of that (3.5% and 2.5%), and how much narrower each of its neighbours is then (2%, drawn from the far edge so they give way). It was 10%, 7% and 6%
 * until 2026-11-28: much gentler now.
 */
internal const val PULSE_TODAY_GROW_X = 0.035f
internal const val PULSE_TODAY_GROW_Y = 0.025f
internal const val PULSE_NEIGHBOUR_SHRINK_X = 0.02f

/** The sway, in dp to the right (+) and left (−) of where today's cell sits, a step every [PULSE_SHAKE_STEP_MILLIS] ms: it dies away to nothing. It was a 3 dp shake every 45 ms; now a slow, small rocking. */
internal val PULSE_SHAKE_STEPS = listOf(1.4f, -1.4f, 1.0f, -1.0f, 0.5f, -0.5f, 0f)

/** How long each part of a pulse takes, in milliseconds: the swell, each step of the sway, the pause, and the settling back (about 4.6 seconds in all; it was about 1.1). */
internal const val PULSE_GROW_MILLIS = 1300
internal const val PULSE_SHAKE_STEP_MILLIS = 220
internal const val PULSE_HOLD_MILLIS = 300L
internal const val PULSE_SETTLE_MILLIS = 1500

/** An even, gentle S for every part of the pulse (slow start, slow end), so nothing is sudden. */
private val SoftEasing = CubicBezierEasing(0.37f, 0f, 0.63f, 1f)

/** The wait before a pulse is between these (milliseconds): ten to fifteen seconds. */
internal const val PULSE_EVERY_MIN_MILLIS = 10_000L
internal const val PULSE_EVERY_MAX_MILLIS = 15_000L

/** The wait before the next pulse: ten to fifteen seconds, a different one each time. */
internal fun nextPulseWaitMillis(random: Random): Long = random.nextLong(PULSE_EVERY_MIN_MILLIS, PULSE_EVERY_MAX_MILLIS + 1)

/** The two numbers one pulse moves: [grow] (0 at rest, 1 when today's cell is biggest) and [shake] (dp, 0 at rest). */
internal class TodayPulse {
    val grow = Animatable(0f)
    val shake = Animatable(0f)

    /** One pulse: swell, sway while swollen, hold a moment, settle back. About four and a half seconds in all, all of it slow and soft. */
    suspend fun play() {
        grow.animateTo(1f, tween(PULSE_GROW_MILLIS, easing = SoftEasing))
        for (step in PULSE_SHAKE_STEPS) shake.animateTo(step, tween(PULSE_SHAKE_STEP_MILLIS, easing = SoftEasing))
        delay(PULSE_HOLD_MILLIS)
        grow.animateTo(0f, tween(PULSE_SETTLE_MILLIS, easing = SoftEasing))
    }
}

/**
 * The pulse of today's cell, running for as long as the month grid is on the screen; null when switched off. The tests' build sets `a2desktop.pulse` to `off` (their pictures must not move) — a test of the
 * pulse itself sets it to `fast` (a pulse every 120 ms instead of every ten to fifteen seconds).
 */
@Composable
internal fun rememberTodayPulse(): TodayPulse? {
    val mode = remember { System.getProperty("a2desktop.pulse") ?: "on" }
    if (mode == "off") return null
    val pulse = remember { TodayPulse() }
    LaunchedEffect(pulse) {
        val random = Random(System.nanoTime())
        while (true) {
            delay(if (mode == "fast") 120L else nextPulseWaitMillis(random))
            pulse.play()
        }
    }
    return pulse
}

/**
 * Draws a day's cell with its part in the pulse: today's is always a little bigger than the others and swells and sways a little more in a pulse, the cell before it and the cell after it shrink towards their far edges
 * (so there is room). Read in the draw step, so it never recomposes anything; the neighbours are exactly as they were at rest. With no [pulse] (the tests' build, which keeps every picture still) or no part it does nothing.
 */
internal fun Modifier.todayPulse(pulse: TodayPulse?, role: PulseRole): Modifier = if (pulse == null || role == PulseRole.NONE) this else graphicsLayer {
    val g = pulse.grow.value
    when (role) {
        PulseRole.TODAY -> {
            scaleX = 1f + TODAY_REST_GROW_X + PULSE_TODAY_GROW_X * g
            scaleY = 1f + TODAY_REST_GROW_Y + PULSE_TODAY_GROW_Y * g
            translationX = pulse.shake.value * density
            rotationZ = pulse.shake.value * 0.3f
        }
        PulseRole.BEFORE -> {
            scaleX = 1f - PULSE_NEIGHBOUR_SHRINK_X * g
            transformOrigin = TransformOrigin(0f, 0.5f) // fixed at the far (left) edge: it gives way to the right of its own area
        }
        PulseRole.AFTER -> {
            scaleX = 1f - PULSE_NEIGHBOUR_SHRINK_X * g
            transformOrigin = TransformOrigin(1f, 0.5f)
        }
        PulseRole.NONE -> {}
    }
}
