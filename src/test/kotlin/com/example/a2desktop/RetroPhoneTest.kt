package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.ui.RetroPhone
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The retro jelly phone (2026-11-27): connected, a neon green glow lights the background behind it and its screen is lit with signal bars; not connected, the plastic is dull, the screen dark and there is no glow at all.
 * It is drawn on a dark panel 96 px across (two pixels to a drawing unit), so (x, y) below are the drawing's own units doubled.
 */
class RetroPhoneTest {
    private val panel = Color(0xFF18191C)

    private fun draw(connected: Boolean, name: String? = null): Bitmap {
        val scene = ImageComposeScene(width = 96, height = 96, density = Density(1f)) {
            Box(Modifier.size(96.dp).background(panel)) { RetroPhone(connected = connected, size = 96.dp) }
        }
        try {
            val image: Image = scene.render(0)
            if (name != null) File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            return Bitmap.makeFromImage(image)
        } finally {
            scene.close()
        }
    }

    private fun Bitmap.rgb(unitX: Float, unitY: Float): Triple<Int, Int, Int> {
        val c = getColor((unitX * 2).toInt(), (unitY * 2).toInt())
        return Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
    }

    private val panelRgb = Triple(0x18, 0x19, 0x1C)

    @Test fun connectedItGlowsGreenInTheBackgroundBesideTheBody() {
        val on = draw(connected = true, name = "retro_phone_connected")
        val (r, g, b) = on.rgb(9.5f, 26f) // just outside the left edge of the body
        assertTrue(g - r > 50 && g - b > 50, "green glow beside the phone: ${Triple(r, g, b)}")
        val far = on.rgb(2f, 45f) // a corner of the drawing, far from it
        assertTrue(far.second - far.first < 25, "the glow fades out before the edge: $far")
    }

    @Test fun notConnectedThereIsNoGlowAtAll() {
        val off = draw(connected = false, name = "retro_phone_disconnected")
        assertEquals(panelRgb, off.rgb(9.5f, 26f), "the background beside the phone is just the panel")
        var greenish = 0
        for (y in 0 until 96) for (x in 0 until 96) {
            val c = off.getColor(x, y)
            if (((c shr 8) and 0xFF) - ((c shr 16) and 0xFF) > 30) greenish++
        }
        assertEquals(0, greenish, "nothing on a dull phone is green")
    }

    @Test fun theScreenIsLitWithSignalBarsWhenConnectedAndDarkWhenNot() {
        val on = draw(true)
        val off = draw(false)
        val lit = on.rgb(17f, 14f) // the screen, left of the bars' top
        val dark = off.rgb(17f, 14f)
        assertTrue(lit.second > 220 && lit.first > 120, "a bright green screen: $lit")
        assertTrue(dark.second < 90 && dark.first < 70, "a dark screen: $dark")
        val bar = on.rgb(24.5f, 18f) // the tallest bars, in dark ink on the lit screen
        assertTrue(bar.second < 100, "a signal bar: $bar")
    }

    @Test fun theBodyIsTranslucentJellyNotAFlatColourAndKeepsItsShape() {
        val on = draw(true)
        val top = on.rgb(23f, 11.3f)
        val low = on.rgb(23f, 43.5f)
        assertNotEquals(top, low, "the plastic shades from violet at the top to blue at the bottom")
        assertTrue(top.third > 150 && low.third > 150, "violet and blue are both blue-heavy: $top $low")
        assertEquals(panelRgb, draw(false).rgb(2f, 2f), "nothing is drawn in the corner")
        // Two keys in a row of the keypad are lighter than the plastic round them.
        val key = on.rgb(18.2f, 25.9f)
        val between = on.rgb(14.4f, 25.9f)
        assertTrue(key.first + key.second + key.third > between.first + between.second + between.third + 60, "the keys are lighter: $key against $between")
    }

    @Test fun theSameStateDrawsTheSamePictureEveryTime() {
        val a = draw(true)
        val b = draw(true)
        for (y in 0 until 96 step 3) for (x in 0 until 96 step 3) assertEquals(a.getColor(x, y), b.getColor(x, y))
    }
}
