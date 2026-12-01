package com.example.a2desktop.ui

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.a2desktop.data.CardPrefsStore
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DayOffTimerStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.data.WeatherStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.link.EditResult
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.followCareDay
import com.example.a2desktop.logic.UvLookup
import com.example.a2desktop.logic.WorkSchedule
import com.example.a2desktop.logic.DayVitaminMark
import com.example.a2desktop.logic.ZincPlan
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.supplementState
import com.example.a2desktop.logic.SmartDate
import com.example.a2desktop.logic.UpcomingShow
import com.example.a2desktop.logic.doneAgo
import com.example.a2desktop.logic.canCountNext
import com.example.a2desktop.logic.liveDayOffTarget
import com.example.a2desktop.logic.dueLabel
import com.example.a2desktop.logic.nextDueDate
import com.example.a2desktop.logic.recurs
import com.example.a2desktop.logic.upcomingShow
import com.example.a2desktop.logic.recurringItems
import com.example.a2desktop.logic.vitaminMarksOn
import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.data.DayEmoji
import com.example.a2desktop.data.DayItem
import com.example.a2desktop.logic.emojiCounts
import com.example.a2desktop.logic.frequentEmojis
import com.example.a2desktop.logic.labelRepeats
import com.example.a2desktop.model.UpcomingItem
import com.example.a2desktop.model.UpcomingKind
import com.example.a2desktop.theme.GlassCard
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import com.example.a2desktop.logic.CellPoints
import com.example.a2desktop.logic.DayVitality
import com.example.a2desktop.logic.automaticDayOff
import com.example.a2desktop.logic.cellPoints

private val dayTitleFmt = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy")
private val shortDateFmt = DateTimeFormatter.ofPattern("EEE d MMM")

/**
 * Calendar — the phone's pages 0.1 (Main Calendar), 0.3 (Calendar Information) and 0.14 (Upcoming)
 * on one wide screen, in three columns: on the left the Journal card (the selected day — Add task, its date, its habits and the recurring things), the Supplements card and the Skin care card,
 * in the middle the month grid, and on the right the Upcoming card, the Vitality card and the Habits card (the 👾 countdown card above them when it is showing), instead of everything
 * being stacked below the grid.
 * Each day cell also carries the phone's work times (from Fourth Better); the skin-care routine and the vitamins are
 * planned and kept on this PC only. What is planned but not yet ticked (the tick in the Skin care card) is drawn faded on its
 * day, and a day that goes unticked drops off.
 */
