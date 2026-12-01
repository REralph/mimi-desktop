package com.example.a2desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.a2desktop.data.DataSource
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.CalendarEmojiStore
import com.example.a2desktop.data.CareSender
import com.example.a2desktop.data.CareSync
import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.promoteToSharedSupplements
import com.example.a2desktop.data.DayOffTimerStore
import com.example.a2desktop.data.VitalityStore
import com.example.a2desktop.data.JobsStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.WeatherStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.link.EditResult
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.NetworkWatch
import com.example.a2desktop.logic.CareState
import com.example.a2desktop.logic.ClipboardAccess
import com.example.a2desktop.logic.SystemClipboard
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Page(val label: String, val glyph: String) {
    CALENDAR("Calendar", "📅"),
    GYM("Gym", "🏋️"),
    DREAMS("Dreams", "🌙"),
    SKIN_CARE("Skin care", "🧴"),
    LIFE("Life", "⏳"),
    JOBS("Jobs", "💼"),
    PHONE("Phone", "📱"),
}

private val clockFmt = DateTimeFormatter.ofPattern("HH:mm")
private val dayClockFmt = DateTimeFormatter.ofPattern("d MMM HH:mm")

/** "14:32" today, "13 Oct 14:32" otherwise. */
fun clockText(millis: Long, today: java.time.LocalDate = java.time.LocalDate.now()): String {
    val time = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    return time.format(if (time.toLocalDate() == today) clockFmt else dayClockFmt)
}

