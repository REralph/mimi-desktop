package com.example.a2desktop.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.CardPrefsStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.logic.B6_PER_TABLET_MG
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.MAGNESIUM_PER_TABLET_MG
import com.example.a2desktop.logic.MAX_SOFTGEL_DAYS
import com.example.a2desktop.logic.ORGAN_CAPSULE_G
import com.example.a2desktop.logic.ORGAN_LABEL_CAPSULES
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.StripDose
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.VitaminMark
import com.example.a2desktop.logic.VitaminEntry
import com.example.a2desktop.logic.VitaminSettings
import com.example.a2desktop.logic.alongsideLine
import com.example.a2desktop.logic.combinedChecks
import com.example.a2desktop.logic.cardName
import com.example.a2desktop.logic.customDosesOn
import com.example.a2desktop.logic.dosePointsOf
import com.example.a2desktop.logic.dosesOn
import com.example.a2desktop.logic.mix
import com.example.a2desktop.logic.vitaminEntries
import com.example.a2desktop.logic.nextSoftgelDay
import com.example.a2desktop.logic.openSlot
import com.example.a2desktop.logic.softgelWeekdays
import com.example.a2desktop.logic.weeklyAverageVitaminD
import com.example.a2desktop.logic.weeklyAverageZinc
import com.example.a2desktop.theme.GlassCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.LaunchedEffect

private val vitaminDayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

/** The colour of the vitamin markers on the Calendar's days: outlined, so they can't be mistaken for the filled skin-care letters. */
internal val VitaminInk = Color(0xFFE6E6F0)

