package com.example.a2desktop.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.min

// The selected day of the month grid (2026-11-28, reworked 2026-11-29; the phone and the desktop carry this same file, only the package line differs, and a test fails if the two ever differ). It was filled in blue with a
// lilac outline; now the day you press RISES: its box lifts and grows a very little and a soft white neon light comes up inside it, from its bottom edge, while the edges light inwards. It is deliberately not today's look
// (today is a thin white LINE going round the very edge of the border): this is a glow with no line at all. Plain Compose drawing (no blur filter, no Android classes), so it looks the same everywhere and the tests can draw it.
//
// 2026-11-29 ("faster, at a normal speed; not so large that it overlaps the other boxes or the white line between the months, just large enough to notice; and the light not outwards but inwards"): the rise takes a
// quarter of a second instead of a second; the box reaches out only a third of the space between two cells (so it can never touch the cell beside it nor the white line that runs down the middle of that space); and ALL of
// the light is inside the box now — nothing is drawn outside it.

/**
 * How far the risen box may reach beyond its own place, on any side, as a fraction of the space between two neighbouring cells (the desktop leaves 6 dp, the phone 3 dp): a third, so it never touches the cell beside it nor the
 * white line that runs down the middle of that space. It was a 4 dp lift and 7% growth (about 7 dp of reach on a desktop cell), which covered both.
 */
const val SELECT_REACH_OF_GAP = 0.34f

/** The share of that reach that is lift (the box moves up by it); the rest is growth, evenly on all four sides — so the top reaches out the whole of it, the sides the growth, the bottom only what the growth is more than the lift. */
const val SELECT_LIFT_SHARE = 0.4f

/** How far (dp) the risen box reaches beyond its own place at the very most, for cells with [gapDp] between them. */
fun selectReachDp(gapDp: Float): Float = gapDp * SELECT_REACH_OF_GAP

/** How far (dp) the box lifts for cells with [gapDp] between them. */
fun selectLiftDp(gapDp: Float): Float = selectReachDp(gapDp) * SELECT_LIFT_SHARE

/** How far (dp) each side of the box grows outwards for cells with [gapDp] between them. */
fun selectGrowDp(gapDp: Float): Float = selectReachDp(gapDp) * (1f - SELECT_LIFT_SHARE)

/** The space between two cells to assume when a caller doesn't say: the phone's, the tighter of the two. */
const val SELECT_DEFAULT_GAP_DP = 3f

/**
 * How long the rise takes, in milliseconds: the light comes up in this time, and goes back down the same way when another day is pressed. A normal, quick speed since 2026-11-29 (it was 1000 ms, "much slower, not too
 * intrusive to the eye", which turned out too slow).
 */
const val SELECT_MS = 260

/** The easing of the rise: the usual quick-start, soft-landing curve, so it neither crawls nor snaps. */
val SELECT_EASING = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

/** The neutral fill of the selected cell (white at this strength): it was the accent colour at 30%, which looked blue. */
const val SELECT_FILL_ALPHA = 0.07f

/**
 * The faint strokes the light falling inwards from the box's edge is made of, widest and faintest first: (width as a fraction of the cell's shorter side, strength). They sit on the cell's edge and only the half INSIDE it
 * is drawn, so the light fades away smoothly from the edge towards the middle. Sized by the cell, so a small phone cell gets a small glow and a big desktop one a big glow.
 */
val SELECT_GLOW_LAYERS: List<Pair<Float, Float>> = listOf(
    0.34f to 0.007f, 0.28f to 0.009f, 0.23f to 0.012f, 0.19f to 0.017f, 0.155f to 0.023f,
    0.122f to 0.031f, 0.094f to 0.041f, 0.069f to 0.056f, 0.047f to 0.075f, 0.029f to 0.098f,
)

/** How bright the light rising from the box's bottom edge is at that edge, once it has come up (inside the box, over the edge's own glow). */
const val SELECT_LIGHT_ALPHA = 0.2f