/** The whole desktop app: a navigation bar along the top and the current page under it. */
@Composable
fun A2App(
    store: DesktopStore,
    link: LinkController,
    initialPage: Page = Page.CALENDAR,
    clipboard: ClipboardAccess = SystemClipboard,
    // What has been ticked off in the skin-care routine. Kept in memory only unless the app passes the real one.
    skinCare: SkinCareStore = remember { SkinCareStore() },
    // The UV forecast for the skin-care plan. With no service (the default here) it never touches the internet.
    weather: WeatherStore = remember { WeatherStore() },
    // What the user chose on the Vitamins card (zinc every day or not, magnesium tablets). Memory-only unless the app passes the real one.
    vitamins: VitaminStore = remember { VitaminStore() },
    // The emoji on the Calendar's events and tasks, and what is ticked off as done. Memory-only unless the app passes the real one.
    emojis: CalendarEmojiStore = remember { CalendarEmojiStore() },
    // Reference mode (called Developer mode in the code; the switch before Phone): numbered labels on every group of information. Off at start.
    dev: DevMode = remember { DevMode() },
    // Which phone this PC's own earlier skin-care and supplements record has been joined to. Memory-only unless the app passes the real one.
    careSync: CareSync = remember { CareSync() },
    // The jobs being applied for and what the emails say about them. Memory-only, with no Gmail, unless the app passes the real one.
    jobs: JobsStore = remember { JobsStore() },
    // Whether the Jobs page opens on its Connect Gmail view (reached from the button in the Jobs header; used by previews and tests).
    initialConnectOpen: Boolean = false,
    // The supplements added with the + button on the Supplements card, what was ticked and the "why I take it" notes. Memory-only unless the app passes the real one.
    supplements: CustomSupplementStore = remember { CustomSupplementStore() },
    // Which habits count as bad for the Vitality card. Memory-only unless the app passes the real one.
    vitality: VitalityStore = remember { VitalityStore() },
    // How the Supplements and Skin care cards are shown (full size always, or minimised): memory-only unless the app passes the real one.
    cardPrefs: com.example.a2desktop.data.CardPrefsStore = remember { com.example.a2desktop.data.CardPrefsStore(null, cardsStartExpanded()) },
    // Whether Mimi starts with Windows (the switch in the top bar). Memory-only and unable to touch Windows unless the app passes the real one.
    startup: com.example.a2desktop.data.StartupLaunch = remember { com.example.a2desktop.data.StartupLaunch.inMemory() },
    // The request the Settings → Copy data pencil edits (it goes after "My specific request:" in the copy). Memory-only unless the app passes the real one.
    copyData: com.example.a2desktop.data.CopyDataStore = remember { com.example.a2desktop.data.CopyDataStore() },
    // The time the Day off countdown aims at (08:30 until changed). Memory-only unless the app passes the real one.
    dayOff: DayOffTimerStore = remember { DayOffTimerStore() },
    // The time now, for the Day off countdown (a fake one in tests).
    dayOffClock: () -> ZonedDateTime = ::defaultDayOffClock,
    // Whether the 👾 countdown card (top of the Calendar's right column) is showing as the app opens. The app itself passes true; previews and tests leave it hidden.
    initialDayOffOpen: Boolean = false,
    // The slow starry-snow background behind every page. On, except in the tests (their build sets `a2desktop.stars` to `off`: their pictures must not move).
    stars: Boolean = System.getProperty("a2desktop.stars") != "off",
) {
    var page by remember { mutableStateOf(initialPage) }
    // Whether the 👾 countdown card is showing on the Calendar: the button in the top bar (or the card's ✕) shows and hides it.
    var dayOffOpen by remember { mutableStateOf(initialDayOffOpen) }
    // The settings drop-down at the far right of the top bar (2026-11-26): open or shut.
    var settingsOpen by remember { mutableStateOf(false) }
    // The Connect Gmail view belongs to Jobs: it is opened from the Jobs page header, and any tap in the top bar goes back to the Jobs table.
    var connectOpen by remember { mutableStateOf(initialConnectOpen) }

    // The skin-care and supplements record lives on the PHONE (so both apps show the same thing): while the phone sends it, the two
    // stores show it and send their changes there. The first time this PC meets a phone that keeps it, this PC's own earlier record is
    // folded into the phone's — once, after a copy of the files is kept — so nothing already recorded is lost. A phone app that doesn't
    // keep the record yet leaves the stores as they were, keeping their own on this PC.
    var joining by remember { mutableStateOf(false) }
    var joinedCount by remember { mutableStateOf(0) } // counts the joinings that went through, so the effect runs again even when the phone's record came back unchanged
    LaunchedEffect(store.care, store.deviceName, store.phoneFeatures, joining, joinedCount) {
        val record = store.care
        val device = store.deviceName
        if (record == null || device == null) {
            skinCare.sender = null
            vitamins.sender = null
            supplements.sender = null
        } else if (!careSync.isMerged(device)) {
            if (!joining) {
                joining = true
                skinCare.keepCopyBeforePhone()
                vitamins.keepCopyBeforePhone()
                link.sendCare(emptyList(), CareState(skinCare.state, vitamins.state).toWire()) { result ->
                    if (result is EditResult.Done) {
                        careSync.markMerged(device)
                        joinedCount++
                    }
                    joining = false
                }
            }
        } else {
            val sender = CareSender { commands, onDone -> link.sendCare(commands, null, onDone) }
            skinCare.sender = sender
            vitamins.sender = sender
            skinCare.applyRemote(record.skin)
            vitamins.applyRemote(record.vitamins)
            // The supplements added with + are the phone's list too, once the phone keeps them: this PC's own list is handed over once, then it follows the phone's (an older phone app leaves them as they were, on this PC only).
            if (store.phoneKeepsAddedSupplements) supplements.followPhone(record.vitamins, sender, device) else supplements.sender = null
        }
    }

    // The clove and the garlic (added by hand on this PC) are handed over to the phone once a phone that keeps them is connected: begun in the record, their ticks carried across, then the hand-added entries go (see promoteToSharedSupplements).
    // It runs after the effect above (which sets the sender) and again whenever the phone's record, what it can do or the list added by hand changes.
    LaunchedEffect(store.care, store.phoneFeatures, supplements.items, joining, joinedCount) {
        promoteToSharedSupplements(store, vitamins, supplements)
    }

    // The skin-care routine counts from the first day it is looked at, and confirming (tonight's routine, the zinc
    // dose) begins that day too — an evening or dose that isn't confirmed drops off the next day — so remember it.
    LaunchedEffect(store.careToday) {
        // The day the skin care and the supplements began is noted as the CARE day (it begins at 03:00), like everything else they do.
        skinCare.ensureStarted(store.careToday)
        vitamins.ensureStarted(store.careToday)
    }

    // The forecast, refreshed quietly: once as the app opens (only if the one held is older than a few hours)
    // and every half hour after. Does nothing until the user has chosen a town on the Skin care page.
    LaunchedEffect(weather) {
        while (true) {
            weather.refresh()
            delay(30 * 60_000L)
        }
    }

    // Which page the app opens on is the first line of its usage in the activity log (see diag/AppLog.kt: names only, never content).
    LaunchedEffect(Unit) { AppLog.info("page", page.name, "opened_on" to true) }

    // The jobs folder is looked at again every few seconds, whatever page is showing, so a job folder you add to it turns up on the Jobs
    // page (numbered) by itself. Nothing is redrawn when nothing changed.
    LaunchedEffect(jobs) { jobs.watchFolders() }

    // Keep "today" current and the phone's data fresh without anyone pressing anything: every 15 s while the phone answers; while it doesn't (it may be asleep, off the
    // Wi-Fi or still starting up) the looks start quick — 2 s, 3 s, 5 s, then every 8 s — and ease off the longer it stays away, never slower than every two minutes (see
    // LinkSchedule). Whatever was changed here meanwhile goes across the moment the phone answers. The first sync happens as the app opens. A look also happens at once
    // when something asks for one (link.nudge): the phone's own "I'm here" (HelloListener), this window coming to the front, this PC's network changing or this PC waking up.
    LaunchedEffect(Unit) {
        while (true) {
            withTimeoutOrNull(link.nextLookDelayMillis()) { link.waitForNudge() }
            if (link.pairing != null) {
                link.refreshQuietly()
                link.awaitLook() // the next pause depends on how this look went
            }
        }
    }
    // "Today" moves on its own timer, whatever the phone is doing.
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            store.refreshToday()
        }
    }
    // The window coming to the front is a reason to look now. The first reading is only how the window opened (the app looks at the phone as it opens anyway), not the window coming forward.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    var focusSeen by remember { mutableStateOf(false) }
    LaunchedEffect(windowFocused) {
        if (windowFocused && focusSeen && link.pairing != null) link.nudge("the window came to the front")
        focusSeen = true
    }
    LaunchedEffect(Unit) {
        val watch = NetworkWatch()
        while (true) {
            delay(5_000)
            val why = withContext(Dispatchers.IO) { watch.poll() }
            if (why != null && link.pairing != null) link.nudge(why)
        }
    }

    // A Surface (not just a background) so every Text that doesn't set its own colour inherits the
    // light "on background" colour instead of Compose's default black.
    CompositionLocalProvider(LocalDevMode provides dev) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Behind everything: stars and snow drifting slowly across the black.
                if (stars) StarfieldBackground()
                Column(modifier = Modifier.fillMaxSize()) {
                    NavBar(
                        current = page, linkReachable = link.reachable, linkPaired = link.pairing != null, dev = dev, clipboard = clipboard,
                        settingsOpen = settingsOpen, onToggleSettings = { settingsOpen = !settingsOpen },
                        onSelect = { connectOpen = false; page = it; AppLog.info("page", it.name) },
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            page == Page.PHONE -> PhonePage(store, link)
                            // Skin care lives on this PC: it needs nothing from the phone (work times, if any, just help).
                            page == Page.SKIN_CARE -> SkinCarePage(skinCare, weather, store.workSchedule, store.careToday)
                            // Jobs lives on this PC too: its folders and Gmail need nothing from the phone.
                            page == Page.JOBS ->
                                if (connectOpen) ConnectPage(jobs, onBack = { connectOpen = false })
                                else JobsPage(jobs, onOpenConnect = { connectOpen = true })
                            // Nothing has come from the phone yet: say so, rather than show anything made up.
                            store.source == DataSource.NONE -> NoDataPage(page, link, onOpenPhonePage = { page = Page.PHONE })
                            page == Page.CALENDAR -> CalendarPage(
                                store, link, skinCare, weather, vitamins, emojis, supplements, vitality,
                                cardPrefs = cardPrefs,
                                dayOff = dayOff, dayOffClock = dayOffClock, dayOffOpen = dayOffOpen, onCloseDayOff = { dayOffOpen = false },
                                // The 👾 chip on the Habits card (PC1.6.1) shows and hides the countdown card (the top bar's 👾, PC0.5, moved there on 2026-11-29).
                                onToggleDayOff = {
                                    dayOffOpen = !dayOffOpen
                                    AppLog.info("action", "day-off panel ${if (dayOffOpen) "opened" else "closed"}")
                                },
                            )
                            page == Page.GYM -> GymPage(store)
                            page == Page.DREAMS -> DreamsPage(store, clipboard, link)
                            page == Page.LIFE -> LifePage(store)
                        }
                    }
                }
                // The settings drop-down: drops from the ⚙ at the right of the top bar, as tall as its items need, over the page (a click anywhere else puts it away).
                SettingsDropdown(open = settingsOpen, startup = startup, onClose = { settingsOpen = false }, store = store, copyData = copyData, clipboard = clipboard)
                // The numbered labels: a separate layer above everything, so they can't move what is underneath.
                if (dev.enabled) DevOverlay(dev, clipboard)
            }
        }
    }
}

