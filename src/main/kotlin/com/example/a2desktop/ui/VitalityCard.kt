package com.example.a2desktop.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.VitalityLevel
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.logic.BAD_HABIT_DAMAGE
import com.example.a2desktop.logic.BLUE_DAY_SCORE
import com.example.a2desktop.logic.BONUS_POINTS
import com.example.a2desktop.logic.BonusNeed
import com.example.a2desktop.logic.ChoreOutcome
import com.example.a2desktop.logic.CheckLine
import com.example.a2desktop.logic.ChoreTick
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.DayRoutine
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.GYM_POWER_UP
import com.example.a2desktop.logic.LOW_DISCLAIMER
import com.example.a2desktop.logic.LOW_WINDOW_DAYS
import com.example.a2desktop.logic.LowSection
import com.example.a2desktop.logic.Need
import com.example.a2desktop.logic.NeedKind
import com.example.a2desktop.logic.RecurringNeed
import com.example.a2desktop.logic.SquareTone
import com.example.a2desktop.logic.VITALITY_DAYS
import com.example.a2desktop.logic.VITALITY_RECENT_DAYS
import com.example.a2desktop.logic.UvLookup
import com.example.a2desktop.logic.VitalityBand
import com.example.a2desktop.logic.VitalityRank
import com.example.a2desktop.logic.ZincPlan
import com.example.a2desktop.logic.blueDays
import com.example.a2desktop.logic.bonusNextDue
import com.example.a2desktop.logic.bonusWhenIn
import com.example.a2desktop.logic.blueRun
import com.example.a2desktop.logic.choreOutcomes
import com.example.a2desktop.logic.companionSays
import com.example.a2desktop.logic.customDosesOn
import com.example.a2desktop.logic.damage
import com.example.a2desktop.logic.dayVitality
import com.example.a2desktop.logic.describeDay
import com.example.a2desktop.logic.mostSkipped
import com.example.a2desktop.logic.MAX_DOSE_POINTS
import com.example.a2desktop.logic.MAX_HABIT_POINTS
import com.example.a2desktop.logic.SupplementNote
import com.example.a2desktop.logic.VitalityTally
import com.example.a2desktop.logic.DAY_POINTS
import com.example.a2desktop.logic.MoodDay
import com.example.a2desktop.logic.PeriodScore
import com.example.a2desktop.logic.VitalityPeriod
import com.example.a2desktop.logic.periodScore
import com.example.a2desktop.logic.runningTotals
import com.example.a2desktop.logic.MoodHints
import com.example.a2desktop.logic.MoodStep
import com.example.a2desktop.logic.MoveKind
import com.example.a2desktop.logic.PointMove
import com.example.a2desktop.logic.PointMoves
import com.example.a2desktop.logic.SCORE_MAX_DAYS
import com.example.a2desktop.logic.ScoreMove
import com.example.a2desktop.logic.ScoredHabit
import com.example.a2desktop.logic.bandAWeekAgo
import com.example.a2desktop.logic.bandFraction
import com.example.a2desktop.logic.bankedPoints
import com.example.a2desktop.logic.gymPointsOn
import com.example.a2desktop.logic.habitPointsByDay
import com.example.a2desktop.logic.projectWeek
import com.example.a2desktop.logic.streakPointsByDay
import com.example.a2desktop.logic.coachLine
import com.example.a2desktop.logic.ladderAlpha
import com.example.a2desktop.logic.moodHints
import com.example.a2desktop.logic.moodLadder
import com.example.a2desktop.logic.moodTrail
import com.example.a2desktop.logic.movesSummary
import com.example.a2desktop.logic.pointMovesOver
import com.example.a2desktop.logic.scoreText
import com.example.a2desktop.logic.toEarn
import com.example.a2desktop.logic.trailAlpha
import com.example.a2desktop.logic.vitalityTotal
import com.example.a2desktop.logic.weekBanked
import com.example.a2desktop.logic.combinedChecks
import com.example.a2desktop.logic.scoreMove
import com.example.a2desktop.logic.dosePointsOf
import com.example.a2desktop.logic.weekTrend
import com.example.a2desktop.logic.weeklyAverageZinc
import com.example.a2desktop.logic.insightsOf
import com.example.a2desktop.logic.recommendationsOf
import com.example.a2desktop.logic.supplementNote
import com.example.a2desktop.logic.tallyOf
import com.example.a2desktop.logic.lowSections
import com.example.a2desktop.logic.neededNow
import com.example.a2desktop.logic.outcomesOf
import com.example.a2desktop.logic.powerUps
import com.example.a2desktop.logic.rankPoints
import com.example.a2desktop.logic.recurringItems
import com.example.a2desktop.logic.titleKey
import com.example.a2desktop.logic.toneCounts
import com.example.a2desktop.logic.tonePoints
import com.example.a2desktop.logic.toneOf
import com.example.a2desktop.logic.upcomingShow
import com.example.a2desktop.logic.vitaminEntries
import com.example.a2desktop.logic.vitalityScore
import com.example.a2desktop.logic.withAllowance
import com.example.a2desktop.theme.GlassCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// The Vitality card (2026-11-25), at the top of the Calendar's right-hand column: a companion emoji whose mood shows how well the last week's vitamins have gone
// (hurt by bad habits, charged by the gym), a ring round it for today's doses, and a 60-day record of one square a day — blue for a day that was (nearly) complete.
// The rules are in logic/Vitality.kt; this file is only drawing, and what is drawn follows the data it is given, so the tests can hand it any week they like.

/** The companion's blue, and the squares'. */
internal val VitalityBlue = Color(0xFF4DA3FF)
private val SoftBlue = Color(0xFF2B5C96)
private val VioletTone = Color(0xFF7E6BB5)
private val RedTone = Color(0xFFC94A52)
private val BoltGold = Color(0xFFF2C94C)
internal val DamageRed = Color(0xFFFF5A5F)

/** The size of the companion's picture. */
internal const val COMPANION_DP = 108

/** The colour a square of [tone] is filled with (null: no fill, an outline only). */
internal fun toneColor(tone: SquareTone): Color? = when (tone) {
    SquareTone.BLUE -> VitalityBlue
    SquareTone.SOFT -> SoftBlue
    SquareTone.VIOLET -> VioletTone
    SquareTone.RED -> RedTone
    SquareTone.NONE -> null
}

/** The colour the companion's score is written in. */
private fun bandColor(band: VitalityBand?): Color = when (band) {
    null -> Color.White.copy(alpha = 0.55f)
    VitalityBand.RADIANT, VitalityBand.STRONG -> VitalityBlue
    VitalityBand.STEADY -> Color(0xFF8FB8E8)
    VitalityBand.RUN_DOWN -> Color(0xFFB7A7D8)
    VitalityBand.DRAINED, VitalityBand.OUT_COLD -> DamageRed
}

/** The glow behind the companion: how strong it is, by mood. */
private fun auraColor(band: VitalityBand?): Color = when (band) {
    null -> Color.White.copy(alpha = 0.07f)
    VitalityBand.RADIANT -> VitalityBlue.copy(alpha = 0.60f)
    VitalityBand.STRONG -> VitalityBlue.copy(alpha = 0.42f)
    VitalityBand.STEADY -> VitalityBlue.copy(alpha = 0.26f)
    VitalityBand.RUN_DOWN -> Color(0xFF8A93A8).copy(alpha = 0.20f)
    VitalityBand.DRAINED -> DamageRed.copy(alpha = 0.24f)
    VitalityBand.OUT_COLD -> DamageRed.copy(alpha = 0.32f)
}

/**
 * The last [windowDays] days (60 for the squares; the score counts back to when the record began), oldest first, worked out from the vitamin ticks, the added supplements, the evening's skin care ([skinOn]: that evening's state, null when none was on), the recurring
 * things settled each day ([chores]), the habits and the gym sessions — then the allowance forgives each thing's first free misses.
 */
