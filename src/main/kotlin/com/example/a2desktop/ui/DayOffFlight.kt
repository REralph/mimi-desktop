package com.example.a2desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay

// The 👾 flying from its chip on the Habits card to the day the countdown goes to (2026-11-29: "the emoji of the button will come onto that date of the box ... so I know where the box is"). The page holds a
// [DayOffFlightState]; the chip and the day's 👾 tell it where they are; the overlay [DayOffFlight] draws the emoji on its way, along a gentle arc, with a green glow. Until it lands the day's own 👾 stays hidden.
// Plain Compose only, so the phone carries the very same file (only the package line differs); a parity test compares the two.

/** How long the flight takes, in milliseconds (a variable so the tests can slow it down to take pictures along the way). */
var DAY_OFF_FLIGHT_MS = 850

/** How high the arc rises above the straight line, as a part of the distance flown. */
const val DAY_OFF_FLIGHT_ARC = 0.2f

/** How long the flight waits for the day's cell to be on screen (the grid may still be scrolling to it) before it gives up and lets the 👾 simply appear there, in milliseconds. */
const val DAY_OFF_FLIGHT_WAIT_MS = 1_500

/** Whether the 👾 flies at all: yes, except in the desktop tests' pictures, which must hold still (the system property `a2desktop.flight` set to `off`). */
fun dayOffFlightOn(): Boolean = System.getProperty("a2desktop.flight") != "off"

/** Where the flying 👾 is when it is [t] (0 to 1) of the way from [from] to [to]: eased at both ends, along an arc that lifts it above the straight line and brings it down again. */
fun flightPoint(from: Offset, to: Offset, t: Float): Offset {
    val c = t.coerceIn(0f, 1f)
    val e = c * c * (3f - 2f * c)
    val dx = to.x - from.x
    val dy = to.y - from.y
    val lift = sin(PI.toFloat() * e) * sqrt(dx * dx + dy * dy) * DAY_OFF_FLIGHT_ARC
    return Offset(from.x + dx * e, from.y + dy * e - lift)
}

/**
 * What the page, the chip and the day's cell share while a 👾 flies. [chip] and [marker] are where the chip and the day's 👾 are (in the window); [flying] is true from the moment a flight is launched until the
 * 👾 has landed, and the day's own 👾 stays hidden while it is.
 */
class DayOffFlightState {
    var flying by mutableStateOf(false)
    var chip by mutableStateOf<Rect?>(null)
    var marker by mutableStateOf<Rect?>(null)
    var nonce by mutableIntStateOf(0)
    var wanted by mutableStateOf(false)

    /** A new flight: the day's 👾 is hidden until this one lands. */
    fun launch() {
        wanted = true
        flying = true
        nonce++
    }

    /** Calls the flight back (the card was closed): nothing flies and nothing is hidden. */
    fun stop() {
        wanted = false
        flying = false
        nonce++
    }
}

val LocalDayOffFlight = staticCompositionLocalOf<DayOffFlightState?> { null }

/**
 * The overlay that draws the flight: it covers the page, takes no touches, and shows the 👾 on its way from the chip to the day's cell (the cell's place is read all the way, so a grid that is still scrolling is
 * followed). [glow] is the colour of the soft disc round it; [ref] is how the app numbers it in Reference mode.
 */
@Composable
fun DayOffFlight(state: DayOffFlightState, glow: Color, modifier: Modifier = Modifier, ref: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    var progress by remember { mutableFloatStateOf(-1f) }
    var start by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(state.nonce) {
        if (state.nonce == 0) return@LaunchedEffect
        var waited = 0
        while (state.wanted && state.marker == null && waited < DAY_OFF_FLIGHT_WAIT_MS) {
            delay(16)
            waited += 16
        }
        // Read after the wait: opening the card moves the chip down the column, and the page has laid it out in its new place by now.
        val from = state.chip
        if (!state.wanted || !dayOffFlightOn() || from == null || state.marker == null) {
            progress = -1f
            state.flying = false
            return@LaunchedEffect
        }
        start = from.center
        try {
            Animatable(0f).animateTo(1f, tween(DAY_OFF_FLIGHT_MS, easing = LinearEasing)) { progress = value }
        } finally {
            progress = -1f
        }
        state.flying = false
    }
    Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInRoot() }) {
        val p = progress
        if (p >= 0f) {
            val target = state.marker?.center ?: start
            val at = flightPoint(start, target, p) - origin
            val half = with(LocalDensity.current) { 18.dp.toPx() }
            // A little bigger half way, like something thrown up and caught.
            val grow = 1f + 0.35f * sin(PI.toFloat() * p)
            Box(
                modifier = Modifier
                    .offset { IntOffset((at.x - half).roundToInt(), (at.y - half).roundToInt()) }
                    .size(36.dp)
                    .graphicsLayer { scaleX = grow; scaleY = grow }
                    .clip(CircleShape)
                    .background(glow.copy(alpha = 0.22f))
                    .then(ref),
                contentAlignment = Alignment.Center,
            ) {
                Text("👾", fontSize = 20.sp)
            }
        }
    }
}
