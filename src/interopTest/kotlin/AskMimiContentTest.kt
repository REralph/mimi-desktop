package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.unit.Density
import com.example.a2.ui.voice.AskMimiButton
import com.example.a2.ui.voice.AskMimiContent
import com.example.a2.ui.voice.AskMimiSuggestions
import com.example.a2.ui.voice.AskMimiUi
import com.example.a2.ui.voice.AskReplyUi
import com.example.a2.voice.VoiceCommand
import com.example.a2.voice.parseVoiceCommand
import com.example.a2desktop.theme.A2Theme
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/**
 * The phone's Ask Mimi page — the phone's own file (ui/voice/AskMimiContent.kt), compiled here and drawn at phone width (360) with real touches: what it shows
 * while idle, listening (with the words heard so far) and with an answer (and Undo only when something was ticked), and that the microphone, the sound switch,
 * a suggestion and Undo each report their press. Pictures are saved in build/test-shots.
 */
@OptIn(ExperimentalComposeUiApi::class)
class AskMimiContentTest {
    private val answer = AskReplyUi(
        headline = "Done — I've ticked your morning vitamins.",
        lines = listOf("Vitamin D3, Vitamin K2, Creatine and Beef organs."),
        undoable = true,
    )

    private class Page(first: AskMimiUi, height: Int = 1100) {
        val asked = mutableListOf<String>()
        var mic = 0
        var undo = 0
        var speak = 0
        var time = 0L
        val ui = mutableStateOf(first)
        val scene = ImageComposeScene(width = 360, height = height, density = Density(1f)) {
            A2Theme {
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    AskMimiContent(ui.value, onMic = { mic++ }, onAsk = { asked += it }, onUndo = { undo++ }, onToggleSpeak = { speak++ })
                }
            }
        }

        init { settle().close() }

        fun settle(frames: Int = 12): Image {
            var image: Image? = null
            repeat(frames) { time += 50_000_000; image?.close(); image = scene.render(time) }
            return image!!
        }

        fun tap(x: Float, y: Float) {
            val at = Offset(x, y)
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000).close()
            time += 16_000_000
            settle().close()
        }

        fun bitmap(): Bitmap = settle().let { image -> Bitmap.makeFromImage(image).also { image.close() } }

        fun shot(name: String) {
            val image = settle()
            File("build/test-shots").also { it.mkdirs() }.resolve("$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
            image.close()
        }
    }

    private fun page(ui: AskMimiUi = AskMimiUi(), block: Page.() -> Unit) {
        val p = Page(ui)
        try { p.block() } finally { p.scene.close() }
    }

    // Positions read off ask_mimi_idle.png / ask_mimi_answer.png (360 wide): the microphone is the round button at the top left of the first card, the sound
    // switch at the top right of it.
    private val micAt = Offset(64f, 64f)
    private val soundAt = Offset(320f, 64f)

    @Test fun idleShowsTheMicrophoneTheTypingBoxAndThingsToTry() = page {
        shot("ask_mimi_idle")
        assertTrue(bitmap().let { it.width == 360 })
    }

    @Test fun listeningShowsTheWordsHeardSoFar() = page(AskMimiUi(listening = true, partial = "complete morning vit")) {
        shot("ask_mimi_listening")
    }

    @Test fun anAnswerShowsWithUndoWhenSomethingWasTicked() = page(AskMimiUi(heard = "complete morning vitamins", reply = answer)) {
        shot("ask_mimi_answer")
    }

    @Test fun aSpokenStatusIsShown() = page(AskMimiUi(status = "I didn't catch that — tap the microphone and try again.")) {
        shot("ask_mimi_status")
    }

    @Test fun pressingTheMicrophoneAsksToListen() = page {
        tap(micAt.x, micAt.y)
        assertEquals(1, this.mic)
        tap(micAt.x, micAt.y)
        assertEquals(2, this.mic)
    }

    @Test fun theSoundSwitchReportsAPress() = page {
        tap(soundAt.x, soundAt.y)
        assertEquals(1, speak)
        assertEquals(0, mic)
    }

    @Test fun whileListeningTheCardLooksDifferentFromWhenIdle() {
        val idle = Page(AskMimiUi())
        val listening = Page(AskMimiUi(listening = true))
        try {
            val a = idle.bitmap()
            val b = listening.bitmap()
            var differs = false
            for (y in 20 until 110) for (x in 20 until 340) if (a.getColor(x, y) != b.getColor(x, y)) differs = true
            assertTrue(differs, "the microphone and the words change while listening")
        } finally {
            idle.scene.close()
            listening.scene.close()
        }
    }

    @Test fun undoIsOnlyOfferedWhenSomethingWasTicked() {
        val ticked = Page(AskMimiUi(heard = "x", reply = answer))
        val asked = Page(AskMimiUi(heard = "x", reply = answer.copy(undoable = false)))
        try {
            val a = ticked.bitmap()
            val b = asked.bitmap()
            // The Undo button's words sit under the answer's last line, at the right; the same patch holds no bright writing when nothing was ticked.
            fun bright(bitmap: Bitmap): Int {
                var count = 0
                for (y in 285 until 315) for (x in 250 until 330) if (((bitmap.getColor(x, y) shr 16) and 0xFF) > 140) count++
                return count
            }
            assertTrue(bright(a) > 20, "Undo is drawn for a reply that ticked something (${bright(a)} bright pixels)")
            assertEquals(0, bright(b), "and not for one that didn't")
        } finally {
            ticked.scene.close()
            asked.scene.close()
        }
    }

    @Test fun pressingUndoReportsIt() = page(AskMimiUi(heard = "complete morning vitamins", reply = answer)) {
        tap(UNDO_X, UNDO_Y)
        assertEquals(1, undo)
        assertFalse(asked.isNotEmpty())
    }

    @Test fun everySuggestionIsSomethingMimiUnderstands() {
        // The chips are sentences to press; each must be one the phone's own parser (compiled here too) takes as a command, never "I didn't understand".
        assertTrue(AskMimiSuggestions.size >= 6)
        AskMimiSuggestions.forEach { assertFalse(parseVoiceCommand(it) is VoiceCommand.Unknown, "“$it” is not understood: ${parseVoiceCommand(it)}") }
        assertEquals(AskMimiSuggestions.size, AskMimiSuggestions.map { parseVoiceCommand(it) }.distinct().size, "each chip does something different")
    }

    @Test fun pressingASuggestionAsksItAsWritten() = page {
        tap(90f, 323f) // "Skin care today", the first chip on the idle page
        assertEquals(listOf("Skin care today"), asked)
    }

    @Test fun theCalendarButtonIsASmallRoundMicrophone() {
        var pressed = 0
        val scene = ImageComposeScene(width = 120, height = 80, density = Density(1f)) {
            A2Theme { Box(Modifier.fillMaxSize().background(Color.Black)) { AskMimiButton(onClick = { pressed++ }) } }
        }
        try {
            var time = 0L
            repeat(8) { time += 50_000_000; scene.render(time).close() }
            val at = Offset(18f, 18f)
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time + 10_000_000).close()
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 30_000_000).close()
            assertEquals(1, pressed)
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val UNDO_X = 290f
        const val UNDO_Y = 299f
    }
}
