package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.logic.CheckLine
import com.example.a2desktop.logic.CustomContent
import com.example.a2desktop.logic.CustomSupplement
import com.example.a2desktop.logic.DoseLine
import com.example.a2desktop.logic.FoodAdvice
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.NoteLevel
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.SupplementInfo
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.Verdict
import com.example.a2desktop.logic.amountText
import com.example.a2desktop.logic.infoFor
import com.example.a2desktop.logic.matchIngredient
import com.example.a2desktop.logic.mixNotes
import com.example.a2desktop.logic.previewSupplement
import java.time.LocalDate
import java.util.Locale

/** What a "!" popup is about: the supplement's name and text, where the user's own note about it is kept, and — for one added with the + button — the supplement itself. */
internal data class InfoTarget(val title: String, val noteKey: String, val info: SupplementInfo, val custom: CustomSupplement?)

internal fun infoTargetFor(supplement: Supplement) = InfoTarget(supplement.short, CustomSupplementStore.noteKey(supplement), infoFor(supplement), null)

internal fun infoTargetFor(supplement: CustomSupplement) = InfoTarget(supplement.name, CustomSupplementStore.noteKey(supplement.id), infoFor(supplement), supplement)

private val CautionColor = Color(0xFFF2C94C)

/** The part of a slot's name before the comma: "Morning", "Midday", "Evening". */
private fun Slot.short(): String = label.substringBefore(',')

private fun trimNumber(value: Double): String = if (value == Math.rint(value)) value.toLong().toString() else String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')