internal fun vitalityRecord(
    store: DesktopStore,
    vitamins: VitaminStore,
    mine: CustomSupplementStore,
    badIds: Set<Long>,
    zinc: ZincPlan,
    trainedDays: Set<LocalDate>,
    skinOn: (LocalDate) -> DoseState? = { null },
    chores: Map<LocalDate, List<ChoreOutcome>> = emptyMap(),
    bonusOn: (LocalDate) -> List<String> = { emptyList() },
    pointsOf: (String) -> Int = { 1 },
    habitPoints: Map<Long, Int> = emptyMap(),
    windowDays: Int = VITALITY_DAYS,
    // What each habit logged on a day was worth THAT day (made bigger by how often it was done in the week before, see Escalation.kt); null: the same figure every day.
    habitPointsOn: ((LocalDate) -> Map<String, Int>?)? = null,
    // What a gym day was worth that day.
    gymPointsOn: (LocalDate) -> Int = { GYM_POWER_UP },
    // The Streak habit (the streak habit): the name the card shows it by and what each Streak day was worth, by day (it climbs with the run; see streakPointsByDay). Null: Streak isn't scored.
    streak: Pair<String, Map<LocalDate, Int>>? = null,
): List<DayVitality> {
    val today = store.today
    // What each habit is worth: what the card was told (habitPoints, signed), else the usual — a bad habit costs BAD_HABIT_DAMAGE, any other is not scored. A habit worth 0 isn't counted at all.
    fun worth(habit: com.example.a2desktop.model.Habit): Int = habitPoints[habit.id] ?: if (habit.id in badIds) -BAD_HABIT_DAMAGE else 0
    val scored = store.habits.filter { worth(it) != 0 }
    val names = scored.associate { it.id to "${it.emoji} ${it.name}" }
    val worthByName = scored.associate { "${it.emoji} ${it.name}" to worth(it) }
    return withAllowance((windowDays - 1 downTo 0).map { back ->
        val date = today.minusDays(back.toLong())
        val trained = date in trainedDays
        val entries = vitaminEntries(date, today, vitamins.settings, trained, zinc, vitamins.marksOn(date), vitamins.tickFrom)
        val added = customDosesOn(mine.items, date).map { it to mine.stateOf(date, today, it) }
        val logged = store.habitsOn(date).mapNotNull { names[it] }
        val bad = logged.filter { worthByName.getValue(it) < 0 }
        val streakToday = streak?.let { (label, byDay) -> byDay[date]?.takeIf { it > 0 }?.let { label to it } }
        val good = logged.filter { worthByName.getValue(it) > 0 } + listOfNotNull(streakToday?.first)
        val outcomes = outcomesOf(entries, added)
        val dayPoints = (habitPointsOn?.invoke(date) ?: worthByName) + listOfNotNull(streakToday)
        dayVitality(date, today, outcomes, bad, trained, skinOn(date), chores[date] ?: emptyList(), bonusOn(date), outcomes.associate { it.name to pointsOf(it.name) }, good, dayPoints, gymPointsOn(date))
    })
}

/**
 * The evening's skin care on [date] as the Vitality card counts it: only from the day confirming began, only on an evening with products on (a rest night has nothing to confirm), done
 * when it was ticked, still to do tonight, else not done. [plan] is the routine by day.
 */
internal fun skinStateOn(date: LocalDate, today: LocalDate, confirmFrom: LocalDate?, plan: Map<LocalDate, DayRoutine>, eveningsDone: Set<LocalDate>): DoseState? {
    if (confirmFrom == null || date.isBefore(confirmFrom) || date.isAfter(today)) return null
    val routine = plan[date] ?: return null
    if (routine.restTonight) return null
    return when {
        date in eveningsDone -> DoseState.TAKEN
        date == today && !routine.missed -> DoseState.PLANNED
        else -> DoseState.NOT_TAKEN
    }
}

/** The recurring things settled on each of the last 60 days: what was ticked (on time or late) and what went overdue with nothing ticked. */
internal fun choresRecord(store: DesktopStore, emojis: CalendarEmojiStore, windowDays: Int = VITALITY_DAYS): Map<LocalDate, List<ChoreOutcome>> {
    val today = store.today
    val recurring = recurringItems(store.upcoming) { emojis.shownDue(it, today, store.workSchedule).date }
    val ticks = emojis.choreLog().map { ChoreTick(it.title, it.dueEpochDay?.let(LocalDate::ofEpochDay), LocalDate.ofEpochDay(it.doneEpochDay)) }
    val overdue = recurring.mapNotNull { item ->
        val shown = emojis.shownDue(item, today, store.workSchedule)
        val show = upcomingShow(item, emojis.doneOn(item.title, item.due), shown.date, today, emojis.leadFor(item.title))
        if (show != null && show.overdue) item.title to show.due else null
    }
    return choreOutcomes(ticks, overdue, recurring.map { titleKey(it.title) }.toSet(), today.minusDays((windowDays - 1).toLong()), today)
}

/** The recurring things on the Upcoming list now — overdue, due, or inside their lead — for the needed list (as of today). */
internal fun recurringNeeds(store: DesktopStore, emojis: CalendarEmojiStore): List<RecurringNeed> {
    val today = store.today
    return recurringItems(store.upcoming) { emojis.shownDue(it, today, store.workSchedule).date }.mapNotNull { item ->
        val shown = emojis.shownDue(item, today, store.workSchedule)
        val show = upcomingShow(item, emojis.doneOn(item.title, item.due), shown.date, today, emojis.leadFor(item.title)) ?: return@mapNotNull null
        RecurringNeed(item.title, show.label, show.overdue, ChronoUnit.DAYS.between(today, show.due))
    }
}

/** The bonus things for the needed list: how many days to each one's next date (null for one with no schedule) and whether it was done today. */
internal fun bonusNeeds(vitality: VitalityStore, today: LocalDate): List<BonusNeed> = vitality.bonus.map { thing ->
    val next = bonusNextDue(thing.everyMonths, vitality.lastDone(thing), thing.startedOn?.let(LocalDate::ofEpochDay), today)
    BonusNeed(thing.emoji, thing.name, next?.let { ChronoUnit.DAYS.between(today, it) }, vitality.isDone(thing, today))
}

/** A bonus thing's button on the card: its emoji, name, whether it was done on the day shown and what pointing at it says. */
internal data class BonusView(val id: String, val emoji: String, val name: String, val done: Boolean, val tip: String)

/** The bonus buttons for [vitality] as of the day ticks go to ([doneDay]): what was done then and when each is next due. */
internal fun bonusViews(vitality: VitalityStore, doneDay: LocalDate, today: LocalDate): List<BonusView> = vitality.bonus.map { thing ->
    val next = bonusNextDue(thing.everyMonths, vitality.lastDone(thing), thing.startedOn?.let(LocalDate::ofEpochDay), today)
    val last = vitality.lastDone(thing)?.let { "last done " + if (it == today) "today" else if (it == today.minusDays(1)) "yesterday" else "${ChronoUnit.DAYS.between(it, today)} days ago" } ?: "not done yet"
    BonusView(thing.id, thing.emoji, thing.name, vitality.isDone(thing, doneDay), "${thing.name} — $last · next ${bonusWhenIn(next?.let { ChronoUnit.DAYS.between(today, it) })} · +$BONUS_POINTS")
}

/**
 * The whole record the card and the Calendar's day cells are drawn from: the days since ticking began (at least the last 60), oldest first, ending today — the vitamin ticks, the added supplements, the evening's skin care, the
 * recurring things settled each day, the habits and the gym sessions, with the allowance forgiving each thing's first free misses. Not composable, so a test can call it.
 */
