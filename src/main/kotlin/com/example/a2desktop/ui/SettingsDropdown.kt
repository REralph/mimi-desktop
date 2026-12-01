package com.example.a2desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.CopyDataStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.StartupLaunch
import com.example.a2desktop.logic.ClipboardAccess
import com.example.a2desktop.logic.SystemClipboard

/**
 * The settings drop-down (PC0.10, 2026-11-26), opened by the ⚙ button (PC0.9) at the far right of the top bar. It drops from the right edge, **only as tall as its items need** (today two: Start with Windows, PC0.7, and
 * Copy data, PC0.10.1 — a drop-down of its own, added 2026-12-01; the Reference-mode button stays in the bar, not in here), with a neon tube round it, and opens with a short drop-down; a click anywhere else, or on the ⚙ again,
 * puts it away. More settings go in the list and the panel grows to hold them. [open] says whether it is showing.
 */
@Composable
internal fun SettingsDropdown(
    open: Boolean,
    startup: StartupLaunch,
    onClose: () -> Unit,
    // What Copy data copies (the habits and events the phone sent), the request its pencil edits and where the text goes. In-memory stand-ins unless the app passes the real ones.
    store: DesktopStore = remember { DesktopStore() },
    copyData: CopyDataStore = remember { CopyDataStore() },
    clipboard: ClipboardAccess = SystemClipboard,
) {
    val shape = RoundedCornerShape(16.dp)
    val none = remember { MutableInteractionSource() }
    // A click anywhere outside the panel puts it away (this catcher lies over the page only while the panel is open).
    if (open) Box(Modifier.fillMaxSize().clickable(interactionSource = none, indication = null, onClick = onClose))
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        AnimatedVisibility(
            visible = open,
            enter = expandVertically(expandFrom = Alignment.Top, animationSpec = tween(240, easing = FastOutSlowInEasing)) + fadeIn(tween(180)),
            exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(170)) + fadeOut(tween(120)),
            modifier = Modifier.padding(top = (NAV_BAR_DP - 4).dp, end = 10.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(288.dp)
                    // The whole panel is the section (PC0.10): it reports its place before anything is padded in.
                    .devRef("0.10", "Settings drop-down")
                    // The neon: a soft haze round the panel and a thin tube along its edge, in a cool blue-white.
                    .neonGlow(16.dp, color = NeonSettings)
                    .clip(shape)
                    .background(Color(0xF2101018))
                    .neonLine(16.dp, color = NeonSettings, core = NeonSettingsCore)
                    // Taps on the panel's own blank parts stay on the panel (they must not reach the catcher behind it).
                    .clickable(interactionSource = none, indication = null, onClick = {})
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("SETTINGS", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = NeonSettings.copy(alpha = 0.9f))
                Box(Modifier.fillMaxWidth().height(1.dp).background(NeonSettings.copy(alpha = 0.22f)))
                StartupRow(startup)
                Box(Modifier.fillMaxWidth().height(1.dp).background(NeonSettings.copy(alpha = 0.12f)))
                CopyDataSection(store, copyData, clipboard)
            }
        }
    }
}
