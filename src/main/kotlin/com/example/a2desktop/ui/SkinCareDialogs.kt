package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.Product
import com.example.a2desktop.logic.REMOVABLE_PRODUCTS
import com.example.a2desktop.logic.eveningProducts

// The two windows the Skin care card (PC1.5) opens: the gear's "Skin care items" window — take a product off the list or put it back, and list one of your own — and the
// "!" window beside an evening, which says what the product is and when it is used. Desktop only.

/** The gear at the right of the Skin care card's title (PC1.5.9) — the same [CardSettingsButton] as the Supplements card's: opens the cards' settings window on its Skin care part. */
@Composable
internal fun SkinSettingsButton(onClick: () -> Unit) {
    CardSettingsButton("Settings — how the cards show, the supplements, and your skin care products", Modifier.devRef("1.5.9", "Skin care settings button")) {
        AppLog.info("action", "skin-care settings window opened")
        onClick()
    }
}

/** One product in the items window: its code, its name and what sort of product it is, and a button at the right. */
@Composable
private fun ProductRow(info: OwnedProduct, action: String, ref: String, dim: Boolean = false, onAction: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(22.dp).background(info.color.copy(alpha = if (dim) 0.4f else 0.9f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(info.chip, fontSize = 12.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF101018)) }
        Column(modifier = Modifier.padding(start = 10.dp).weight(1f)) {
            Text(info.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (dim) colors.onSurfaceVariant else colors.onSurface)
            Text(info.kind, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        TextButton(onClick = onAction, modifier = Modifier.devRef(ref, "$action ${info.name}")) { Text(action) }
    }
}

/**
 * The Skin care part of the cards' settings window ([CardSettings], PC1.17; it was the gear's own window until 2026-11-26) — "Skin care items". Your products: each of the five the plan knows,
 * with a **Remove** button; one removed is left out of the evening plan from then on (without the Findley treatment the exfoliating nights use the toner, and so on — see
 * [com.example.a2desktop.logic.withoutProducts]) and sits under **Taken off your list** with a **Put back** button, so nothing is lost. **Added by you**: anything else on the shelf, with a
 * **Remove**, and a form to add one (a name and what it is for). Those are listed only — the plan doesn't schedule them. Reference numbers: PC1.5.10 the part, 1.5.10.1–5 Remove for each
 * built-in product, 1.5.10.11–15 Put back, 1.5.10.101… Remove for an added one, 1.5.10.31 / .32 / .33 the name box, the "what it's for" box and Add (1.5.10.99, the old window's Close, is
 * retired — the window's Close is PC1.17.99).
 */
@Composable
internal fun SkinItemsBody(skin: SkinCareStore) {
    var name by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val retired = skin.retired
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().devRef("1.5.10", "Skin care items"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Take a product off your list and the evening plan stops using it: without the Findley treatment the exfoliating nights use the toner, without one serum the other goes on its nights, and nothing already ticked is changed. You can put it back any time. This is kept on this PC only — the phone's own plan still has it.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        Text("Your products", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary)
        val onList = REMOVABLE_PRODUCTS.filter { it !in retired }
        if (onList.isEmpty()) Text("Nothing left — every product is off your list, so every evening is a rest night.", style = MaterialTheme.typography.bodySmall)
        onList.forEach { product ->
            ownedProductFor(product)?.let { info ->
                ProductRow(info, "Remove", "1.5.10.${REMOVABLE_PRODUCTS.indexOf(product) + 1}") {
                    skin.retire(product)
                    AppLog.info("action", "skin-care product taken off the list")
                }
            }
        }
        if (retired.isNotEmpty()) {
            Text("Taken off your list", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary, modifier = Modifier.padding(top = 4.dp))
            REMOVABLE_PRODUCTS.filter { it in retired }.forEach { product ->
                ownedProductFor(product)?.let { info ->
                    ProductRow(info, "Put back", "1.5.10.${REMOVABLE_PRODUCTS.indexOf(product) + 11}", dim = true) {
                        skin.restore(product)
                        AppLog.info("action", "skin-care product put back")
                    }
                }
            }
        }
        Text("Added by you", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = colors.primary, modifier = Modifier.padding(top = 4.dp))
        Text("Anything else on your shelf. These are only listed (here and on the Skin care page) — the plan doesn't schedule them.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        if (skin.customProducts.isEmpty()) Text("Nothing added yet.", style = MaterialTheme.typography.bodySmall)
        skin.customProducts.forEachIndexed { index, product ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    if (product.note.isNotEmpty()) Text(product.note, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                TextButton(onClick = { skin.removeProduct(product.name) }, modifier = Modifier.devRef("1.5.10.${101 + index}", "Remove ${product.name}")) { Text("Remove") }
            }
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it },
            label = { Text("Product name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().devRef("1.5.10.31", "Product name box"),
        )
        OutlinedTextField(
            value = note, onValueChange = { note = it },
            label = { Text("What it's for (optional)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().devRef("1.5.10.32", "What it's for box"),
        )
        OutlinedButton(
            enabled = name.isNotBlank(),
            onClick = {
                skin.addProduct(name, note)
                AppLog.info("action", "skin-care product added")
                name = ""
                note = ""
            },
            modifier = Modifier.devRef("1.5.10.33", "Add product button"),
        ) { Text("Add product") }
        skin.problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error) }
    }
}

/**
 * The "!" window beside an evening on the Skin care card: what each product that evening puts on is, and when it is used — the same words as the Skin care page's "Your
 * products". A product that has been taken off the list isn't shown. Reference numbers: PC1.5.12 the window, 1.5.12.1 Close.
 */
@Composable
internal fun SkinInfoDialog(kind: EveningKind, skin: SkinCareStore, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val products: List<Product> = eveningProducts(kind).filter { it !in skin.retired }
    AlertDialog(
        onDismissRequest = onClose,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EveningChip(kind)
                Spacer(Modifier.width(10.dp))
                Text(kind.label)
            }
        },
        text = {
            Column(modifier = Modifier.devRef("1.5.12", "Skin care info window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (kind == EveningKind.REST) Text("A blank night: nothing active goes on, so the skin gets time to recover.", style = MaterialTheme.typography.bodyMedium)
                products.forEach { product ->
                    ownedProductFor(product)?.let { info ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(info.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(info.kind, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                            Text(info.whenToUse, style = MaterialTheme.typography.bodySmall)
                            if (info.note.isNotEmpty()) Text(info.note, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "General information, not medical advice. Patch test anything new, follow each bottle's own directions, and stop if your skin stings, reddens or flakes.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("1.5.12.1", "Close button")) { Text("Close") } },
    )
}
