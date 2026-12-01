package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import com.example.a2desktop.logic.*
import java.time.LocalDate

// The Vitality card's newer pieces (2026-12-01), the same file on the phone and the desktop apart from the package and import lines (each app has its own PanelRef.kt that gives them their Reference-mode numbers):
//  * DayStatusBlock: the day selected on the Calendar: its points, and what earned and lost them ("clicking different dates should change the Vitality status to show what that day was");
//  * ScoreTiles: the points gathered Today (out of 100), in 3 days (out of 300) and in 7 days (out of 700), and a fourth for a longer stretch;
//  * NextPanel: what has not been taken lately, what is needed now and what to change, in one place;
//  * CompanionWithRelatives: the small "a week ago" him at the top left of the companion and the small "could be" him at the bottom right.
// Plain Compose and Material3, so the desktop project can draw the phone's copy at phone size in its tests.

private val PanelGold = Color(0xFFF2C94C)

/** The size of the two small portraits beside the companion. */
internal const val MINI_MOOD_DP = 32

// ---- the selected day ----

/**
 * The block above the card's other figures that says what the day selected on the Calendar was ([day] is the record's entry for [date], null before the record began): its heading, the points it banked and fell short of,
 * then each thing that earned points (green) or lost them (red). [upTo] is the score the record had added up to by then. [refBase] is "1.15" on the desktop and "0.33" on the phone (this block is .30).
 */