@Composable
fun CalendarPage(
    store: DesktopStore,
    link: LinkController? = null,
    skinCare: SkinCareStore = remember { SkinCareStore() },
    weather: WeatherStore = remember { WeatherStore() },
    vitamins: VitaminStore = remember { VitaminStore() },
    emojis: CalendarEmojiStore = remember { CalendarEmojiStore() },
    // The supplements added with the + button on the Supplements card (kept on this PC only). Memory-only unless the app passes the real one.
    supplements: CustomSupplementStore = remember { CustomSupplementStore() },
    // Which habits count as bad for the Vitality card (kept on this PC only). Memory-only unless the app passes the real one.
    vitality: VitalityStore = remember { VitalityStore() },
    // How the Supplements and Skin care cards are shown: full size always, or minimised with an arrow (chosen in their settings window). Memory-only unless the app passes the real one.
    cardPrefs: CardPrefsStore = remember { CardPrefsStore(null, cardsStartExpanded()) },
    // The 👾 countdown card at the top of the right-hand column, above Habits: its settings, the clock it reads, and whether it is showing (null = no card).
    dayOff: DayOffTimerStore? = null,
    dayOffClock: () -> ZonedDateTime = ::defaultDayOffClock,
    dayOffOpen: Boolean = false,
    onCloseDayOff: () -> Unit = {},
    // Shows and hides the 👾 countdown card: the 👾 chip on the Habits card (PC1.6.1) presses it (it was the top bar's button, PC0.5, until 2026-11-29).
    onToggleDayOff: () -> Unit = {},
) {
    // The emoji already in use, most used first: those typed into the phone's titles and those picked here.
    val frequent = frequentEmojis(emojiCounts(store.events.map { it.title } + store.upcoming.map { it.title }), emojis.uses)
    // The days a workout was recorded (on the phone): when the amino acids are taken.
    val trainedDays = remember(store.sessions) { store.sessions.map { it.date }.toSet() }
    // When zinc is scheduled: worked out from what has been ticked and unticked, so a dose said no to moves the rest. The supplements and the skin care go by the CARE day (2026-11-28): it begins at 03:00, so from midnight
    // to 03:00 they are still on the evening of the day before and what is ticked then lands on that day.
    val careToday = store.careToday
    val zinc = remember(careToday, vitamins.settings, vitamins.marks, vitamins.trackedFrom, vitamins.tickFrom) { vitamins.zincPlan(careToday) }
    // The sun the skin-care plan goes by: the forecast for the user's town, else the seasonal estimate.
    val forecast = weather.forecast
    val uv = remember(forecast) { weather.uvLookup() }
    // The Vitality record (worked out again only when something it reads changes): the Vitality card is drawn from it and so is the number in each day's cell (what the day banked, and what it was short of).
    val vitalityRecord = rememberVitalityRecord(store, vitamins, supplements, vitality, zinc, trainedDays, skinCare, uv, emojis)
    var month by remember { mutableStateOf(YearMonth.from(store.today)) }
    // A request for the grid to scroll to a month (the arrows and Today); scrolling by hand moves `month` along instead (MonthGrid's onMonthShown).
    var jump by remember { mutableStateOf(MonthJump(month, 0)) }
    fun showMonth(target: YearMonth) {
        month = target
        jump = MonthJump(target, jump.nonce + 1)
    }
    var selected by remember { mutableStateOf(careToday) }
    // The month wheel (MonthWheel.kt): a card between the Supplements and the Skin care that names the months as the month grid is scrolled and goes WHEEL_HIDE_MS after it stops; when it comes up the
    // Supplements card folds down to keep the column's room (and stays folded, unless it is opened again).
    var wheelPosition by remember { mutableFloatStateOf(monthPosition(store.today)) }
    var wheelShown by remember { mutableStateOf(false) }
    var wheelStamp by remember { mutableIntStateOf(0) }
    var minimiseSignal by remember { mutableIntStateOf(0) }
    LaunchedEffect(wheelStamp) {
        if (wheelStamp > 0) {
            delay(WHEEL_HIDE_MS)
            wheelShown = false
        }
    }
    // The day selected moves on by itself when the care day does (03:00), if it is the one that was selected: a day picked by hand stays. (Until then the cards stay on the evening still going.)
    var lastCareToday by remember { mutableStateOf(careToday) }
    LaunchedEffect(careToday) {
        selected = followCareDay(selected, lastCareToday, careToday)
        lastCareToday = careToday
    }
    // The 👾 card's "Pick your own date" arms the month grid (2026-11-26): while this is true the next day pressed on the grid is the countdown's date, not just the day shown.
    var pickingDayOff by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(dayOffOpen) { if (!dayOffOpen) pickingDayOff = false }
    // The day the pointer is over while the calendar is armed: the countdown shows the time left to it (a preview) until the pointer leaves it.
    var hoverDate by remember { mutableStateOf<LocalDate?>(null) }
    // The day the countdown goes to — the one picked, else the next days off — while the 👾 card is showing: the 👾 lands on it and its cell glows green. When it changes because of the card (Automatic, or the card
    // opening) the grid scrolls to it, so it is plain where it is; a day pressed on the grid itself needs no scrolling (it is already in view).
    // A date that has already gone (2026-12-01: the ring stayed round the 30th long after it) has neither the ring nor the 👾: the card says "That time has passed" and the calendar goes back to plain.
    val dayOffTarget: LocalDate? = liveDayOffTarget(if (dayOffOpen && dayOff != null) dayOff.pickedDate ?: automaticDayOff(store.workSchedule, dayOffClock(), dayOff.time) else null, store.today)
    var targetFromGrid by remember { mutableStateOf(false) }
    // The first look (Mimi starting with the card already showing) leaves the grid on the month it opened on; only a change after that takes it to the day.
    var dayOffSeen by remember { mutableStateOf(false) }
    // The 👾 flies from its chip to the day (DayOffFlight.kt) each time the day changes after that first look; closing the card calls it back.
    val flight = remember { DayOffFlightState() }
    androidx.compose.runtime.LaunchedEffect(dayOffTarget) {
        val target = dayOffTarget
        if (target != null && !targetFromGrid && dayOffSeen) showMonth(YearMonth.from(target))
        if (target == null) flight.stop() else if (dayOffSeen) flight.launch()
        targetFromGrid = false
        dayOffSeen = true
    }
    // The year shown on the Month Overview (the phone's 0.7), or null while the month grid is showing.
    var overviewYear by remember { mutableStateOf<Int?>(null) }

    val year = overviewYear
    if (year != null) {
        YearOverview(store, year, onYearChange = { overviewYear = it }, onBack = { overviewYear = null })
        return
    }

    // The page and, over it, the 👾 on its way from the chip to the day (nothing in the overlay takes a touch).
    androidx.compose.runtime.CompositionLocalProvider(LocalDayOffFlight provides flight) {
        Box(Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // On the left: the Journal card (the selected day: Add task, its date, its habits and the recurring things — moved here from the right on 2026-11-26), then the supplement times and, under
                // them, the skin-care days (where tonight is ticked off) — swapped round on 2026-11-21.
                ScrollColumn(
                    modifier = Modifier.width(LEFT_COLUMN_DP.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    JournalCard(store, selected, link, emojis, frequent, vitality)
                    VitaminsCard(vitamins, careToday, selected, trainedDays, supplements, points = vitality.points, prefs = cardPrefs, skin = skinCare, minimiseSignal = minimiseSignal)
                    AnimatedVisibility(
                        visible = wheelShown,
                        enter = expandVertically(tween(260)) + fadeIn(tween(260)),
                        exit = shrinkVertically(tween(360)) + fadeOut(tween(360)),
                    ) { MonthWheelCard(wheelPosition) }
                    SkinCareCard(skinCare, store.workSchedule, uv, careToday, selected, prefs = cardPrefs, vitamins = vitamins, mine = supplements)
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    PageHeader(
                        // "Friday 27th November (11) 2026" while the month in view is the current one, "December (12) 2026" for another (2026-11-27); made smaller to stay beside the buttons rather than push the grid down.
                        title = calendarTitle(month, store.today),
                        subtitle = if (pickingDayOff) "Press the day for your countdown" else "Click a day to see it",
                        fitBesideControls = true,
                        modifier = Modifier.devRef("1.1", "Page header"),
                        // As on the phone, the month's name opens the whole year; the button is the same thing, in plain sight.
                        onTitleClick = { overviewYear = month.year },
                    ) {
                        IconButton(onClick = { showMonth(month.minusMonths(1)) }) { Text("‹", fontSize = 26.sp) }
                        OutlinedButton(onClick = {
                            showMonth(YearMonth.from(store.today))
                            // The day the cards are on (the care day: still yesterday's until 03:00, so a late night is not cut short by pressing this).
                            selected = careToday
                        }) { Text("Today") }
                        IconButton(onClick = { showMonth(month.plusMonths(1)) }) { Text("›", fontSize = 26.sp) }
                        OutlinedButton(
                            onClick = { overviewYear = month.year },
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            modifier = Modifier.devRef("1.1.1", "Year button"),
                        ) { Text("Year") }
                    }
                    Spacer(Modifier.height(14.dp))
                    // The weekday names and the grid are one group: the names are just its header row.
                    Column(modifier = Modifier.weight(1f).fillMaxWidth().devRef("1.2", "Month grid")) {
                        WeekdayRow()
                        Spacer(Modifier.height(6.dp))
                        MonthGrid(store, month, jump, onMonthShown = { month = it },
                            onPosition = { position ->
                                wheelPosition = position
                                if (!wheelShown) {
                                    wheelShown = true
                                    minimiseSignal++
                                }
                                wheelStamp++
                            },
                            selected = selected,
                            dayOffTarget = dayOffTarget,
                            onHoverDay = { date, on -> if (on) hoverDate = date else if (hoverDate == date) hoverDate = null },
                            onSelect = { date ->
                                selected = date
                                // Armed by the 👾 card: this day is the countdown's date (at the time already set) and the card's hours and minutes change at once. The calendar STAYS armed (2026-11-27: "every time I
                                // pick, it should change the hours and minutes on top, instantly"), so the next day pressed is the new date, and the next, until Automatic or the Pick button is pressed or the card is
                                // closed. A day that has gone can't be counted to: it is only looked at, and the arming stays.
                                if (pickingDayOff && dayOff != null && !date.isBefore(store.today)) {
                                    // Only when the target really moves (pressing the day it already counts to changes nothing, so nothing would clear the flag again).
                                    if (date != dayOffTarget) targetFromGrid = true
                                    dayOff.pick(date, dayOff.time)
                                    AppLog.info("action", "day-off date picked")
                                }
                            },
                            skin = skinCare, uv = uv, zinc = zinc, vitamins = vitamins, emojis = emojis, trainedDays = trainedDays, vitality = vitality, vitalityRecord = vitalityRecord, modifier = Modifier.weight(1f).fillMaxWidth())
                    }
                }

                ScrollColumn(
                    modifier = Modifier.width(410.dp).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // On the right: the 👾 countdown card at the very top (PC1.14, when showing), then the Upcoming card (PC1.16 — the Upcoming list, which used to be the second half of the Journal card;
                    // 2026-11-26), then the Vitality card and the Habits card.
                    if (dayOffOpen && dayOff != null) DayOffCard(store, dayOff, dayOffClock, onClose = onCloseDayOff, picking = pickingDayOff, onPicking = { pickingDayOff = it }, previewDate = hoverDate)
                    UpcomingCard(store, selected, link, emojis, frequent)
                    // The Vitality card (2026-11-25): the companion emoji and the 60-day record of vitamins taken and missed, hurt by bad habits and charged by the gym. A square shows that day.
                    VitalityCard(store, vitamins, supplements, vitality, zinc, trainedDays, selected, onPick = { day -> selected = day; showMonth(YearMonth.from(day)) }, skin = skinCare, uv = uv, emojis = emojis, phoneDataAgeDays = link?.lastSyncedMillis?.let { (System.currentTimeMillis() - it) / 86_400_000L }, sharedRecord = vitalityRecord)
                    InformationCard(store, dayOff, dayOffClock, dayOffOpen, onToggleDayOff, previewDate = if (pickingDayOff) hoverDate else null)
                }
            }
            DayOffFlight(flight, glow = WheelGreen, ref = Modifier.devRef("1.2.3", "Flying day off marker"))
        }
    }
}

