package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.LIFE_MIN_ZOOM
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.lifeGridBlocks
import com.example.a2desktop.ui.lifeGridZoom
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.EncodedImageFormat

/** The Life page's grid zooms with the window: bigger window, bigger squares; smaller, smaller. */
@OptIn(ExperimentalComposeUiApi::class)
class LifeZoomTest {
    // The natural size is 592 x 800 dp as two blocks of 40 rows, or 1208 x 400 dp as four blocks of 20 (44 dp of "Age N" label plus
    // 12 slots of 20 dp per block, 24 dp between blocks).
    @Test fun theNaturalSizeOfEitherLayoutIsZoomOne() {
        assertEquals(1f, lifeGridZoom(592f, 800f), 0.0001f)
        assertEquals(2, lifeGridBlocks(592f, 800f))
        assertEquals(1f, lifeGridZoom(1208f, 400f), 0.0001f)
        assertEquals(4, lifeGridBlocks(1208f, 400f))
    }

    @Test fun aBiggerSpaceZoomsInAndASmallerOneZoomsOut() {
        assertEquals(2f, lifeGridZoom(2416f, 800f), 0.0001f)
        assertEquals(0.5f, lifeGridZoom(604f, 200f), 0.0001f)
        assertEquals(2f, lifeGridZoom(1184f, 1600f), 0.0001f)
        assertEquals(0.5f, lifeGridZoom(296f, 400f), 0.0001f)
    }

    @Test fun whicheverOfWidthAndHeightIsTighterDecidesSoNothingOverflows() {
        assertEquals(0.5f, lifeGridZoom(296f, 5000f), 0.0001f) // narrow and tall: width decides (two blocks)
        assertEquals(0.5f, lifeGridZoom(5000f, 200f), 0.0001f) // wide and short: height decides (four blocks)
    }

    @Test fun aWideShortSpaceUsesFourBlocksAndANarrowTallOneUsesTwo() {
        assertEquals(4, lifeGridBlocks(1276f, 520f)) // a normal window
        assertEquals(4, lifeGridBlocks(5000f, 300f))
        assertEquals(2, lifeGridBlocks(700f, 900f))
        // Whichever layout it picks is the one with the bigger squares.
        assertEquals(lifeGridZoom(1276f, 520f), 1276f / 1208f, 0.0001f)
    }

    @Test fun whenNothingFitsLargeEnoughItScrollsAndKeepsToTheNarrowTwoBlockLayout() {
        assertEquals(2, lifeGridBlocks(700f, 300f)) // four blocks would be 0.58, below the minimum zoom
        assertEquals(2, lifeGridBlocks(400f, 300f))
        assertTrue(lifeGridZoom(700f, 300f) < LIFE_MIN_ZOOM)
    }

    @Test fun itNeverZoomsToAbsurdSizes() {
        assertEquals(4f, lifeGridZoom(100_000f, 100_000f), 0.0001f)
        assertTrue(LIFE_MIN_ZOOM in 0.5f..1f)
    }

    /** (width, height) in px between the first and the last lit grid pixel, below the header, stat tiles and month line. */
    private fun gridExtent(width: Int, height: Int): Pair<Int, Int> {
        val store = DesktopStore().also {
            it.loadSampleData()
            it.enterDateOfBirth(it.today.minusYears(28).minusMonths(4).minusDays(8))
        }
        val link = LinkController(store, LinkStorage(Files.createTempDirectory("life-zoom").toFile()), { _, _ -> LinkResult.Failed("x") }, CoroutineScope(Job()), Dispatchers.Unconfined)
        val scene = ImageComposeScene(width = width, height = height, density = Density(1f)) { A2Theme { A2App(store, link, Page.LIFE) } }
        try {
            scene.render(0)
            val png = scene.render(100_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes
            val image = javax.imageio.ImageIO.read(png.inputStream())
            var firstY = -1
            var lastY = -1
            var firstX = Int.MAX_VALUE
            var lastX = -1
            for (y in 300 until height) { // the grid starts below the 40 dp "click a square" line (which ends near y = 292)
                for (x in 0 until width) {
                    val c = image.getRGB(x, y)
                    if (((c shr 16) and 0xFF) + ((c shr 8) and 0xFF) + (c and 0xFF) > 270) {
                        if (firstY < 0) firstY = y
                        lastY = y
                        if (x < firstX) firstX = x
                        if (x > lastX) lastX = x
                    }
                }
            }
            assertTrue(firstY >= 0, "no grid drawn at ${width}x$height")
            return (lastX - firstX) to (lastY - firstY)
        } finally {
            scene.close()
        }
    }

    @Test fun theDrawnGridGrowsWithTheWindowAndShrinksWithIt() {
        val small = gridExtent(1060, 664)   // the smallest window the app allows
        val normal = gridExtent(1324, 824)  // the default window
        val big = gridExtent(2560, 1366)    // maximised on a 1440p screen
        assertTrue(small.first < normal.first && normal.first < big.first, "widths ${small.first} < ${normal.first} < ${big.first}")
        assertTrue(small.second < normal.second && normal.second < big.second, "heights ${small.second} < ${normal.second} < ${big.second}")
        assertTrue(big.first > normal.first * 1.5, "a window twice the size should draw a clearly bigger grid (${normal.first} -> ${big.first})")
        // And it really fills the space: the grid takes nearly all of the width (or of the height) that is left under the stat tiles.
        assertTrue(big.first > (2560 - 48) * 0.85 || big.second > (1366 - 330) * 0.85, "grid only reaches ${big.first} x ${big.second} px in a 2560 x 1366 window")
        assertTrue(normal.first > (1324 - 48) * 0.85 || normal.second > (824 - 330) * 0.85, "grid only reaches ${normal.first} x ${normal.second} px in a 1324 x 824 window")
    }
}