/** A small outlined code — "Zn" on a zinc day, "AA" on a training day — on the Calendar's days and in its legend. */
@Composable
internal fun VitaminChip(mark: VitaminMark, modifier: Modifier = Modifier, strength: Float = 1f) {
    Box(
        modifier = modifier
            .height(14.dp)
            .border(1.dp, VitaminInk.copy(alpha = 0.85f * strength), RoundedCornerShape(4.dp))
            .padding(horizontal = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(mark.code, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, color = VitaminInk.copy(alpha = strength), maxLines = 1, softWrap = false)
    }
}

private val zincDayFmt = DateTimeFormatter.ofPattern("EEE d MMM")

internal val GoodColor = Color(0xFF6FCF97)
private val CloseColor = Color(0xFFF2C94C)
internal val OverColor = Color(0xFFEB5757)

/**
 * The colour of a time of day's name on the Supplements card: morning a pale gold, midday (the afternoon) orange, evening a periwinkle blue, and around training
 * a teal — each different enough from the others to tell the parts of the day apart at a glance, and none of them the green of a ticked dose. (They once also
 * shaded the group behind the names; that was taken away, the coloured names stay.)
 */
internal fun Slot.tint(): Color = when (this) {
    Slot.MORNING -> Color(0xFFE9C46A)
    Slot.MIDDAY -> Color(0xFFF4A261)
    Slot.EVENING -> Color(0xFF7B9CFF)
    Slot.TRAINING -> Color(0xFF4FD1C5)
}

/** The neon green a ticked supplement's ✓ lights up in. */
internal val NeonGreen = Color(0xFF39FF14)

/** What a supplement's tick says when the pointer rests on it, by where that dose stands. */
private fun tickTip(state: DoseState): String = when (state) {
    DoseState.TAKEN -> "Taken — tap to take the tick back"
    DoseState.PRESUMED -> "Counted as taken (a day from before ticking began) — tap to tick it"
    DoseState.NOT_TAKEN -> "Not taken — tap if you did"
    else -> "Tap when you've taken it"
}

/**
 * The number after 1.8.1 in a supplement's tick label in developer mode. Each supplement has its own, so a new one has to be
 * given one here (the compiler insists) and the old ones keep theirs.
 */
private fun Supplement.tickNumber(): Int = when (this) {
    Supplement.VITAMIN_D3 -> 1
    Supplement.VITAMIN_D3_4000 -> 2
    Supplement.VITAMIN_K2 -> 3
    Supplement.CREATINE -> 4
    Supplement.BEEF_ORGANS -> 5
    Supplement.ZINC -> 6
    Supplement.MAGNESIUM_B6 -> 7
    Supplement.OMEGA_3 -> 8
    Supplement.AMINO_ACIDS -> 9
    Supplement.L_THEANINE_LEMON_BALM -> 10 // added after the amino acids (9), so it takes the next number
    Supplement.CLOVE -> 11
    Supplement.GARLIC -> 12
}

/** What a supplement's row says on the card: its name, and nothing about how much — how many to take is not shown. */
internal fun supplementRowText(entry: VitaminEntry): String = entry.supplement.short

/**
 * The Calendar's Supplements card (it was called Vitamins): what to take and when, for the day selected — by the time of day
 * (Morning, Midday, Evening, and Training for the amino acids), each by its name only, never how much — and where each is ticked off as it is
 * taken, today or late for an earlier day (a day still to come has no ticks). A tick means taken; from the day ticking began
 * (see [VitaminStore.tickFrom]) a supplement with no tick counts as not taken once its day has passed, and zinc is planned
 * again around a missed dose; the days before that keep counting as taken. Zinc is listed on the days it is scheduled, with its next
 * day below when it isn't. Only something over a published limit is called out; "More" opens the rest — the day's
 * amounts against the limits, the choices (zinc every day, magnesium tablets, how many days a week the 4,000 IU vitamin D
 * softgel, how many beef organ capsules) and the notes. [trainedDays] are the
 * days a workout was recorded (from the phone), which is when the amino acids are taken. Lives on this PC only — see
 * [VitaminStore].
 */
@Composable
fun VitaminsCard(
    vitamins: VitaminStore,
    today: LocalDate,
    selected: LocalDate,
    trainedDays: Set<LocalDate>,
    mine: CustomSupplementStore = remember { CustomSupplementStore() },
    // The points the user changed (by the name the card shows); a dose that isn't here is worth its usual points. Shown as a muted "+5" beside each name.
    points: Map<String, Int> = emptyMap(),
    // How the card is shown (full size always, or minimised with an arrow) — chosen in the settings window (the ⚙ here or on the Skin care card).
    prefs: CardPrefsStore = remember { CardPrefsStore(null, cardsStartExpanded()) },
    // What the settings window's Skin care part works on (the same store the Skin care card uses).
    skin: SkinCareStore = remember { SkinCareStore() },
    // Goes up by one each time the card should fold itself down (the month wheel came up between this card and the Skin care, 2026-11-29): the card then stays minimised until it is opened again.
    minimiseSignal: Int = 0,
) {
    val settings = vitamins.settings
    val zinc = remember(today, settings, vitamins.marks, vitamins.trackedFrom, vitamins.tickFrom) { vitamins.zincPlan(today) }
    val trained: Boolean? = if (selected <= today) selected in trainedDays else null
    val entries = remember(selected, today, settings, trained, zinc, vitamins.marks, vitamins.tickFrom) {
        vitaminEntries(selected, today, settings, trained, zinc, vitamins.marksOn(selected), vitamins.tickFrom)
    }
    // A day still to come can't be ticked: nothing is recorded for a dose that hasn't happened.
    val tickable = !selected.isAfter(today)
    // What the user added with the + button, on this day: each dose has its own tick and sits at its time of day beside the built-in ones.
    val myDoses = remember(selected, mine.items) { customDosesOn(mine.items, selected) }
    // The safety check counts what is scheduled (the tablets in the plan, and what was added), not what was ticked.
    val checks = remember(entries, mine.items, selected) { combinedChecks(entries.map { it.line }, mine.items, selected) }
    // Minimised (a row of names for the part of the day still to take) until the arrow is pressed, unless the settings say full size always.
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(minimiseSignal) { if (minimiseSignal > 0) opened = false }
    val expanded = prefs.fullSize || opened
    var showSettings by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<InfoTarget?>(null) }
    val colors = MaterialTheme.colorScheme

    GlassCard(modifier = Modifier.fillMaxWidth().animateContentSize().devRef("1.8", "Supplements card"), contentPadding = 14.dp) {
        CardTitle("💊 Supplements") {
            Text(
                if (selected == today) "TODAY" else selected.format(vitaminDayFmt),
                style = MaterialTheme.typography.labelSmall,
                color = colors.primary,
                fontWeight = FontWeight.Bold,
            )
            if (!prefs.fullSize) {
                ExpandToggle(expanded, if (expanded) "Fold the list down to one row" else "Show every supplement", modifier = Modifier.padding(start = 8.dp).devRef("1.8.12", "Supplements expand button")) { opened = !opened }
            }
            // THE settings button — the same gear as on the Skin care card (it was a "+" that added a supplement; adding is in the settings window now).
            CardSettingsButton("Settings — how the cards show, the supplements, and your skin care products", Modifier.padding(start = 8.dp).devRef("1.8.6", "Supplements settings button")) {
                showSettings = true
                AppLog.info("action", "supplements settings window opened")
            }
        }

        if (expanded) Column(modifier = Modifier.fillMaxWidth().devRef("1.8.1", "What to take and when"), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Slot.entries.forEach { slot ->
                val inSlot = entries.filter { it.supplement.slot == slot && it.state.isOnTheDay }
                val myInSlot = myDoses.filter { it.slot == slot }
                if (inSlot.isNotEmpty() || myInSlot.isNotEmpty()) {
                    // Each part of the day has its name in its own colour (nothing behind the group), so morning, afternoon and evening are told apart at a glance.
                    Row(
                        modifier = Modifier.fillMaxWidth().devRef("1.8.11.${slot.ordinal + 1}", "${slot.label.substringBefore(',')} group"),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            slot.label.substringBefore(',').uppercase(Locale.ROOT),
                            style = MaterialTheme.typography.labelSmall,
                            color = slot.tint(),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.width(72.dp).padding(top = 5.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            inSlot.forEach { entry ->
                                val notTaken = entry.state == DoseState.NOT_TAKEN
                                SupplementRow(
                                    name = supplementRowText(entry),
                                    dim = notTaken,
                                    infoTip = "Why take ${entry.supplement.short}? What it does",
                                    infoRef = "1.8.7.${entry.supplement.tickNumber()}",
                                    infoName = "${entry.supplement.short} info button",
                                    onInfo = { info = infoTargetFor(entry.supplement); AppLog.info("action", "supplement info opened") },
                                    extra = mine.alongsideOf(CustomSupplementStore.noteKey(entry.supplement)).ifBlank { entry.supplement.mix },
                                    points = dosePointsOf(entry.supplement.short, points),
                                    pointsRef = "1.8.14.${entry.supplement.tickNumber()}",
                                ) {
                                    if (tickable) {
                                        NeonTick(
                                            done = entry.state == DoseState.TAKEN,
                                            presumed = entry.state == DoseState.PRESUMED,
                                            tip = tickTip(entry.state),
                                            modifier = Modifier.devRef("1.8.1.${entry.supplement.tickNumber()}", "${entry.supplement.short} tick"),
                                        ) { vitamins.setMark(selected, entry.supplement, if (entry.state == DoseState.TAKEN) null else true) }
                                    }
                                }
                            }
                            // What was added with the + button: a tick for each dose, and its own "!".
                            myInSlot.forEach { dose ->
                                val state = mine.stateOf(selected, today, dose)
                                val number = addedRefNumber(dose.supplement.id)
                                val doseRef = if (dose.index == 0) "$number" else "$number.${dose.index}"
                                SupplementRow(
                                    name = dose.rowText,
                                    dim = state == DoseState.NOT_TAKEN,
                                    infoTip = "Why take ${dose.supplement.name}? What it does",
                                    infoRef = "1.8.7.$number",
                                    infoName = "${dose.supplement.name} info button",
                                    onInfo = { info = infoTargetFor(dose.supplement); AppLog.info("action", "supplement info opened") },
                                    extra = mine.alongsideOf(CustomSupplementStore.noteKey(dose.supplement.id)),
                                    points = dosePointsOf(cardName(dose.supplement.name), points),
                                    pointsRef = "1.8.14.$doseRef",
                                ) {
                                    if (tickable) {
                                        NeonTick(
                                            done = state == DoseState.TAKEN,
                                            presumed = false,
                                            tip = tickTip(state),
                                            modifier = Modifier.devRef("1.8.1.$doseRef", "${dose.rowText} tick"),
                                        ) { mine.setTaken(selected, dose, state != DoseState.TAKEN) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // The built-in tablets and what was added with +, each as a name to press, for the part of the day that still has something to take.
            val items = buildList {
                entries.filter { it.state.isOnTheDay }.forEach { entry ->
                    add(StripItem(entry.supplement.slot, supplementRowText(entry), entry.state, "1.8.13.${entry.supplement.tickNumber()}", dosePointsOf(entry.supplement.short, points)) { vitamins.setMark(selected, entry.supplement, if (entry.state == DoseState.TAKEN) null else true) })
                }
                myDoses.forEach { dose ->
                    val state = mine.stateOf(selected, today, dose)
                    val number = addedRefNumber(dose.supplement.id)
                    add(StripItem(dose.slot, dose.rowText, state, "1.8.13.$number" + if (dose.index == 0) "" else ".${dose.index}", dosePointsOf(cardName(dose.supplement.name), points)) { mine.setTaken(selected, dose, state != DoseState.TAKEN) })
                }
            }
            val shownSlot = openSlot(items.map { StripDose(it.slot, it.state) })
            SupplementStrip(shownSlot, items.filter { it.slot == shownSlot }, tickable)
        }

        vitamins.problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error, modifier = Modifier.padding(top = 6.dp)) }
        // Something added with + that the phone didn't take (it said no, or couldn't be asked): kept here, and said so.
        mine.problem?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.error, modifier = Modifier.padding(top = 6.dp)) }
    }

    // The settings window (the ⚙ above, or the one on the Skin care card). The "over the limit" warning and the safety check that used to be under this card are in the Vitality card's More information.
    CardSettings(open = showSettings, startTab = CardSettingsTab.SUPPLEMENTS, prefs = prefs, vitamins = vitamins, mine = mine, skin = skin, today = today, onClose = { showSettings = false })
    info?.let { target -> SupplementInfoDialog(target, mine, checks, onClose = { info = null }) }
}

/** The no-break space: a line is never wrapped at it. */
private val NO_BREAK_SPACE = 160.toChar().toString()

/**
 * The number an added supplement's badges carry in Reference mode: 100 + n for the one this PC called "c<n>" (as always), 200 + n for one the phone added ("p<n>"), so no two share a badge. Any other id is 100 + 0.
 */
internal fun addedRefNumber(id: String): Int = (if (id.startsWith("p")) 200 else 100) + (id.drop(1).toIntOrNull() ?: 0)

/** A name for the card with each number held to its unit ("4,000 IU", "25 mg"), so a long name that wraps never leaves "IU" alone on the next line. */
internal fun keepUnitsTogether(name: String): String = name.replace(Regex("(\\d) (IU|mg|µg|g)\\b"), "$1" + NO_BREAK_SPACE + "$2")

/**
 * One supplement's row on the card: its name at the left (a long one wraps rather than squeezing what is beside it), then the "!" and, when the day can be ticked,
 * the ✓ ([tick]) at the right end — so the "!" sits between the name and the tick. [extra] is what it is taken WITH (the creatine's morning shot ...): a small
 * dim line under the name (see [alongsideLine]: "with ..." or a labelled line as written), nothing when blank.
 */
@Composable
private fun SupplementRow(name: String, dim: Boolean, infoTip: String, infoRef: String, infoName: String, onInfo: () -> Unit, extra: String = "", points: Int? = null, pointsRef: String = "", tick: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                keepUnitsTogether(name),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (dim) colors.onSurfaceVariant else colors.onSurface,
            )
            if (extra.isNotBlank()) Text(alongsideLine(extra), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        if (points != null) PointsTag(points, Modifier.devRef(pointsRef, "$name points"))
        InfoButton(tip = infoTip, modifier = Modifier.devRef(infoRef, infoName), onClick = onInfo)
        tick()
    }
}

/**
 * THE tick of the app — the default for anything that needs a tick (the Supplements card, the Skin care card's evenings since 2026-11-21, and the Journal's Upcoming list since 2026-11-25): just a ✓, with no circle or fill round it — a dim white one until the dose is taken, then it lights up neon green with a soft glow. [presumed]
 * (counted as taken because the day is from before ticking began, but never ticked) is a plain softer green ✓ with no glow. Pressing it ticks the dose, or takes the tick back.
 * The ✓ is drawn as strokes, so it looks the same whatever fonts the PC has; the pressable area is the same 24 dp square the round tick had.
 */
@Composable
internal fun NeonTick(done: Boolean, presumed: Boolean, tip: String, modifier: Modifier = Modifier, small: Boolean = false, onClick: () -> Unit) {
    Tip(tip) {
        Box(
            modifier = modifier
                .size(TICK_BUTTON_DP.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            // [small] draws the ✓ at 12 dp instead of 15 (the pressable 24 dp square is the same, so the ticks stay in a straight line).
            NeonCheck(done = done, presumed = presumed, size = if (small) 12.dp else 15.dp)
        }
    }
}

/** How long the ✓ takes to draw itself when it is ticked (and to fade out when it is taken back), in milliseconds. */
internal const val TICK_ANIMATION_MS = 260

/**
 * The ✓ itself: a dim white one while it is not ticked (a soft green one if it is only presumed), and, once ticked, the neon green one with its glow — which DRAWS ITSELF in, stroke by stroke, over [TICK_ANIMATION_MS] ms when the
 * tick is made (and runs back out when it is taken back). A ✓ that is already ticked when it first appears is simply there. Drawn as strokes, so it looks the same whatever fonts the PC has.
 */
@Composable
internal fun NeonCheck(done: Boolean, presumed: Boolean, size: Dp, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState(if (done) 1f else 0f, tween(TICK_ANIMATION_MS, easing = FastOutSlowInEasing), label = "tick")
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val check = Path().apply { moveTo(w * 0.05f, h * 0.55f); lineTo(w * 0.38f, h * 0.88f); lineTo(w * 0.95f, h * 0.15f) }
        fun line(path: Path, color: Color, width: Float) = drawPath(path, color, style = Stroke(width = width.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        // Underneath: what it is until it is ticked.
        if (progress < 1f) line(check, if (presumed) GoodColor.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.32f), 2f)
        if (progress > 0f) {
            val drawn = Path().also { target -> PathMeasure().also { it.setPath(check, false); it.getSegment(0f, it.length * progress, target, true) } }
            // The glow: wider and wider strokes, fainter and fainter, under the bright core.
            line(drawn, NeonGreen.copy(alpha = 0.10f), 8f)
            line(drawn, NeonGreen.copy(alpha = 0.18f), 5.5f)
            line(drawn, NeonGreen.copy(alpha = 0.32f), 3.8f)
            line(drawn, NeonGreen, 2.2f)
        }
    }
}

/** One dose on the minimised row: the part of the day it is taken in, its name, where it stands, the Reference-mode number of its button and what pressing it does. */
internal data class StripItem(val slot: Slot, val name: String, val state: DoseState, val ref: String, val points: Int? = null, val onToggle: () -> Unit)

/** A points figure as text: "+5" for what is earned, "−15" (a real minus sign) for what a bad habit costs, "0" for something that isn't scored. */
internal fun pointsText(points: Int): String = when {
    points < 0 -> "−${-points}"
    points == 0 -> "0"
    else -> "+$points"
}

/** The points something is worth, as a small muted "+5" beside (or under) it — for a dose, earned only when it is taken, never twice; for a bad habit a red-tinted "−15". */
@Composable
internal fun PointsTag(points: Int, modifier: Modifier = Modifier) {
    Text(pointsText(points), style = MaterialTheme.typography.labelSmall, color = if (points < 0) OverColor.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), maxLines = 1, softWrap = false, modifier = modifier)
}

/**
 * The minimised Supplements card (PC1.8.13): the name of the part of the day that still has something to take (morning first; it stays until its doses are ticked, then the row moves on to midday and the evening) and its
 * doses as names to press — pressing one ticks it with the ✓ drawing itself in. A row too long for the card scrolls sideways. A day still to come shows the names without ticks.
 */
@Composable
private fun SupplementStrip(slot: Slot?, items: List<StripItem>, tickable: Boolean) {
    val colors = MaterialTheme.colorScheme
    if (slot == null) {
        Text("Nothing to take on this day", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.devRef("1.8.13", "Supplement row"))
        return
    }
    Row(modifier = Modifier.fillMaxWidth().devRef("1.8.13", "Supplement row"), verticalAlignment = Alignment.CenterVertically) {
        Text(
            slot.label.substringBefore(',').uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = slot.tint(),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(end = 10.dp),
        )
        Row(modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { SupplementChip(it, tickable) }
        }
    }
}

@Composable
private fun SupplementChip(item: StripItem, tickable: Boolean) {
    val colors = MaterialTheme.colorScheme
    val taken = item.state == DoseState.TAKEN
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (taken) NeonGreen.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.07f))
            .border(1.dp, if (taken) NeonGreen.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.12f), shape)
            .then(if (tickable) Modifier.clickable(onClick = item.onToggle) else Modifier)
            .padding(start = 10.dp, end = if (tickable) 6.dp else 10.dp, top = 4.dp, bottom = 4.dp)
            .devRef(item.ref, "${item.name} button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            keepUnitsTogether(item.name),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (item.state == DoseState.NOT_TAKEN) colors.onSurfaceVariant else colors.onSurface,
            maxLines = 1,
            softWrap = false,
        )
        item.points?.let { PointsTag(it) }
        if (tickable) NeonCheck(done = taken, presumed = item.state == DoseState.PRESUMED, size = 14.dp)
    }
}

