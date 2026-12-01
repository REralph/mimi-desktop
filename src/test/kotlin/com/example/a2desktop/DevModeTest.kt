package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.logic.ClipboardAccess
import com.example.a2desktop.logic.ClipboardRead
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.DevGroup
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.Page
import com.example.a2desktop.ui.devClipboardText
import com.example.a2desktop.ui.devListLine
import com.example.a2desktop.ui.placeBadges
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Image

/**
 * Developer mode: numbered labels on every group of information. What matters most is that turning it on
 * changes nothing underneath — the labels are a separate layer — so that is checked pixel by pixel.
 */
@OptIn(ExperimentalComposeUiApi::class)
class DevModeTest {
    private class FakeClipboard : ClipboardAccess {
        val writes = mutableListOf<String>()
        override fun read() = ClipboardRead.Empty
        override fun write(text: String): Boolean {
            writes += text
            return true
        }
    }

    private class NoPhone : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("no phone in tests")
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode, val clipboard: FakeClipboard) {
        var time = 0L

        /** A few frames, so the position reports, the labels and the effects behind them have all settled. */
        fun settle(): Image {
            var image: Image? = null
            repeat(6) {
                time += 50_000_000
                image = scene.render(time)
            }
            return image!!
        }

        /** Moves the pointer to [at] (no click). */
        fun hover(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
        }

        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            time += 16_000_000
        }
    }

    private fun rig(page: Page, devOn: Boolean, height: Int = 860): Rig {
        val store = DesktopStore().also {
            it.loadSampleData()
            it.enterDateOfBirth(it.today.minusYears(28).minusMonths(4).minusDays(8))
        }
        val dir = Files.createTempDirectory("a2-dev").toFile()
        val link = LinkController(store, LinkStorage(dir), NoPhone(), CoroutineScope(Job()), Dispatchers.Unconfined)
        val dev = DevMode().also { it.enabled = devOn }
        val clipboard = FakeClipboard()
        val scene = ImageComposeScene(width = 1360, height = height, density = Density(1f)) {
            A2Theme { A2App(store, link, page, clipboard, dev = dev) }
        }
        return Rig(scene, dev, clipboard)
    }

    // ---- the numbers ----

    @Test fun aLabelCopiesJustItsNumberNoLettersNoName() {
        assertEquals("1.5", devClipboardText("1.5"))
        assertEquals("1.4.9.1", devClipboardText("1.4.9.1"))
        assertEquals("4.2", devClipboardText("4.2"))
        listOf("0.1", "1.5.2", "6.2", "1.14.12.11").forEach { id -> assertTrue(devClipboardText(id).all { it.isDigit() || it == '.' }, "$id copies letters") }
    }

    @Test fun copyAllLinesStartWithTheNumberThenThePageAndTheName() {
        assertEquals("1.5 — Calendar › Selected day card", devListLine("1.5", "Selected day card"))
        assertEquals("1.5.2 — Calendar › Morning (AM) line", devListLine("1.5.2", "Morning (AM) line"))
        assertEquals("4.2 — Skin care › Your products", devListLine("4.2", "Your products"))
        assertEquals("0.1 — App › Navigation bar", devListLine("0.1", "Navigation bar"))
        assertEquals("6.2 — Phone link › Connection card", devListLine("6.2", "Connection card"))
    }

    @Test fun everyNumberInTheSourceIsUniqueAndKeepsOneName() {
        val root = File("src/main/kotlin/com/example/a2desktop/ui")
        val pattern = Regex("""devRef\("(\d+(?:\.\d+)+)",\s*"([^"]+)"[^)]*\)""")
        val seen = mutableMapOf<String, Pair<String, String>>() // id -> (name, file)
        var count = 0
        root.listFiles { f -> f.extension == "kt" }!!.forEach { file ->
            pattern.findAll(file.readText()).forEach { m ->
                count++
                val (id, name) = m.destructured
                val earlier = seen[id]
                if (earlier != null) {
                    assertEquals(earlier.first, name, "$id is used for two different names")
                    assertEquals(earlier.second, file.name, "$id is used in two different files")
                } else {
                    seen[id] = name to file.name
                }
            }
        }
        assertTrue(count >= 40, "expected the groups to be marked, found $count")
        // Every number starts with its page's digit, in the order of the pages in the top bar.
        val pageDigits = setOf("0", "1", "2", "3", "4", "5", "6", "7", "8")
        seen.keys.forEach { assertTrue(it.substringBefore('.') in pageDigits, "$it is not on a known page") }
    }

    // ---- where the labels go ----

    private val area = Rect(Offset.Zero, Size(1000f, 800f))

    private fun group(id: String, left: Float, top: Float, width: Float = 200f, height: Float = 100f) =
        DevGroup(id, "Group $id", Rect(Offset(left, top), Size(width, height)))

    @Test fun aLabelSitsJustAboveItsGroupAndNotOnIt() {
        val placed = placeBadges(listOf(group("1.5", 300f, 200f)), area, 16f, { 120f }).single()
        assertTrue(placed.y + placed.height <= 200f, "ends at or above the group's top edge")
        assertEquals(306f, placed.x, "just inside the group's left edge")
    }

    @Test fun labelsThatWouldLandOnEachOtherAreMovedApartAndStayInsideTheWindow() {
        val groups = listOf(group("1.5", 100f, 200f), group("1.5.1", 100f, 200f), group("1.5.2", 100f, 200f), group("2.1", 900f, 2f))
        val placed = placeBadges(groups, area, 16f, { 150f })
        for (i in placed.indices) for (j in i + 1 until placed.size) {
            val a = Rect(Offset(placed[i].x, placed[i].y), Size(placed[i].width, placed[i].height))
            val b = Rect(Offset(placed[j].x, placed[j].y), Size(placed[j].width, placed[j].height))
            assertFalse(a.overlaps(b), "${placed[i].id} overlaps ${placed[j].id}")
        }
        placed.forEach {
            assertTrue(it.x >= 0f && it.x + it.width <= 1000f, "${it.id} is inside the window sideways")
            assertTrue(it.y >= 0f && it.y + it.height <= 800f, "${it.id} is inside the window vertically")
        }
    }

    @Test fun aSectionsLabelIsJustItsNumberAndHugsTheTopLeftOfTheSectionFromOutside() {
        val block = group("1.4", 100f, 200f, width = 400f, height = 300f)
        val label = placeBadges(listOf(block), area, 16f, { 40f }).single()
        assertEquals("1.4", label.text, "just its number, not its name")
        assertEquals(106f, label.x, "just inside the section's left edge")
        assertEquals(200f - 1f, label.y + label.height, "and just above its top edge, in the gap")
    }

    @Test fun onlyWholeSectionsAndPopUpWindowsAreSectionsSoOnlyTheyGetALabel() {
        fun g(id: String, window: Boolean = false) = DevGroup(id, "x", Rect(Offset.Zero, Size(10f, 10f)), window)
        listOf("0.1", "0.2", "0.9", "1.1", "1.4", "1.5", "1.14", "5.5", "8.1").forEach { assertTrue(g(it).isSection, "$it is a whole section") }
        listOf("1.1.1", "1.2.1", "1.4.2", "1.4.9", "1.4.9.1", "1.5.5", "1.5.7.1", "1.8.1.3", "1.14.12.4", "6.2.3", "7.1.1").forEach { assertFalse(g(it).isSection, "$it is a part inside a section") }
        assertTrue(g("1.5.10", window = true).isSection, "a pop-up window is a section of its own")
    }

    @Test fun everyPopUpWindowInTheSourceIsMarkedAsOneSoItGetsItsOwnLabel() {
        val pattern = Regex("""devRef\("([\d.]+)",\s*"([^"]*window[^"]*)"([^)]*)\)""", RegexOption.IGNORE_CASE)
        var count = 0
        File("src/main/kotlin/com/example/a2desktop/ui").listFiles { f -> f.extension == "kt" }!!.forEach { file ->
            pattern.findAll(file.readText()).forEach { m ->
                count++
                assertTrue("window = true" in m.groupValues[3], "${m.groupValues[1]} \"${m.groupValues[2]}\" is a window but isn't marked window = true")
            }
        }
        assertTrue(count >= 4, "expected the skin-care and supplement windows, found $count")
    }

    @Test fun aLabelDoesNotLandOnANeighbouringGroupWhenThereIsAnotherSpot() {
        // 1.3 sits right under 1.2 with a 3-pixel gap: "just above 1.3" would be on top of 1.2's content.
        val above = group("1.2", 100f, 100f, width = 600f, height = 40f)
        val below = group("1.3", 100f, 143f, width = 600f, height = 300f)
        val placed = placeBadges(listOf(above, below), area, 16f, { 120f }).associateBy { it.id }
        val r = placed.getValue("1.3")
        val rect = Rect(Offset(r.x, r.y), Size(r.width, r.height))
        assertFalse(rect.overlaps(above.bounds), "1.3's label is on top of the neighbouring group 1.2")
    }

    @Test fun numbersAreOrderedAsNumbersNotAsText() {
        val placed = placeBadges(listOf(group("1.10", 0f, 100f), group("1.2", 400f, 100f), group("1.5.1", 700f, 100f), group("1.5", 200f, 100f)), area, 16f, { 50f })
        assertEquals(listOf("1.2", "1.5", "1.5.1", "1.10"), placed.map { it.id })
    }

    // ---- on the real screens ----

    private val expected = mapOf(
        Page.CALENDAR to setOf("0.1", "0.2", "1.1", "1.1.1", "1.2", "1.4", "1.4.3", "1.4.7", "1.5", "1.6", "1.8", "1.8.1", "1.15", "1.15.1", "1.15.31"),
        Page.GYM to setOf("0.1", "0.2", "2.1", "2.2", "2.3", "2.4"),
        Page.DREAMS to setOf("0.1", "0.2", "3.1", "3.2", "3.3", "3.4", "3.5", "3.6"),
        Page.SKIN_CARE to setOf("0.1", "0.2", "4.1", "4.2", "4.3", "4.4", "4.5", "4.6"),
        Page.LIFE to setOf("0.1", "0.2", "5.1", "5.3", "5.4", "5.5"),
        Page.PHONE to setOf("0.1", "0.2", "6.1", "6.2", "6.3"),
        Page.JOBS to setOf("0.1", "0.2", "7.1", "7.1.1", "7.2", "7.8"),
    )

    @Test fun everyPageLabelsItsGroupsWhenDeveloperModeIsOn() {
        expected.forEach { (page, ids) ->
            val r = rig(page, devOn = true, height = 3000) // tall, so nothing is scrolled out of view
            try {
                r.settle()
                val missing = ids - r.dev.groups.keys
                assertTrue(missing.isEmpty(), "${page.name}: no label for $missing (have ${r.dev.groups.keys.sorted()})")
                // Every group reports itself, but only the sections are labelled on screen; the parts inside them (buttons, ticks, rows) are not.
                ids.forEach { id ->
                    if (r.dev.groups.getValue(id).isSection) assertNotNull(r.dev.badgeBounds[id], "${page.name}: section $id has no drawn label")
                    else assertNull(r.dev.badgeBounds[id], "${page.name}: $id is a part inside a section and must not be labelled")
                }
                assertEquals(r.dev.groups.values.filter { it.isSection }.map { it.id }.toSet(), r.dev.badgeBounds.keys, "${page.name}: labels are exactly the sections")
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun theStatusBarAndTheCalendarsLegendAreGone() {
        // 0.3 (the bar along the bottom) and 1.3 (the key under the month grid) were removed; their numbers are not reused.
        Page.entries.forEach { page ->
            val r = rig(page, devOn = true, height = 3000)
            try {
                r.settle()
                assertTrue("0.3" !in r.dev.groups.keys, "${page.name}: the status bar is back")
                assertTrue("1.3" !in r.dev.groups.keys, "${page.name}: the legend is back")
            } finally {
                r.scene.close()
            }
        }
    }

    @Test fun theCalendarHasThreeColumnsJournalSupplementsAndSkinCareOnTheLeftTheGridInTheMiddleUpcomingVitalityAndHabitsOnTheRight() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000)
        try {
            r.settle()
            val bounds = { id: String -> r.dev.groups.getValue(id).bounds }
            // Left to right: the Journal, Supplements and Skin care cards, the month grid, the Upcoming, Vitality and Habits cards.
            assertTrue(listOf("1.4", "1.8", "1.5").all { bounds(it).right <= bounds("1.2").left }, "Journal, Supplements and Skin care are left of the month grid")
            assertTrue(listOf("1.16", "1.15", "1.6").all { bounds("1.2").right <= bounds(it).left }, "the month grid is left of the Upcoming, Vitality and Habits cards")
            // Top to bottom inside each side column.
            assertTrue(bounds("1.4").top < bounds("1.8").top, "Journal above Supplements (moved to the top of the left column on 2026-11-26)")
            assertTrue(bounds("1.8").top < bounds("1.5").top, "Supplements above Skin care (swapped round on 2026-11-21)")
            assertTrue(bounds("1.16").top < bounds("1.15").top, "Upcoming above Vitality (at the very top of the right column, 2026-11-26)")
            assertTrue(bounds("1.15").top < bounds("1.6").top, "Vitality above Habits")
            val bar = bounds("0.1")
            assertTrue(bounds("1.4").top > bar.bottom && bounds("1.16").top > bar.bottom, "both side columns start under the top bar")
            assertTrue(bar.top < 1f && bar.left < 1f && bar.width >= 1359f, "the navigation bar runs across the very top (${bar})")
            assertEquals(46f, bar.height, 0.5f, "and it is slim: 46 dp, down from 64 on 2026-11-26")
            assertTrue("1.7" !in r.dev.groups.keys, "the old Upcoming card number is not reused (the card is 1.16 now)")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theUpcomingCardIsTheListAndTheHourglassOnTheirOwnAndNothingElse() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000)
        try {
            r.settle()
            val card = r.dev.groups.getValue("1.16").bounds
            val list = r.dev.groups.getValue("1.4.7").bounds
            val hourglass = r.dev.groups.getValue("1.4.13").bounds
            // The numbers inside it did not change when the list moved out of the Journal card.
            assertTrue(list.top >= card.top && list.bottom <= card.bottom && card.bottom - list.bottom < 30f, "the list fills the card (${card.bottom - list.bottom} dp of padding under it)")
            assertTrue(hourglass.top >= card.top && hourglass.right <= card.right && hourglass.top < card.top + 40f, "the hourglass is in the card's top-right corner")
            assertTrue("1.4.7.1" in r.dev.groups, "and the list has its rows")
            val journal = r.dev.groups.getValue("1.4").bounds
            assertTrue(list.right <= journal.left || list.left >= journal.right, "the list is not in the Journal card any more")
            assertTrue(hourglass.right <= journal.left || hourglass.left >= journal.right, "nor is the hourglass")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theJournalCardIsAddTaskAndTheDateAndTheHabitEmojisAndNothingUnderThemAndTheRecurringEmojiAreAtTheBottomOfTheToDoCard() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000)
        try {
            r.settle()
            // 1.4.1 (streak line), 1.4.4 (the old Events list) and, since 2026-11-21, 1.4.6 (the day's events and tasks table, with its rows 1.4.6.n) were removed; their numbers are not reused.
            // The card is called Journal now; the Upcoming list (the old card 1.7) is the part 1.4.7, the recurring emoji row 1.4.9 and the date 1.4.2.
            assertTrue(listOf("1.4.1", "1.4.4", "1.4.6", "1.4.6.1").none { it in r.dev.groups.keys }, "a removed part of the Journal card is back")
            // The habits are one row of emoji-only buttons, 34 dp square: named chips (names, or the old caption) would be wider and wrap.
            val buttons = r.dev.groups.getValue("1.4.3").bounds
            // 34 dp for the emoji button and a small points tag under it ("+10", a red "−15" for a bad habit): one row, not two.
            assertTrue(buttons.height in 40f..58f, "the habits are one row of emoji buttons with their points under them (${buttons.height} dp)")
            val card = r.dev.groups.getValue("1.4").bounds
            val recurring = r.dev.groups.getValue("1.4.9").bounds
            val todo = r.dev.groups.getValue("1.16").bounds
            assertEquals(34f, recurring.height, 3f, "the recurring things are one row of emoji buttons too")
            // Top to bottom: the "Journal" header, Add task and the date, the habits — and that is all (the Upcoming list is its own card, 1.16, since 2026-11-26; the Recurring row went to the bottom of that card on 2026-12-01).
            assertTrue(buttons.top > card.top + 60f && buttons.top < card.top + 150f, "the habits are under the header and the Add task row (${buttons.top - card.top} dp down)")
            assertTrue(buttons.bottom <= card.bottom && card.bottom - buttons.bottom < 40f, "nothing under the habits but the card's own padding (${card.bottom - buttons.bottom} dp)")
            assertTrue(recurring.left >= todo.left && recurring.right <= todo.right && recurring.bottom <= todo.bottom && todo.bottom - recurring.bottom < 40f, "the Recurring row is the last thing in the To do card (${todo.bottom - recurring.bottom} dp from its bottom)")
            assertTrue("1.4.2" in r.dev.groups, "the selected day's date at the top right (the Add task button, 1.4.5, is only there with the phone's data)")
            assertTrue("1.4.7" in r.dev.groups && r.dev.groups.getValue("1.4.7").bounds.let { it.right <= card.left || it.left >= card.right }, "the Upcoming list is not in this card")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theDailyCheckInAndTheOldCheckInCardAreGoneAndTheGridFillsTheColumn() {
        val r = rig(Page.CALENDAR, devOn = true)
        try {
            r.settle()
            // PC1.13 (the Daily Check-in, with its parts) and PC1.12 (the Check-in card before it) were removed; their numbers are not reused.
            assertTrue(r.dev.groups.keys.none { it == "1.12" || it.startsWith("1.12.") || it == "1.13" || it.startsWith("1.13.") }, "a Check-in is back: ${r.dev.groups.keys.sorted()}")
            val grid = r.dev.groups.getValue("1.2").bounds
            assertEquals(836f, grid.bottom, 1f, "nothing sits under the month grid, so it runs to the page's bottom margin")
        } finally {
            r.scene.close()
        }
    }

    @Test fun withDeveloperModeOffNothingIsReportedOrDrawn() {
        val r = rig(Page.CALENDAR, devOn = false)
        try {
            r.settle()
            assertTrue(r.dev.groups.isEmpty())
            assertTrue(r.dev.badgeBounds.isEmpty())
        } finally {
            r.scene.close()
        }
    }

    private fun pixels(image: Image): Bitmap = Bitmap.makeFromImage(image)

    @Test fun turningItOnChangesNothingUnderneathExceptTheLabelsAndTheSwitchItself() {
        for (page in listOf(Page.CALENDAR, Page.SKIN_CARE, Page.GYM, Page.DREAMS)) {
            val off = rig(page, devOn = false)
            val on = rig(page, devOn = true)
            try {
                val before = pixels(off.settle())
                val after = pixels(on.settle())
                assertEquals(before.width, after.width)
                // The only places allowed to differ: the drawn labels, and the Reference mode button's own spot in the top bar (its white neon line spills below it).
                val allowed = on.dev.badgeBounds.values.map { it.inflate(3f) } + listOf(on.dev.groups.getValue("0.2").bounds.inflate(16f)) // 16: the white neon line under the Reference mode button spills a little below it
                var outside = 0
                var firstBad: String? = null
                for (y in 0 until before.height) for (x in 0 until before.width) {
                    if (before.getColor(x, y) != after.getColor(x, y) && allowed.none { it.contains(Offset(x.toFloat(), y.toFloat())) }) {
                        outside++
                        if (firstBad == null) firstBad = "($x,$y)"
                    }
                }
                assertEquals(0, outside, "${page.name}: $outside pixels changed outside the labels, first at $firstBad")
            } finally {
                off.scene.close()
                on.scene.close()
            }
        }
    }

    @Test fun clickingALabelCopiesItsReference() {
        // A taller window: the Vitality card above the Habits card has grown (its tally, trend, coach line, More information and, since 2026-11-30, the mood trail and ladder and the lists of where the points go), so Habits starts lower down the page than it did.
        val r = rig(Page.CALENDAR, devOn = true, height = 3000)
        try {
            r.settle()
            val badge = r.dev.badgeBounds.getValue("1.6") // the Habits card, now first in the right-hand column (the Skin care card is below the fold)
            r.click(badge.center)
            assertEquals(listOf("1.6"), r.clipboard.writes, "one click copies just the number")
            val another = r.dev.badgeBounds.getValue("1.2")
            r.click(another.center)
            assertEquals("1.2", r.clipboard.writes.last())
        } finally {
            r.scene.close()
        }
    }

    /** The strongest red anywhere inside [area] (the amber of a label's text and border is bright red; the page behind is dark). */
    private fun brightestRed(bitmap: Bitmap, area: Rect): Int {
        var best = 0
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            best = maxOf(best, (bitmap.getColor(x, y) shr 16) and 0xFF)
        }
        return best
    }

    /** How many pixels inside [area] are more green than red (a label's amber is the other way round; the copied label's green is not). */
    private fun greenishPixels(bitmap: Bitmap, area: Rect): Int {
        var n = 0
        for (y in area.top.toInt() until area.bottom.toInt()) for (x in area.left.toInt() until area.right.toInt()) {
            val c = bitmap.getColor(x, y)
            if (((c shr 8) and 0xFF) > ((c shr 16) and 0xFF) + 20) n++
        }
        return n
    }

    @Test fun everyLabelIsOnlyAShortNumberSoNoneIsWideEnoughToHoldAName() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000)
        try {
            r.settle()
            assertTrue(r.dev.badgeBounds.size >= 7, "expected the Calendar's labels, got ${r.dev.badgeBounds.keys}")
            r.dev.badgeBounds.forEach { (id, bounds) ->
                // 10 sp monospace is about 6 px a character plus 12 px of padding: "1.4.9.1" is about 54 px; "PC1.4.9.1 Recurring (...)" would be over 120.
                assertTrue(bounds.width <= 12f + 6.5f * id.length, "label $id is ${bounds.width} px wide: more than its number")
            }
            assertTrue(r.dev.badgeBounds.getValue("1.6").width < 40f, "a whole card's label is just its short number, not its name (${r.dev.badgeBounds.getValue("1.6").width} px)")
        } finally {
            r.scene.close()
        }
    }

    @Test fun theCalendarShowsOneLabelPerSectionNotOnePerButtonOrTick() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000)
        try {
            r.settle()
            val labelled = r.dev.badgeBounds.keys
            // A handful of labels: the top bar and its buttons, the header, the month grid and the Journal, Upcoming, Habits, Supplements and Skin care cards (and the 👾 card when it is open).
            assertTrue(labelled.size <= 14, "too many labels (${labelled.size}): ${labelled.sorted()}")
            assertTrue(labelled.containsAll(listOf("0.1", "1.1", "1.2", "1.4", "1.5", "1.6", "1.8", "1.15")), "a section has no label: ${labelled.sorted()}")
            // The parts inside those sections still report themselves (the tests use their bounds) but are not labelled.
            listOf("1.1.1", "1.2.1", "1.4.2", "1.4.3", "1.4.7", "1.4.9", "1.4.9.1", "1.5.5", "1.8.1", "1.8.1.4").forEach { id ->
                assertTrue(id in r.dev.groups.keys, "$id should still report its place")
                assertTrue(id !in labelled, "$id is labelled but it is a part of a section")
            }
            assertTrue(labelled.none { it.count { c -> c == '.' } >= 2 }, "labels with parts' numbers: ${labelled.filter { it.count { c -> c == '.' } >= 2 }}")
        } finally {
            r.scene.close()
        }
    }

    @Test fun aLabelIsHalfSeeThroughAtRestFullyBrightWhenPointedAtAndGreenOnceCopiedWithoutEverGrowing() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000) // tall: the Vitality card above the Habits card is long now
        try {
            val rest = pixels(r.settle())
            val badge = r.dev.badgeBounds.getValue("1.6")
            val restBest = brightestRed(rest, badge)
            assertEquals(0, greenishPixels(rest, badge), "an uncopied label is amber, not green")

            r.hover(badge.center)
            val hot = pixels(r.settle())
            val hotBest = brightestRed(hot, badge)
            assertTrue(hotBest >= 230, "pointed at, the label is fully bright (brightest red $hotBest)")
            assertTrue(restBest in (hotBest * 0.40f).toInt()..(hotBest * 0.70f).toInt(), "at rest it is about half as bright: $restBest against $hotBest")

            r.click(badge.center)
            val copied = pixels(r.settle())
            assertTrue(greenishPixels(copied, badge) > 20, "once copied the label turns green")
            assertEquals(badge, r.dev.badgeBounds.getValue("1.6"), "and it is the same size: no 'Copied' text")

            // Hovered or copied, nothing grows out to the left of it (it used to widen to say its name).
            val strip = Rect(badge.left - 80f, badge.top, badge.left - 1f, badge.bottom)
            for (y in strip.top.toInt() until strip.bottom.toInt()) for (x in strip.left.toInt() until strip.right.toInt()) {
                assertEquals(rest.getColor(x, y), hot.getColor(x, y), "pixel ($x,$y) left of the label changed when it was pointed at")
                assertEquals(rest.getColor(x, y), copied.getColor(x, y), "pixel ($x,$y) left of the label changed when it was copied")
            }
        } finally {
            r.scene.close()
        }
    }

    @Test fun theSwitchAboveThePhoneTurnsItOnAndOffAndCopyAllListsEveryLabelInOrder() {
        val r = rig(Page.CALENDAR, devOn = true, height = 3000) // tall enough that the cards under the Habits card are all on screen
        try {
            r.settle()
            val toggle = r.dev.groups.getValue("0.2").bounds
            // "Copy all" is the button beside the switch (to its right) while developer mode is on.
            r.click(Offset(toggle.right - 36f, toggle.center.y))
            val list = r.clipboard.writes.last().lines()
            assertTrue(list.first().startsWith("0.1 — App › Navigation bar"), list.first())
            assertTrue("1.5 — Calendar › Skin care card" in list)
            assertTrue("1.6 — Calendar › Habits card" in list)
            assertTrue(list.none { it.substringBefore(" ").count { c -> c == '.' } >= 2 }, "Copy all lists the sections, not the parts inside them: $list")
            val numbers = list.map { it.substringBefore(" ").split('.').map(String::toInt) }
            assertEquals(numbers.sortedWith { a, b -> compareLists(a, b) }, numbers, "listed in number order")

            // The switch itself: off, then on again.
            r.click(Offset(toggle.left + 26f, toggle.top + 12f)) // the switch, at the left of the group
            r.settle()
            assertFalse(r.dev.enabled, "the switch turns it off")
            assertTrue(r.dev.groups.isEmpty())
            r.click(Offset(toggle.left + 26f, toggle.top + 12f))
            r.settle()
            assertTrue(r.dev.enabled, "and on again")
            assertTrue(r.dev.groups.isNotEmpty())
        } finally {
            r.scene.close()
        }
    }

    private fun compareLists(a: List<Int>, b: List<Int>): Int {
        for (i in 0 until minOf(a.size, b.size)) if (a[i] != b[i]) return a[i].compareTo(b[i])
        return a.size.compareTo(b.size)
    }
}
