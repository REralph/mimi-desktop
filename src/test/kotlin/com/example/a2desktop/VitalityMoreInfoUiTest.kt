package com.example.a2desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DoseOutcome
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.dosePointsOf
import com.example.a2desktop.logic.insightsOf
import com.example.a2desktop.logic.recommendationsOf
import com.example.a2desktop.logic.supplementNote
import com.example.a2desktop.logic.tallyOf
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.DevMode
import com.example.a2desktop.ui.LocalDevMode
import com.example.a2desktop.ui.MoreInfo
import com.example.a2desktop.ui.SupplementLine
import com.example.a2desktop.ui.VitalityView
import com.example.a2desktop.ui.VitaminsCard
import java.io.File
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The points beside the supplement names, the tally and the "More information" section of the Vitality card (2026-11-27): the points show muted beside each name; the tally is always there; "More information" is closed
 * until pressed, then shows each supplement's notes with − / + for its points, what the record shows and what is worth doing.
 */
class VitalityMoreInfoUiTest {
    private val today = LocalDate.of(2026, 11, 26)

    private var before: String? = null

    @BeforeTest fun expandedByDefaultForTheseTests() {
        before = System.getProperty("a2desktop.cards")
        System.setProperty("a2desktop.cards", "expanded")
    }

    @AfterTest fun putTheSwitchBack() {
        if (before == null) System.clearProperty("a2desktop.cards") else System.setProperty("a2desktop.cards", before!!)
    }

    private class Rig(val scene: ImageComposeScene, val dev: DevMode) {
        var time = 0L
        val pointsSet = mutableListOf<Pair<String, Int>>()
        var usual = 0
        fun frames(n: Int = 6): Image {
            var image: Image? = null
            repeat(n) { time += 50_000_000; image = scene.render(time) }
            return image!!
        }
        fun at(id: String): Rect = assertNotNull(dev.groups[id], "number $id is on screen (have ${dev.groups.keys.sorted()})").bounds
        fun click(at: Offset) {
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            time += 16_000_000
        }
        fun shot(name: String) {
            val data = frames(2).encodeToData(EncodedImageFormat.PNG) ?: return
            File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(data.bytes)
        }
    }

    private fun taken(vararg names: String) = names.map { DoseOutcome(it, DoseState.TAKEN) }
    private fun missed(vararg names: String) = names.map { DoseOutcome(it, DoseState.NOT_TAKEN) }

    /** Fourteen days: the last week misses the zinc, so there is something to say. */
    private fun days(): List<DayVitality> = (13 downTo 0).map { back ->
        val outcomes = if (back < 7) taken("Creatine") + missed("Zinc") else taken("Creatine", "Zinc")
        dayVitality(today.minusDays(back.toLong()), today, outcomes, emptyList(), false, dosePoints = outcomes.associate { it.name to dosePointsOf(it.name, emptyMap()) })
    }

    private fun cardRig(height: Int = 2400, days: List<DayVitality> = days(), startOpen: Boolean = false): Rig {
        val dev = DevMode().also { it.enabled = true }
        lateinit var rig: Rig
        val scene = ImageComposeScene(width = 450, height = height, density = Density(1f)) {
            A2Theme {
                CompositionLocalProvider(LocalDevMode provides dev) {
                    var open by remember { mutableStateOf(startOpen) }
                    val more = MoreInfo(
                        supplements = days.flatMap { it.taken + it.missed }.distinct().map { SupplementLine(it, dosePointsOf(it, emptyMap()), supplementNote(it)) },
                        insights = insightsOf(days, gymKnown = true),
                        suggestions = recommendationsOf(days),
                    )
                    Box(Modifier.padding(20.dp).width(410.dp)) {
                        VitalityView(
                            days, today, today, onPick = {}, onSettings = {}, animate = false,
                            tally = tallyOf(days), more = more, moreOpen = open, onToggleMore = { open = !open },
                            onPoints = { name, v -> rig.pointsSet += name to v }, onUsualPoints = { rig.usual++ },
                        )
                    }
                }
            }
        }
        rig = Rig(scene, dev)
        return rig.also { it.frames() }
    }

    @Test fun theScoreTilesAreAlwaysOnTheCardAndMoreInformationStartsClosed() {
        val r = cardRig()
        try {
            assertNotNull(r.dev.groups["1.15.31"], "the score tiles are there")
            assertNotNull(r.dev.groups["1.15.16"], "the More information bar is there")
            assertNull(r.dev.groups["1.15.16.1"], "but nothing under it until it is opened")
            r.shot("vitality_tally_closed")
        } finally {
            r.scene.close()
        }
    }

    @Test fun pressingMoreInformationOpensTheNotesAndPressingItAgainClosesThem() {
        val r = cardRig()
        try {
            r.click(r.at("1.15.16").center)
            r.frames(4)
            assertNotNull(r.dev.groups["1.15.16.1"], "the first supplement's notes are there when opened")
            assertNotNull(r.dev.groups["1.15.16.99"], "with the 'Use the usual' button")
            r.shot("vitality_more_open")
            r.click(r.at("1.15.16").center)
            r.frames(4)
            assertNull(r.dev.groups["1.15.16.1"], "closed again")
        } finally {
            r.scene.close()
        }
    }

    @Test fun thePlusAndMinusBesideASupplementChangeItsPointsAndUseTheUsualPutsThemBack() {
        val r = cardRig(startOpen = true)
        try {
            r.click(r.at("1.15.16.1.2").center) // + on the first supplement (Creatine, usual 3)
            r.click(r.at("1.15.16.1.1").center) // − on it
            assertEquals(2, r.pointsSet.size, "each press reports once")
            val first = r.pointsSet[0]
            val second = r.pointsSet[1]
            assertEquals(first.first, second.first)
            assertEquals(dosePointsOf(first.first, emptyMap()) + 1, first.second, "+ asks for one more")
            assertEquals(dosePointsOf(first.first, emptyMap()) - 1, second.second, "− asks for one fewer")
            r.click(r.at("1.15.16.99").center)
            assertEquals(1, r.usual)
        } finally {
            r.scene.close()
        }
    }

    @Test fun theOpenSectionSaysWhatTheRecordShowsAndWhatIsWorthDoingFromTheDays() {
        val say = insightsOf(days(), gymKnown = true)
        assertTrue(say.any { it.startsWith("Zinc was missed on") }, say.toString())
        assertTrue(recommendationsOf(days()).isNotEmpty())
    }

    // ---- the points beside the names on the Supplements card ----

    @Test fun eachNameOnTheSupplementsCardHasItsPointsBesideItInTheFullList() {
        val vitamins = VitaminStore(null).also { it.ensureStarted(today.minusDays(5)) }
        val dev = DevMode().also { it.enabled = true }
        val scene = ImageComposeScene(width = 450, height = 800, density = Density(1f)) {
            A2Theme { CompositionLocalProvider(LocalDevMode provides dev) { Box(Modifier.padding(10.dp)) { VitaminsCard(vitamins, today, today, emptySet(), CustomSupplementStore(), points = mapOf("Creatine" to 9)) } } }
        }
        try {
            repeat(6) { scene.render(it * 50_000_000L) }
            val ids = dev.groups.keys.filter { it.startsWith("1.8.14.") }
            assertTrue(ids.size >= 3, "a points tag beside the supplements on today's plan: $ids")
            assertNotNull(dev.groups["1.8.14.4"], "creatine (tick number 4) has its points")
        } finally {
            scene.close()
        }
    }
}
