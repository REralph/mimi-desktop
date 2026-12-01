package com.example.a2desktop.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.theme.GlassCard

@Composable
fun Dot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(color, CircleShape))
}

/** The gap, in dp, between a page header's title and its controls when they sit side by side. */
internal const val HEADER_GAP_DP = 12

/** The biggest the title may be (in sp) when the controls have been moved under it: a little smaller than beside them, to save room. */
internal const val HEADER_STACKED_TITLE_MAX_SP = 24f

/** The smallest the title is ever made (in sp) to fit its line. */
internal const val HEADER_MIN_TITLE_SP = 14f

/** Whether a header's title (at [titleWidth]) and its controls (at [actionsWidth]) fit side by side with [gap] between them in [maxWidth]. No controls always fit. */
internal fun headerFitsBeside(titleWidth: Int, actionsWidth: Int, gap: Int, maxWidth: Int): Boolean =
    actionsWidth == 0 || titleWidth + gap + actionsWidth <= maxWidth

/** The biggest size from [maxSp] down to [minSp] (in steps of 1 sp) at which the title — [widthAt] says how wide it is at a size — fits in [available]; [minSp] if none does. */
internal fun fitTitleSp(widthAt: (Float) -> Int, available: Int, maxSp: Float, minSp: Float): Float {
    var size = maxSp
    while (size > minSp && widthAt(size) > available) size -= 1f
    return maxOf(size, minSp)
}

/**
 * Page title row: big title + a quiet subtitle, with optional controls pushed to the right. With [onTitleClick] the
 * title itself is a button (the Calendar's month name opens the year, as it does on the phone).
 *
 * When the title and the controls don't fit side by side — the Calendar's middle column in a narrow window, where "November 2026" used to be squeezed into a
 * strip of one letter a line — the controls drop onto a line of their own under the title and subtitle, and the title takes the whole width, made smaller
 * (never under [HEADER_MIN_TITLE_SP]) if it still doesn't fit.
 *
 * With [fitBesideControls] (the Calendar's long date heading, 2026-11-27: "Friday 27th November (11) 2026") a title too wide to sit beside the controls at full size is first made
 * SMALLER (down to [HEADER_MIN_TITLE_SP]) so that it can stay beside them, and the header keeps the height it has with a full-size title, so nothing under it moves; only when it cannot
 * fit even then do the controls drop under it, as above.
 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onTitleClick: (() -> Unit)? = null,
    fitBesideControls: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val measurer = rememberTextMeasurer()
    val base = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold)
    val subtitleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val subtitleStyle = MaterialTheme.typography.bodyMedium
    SubcomposeLayout(modifier = modifier.fillMaxWidth()) { constraints ->
        val maxWidth = constraints.maxWidth
        val controls = subcompose("controls") { Row(verticalAlignment = Alignment.CenterVertically) { actions() } }.map { it.measure(Constraints()) }
        val controlsWidth = controls.maxOfOrNull { it.width } ?: 0
        val controlsHeight = controls.maxOfOrNull { it.height } ?: 0
        val gap = HEADER_GAP_DP.dp.roundToPx()
        val baseSp = if (base.fontSize.isSp) base.fontSize.value else 28f
        fun widthAt(sp: Float): Int = measurer.measure(title, base.copy(fontSize = sp.sp), maxLines = 1, softWrap = false).size.width
        val besideRoom = (maxWidth - controlsWidth - if (controlsWidth > 0) gap else 0).coerceAtLeast(0)
        val besideSp = if (fitBesideControls && controlsWidth > 0) fitTitleSp(::widthAt, besideRoom, baseSp, HEADER_MIN_TITLE_SP) else baseSp
        val beside = headerFitsBeside(widthAt(besideSp), controlsWidth, gap, maxWidth)
        val titleSp = if (beside) besideSp else fitTitleSp(::widthAt, maxWidth, minOf(baseSp, HEADER_STACKED_TITLE_MAX_SP), HEADER_MIN_TITLE_SP)
        val titleWidth = if (beside) (maxWidth - controlsWidth - if (controlsWidth > 0) gap else 0).coerceAtLeast(0) else maxWidth
        val heading = subcompose("heading") {
            Column {
                Text(
                    title,
                    style = base.copy(fontSize = titleSp.sp),
                    modifier = if (onTitleClick == null) {
                        Modifier
                    } else {
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onTitleClick).pointerHoverIcon(PointerIcon.Hand)
                    },
                )
                if (subtitle != null) Text(subtitle, style = subtitleStyle, color = subtitleColor)
            }
        }.map { it.measure(Constraints(maxWidth = titleWidth)) }
        val headingHeight = heading.maxOfOrNull { it.height } ?: 0
        // A title made smaller to stay beside the controls leaves the header as tall as it is with a full-size one (a one-line title and the subtitle), so the page under it does not move.
        val fullSizeHeight = if (beside && titleSp < baseSp) {
            subcompose("fullSize") {
                Column {
                    Text("Mg", style = base.copy(fontSize = baseSp.sp), maxLines = 1)
                    if (subtitle != null) Text(subtitle, style = subtitleStyle, maxLines = 1)
                }
            }.maxOfOrNull { it.measure(Constraints()).height } ?: 0
        } else {
            0
        }
        val stackGap = if (controlsWidth > 0) 4.dp.roundToPx() else 0
        val height = if (beside) maxOf(headingHeight, controlsHeight, fullSizeHeight) else headingHeight + stackGap + controlsHeight
        layout(maxWidth, height) {
            if (beside) {
                heading.forEach { it.placeRelative(0, (height - it.height) / 2) }
                controls.forEach { it.placeRelative(maxWidth - it.width, (height - it.height) / 2) }
            } else {
                heading.forEach { it.placeRelative(0, 0) }
                controls.forEach { it.placeRelative(0, headingHeight + stackGap) }
            }
        }
    }
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier = modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        trailing()
    }
}

@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier, contentPadding = 14.dp) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A vertically scrolling column with a visible desktop scrollbar. */
@Composable
fun ScrollColumn(
    modifier: Modifier = Modifier,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state = rememberScrollState()
    Box(modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(state).padding(end = 12.dp),
            verticalArrangement = verticalArrangement,
            content = content,
        )
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(state),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )
    }
}
