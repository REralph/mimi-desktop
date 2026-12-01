package com.example.a2desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.a2desktop.data.CopyDataStore
import com.example.a2desktop.data.DataSource
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.logic.ClipboardAccess
import com.example.a2desktop.logic.buildDataOnly
import com.example.a2desktop.logic.buildPromptWithData
import java.util.Locale
import kotlinx.coroutines.delay

/** What the line under the Copy data rows says for a few seconds after a press: [text], in the error colour when [ok] is false; [nonce] makes two presses in a row two different messages. */
private data class CopyNote(val text: String, val ok: Boolean, val nonce: Int)

/**
 * **Copy data** (PC0.10.1, 2026-12-01): a drop-down row of the SETTINGS panel ([SettingsDropdown]) — the PC's version of the phone's menu entry of the same name. It copies the habit data the phone sent, in the
 * shortest form (every habit's recorded dates on one line, then a line of figures per habit — see [buildDataOnly]), so it can be pasted to an AI. A click on the title opens it. Two rows:
 *  - **Copy with prompt and data** (PC0.10.2): the analysis instructions and the request (see the pencil), then the data. The **pencil** at its end (PC0.10.3) opens the request to edit; what is typed is kept as it is typed.
 *  - **Copy data** (PC0.10.4): the data alone, no prompt.
 * Either puts its text on the clipboard and says so under the rows (PC0.10.5), with how long the text is. With nothing from the phone yet there is nothing to copy, and it says that instead.
 */
@Composable
internal fun CopyDataSection(store: DesktopStore, copyData: CopyDataStore, clipboard: ClipboardAccess) {
    val colors = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<CopyNote?>(null) }
    var presses by remember { mutableStateOf(0) }
    // The line under the rows goes away by itself after a few seconds.
    LaunchedEffect(note) {
        if (note != null) {
            delay(3500)
            note = null
        }
    }

    fun copy(withPrompt: Boolean) {
        presses++
        if (store.source == DataSource.NONE) {
            note = CopyNote("Nothing to copy yet — the phone hasn't sent its data", ok = false, nonce = presses)
            return
        }
        val input = store.copyDataInput()
        val text = if (withPrompt) buildPromptWithData(input, copyData.prompt) else buildDataOnly(input)
        val done = clipboard.write(text)
        note = if (done) {
            CopyNote("Copied: " + (if (withPrompt) "the prompt and your data" else "your data") + " (" + String.format(Locale.ROOT, "%,d", text.length) + " characters)", ok = true, nonce = presses)
        } else {
            CopyNote("Couldn't reach the clipboard — try again", ok = false, nonce = presses)
        }
        AppLog.info("action", if (withPrompt) "copy data: with prompt copied" else "copy data: data copied")
    }

    val shape = RoundedCornerShape(8.dp)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().devRef("0.10.1", "Copy data (drop-down)").clip(shape).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Copy data", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = if (open) colors.primary else colors.onSurface)
                Text("Your habit data, ready to send", fontSize = 10.sp, color = colors.onSurfaceVariant)
            }
            Text(if (open) "▴" else "▾", fontSize = 12.sp, color = colors.onSurfaceVariant)
        }
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(tween(160)) + fadeIn(tween(160)),
            exit = shrinkVertically(tween(120)) + fadeOut(tween(120)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().clip(shape).background(Color.White.copy(alpha = 0.06f)).padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Copy with prompt and data",
                        fontSize = 12.sp,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f).devRef("0.10.2", "Copy with prompt and data").clickable { copy(withPrompt = true) }.padding(vertical = 8.dp),
                    )
                    EditButton("Edit the prompt", Modifier.devRef("0.10.3", "Edit the prompt (pencil)")) { editing = true; AppLog.info("action", "copy data: prompt window opened") }
                    Spacer(Modifier.width(2.dp))
                }
                Text(
                    "Copy data",
                    fontSize = 12.sp,
                    color = colors.onSurface,
                    modifier = Modifier.fillMaxWidth().devRef("0.10.4", "Copy data").clip(shape).background(Color.White.copy(alpha = 0.06f)).clickable { copy(withPrompt = false) }.padding(horizontal = 10.dp, vertical = 8.dp),
                )
                note?.let {
                    Text(
                        it.text,
                        fontSize = 10.sp,
                        color = if (it.ok) NeonSettings else colors.error,
                        modifier = Modifier.padding(horizontal = 4.dp).devRef("0.10.5", "Copy data message"),
                    )
                }
            }
        }
    }
    if (editing) EditPromptDialog(copyData, onClose = { editing = false })
}

/**
 * The window the pencil opens (PC0.10.6): the request that goes after "My specific request:" in "Copy with prompt and data" — what you want the AI to do with the data. The box (PC0.10.7) keeps what is
 * typed as it is typed, and Done (PC0.10.99) puts the window away; it works as the phone's Edit Prompt window does.
 */
@Composable
private fun EditPromptDialog(copyData: CopyDataStore, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Edit the prompt") },
        text = {
            Column(modifier = Modifier.devRef("0.10.6", "Edit the prompt window", window = true), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This is exactly what I want the AI to analyse.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = copyData.prompt,
                    onValueChange = { copyData.savePrompt(it) },
                    modifier = Modifier.fillMaxWidth().devRef("0.10.7", "Prompt box"),
                    minLines = 4,
                    maxLines = 10,
                    placeholder = { Text("e.g. Analyse how my habits and training are progressing this week. Tell me what is improving, what needs attention, and what I should do next.") },
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("0.10.99", "Done (edit the prompt)")) { Text("Done") } },
    )
}
