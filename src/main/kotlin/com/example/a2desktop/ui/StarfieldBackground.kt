package com.example.a2desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.delay

// The slow starry-snow background behind both Mimi apps (desktop and phone carry this same file; only the package line differs, and a test
// fails if the two ever differ). Small points of light drift slowly downwards with a gentle sideways sway and a soft twinkle, like stars and
// snow in slow motion. Everything is a fraction of the screen, so the same layout fits any window. The motion is plain maths of the time
// ([starX], [starY], [starAlpha]) and the stars are made once from a fixed seed, so it is the same every launch and can be tested.

/** One drifting point of light. Positions and speeds are fractions of the screen; [radiusDp] is its size. */
data class Star(
    /** Where it starts, 0..1 across and down. */
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    /** Its brightness at the brightest, 0..1. */
    val alpha: Float,
    /** How far it falls: screen heights a second. */
    val fall: Float,
    /** How far it sways sideways (a fraction of the width) and how fast (swings a second). */
    val sway: Float,
    val swayHz: Float,
    /** How fast it twinkles (times a second) and where in the swing it starts (radians). */
    val twinkleHz: Float,
    val phase: Float,
)

/** The most stars ever made; a smaller window shows only the first few (see [starsFor]). */
const val STAR_MAX = 140

/** One star for about this many dp² of screen. */
const val STAR_AREA_DP2 = 6000f

/** The slowest the frames are drawn at: slow drift needs no more, and it spares the battery and the processor. */
const val STAR_FPS = 24

/** The glow round each star: a circle this many times wider, at this fraction of the star's own brightness. */
const val STAR_HALO_SCALE = 2.6f
const val STAR_HALO_ALPHA = 0.2f

/** The pale, slightly cold white of the stars (the same snowy white as the glow round the cards). */
val StarSnow = Color(0xFFE4EEFF)

/**
 * Makes [count] stars from [seed], always the same ones for the same seed. About two in three are small twinkling "stars" that barely move;
 * the rest are bigger, fainter "snow" that falls a little faster. All of it is slow: the quickest flake takes about half a minute to cross the screen.
 */
fun makeStars(count: Int = STAR_MAX, seed: Int = 7): List<Star> {
    val random = Random(seed)
    fun between(from: Float, to: Float) = from + random.nextFloat() * (to - from)
    return List(count) {
        val snow = random.nextFloat() < 0.35f
        Star(
            x = random.nextFloat(),
            y = random.nextFloat(),
            radiusDp = if (snow) between(1.8f, 3.2f) else between(0.8f, 1.6f),
            alpha = if (snow) between(0.25f, 0.6f) else between(0.5f, 0.9f),
            fall = if (snow) between(0.012f, 0.03f) else between(0.003f, 0.01f),
            sway = if (snow) between(0.01f, 0.03f) else between(0.004f, 0.012f),
            swayHz = if (snow) between(0.04f, 0.1f) else between(0.02f, 0.06f),
            twinkleHz = if (snow) between(0.05f, 0.15f) else between(0.15f, 0.5f),
            phase = between(0f, (2 * PI).toFloat()),
        )
    }
}

/** How many of the stars a screen of [widthDp] x [heightDp] shows: one for every [STAR_AREA_DP2], never fewer than 30 or more than [STAR_MAX]. */
fun starsFor(widthDp: Float, heightDp: Float): Int = (widthDp * heightDp / STAR_AREA_DP2).toInt().coerceIn(30, STAR_MAX)

private fun wrapped(value: Float): Float = ((value % 1f) + 1f) % 1f

/** The star's height at [seconds] after the start, 0..1, falling and coming round again at the top. */
fun starY(star: Star, seconds: Float): Float = wrapped(star.y + star.fall * seconds)

/** The star's place across at [seconds], 0..1, swaying gently from side to side. */
fun starX(star: Star, seconds: Float): Float = wrapped(star.x + star.sway * sin(2f * PI.toFloat() * star.swayHz * seconds + star.phase))

/** The star's brightness at [seconds]: between 40% and 100% of its own brightest, twinkling slowly. */
fun starAlpha(star: Star, seconds: Float): Float = star.alpha * (0.7f + 0.3f * sin(2f * PI.toFloat() * star.twinkleHz * seconds + star.phase * 1.7f))

/**
 * The background: stars and snow drifting slowly behind everything. Put it first in a box that fills the window, with the page on top of it.
 * With [animate] false the stars stand still (for people who turned animations off, battery saver, and tests). It does nothing for touches.
 * The clock ticks [STAR_FPS] times a second, not every frame, and only the stars are redrawn.
 */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier, animate: Boolean = true) {
    val stars = remember { makeStars() }
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animate) {
        if (!animate) {
            seconds = 0f
            return@LaunchedEffect
        }
        var start = -1L
        while (true) {
            withFrameNanos { now ->
                if (start < 0) start = now
                seconds = (now - start) / 1_000_000_000f
            }
            delay(1000L / STAR_FPS)
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = seconds // read while drawing, so a tick redraws just this layer
        val width = size.width
        val height = size.height
        val margin = 4f * density // beyond the edge, so a star that comes round again does so out of sight
        val shown = starsFor(width / density, height / density)
        for (i in 0 until shown) {
            val star = stars[i]
            val alpha = starAlpha(star, t).coerceIn(0f, 1f)
            val center = Offset(-margin + (width + 2 * margin) * starX(star, t), -margin + (height + 2 * margin) * starY(star, t))
            // A faint, wider halo under the point itself, so each one glows softly.
            drawCircle(color = StarSnow.copy(alpha = alpha * STAR_HALO_ALPHA), radius = star.radiusDp * density * STAR_HALO_SCALE, center = center)
            drawCircle(color = StarSnow.copy(alpha = alpha), radius = star.radiusDp * density, center = center)
        }
    }
}
