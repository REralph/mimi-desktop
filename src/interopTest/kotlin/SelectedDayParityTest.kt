package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.ui.calendar.CellWork
import com.example.a2.ui.calendar.DayCellBody
import com.example.a2.ui.calendar.DayEmoji
import com.example.a2.ui.theme.SELECT_FILL_ALPHA
import com.example.a2.ui.theme.glowInwardFraction as phoneGlowInward
import com.example.a2.ui.theme.glowRiseFraction as phoneGlowRise
import com.example.a2.ui.theme.habitNeon
import com.example.a2.ui.theme.selectGrowDp as phoneGrow
import com.example.a2.ui.theme.selectLiftDp as phoneLift
import com.example.a2.ui.theme.selectReachDp as phoneReach
import com.example.a2.ui.theme.selectedDay
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.glowInwardFraction
import com.example.a2desktop.ui.glowRiseFraction
import com.example.a2desktop.ui.selectGrowDp
import com.example.a2desktop.ui.selectLiftDp
import com.example.a2desktop.ui.selectReachDp
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat

/**
 * The selected day's look (the box rises a very little and a white light comes up inside it, 2026-11-28, reworked 2026-11-29) is one file carried by both apps. This fails if the phone's copy and the desktop's ever differ in
 * anything but the package line, and draws the phone's own copy at a phone cell's size (53 x 46 dp, 3 dp from its neighbours) to see that the box rises a little, and that the light is white, inside the box and not outside it.
 */
@OptIn(ExperimentalComposeUiApi::class)
class SelectedDayParityTest {
    private fun code(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("//") && !it.startsWith("package ") }

    @Test fun thePhoneAndTheDesktopCarryTheSameFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/theme/SelectedDay.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/SelectedDay.kt"),
            "SelectedDay.kt has drifted between the phone and desktop projects",
        )
    }

    @Test fun theTwoCopiesPlaceTheLightAndTheRiseTheSameWay() {
        listOf(0f, 0.25f, 0.5f, 1f).forEach { p ->
            assertEquals(glowInwardFraction(p), phoneGlowInward(p), 0f)
            assertEquals(glowRiseFraction(p), phoneGlowRise(p), 0f)
        }
        listOf(3f, 6f).forEach { gap ->
            assertEquals(selectReachDp(gap), phoneReach(gap), 0f)
            assertEquals(selectLiftDp(gap), phoneLift(gap), 0f)
            assertEquals(selectGrowDp(gap), phoneGrow(gap), 0f)
        }
    }

    // ---- the phone's cell, drawn at its own size ----

    @Composable
    private fun PhoneCell(day: Int, selected: Boolean) {
        Box(
            Modifier.padding(1.5.dp).width(53.dp).height(46.dp)
                .selectedDay(selected, corner = 8.dp, gap = 3.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) Color.White.copy(alpha = SELECT_FILL_ALPHA) else Color.Transparent)
                .habitNeon(listOf(Color(0xFFFDD835)), corner = 8.dp),
        ) {
            DayCellBody(day = day, isToday = false, work = CellWork(start = "08:00", end = "16:30"), emojis = listOf(DayEmoji("🧴", false)))
        }
    }

    private fun draw(time: Long, selected: Int, settle: Boolean): Bitmap {
        val scale = 4f
        val scene = ImageComposeScene(width = (3 * 58 * scale).toInt() + 40, height = (70 * scale).toInt(), density = Density(scale)) {
            A2Theme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    Row(Modifier.fillMaxWidth().padding(10.dp)) {
                        listOf(11, 12, 13).forEach { d -> PhoneCell(d, selected = d == selected) }
                    }
                }
            }
        }
        try {
            scene.render(0).close()
            if (settle) for (i in 1..10) scene.render(i * 50_000_000L).close() // half a second: the rise takes a quarter of one
            val image = scene.render(if (settle) 550_000_000L else time)
            return Bitmap.makeFromImage(image).also { image.close() }
        } finally {
            scene.close()
        }
    }

    private fun Bitmap.bright(x: Int, y: Int): Int = getColor(x.coerceIn(0, width - 1), y.coerceIn(0, height - 1)).let { ((it shr 16) and 0xFF) + ((it shr 8) and 0xFF) + (it and 0xFF) }

    @Test fun theSelectedPhoneCellRisesALittleAndHasAWhiteLightInsideIt() {
        val before = System.getProperty("a2desktop.select")
        System.setProperty("a2desktop.select", "on") // the tests' build switches the effect off; this one is about the effect
        try {
            checkTheSelectedPhoneCell()
        } finally {
            if (before == null) System.clearProperty("a2desktop.select") else System.setProperty("a2desktop.select", before)
        }
    }

    private fun checkTheSelectedPhoneCell() {
        val scale = 4f
        val picture = draw(0, selected = 12, settle = true)
        File("build/test-shots").also { it.mkdirs() }.resolve("phone_selected_day.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(picture).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        // The cell's layout box: 10 dp margin + 1.5 dp padding, second of three 58 dp columns (53 + 2 x 1.5 + 2): left edge at 10 + 58 + 1.5 dp, top at 11.5 dp, 46 dp tall.
        val left = ((10f + 58f + 1.5f) * scale)
        val top = ((10f + 1.5f) * scale)
        val bottom = ((10f + 1.5f + 46f) * scale)
        val midX = (left + 53f * scale / 2f).toInt()
        val neighbourX = (((10f + 1.5f) * scale) + 53f * scale / 2f).toInt()
        // The light is INSIDE the box: just inside its bottom edge it is brighter than inside the neighbour (not selected), and it is white.
        val inside = picture.bright(midX, (bottom - 3f * scale).toInt())
        val neighbourInside = picture.bright(neighbourX, (bottom - 3f * scale).toInt())
        assertTrue(inside > neighbourInside + 60, "a white light inside the selected box ($inside) that the one beside it has not ($neighbourInside)")
        val c = picture.getColor(midX, (bottom - 3f * scale).toInt())
        assertTrue(kotlin.math.abs(((c shr 16) and 0xFF) - (c and 0xFF)) < 25, "and it is white, not coloured")
        // ...and NOTHING is lit outside it: in the 3 dp between the cells, under the box, the picture is what it is under the neighbour.
        val under = picture.bright(midX, (bottom + 1.2f * scale).toInt())
        val neighbourUnder = picture.bright(neighbourX, (bottom + 1.2f * scale).toInt())
        assertTrue(kotlin.math.abs(under - neighbourUnder) <= 8, "no light spilling under the box ($under against $neighbourUnder)")
        // It has risen a little, and only a little: the top of the box is at most the reach (a third of the 3 dp between the cells, about a dp) above its place.
        fun topOfBox(x: Int): Int {
            for (y in 0 until picture.height) if (picture.bright(x, y) > 60) return y
            return -1
        }
        val risen = topOfBox(midX)
        val reachPx = selectReachDp(3f) * scale
        assertTrue(risen >= 0 && top - risen >= 0.5f && top - risen <= reachPx + 2f, "the top of the box is a little above its place ($risen px against ${top} px; the most it may reach is ${reachPx} px)")
    }
}