/**
 * The bar along the top of every page: the name at the left, the pages after it, and at the right the Reference mode switch, the 👾 button
 * (just the emoji; it shows and hides the countdown card) and Phone.
 */
@Composable
private fun NavBar(
    current: Page, linkReachable: Boolean, linkPaired: Boolean, dev: DevMode, clipboard: ClipboardAccess,
    settingsOpen: Boolean, onToggleSettings: () -> Unit, onSelect: (Page) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(NAV_BAR_DP.dp)
            .devRef("0.1", "Navigation bar")
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.06f))
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.padding(end = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Mimi", fontSize = 21.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("desktop", fontSize = 9.sp, lineHeight = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Page.entries.filter { it != Page.PHONE }.forEach { NavItem(it, it == current) { onSelect(it) } }
        }
        // The Reference mode button (a plain button with a white neon line under it while it is on); Start with Windows moved into the settings drop-down at the far right.
        DevToggle(dev, clipboard)
        Spacer(Modifier.width(12.dp))
        // Phone is just the retro jelly phone, big (no word under it), lit by its own neon (2026-11-27, see PhoneStatusIcon.kt): green while the phone answers; yellow round its screen, with its aerial beating slowly, while it is paired but out of reach (so a link that has gone quiet shows on every page, not only on the Phone page); nothing before pairing.
        PhoneNavButton(phoneLight(linkReachable, linkPaired), current == Page.PHONE) { onSelect(Page.PHONE) }
        Spacer(Modifier.width(4.dp))
        // The settings button, all the way to the right: its drop-down is [SettingsDropdown].
        NavButton("⚙", "Settings", settingsOpen, modifier = Modifier.devRef("0.9", "Settings button"), onClick = onToggleSettings)
    }
}

