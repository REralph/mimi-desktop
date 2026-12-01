package com.example.a2desktop.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.RRect

// The Phone button in the top bar (PC0.8), redesigned 2026-11-27: no word under it, the jelly phone itself big enough to fill the bar, and the connection light is the phone's own neon instead of a ring round the
// button — a neon tube round the phone's little SCREEN and its stub AERIAL breathing in the same colour, very slowly (felt more than seen). The colour says how the link is: GREEN while the phone answers (the jelly
// phone's own green glow round its body as well), YELLOW while it is paired but out of reach (a faint yellow glow round the body), nothing but the dull phone before one is paired. The body is the jelly phone
// that is shared with the phone app (RetroPhone.kt, untouched); everything added here is drawn over it in the same 48 x 48 units, so the screen and the aerial are where RetroPhone puts them.

/** How the link to the phone is, as the Phone button shows it. */
internal enum class PhoneLight(val words: String) {
    /** No phone is paired: the dull phone, no neon. */
    NONE("not paired"),

    /** Paired, but the phone is not answering: yellow neon. */
    AWAY("not reachable"),

    /** The phone is answering: green neon. */
    CONNECTED("connected"),
}

internal fun phoneLight(reachable: Boolean, paired: Boolean): PhoneLight = when {
    reachable -> PhoneLight.CONNECTED
    paired -> PhoneLight.AWAY
    else -> PhoneLight.NONE
}

/** The neon of each light: the jelly phone's green when connected, the amber of "paired but not answering" (the Phone page's dot) when away, none before pairing. */
internal fun PhoneLight.neon(): Color? = when (this) {
    PhoneLight.CONNECTED -> JellyNeon
    PhoneLight.AWAY -> UNREACHABLE_AMBER
    PhoneLight.NONE -> null
}

/** The size of the jelly phone on the Phone button (it was 22 dp with a word under it): it fills the 46 dp bar. */
internal const val PHONE_ICON_DP = 40

/** The Phone button itself: just wide and tall enough round the phone. */
internal const val PHONE_BUTTON_WIDTH_DP = 44
internal const val PHONE_BUTTON_HEIGHT_DP = 42

/** One beat of the aerial takes this long: slow enough to be felt more than seen. */
internal const val AERIAL_BEAT_MILLIS = 4200

/** The aerial's dimmest (a beat goes from this to full strength and back): nearly out, so that each beat can be seen when you look, though it is slow enough never to catch the eye. */
internal const val AERIAL_DIM = 0.2f

/** How bright the aerial is [phase] (0..1) of the way round a beat: dimmest at 0 and 1, full strength at 0.5, smooth in between (a cosine). */
internal fun aerialBrightness(phase: Float): Float = AERIAL_DIM + (1f - AERIAL_DIM) * (0.5f - 0.5f * cos(2.0 * PI * phase).toFloat())

/**
 * The jelly phone with its neon: [light] says which (see [PhoneLight]). The aerial beats unless `a2desktop.pulse` is `off` (the tests' build: their pictures must not move), when it stays at full strength.
 */
@Composable
internal fun PhoneStatusIcon(light: PhoneLight, modifier: Modifier = Modifier, size: Dp = PHONE_ICON_DP.dp) {
    val beating = remember { System.getProperty("a2desktop.pulse") != "off" }
    val phase: State<Float>? = if (beating && light != PhoneLight.NONE) {
        rememberInfiniteTransition(label = "aerial").animateFloat(0f, 1f, infiniteRepeatable(tween(AERIAL_BEAT_MILLIS, easing = LinearEasing), RepeatMode.Restart), label = "beat")
    } else {
        null
    }
    Box(modifier.size(size)) {
        RetroPhone(connected = light == PhoneLight.CONNECTED, size = size)
        val neon = light.neon()
        if (neon != null) Canvas(Modifier.matchParentSize()) { drawPhoneNeon(neon, light, phase?.value?.let(::aerialBrightness) ?: 1f) }
    }
}

