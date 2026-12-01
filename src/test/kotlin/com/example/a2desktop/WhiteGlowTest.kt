package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.theme.GlassCard
import com.example.a2desktop.theme.WHITE_GLOW_BRIGHTNESS
import com.example.a2desktop.theme.whiteGlow
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * The snowy-white glow around the app's boxes: it is only OUTSIDE the box (nothing inside changes), white (not tinted), around all four sides and
 * the rounded corners, fades out within about 40 px, and its brightness is the one number [WHITE_GLOW_BRIGHTNESS] (25%) — it never gets brighter than
 * that on a black background. Measured on real pixels.
 */
@OptIn(ExperimentalComposeUiApi::class)
class WhiteGlowTest {
    // A 180 x 80 box at (60, 60) on a 300 x 200 black canvas: x 60..240, y 60..140, corners 20 px round.
    private val left = 60
    private val top = 60
    private val right = 240
    private val bottom = 140

    private fun scene(draw: @androidx.compose.runtime.Composable () -> Unit): BufferedImage {
        val scene = ImageComposeScene(width = 300, height = 200, density = Density(1f)) {
            A2Theme { Box(Modifier.fillMaxSize().background(Color.Black)) { draw() } }
        }
        try {
            scene.render(0)
            return javax.imageio.ImageIO.read(scene.render(100_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes.inputStream())
        } finally {
            scene.close()
        }
    }

    private fun plainBox(brightness: Float): BufferedImage = scene {
        Box(Modifier.offset(left.dp, top.dp).size(180.dp, 80.dp).whiteGlow(RoundedCornerShape(20.dp), brightness).background(Color.Black, RoundedCornerShape(20.dp)))
    }

    private fun card(glow: Float): BufferedImage = scene {
        GlassCard(Modifier.offset(left.dp, top.dp).size(180.dp, 80.dp), glow = glow) {}
    }

    private fun BufferedImage.maxChannel(): Int {
        var most = 0
        for (y in 0 until height) for (x in 0 until width) most = maxOf(most, r(x, y), g(x, y), b(x, y))
        return most
    }

    @Test fun theBrightnessIsAQuarter() {
        assertEquals(0.25f, WHITE_GLOW_BRIGHTNESS)
    }

    @Test fun theGlowIsOnAllFourSidesJustOutsideTheBox() {
        val img = plainBox(WHITE_GLOW_BRIGHTNESS)
        listOf(
            "left" to (left - 3 to 100), "right" to (right + 2 to 100), "above" to (150 to top - 3), "below" to (150 to bottom + 2),
            "outside the top-left corner" to (left + 2 to top + 2),
        ).forEach { (side, p) ->
            val (x, y) = p
            assertTrue(img.r(x, y) >= 12 && img.g(x, y) >= 12 && img.b(x, y) >= 12, "glow $side at ($x,$y): ${img.r(x, y)},${img.g(x, y)},${img.b(x, y)}")
        }
    }

    @Test fun nothingInsideTheBoxChanges() {
        val img = plainBox(WHITE_GLOW_BRIGHTNESS)
        listOf(left + 4 to 100, right - 5 to 100, 150 to top + 4, 150 to bottom - 5, 150 to 100, left + 24 to top + 24).forEach { (x, y) ->
            assertEquals(0, img.r(x, y) + img.g(x, y) + img.b(x, y), "inside at ($x,$y) stays black — the glow is cut away there")
        }
    }

    @Test fun theGlowFadesOutWithin40Pixels() {
        val img = plainBox(WHITE_GLOW_BRIGHTNESS)
        listOf(10 to 100, 150 to 5, 295 to 100, 150 to 195, 5 to 5).forEach { (x, y) ->
            assertTrue(img.r(x, y) + img.g(x, y) + img.b(x, y) <= 3, "far from the box at ($x,$y) is still black: ${img.r(x, y)},${img.g(x, y)},${img.b(x, y)}")
        }
        val near = img.r(left - 3, 100)
        val farther = img.r(left - 20, 100)
        assertTrue(near > farther && farther > 0, "it fades with distance: $near then $farther")
    }

    @Test fun itIsWhiteNotTintedAndNeverBrighterThanAQuarter() {
        val img = plainBox(WHITE_GLOW_BRIGHTNESS)
        val x = left - 3
        val (r, g, b) = Triple(img.r(x, 100), img.g(x, 100), img.b(x, 100))
        assertTrue(r >= b * 0.8 && g >= b * 0.8 && b >= r, "snowy white — all three channels close, a little cold: $r,$g,$b")
        // 25% of 255 is 64; allow a few steps for rounding.
        assertTrue(img.maxChannel() <= 70, "brighter than 25%: ${img.maxChannel()}")
        assertTrue(img.maxChannel() >= 30, "but it is there: ${img.maxChannel()}")
    }

    @Test fun theBrightnessScalesTheGlowAndZeroTurnsItOff() {
        val quarter = plainBox(0.25f).maxChannel()
        val half = plainBox(0.5f).maxChannel()
        assertTrue(half in (quarter * 17 / 10)..(quarter * 23 / 10), "twice the brightness is about twice the glow: $quarter -> $half")
        assertEquals(0, plainBox(0f).maxChannel(), "0 draws nothing")
    }

    // ---- the app's cards ----

    @Test fun everyCardGetsTheGlowOutsideAndLooksTheSameInside() {
        val withGlow = card(WHITE_GLOW_BRIGHTNESS)
        val without = card(0f)
        listOf(150 to 100, left + 10 to 100, right - 10 to 100, 150 to top + 10, 150 to bottom - 10).forEach { (x, y) ->
            assertEquals(without.getRGB(x, y), withGlow.getRGB(x, y), "inside the card at ($x,$y) is unchanged by the glow")
        }
        val x = left - 4
        assertTrue(withGlow.r(x, 100) > without.r(x, 100) + 8, "outside the card is lit: ${without.r(x, 100)} -> ${withGlow.r(x, 100)}")
        assertTrue(withGlow.maxChannel() <= 120, "and it stays soft: ${withGlow.maxChannel()}")
    }
}
