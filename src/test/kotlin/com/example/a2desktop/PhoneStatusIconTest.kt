package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.ui.AERIAL_BEAT_MILLIS
import com.example.a2desktop.ui.AERIAL_DIM
import com.example.a2desktop.ui.JellyNeon
import com.example.a2desktop.ui.PHONE_ICON_DP
import com.example.a2desktop.ui.PhoneLight
import com.example.a2desktop.ui.PhoneStatusIcon
import com.example.a2desktop.ui.UNREACHABLE_AMBER
import com.example.a2desktop.ui.aerialBrightness
import com.example.a2desktop.ui.neon
import com.example.a2desktop.ui.phoneLight
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/** Which light the Phone button shows, and how the aerial beats (2026-11-27). */
class PhoneLightTest {
    @Test fun theLightFollowsTheLink() {
        assertEquals(PhoneLight.CONNECTED, phoneLight(reachable = true, paired = true))
        assertEquals(PhoneLight.CONNECTED, phoneLight(reachable = true, paired = false), "answering is answering")
        assertEquals(PhoneLight.AWAY, phoneLight(reachable = false, paired = true))
        assertEquals(PhoneLight.NONE, phoneLight(reachable = false, paired = false))
    }

    @Test fun greenWhenConnectedYellowWhenAwayNothingBeforePairing() {
        assertEquals(JellyNeon, PhoneLight.CONNECTED.neon())
        assertEquals(UNREACHABLE_AMBER, PhoneLight.AWAY.neon(), "the yellow of the Phone page's dot")
        assertNull(PhoneLight.NONE.neon())
        assertNotEquals(PhoneLight.CONNECTED.neon(), PhoneLight.AWAY.neon())
    }

    @Test fun theAerialBeatsFromDimToFullAndBackSmoothlyAndSlowly() {
        assertEquals(AERIAL_DIM, aerialBrightness(0f), 1e-4f)
        assertEquals(1f, aerialBrightness(0.5f), 1e-4f)
        assertEquals(AERIAL_DIM, aerialBrightness(1f), 1e-4f)
        assertEquals(aerialBrightness(0.2f), aerialBrightness(0.8f), 1e-4f, "the same rising as falling")
        val rising = (0..50).map { aerialBrightness(it / 100f) }
        assertTrue(rising.zipWithNext().all { (a, b) -> b >= a }, "up, then down: no jumps")
        assertTrue(rising.zipWithNext().all { (a, b) -> b - a < 0.03f }, "in small steps")
        assertTrue(AERIAL_BEAT_MILLIS in 3_000..6_000, "a beat takes seconds, not a fraction of one: $AERIAL_BEAT_MILLIS ms")
        assertTrue(AERIAL_DIM in 0.1f..0.4f, "nearly out at its dimmest, not quite")
    }

    @Test fun thePhoneFillsTheBarFromTopToBottom() {
        assertTrue(PHONE_ICON_DP >= 38, "it was 22 with a word under it: now $PHONE_ICON_DP dp")
        assertTrue(PHONE_ICON_DP <= 44, "and still fits the 46 dp bar")
    }
}