/** The "!" between a supplement's name and its tick — just the mark, no circle round it: pressing it opens the popup that says what the supplement is for. */
@Composable
internal fun InfoButton(tip: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Tip(tip) {
        Box(
            modifier = modifier
                .width(14.dp)
                .height(TICK_BUTTON_DP.dp)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Text("!", fontSize = 14.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, color = ink) }
    }
}

/** The choices: zinc every day (off), how many magnesium + B6 tablets, the 4,000 IU softgel days and the beef organ capsules. */
@Composable
internal fun Choices(vitamins: VitaminStore, settings: VitaminSettings, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Your choices", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Zinc every day", style = MaterialTheme.typography.bodySmall)
                Text(
                    if (settings.zincEveryDay) "On: 25 mg every day — the full NHS limit every day, with nothing spare for food."
                    else "Off: three a week, never back to back — and the plan moves if you miss one.",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (settings.zincEveryDay) CloseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = settings.zincEveryDay, onCheckedChange = { vitamins.setZincEveryDay(it) }, modifier = Modifier.scale(0.8f))
        }
        StepperRow(
            title = "Magnesium + B6 tablets a day",
            detail = "${settings.tablets} = ${"%.0f".format(Locale.ROOT, settings.tablets * MAGNESIUM_PER_TABLET_MG)} mg magnesium + ${"%.1f".format(Locale.ROOT, settings.tablets * B6_PER_TABLET_MG)} mg B6" +
                if (settings.tablets == 3) " — the UK label dose" else "",
            detailColor = if (settings.tablets * B6_PER_TABLET_MG > 10.0) OverColor else MaterialTheme.colorScheme.onSurfaceVariant,
            value = settings.tablets,
            range = 1..3,
            onChange = { vitamins.setMagnesiumTablets(it) },
        )
        val days = settings.softgelDaysPerWeek
        val weekdays = softgelWeekdays(days).sortedBy { it.value }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.UK) }
        StepperRow(
            title = "Vitamin D 4,000 IU softgel days a week",
            detail = "$days ($weekdays), October to March: the softgel instead of the 10 µg tablet, about ${"%.0f".format(Locale.ROOT, weeklyAverageVitaminD(settings) * 40.0)} IU a day on average. Each of those days is the whole NHS limit.",
            detailColor = MaterialTheme.colorScheme.onSurfaceVariant,
            value = days,
            range = 1..MAX_SOFTGEL_DAYS,
            onChange = { vitamins.setSoftgelDays(it) },
            modifier = Modifier.devRef("1.8.4.1", "4,000 IU softgel days"),
        )
        StepperRow(
            title = "Beef organ capsules a day",
            detail = "${settings.organs} = ${"%.1f".format(Locale.ROOT, settings.organs * ORGAN_CAPSULE_G)} g" +
                if (settings.organs == ORGAN_LABEL_CAPSULES) " — the label serving" else " (the label serving is $ORGAN_LABEL_CAPSULES)",
            detailColor = MaterialTheme.colorScheme.onSurfaceVariant,
            value = settings.organs,
            range = 1..ORGAN_LABEL_CAPSULES,
            onChange = { vitamins.setOrganCapsules(it) },
            modifier = Modifier.devRef("1.8.4.2", "Beef organ capsules"),
        )
    }
}

/** A choice with a − and a + around its number: [title], what it comes to ([detail]), and the value kept within [range]. */
@Composable
private fun StepperRow(title: String, detail: String, detailColor: Color, value: Int, range: IntRange, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodySmall)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = detailColor)
        }
        StepperButton("−", enabled = value > range.first) { onChange(value - 1) }
        Text("$value", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        StepperButton("+", enabled = value < range.last) { onChange(value + 1) }
    }
}

@Composable
private fun StepperButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = if (enabled) 0.12f else 0.04f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
    }
}
