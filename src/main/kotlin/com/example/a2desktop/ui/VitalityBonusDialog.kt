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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.logic.BONUS_POINTS
import java.time.LocalDate

/**
 * The "Bonus things" window of the Vitality card (the ⭐ button beside the bonus row): every bonus thing with how often it is meant to come round — **− and + change the months between**, down to
 * "any day" (no schedule, like the gym) — a ✕ to take it away, and a row to add another with its emoji. Doing one earns [BONUS_POINTS] on that day and it is never required. (Window PC1.15.14; each
 * row PC1.15.14.n with − .1, + .2 and ✕ .3; the add row PC1.15.14.90 with its boxes .91 and .92 and the button .93; Close PC1.15.14.100.)
 */
@Composable
internal fun VitalityBonusDialog(vitality: VitalityStore, today: LocalDate, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var name by remember { mutableStateOf("") }
    var emoji by remember { mutableStateOf("⭐") }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⭐ Bonus things") },
        text = {
            Column(modifier = Modifier.devRef("1.15.14", "Bonus things window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Never required, never missed: each one you do adds +$BONUS_POINTS to that day. Tick it on any day with its button on the card.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (vitality.bonus.isEmpty()) Text("No bonus things yet — add one below.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                vitality.bonus.forEachIndexed { index, thing ->
                    val n = index + 1
                    Row(modifier = Modifier.fillMaxWidth().devRef("1.15.14.$n", "${thing.name} row"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${thing.emoji}  ${thing.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        RoundButton("−", enabled = thing.everyMonths > 0, modifier = Modifier.devRef("1.15.14.$n.1", "Less often")) { vitality.setEvery(thing.id, thing.everyMonths - 1, today) }
                        Text(everyText(thing.everyMonths), style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(96.dp), color = colors.onSurface)
                        RoundButton("+", enabled = thing.everyMonths < VitalityStore.MAX_BONUS_MONTHS, modifier = Modifier.devRef("1.15.14.$n.2", "More often")) { vitality.setEvery(thing.id, thing.everyMonths + 1, today) }
                        RoundButton("✕", enabled = true, modifier = Modifier.devRef("1.15.14.$n.3", "Take it away")) { vitality.removeBonus(thing.id) }
                    }
                }
                Spacer(Modifier.size(4.dp))
                Text("Add one", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = VitalityBlue)
                Row(modifier = Modifier.fillMaxWidth().devRef("1.15.14.90", "Add a bonus thing"), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(4) },
                        label = { Text("Emoji") },
                        singleLine = true,
                        modifier = Modifier.width(84.dp).devRef("1.15.14.91", "Emoji box"),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).devRef("1.15.14.92", "Name box"),
                    )
                    TextButton(
                        enabled = name.isNotBlank(),
                        onClick = { if (vitality.addBonus(name, emoji)) { name = ""; emoji = "⭐" } },
                        modifier = Modifier.devRef("1.15.14.93", "Add button"),
                    ) { Text("Add") }
                }
                Text("It starts with no schedule (any day); use + to make it come round every few months.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("1.15.14.100", "Close button")) { Text("Close") } },
    )
}

/** How often a bonus thing comes round, in words: "any day", "every month", "every 2 months". */
internal fun everyText(months: Int): String = when {
    months <= 0 -> "any day"
    months == 1 -> "every month"
    else -> "every $months months"
}

@Composable
private fun RoundButton(label: String, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 0.14f else 0.05f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.35f)) }
}