/**
 * The jelly phone with its neon, drawn for real on a dark panel 96 px across (two pixels to a drawing unit of the 48 x 48 one, so (x, y) below are the drawing's own units doubled): the
 * screen and the aerial in the colour of the link, green when it answers, yellow when it is out of reach, nothing before a phone is paired — and the aerial breathing slowly.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneStatusIconTest {
    private val panel = Color(0xFF18191C)

    private fun draw(light: PhoneLight, name: String? = null, at: Long = 0L, extra: List<Long> = emptyList()): Bitmap {
        val scene = ImageComposeScene(width = 96, height = 96, density = Density(1f)) {
            Box(Modifier.size(96.dp).background(panel)) { PhoneStatusIcon(light, size = 96.dp) }
        }
        try {
            extra.forEach { scene.render(it).close() }
            val image = scene.render(at)
            if (name != null) File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            return Bitmap.makeFromImage(image).also { image.close() }
        } finally {
            scene.close()
        }
    }

    private fun Bitmap.rgb(unitX: Float, unitY: Float): Triple<Int, Int, Int> {
        val c = getColor((unitX * 2).toInt(), (unitY * 2).toInt())
        return Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
    }

    private fun Bitmap.count(test: (Int, Int, Int) -> Boolean): Int {
        var n = 0
        for (y in 0 until height) for (x in 0 until width) {
            val c = getColor(x, y)
            if (test((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)) n++
        }
        return n
    }

    @Test fun connectedTheScreenIsRingedInGreenNeonAndTheAerialIsGreen() {
        val on = draw(PhoneLight.CONNECTED, name = "phone_status_connected")
        // The tube along the screen's top edge (unit y 12.5), looked at just above and just below the line: the neon's own green, with a paler hot line in its middle.
        val edge = listOf(on.rgb(23f, 12.2f), on.rgb(23f, 12.8f)).maxByOrNull { it.second }!!
        assertTrue(edge.second > 215 && edge.second - edge.third > 40, "a green neon tube round the screen: $edge")
        val aerial = on.rgb(29.8f, 6f)
        assertTrue(aerial.second > 200 && aerial.first < 140 && aerial.second - aerial.third > 100, "a green aerial: $aerial")
        assertTrue(on.count { r, g, b -> g > 200 && r < 150 && g - b > 90 } > 60, "plenty of neon green on it")
    }

    @Test fun awayTheScreenIsRingedInYellowNeonAndTheAerialIsYellowAndNothingIsGreen() {
        val away = draw(PhoneLight.AWAY, name = "phone_status_away")
        val edge = listOf(away.rgb(23f, 12.2f), away.rgb(23f, 12.8f)).maxByOrNull { it.first + it.second }!!
        assertTrue(edge.first > 200 && edge.second > 150 && edge.second - edge.third > 15, "a yellow neon tube round the screen: $edge")
        val aerial = away.rgb(29.8f, 6f)
        assertTrue(aerial.first > 220 && aerial.second > 170 && aerial.third < 130, "a yellow aerial: $aerial")
        val inside = away.rgb(23f, 17f)
        assertTrue(inside.first < 120 && inside.second < 120, "the screen itself stays dark: $inside")
        assertEquals(0, away.count { r, g, b -> g - r > 25 }, "nothing is green")
        val glow = away.rgb(10f, 26f) // just outside the left edge of the body
        assertTrue(glow.first - glow.second > 4 && glow.first > 0x18 + 8, "a faint yellow glow hugs the body: $glow")
    }

    @Test fun beforeAPhoneIsPairedThereIsNoNeonAtAll() {
        val none = draw(PhoneLight.NONE, name = "phone_status_none")
        assertEquals(0, none.count { r, g, b -> g - r > 25 }, "nothing green")
        assertEquals(0, none.count { r, g, b -> r > 200 && g > 150 && b < 120 }, "nothing yellow")
    }

    @Test fun theSameDullPhoneUnderTheNeonSoOnlyTheLightChanges() {
        // Yellow neon is drawn over the dull phone (the same one as with no light), so nothing else about the phone differs: far from the neon, the pictures are the same.
        val none = draw(PhoneLight.NONE)
        val away = draw(PhoneLight.AWAY)
        val keysNone = none.rgb(23f, 38f)
        val keysAway = away.rgb(23f, 38f)
        assertEquals(keysNone, keysAway, "the keys at the bottom of the phone are the same")
    }

    private fun Bitmap.brightness(unitX: Float, unitY: Float): Int = rgb(unitX, unitY).let { it.first + it.second + it.third }

    @Test fun theAerialBreathesSlowlyWhenTheBeatIsSwitchedOn() {
        val before = System.getProperty("a2desktop.pulse")
        System.setProperty("a2desktop.pulse", "on")
        try {
            val beat = AERIAL_BEAT_MILLIS * 1_000_000L
            val start = draw(PhoneLight.AWAY, at = 0L)
            val quarter = draw(PhoneLight.AWAY, at = beat / 4, extra = listOf(0L))
            val half = draw(PhoneLight.AWAY, at = beat / 2, extra = listOf(0L))
            val full = draw(PhoneLight.AWAY, at = beat, extra = listOf(0L))
            val dim = start.brightness(29.8f, 6f)
            val mid = quarter.brightness(29.8f, 6f)
            val bright = half.brightness(29.8f, 6f)
            assertTrue(bright > dim * 1.2, "brightest half way round the beat ($bright), dimmest at its start ($dim)")
            assertTrue(mid in (dim + 1)..(bright - 1), "a quarter of the way it is in between ($dim < $mid < $bright)")
            assertTrue(abs(full.brightness(29.8f, 6f) - dim) <= 6, "and back to the start after one beat (${full.brightness(29.8f, 6f)} against $dim)")
            // The screen's tube does not beat: only the aerial.
            assertEquals(start.rgb(23f, 12.5f), half.rgb(23f, 12.5f), "the neon round the screen stays steady")
        } finally {
            if (before == null) System.clearProperty("a2desktop.pulse") else System.setProperty("a2desktop.pulse", before)
        }
    }
}
