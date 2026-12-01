package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.ui.vitality.MimiAvatar
import com.example.a2.ui.vitality.faceFor
import com.example.a2.vitality.VitalityBand
import com.example.a2desktop.theme.A2Theme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * The Vitality card's companion (2026-11-27), drawn at 100 dp a face (scale 2, so 200 px): a young man with a quiff, stubble and brown skin, with a different face for each mood. The picture of all seven is in
 * build/test-shots/phone_avatar_moods.png; what is checked is that he is what he is said to be — brown skin, dark hair, a shirt — and that the moods really differ where the face changes.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneAvatarTest {
    private val moods: List<VitalityBand?> = VitalityBand.entries + listOf(null)
    private val box = 100 // dp
    private val scale = 2

    private fun portrait(blink: Boolean = false): Bitmap {
        val scene = ImageComposeScene(width = moods.size * (box + 8) * scale + 8 * scale, height = (box + 16) * scale, density = Density(scale.toFloat())) {
            A2Theme {
                Box(Modifier.fillMaxSize().background(Color(0xFF101114))) {
                    Row(Modifier.padding(8.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                        moods.forEach { band -> MimiAvatar(faceFor(band), box.dp, blink = { blink }) }
                    }
                }
            }
        }
        try {
            scene.render(0)
            val image = scene.render(50_000_000)
            return Bitmap.makeFromImage(image).also { image.close() }
        } finally {
            scene.close()
        }
    }

    private fun Bitmap.rgb(x: Int, y: Int): Triple<Int, Int, Int> {
        val c = getColor(x.coerceIn(0, width - 1), y.coerceIn(0, height - 1))
        return Triple((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF)
    }

    /** The pixel at ([ux], [uy]) of the 100 x 100 drawing of the mood at [index]. */
    private fun Bitmap.at(index: Int, ux: Float, uy: Float): Triple<Int, Int, Int> =
        rgb(((8 + index * (box + 8)) * scale + ux * box * scale / 100f).toInt(), ((8) * scale + uy * box * scale / 100f).toInt())

    private fun Bitmap.differing(a: Int, b: Int, ux0: Float, uy0: Float, ux1: Float, uy1: Float): Int {
        var n = 0
        val step = 1
        for (uy in (uy0 * 2).toInt()..(uy1 * 2).toInt() step step) for (ux in (ux0 * 2).toInt()..(ux1 * 2).toInt() step step) {
            if (at(a, ux / 2f, uy / 2f) != at(b, ux / 2f, uy / 2f)) n++
        }
        return n
    }

    @Test fun heIsAManWithBrownSkinDarkHairAndAShirtInEveryMood() {
        val pic = portrait()
        File("build/test-shots").also { it.mkdirs() }.resolve("phone_avatar_moods.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(pic).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        moods.indices.forEach { i ->
            val cheek = pic.at(i, 36f, 56f)
            assertTrue(cheek.first in 110..215 && cheek.first > cheek.second && cheek.second > cheek.third && cheek.first - cheek.third in 40..120, "mood $i: brown skin on the cheek, not pale or grey: $cheek")
            val hair = pic.at(i, 50f, 11f)
            assertTrue(hair.first < 60 && hair.second < 60 && hair.third < 60, "mood $i: dark hair on top: $hair")
            val shirt = pic.at(i, 50f, 96f)
            assertTrue(shirt.third >= shirt.first && shirt.first in 20..90, "mood $i: a slate shirt at the bottom: $shirt")
        }
    }

    @Test fun theMoodsLookDifferentWhereTheFaceChanges() {
        val pic = portrait()
        val radiant = moods.indexOf(VitalityBand.RADIANT)
        val drained = moods.indexOf(VitalityBand.DRAINED)
        val steady = moods.indexOf(VitalityBand.STEADY)
        val asleep = moods.indexOf(null)
        assertTrue(pic.differing(radiant, drained, 40f, 60f, 60f, 76f) > 150, "the mouth: a grin against a frown")
        assertTrue(pic.differing(steady, asleep, 34f, 42f, 66f, 54f) > 100, "the eyes: open against closed")
        assertTrue(pic.differing(steady, radiant, 34f, 36f, 66f, 44f) > 40, "the brows move between a straight face and a happy one")
        // Every pair of moods differs somewhere on the face.
        for (a in moods.indices) for (b in a + 1 until moods.size) {
            assertTrue(pic.differing(a, b, 28f, 36f, 72f, 76f) > 60, "moods $a and $b are told apart")
        }
    }

    /** The companion in his round frame: calm, hurt by bad habits (the red edge) and charged by the gym (the gold bolt), side by side. */
    @Test fun theCompanionInHisFrameCalmHurtAndCharged() {
        val states = listOf(
            Triple(VitalityBand.STRONG, 0, false),
            Triple(VitalityBand.RUN_DOWN, 3, false),
            Triple(VitalityBand.RADIANT, 0, true),
            Triple(VitalityBand.DRAINED, 6, false),
        )
        val scene = ImageComposeScene(width = states.size * 120 * scale, height = 120 * scale, density = Density(scale.toFloat())) {
            A2Theme {
                Box(Modifier.fillMaxSize().background(Color(0xFF18191C))) {
                    Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp), modifier = Modifier.padding(4.dp)) {
                        states.forEach { (band, damage, charged) ->
                            com.example.a2.ui.vitality.CompanionEmoji(band = band, progress = 0.6f, showRing = true, damage = damage, charged = charged, animate = false)
                        }
                    }
                }
            }
        }
        try {
            scene.render(0)
            val image = scene.render(50_000_000)
            File("build/test-shots").also { it.mkdirs() }.resolve("phone_companion_states.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            image.close()
        } finally {
            scene.close()
        }
    }

    @Test fun aBlinkClosesTheEyesOfAnAwakeManAndLeavesASleepingOneAlone() {
        val open = portrait(blink = false)
        val blink = portrait(blink = true)
        val steady = moods.indexOf(VitalityBand.STEADY)
        val asleep = moods.indexOf(null)
        var eyes = 0
        for (uy in 40..56) for (ux in 34..66) if (open.at(steady, ux.toFloat(), uy.toFloat()) != blink.at(steady, ux.toFloat(), uy.toFloat())) eyes++
        assertTrue(eyes > 60, "his eyes shut for the blink: $eyes pixels changed")
        var same = 0
        for (uy in 40..56) for (ux in 34..66) if (open.at(asleep, ux.toFloat(), uy.toFloat()) == blink.at(asleep, ux.toFloat(), uy.toFloat())) same++
        assertTrue(same == 17 * 33, "a sleeping man's eyes are already shut")
    }
}