/** The time the 👾 countdown reads: the real clock, or — in the tests, whose build sets `a2desktop.clock` to `frozen` — one that never moves. */
internal fun defaultDayOffClock(): ZonedDateTime =
    if (System.getProperty("a2desktop.clock") == "frozen") ZonedDateTime.of(2026, 11, 11, 14, 0, 0, 0, java.time.ZoneId.of("Europe/London")) else ZonedDateTime.now()

/** The height of the navigation bar along the top (slimmed from 64 on 2026-11-26). */
internal const val NAV_BAR_DP = 46

/** The height of the emoji-only 👾 button in the top bar, and its width. */
private const val NAV_BUTTON_DP = 36
private const val EMOJI_NAV_BUTTON_DP = 46

/** The amber of "paired, but the phone isn't answering" — the same as the dot on the Phone page, and the yellow of the Phone button's neon. */
internal val UNREACHABLE_AMBER = Color(0xFFF2C94C)

@Composable
private fun NavItem(page: Page, selected: Boolean, onClick: () -> Unit) = NavButton(page.glyph, page.label, selected, onClick = onClick)

/**
 * One button of the top bar: an emoji over a small label, lit while [selected]. A null [label] makes it the emoji alone, centred in a narrower button (the 👾). (The Phone button is its own thing,
 * [PhoneNavButton].)
 */
@Composable
private fun NavButton(glyph: String, label: String?, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(modifier = modifier, contentAlignment = Alignment.TopEnd) {
        Column(
            modifier = Modifier
                .width(if (label == null) EMOJI_NAV_BUTTON_DP.dp else 72.dp)
                .then(if (label == null) Modifier.height(NAV_BUTTON_DP.dp) else Modifier)
                .clip(shape)
                .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .clickable(onClick = onClick)
                .padding(vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (label == null) Arrangement.Center else Arrangement.Top,
        ) {
            Text(glyph, fontSize = if (label == null) 20.sp else 17.sp, lineHeight = if (label == null) 22.sp else 20.sp)
            if (label != null) Text(
                label,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
