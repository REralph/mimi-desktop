package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.ui.STAR_MAX
import com.example.a2desktop.ui.Star
import com.example.a2desktop.ui.StarfieldBackground
import com.example.a2desktop.ui.makeStars
import com.example.a2desktop.ui.starAlpha
import com.example.a2desktop.ui.starX
import com.example.a2desktop.ui.starY
import com.example.a2desktop.ui.starsFor
import java.awt.image.BufferedImage
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

/**
 * The slow starry-snow background: the motion maths (always the same stars, always slow, always inside the screen), how it draws on a black window
 * of two sizes, that it moves when it should and stands still when told to, and that it never swallows a touch meant for what is on top of it.
 */
@OptIn(ExperimentalComposeUiApi::class)
class StarfieldTest {
    private val stars = makeStars()

    // ---- the stars ----

    @Test fun theSameSeedMakesTheSameStarsEveryTime() {
        assertEquals(makeStars(), makeStars())
        assertEquals(STAR_MAX, makeStars().size)
        assertNotEquals(makeStars(seed = 7), makeStars(seed = 8))
        assertEquals(makeStars(60), makeStars().take(60), "a smaller count is the first stars of the bigger one: the picture only grows")
    }

    @Test fun everyStarIsSmallFaintAndSlow() {
        stars.forEach { s ->
            assertTrue(s.x in 0f..1f && s.y in 0f..1f, "starts on screen: $s")
            assertTrue(s.radiusDp in 0.8f..3.2f, "small: ${s.radiusDp}")
            assertTrue(s.alpha in 0.25f..0.9f, "never fully bright: ${s.alpha}")
            assertTrue(s.fall in 0.003f..0.03f, "slow: ${s.fall}")
            assertTrue(s.sway in 0.004f..0.03f && s.swayHz in 0.02f..0.1f, "a gentle sway: ${s.sway} at ${s.swayHz}")
            assertTrue(s.twinkleHz in 0.05f..0.5f, "a slow twinkle: ${s.twinkleHz}")
            assertTrue(s.phase in 0f..(2 * PI).toFloat())
        }
    }

    @Test fun theQuickestFlakeTakesAboutHalfAMinuteToCrossTheScreen() {
        val quickest = stars.maxOf { it.fall }
        assertTrue(1f / quickest >= 30f, "crossing time ${1f / quickest} s")
        assertTrue(stars.minOf { it.fall } <= 0.01f, "and most of the little stars barely move")
    }

    @Test fun aboutOneInThreeIsBiggerFainterSnow() {
        val snow = stars.count { it.radiusDp >= 1.7f }
        assertTrue(snow in 35..65, "snow: $snow of ${stars.size}")
        assertTrue(stars.filter { it.radiusDp >= 1.7f }.all { it.alpha <= 0.6f && it.fall >= 0.012f }, "snow is fainter and falls faster than the stars")
        assertTrue(stars.filter { it.radiusDp < 1.7f }.all { it.fall <= 0.01f }, "the little stars barely move")
    }

    @Test fun theStarsAreSpreadOverTheWholeScreen() {
        val quadrants = stars.groupingBy { (if (it.x < 0.5f) 0 else 1) + (if (it.y < 0.5f) 0 else 2) }.eachCount()
        assertEquals(4, quadrants.size)
        quadrants.values.forEach { assertTrue(it >= 20, "each quarter has a fair share: $quadrants") }
    }

    // ---- the motion ----

    @Test fun aStarStartsWhereItWasMadeAndDriftsDownwards() {
        val s = Star(x = 0.5f, y = 0.2f, radiusDp = 1f, alpha = 0.5f, fall = 0.01f, sway = 0.01f, swayHz = 0.05f, twinkleHz = 0.2f, phase = 0f)
        assertEquals(0.2f, starY(s, 0f), 1e-6f)
        assertEquals(0.5f, starX(s, 0f), 1e-6f)
        assertEquals(0.3f, starY(s, 10f), 1e-5f, "10 s at 0.01 screens a second")
        assertTrue(starY(s, 20f) > starY(s, 10f))
    }

    @Test fun aStarThatFallsOffTheBottomComesRoundAgainAtTheTop() {
        val s = stars.first()
        stars.forEach { star -> listOf(0f, 1f, 37.5f, 1000f, 123456f).forEach { t ->
            assertTrue(starY(star, t) in 0f..1f && starX(star, t) in 0f..1f && starAlpha(star, t) in 0f..1f, "inside the screen at $t s: $star")
        } }
        assertEquals(s.y, starY(s, 1f / s.fall), 1e-3f, "one full pass later it is where it began")
        val low = Star(0.5f, 0.99f, 1f, 0.5f, 0.02f, 0f, 0.05f, 0.2f, 0f)
        assertTrue(starY(low, 1f) < 0.1f, "past the bottom, it is back near the top: ${starY(low, 1f)}")
    }

    @Test fun theSwayStaysSmall() {
        stars.forEach { s ->
            (0..200).forEach { i ->
                val d = starX(s, i * 0.7f) - s.x
                val wrapped = minOf(abs(d), 1f - abs(d))
                assertTrue(wrapped <= s.sway + 1e-4f, "swing ${wrapped} of at most ${s.sway}")
            }
        }
    }

