package com.example.a2desktop.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp

/**
 * Whether the Skin care and Supplements cards start opened up in the TESTS: their build sets `a2desktop.cards` to `expanded` (older tests assume the full card) and the minimised-card tests set it to
 * anything else. In the real app it is the user's choice in the cards' settings window ([com.example.a2desktop.data.CardPrefsStore], full size unless they chose minimised); this is only the starting value
 * a memory-only store takes.
 */
internal fun cardsStartExpanded(): Boolean = System.getProperty("a2desktop.cards") == "expanded"

/**
 * The little ▾ / ▴ button that opens a card up to its full size and folds it down again (shown only when the cards are set to be minimised — with "always full size" there is no arrow). It is a standard
 * [CardButton]; [tip] says what it does when pointed at.
 */
@Composable
internal fun ExpandToggle(expanded: Boolean, tip: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    CardButton(if (expanded) "▴" else "▾", tip, modifier, fontSize = 12.sp, onClick = onClick)
}
