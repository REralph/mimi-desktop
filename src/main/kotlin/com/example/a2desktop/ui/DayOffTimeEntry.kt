@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.a2desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.selectAll
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.setTextAndSelectAll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.logic.KEYPAD_DIGIT_ROWS
import com.example.a2desktop.logic.clockTimeText
import com.example.a2desktop.logic.isWholeClock
import com.example.a2desktop.logic.keypadBack
import com.example.a2desktop.logic.keypadDigit
import com.example.a2desktop.logic.parseClock
import com.example.a2desktop.logic.typedClock
import java.time.LocalTime

// The time of day on the PC 👾 card (redesigned 2026-11-26): a FLOATING box with the time in big digits (a soft neon halo round it, the colon goes in by itself) and, beside it, one round key with a grid of
// dots on it that drops down a pad of round number keys. Plain shapes and no animation on the controls. Desktop only; the typing rules are in logic/ClockEntry.kt.

/**
 * How the box treats what is typed in it, as each key goes in (it works on the box's own text, so a burst of keys or a paste can't be applied to a stale copy): only
 * digits are kept and the colon goes in by itself ([typedClock]); when a whole time is in the box, one digit typed into it starts a new time instead of being lost
 * off the end; a whole time is left selected, so the next digit or a paste replaces it, and a part-typed one has the cursor at its end.
 */
private val ClockTyping = InputTransformation {
    val before = originalText.toString()
    val now = asCharSequence().toString()
    val typed = if (isWholeClock(before) && now.length == before.length + 1 && changes.changeCount == 1) {
        now.getOrNull(changes.getRange(0).min)?.takeIf { it.isDigit() }
    } else {
        null
    }
    val shown = typedClock(typed?.toString() ?: now)
    if (shown != now) replace(0, length, shown)
    if (isWholeClock(shown)) selection = TextRange(0, length) else placeCursorAtEnd()
}

/**
 * The floating time box with its round pad key, and the pad that drops down under them. [time] is the time in use, [onTime] is told each new time — a whole one ("0830",
 * "830") the moment its last digit goes in, a short one ("17") when the box is left, Enter is pressed or the pad's tick is pressed. While the box is being typed
 * in it is left alone; otherwise it shows [time]. [boxFocus] is how the card hands keyboard focus to the box (after a date is pressed on the calendar).
 */
@Composable
internal fun DayOffTimeEntry(time: LocalTime, onTime: (LocalTime) -> Unit, boxFocus: FocusRequester, modifier: Modifier = Modifier) {
    val box = rememberTextFieldState(clockTimeText(time))
    var focused by remember { mutableStateOf(false) }
    var padOpen by remember { mutableStateOf(false) }
    val timeInUse by rememberUpdatedState(time)
    val tellTime by rememberUpdatedState(onTime)

    LaunchedEffect(time) {
        if (!focused) box.setTextAndSelectAll(clockTimeText(time))
    }
    // Whatever gets into the box — keys, a paste, the pad — a whole time that is a time of day and isn't the one in use is used at once.
    LaunchedEffect(Unit) {
        snapshotFlow { box.text.toString() }.collect { text ->
            if (isWholeClock(text)) parseClock(text)?.let { if (it != timeInUse) tellTime(it) }
        }
    }

    /** Puts [text] in the box (the pad's way in): a whole time is left selected, as when it is typed. */
    fun show(text: String) {
        if (isWholeClock(text)) box.setTextAndSelectAll(text) else box.setTextAndPlaceCursorAtEnd(text)
    }

    /** Uses what is in the box now (a short time like "17" counts as 17:00); if it isn't a time, the box goes back to the time in use. */
    fun finish() {
        val typed = parseClock(box.text.toString())
        if (typed != null) {
            if (typed != timeInUse) tellTime(typed)
            box.setTextAndSelectAll(clockTimeText(typed))
        } else {
            box.setTextAndSelectAll(clockTimeText(timeInUse))
        }
    }

    val shownText = box.text.toString()
    val wrong = isWholeClock(shownText) && parseClock(shownText) == null
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FloatingTimeBox(
                box = box,
                wrong = wrong,
                modifier = Modifier
                    .focusRequester(boxFocus)
                    .onFocusChanged { state ->
                        if (focused && !state.isFocused) finish()
                        // Arriving (by Tab or a click) selects the whole time, so the first digit typed replaces it.
                        if (!focused && state.isFocused) box.edit { selectAll() }
                        focused = state.isFocused
                    },
                onDone = { finish() },
            )
            Spacer(Modifier.width(16.dp))
            KeypadButton(open = padOpen, onClick = { padOpen = !padOpen }, modifier = Modifier.devRef("1.14.11", "Keypad button"))
        }
        AnimatedVisibility(visible = padOpen, enter = expandVertically(tween(120)), exit = shrinkVertically(tween(100))) {
            Column(modifier = Modifier.fillMaxWidth().devRef("1.14.12", "Keypad")) {
                Spacer(Modifier.height(12.dp))
                Keypad(
                    onDigit = { digit -> show(keypadDigit(box.text.toString(), digit)) },
                    onBack = { show(keypadBack(box.text.toString())) },
                    onDone = { finish() },
                )
            }
        }
    }
}