/** Where RetroPhone puts the screen and the aerial, in its 48 x 48 units (kept here as numbers; the picture tests would show if the shared drawing ever moved them). */
private const val SCREEN_LEFT = 15.5f
private const val SCREEN_TOP = 12.5f
private const val SCREEN_WIDTH = 15f
private const val SCREEN_HEIGHT = 8.5f
private const val SCREEN_RADIUS = 1.8f
private const val AERIAL_LEFT = 28f
private const val AERIAL_TOP = 2.5f
private const val AERIAL_WIDTH = 3.6f
private const val AERIAL_HEIGHT = 8f

private fun DrawScope.drawPhoneNeon(neon: Color, light: PhoneLight, aerial: Float) {
    val s = size.minDimension / 48f
    if (light == PhoneLight.AWAY) {
        // A faint yellow glow hugging the body (the connected phone has its own green one, drawn by RetroPhone).
        for ((width, alpha) in listOf(9f to 0.06f, 6f to 0.10f, 3.5f to 0.16f)) {
            drawRoundRect(neon.copy(alpha = alpha), Offset((12f - width / 2f) * s, (7f - width / 2f) * s), Size((22f + width) * s, (38f + width) * s), CornerRadius((6.5f + width / 2f) * s), style = Stroke(width * s))
        }
    }
    // The screen: a soft glow, then a neon tube round the little square with a paler hot line in its middle.
    drawIntoCanvas { canvas ->
        Paint().use { paint ->
            paint.isAntiAlias = true
            paint.mode = PaintMode.STROKE
            paint.strokeWidth = 3.4f * s
            paint.color = neon.copy(alpha = 0.7f).toArgb()
            paint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, 1.8f * s)
            canvas.nativeCanvas.drawRRect(RRect.makeXYWH(SCREEN_LEFT * s, SCREEN_TOP * s, SCREEN_WIDTH * s, SCREEN_HEIGHT * s, SCREEN_RADIUS * s), paint)
        }
    }
    val corner = CornerRadius(SCREEN_RADIUS * s)
    drawRoundRect(neon, Offset(SCREEN_LEFT * s, SCREEN_TOP * s), Size(SCREEN_WIDTH * s, SCREEN_HEIGHT * s), corner, style = Stroke(1.2f * s))
    drawRoundRect(Color.White.copy(alpha = 0.55f), Offset(SCREEN_LEFT * s, SCREEN_TOP * s), Size(SCREEN_WIDTH * s, SCREEN_HEIGHT * s), corner, style = Stroke(0.45f * s))
    // The aerial: lit in the colour, breathing between dim and full, with a small glow round its tip.
    val tip = Offset((AERIAL_LEFT + AERIAL_WIDTH / 2f) * s, (AERIAL_TOP + 2f) * s)
    drawCircle(Brush.radialGradient(listOf(neon.copy(alpha = 0.6f * aerial), Color.Transparent), center = tip, radius = 6.5f * s), radius = 6.5f * s, center = tip)
    drawRoundRect(neon.copy(alpha = aerial), Offset(AERIAL_LEFT * s, AERIAL_TOP * s), Size(AERIAL_WIDTH * s, AERIAL_HEIGHT * s), CornerRadius(AERIAL_WIDTH / 2f * s))
}

/**
 * The Phone button (PC0.8 is the phone on it): only the jelly phone, filling the bar from top to bottom, lit by [light]; lit like the other buttons while the Phone page is showing. It says
 * what it shows to a screen reader ("Phone: connected").
 */
@Composable
internal fun PhoneNavButton(light: PhoneLight, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(PHONE_BUTTON_WIDTH_DP.dp)
            .height(PHONE_BUTTON_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; this.selected = selected; contentDescription = "Phone: ${light.words}" },
        contentAlignment = Alignment.Center,
    ) {
        PhoneStatusIcon(light, Modifier.devRef("0.8", "Phone connection icon"))
    }
}