/**
 * The width of the column on the left of the Calendar (the Supplements and Skin care cards): as narrow as lets every row in them break
 * only between words ("Niacinamide" splits in the middle at 280), so the month grid gets the rest — it was 360.
 */
internal const val LEFT_COLUMN_DP = 300

@Composable
internal fun WeekdayRow() {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayOfWeek.entries.forEach { day ->
            Text(
                day.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                // One line however narrow the column is: "MON" must never break into "MO" and "N".
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * The month grid, as one long scrolling list of week rows (see MonthScroll.kt): the mouse wheel moves smoothly down (or up) through the months, and a white neon line is
 * drawn where each new month begins. It rests with [month]'s first week at the top, exactly as the grid always showed a month, and scrolls there again when [jump] asks (the
 * arrows and Today). [onMonthShown] is told which month is in view as the list moves (the title above shows it).
 */
@Composable
private fun MonthGrid(
    store: DesktopStore,
    month: YearMonth,
    jump: MonthJump,
    onMonthShown: (YearMonth) -> Unit,
    onPosition: (Float) -> Unit,
    dayOffTarget: LocalDate?,
    onHoverDay: (LocalDate, Boolean) -> Unit,
    selected: LocalDate,
    onSelect: (LocalDate) -> Unit,
    skin: SkinCareStore,
    uv: UvLookup,
    zinc: ZincPlan,
    vitamins: VitaminStore,
    emojis: CalendarEmojiStore,
    trainedDays: Set<LocalDate>,
    vitality: VitalityStore,
    vitalityRecord: List<DayVitality>,
    modifier: Modifier = Modifier,
) {
    // What each day's cell says about its points: "+85" and, if it fell short of 100, "-15" (see CellPointsLabel).
    val cellPoints = remember(vitalityRecord) { vitalityRecord.associate { it.date to it.cellPoints() } }
    // Weeks start on Monday, like the phone: row 0 of the list is the first week of the grid, five years back.
    val anchor = remember(store.today.year) { gridAnchor(store.today) }
    val rowCount = remember(store.today.year) { gridWeeks(store.today) }
    // The evening's skin-care product for every day from today to the end of what the plan is worked out for (the grid goes further than that: later days just show no code).
    val log = skin.log
    // The routine from the day it began, as far ahead as [GRID_PLAN_DAYS] (a day nobody ticked counts as followed).
    val plan = remember(store.careToday, skin.startedOn, skin.confirmFrom, log, skin.retired, store.workSchedule, uv) {
        skin.plan(store.careToday, GRID_PLAN_DAYS, store.workSchedule, uv).associateBy { it.date }
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = monthStartRow(anchor, month).coerceIn(0, rowCount - 1))
    // Scrolling to a month on request (the arrows, Today): a short way smoothly, a long way at once. While it runs the month in view isn't reported, so the title the button set stays.
    var jumping by remember { mutableStateOf(false) }
    LaunchedEffect(jump.nonce) {
        if (jump.nonce > 0) {
            jumping = true
            try {
                val target = monthStartRow(anchor, jump.month).coerceIn(0, rowCount - 1)
                if (kotlin.math.abs(target - listState.firstVisibleItemIndex) <= 8) listState.animateScrollToItem(target) else listState.scrollToItem(target)
            } finally {
                jumping = false
            }
        }
    }
    val reportMonth by rememberUpdatedState(onMonthShown)
    LaunchedEffect(listState, anchor) {
        snapshotFlow { monthShownAt(anchor, listState.firstVisibleItemIndex) }.collect { if (!jumping) reportMonth(it) }
    }
    // The month wheel turns with the weeks: where the grid is, as a position on the months' line, every time it moves (not for the place it starts at).
    val reportPosition by rememberUpdatedState(onPosition)
    LaunchedEffect(listState, anchor) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.drop(1).collect { (index, offset) ->
            val info = listState.layoutInfo
            val step = ((info.visibleItemsInfo.firstOrNull()?.size ?: 0) + info.mainAxisItemSpacing).coerceAtLeast(1)
            reportPosition(monthPositionAt(anchor, index, offset / step.toFloat()))
        }
    }
    val gap = 6.dp
    // Every ten to fifteen seconds today's cell grows a little, the two cells beside it give way and it shakes (see TodayPulse.kt), so today is easy to find.
    val pulse = rememberTodayPulse()
    BoxWithConstraints(modifier = modifier.devRef("1.2.1", "Scrolling weeks")) {
        // Six rows fill the height, as the old grid's six rows did, so a month at rest looks exactly as it always did.
        val rowHeight = (maxHeight - gap * 5) / 6
        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(gap),
            modifier = Modifier.fillMaxSize().drawWithContent {
                drawContent()
                // The white neon line where a month begins, over the rows (so the cells never cover half of it).
                val g = gap.toPx()
                // Kept inside the grid (with just enough room above and below for the line that runs between the first row and the weekday names, and the last row and the edge): a month that
                // begins in a row half scrolled out of view must not draw its line up over the title and the top bar.
                clipRect(left = -g, top = -g, right = size.width + g, bottom = size.height + g) {
                    listState.layoutInfo.visibleItemsInfo.forEach { info ->
                        firstOfMonthColumn(gridRowMonday(anchor, info.index))?.let { column -> drawMonthLine(column, info.offset.toFloat(), info.size.toFloat(), g) }
                    }
                }
            },
        ) {
        items(rowCount, key = { it }) { rowIndex ->
            val monday = gridRowMonday(anchor, rowIndex)
            // Which column of this week today is in (0 = Monday), or null if today is not in this week: the pulse needs it to find the two cells beside today's.
            val todayOffset = store.today.toEpochDay() - monday.toEpochDay()
            val todayColumn = if (todayOffset in 0..6) todayOffset.toInt() else null
            // The week with the selected day is drawn above the others, so the selected day's box and the light round it are never covered by the row under it.
            val hasSelected = selected.toEpochDay() - monday.toEpochDay() in 0..6
            Row(modifier = Modifier.fillMaxWidth().height(rowHeight).zIndex(if (hasSelected) 1f else 0f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                repeat(7) { col ->
                    val date = monday.plusDays(col.toLong())
                    val dots = store.habits
                        .filter { it.linkedToCalendar && it.id in store.habitsOn(date) }
                        .map { it.color }
                    // The events and tasks of the day — the same list the Selected day card shows for it.
                    val items = emojis.itemsOn(date, store.events, store.upcoming, store.today, store.workSchedule)
                    DayCell(
                        date = date,
                        inMonth = true, // every day is a real day of its own month now; the neon line says where a month begins, so nothing is dimmed
                        isToday = date == store.today,
                        isSelected = date == selected,
                        dots = dots,
                        // An event with no emoji is a small square marker; one with an emoji shows the emoji instead (below).
                        hasEvent = emojis.hasPlainEvent(items),
                        // What is on the day, as emoji: shaded until it is done, full colour once it is (see CalendarEmojiStore.itemsOn).
                        emojis = emojis.emojiMarks(items) + vitality.emojisOn(date), // + the bonus things done that day (the sauna, a massage), in full colour like a done event
                        // The supplements that are not every day: zinc and the amino acids (on days a workout was recorded) —
                        // solid when ticked, a little softer when only presumed, faded for a day to come, gone when said no to.
                        vitaminMarks = vitaminMarksOn(
                            date,
                            zinc,
                            supplementState(date, store.careToday, scheduled = !date.isAfter(store.careToday) && date in trainedDays, mark = vitamins.markOn(date, Supplement.AMINO_ACIDS), tickFrom = vitamins.tickFrom),
                        ),
                        // What the evening was or is: what was recorded, else the plan, faded until it is confirmed. A past day
                        // from after confirming began that wasn't confirmed has dropped off (nothing to show); one from before
                        // counts as followed. A rest night is left blank on purpose: nothing is put on, so there is nothing to mark.
                        evening = (log.usedOn(date) ?: plan[date]?.takeIf { !it.missed }?.eveningKind)?.takeIf { it != EveningKind.REST }?.let {
                            EveningMark(it, done = log.doneOn(date), assumed = date.isBefore(store.careToday) && !log.doneOn(date))
                        },
                        work = store.workSchedule.cellFor(date),
                        points = cellPoints[date],
                        onClick = { onSelect(date) },
                        dayOffMarker = date == dayOffTarget,
                        monthLine = monthLineEdges(date),
                        onHover = { on -> onHoverDay(date, on) },
                        modifier = Modifier.weight(1f).fillMaxHeight().todayPulse(pulse, pulseRole(col, todayColumn)),
                    )
                }
            }
        }
        }
    }
}

/** The skin-care product for a day's evening, and whether it has been done (solid) or is only planned (dimmer). */
private data class EveningMark(val kind: EveningKind, val done: Boolean, val assumed: Boolean = false)

private val cellTimeFmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")

/**
 * What a day's cell says about work: the first shift's times, or OFF on a day that has been read and has no shift, or nothing at all. The Calendar's
 * month grid and the 👾 card's calendar ([DayOffCalendar], the phone's file) show the same. ([CellWork] is in that file.)
 */
internal fun WorkSchedule.cellFor(date: LocalDate): CellWork? {
    val shift = shiftOn(date)
    return when {
        shift != null -> CellWork(start = shift.start.format(cellTimeFmt), end = shift.end.format(cellTimeFmt))
        isOff(date) -> CellWork(off = true)
        else -> null
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    inMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    dots: List<Color>,
    hasEvent: Boolean,
    emojis: List<DayEmoji>,
    vitaminMarks: List<DayVitaminMark>,
    evening: EveningMark?,
    work: CellWork?,
    // What the day banked and what it was short of (null: no record, or a day still to come).
    points: CellPoints?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    // The day the 👾 countdown goes to (2026-11-29): the 👾 lands in its corner and its cell glows green.
    dayOffMarker: Boolean = false,
    // Told when the pointer comes onto and leaves the cell (the countdown previews the day under the pointer while the calendar is armed).
    onHover: (Boolean) -> Unit = {},
    // Which edges of the cell face the white month line (see monthLineEdges): those sides of the cell are a little smaller.
    monthLine: MonthLineEdges = MonthLineEdges(),
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val hoverSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    val reportHover by androidx.compose.runtime.rememberUpdatedState(onHover)
    androidx.compose.runtime.LaunchedEffect(hovered) { reportHover(hovered) }
    // A cell that scrolls out of the list while the pointer is on it never hears the pointer leave: it says so itself, so the countdown is not left previewing a day that is gone.
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { reportHover(false) } }
    val fade = if (inMonth) 1f else 0.35f
    val numberSize = 24.dp
    val gap = 4.dp
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseStyle = LocalTextStyle.current // measure with the same font the Text will really use
    // Today wears a red neon frame — but when it also has a habit's colours inside it (2026-11-27) the frame is WHITE, so today is never lost among the habit colours or mistaken for one of them (a thin line round the edge since 2026-11-28).
    val whiteToday = isToday && dots.isNotEmpty()
    BoxWithConstraints(
        modifier = modifier
            // The selected day RISES (2026-11-28): its box lifts and grows a very little (never more than a third of the 6 dp between the cells, so it touches neither the cell beside it nor the white month line) and a soft white light
            // comes up INSIDE it (2026-11-29; SelectedDay.kt, the phone's file) — first, so that everything on the cell goes up with it.
            // The cells beside the white month line give up a little room on the side that faces it, so the line has air on both sides (MONTH_LINE_MARGIN_DP, 2026-12-01).
            .padding(
                start = if (monthLine.start) MONTH_LINE_MARGIN_DP.dp else 0.dp, top = if (monthLine.top) MONTH_LINE_MARGIN_DP.dp else 0.dp,
                end = if (monthLine.end) MONTH_LINE_MARGIN_DP.dp else 0.dp, bottom = if (monthLine.bottom) MONTH_LINE_MARGIN_DP.dp else 0.dp,
            )
            .selectedDay(isSelected, corner = 14.dp, gap = 6.dp, fade = fade)
            // Today's neon frame: its glow spills a little outside the cell, so it is drawn before the clip.
            .neonGlow(
                14.dp, enabled = isToday,
                color = if (whiteToday) NeonTodayWhite else NeonRed,
                brightness = if (whiteToday) NEON_TODAY_WHITE_GLOW_BRIGHTNESS else NEON_BRIGHTNESS,
                thickness = if (whiteToday) NEON_TODAY_WHITE_GLOW_THICKNESS else 1f,
            )
            // The day the 👾 countdown goes to is ringed in green neon (today keeps its own frame: the 👾 alone marks it).
            .dayOffGlow(dayOffMarker && !isToday, 14.dp)
            .clip(shape)
            // As on the phone, a day with a shift gets a faint extra tint.
            .background(
                when {
                    isSelected -> Color.White.copy(alpha = SELECT_FILL_ALPHA) // it was the lilac primaryContainer at 35%, with a lilac border: blue
                    work?.start != null -> Color.White.copy(alpha = 0.08f)
                    else -> Color.White.copy(alpha = 0.04f)
                },
            )
            // Two thin neon lines inside the cell, one near each side, in the colour of the habit(s) done that day (a quiet glow, not the shading the work days have); on today's white frame (a thin line round the edge)
            // they sit a little further in, clear of it.
            .habitNeon(dots, 14.dp, inset = if (whiteToday) HABIT_LINE_INSET_WHITE_TODAY_DP.dp else 0.dp, fade = fade)
            .neonLine(
                14.dp, enabled = isToday,
                color = if (whiteToday) NeonTodayWhite else NeonRed,
                core = if (whiteToday) NeonTodayWhiteCore else NeonCore,
                brightness = if (whiteToday) NEON_TODAY_WHITE_TUBE_BRIGHTNESS else NEON_BRIGHTNESS,
                thickness = if (whiteToday) NEON_TODAY_WHITE_TUBE_THICKNESS else 1f,
            )
            .hoverable(hoverSource)
            .clickable(onClick = onClick)
            .padding(7.dp),
    ) {
        // The 👾 sits in the middle of the cell, where nothing else is (the corners hold the work times, the skin-care letter and the habit marks); under the day's emoji when it has any.
        if (dayOffMarker) DayOffMarker(Modifier.align(if (emojis.isEmpty()) Alignment.Center else Alignment.BottomCenter))
        // When the user works (from the phone): "start–end" on ONE line to the right of the day number, in the
        // biggest size that fits what is left of the cell's width (cells shrink with the window). Only when even
        // the smallest doesn't fit does it fall back to two short lines under the number.
        val times = work?.takeIf { it.start != null }?.let { w ->
            buildAnnotatedString {
                withStyle(SpanStyle(color = colors.primary.copy(alpha = fade), fontWeight = FontWeight.SemiBold)) { append(w.start.orEmpty()) }
                withStyle(SpanStyle(color = colors.onSurfaceVariant.copy(alpha = fade))) { append("–" + w.end.orEmpty()) }
            }
        }
        val room = maxWidth - numberSize - gap - 2.dp
        val oneLineSize = times?.let { text ->
            listOf(12.sp, 11.sp, 10.sp, 9.sp).firstOrNull { size ->
                with(density) { measurer.measure(text, baseStyle.copy(fontSize = size), softWrap = false, maxLines = 1).size.width.toDp() } <= room
            }
        }
        val offBeside = work?.off == true && with(density) {
            measurer.measure("OFF", baseStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), softWrap = false, maxLines = 1).size.width.toDp()
        } <= room
        Row(modifier = Modifier.align(Alignment.TopStart), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(numberSize).background(if (isToday) colors.primary else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    date.dayOfMonth.toString(),
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                    color = if (isToday) colors.onPrimary else colors.onSurface.copy(alpha = fade),
                )
            }
            if (times != null && oneLineSize != null) {
                Spacer(Modifier.width(gap))
                Text(times, fontSize = oneLineSize, lineHeight = oneLineSize, maxLines = 1, softWrap = false)
            } else if (offBeside) {
                Spacer(Modifier.width(gap))
                Text("OFF", color = colors.onSurfaceVariant.copy(alpha = fade * 0.8f), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
        }
        // Too narrow for one line beside the number: the old stacked layout under it.
        if (work?.start != null && oneLineSize == null) {
            Column(modifier = Modifier.align(Alignment.TopStart).padding(top = numberSize + 3.dp)) {
                Text(work.start, color = colors.primary.copy(alpha = fade), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(work.end.orEmpty(), color = colors.onSurfaceVariant.copy(alpha = fade), fontSize = 11.sp, lineHeight = 13.sp)
            }
        } else if (work?.off == true && !offBeside) {
            Text(
                "OFF", color = colors.onSurfaceVariant.copy(alpha = fade * 0.8f), fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.TopStart).padding(top = numberSize + 3.dp),
            )
        }
        // Bottom right: tonight's skin-care product (a small coloured letter) and the event marker.
        Row(
            modifier = Modifier.align(Alignment.BottomEnd),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (evening != null) EveningChip(evening.kind, strength = (if (evening.done) 1f else if (evening.assumed) 0.8f else 0.55f) * fade)
            if (hasEvent) {
                Box(Modifier.size(7.dp).background(colors.tertiary.copy(alpha = fade), RoundedCornerShape(2.dp)))
            }
        }
        Row(modifier = Modifier.align(Alignment.BottomStart), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            dots.forEach { Dot(it.copy(alpha = fade), size = 9.dp) }
        }
        // Just above the habit dots: "Zn" on a zinc day, "AA" on a training day (outlined, unlike the skin-care letters).
        // Only when the cell has the room: not in a short cell, nor where the work times had to stack on two lines.
        val twoLineTimes = work?.start != null && oneLineSize == null
        // With the times stacked on two lines (a narrow cell, as the month grid is now the middle of three columns) there is room for them only when
        // the cell is tall enough, and not when the cell also has emoji in its middle: the marks then give way, as they always did.
        if (vitaminMarks.isNotEmpty() && maxHeight >= (if (twoLineTimes) 84.dp else 58.dp) && !(twoLineTimes && emojis.isNotEmpty())) {
            Row(modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                vitaminMarks.forEach { VitaminChip(it.mark, strength = fade * it.state.markStrength()) }
            }
        }
        // The day's points, at the right in the middle of the cell (the top has the times, the bottom the skin-care letter and the habit marks): only where the cell is tall enough to have room.
        if (points != null && maxHeight >= 58.dp) CellPointsLabel(points, fade, Modifier.align(Alignment.CenterEnd))
        // In the middle of the cell: the day's events and tasks as emoji — shaded while still to do, full colour once done.
        if (emojis.isNotEmpty()) {
            val shown = emojis.take(3)
            Row(
                modifier = Modifier.align(Alignment.CenterStart).padding(top = if (twoLineTimes) 22.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                shown.forEach { Text(it.emoji, fontSize = 18.sp, lineHeight = 20.sp, maxLines = 1, softWrap = false, modifier = Modifier.alpha(fade * if (it.done) 1f else SHADED_EMOJI)) }
                if (emojis.size > shown.size) Text("+${emojis.size - shown.size}", fontSize = 10.sp, color = colors.onSurfaceVariant.copy(alpha = fade), maxLines = 1, softWrap = false)
            }
        }
    }
}

/**
 * The day's points in its cell (2026-11-30, "show me how many plus points I've gathered or minus points on each date"): "+85" in green — what the day banked, out of 100 — and, in red under it, "−15": what it fell short of 100
 * (a vitamin missed, the skin care not done, a bad habit). Nothing red on a day that was not short; for today it is what has been banked so far and what has already gone.
 */
@Composable
internal fun CellPointsLabel(points: CellPoints, fade: Float, modifier: Modifier = Modifier) {
    Column(modifier = modifier.devRef("1.2.4", "Points in the day"), horizontalAlignment = Alignment.End) {
        Text("+${points.plus}", color = NeonGreen.copy(alpha = 0.9f * fade), fontSize = 11.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
        if (points.minus > 0) Text("−${points.minus}", color = DamageRed.copy(alpha = 0.9f * fade), fontSize = 10.sp, lineHeight = 11.sp, maxLines = 1, softWrap = false)
    }
}

/** How strongly a row in the To do list's "Later" part is drawn (the things that are resting until their day is near). */
private const val LATER_ROW_STRENGTH = 0.5f

/** How faint an emoji is drawn while what it stands for is not done yet (it was 0.32; raised 5%, 0.32 x 1.05, so they show ever so slightly more). */
internal const val SHADED_EMOJI = 0.336f
/**
 * The Journal card (until 2026-11-21 it was the Tasks card: it holds things tied to different dates, so it is named for that). Since 2026-11-26 it is at the top of the LEFT column, above
 * the Supplements card, and holds only the selected day's part: **Add task** at the left, the selected day's date at the right, then the habits to record on that day and the row of
 * recurring things to tick off. The header opens and closes it. Pick another day on the Calendar and the day part changes with it. (The Upcoming list that used to be its second half is
 * the Upcoming card, [UpcomingCard], at the top of the right column; the table of the day's events and tasks, PC1.4.6, is gone: what is on a day is on the month grid.)
 */
@Composable
private fun JournalCard(store: DesktopStore, date: LocalDate, link: LinkController?, emojis: CalendarEmojiStore, frequent: List<String>, vitality: VitalityStore) {
    var open by remember { mutableStateOf(true) }
    GlassCard(modifier = Modifier.fillMaxWidth().devRef("1.4", "Journal card")) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = if (open) 8.dp else 0.dp).clip(RoundedCornerShape(8.dp)).clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Journal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (open) "▾" else "▸", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (open) SelectedDayPart(store, date, link, emojis, frequent, vitality)
    }
}

/**
 * The Upcoming card (PC1.16, 2026-11-26): the Upcoming list on its own, at the very top of the right column — under the 👾 countdown card (PC1.14) when that is showing, above the
 * Vitality card (PC1.15). It was the second half of the Journal card; the numbers inside it (1.4.7 the list, its rows 1.4.7.n, 1.4.13 the ⏳ button, 1.4.14 its window, 1.4.15 Undo) are unchanged.
 * The ⏳ button sits in its header: it sets how many days ahead each recurring thing shows up.
 */
@Composable
private fun UpcomingCard(store: DesktopStore, date: LocalDate, link: LinkController?, emojis: CalendarEmojiStore, frequent: List<String>) {
    var choosingLead by remember { mutableStateOf(false) }
    GlassCard(modifier = Modifier.fillMaxWidth().devRef("1.16", "Upcoming card")) {
        UpcomingPart(store, link, emojis, date, frequent, onChooseLead = { choosingLead = true })
    }
    if (choosingLead) JournalLeadDialog(store, emojis, onClose = { choosingLead = false })
}

/** The selected day's date as the Journal shows it, at the right of its first row: "Sat 21 Nov 2026". */
private val journalDateFmt = DateTimeFormatter.ofPattern("EEE d MMM yyyy")

/**
 * The selected day: **Add task** at the left and its date at the right ("TODAY" under it when it is today), then the habits to record on it and the recurring things to tick off
 * ([RecurringRow]). Pick another day and all of it changes with it.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedDayPart(store: DesktopStore, date: LocalDate, link: LinkController?, emojis: CalendarEmojiStore, frequent: List<String>, vitality: VitalityStore) {
    // With the phone's data a tap is sent to the phone (it applies its own rules and answers with what
    // it now holds); this says what went wrong if it couldn't.
    var problem by remember(date) { mutableStateOf<String?>(null) }
    var addingTask by remember { mutableStateOf(false) }
    val phoneData = store.readOnly && link != null
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // One button: a task is either something to do once or something that comes round every so many days, weeks, months or years.
            if (phoneData) OutlinedButton(onClick = { addingTask = true }, modifier = Modifier.devRef("1.4.5", "Add task button")) { Text("Add task") }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.devRef("1.4.2", "Selected day's date")) {
                Text(date.format(journalDateFmt), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                if (date == store.today) {
                    Text("TODAY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
            }
        }
        // The habits, each as just its emoji (its name shows when the pointer rests on it): tap one to record it on this day,
        // tap it again to clear it. The streak habit is worked out, never recorded, so it has no button.
        val recorded = store.logs[date] ?: emptySet()
        val loggable = store.habits.filter { !it.isStreak }
        if (loggable.isNotEmpty()) {
            Text("Habits", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.devRef("1.4.3", "Habit buttons"),
            ) {
                loggable.forEach { habit ->
                    EmojiButton(
                        habit = habit,
                        on = habit.id in recorded,
                        // What it is worth, under the emoji: "+10", or a minus for a bad habit (the ⚙ on the Vitality card sets it).
                        points = vitality.habitPoints(habit, store.habits),
                        enabled = if (phoneData) !link!!.editing else !store.readOnly,
                        onClick = {
                            if (phoneData) {
                                problem = null
                                link!!.setHabit(date, habit.id, logged = habit.id !in recorded) { result ->
                                    if (result is EditResult.Failed) problem = result.message
                                }
                            } else {
                                store.toggleHabit(date, habit.id)
                            }
                        },
                    )
                }
            }
        }
        problem?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }
    }
    if (addingTask && link != null) AddTaskDialog(date, store.today, link, emojis, frequent, store.upcoming, store.workSchedule) { addingTask = false }
}

/**
 * The recurring things, just below the habits: a row of emoji that goes sideways (a bar under it when there are more than fit) with one button for each task or event the phone has that comes round
 * again (each title once, the soonest due first). Press one to say it is **done**, on the day selected on the Calendar (today when that is still to come) — the same tick as the Upcoming list's — and
 * press it again to take that back. Done ones are in full colour; the rest are a little shaded. What it was last done and when it is next due are in the Upcoming list under it. Nothing is drawn when
 * nothing recurs.
 */
@Composable
private fun RecurringRow(store: DesktopStore, emojis: CalendarEmojiStore, selected: LocalDate) {
    val items = recurringItems(store.upcoming) { emojis.shownDue(it, store.today, store.workSchedule).date }
    if (items.isEmpty()) return
    val doneDay = completionDay(selected, store.today)
    Text("Recurring", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
    val scroll = rememberScrollState()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(scroll).devRef("1.4.9", "Recurring buttons"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEachIndexed { index, item ->
                // Lit only for the day it was done ON: a tick made on the 18th is not shown as pressed on the 19th, the 20th or any later day (the Upcoming list's own tick still says it is done).
                val lit = emojis.doneOn(item.title, item.due) == doneDay
                val last = emojis.lastDone(item.title)
                RecurringButton(
                    emoji = emojis.displayFor(item.title).take(2).joinToString("").ifEmpty { "🔁" },
                    done = lit,
                    tip = item.title + " — " + (last?.let { "last done " + if (it == store.today) "today" else it.format(shortDateFmt) } ?: "not done yet"),
                    modifier = Modifier.devRef("1.4.9.${index + 1}", "Recurring (${item.title})"),
                ) {
                    // Lit: pressing takes that day's tick back. Not lit: it records the thing as done on THIS day (moving the day if another had been ticked).
                    if (lit) emojis.undo(item.title, item.due) else emojis.complete(item.title, item.due, doneDay, judgedDue = nextDueDate(item, emojis.doneOn(item.title, item.due), emojis.shownDue(item, store.today, store.workSchedule).date))
                }
            }
        }
        if (scroll.maxValue > 0) HorizontalScrollbar(adapter = rememberScrollbarAdapter(scroll), modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
    }
}

/** One recurring thing as only its emoji (its name and when it was last done show when the pointer rests on it): in full colour on a filled square once it is done, a little shaded until then. */
@Composable
private fun RecurringButton(emoji: String, done: Boolean, tip: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val colors = MaterialTheme.colorScheme
    Tip(tip) {
        Box(
            modifier = modifier
                .size(34.dp)
                .clip(shape)
                .background(if (done) colors.primary.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.06f))
                .border(if (done) 1.5.dp else 0.dp, if (done) colors.primary else Color.Transparent, shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(emoji, fontSize = 17.sp, lineHeight = 19.sp, maxLines = 1, softWrap = false, modifier = Modifier.alpha(if (done) 1f else 0.6f))
        }
    }
}

/** A task not done on a day that has already passed. */
internal fun DayItem.isOverdue(date: LocalDate, today: LocalDate): Boolean = !done && kind == UpcomingKind.TASK && date.isBefore(today)

/** What a row of the table says on its right: Done; an event's time, or "All day"; Overdue for a task whose day has passed; otherwise Due. */
internal fun DayItem.whenLabel(date: LocalDate, today: LocalDate): String = when {
    done -> "Done"
    kind == UpcomingKind.EVENT -> time ?: "All day"
    isOverdue(date, today) -> "Overdue"
    else -> "Due"
}

/** Whether a row gets the small repeat symbol: it comes round again (the phone's label says how, e.g. "Every week"; the symbol's tip shows it). */
internal fun DayItem.repeats(): Boolean = labelRepeats(repeat)

/** The small pen at the right of a row: opens the window to change or delete that task (or event), give it an emoji, or mark it done on a day. */
@Composable
private fun RowPen(onClick: () -> Unit, modifier: Modifier = Modifier) {
    EditButton("Edit", modifier.padding(start = 8.dp), onClick)
}

@Composable
private fun InformationCard(store: DesktopStore, dayOff: DayOffTimerStore?, dayOffClock: () -> ZonedDateTime, dayOffOpen: Boolean, onToggleDayOff: () -> Unit, previewDate: LocalDate?) {
    GlassCard(modifier = Modifier.fillMaxWidth().devRef("1.6", "Habits card")) {
        // The 👾 with the time left in small type, at the right of the title (2026-11-29): it shows and hides the countdown card.
        CardTitle("Habits", trailing = {
            if (dayOff != null) DayOffChip(store, dayOff, dayOffClock, open = dayOffOpen, onClick = onToggleDayOff, previewDate = previewDate)
        })
        store.infoLines().forEach { line ->
            Text(
                line.text,
                color = line.habit.color,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 3.dp),
            )
        }
    }
}

/** The day a tick on the Upcoming list records: the day selected on the Calendar, or today when that day is still to come. */
internal fun completionDay(selected: LocalDate, today: LocalDate): LocalDate = if (selected.isAfter(today)) today else selected

/** One thing on the phone's Upcoming list worked out for the day looked at: where the phone has it, whether it was ticked off here, and how the row is shown (null: not listed today). */
private data class UpcomingEntry(val item: UpcomingItem, val shown: SmartDate, val doneOn: LocalDate?, val show: UpcomingShow?)

/**
 * The Upcoming list (the Upcoming card, [UpcomingCard]), as of the day selected on the Calendar. **Something that doesn't recur is always listed, at full strength.** **Something that recurs stays out of
 * the list until it is a few days from being due** (its lead — 2 days for the bed sheets, 3 for the water change, 4 for the haircut, 3 for anything else; the ⏳ button changes them), then
 * appears dimly and **gets brighter every day until the day it is due**; after that it is at full strength and says **how many days overdue** it is. No dates are shown — only "Today", "Tomorrow",
 * "in 3 days", "2 days overdue". The tick is the app's neon ✓ at the right end of the row: pressing it marks the thing done on the day selected (today if that is still to come) and **sends a
 * recurring thing on to its next date** (counted from the day it was done), so it leaves the list until that gets close; a one-off simply leaves. A line at the top says what was just ticked, with
 * Undo. Tap the emoji to choose or change it. Done and emoji are kept on this PC only (see [CalendarEmojiStore]); the phone isn't told. The Recurring row at the bottom of the card (2026-12-01; it was in the Journal card) ticks the same things on any day, with a + beside it that adds an event.
 */
@Composable
private fun UpcomingPart(store: DesktopStore, link: LinkController?, emojis: CalendarEmojiStore, selected: LocalDate, frequent: List<String>, onChooseLead: () -> Unit) {
    var choosing by remember { mutableStateOf<UpcomingItem?>(null) }
    var editing by remember { mutableStateOf<String?>(null) }
    // The drop-down at the top right: the whole list, with what is resting until its day gets near (2026-12-01).
    var showAll by remember { mutableStateOf(false) }
    var addingEvent by remember { mutableStateOf(false) }
    // The last thing ticked off (it has left the list), so a slip of the mouse can be undone.
    var ticked by remember(selected) { mutableStateOf<UpcomingItem?>(null) }
    val phoneData = store.readOnly && link != null
    val doneDay = completionDay(selected, store.today)
    val entries = store.upcoming.map { item ->
        val shown = emojis.shownDue(item, store.today, store.workSchedule)
        val doneOn = emojis.doneOn(item.title, item.due)
        UpcomingEntry(item, shown, doneOn, upcomingShow(item, doneOn, shown.date, selected, emojis.leadFor(item.title)))
    }
    val listed = entries.filter { it.show != null }.sortedBy { it.show!!.due }
    // Everything not in the list yet (a recurring thing resting until its day is near, an event further off than two and a half weeks), shown dimly under the list when the drop-down is open.
    val later = entries.filter { e -> e.show == null && !(e.doneOn != null && (!e.item.recurs() || !canCountNext(e.item))) }.map { e ->
        val due = if (e.item.recurs()) nextDueDate(e.item, e.doneOn, e.shown.date) else e.shown.date
        e.copy(show = UpcomingShow(due, LATER_ROW_STRENGTH, dueLabel(due, selected), due.isBefore(selected)))
    }.sortedBy { it.show!!.due }
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().devRef("1.4.7", "Upcoming list")) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("To do", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            // When do the recurring things show up in the To do list? (opens the window that sets how many days ahead each one appears, or "always")
            CardButton("⏳", "When recurring things show up in the To do list", Modifier.devRef("1.4.13", "When recurring things show up button"), fontSize = 12.sp, onClick = onChooseLead)
            Spacer(Modifier.width(6.dp))
            // The drop-down arrow: the whole list, resting things and far-off events included.
            ExpandToggle(showAll, if (showAll) "Show only what is due soon" else "Show everything, including what is resting", Modifier.devRef("1.4.16", "Show everything button"), onClick = { showAll = !showAll })
        }
        if (listed.isEmpty()) {
            Text("Nothing coming up.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        } else {
            Text(
                "Tick one off to mark it done " + if (doneDay == store.today) "today" else "on ${doneDay.format(shortDateFmt)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        ticked?.let { item ->
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("✓ ${item.title} done", style = MaterialTheme.typography.labelMedium, color = NeonGreen, modifier = Modifier.weight(1f, fill = false))
                TextButton(onClick = { emojis.undo(item.title, item.due); ticked = null }, modifier = Modifier.devRef("1.4.15", "Undo button")) { Text("Undo") }
            }
        }
        listed.forEachIndexed { index, entry ->
            val item = entry.item
            val show = entry.show!!
            UpcomingRow(
                item,
                emoji = emojis.displayFor(item.title),
                show = show,
                lastDone = emojis.lastDone(item.title)?.let { doneAgo(it, store.today) },
                repeatMark = { markModifier ->
                    TaskRepeatMark(item.title, item.repeat, true, item.due, entry.shown, emojis, "1.4.7.${index + 1}.1", markModifier)
                },
                tickTip = "Done " + if (doneDay == store.today) "today" else "on ${doneDay.format(shortDateFmt)}",
                onTick = {
                    emojis.complete(item.title, item.due, doneDay, judgedDue = show.due)
                    ticked = item
                },
                onEmoji = { choosing = item },
                onEdit = if (phoneData) ({ editing = item.id }) else null,
                refBase = "1.4.7.${index + 1}",
                modifier = Modifier.devRef("1.4.7.${index + 1}", "Upcoming item ${index + 1}"),
            )
        }
        if (showAll && later.isNotEmpty()) {
            Text("Later", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            later.forEachIndexed { i, entry ->
                val item = entry.item
                val show = entry.show!!
                UpcomingRow(
                    item,
                    emoji = emojis.displayFor(item.title),
                    show = show,
                    lastDone = emojis.lastDone(item.title)?.let { doneAgo(it, store.today) },
                    repeatMark = { markModifier ->
                        TaskRepeatMark(item.title, item.repeat, true, item.due, entry.shown, emojis, "1.4.7.${listed.size + i + 1}.1", markModifier)
                    },
                    tickTip = "Done " + if (doneDay == store.today) "today" else "on ${doneDay.format(shortDateFmt)}",
                    onTick = {
                        emojis.complete(item.title, item.due, doneDay, judgedDue = show.due)
                        ticked = item
                    },
                    onEmoji = { choosing = item },
                    onEdit = if (phoneData) ({ editing = item.id }) else null,
                    refBase = "1.4.7.${listed.size + i + 1}",
                    modifier = Modifier.devRef("1.4.7.${listed.size + i + 1}", "To do item ${listed.size + i + 1} (later)"),
                )
            }
        }
        // At the bottom (2026-12-01): the recurring things as one row of emoji to tick, and a + that adds an event (a date, an emoji and a name).
        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) { RecurringRow(store, emojis, selected) }
            if (phoneData) CardButton("＋", "Add an event", Modifier.padding(start = 8.dp).devRef("1.4.17", "Add event button"), fontSize = 15.sp, onClick = { addingEvent = true })
        }
    }
    if (addingEvent && link != null) AddEventDialog(selected, store.today, link, emojis, frequent) { addingEvent = false }
    choosing?.let { item ->
        EmojiPickerDialog(item.title, emojis.emojiFor(item.title), frequent, onChoose = { emojis.setEmoji(item.title, it) }, onClose = { choosing = null })
    }
    editing?.let { ref -> if (link != null) EditItemDialog(ref, store, link, emojis, frequent) { editing = null } }
}