/** The tube colour of the time box: the countdown's green, or red while what is typed is not a time of day. */
private val TimeWrong = Color(0xFFFF5252)

/**
 * The time box (PC1.14.10): it floats — a rounded dark panel — and holds a small "TIME" over the digits, spaced like a clock's. The box is the text field itself ([modifier] carries its focus
 * handling); it turns red while what is typed is not a time. (2026-11-27: the green neon halo and tube round it are gone — just a hairline edge — and the text is half the size it was,
 * 17 sp instead of 34, in a box to match.)
 */
@Composable
private fun FloatingTimeBox(box: androidx.compose.foundation.text.input.TextFieldState, wrong: Boolean, modifier: Modifier, onDone: () -> Unit) {
    val tint = if (wrong) TimeWrong else WheelGreen
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = Modifier
            .width(TIME_BOX_WIDTH_DP.dp)
            .clip(shape)
            .background(Color(0xFF12131A))
            .border(1.dp, if (wrong) TimeWrong.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.10f), shape)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Text("TIME", fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, color = if (wrong) TimeWrong.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.5f))
        BasicTextField(
            state = box,
            modifier = modifier.fillMaxWidth().devRef("1.14.10", "Time box"),
            inputTransformation = ClockTyping,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(
                fontSize = TIME_BOX_TEXT_SP.sp,
                lineHeight = (TIME_BOX_TEXT_SP + 5).sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.5.sp,
                color = if (wrong) TimeWrong else Color.White,
            ),
            cursorBrush = SolidColor(tint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            onKeyboardAction = KeyboardActionHandler { onDone() },
            decorator = TextFieldDecorator { inner ->
                Box {
                    if (box.text.isEmpty()) Text("HH:MM", fontSize = TIME_BOX_TEXT_SP.sp, lineHeight = (TIME_BOX_TEXT_SP + 5).sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp, color = Color.White.copy(alpha = 0.25f))
                    inner()
                }
            },
        )
    }
}

/** The size of the digits in the time box (it was 34) and the width of the box that holds them (it was 184 dp). */
internal const val TIME_BOX_TEXT_SP = 17
internal const val TIME_BOX_WIDTH_DP = 108

/** The words on the Keypad button and the pad: numbers and signs only, no text — a grid of dots on the button (it used to say "123"), a back arrow and a tick on the pad. */
internal const val KEYPAD_BUTTON_LABEL = "123"
internal const val KEYPAD_BACK_LABEL = "←"
internal const val KEYPAD_DONE_LABEL = "✓"

/**
 * The key that drops the number pad down and puts it away again: a round glass key with a grid of nine dots on it (the shape of a pad's keys) — lit in the countdown's green while the pad is down. No animation.
 */
@Composable
private fun KeypadButton(open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (open) WheelGreen else Color.White.copy(alpha = 0.72f)
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (open) WheelGreen.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f))
            .border(1.2.dp, if (open) WheelGreen.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.20f), CircleShape)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = if (open) "Hide the number pad" else "Show the number pad" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) {
            val gap = size.width / 3f
            for (row in 0 until 3) for (col in 0 until 3) {
                drawCircle(ink, radius = 1.9.dp.toPx(), center = Offset(gap * (col + 0.5f), gap * (row + 0.5f)))
            }
        }
    }
}

/** The pad: 7 8 9 / 4 5 6 / 1 2 3 / back 0 tick, like the keys of a cash machine or a calculator, in a floating panel of round keys. Dev refs PC1.14.12.n: n = the digit, 10 = back, 11 = done. */
@Composable
private fun Keypad(onDigit: (Char) -> Unit, onBack: () -> Unit, onDone: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF12131A))
            .border(1.dp, WheelGreen.copy(alpha = 0.28f), shape)
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        KEYPAD_DIGIT_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { digit -> KeypadKey(digit.toString(), "Digit $digit", "1.14.12.$digit") { onDigit(digit) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KeypadKey(KEYPAD_BACK_LABEL, "Back", "1.14.12.10", onClick = onBack)
            KeypadKey("0", "Digit 0", "1.14.12.0") { onDigit('0') }
            KeypadKey(KEYPAD_DONE_LABEL, "Done", "1.14.12.11", tint = WheelGreen, onClick = onDone)
        }
    }
}

/** One round key of the pad, 54 dp across; the tick wears the countdown's green. */
@Composable
private fun KeypadKey(label: String, description: String, ref: String, tint: Color? = null, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(54.dp)
            .clip(CircleShape)
            .background((tint ?: MaterialTheme.colorScheme.onSurface).copy(alpha = if (tint != null) 0.14f else 0.07f))
            .border(1.dp, (tint ?: Color.White).copy(alpha = if (tint != null) 0.7f else 0.16f), CircleShape)
            .clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = description }
            .devRef(ref, description),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = tint ?: MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
    }
}