internal fun buildVitalityRecord(
    store: DesktopStore,
    vitamins: VitaminStore,
    mine: CustomSupplementStore,
    vitality: VitalityStore,
    zinc: ZincPlan,
    trainedDays: Set<LocalDate>,
    skin: SkinCareStore?,
    uv: UvLookup?,
    emojis: CalendarEmojiStore?,
): List<DayVitality> {
    val bad = vitality.badIds(store.habits)
    // The skin routine as far as tonight.
    val skinPlan = if (skin != null && uv != null) skin.plan(store.today, 0, store.workSchedule, uv).associateBy { it.date } else emptyMap()
    val eveningsDone = skin?.log?.eveningsDone ?: emptySet()
    val habitWorth = store.habits.filter { !it.isStreak }.associate { it.id to vitality.habitPoints(it, store.habits) }
    // The score counts every day since the record began (the squares and the rank still use only the last 60): how far back that is, from when ticking began.
    val firstRecord = listOfNotNull(vitamins.tickFrom, skin?.confirmFrom).minOrNull()
    val windowDays = firstRecord?.let { (ChronoUnit.DAYS.between(it, store.today).toInt() + 1).coerceIn(VITALITY_DAYS, SCORE_MAX_DAYS) } ?: VITALITY_DAYS
    // Consistency (2026-12-01, the same rule as the phone's): what each habit logged on a day was worth THAT day — x1 the first time in the week, x2 the second, x3 the third ... — the same for a gym day, and Streak climbs the longer a run goes on.
    val recorded = store.recordedDatesPerHabit()
    val scored = store.habits.filter { !it.isStreak && (habitWorth[it.id] ?: 0) != 0 }.map { ScoredHabit(it.id, "${it.emoji} ${it.name}", habitWorth.getValue(it.id)) }
    val perDay = habitPointsByDay(scored, recorded, store.today, windowDays)
    val streak = store.streakHabit?.let { h -> "${h.emoji} ${h.name}" to streakPointsByDay(recorded[h.id].orEmpty(), store.today, windowDays) }
    return vitalityRecord(
        store, vitamins, mine, bad, zinc, trainedDays,
        skinOn = { date -> skinStateOn(date, store.today, skin?.confirmFrom, skinPlan, eveningsDone) },
        chores = if (emojis != null) choresRecord(store, emojis, windowDays) else emptyMap(),
        bonusOn = { date -> vitality.doneNames(date) },
        pointsOf = { name -> dosePointsOf(name, vitality.points) },
        habitPoints = habitWorth,
        windowDays = windowDays,
        habitPointsOn = { date -> perDay[date] },
        gymPointsOn = { date -> gymPointsOn(date, trainedDays) },
        streak = streak,
    )
}

/**
 * [buildVitalityRecord], worked out again only when something it reads changes (a tick, a habit, a gym session ...) — not on every hover over the Calendar. The Calendar asks for it once and hands it to the card and to the
 * day cells.
 */
@Composable
internal fun rememberVitalityRecord(
    store: DesktopStore,
    vitamins: VitaminStore,
    mine: CustomSupplementStore,
    vitality: VitalityStore,
    zinc: ZincPlan,
    trainedDays: Set<LocalDate>,
    skin: SkinCareStore?,
    uv: UvLookup?,
    emojis: CalendarEmojiStore?,
): List<DayVitality> {
    val state = remember(store, vitamins, mine, vitality, zinc, trainedDays, skin, uv, emojis) {
        derivedStateOf { buildVitalityRecord(store, vitamins, mine, vitality, zinc, trainedDays, skin, uv, emojis) }
    }
    return state.value
}

/**
 * The card on the Calendar: [VitalityView] with the real data, and the window that chooses which habits are bad. [onPick] is told the day a square was pressed (the Calendar
 * then shows it).
 */
@Composable
internal fun VitalityCard(
    store: DesktopStore,
    vitamins: VitaminStore,
    mine: CustomSupplementStore,
    vitality: VitalityStore,
    zinc: ZincPlan,
    trainedDays: Set<LocalDate>,
    selected: LocalDate,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = System.getProperty("a2desktop.stars") != "off",
    skin: SkinCareStore? = null,
    uv: UvLookup? = null,
    emojis: CalendarEmojiStore? = null,
    phoneDataAgeDays: Long? = null,
    // The record, when the Calendar has already worked it out (it needs it for the numbers in its day cells too); else worked out here.
    sharedRecord: List<DayVitality>? = null,
) {
    val record = sharedRecord ?: rememberVitalityRecord(store, vitamins, mine, vitality, zinc, trainedDays, skin, uv, emojis)
    val days = record.takeLast(VITALITY_DAYS)
    var choosing by remember { mutableStateOf(false) }
    var explaining by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }
    val tickDay = completionDay(selected, store.today)
    val recurring = if (emojis != null) recurringNeeds(store, emojis) else emptyList()
    val needs = neededNow(days.lastOrNull(), recurring, bonusNeeds(vitality, store.today))
    // The gym and the habits come from the phone: only judged "low" when its data is recent (a week of no gym in a week-old copy would be a guess).
    val gymKnown = phoneDataAgeDays != null && phoneDataAgeDays <= 1
    val low = lowSections(days, recurring, gymKnown = gymKnown)
    val tally = tallyOf(days)
    var moreOpen by remember { mutableStateOf(false) } // "More information" is collapsed until it is opened
    // The level the card shows this visit: it opens as the user chose in its settings, and the arrow steps through the three (not kept: the choice in the settings is).
    var live by remember(vitality.level) { mutableStateOf(vitality.level) }
    // The safety check — the selected day's supplement amounts against the NHS limits (it used to sit under the Supplements card, with a red "over the limit" line; it lives here now).
    val checkLines = run {
        val trained: Boolean? = if (selected <= store.today) selected in trainedDays else null
        val entries = vitaminEntries(selected, store.today, vitamins.settings, trained, zinc, vitamins.marksOn(selected), vitamins.tickFrom)
        combinedChecks(entries.map { it.line }, mine.items, selected)
    }
    val more = MoreInfo(
        supplements = days.takeLast(30).flatMap { it.taken + it.missed }.distinct().map { SupplementLine(it, dosePointsOf(it, vitality.points), supplementNote(it)) },
        insights = insightsOf(days, gymKnown),
        suggestions = recommendationsOf(days),
        checks = checkLines,
        checkDay = selected,
        zincAverageMg = weeklyAverageZinc(vitamins.settings),
    )
    val lowNote = if (phoneDataAgeDays != null && phoneDataAgeDays > 1) "The gym and the habits come from the phone, whose last data is $phoneDataAgeDays days old — so they can't be judged yet." else null
    // The saved poses of the companion (the mini animated character): the library in the jar, read once.
    val poses = remember { PoseLibrary.load(ResourcePoseSource) }
    CompositionLocalProvider(LocalPoseLibrary provides poses) {
    VitalityView(
        days = days,
        today = store.today,
        selected = selected,
        level = live,
        onToggle = { live = live.next() },
        onPick = onPick,
        onSettings = { choosing = true; AppLog.info("action", "vitality bad-habits window opened") },
        onHelp = { explaining = true; AppLog.info("action", "vitality points window opened") },
        animate = animate,
        modifier = modifier,
        needs = needs,
        low = low,
        lowNote = lowNote,
        tally = tally,
        more = more,
        moreOpen = moreOpen,
        onToggleMore = { moreOpen = !moreOpen },
        onPoints = { name, value -> vitality.setPoints(name, value) },
        onUsualPoints = { vitality.useUsualPoints() },
        bonus = bonusViews(vitality, tickDay, store.today),
        onBonusTick = { id -> vitality.toggleDone(id, tickDay); AppLog.info("action", "vitality bonus ticked") },
        onBonusManage = { managing = true; AppLog.info("action", "vitality bonus window opened") },
        record = record,
        period = vitality.period,
        onPeriod = { p -> vitality.choosePeriod(p); AppLog.info("action", "vitality period chosen") },
    )
    }
    if (choosing) VitalityHabitsDialog(store, vitality, onClose = { choosing = false })
    if (explaining) VitalityPointsDialog(onClose = { explaining = false })
    if (managing) VitalityBonusDialog(vitality, store.today, onClose = { managing = false })
}

