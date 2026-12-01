package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.logic.ALWAYS_LEAD_DAYS
import com.example.a2desktop.logic.MAX_LEAD_DAYS
import com.example.a2desktop.logic.defaultLeadDays
import com.example.a2desktop.logic.recurringItems

/**
 * The ⏳ window on the Journal card: for each recurring thing, how many days before it is due it first shows in the Upcoming list (− and + change it, 0 to [MAX_LEAD_DAYS]). Until then it stays out of
 * the list; it then appears dimly, brightens each day and is at full strength on the day it is due. The first time the app runs the bed sheets are 2, the water change 3, the haircut 4 and anything
 * else 3; **Use the usual** puts every one back to that. Kept on this PC only.
 */
@Composable
internal fun JournalLeadDialog(store: DesktopStore, emojis: CalendarEmojiStore, onClose: () -> Unit) {
    val items = recurringItems(store.upcoming) { emojis.shownDue(it, store.today, store.workSchedule).date }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⏳ When do they show up?") },
        text = {
            Column(modifier = Modifier.devRef("1.4.14", "Show-up window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "A recurring thing stays out of the To do list until it is this many days from being due. Then it appears dimly, gets brighter every day, and is at full brightness on the day — after that it says how many days overdue it is. ∞ keeps it in the list all the time (dim until a week before it is due).",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (items.isEmpty()) Text("Nothing recurs yet — the things you repeat come from the phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                items.forEachIndexed { index, item ->
                    val lead = emojis.leadFor(item.title)
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            (emojis.displayFor(item.title).take(2).joinToString("").ifEmpty { "🔁" }) + "  " + item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        LeadButton("−", enabled = lead > 0, modifier = Modifier.devRef("1.4.14.${index + 1}.1", "${item.title}: fewer days")) { emojis.setLead(item.title, lead - 1) }
                        Text(
                            if (lead >= ALWAYS_LEAD_DAYS) "always" else if (lead == 1) "1 day" else "$lead days",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(64.dp).devRef("1.4.14.${index + 1}", "${item.title}: days before"),
                        )
                        LeadButton("+", enabled = lead < MAX_LEAD_DAYS, modifier = Modifier.devRef("1.4.14.${index + 1}.2", "${item.title}: more days")) { emojis.setLead(item.title, lead + 1) }
                        // ∞: always in the list (pressed again it goes back to the usual number of days).
                        Spacer(Modifier.width(4.dp))
                        LeadButton("∞", enabled = true, modifier = Modifier.devRef("1.4.14.${index + 1}.3", "${item.title}: always")) { emojis.setLead(item.title, if (lead >= ALWAYS_LEAD_DAYS) defaultLeadDays(item.title) else ALWAYS_LEAD_DAYS) }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { items.forEach { emojis.setLead(it.title, defaultLeadDays(it.title)) } }, modifier = Modifier.devRef("1.4.14.99", "Use the usual button")) {
                Text("Use the usual", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("1.4.14.100", "Close button")) { Text("Close") } },
    )
}

/** A − or + button for a number of days. */
@Composable
private fun LeadButton(label: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.04f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
    }
}
