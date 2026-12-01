package com.example.a2desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.a2.ui.calendar.onTouchOutside
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The phone Calendar's "touch outside the open panel closes it" handling — the phone's own file (ui/calendar/OutsideTouch.kt), compiled here and
 * driven with real pointer events on a phone-sized screen: a touch outside closes it and STILL reaches what was touched; a touch inside the panel or
 * the month grid leaves it open; nothing is reported while nothing is open; and the window coordinates line up when the screen sits lower down.
 */
@OptIn(ExperimentalComposeUiApi::class)
class OutsideTouchDismissTest {
    // A 360 x 800 phone: a button at the top-left (0,0)-(100,50), the "month grid" at y 200..400, the panel at the bottom (16,700)-(344,784).
    private class Screen(topInset: Int) {
        var open by mutableStateOf(true)
        var outsideCalls = 0
        var buttonClicks = 0
        var dateClicks = 0
        var panelClicks = 0
        var blankClicks = 0
        var panelBounds = Rect.Zero
        var gridBounds = Rect.Zero
        val scene = ImageComposeScene(width = 360, height = 800, density = Density(1f)) {
            // Everything sits `topInset` lower than the window's top, as under a status bar.
            Box(Modifier.fillMaxSize().padding(top = topInset.dp)) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black).clickable { blankClicks++ }.onTouchOutside(
                        active = { open },
                        keepInside = { listOf(panelBounds, gridBounds) },
                        onOutside = { outsideCalls++; open = false },
                    ),
                ) {
                    Box(Modifier.offset(0.dp, 0.dp).size(100.dp, 50.dp).background(Color.Gray).clickable { buttonClicks++ })
                    Box(Modifier.offset(0.dp, 200.dp).size(360.dp, 200.dp).background(Color.DarkGray).onGloballyPositioned { gridBounds = it.boundsInRoot() }.clickable { dateClicks++ })
                    if (open) {
                        Box(Modifier.offset(16.dp, 700.dp).size(328.dp, 84.dp).background(Color.White).onGloballyPositioned { panelBounds = it.boundsInRoot() }.clickable { panelClicks++ })
                    }
                }
            }
        }
        private var time = 0L
        init { settle() }

        fun settle() = repeat(3) { time += 50_000_000; scene.render(time) }

        /** A finger down and up at [x], [y] measured from the WINDOW's top-left. */
        fun tap(x: Float, y: Float) {
            val at = Offset(x, y)
            time += 100_000_000
            scene.sendPointerEvent(PointerEventType.Move, at)
            scene.sendPointerEvent(PointerEventType.Press, at, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
            scene.render(time)
            scene.sendPointerEvent(PointerEventType.Release, at, button = PointerButton.Primary)
            scene.render(time + 16_000_000)
            time += 16_000_000
            settle()
        }
    }

    private fun screen(topInset: Int = 0, block: Screen.() -> Unit) {
        val s = Screen(topInset)
        try { s.block() } finally { s.scene.close() }
    }

    @Test fun aTouchOnAnotherControlClosesThePanelAndStillWorksThere() = screen {
        tap(50f, 25f) // the "menu button"
        assertFalse(open, "the panel closed")
        assertEquals(1, buttonClicks, "and the button was pressed as well: the touch is not swallowed")
    }

    @Test fun aTouchOnABlankSpotClosesThePanel() = screen {
        tap(300f, 100f)
        assertFalse(open)
        assertEquals(1, outsideCalls)
    }

    @Test fun aTouchInsideThePanelLeavesItOpen() = screen {
        tap(180f, 740f)
        assertTrue(open)
        assertEquals(0, outsideCalls)
        assertEquals(1, panelClicks, "and the panel's own button worked")
    }

    @Test fun aTouchInTheMonthGridLeavesItOpenSoAnotherDateJustMovesIt() = screen {
        tap(180f, 300f)
        assertTrue(open)
        assertEquals(0, outsideCalls)
        assertEquals(1, dateClicks)
    }

    @Test fun nothingIsReportedWhileNothingIsOpen() = screen {
        open = false
        settle()
        tap(50f, 25f)
        tap(300f, 100f)
        assertEquals(0, outsideCalls)
        assertEquals(1, buttonClicks, "the touches still work as normal")
    }

    @Test fun itIsOnlyReportedOnceForTheTouchThatClosesIt() = screen {
        tap(300f, 100f)
        tap(300f, 110f)
        tap(50f, 25f)
        assertEquals(1, outsideCalls)
    }

    // With the screen 40 px lower (a status bar), the panel is at window y 740..824 and the month grid at 240..440. A handler that forgot the 40 would
    // see every touch 40 px too high, so each of these taps is picked to land on the other side of an edge if it did.
    @Test fun theCoordinatesLineUpWhenTheScreenSitsLowerUnderAStatusBar_insideThePanelsTopEdge() = screen(topInset = 40) {
        tap(180f, 750f) // 10 px inside the panel's top edge (a handler that forgot the offset would think y=710: above the panel)
        assertTrue(open)
        assertEquals(1, panelClicks)
    }

    @Test fun theCoordinatesLineUpWhenTheScreenSitsLowerUnderAStatusBar_justBelowTheGrid() = screen(topInset = 40) {
        tap(180f, 450f) // 10 px below the grid's bottom edge (forgetting the offset it would think y=410: still inside the grid)
        assertFalse(open)
    }

    @Test fun theCoordinatesLineUpWhenTheScreenSitsLowerUnderAStatusBar_insideTheGrid() = screen(topInset = 40) {
        tap(180f, 340f)
        assertTrue(open)
        assertEquals(1, dateClicks)
    }

    @Test fun aTouchThatStartsInsideThePanelButEndsOutsideLeavesItOpen() = screen {
        // Only where the finger goes DOWN counts: sliding off the panel and lifting elsewhere is not a touch outside.
        val inside = Offset(180f, 740f)
        val outside = Offset(300f, 100f)
        scene.sendPointerEvent(PointerEventType.Move, inside)
        scene.sendPointerEvent(PointerEventType.Press, inside, buttons = PointerButtons(isPrimaryPressed = true), button = PointerButton.Primary)
        scene.render(100_000_000)
        scene.sendPointerEvent(PointerEventType.Move, outside, buttons = PointerButtons(isPrimaryPressed = true))
        scene.render(150_000_000)
        scene.sendPointerEvent(PointerEventType.Release, outside, button = PointerButton.Primary)
        scene.render(200_000_000)
        settle()
        assertTrue(open, "it was pressed inside the panel")
        assertEquals(0, outsideCalls)
    }

    @Test fun twoTouchesOneAfterTheOtherEachGetTheirOwnAnswer() = screen {
        tap(180f, 740f)
        assertTrue(open)
        tap(50f, 25f)
        assertFalse(open)
        assertEquals(1, panelClicks)
        assertEquals(1, buttonClicks)
    }
}