/** The card's picture, from [days] (the last 60, oldest first, ending today). Stateless: it draws what it is given and reports a pressed square. */
@Composable
internal fun VitalityView(
    days: List<DayVitality>,
    today: LocalDate,
    selected: LocalDate,
    onPick: (LocalDate) -> Unit,
    onSettings: () -> Unit,
    animate: Boolean,
    modifier: Modifier = Modifier,
    collapsed: Boolean = false,
    // How much of the card shows (see [VitalityLevel]); null = what [collapsed] says (one row or everything), as before the three levels.
    level: VitalityLevel? = null,
    onToggle: () -> Unit = {},
    onHelp: () -> Unit = {},
    needs: List<Need>? = null,
    low: List<LowSection>? = null,
    lowNote: String? = null,
    tally: VitalityTally? = null,
    more: MoreInfo? = null,
    moreOpen: Boolean = false,
    onToggleMore: () -> Unit = {},
    onPoints: (name: String, value: Int) -> Unit = { _, _ -> },
    onUsualPoints: () -> Unit = {},
    bonus: List<BonusView> = emptyList(),
    onBonusTick: (String) -> Unit = {},
    onBonusManage: () -> Unit = {},
    // The score is read over a stretch of days (2026-11-30): [record] is every day since the record began, oldest first (null = just the [days]), [period] the stretch chosen under the number, [onPeriod] what a press on one of its buttons does.
    record: List<DayVitality>? = null,
    period: VitalityPeriod = VitalityPeriod.DEFAULT,
    onPeriod: (VitalityPeriod) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val shownLevel = level ?: if (collapsed) VitalityLevel.ONE_ROW else VitalityLevel.FULL
    val oneRow = shownLevel == VitalityLevel.ONE_ROW
    val full = shownLevel == VitalityLevel.FULL
    val score = vitalityScore(days)
    val band = score?.let { VitalityBand.of(it) }
    val todayDay = days.lastOrNull()
    val hurt = damage(days)
    val bolts = powerUps(days)
    val charged = todayDay?.gym == true
    val skipped = mostSkipped(days)
    // A tick that lifts the companion's score makes it cheer (a flare of light and sparkles); one taken back makes it droop. Not on the first showing — only when the score CHANGES while it is on screen.
    var cheer by remember { mutableIntStateOf(0) }
    var slump by remember { mutableIntStateOf(0) }
    var lastScore by remember { mutableStateOf(score) }
    LaunchedEffect(score) {
        val before = lastScore
        when (scoreMove(before, score)) {
            ScoreMove.UP -> cheer++
            ScoreMove.DOWN -> slump++
            ScoreMove.SAME -> {}
        }
        lastScore = score
    }
    val trend = weekTrend(days)
    val coach = coachLine(days)
    val goodWeek = days.takeLast(VITALITY_RECENT_DAYS).sumOf { it.goodHabits.size }
    val goodGain = days.takeLast(VITALITY_RECENT_DAYS).sumOf { d -> d.goodHabits.sumOf { d.habitPoints[it] ?: 0 } }
    // The score, as a number (no percentage): the points banked, what today has banked so far and can still earn, the week, where the points went, and the companion's trail and the hints for his ladder.
    val wholeRecord = record ?: days
    // (Worked out again only when the record or the stretch changes: over a record of years it is a few thousand days to add up.)
    val ps = remember(wholeRecord, period) { periodScore(wholeRecord, period) }
    val weekScore = remember(wholeRecord) { periodScore(wholeRecord, VitalityPeriod.WEEK) }
    val soFar = todayDay?.bankedPoints()
    val toEarn = todayDay?.toEarn() ?: 0
    // The points today has banked going up or down (a tick, a bad habit): the change floats up over the companion.
    var floatDelta by remember { mutableIntStateOf(0) }
    var floatKey by remember { mutableIntStateOf(0) }
    var lastSoFar by remember { mutableStateOf(soFar) }
    LaunchedEffect(soFar) {
        val before = lastSoFar
        if (before != null && soFar != null && soFar != before) {
            floatDelta = soFar - before
            floatKey++
        }
        lastSoFar = soFar
    }
    val running = remember(wholeRecord) { runningTotals(wholeRecord) }
    val moves = pointMovesOver(days.takeLast(VITALITY_RECENT_DAYS))
    val trail = moodTrail(days)
    val hints = moodHints(score, band)
    // The selected day's own entry (the Calendar's day, not only today), what he was a week ago, where the score sits inside his mood, and the week as it could be with the biggest losses put right (2026-12-01).
    val statusDay = remember(wholeRecord, selected) { wholeRecord.firstOrNull { it.date == selected } }
    val pastBand = remember(days) { bandAWeekAgo(days) }
    val projection = remember(days) { projectWeek(days) }
    val fine = bandFraction(score)

    GlassCard(modifier = modifier.fillMaxWidth().devRef("1.15", "Vitality card")) {
        CardTitle("💙 Vitality") {
            // Folded down, the card says only how I am (the face and the score); the arrow opens it again.
            if (oneRow) Text("${band?.emoji ?: "😴"} ${if (weekScore.possible == 0) "—" else scoreText(weekScore.gathered) + "/" + scoreText(weekScore.possible)}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = bandColor(band), modifier = Modifier.padding(end = 8.dp))
            // The same round buttons as every other card's (see CardButton): the arrow (one row -> summary -> everything -> one row), the gear (how the card opens, and what each habit is worth) and the ? that says how points work.
            ExpandToggle(
                full,
                when (shownLevel) {
                    VitalityLevel.ONE_ROW -> "Show a summary"
                    VitalityLevel.SUMMARY -> "Show everything"
                    VitalityLevel.FULL -> "Fold the card down to one row"
                },
                modifier = Modifier.devRef("1.15.7", "Fold the card button"),
                onClick = onToggle,
            )
            Spacer(Modifier.width(6.dp))
            CardSettingsButton("Vitality settings — how the card opens, and what each habit is worth", Modifier.devRef("1.15.4", "Vitality settings button"), onClick = onSettings)
            Spacer(Modifier.width(6.dp))
            CardButton("?", "How points work", Modifier.devRef("1.15.8", "How points work button"), bold = true, onClick = onHelp)
        }

        // The day selected on the Calendar comes first (2026-12-01): its points and what earned and lost them.
        if (!oneRow) DayStatusBlock(statusDay, selected, today, running[selected], refBase = "1.15")

        if (!oneRow) Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CompanionWithRelatives(past = pastBand, future = projection, refBase = "1.15") {
            CompanionEmoji(
                band = band,
                progress = todayDay?.takeIf { it.hasRecord }?.progress ?: 0f,
                showRing = todayDay?.hasRecord == true,
                damage = hurt,
                charged = charged,
                animate = animate,
                cheer = cheer,
                slump = slump,
                delta = floatDelta,
                deltaKey = floatKey,
                fine = fine,
                modifier = Modifier.devRef("1.15.1", "Companion"),
            )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    (band?.label ?: "Asleep") + (score?.let { " · averaging $it a day" } ?: ""),
                    style = MaterialTheme.typography.titleSmall,
                    color = bandColor(band),
                )
                // Better or worse than the week before: only said when both weeks have enough days to compare.
                if (full && trend != null) Text(
                    when {
                        trend >= 3 -> "▲ $trend a day better than last week"
                        trend <= -3 -> "▼ ${-trend} a day worse than last week"
                        else -> "→ steady"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when {
                        trend >= 3 -> NeonGreen
                        trend <= -3 -> DamageRed
                        else -> colors.onSurfaceVariant
                    },
                    modifier = Modifier.devRef("1.15.18", "Trend"),
                )
                if (full) Text(
                    companionSays(band, charged, hurt, skipped.firstOrNull()?.first),
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = bandColor(band),
                    modifier = Modifier.devRef("1.15.6", "What the companion says"),
                )
                Text(
                    when {
                        todayDay == null || !todayDay.hasRecord -> "Tick your vitamins and I'll wake up"
                        else -> "Today: ${todayDay.taken.size} of ${todayDay.due} taken" + (if (todayDay.pending.isNotEmpty()) " · ${todayDay.pending.size} to go" else "") + " · +${soFar ?: 0} points so far"
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                if (full && coach != null) Text(coach, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = VitalityBlue, modifier = Modifier.devRef("1.15.19", "What would help most"))
                if (full && hurt > 0) {
                    Text("💥 $hurt bad habit${if (hurt == 1) "" else "s"} this week (−$BAD_HABIT_DAMAGE a day each)", style = MaterialTheme.typography.labelSmall, color = DamageRed)
                }
                if (full && goodWeek > 0) Text("🌟 $goodWeek good habit${if (goodWeek == 1) "" else "s"} this week (+$goodGain points)", style = MaterialTheme.typography.labelSmall, color = NeonGreen, modifier = Modifier.devRef("1.15.20", "Good habits this week"))
                if (full) Text(
                    when {
                        charged -> "⚡ Power-up! Gym today (+$GYM_POWER_UP)"
                        bolts > 0 -> "⚡ $bolts gym day${if (bolts == 1) "" else "s"} this week"
                        else -> "⚡ A gym day gives a power-up"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (charged) FontWeight.Bold else FontWeight.Normal,
                    color = if (charged) BoltGold else colors.onSurfaceVariant,
                )
            }
        }

        // The points gathered: today (out of 100), the last 3 days (out of 300), the last 7 (out of 700) and a longer stretch (2026-12-01).
        if (!oneRow) ScoreTiles(wholeRecord, longerPeriod(period), onPeriod, refBase = "1.15")

        // How he has been and where he can go (2026-11-30): his mood on each of the last days, fading into the past, and the ladder of moods from worst to best with his own in full.
        if (!oneRow) MoodBlock(trail, moodLadder(band), hints, today, asleep = band == null)

        // The summary: the day, the companion and the tiles above, then what to do next in short (2026-12-01: the last fortnight's squares, the rank and the blue days are gone).
        if (shownLevel == VitalityLevel.SUMMARY) NextPanel(skipped, needs.orEmpty(), projection, refBase = "1.15", needsLimit = SUMMARY_NEEDS, changesLimit = 2)
        if (full) MovesBlock(moves, weekScore.gathered)
        if (full) NextPanel(skipped, needs.orEmpty(), projection, refBase = "1.15")
        if (full && (bonus.isNotEmpty() || needs != null)) BonusRow(bonus, onBonusTick, onBonusManage)
        if (full && low != null) LowBlock(low, lowNote)
        if (full && more != null) MoreBlock(more, moreOpen, onToggleMore, onPoints, onUsualPoints)
    }
}

private val checkDayFmt = DateTimeFormatter.ofPattern("EEE d MMM")
private val sinceFmt = DateTimeFormatter.ofPattern("d MMM", java.util.Locale.UK)
private val trailDayFmt = DateTimeFormatter.ofPattern("EEE", java.util.Locale.UK)

/** One supplement in the card's "More information": the name the card shows, what it is worth (points) and the notes on it (null for one the card has no notes on). */
internal data class SupplementLine(val name: String, val points: Int, val note: SupplementNote?)

/** What "More information" shows: the supplements with their points and notes, what the recorded days show, and the few suggestions that follow. */
internal data class MoreInfo(
    val supplements: List<SupplementLine>,
    val insights: List<String>,
    val suggestions: List<String>,
    /** The safety check for [checkDay]: the day's amounts from the supplements against their limits (empty: nothing from supplements that day). Moved here from the Supplements card on 2026-11-26. */
    val checks: List<CheckLine> = emptyList(),
    val checkDay: LocalDate? = null,
    /** What the zinc plan averages a day over a week, in mg (null: not said). */
    val zincAverageMg: Double? = null,
)

/**
 * How he has been and where he can go (PC1.15.24 the trail, PC1.15.25 the ladder; 2026-11-30, "show the previous states he was in, and where he can improve, slowly fading better and slowly fading worse"). The TRAIL is his mood on
 * each of the last days, today at the right in full and each day before it a little fainter. The LADDER is every mood from the worst to the best, his own in a ring and in full, the others fading the further they are from it — worse
 * to the left, better to the right — with the average points a day each one begins at; under it, what the average has to do to climb to the next mood or what keeps him from slipping to the one below.
 */
@Composable
private fun ColumnScope.MoodBlock(trail: List<MoodDay>, ladder: List<MoodStep>, hints: MoodHints, today: LocalDate, asleep: Boolean) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(10.dp))
    Text("How he's been", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    Row(modifier = Modifier.fillMaxWidth().devRef("1.15.24", "Mood trail"), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        trail.forEachIndexed { i, mood ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f).alpha(trailAlpha(i, trail.size))) {
                Text(mood.band?.emoji ?: "😴", fontSize = if (i == trail.lastIndex) 24.sp else 19.sp, lineHeight = 28.sp)
                Text(if (mood.date == today) "today" else mood.date.format(trailDayFmt), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Text("Where he can go", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    Row(modifier = Modifier.fillMaxWidth().devRef("1.15.25", "Mood ladder"), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        ladder.forEach { step ->
            val own = step.offset == 0 && !asleep
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f).padding(horizontal = 2.dp).alpha(ladderAlpha(step.offset, asleep))
                    .then(if (own) Modifier.border(1.dp, VitalityBlue.copy(alpha = 0.7f), RoundedCornerShape(10.dp)).padding(vertical = 2.dp) else Modifier),
            ) {
                Text(step.band.emoji, fontSize = if (own) 24.sp else 19.sp, lineHeight = 28.sp)
                Text("${step.band.min}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
    hints.better?.let { Text("▲ $it", style = MaterialTheme.typography.labelSmall, color = NeonGreen, modifier = Modifier.padding(top = 3.dp)) }
    hints.worse?.let { Text("▼ $it", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant) }
}

/**
 * Where the points go (PC1.15.26, 2026-11-30, "so we can understand where I'm losing points and where I'm gaining them"): over the last 7 days, what earned points (the doses taken, the skin care done, the recurring things, the
 * gym, the good habits) and what lost them (a dose missed, the evening's skin care skipped, a recurring thing late or overdue, a bad habit), each thing once with its points and how many days it happened on — biggest first —
 * and what today can still earn.
 */
@Composable
private fun ColumnScope.MovesBlock(moves: PointMoves, banked: Int) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(10.dp))
    Column(modifier = Modifier.fillMaxWidth().devRef("1.15.26", "Where the points go"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("Where the points go · last $VITALITY_RECENT_DAYS days", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = VitalityBlue)
        MoveGroup("▲ Gaining", moves.gainedPoints, "+", NeonGreen, moves.gained, "Nothing earned yet", Modifier.devRef("1.15.26.1", "Gaining"))
        MoveGroup("▼ Losing", moves.lostPoints, "−", DamageRed, moves.lost, "Nothing lost — a clean week", Modifier.devRef("1.15.26.2", "Losing"))
        if (moves.toEarn.isNotEmpty()) MoveGroup("◔ Still to earn today", moves.toEarnPoints, "+", colors.onSurfaceVariant, moves.toEarn, null, Modifier.devRef("1.15.26.3", "Still to earn"))
        Text(movesSummary(moves, banked), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp).devRef("1.15.26.4", "How the week adds up"))
    }
}

/** How many lines of a group of moves are listed before the rest are summed up. */
private const val MOVES_SHOWN = 5

@Composable
private fun MoveGroup(title: String, total: Int, sign: String, color: Color, items: List<PointMove>, empty: String?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth().padding(top = 3.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color, modifier = Modifier.weight(1f))
            Text("$sign$total", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = color)
        }
        if (items.isEmpty() && empty != null) Text(empty, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        items.take(MOVES_SHOWN).forEach { move ->
            Row(modifier = Modifier.fillMaxWidth().padding(start = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(moveLabel(move), style = MaterialTheme.typography.labelSmall, color = colors.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
                if (move.times > 1) Text("×${move.times}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                Text("$sign${move.points}", style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.End)
            }
        }
        if (items.size > MOVES_SHOWN) {
            val rest = items.drop(MOVES_SHOWN)
            Text("…and ${rest.size} more ($sign${rest.sumOf { it.points }})", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** A move's name for the list: the doses, the skin care and the recurring things get their little pictures (the habits, the gym and the bonus things already carry theirs). */
internal fun moveLabel(move: PointMove): String = when (move.kind) {
    MoveKind.VITAMIN -> "💊 ${move.label}"
    MoveKind.SKIN -> "🧴 ${move.label}"
    MoveKind.CHORE -> "🔁 ${move.label}"
    else -> move.label
}

/**
 * More information (PC1.15.16, 2026-11-27), closed until it is opened: each supplement with what it is worth — **− / +** change its points (0 to [MAX_DOSE_POINTS]) — and short notes on what it is for, how sure that is, what to
 * watch, when to take it, what it goes badly with and what missing it can mean; then what the recorded days show and a few suggestions. Only from what was recorded; where nothing is recorded it says so. General
 * information, not medical advice.
 */
@Composable
private fun ColumnScope.MoreBlock(more: MoreInfo, open: Boolean, onToggle: () -> Unit, onPoints: (String, Int) -> Unit, onUsual: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(12.dp))
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggle).padding(vertical = 4.dp).devRef("1.15.16", "More information"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("ℹ️ More information", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
        // A small red hint when the day's supplements go over a limit — the detail is in the safety check below, not on the Supplements card.
        val over = more.checks.filter { it.verdict.severity == 2 }
        if (over.isNotEmpty()) Text("⛔ ${over.size} over a limit", style = MaterialTheme.typography.labelSmall, color = OverColor.copy(alpha = 0.85f), modifier = Modifier.padding(end = 8.dp).devRef("1.15.16.98", "Over a limit hint"))
        Text(if (open) "▴" else "▾", fontSize = 12.sp, color = colors.onSurfaceVariant)
    }
    if (!open) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // The safety check: this day's amounts from the supplements against each limit (from the Supplements card, 2026-11-26).
        Column(modifier = Modifier.fillMaxWidth().devRef("1.15.16.97", "Safety check"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Safety check — ${more.checkDay?.format(checkDayFmt) ?: "the day"}'s amounts", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = VitalityBlue)
            if (more.checks.isEmpty()) Text("Nothing from supplements on this day.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            more.checks.forEach { CheckLineRow(it) }
            Text(
                "Counts the tablets only, not what you eat." + (more.zincAverageMg?.let { " Zinc averages ${"%.1f".format(java.util.Locale.ROOT, it)} mg a day over a week with these settings." } ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("What the record shows", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = VitalityBlue)
        more.insights.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = colors.onSurface) }
        if (more.suggestions.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text("Worth doing", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = VitalityBlue)
            more.suggestions.forEach { Text("→ $it", style = MaterialTheme.typography.labelSmall, color = colors.onSurface) }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("The supplements and their points", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = VitalityBlue, modifier = Modifier.weight(1f))
            Text("Use the usual", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onUsual).padding(horizontal = 6.dp, vertical = 3.dp).devRef("1.15.16.99", "Usual points button"))
        }
        if (more.supplements.isEmpty()) Text("None recorded yet.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        more.supplements.forEachIndexed { index, line ->
            Column(modifier = Modifier.padding(top = 4.dp).devRef("1.15.16.${index + 1}", "${line.name} notes"), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(line.name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    PointsStep("−", enabled = line.points > 0, modifier = Modifier.devRef("1.15.16.${index + 1}.1", "Fewer points")) { onPoints(line.name, line.points - 1) }
                    Text("+${line.points} pts", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.75f), modifier = Modifier.width(52.dp))
                    PointsStep("+", enabled = line.points < MAX_DOSE_POINTS, modifier = Modifier.devRef("1.15.16.${index + 1}.2", "More points")) { onPoints(line.name, line.points + 1) }
                }
                val note = line.note
                if (note == null) {
                    Text("No notes on this one yet — the ! beside it on the Supplements card says what it is for.", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                } else {
                    NoteLine("For", note.what)
                    NoteLine("How sure", note.evidence)
                    NoteLine("Watch", note.watch)
                    NoteLine("When", note.timing)
                    NoteLine("Not with", note.together)
                    NoteLine("If missed", note.missing)
                }
            }
        }
        Text(LOW_DISCLAIMER, style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun NoteLine(label: String, text: String) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant, modifier = Modifier.width(54.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PointsStep(label: String, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier.size(20.dp).clip(CircleShape).background(Color.White.copy(alpha = if (enabled) 0.14f else 0.05f)).then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.35f)) }
}

/**
 * Where I'm low (PC1.15.15, 2026-11-26): each section that has been running low over the last [LOW_WINDOW_DAYS] days — the vitamins and supplements one by one, the skin care, the overdue upkeep, the gym, the
 * bad habits — with the count, and under each item how being low on it could be affecting you. General information, not medical advice (said at the bottom).
 */
@Composable
private fun ColumnScope.LowBlock(sections: List<LowSection>, note: String?) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(14.dp))
    Column(modifier = Modifier.fillMaxWidth().devRef("1.15.15", "Where I'm low"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("📉 Where I'm low · last $LOW_WINDOW_DAYS days", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
        if (sections.isEmpty()) Text("✅ Nothing is running low", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        sections.forEach { section ->
            Spacer(Modifier.height(6.dp))
            Text("${section.emoji} ${section.title} — ${section.stat}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = DamageRed)
            section.items.forEach { item ->
                Column(modifier = Modifier.padding(start = 14.dp, top = 2.dp)) {
                    Text("${item.name} — ${item.stat}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, color = colors.onSurface)
                    Text("↳ ${item.effect}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            if (section.more > 0) Text("…and ${section.more} more", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(start = 14.dp))
        }
        if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
        if (sections.isNotEmpty()) Text(LOW_DISCLAIMER, style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant.copy(alpha = 0.8f), modifier = Modifier.padding(top = 6.dp))
    }
}

/** The bonus things (PC1.15.13): one button each, lit when done on the day ticks go to, and a ✎ that opens the window to change them. Tick any day; each one done adds [BONUS_POINTS]. */
@Composable
private fun ColumnScope.BonusRow(bonus: List<BonusView>, onTick: (String) -> Unit, onManage: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Spacer(Modifier.height(10.dp))
    Row(modifier = Modifier.fillMaxWidth().devRef("1.15.13", "Bonus things"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("⭐ Bonus", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = BoltGold, modifier = Modifier.padding(end = 4.dp))
        bonus.forEachIndexed { i, b ->
            val shape = RoundedCornerShape(10.dp)
            Tip(b.tip) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(shape)
                        .background(if (b.done) BoltGold.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f))
                        .border(if (b.done) 1.5.dp else 0.dp, if (b.done) BoltGold else Color.Transparent, shape)
                        .clickable { onTick(b.id) }
                        .devRef("1.15.13.${i + 1}", "${b.name} bonus button"),
                    contentAlignment = Alignment.Center,
                ) { Text(b.emoji, fontSize = 17.sp, lineHeight = 19.sp, maxLines = 1, softWrap = false, modifier = Modifier.alpha(if (b.done) 1f else 0.6f)) }
            }
        }
        Spacer(Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .clickable(onClick = onManage)
                .devRef("1.15.13.99", "Change the bonus things button"),
            contentAlignment = Alignment.Center,
        ) { Text("✎", fontSize = 13.sp, color = colors.onSurface) }
    }
}

/** How many of the things needed now the summary lists (the full card lists up to eight). */
internal const val SUMMARY_NEEDS = 3

/** How long the companion's cheer (the score went up) and droop (it went down) last, in milliseconds, and how long the points that were just gained or lost take to float up and fade. */
internal const val CHEER_MS = 1100
internal const val SLUMP_MS = 700
internal const val FLOAT_MS = 1500

/**
 * The companion: the emoji for the mood in a glow whose colour and strength follow it, a ring round it that fills as today's doses are ticked, sparkles when it is doing
 * well, red cracks for bad habits and, on a gym day, a gold lightning bolt that pulses ("power-up"). With [animate] it breathes and bobs (a tired one barely moves, a drained one
 * shivers); without it, it is drawn still — the tests draw it that way, and tests of the motion turn it on.
 */
@Composable
internal fun CompanionEmoji(
    band: VitalityBand?,
    progress: Float,
    showRing: Boolean,
    damage: Int,
    charged: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier,
    cheer: Int = 0,
    slump: Int = 0,
    // The points just gained (+) or lost (−) — today's banked points changed by [delta] — and a counter that goes up each time, so each one floats up over him once (2026-12-01).
    delta: Int = 0,
    deltaKey: Int = 0,
    // Where the score sits inside his mood (0 bottom .. 1 top), so his portrait follows it smoothly (see PoseAvatar).
    fine: Float = 0.5f,
) {
    // A one-shot flare when the score goes UP (cheer counts the times) and a droop when it goes DOWN (slump): the emoji pops and a ring of light and sparkles opens round it, or it sinks and dims for a moment.
    val flare = remember { Animatable(0f) }
    LaunchedEffect(cheer) {
        if (cheer > 0) {
            flare.snapTo(1f)
            flare.animateTo(0f, tween(CHEER_MS, easing = LinearOutSlowInEasing))
        }
    }
    val droop = remember { Animatable(0f) }
    LaunchedEffect(slump) {
        if (slump > 0) {
            droop.snapTo(1f)
            droop.animateTo(0f, tween(SLUMP_MS, easing = LinearOutSlowInEasing))
        }
    }
    val floater = remember { Animatable(0f) }
    LaunchedEffect(deltaKey) {
        if (deltaKey > 0) {
            floater.snapTo(0.001f)
            floater.animateTo(1f, tween(FLOAT_MS, easing = LinearOutSlowInEasing))
        }
    }
    // One slow clock drives everything: 0..2π over four seconds. It is read only while drawing, so the card itself is never recomposed by it.
    val clock: State<Float>? = if (animate) {
        rememberInfiniteTransition(label = "vitality").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
            label = "phase",
        )
    } else {
        null
    }
    fun phase(): Float = clock?.value ?: 0f
    val lively = when (band) {
        VitalityBand.RADIANT -> 1f
        VitalityBand.STRONG -> 0.8f
        VitalityBand.STEADY -> 0.5f
        VitalityBand.RUN_DOWN -> 0.3f
        else -> 0.15f
    }
    val aura = auraColor(band)
    val sparkles = band == VitalityBand.RADIANT || band == VitalityBand.STRONG
    val shiver = band == VitalityBand.DRAINED || band == VitalityBand.OUT_COLD

    Box(modifier = modifier.size(COMPANION_DP.dp), contentAlignment = Alignment.Center) {
        // The glow, the ring and (on a gym day) the bolt's halo sit behind the emoji.
        Canvas(Modifier.size(COMPANION_DP.dp)) {
            val centre = center
            val radius = size.minDimension / 2f
            val pulse = 0.5f + 0.5f * sin(phase())
            drawCircle(
                brush = Brush.radialGradient(listOf(aura.copy(alpha = aura.alpha * (0.75f + 0.25f * pulse)), Color.Transparent), center = centre, radius = radius),
                radius = radius,
                center = centre,
            )
            if (showRing) {
                val stroke = 4.dp.toPx()
                val ringSize = Size(size.width - stroke - 8.dp.toPx(), size.height - stroke - 8.dp.toPx())
                val topLeft = Offset((size.width - ringSize.width) / 2f, (size.height - ringSize.height) / 2f)
                drawArc(Color.White.copy(alpha = 0.10f), 0f, 360f, false, topLeft, ringSize, style = Stroke(stroke))
                if (progress > 0f) drawArc(VitalityBlue, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, ringSize, style = Stroke(stroke, cap = StrokeCap.Round))
            }
            val f = flare.value
            if (f > 0f) {
                // The cheer: a ring of light that opens out past the glow, fading as it goes.
                drawCircle(VitalityBlue.copy(alpha = 0.6f * f), radius = radius * (1.12f - 0.40f * f), center = centre, style = Stroke(3.dp.toPx()))
                drawCircle(brush = Brush.radialGradient(listOf(NeonGreen.copy(alpha = 0.30f * f), Color.Transparent), center = centre, radius = radius), radius = radius, center = centre)
            }
            val d = droop.value
            if (d > 0f) drawCircle(DamageRed.copy(alpha = 0.45f * d), radius = radius * (0.80f + 0.18f * d), center = centre, style = Stroke(2.dp.toPx()))
            if (damage > 0) {
                // A red edge that throbs, the harder the more bad habits.
                drawCircle(DamageRed.copy(alpha = min(0.45f, 0.15f + 0.08f * damage) * (0.6f + 0.4f * pulse)), radius = radius - 2.dp.toPx(), center = centre, style = Stroke(2.dp.toPx()))
            }
            if (charged) {
                val boltCentre = Offset(size.width * 0.80f, size.height * 0.20f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(BoltGold.copy(alpha = 0.55f * (0.6f + 0.4f * pulse)), Color.Transparent), center = boltCentre, radius = 22.dp.toPx()),
                    radius = 22.dp.toPx(),
                    center = boltCentre,
                )
            }
        }

        // The companion himself. With the saved poses (2026-12-01: a mini animated character, see logic/PosePack.kt and PoseAvatar.kt) he plays the look his situation has; without them (they are not there, or in a test
        // that doesn't ask for them) he is the emoji of his mood.
        val poses = LocalPoseLibrary.current
        if (poses != null) PoseAvatar(
            library = poses,
            band = band,
            charged = charged,
            damage = damage,
            animate = animate,
            size = COMPANION_DP.dp,
            cheer = { flare.value },
            slump = { droop.value },
            fine = fine,
            modifier = Modifier.graphicsLayer {
                val p = phase()
                val breath = 1f + 0.025f * lively * sin(p)
                scaleX = breath
                scaleY = breath
                translationY = -2.dp.toPx() * lively * sin(p) + 6.dp.toPx() * droop.value
                val pop = 1f + 0.10f * flare.value
                scaleX *= pop
                scaleY *= pop
                alpha = 1f - 0.35f * droop.value
            },
        ) else Text(
            band?.emoji ?: "😴",
            fontSize = 50.sp,
            modifier = Modifier.graphicsLayer {
                val p = phase()
                val breath = 1f + 0.06f * lively * sin(p)
                scaleX = breath
                scaleY = breath
                translationY = -3.dp.toPx() * lively * sin(p) + 6.dp.toPx() * droop.value
                val pop = 1f + 0.22f * flare.value
                scaleX *= pop
                scaleY *= pop
                if (shiver) rotationZ = 3.5f * sin(p * 9f) * max(0f, sin(p * 2f))
                alpha = when (band) {
                    null -> 0.7f
                    VitalityBand.RUN_DOWN -> 0.88f
                    VitalityBand.DRAINED -> 0.72f
                    VitalityBand.OUT_COLD -> 0.6f
                    else -> 1f
                } * (1f - 0.35f * droop.value)
            },
        )

        // The points just gained or lost float up over him and fade (2026-12-01): "+10" in green, "−15" in red.
        if (delta != 0 && floater.value > 0f && floater.value < 1f) {
            Text(
                text = if (delta > 0) "+$delta" else "−${-delta}",
                color = if (delta > 0) NeonGreen else DamageRed,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 8.dp).graphicsLayer {
                    translationY = -22.dp.toPx() * floater.value
                    alpha = (1.4f * (1f - floater.value)).coerceIn(0f, 1f)
                },
            )
        }

        // Over the emoji: sparkles, cracks and the bolt.
        Canvas(Modifier.size(COMPANION_DP.dp)) {
            val p = phase()
            val f = flare.value
            if (f > 0f) {
                // The cheer's sparkles fly outwards and fade.
                repeat(6) { i ->
                    val angle = i * (2 * PI.toFloat() / 6f) + 0.4f
                    val out = size.minDimension * (0.30f + 0.20f * (1f - f))
                    star(Offset(center.x + out * cos(angle), center.y + out * sin(angle)), 5.dp.toPx(), Color.White.copy(alpha = f))
                }
            }
            if (sparkles) {
                val orbit = size.minDimension * 0.37f // inside the ring (which is at 0.44), so the sparkles never sit on it
                repeat(3) { i ->
                    val angle = p + i * (2 * PI.toFloat() / 3f)
                    val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(p * 3f + i * 2f))
                    star(Offset(center.x + orbit * cos(angle), center.y + orbit * 0.9f * sin(angle)), (if (i % 2 == 0) 3.5f else 5f).dp.toPx(), Color.White.copy(alpha = twinkle))
                }
            }
            // (With the saved poses the bad habits are the rain cloud over his head, not cracks across his face.)
            if (poses == null) repeat(min(damage, CRACKS.size)) { i ->
                val path = Path()
                CRACKS[i].forEachIndexed { k, (x, y) -> if (k == 0) path.moveTo(size.width * x, size.height * y) else path.lineTo(size.width * x, size.height * y) }
                drawPath(path, DamageRed, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            if (charged) {
                val s = 22.dp.toPx() * (1f + 0.12f * sin(p * 2f))
                bolt(Offset(size.width * 0.80f, size.height * 0.20f), s)
            }
        }
    }
}

/** Where the cracks run, as fractions of the companion's picture; the first [damage] of them are drawn. */
private val CRACKS = listOf(
    listOf(0.30f to 0.22f, 0.42f to 0.38f, 0.36f to 0.50f, 0.50f to 0.66f),
    listOf(0.72f to 0.30f, 0.62f to 0.44f, 0.70f to 0.58f, 0.60f to 0.74f),
    listOf(0.22f to 0.62f, 0.34f to 0.60f, 0.40f to 0.72f, 0.52f to 0.80f),
)

/** A four-pointed star about [at], [size] from its middle to each point. */
private fun DrawScope.star(at: Offset, size: Float, color: Color) {
    val path = Path().apply {
        moveTo(at.x, at.y - size)
        lineTo(at.x + size * 0.25f, at.y - size * 0.25f)
        lineTo(at.x + size, at.y)
        lineTo(at.x + size * 0.25f, at.y + size * 0.25f)
        lineTo(at.x, at.y + size)
        lineTo(at.x - size * 0.25f, at.y + size * 0.25f)
        lineTo(at.x - size, at.y)
        lineTo(at.x - size * 0.25f, at.y - size * 0.25f)
        close()
    }
    drawPath(path, color)
}

/** A lightning bolt about [at], [size] tall, in gold with a paler core. */
private fun DrawScope.bolt(at: Offset, size: Float) {
    fun shape(scale: Float) = Path().apply {
        val w = size * scale
        val left = at.x - w * 0.45f
        val top = at.y - w * 0.5f
        moveTo(left + w * 0.62f, top)
        lineTo(left + w * 0.10f, top + w * 0.58f)
        lineTo(left + w * 0.46f, top + w * 0.58f)
        lineTo(left + w * 0.34f, top + w)
        lineTo(left + w * 0.90f, top + w * 0.38f)
        lineTo(left + w * 0.54f, top + w * 0.38f)
        close()
    }
    drawPath(shape(1f), BoltGold)
    drawPath(shape(0.55f), Color(0xFFFFF3C4))
}

/** The window that chooses which habits count as bad: a switch for each habit (except the streak habit), and a way back to the default. */
@Composable
private fun VitalityHabitsDialog(store: DesktopStore, vitality: VitalityStore, onClose: () -> Unit) {
    val habits = store.habits
    val candidates = habits.filter { !it.isStreak }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("⚙ Vitality settings") },
        text = {
            Column(modifier = Modifier.devRef("1.15.5", "Vitality settings window", window = true).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // How the card opens (2026-11-26): the arrow on the card steps through these for one visit; this is the one it starts as.
                Text("How the card opens", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(VitalityLevel.ONE_ROW to "One row", VitalityLevel.SUMMARY to "Summary", VitalityLevel.FULL to "Everything").forEachIndexed { i, (level, label) ->
                        FilterChip(
                            selected = vitality.level == level,
                            onClick = { vitality.chooseLevel(level) },
                            label = { Text(label) },
                            modifier = Modifier.devRef("1.15.5.${91 + i}", "$label chip"),
                        )
                    }
                }
                Text(
                    when (vitality.level) {
                        VitalityLevel.ONE_ROW -> "One line: my face, the score, the blue days and the rank."
                        VitalityLevel.SUMMARY -> "My face and its animation, the points tally, what has been skipped, what is needed now and the last fortnight."
                        VitalityLevel.FULL -> "Everything: the 60 days, what is needed, the bonus things, where I'm low and More information."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("What is each habit worth?", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp))
                Text(
                    "Give each habit points: a bad habit costs that many off the day it is logged (−$BAD_HABIT_DAMAGE is usual) and cracks my emoji; a good one earns them (+). 0 means it isn't scored. Until you choose, the habits that break your streak are bad.",
                    style = MaterialTheme.typography.bodySmall,
                )
                if (candidates.isEmpty()) Text("There are no habits yet — they come from the phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                candidates.forEachIndexed { index, habit ->
                    val worth = vitality.habitPoints(habit, habits)
                    Row(modifier = Modifier.fillMaxWidth().devRef("1.15.5.${index + 1}", "${habit.name} points"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${habit.emoji}  ${habit.name}", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        PointsStep("−", enabled = worth > -MAX_HABIT_POINTS, modifier = Modifier.devRef("1.15.5.${index + 1}.1", "Fewer points")) { vitality.setHabitPoints(habit, worth - 1, habits) }
                        Text(
                            if (worth > 0) "+$worth" else if (worth < 0) "−${-worth}" else "0",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (worth > 0) NeonGreen else if (worth < 0) DamageRed else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(36.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        PointsStep("+", enabled = worth < MAX_HABIT_POINTS, modifier = Modifier.devRef("1.15.5.${index + 1}.2", "More points")) { vitality.setHabitPoints(habit, worth + 1, habits) }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = { vitality.useDefault() }, modifier = Modifier.devRef("1.15.5.99", "Use the default button")) {
                Text("Use the default", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.devRef("1.15.5.100", "Close button")) { Text("Close") } },
    )
}