    @Test fun theTwinkleStaysBetweenFortyAndOneHundredPercentOfItsOwnBrightness() {
        stars.forEach { s ->
            val seen = (0..400).map { starAlpha(s, it * 0.25f) }
            assertTrue(seen.all { it >= s.alpha * 0.4f - 1e-4f && it <= s.alpha + 1e-4f }, "alpha ${seen.min()}..${seen.max()} of ${s.alpha}")
            assertTrue(seen.max() - seen.min() > s.alpha * 0.2f, "it does twinkle over 100 s")
        }
    }

    @Test fun aBiggerWindowShowsMoreStarsUpToTheMost() {
        assertEquals(48, starsFor(360f, 800f), "a phone")
        assertEquals(STAR_MAX, starsFor(1360f, 860f), "the desktop window")
        assertEquals(30, starsFor(100f, 100f), "never fewer than 30")
        assertTrue(starsFor(1060f, 700f) in starsFor(360f, 800f)..STAR_MAX)
    }

    // ---- drawn ----

    private fun render(width: Int, height: Int, animate: Boolean, frames: List<Long> = listOf(0L, 100_000_000L), pause: Long = 0, content: @androidx.compose.runtime.Composable () -> Unit = {}): List<BufferedImage> {
        val scene = ImageComposeScene(width = width, height = height, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) { StarfieldBackground(animate = animate); content() }
        }
        try {
            return frames.map { time ->
                if (pause > 0) Thread.sleep(pause)
                val bytes = scene.render(time).encodeToData(EncodedImageFormat.PNG)!!.bytes
                javax.imageio.ImageIO.read(bytes.inputStream())
            }
        } finally {
            scene.close()
        }
    }

    private fun BufferedImage.lit(): Int {
        var n = 0
        for (y in 0 until height) for (x in 0 until width) if ((getRGB(x, y) and 0xFFFFFF) != 0) n++
        return n
    }

    private fun BufferedImage.brightest(): Int {
        var m = 0
        for (y in 0 until height) for (x in 0 until width) {
            val c = getRGB(x, y)
            m = maxOf(m, (c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
        }
        return m
    }

    @Test fun drawsPaleDotsOnABlackWindowAndNothingElse() {
        val image = render(360, 800, animate = false).first()
        val lit = image.lit()
        assertTrue(lit in 150..4000, "a scatter of small dots, not a wash: $lit of ${360 * 800} pixels")
        assertTrue(image.brightest() in 80..240, "pale but never glaring: ${image.brightest()}")
        val px = (0 until 800).flatMap { y -> (0 until 360).map { x -> image.getRGB(x, y) } }.first { (it and 0xFFFFFF) != 0 }
        val (r, g, b) = Triple((px shr 16) and 0xFF, (px shr 8) and 0xFF, px and 0xFF)
        assertTrue(b >= r && b >= g - 6, "snowy white, a little cold: $r,$g,$b")
    }

    @Test fun aBigWindowShowsMoreOfThemThanAPhone() {
        val phone = render(360, 800, animate = false).first().lit()
        val desktop = render(1360, 860, animate = false).first().lit()
        assertTrue(desktop > phone * 2, "desktop $desktop vs phone $phone")
    }

    @Test fun standingStillMeansTheSamePictureWhateverTheTime() {
        // With a real pause between frames, so a clock that was running WOULD have ticked in between.
        val (a, b, c) = render(360, 800, animate = false, frames = listOf(0L, 5_000_000_000L, 90_000_000_000L, 91_000_000_000L).take(3), pause = 80)
        assertTrue(sameImage(a, b) && sameImage(b, c), "no movement with animate off")
    }

    @Test fun movingMeansADifferentPictureAfterAWhileButStillTheSameNumberOfStars() {
        val times = (0..30).map { it * 100_000_000L } // 3 s of frame time, rendered with a real pause so the 24-a-second clock ticks
        val frames = render(360, 800, animate = true, frames = times, pause = 45)
        assertTrue(!sameImage(frames.first(), frames.last()), "it moved over 3 s")
        assertTrue(abs(frames.first().lit() - frames.last().lit()) < frames.first().lit() / 3, "about as many dots as before: ${frames.first().lit()} -> ${frames.last().lit()}")
    }

    @Test fun itNeverSwallowsATouchMeantForWhatIsBeneathIt() {
        var clicks = 0
        val scene = ImageComposeScene(width = 360, height = 800, density = Density(1f)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                Box(Modifier.fillMaxSize().clickable { clicks++ }) // underneath
                StarfieldBackground(animate = false) // drawn over it, as an overlay would be
            }
        }
        try {
            scene.render(0)
            val at = Offset(180f, 400f)
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(100_000_000)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(200_000_000)
            assertEquals(1, clicks)
        } finally {
            scene.close()
        }
    }

    private fun sameImage(a: BufferedImage, b: BufferedImage): Boolean {
        for (y in 0 until a.height) for (x in 0 until a.width) if (a.getRGB(x, y) != b.getRGB(x, y)) return false
        return true
    }
}
