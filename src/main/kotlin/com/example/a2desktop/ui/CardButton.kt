package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// THE standard sizes and shapes of the app's small controls (2026-11-26, "keep a consistency … the shape, the size, the buttons, the ticks"). One number each, used everywhere, so a control looks the same wherever it is:
//   - the TICK: the neon green ✓ in a 24 dp pressable square ([TICK_BUTTON_DP], see NeonTick) — the default for anything that is ticked;
//   - the CARD BUTTON: a 24 dp round button, white at 12%, with one glyph in it ([CARD_BUTTON_DP], [CardButton]) — the gear, the ?, the fold arrow, the ⏳;
//   - the EMOJI BUTTON: a 34 dp rounded square holding one emoji ([EMOJI_BUTTON_DP]) — the habits and the recurring things;
//   - the POINTS TAG: a small muted "+5" / "−15" ([PointsTag]) beside or under whatever is worth points.

/** The size of the round button at the right of a card's title (and of anything that is a round button on a card). */
internal const val CARD_BUTTON_DP = 24

/** The size of the square emoji button (a habit, a recurring thing). */
internal const val EMOJI_BUTTON_DP = 34

/** One round card button: a single [glyph] on a faint disc, [tip] says what it does when the pointer rests on it. */
@Composable
internal fun CardButton(glyph: String, tip: String, modifier: Modifier = Modifier, fontSize: TextUnit = 13.sp, bold: Boolean = false, onClick: () -> Unit) {
    Tip(tip) {
        Box(
            modifier = modifier
                .size(CARD_BUTTON_DP.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onClick)
                .semantics { role = Role.Button; contentDescription = tip },
            contentAlignment = Alignment.Center,
        ) { Text(glyph, fontSize = fontSize, lineHeight = fontSize, fontWeight = if (bold) FontWeight.Bold else null, color = MaterialTheme.colorScheme.onSurface) }
    }
}

/** THE settings button — a gear in a [CardButton] — the same on the Supplements card, the Skin care card and the Vitality card. */
@Composable
internal fun CardSettingsButton(tip: String, modifier: Modifier = Modifier, onClick: () -> Unit) = CardButton("⚙", tip, modifier, fontSize = 14.sp, onClick = onClick)