@Composable
internal fun DayStatusBlock(day: DayVitality?, date: LocalDate, today: LocalDate, upTo: Int?, refBase: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val cell = day?.cellPoints()
    val lines = remember(day, date, today) { statusLines(day, date, today) }
    Column(modifier = modifier.fillMaxWidth().padding(bottom = 10.dp).panelRef("$refBase.30", "Selected day"), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(statusHeading(date, today), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (cell != null) {
                Text("+${cell.plus}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NeonGreen, maxLines = 1, softWrap = false, modifier = Modifier.panelRef("$refBase.30.2", "Points the day banked"))
                if (cell.minus > 0) Text("−${cell.minus}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DamageRed, maxLines = 1, softWrap = false, modifier = Modifier.padding(start = 8.dp).panelRef("$refBase.30.3", "Points the day fell short"))
            }
        }
        lines.forEach { line ->
            Text(
                line.text,
                style = MaterialTheme.typography.labelSmall,
                color = when (line.tone) {
                    StatusTone.GAIN -> NeonGreen.copy(alpha = 0.85f)
                    StatusTone.LOSS -> DamageRed
                    StatusTone.NEUTRAL -> colors.onSurfaceVariant
                },
            )
        }
        if (upTo != null && day?.hasRecord == true) {
            Text("Score up to this day: ${scoreText(upTo)} points", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.padding(top = 2.dp).panelRef("$refBase.30.1", "Score up to this day"))
        }
    }
}

// ---- the tiles ----

/** The longer stretches the fourth tile goes through when it is pressed. */
internal val LONGER_PERIODS: List<VitalityPeriod> = listOf(VitalityPeriod.MONTH, VitalityPeriod.THREE_MONTHS, VitalityPeriod.ALL)

/** The stretch the fourth tile shows: the one chosen if it is a longer one, else a month. */
internal fun longerPeriod(chosen: VitalityPeriod): VitalityPeriod = if (chosen in LONGER_PERIODS) chosen else VitalityPeriod.MONTH

/** The longer stretch after [current] (a month, 3 months, all, and round again). */
internal fun nextLonger(current: VitalityPeriod): VitalityPeriod = LONGER_PERIODS[(LONGER_PERIODS.indexOf(current) + 1).mod(LONGER_PERIODS.size)]

/**
 * The points gathered, as tiles: Today (out of 100, with what it can still earn), the last 3 days (out of 300), the last 7 (out of 700) and a fourth that goes through a month, 3 months and everything since the record began
 * when it is pressed. Each says how much it could have been, with a thin bar. Tile n is [refBase].31.n.
 */
@Composable
internal fun ScoreTiles(record: List<DayVitality>, longer: VitalityPeriod, onLonger: (VitalityPeriod) -> Unit, refBase: String, modifier: Modifier = Modifier) {
    val periods = listOf(VitalityPeriod.DAY, VitalityPeriod.THREE_DAYS, VitalityPeriod.WEEK, longer)
    val scores = remember(record, longer) { periods.map { periodScore(record, it) } }
    Row(modifier = modifier.fillMaxWidth().padding(top = 10.dp).panelRef("$refBase.31", "Score tiles"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        scores.forEachIndexed { i, ps ->
            val pressable = i == periods.lastIndex
            ScoreTile(
                label = when (ps.period) {
                    VitalityPeriod.DAY -> "Today"
                    VitalityPeriod.THREE_DAYS -> "3 days"
                    VitalityPeriod.WEEK -> "7 days"
                    else -> ps.period.label
                },
                score = ps,
                hint = when {
                    pressable -> "tap: next"
                    ps.period == VitalityPeriod.DAY && ps.toEarn > 0 -> "${ps.toEarn} to earn"
                    else -> null
                },
                modifier = Modifier
                    .weight(1f)
                    .then(if (pressable) Modifier.clip(RoundedCornerShape(10.dp)).clickable { onLonger(nextLonger(longer)) } else Modifier)
                    .panelRef("$refBase.31.${i + 1}", "Score: ${ps.period.label}"),
            )
        }
    }
}

@Composable
private fun ScoreTile(label: String, score: PeriodScore, hint: String?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val fraction = if (score.possible == 0) 0f else (score.gathered.toFloat() / score.possible).coerceIn(0f, 1f)
    Column(modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 7.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, softWrap = false)
        Text(if (score.possible == 0) "—" else scoreText(score.gathered), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = VitalityBlue, maxLines = 1, softWrap = false)
        Text(if (score.possible == 0) "no record" else "of ${scoreText(score.possible)}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.8f), maxLines = 1, softWrap = false)
        Box(modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.08f))) {
            Box(modifier = Modifier.fillMaxWidth(fraction.coerceAtLeast(0.02f)).height(3.dp).background(VitalityBlue, RoundedCornerShape(2.dp)))
        }
        if (hint != null) Text(hint, fontSize = 9.sp, lineHeight = 10.sp, color = colors.onSurfaceVariant.copy(alpha = 0.65f), maxLines = 1, softWrap = false)
    }
}

// ---- to do next ----

/**
 * What to do next, in one place instead of scattered lines: what has NOT BEEN TAKEN lately (the doses missed most, as small red tags), what is NEEDED NOW (the recurring things such as the water change, the doses still to take,
 * tonight's skin care, the bonus things) and WHAT TO CHANGE (the biggest things the week lost: start these, stop those, with the points a week each would give back and where that would put him). [needsLimit] and
 * [changesLimit] are how many of each the short version lists. The sections are [refBase].32.1, .2 and .3.
 */
@Composable
internal fun NextPanel(
    skipped: List<Pair<String, Int>>,
    needs: List<Need>,
    projection: WeekProjection?,
    refBase: String,
    modifier: Modifier = Modifier,
    needsLimit: Int = 8,
    changesLimit: Int = 3,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth().padding(top = 12.dp).panelRef("$refBase.32", "To do next"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PanelSection("⏳ Not taken lately", "$refBase.32.1", "Not taken lately") {
            if (skipped.isEmpty()) Text("✅ Nothing skipped", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant) else SkippedTags(skipped)
        }
        PanelSection("📌 Needed now", "$refBase.32.2", "Needed now") {
            if (needs.isEmpty()) {
                Text("✅ Nothing needed right now", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            } else {
                needs.take(needsLimit).forEach { need ->
                    Text(
                        need.text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (need.urgent) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            need.urgent -> DamageRed
                            need.kind == NeedKind.BONUS -> PanelGold
                            else -> colors.onSurface
                        },
                    )
                }
                if (needs.size > needsLimit) Text("…and ${needs.size - needsLimit} more", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
        PanelSection("🔧 What to change", "$refBase.32.3", "What to change") {
            if (projection == null) {
                Text("✅ Nothing to change — keep it up", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            } else {
                projection.changes.take(changesLimit).forEach { change ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            (if (change.kind == ChangeKind.STOP) "Stop " else "Take ") + change.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (change.kind == ChangeKind.STOP) DamageRed else colors.onSurface,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text("+${change.points} a week", style = MaterialTheme.typography.labelSmall, color = NeonGreen.copy(alpha = 0.85f), maxLines = 1, softWrap = false)
                    }
                }
                Text(
                    "→ about ${projection.average} a day: ${projection.band.emoji} ${projection.band.label}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = VitalityBlue,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun PanelSection(title: String, id: String, name: String, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().panelRef(id, name), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SkippedTags(skipped: List<Pair<String, Int>>) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        skipped.forEach { (name, times) ->
            Text(
                "$name ×$times",
                style = MaterialTheme.typography.labelSmall,
                color = DamageRed,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).border(1.dp, DamageRed.copy(alpha = 0.55f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
    }
}

// ---- the small portraits ----

/**
 * The companion's picture with two small portraits of him in its corners (2026-12-01): at the top left how he was a week ago ([past]; nothing when there is no week to look back on) and at the bottom right how he COULD be
 * ([future]: the week with the biggest losses put right, see projectWeek). [content] is the companion himself, COMPANION_DP square.
 */
@Composable
internal fun CompanionWithRelatives(past: VitalityBand?, future: WeekProjection?, refBase: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier = modifier.size(COMPANION_DP.dp)) {
        content()
        if (past != null) MiniMood(past, "week ago", Modifier.align(Alignment.TopStart).panelRef("$refBase.33", "How I was a week ago"))
        if (future != null) MiniMood(future.band, "could be", Modifier.align(Alignment.BottomEnd).panelRef("$refBase.34", "How I could be"))
    }
}

@Composable
private fun MiniMood(band: VitalityBand, caption: String, modifier: Modifier = Modifier) {
    val poses = LocalPoseLibrary.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(MINI_MOOD_DP.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.32f)), contentAlignment = Alignment.Center) {
            if (poses != null) PoseAvatar(library = poses, band = band, charged = false, damage = 0, animate = false, size = MINI_MOOD_DP.dp) else Text(band.emoji, fontSize = 18.sp)
        }
        Text(caption, fontSize = 8.sp, lineHeight = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
}
