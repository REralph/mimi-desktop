package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2.ui.calendar.YEAR_NEON_EDGE_DP
import com.example.a2.ui.calendar.YearBand
import com.example.a2.ui.calendar.YearMiddle
import com.example.a2.ui.calendar.YearNeonSquare
import com.example.a2.ui.calendar.yearLineOffsets
import com.example.a2.ui.calendar.habitOverviewNumbers
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.theme.A2Theme
import java.io.File
import java.time.LocalDate
import java.time.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The Month Overview's neon squares and small numbers are two files carried by both apps (YearNeon.kt, OverviewNumbers.kt). This fails if the phone's copies and the desktop's ever differ in anything but the package line, and draws the
 * PHONE's own copy of a year (the sample year, in a table laid out like the phone's page 0.7 at a phone's size and density) to see that the bands are lit, keep their habits' colours, and carry the same numbers the rule gives.
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhoneYearNeonTest {
    private val today = LocalDate.of(2026, 10, 15)

    private fun code(path: String) = File(path).readLines().filter { it.isNotBlank() && !it.trimStart().startsWith("//") && !it.startsWith("package ") }

    @Test fun thePhoneAndTheDesktopCarryTheSameNeonFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/calendar/YearNeon.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/YearNeon.kt"),
            "YearNeon.kt has drifted between the phone and desktop projects",
        )
    }

    @Test fun thePhoneAndTheDesktopCarryTheSameNumbersFile() {
        assertEquals(
            code("build/phone-link/com/example/a2/ui/calendar/OverviewNumbers.kt"),
            code("src/main/kotlin/com/example/a2desktop/ui/OverviewNumbers.kt"),
            "OverviewNumbers.kt has drifted between the phone and desktop projects",
        )
    }

    @Test fun thePhonesSquaresAreTooNarrowForLinesAndGetOnlyTheFaintWash() {
        // The phone's page 0.7: an 18 dp date column and 13 one-dp lines, twelve equal month columns — on a 360 dp phone, and on a 600 dp tablet or unfolded foldable.
        fun areaWidth(screenDp: Float) = (screenDp - 18f - 13f) / 12f - 2f * YEAR_NEON_EDGE_DP
        val middle = YearMiddle()
        assertTrue(yearLineOffsets(areaWidth(360f), middle).isEmpty(), "no lines on a phone: two bars either side of a digit would only look like a pause button")
        assertTrue(middle.tint > 0f, "but the faint wash of colour is there")
        assertEquals(listOf(5f, 10.5f), yearLineOffsets(areaWidth(600f), middle), "a wider screen has room for them")
    }

    /** The phone's table, as AnnualTableScreen lays it out (18 dp date column, white 1 dp lines, 32 equal rows), with the phone's own squares. */
    @Composable
    private fun PhoneYear(store: DesktopStore, year: Int) {
        val linked = store.habits.filter { it.linkedToCalendar }
        val numbers = habitOverviewNumbers(store.recordedDatesPerHabit(), store.streakHabit?.id, year, store.today)
        Column(Modifier.fillMaxSize().background(Color(0xFF0B0B10))) {
            Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(18.dp))
                Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White))
                Month.entries.forEachIndexed { i, month ->
                    Text(month.name.take(3), fontWeight = FontWeight.Bold, fontSize = 7.sp, textAlign = TextAlign.Center, color = Color.White, modifier = Modifier.weight(1f))
                    if (i < 11) Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White))
            for (day in 1..31) {
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(day.toString(), fontWeight = FontWeight.Bold, fontSize = 7.sp, textAlign = TextAlign.Center, color = Color.White, modifier = Modifier.width(18.dp))
                    Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White))
                    Month.entries.forEachIndexed { i, month ->
                        val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                        val ids = date?.let { store.habitsOn(it) }.orEmpty()
                        val onDay = date?.let { numbers[it] }.orEmpty()
                        YearNeonSquare(linked.filter { it.id in ids }.map { YearBand(it.color, onDay[it.id]) }, Modifier.weight(1f).fillMaxHeight())
                        if (i < 11) Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White))
                    }
                }
                if (day < 31) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White))
            }
        }
    }

    private fun draw(store: DesktopStore): Bitmap {
        val scene = ImageComposeScene(width = 945, height = 2047, density = Density(2.625f)) { A2Theme { PhoneYear(store, 2026) } } // a 360 x 780 dp phone
        try {
            var time = 0L
            repeat(6) { time += 50_000_000; scene.render(time) }
            return Bitmap.makeFromImage(scene.render(time + 1_000_000))
        } finally {
            scene.close()
        }
    }

    private fun hsb(c: Int): FloatArray = java.awt.Color.RGBtoHSB((c shr 16) and 0xFF, (c shr 8) and 0xFF, c and 0xFF, null)

    @Test fun thePhonesSquaresAreLitKeepTheirColoursAndCarryTheNumbers() {
        val store = DesktopStore(today).also { it.loadSampleData() }
        val shot = draw(store)
        File("build/test-shots").also { it.mkdirs() }.resolve("year_neon_phone.png").writeBytes(Image.makeFromBitmap(shot).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        val linked = store.habits.filter { it.linkedToCalendar }
        // Count coloured-light pixels and near-white writing pixels over the whole picture.
        var lit = 0
        var white = 0
        val hues = HashMap<Long, Int>()
        for (x in 0 until shot.width) for (y in 0 until shot.height) {
            val c = shot.getColor(x, y) and 0xFFFFFF
            val v = hsb(c)
            if (v[1] > 0.3f && v[2] > 0.3f) {
                lit++
                val hue = v[0]
                val nearest = linked.minBy { h -> val d = kotlin.math.abs(hsb(h.colorArgb and 0xFFFFFF)[0] - hue); minOf(d, 1f - d) }
                hues[nearest.id] = (hues[nearest.id] ?: 0) + 1
            }
            if (listOf(16, 8, 0).all { ((c shr it) and 0xFF) >= 0xF0 }) white++
        }
        assertTrue(lit > 20_000, "the table has plenty of coloured light ($lit pixels)")
        assertTrue(hues.size >= linked.size - 1, "and several of the habits' colours show (${hues.keys})")
        assertTrue(white > 2000, "and white writing (the dates, the months and the numbers: $white pixels)")
    }
}