/**
 * One row of the Upcoming list: its emoji (tap to choose one), its title with the small repeat symbol for what comes round again and, under it, when it was last done in words ("last done 5 days
 * ago"), then at the right how far off it is ("Today", "in 3 days", "2 days overdue" — in red) and the neon ✓. The whole row is drawn at [UpcomingShow.strength]: dim when a recurring thing has just
 * come into view, brighter each day, full on the day it is due.
 */
@Composable
private fun UpcomingRow(
    item: UpcomingItem,
    emoji: List<String>,
    show: UpcomingShow,
    lastDone: String?,
    repeatMark: @Composable (Modifier) -> Unit,
    tickTip: String,
    onTick: () -> Unit,
    onEmoji: () -> Unit,
    onEdit: (() -> Unit)?,
    refBase: String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = modifier.fillMaxWidth().alpha(show.strength).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        // Its emoji, shaded because it is not done; tap to choose or change it ("＋" when it has none).
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 28.dp, minHeight = 28.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onEmoji),
            contentAlignment = Alignment.Center,
        ) {
            if (emoji.isEmpty()) {
                Text("＋", fontSize = 14.sp, color = colors.onSurfaceVariant.copy(alpha = 0.45f))
            } else {
                Text(emoji.take(2).joinToString(""), fontSize = 18.sp, lineHeight = 20.sp, maxLines = 1, softWrap = false, modifier = Modifier.alpha(SHADED_EMOJI))
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 6.dp)) {
            // The title, and — for what comes round again — the small repeat symbol straight after it (the words are in its hover tip).
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, color = colors.onSurface, modifier = Modifier.weight(1f, fill = false))
                if (labelRepeats(item.repeat)) repeatMark(Modifier.padding(start = 6.dp))
            }
            lastDone?.let { Text("last done $it", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant) }
        }
        Text(
            show.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (show.overdue) FontWeight.SemiBold else FontWeight.Normal,
            color = if (show.overdue) colors.error else if (show.label == "Today") colors.tertiary else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        if (onEdit != null) RowPen(onEdit, Modifier.devRef("$refBase.2", "Edit (upcoming item)"))
        NeonTick(done = false, presumed = false, tip = tickTip, modifier = Modifier.devRef("$refBase.3", "Upcoming tick"), onClick = onTick)
    }
}