/** How far in the light has come from the edge, as a multiple of the strokes' widths: half way in at the start (0.5), all the way in at the end (1) — the light approaches inwards as the box rises. */
fun glowInwardFraction(progress: Float): Float = 0.5f + 0.5f * progress.coerceIn(0f, 1f)

/** How high the light from the bottom edge reaches up inside the box, as a multiple of the cell's height: a low band at first (0.14), up to about half the box at the end (0.56). */
fun glowRiseFraction(progress: Float): Float = 0.14f + (0.56f - 0.14f) * progress.coerceIn(0f, 1f)

/**
 * The look of a day that is [selected], for the cell this is put on: it rises a little and grows a little (never more than [selectReachDp] of the [gap] between the cells), and a white light comes up INSIDE it (see above),
 * all animated over [SELECT_MS] ms when the day is pressed and again, backwards, when another one is. Put it FIRST on the cell (after its size), so that everything on the cell — its fill, its frame, its words — rises with
 * it and the light is drawn behind them; the cell's own fill should then be [SELECT_FILL_ALPHA] white while it is selected. [corner] is the cell's corner radius, [gap] the space between this cell and the ones beside it, and
 * [fade] dims the light for a cell that is dimmed. A cell that was selected when it first appeared simply is risen, with no animation. The `a2desktop.select` system property set to `off` (the desktop's tests do) turns the
 * whole effect off, so their pictures hold still.
 */
@Composable
fun Modifier.selectedDay(selected: Boolean, corner: Dp, gap: Dp = SELECT_DEFAULT_GAP_DP.dp, fade: Float = 1f): Modifier {
    val mode = remember { System.getProperty("a2desktop.select") ?: "on" }
    if (mode == "off") return this
    val progress = animateFloatAsState(if (selected) 1f else 0f, tween(SELECT_MS, easing = SELECT_EASING), label = "selectedDay")
    // Drawn above the cells beside it for as long as it is up (or on its way down).
    val up by remember { derivedStateOf { progress.value > 0.001f } }
    val lift = selectLiftDp(gap.value).dp
    val grow = selectGrowDp(gap.value).dp
    return this
        .zIndex(if (up) 1f else 0f)
        .graphicsLayer {
            val p = progress.value
            translationY = -lift.toPx() * p
            // Grown by the same few dp on every side, however big the cell: a fraction of the cell's own size would reach further on a big cell than the space between cells allows.
            scaleX = 1f + 2f * grow.toPx() / size.width.coerceAtLeast(1f) * p
            scaleY = 1f + 2f * grow.toPx() / size.height.coerceAtLeast(1f) * p
        }
        .drawBehind {
            val p = progress.value
            if (p <= 0.001f) return@drawBehind
            val strength = p * fade
            val radius = corner.toPx()
            val shorter = min(size.width, size.height)
            // Only what is INSIDE the box is lit: nothing spills outside it, onto the cells beside it or the white line between the months.
            val inside = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(radius))) }
            clipPath(inside) {
                // The light falling inwards from the edge: faint white strokes on the cell's edge, wide and faint to narrow and brighter, so the light fades away smoothly towards the middle.
                val reach = glowInwardFraction(p)
                for ((fraction, alpha) in SELECT_GLOW_LAYERS) {
                    drawRoundRect(Color.White.copy(alpha = alpha * strength), topLeft = Offset.Zero, size = size, cornerRadius = CornerRadius(radius), style = Stroke(fraction * reach * shorter))
                }
                // The light under the box, now inside it: a band of white that comes up from the bottom edge, brightest at the edge.
                val rise = size.height * glowRiseFraction(p)
                drawRect(
                    brush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.White.copy(alpha = SELECT_LIGHT_ALPHA * strength), startY = size.height - rise, endY = size.height),
                    topLeft = Offset(0f, size.height - rise),
                    size = Size(size.width, rise),
                )
            }
        }
}