/** A heading and its bullets; nothing at all when there are none. */
@Composable
private fun InfoSection(title: String, bullets: List<String>) {
    if (bullets.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        bullets.forEach { Text("•  $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface) }
    }
}

/** One of the day's totals against its limit: the amount, the limit, a bar and the published wording. Used in the card's safety check and in the dialogs. */
@Composable
internal fun CheckLineRow(check: CheckLine, extra: String? = null) {
    val color = verdictColor(check.verdict)
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(check.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(82.dp))
            Text(
                check.amountText + (check.limit?.let { " of ${amountText(it, check.unit)}" } ?: if (check.usualMax != null) " (usual 3–5 g)" else ""),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text("${verdictIcon(check.verdict)} ${check.verdict.label}", style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.SemiBold)
        }
        // A bar: how much of the limit (full = the limit).
        Box(Modifier.fillMaxWidth().padding(top = 2.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.08f))) {
            Box(Modifier.fillMaxWidth(check.fraction.coerceIn(0.02, 1.0).toFloat()).height(4.dp).background(color, RoundedCornerShape(2.dp)))
        }
        Text(check.rule, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f), modifier = Modifier.padding(top = 1.dp))
        if (extra != null) Text(extra, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

internal fun verdictColor(verdict: Verdict): Color = when (verdict.severity) {
    0 -> GoodColor
    1 -> CautionColor
    else -> OverColor
}

internal fun verdictIcon(verdict: Verdict): String = when (verdict.severity) {
    0 -> "✓"
    1 -> "⚠"
    else -> "⛔"
}

/**
 * The "!" popup: what the supplement is, why it is usually taken, its other benefits and what is good to know — and, at the top, a box for the
 * user's own reason for taking it (kept on this PC, as they type). For something added with the + button it also shows the dose Mimi worked out
 * and where that stands against the limit, lets a one-dose supplement move to another time of day, and removes it (two presses, since its ticks
 * and note go with it). [checks] are the day's totals, so the ones about this supplement can be shown.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SupplementInfoDialog(target: InfoTarget, mine: CustomSupplementStore, checks: List<CheckLine>, onClose: () -> Unit) {
    val info = target.info
    var note by remember(target.noteKey) { mutableStateOf(mine.note(target.noteKey)) }
    var alongside by remember(target.noteKey) { mutableStateOf(mine.alongsideOf(target.noteKey)) }
    var confirmRemove by remember { mutableStateOf(false) }
    // The live copy, so a change of time shows at once.
    val custom = target.custom?.let { c -> mine.items.firstOrNull { it.id == c.id } }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${info.emoji} ${target.title}") },
        text = {
            Column(modifier = Modifier.devRef("1.8.10", "Supplement info window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(info.whatItIs, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it; mine.setNote(target.noteKey, it) },
                    label = { Text("Why I take it (my own words)") },
                    placeholder = { Text("Write your own reason — kept on this PC") },
                    minLines = 1,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().devRef("1.8.10.1", "Why I take it box"),
                )
                OutlinedTextField(
                    value = alongside,
                    onValueChange = { alongside = it; mine.setAlongside(target.noteKey, it) },
                    label = { Text("Taken with (shown under its name)") },
                    placeholder = { Text("e.g. a shot of apple cider vinegar — kept on this PC") },
                    minLines = 1,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth().devRef("1.8.10.5", "Taken with box"),
                )
                InfoSection("Why it's taken", info.main)
                InfoSection("Other benefits", info.other)
                InfoSection("About what it's taken with", mixNotes(alongside))
                if (custom != null) YourDose(custom, mine, checks)
                InfoSection("Good to know", info.goodToKnow)
                Text(
                    "General information from the NHS and the nutrition literature, not medical advice. If you take medicines, are pregnant or have a health condition, ask a pharmacist or doctor.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        // Always in view (the text above scrolls). Removing takes two presses, since the supplement's ticks and note go with it.
        dismissButton = if (custom == null) null else ({
            TextButton(
                onClick = {
                    if (confirmRemove) {
                        mine.remove(custom.id)
                        onClose()
                    } else {
                        confirmRemove = true
                    }
                },
                modifier = Modifier.devRef("1.8.10.3", "Remove supplement button"),
            ) {
                Text(
                    if (confirmRemove) "Press again to remove" else "Remove from my list",
                    color = if (confirmRemove) OverColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }),
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("1.8.10.4", "Close button")) { Text("Close") } },
    )
}

/** The dose Mimi worked out for an added supplement, where it goes in the day, and (for a one-dose one) a choice of time. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YourDose(custom: CustomSupplement, mine: CustomSupplementStore, checks: List<CheckLine>) {
    val known = custom.contents.mapNotNull { it.ingredient }
    val labels = known.map { it.checkLabel }.toSet()
    val product = SupplementProduct.fromName(custom.product)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        Text("Your dose", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        val single = custom.contents.singleOrNull()
        val amount = when {
            product != null -> product.directions
            single?.ingredient != null -> {
                val daily = amountText(single.daily, single.ingredient.baseUnit)
                if (custom.doses > 1) "$daily a day, in ${custom.doses} doses of ${custom.perDoseText()}." else "$daily a day."
            }
            single != null && single.amountText.isNotBlank() -> "${single.amountText} (as you typed it)."
            else -> "No amount given."
        }
        Text("•  $amount", style = MaterialTheme.typography.bodySmall)
        val food = (known.firstOrNull()?.food ?: FoodAdvice.WITH_MEAL).text
        Text("•  ${custom.slots.joinToString(" · ") { it.label }}. $food.", style = MaterialTheme.typography.bodySmall)
        if (custom.doses == 1) {
            Text("Time of day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.devRef("1.8.10.2", "Time of day choice")) {
                listOf(Slot.MORNING, Slot.MIDDAY, Slot.EVENING).forEach { slot ->
                    FilterChip(selected = custom.slots.first() == slot, onClick = { mine.setSlot(custom.id, slot) }, label = { Text(slot.short()) })
                }
            }
        }
        checks.filter { it.label in labels && (product == null || it.verdict.severity > 0) }.forEach {
            Box(Modifier.padding(top = 6.dp)) { CheckLineRow(it) }
        }
    }
}

/** The quick-add choices on the + window, besides the ready-made product. */
private val QUICK_INGREDIENTS = listOf(
    Ingredient.VITAMIN_C, Ingredient.IRON, Ingredient.CALCIUM, Ingredient.VITAMIN_B12, Ingredient.SELENIUM, Ingredient.VITAMIN_E, Ingredient.FOLIC_ACID, Ingredient.BIOTIN,
)

/** The units offered for an amount of something Mimi doesn't know. */
private val GENERIC_UNITS = listOf("mg", "µg", "g")

/**
 * The + window: add a vitamin or supplement by its name and how much of it is taken a DAY. Mimi recognises the name (or a quick-add choice), and works out
 * how to split the amount over the day, when each dose goes (around what is already in the routine), whether to take it with food, and where the day's
 * total then stands against the published limit — all shown under "What Mimi works out" before anything is added. The split and the time can be
 * chosen instead of left to Mimi. A ready-made product (Wellman Original) is added as the pack says. Something Mimi doesn't know is added with no limit
 * to check, at the time and amount you give. [lines] are the built-in tablets for a day (worst case: the zinc tablet taken), which the total is added to.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddSupplementDialog(mine: CustomSupplementStore, lines: List<DoseLine>, today: LocalDate, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf<Ingredient?>(null) }
    var product by remember { mutableStateOf<SupplementProduct?>(null) }
    var amountField by remember { mutableStateOf("") }
    var unitChoice by remember { mutableStateOf<String?>(null) }
    var doses by remember { mutableStateOf<Int?>(null) }
    var slot by remember { mutableStateOf<Slot?>(null) }

    val matched = if (product != null) null else chosen ?: matchIngredient(name)
    val units = matched?.units ?: GENERIC_UNITS
    val unit = unitChoice?.takeIf { it in units } ?: units.first()
    val typed = amountField.replace(',', '.').trim().toDoubleOrNull()?.takeIf { it > 0 }
    val daily = if (matched != null && typed != null) matched.toBase(typed, unit) ?: 0.0 else 0.0
    val preview = previewSupplement(matched, product, daily, doses, slot, mine.items, lines, today)
    val valid = name.isNotBlank() && (product != null || matched == null || daily > 0)
    val addedAlready = mine.items.mapNotNull { it.product }.toSet()

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Add a vitamin or supplement") },
        text = {
            Column(modifier = Modifier.devRef("1.8.9", "Add supplement window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Type what you take and how much a day. Mimi works out the rest.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Quick add", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.devRef("1.8.9.2", "Quick add choices")) {
                    SupplementProduct.entries.filter { it.name !in addedAlready && it !in CustomSupplementStore.PROMOTED }.forEach { p ->
                        FilterChip(
                            selected = product == p,
                            onClick = { product = p; chosen = null; name = p.short; slot = null },
                            label = { Text(p.short) },
                        )
                    }
                    QUICK_INGREDIENTS.forEach { ingredient ->
                        FilterChip(
                            selected = product == null && chosen == ingredient,
                            onClick = { product = null; chosen = ingredient; name = ingredient.label; unitChoice = null; doses = null },
                            label = { Text(ingredient.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; chosen = null; product = null },
                    label = { Text("What is it?") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().devRef("1.8.9.1", "Supplement name box"),
                )
                if (product == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.devRef("1.8.9.3", "Amount a day")) {
                        OutlinedTextField(
                            value = amountField,
                            onValueChange = { amountField = it },
                            label = { Text("Amount a day") },
                            singleLine = true,
                            isError = amountField.isNotBlank() && typed == null,
                            modifier = Modifier.width(150.dp),
                        )
                        units.forEach { u -> FilterChip(selected = unit == u, onClick = { unitChoice = u }, label = { Text(u) }) }
                    }
                    Text("How many doses?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.devRef("1.8.9.4", "Doses a day choice")) {
                        FilterChip(selected = doses == null, onClick = { doses = null }, label = { Text("Mimi decides (${preview.doses})") })
                        (1..3).forEach { n -> FilterChip(selected = doses == n, onClick = { doses = n }, label = { Text("$n") }) }
                    }
                }
                if (preview.doses == 1) {
                    Text("When?", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.devRef("1.8.9.5", "Time of day choice")) {
                        FilterChip(selected = slot == null, onClick = { slot = null }, label = { Text("Mimi decides") })
                        listOf(Slot.MORNING, Slot.MIDDAY, Slot.EVENING).forEach { s -> FilterChip(selected = slot == s, onClick = { slot = s }, label = { Text(s.short()) }) }
                    }
                }
                WhatMimiWorksOut(preview, matched, product, name, daily)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                modifier = Modifier.devRef("1.8.9.7", "Add button"),
                onClick = {
                    val contents = when {
                        product != null -> product!!.toContents()
                        matched != null -> listOf(CustomContent(matched, matched.label, daily))
                        else -> listOf(CustomContent(null, name.trim(), 0.0, typed?.let { "${trimNumber(it)} $unit" } ?: ""))
                    }
                    mine.add(product?.short ?: name.trim(), contents, preview.plan.slots, today, product)
                    onClose()
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}

/** The "What Mimi works out" box of the + window: the doses and times, any notes, and the day's total against its limit. */
@Composable
private fun WhatMimiWorksOut(
    preview: com.example.a2desktop.logic.SupplementPreview,
    matched: Ingredient?,
    product: SupplementProduct?,
    name: String,
    daily: Double,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .devRef("1.8.9.6", "What Mimi works out")
            .background(Color.White.copy(alpha = 0.05f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("What Mimi works out", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
        if (name.isBlank()) {
            Text("Type a name above, or pick a quick-add choice.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Column
        }
        if (matched == null && product == null) {
            Text(
                "Mimi doesn't have limits for \"${name.trim()}\", so it can't check the amount — follow the pack. It goes in the morning with food unless you pick a time.",
                style = MaterialTheme.typography.bodySmall,
                color = CautionColor,
            )
        }
        if (matched != null && daily <= 0) {
            Text("Add the amount a day to see the dose and the check.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        // (When Mimi split it itself, the note below already says so.)
        if (matched != null && daily > 0 && preview.doses > 1 && preview.notes.none { it.level == NoteLevel.INFO }) {
            Text("•  ${preview.doses} doses of ${amountText(daily / preview.doses, matched.baseUnit)} a day.", style = MaterialTheme.typography.bodySmall)
        }
        Text("•  ${preview.plan.slots.joinToString(" · ") { it.label }}. ${preview.food.text}.", style = MaterialTheme.typography.bodySmall)
        preview.notes.forEach { note ->
            val color = when (note.level) {
                NoteLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                NoteLevel.CAUTION -> CautionColor
                NoteLevel.OVER -> OverColor
            }
            Text("•  ${note.text}", style = MaterialTheme.typography.bodySmall, color = color)
        }
        // Nothing to check until there is an amount (or a ready-made product, whose amounts are on its pack).
        val shown = if (product != null || (matched != null && daily > 0)) preview.checks else emptyList()
        shown.forEach { check ->
            val already = if (matched != null) (check.amount - daily).takeIf { it > 1e-9 } else null
            Box(Modifier.padding(top = 4.dp)) {
                CheckLineRow(check, extra = already?.let { "Includes ${amountText(it, check.unit)} already in your routine." })
            }
        }
        if (shown.isNotEmpty()) {
            Text(
                "Counts the tablets in your routine on a day you take the zinc tablet.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}
