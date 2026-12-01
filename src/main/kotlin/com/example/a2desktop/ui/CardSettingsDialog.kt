package com.example.a2desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.CardPrefsStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.logic.dosesOn
import java.time.LocalDate

/** The two parts of the cards' settings window. */
internal enum class CardSettingsTab { SUPPLEMENTS, SKIN_CARE }

/**
 * The settings window of the Supplements card and the Skin care card (PC1.17, 2026-11-26) — ONE window, opened by the same ⚙ button on either card ([CardSettingsButton]); the button that was a "+" on the
 * Supplements card and the gear that was only on the Skin care card are now this one. At the top, **how the two cards are shown**: always full size (no arrow), or minimised with the arrow that opens them.
 * Then two parts, chosen by chips: **Supplements** — your choices (zinc every day, the magnesium tablets, the softgel days, the beef organ capsules), the supplements you added with a Remove for each, and
 * the button that adds one; **Skin care** — the products (take one off the plan or put it back, list one of your own). Hosted here is also the window that adds a supplement, so a card only has to say
 * "open it" ([open]) and where to start ([startTab]).
 */
@Composable
internal fun CardSettings(
    open: Boolean,
    startTab: CardSettingsTab,
    prefs: CardPrefsStore,
    vitamins: VitaminStore,
    mine: CustomSupplementStore,
    skin: SkinCareStore,
    today: LocalDate,
    onClose: () -> Unit,
) {
    var adding by remember { mutableStateOf(false) }
    // "Add a vitamin or supplement" puts the settings window away and opens the add window, so after adding the user is back on the card.
    if (open) CardSettingsDialog(startTab, prefs, vitamins, mine, skin, onAdd = { adding = true; onClose(); AppLog.info("action", "add-supplement window opened") }, onClose = onClose)
    if (adding) {
        // The built-in tablets on a day the zinc tablet is taken (the heaviest day), which the new one's total is added to.
        val previewLines = remember(vitamins.settings, today) { dosesOn(today, vitamins.settings, trained = null, zinc = true) }
        AddSupplementDialog(mine, previewLines, today, onClose = { adding = false })
    }
}

@Composable
private fun CardSettingsDialog(startTab: CardSettingsTab, prefs: CardPrefsStore, vitamins: VitaminStore, mine: CustomSupplementStore, skin: SkinCareStore, onAdd: () -> Unit, onClose: () -> Unit) {
    var tab by remember { mutableStateOf(startTab) }
    var confirmRemove by remember { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⚙ Supplements and skin care") },
        text = {
            Column(modifier = Modifier.devRef("1.17", "Cards settings window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("How the two cards are shown", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = prefs.fullSize,
                        onClick = { prefs.chooseFullSize(true) },
                        label = { Text("Always full size") },
                        modifier = Modifier.devRef("1.17.3", "Always full size chip"),
                    )
                    FilterChip(
                        selected = !prefs.fullSize,
                        onClick = { prefs.chooseFullSize(false) },
                        label = { Text("Minimised") },
                        modifier = Modifier.devRef("1.17.4", "Minimised chip"),
                    )
                }
                Text(
                    if (prefs.fullSize) "Both cards always show everything in a full-size box, with no arrow."
                    else "Both cards start as one small row each; the arrow on a card opens it up for that visit.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                HorizontalDivider(color = colors.onSurface.copy(alpha = 0.08f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == CardSettingsTab.SUPPLEMENTS, onClick = { tab = CardSettingsTab.SUPPLEMENTS }, label = { Text("💊 Supplements") }, modifier = Modifier.devRef("1.17.1", "Supplements part chip"))
                    FilterChip(selected = tab == CardSettingsTab.SKIN_CARE, onClick = { tab = CardSettingsTab.SKIN_CARE }, label = { Text("🧴 Skin care") }, modifier = Modifier.devRef("1.17.2", "Skin care part chip"))
                }
                when (tab) {
                    CardSettingsTab.SUPPLEMENTS -> {
                        Choices(vitamins, vitamins.settings, modifier = Modifier.devRef("1.8.4", "Vitamin choices"))
                        Text("Added by you", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary, modifier = Modifier.padding(top = 4.dp))
                        if (mine.items.isEmpty()) Text("Nothing added yet.", style = MaterialTheme.typography.bodySmall)
                        mine.items.forEachIndexed { index, item ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        item.slots.joinToString(" · ") { it.label.substringBefore(',') },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                // Two presses: its ticks and its note go with it.
                                TextButton(
                                    onClick = {
                                        if (confirmRemove == item.id) {
                                            mine.remove(item.id)
                                            confirmRemove = null
                                            AppLog.info("action", "supplement removed from the settings window")
                                        } else {
                                            confirmRemove = item.id
                                        }
                                    },
                                    modifier = Modifier.devRef("1.17.6.${index + 1}", "Remove ${item.name}"),
                                ) { Text(if (confirmRemove == item.id) "Press again to remove" else "Remove") }
                            }
                        }
                        OutlinedButton(onClick = onAdd, modifier = Modifier.devRef("1.17.5", "Add a supplement button")) { Text("Add a vitamin or supplement") }
                        Text(
                            "The built-in tablets can't be removed here. A supplement you add is kept on this PC only. The ! beside any supplement says what it is and lets you write why you take it.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    CardSettingsTab.SKIN_CARE -> SkinItemsBody(skin)
                }
                Spacer(Modifier.width(1.dp))
                Text(
                    "General information from the NHS and the sports-nutrition literature, not medical advice. The safety check (this day's amounts against the NHS limits) is in the Vitality card's More information.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("1.17.99", "Close button")) { Text("Close") } },
    )
}
