package com.example.a2desktop.kindle

import com.example.a2desktop.data.CustomSupplementStore
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.SkinCareStore
import com.example.a2desktop.data.VitaminStore
import com.example.a2desktop.data.WeatherStore
import com.example.a2desktop.diag.AppLog
import com.example.a2desktop.link.EditResult
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.EveningKind
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.careDayOf
import com.example.a2desktop.logic.customDosesOn
import com.example.a2desktop.logic.vitaminEntries
import com.example.a2desktop.ui.SKIN_DAYS_AHEAD
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.URLDecoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import javax.swing.SwingUtilities

/**
 * A small web page for a Kindle (or any browser on the same Wi-Fi), served by Mimi on this PC: today's habits, tonight's
 * skin care and today's vitamins to tick, live bus times (TfL) for the stops in kindle.json, the shift calendar, and a
 * morning/evening weather table.
 *
 * Every tick does exactly what the same tick in the Mimi window does (the same store and link calls), so it reaches the
 * phone the same way — straight away, or kept and sent later when the phone is out of reach. Reading and changing Mimi's
 * data happens on the window's own thread, like a click would. The page lives at `/k/<key>`; any other address gets
 * nothing, so only someone who has the address can use it.
 */
class KindleServer(
    private val settings: KindleSettings,
    private val store: DesktopStore,
    private val link: LinkController?,
    private val skin: SkinCareStore,
    private val vitamins: VitaminStore,
    private val mine: CustomSupplementStore,
    private val weather: WeatherStore,
    private val rain: RainForecastSource = RainForecastSource({ settings.place ?: weather.place }),
    private val clock: () -> Pair<LocalDate, LocalTime> = { LocalDate.now() to LocalTime.now().withSecond(0).withNano(0) },
    private val busTimes: BusTimesSource = BusTimesSource({ settings.buses }),
) {
    private var server: HttpServer? = null

    /** A one-off line shown at the top of the page the next time it loads (a tick the phone refused, say). */
    @Volatile private var message: String? = null

    val port: Int get() = server?.address?.port ?: settings.port

    fun start(bindPort: Int = settings.port): KindleServer {
        val s = HttpServer.create(InetSocketAddress(bindPort), 0)
        s.executor = Executors.newFixedThreadPool(2) { r -> Thread(r, "kindle-page").apply { isDaemon = true } }
        s.createContext("/") { ex ->
            try {
                handle(ex)
            } catch (e: Exception) {
                AppLog.error("Kindle page request failed", e)
                runCatching { send(ex, 500, "text/plain", "Something went wrong.") }
            } finally {
                ex.close()
            }
        }
        s.start()
        server = s
        return this
    }

    fun stop() {
        server?.stop(0)
        server = null
    }

    private fun handle(ex: HttpExchange) {
        val path = ex.requestURI.path
        val base = "/k/${settings.key}"
        when {
            path == "/" || path == "/favicon.ico" -> send(ex, 404, "text/plain", "Mimi Kindle page: open the full address shown in Mimi's kindle-address.txt.")
            path == base && ex.requestMethod == "GET" -> {
                val month = query(ex.requestURI.rawQuery)["m"]?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                // Bus times are fetched here, off the window's thread (a slow TfL must never freeze Mimi), then the page is made.
                val buses = if (settings.buses.isEmpty()) emptyList() else busTimes.rows()
                val html = onUi { kindlePageHtml(buildView(month, buses)) }
                ex.responseHeaders.add("Cache-Control", "no-store")
                send(ex, 200, "text/html; charset=utf-8", html)
            }
            path == "$base/do" && ex.requestMethod == "POST" -> {
                val body = ex.requestBody.readNBytes(4096).toString(Charsets.UTF_8)
                val form = query(body)
                onUi { act(form["a"].orEmpty(), form["id"].orEmpty()) }
                val m = form["m"]?.takeIf { runCatching { YearMonth.parse(it) }.isSuccess }
                val at = form["at"]?.takeIf { it.matches(Regex("[a-z]{1,10}")) }
                ex.responseHeaders.add("Location", base + (m?.let { "?m=$it" } ?: "") + (at?.let { "#$it" } ?: ""))
                send(ex, 303, "text/plain", "")
            }
            else -> send(ex, 404, "text/plain", "Not found.")
        }
    }

    // ------------------------------------------------------------------ what the page shows

    private val phoneData: Boolean get() = store.readOnly && link != null

    internal fun buildView(month: YearMonth?, buses: List<BusRow> = emptyList()): KindleView {
        val (today, now) = clock()
        // The skin care and the supplements go by the care day (it begins at 03:00): opened at 00:30 the page is still on the evening before.
        val care = careDayOf(LocalDateTime.of(today, now))
        val work = store.workSchedule
        val shift = work.shiftOn(today)
        val shiftText = when {
            shift != null -> "Work ${shift.start.format(HHMM)} – ${shift.end.format(HHMM)}"
            work.isOff(today) -> "Day off"
            !work.received -> "No rota from the phone yet"
            else -> "No shift known for today"
        }

        val recorded = store.logs[today].orEmpty()
        val habits = store.habits.filter { !it.isStreak }.map { HabitButton(it.id, it.name, it.id in recorded) }

        val shownMonth = month ?: YearMonth.from(today)
        val cells = monthCells(shownMonth, { d -> work.shiftOn(d)?.let { it.start to it.end } }, { d -> work.isOff(d) })

        val place = settings.place ?: weather.place
        val phoneNote = when {
            link?.pairing == null -> "No phone paired with Mimi: ticks stay on this PC."
            link.reachable -> null
            else -> "Phone not reachable right now: ticks are kept and sent when it's back."
        }
        return KindleView(
            key = settings.key,
            today = today,
            now = now,
            shiftToday = shiftText,
            habits = habits,
            skin = skinTonight(care),
            supplements = supplementGroups(care),
            month = shownMonth,
            cells = cells,
            weather = rain.current(),
            weatherPlace = place?.name,
            message = message.also { message = null },
            phoneNote = phoneNote,
            buses = buses,
        )
    }

    private fun routineToday(today: LocalDate) =
        skin.plan(today, SKIN_DAYS_AHEAD, store.workSchedule, weather.uvLookup())
            .firstOrNull { it.date == today }

    private fun skinTonight(today: LocalDate): SkinTonight? {
        val day = routineToday(today) ?: return null
        val kind = skin.log.usedOn(today) ?: day.eveningKind
        val products = if (kind == day.eveningKind) day.evening.joinToString(" · ") { it.short } else ""
        return SkinTonight(kind.label, products, skin.log.doneOn(today), kind == EveningKind.REST)
    }

    private fun supplementGroups(today: LocalDate): List<SupplementGroup> {
        val trained = today in store.sessions.map { it.date }.toSet()
        val entries = vitaminEntries(today, today, vitamins.settings, trained, vitamins.zincPlan(today), vitamins.marksOn(today), vitamins.tickFrom)
            .filter { it.state.isOnTheDay }
        val custom = customDosesOn(mine.items, today)
        return Slot.entries.mapNotNull { slot ->
            val items = entries.filter { it.supplement.slot == slot }.map { SupplementButton("b:${it.supplement.name}", it.supplement.short, it.state == DoseState.TAKEN) } +
                custom.filter { it.slot == slot }.map { SupplementButton("c:${it.key}", it.rowText, mine.stateOf(today, today, it) == DoseState.TAKEN) }
            if (items.isEmpty()) null else SupplementGroup(slot.label.substringBefore(','), items)
        }
    }

    // ------------------------------------------------------------------ ticks

    internal fun act(action: String, id: String) {
        val (today, time) = clock()
        // What is ticked for the skin care and the supplements lands on the care day (03:00 to 03:00), not on the calendar day.
        val care = careDayOf(LocalDateTime.of(today, time))
        when (action) {
            "habit" -> {
                val habitId = id.toLongOrNull() ?: return
                val habit = store.habits.firstOrNull { it.id == habitId && !it.isStreak } ?: return
                val on = habit.id in store.logs[today].orEmpty()
                if (phoneData) {
                    if (link!!.editing) {
                        message = "Still sending the last change – tap again in a moment."
                        return
                    }
                    link.setHabit(today, habit.id, logged = !on) { result ->
                        if (result is EditResult.Failed) {
                            message = if (result.unreachable) "Phone not reachable: ${habit.name} is kept and will be sent when it's back."
                            else "The phone didn't take ${habit.name}: ${result.message}"
                        }
                    }
                } else {
                    store.toggleHabit(today, habit.id)
                }
                AppLog.info("kindle", "habit ticked")
            }
            "skin" -> {
                val day = routineToday(care) ?: return
                if ((skin.log.usedOn(care) ?: day.eveningKind) == EveningKind.REST) return
                skin.toggleEvening(care, day.eveningKind)
                AppLog.info("kindle", "skin care ticked")
            }
            "supp" -> {
                when {
                    id.startsWith("b:") -> {
                        val supplement = Supplement.entries.firstOrNull { it.name == id.removePrefix("b:") } ?: return
                        val taken = vitamins.marksOn(care)[supplement] == true
                        vitamins.setMark(care, supplement, if (taken) null else true)
                    }
                    id.startsWith("c:") -> {
                        val dose = customDosesOn(mine.items, care).firstOrNull { it.key == id.removePrefix("c:") } ?: return
                        mine.setTaken(care, dose, mine.stateOf(care, care, dose) != DoseState.TAKEN)
                    }
                    else -> return
                }
                AppLog.info("kindle", "supplement ticked")
            }
        }
    }

    // ------------------------------------------------------------------ plumbing

    private fun <T> onUi(block: () -> T): T {
        if (SwingUtilities.isEventDispatchThread()) return block()
        var result: Result<T>? = null
        SwingUtilities.invokeAndWait { result = runCatching(block) }
        return result!!.getOrThrow()
    }

    private fun send(ex: HttpExchange, code: Int, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        ex.responseHeaders.add("Content-Type", type)
        ex.sendResponseHeaders(code, if (bytes.isEmpty()) -1 else bytes.size.toLong())
        if (bytes.isNotEmpty()) ex.responseBody.use { it.write(bytes) }
    }

    companion object {
        private val HHMM = DateTimeFormatter.ofPattern("HH:mm")

        internal fun query(raw: String?): Map<String, String> =
            raw.orEmpty().split('&').filter { it.contains('=') }.associate {
                val (k, v) = it.split('=', limit = 2)
                URLDecoder.decode(k, Charsets.UTF_8) to URLDecoder.decode(v, Charsets.UTF_8)
            }

        /** This PC's addresses on the home network (what the Kindle types in). */
        fun lanAddresses(): List<String> = runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { it.isSiteLocalAddress }
                .map { it.hostAddress }
        }.getOrDefault(emptyList())

        /**
         * Starts the page for the real app (never in the demo): reads or makes `kindle.json`, and writes the page's full
         * address(es) to `kindle-address.txt` beside it. A port already in use just means no page this time (logged).
         */
        fun startForApp(
            store: DesktopStore, link: LinkController?, skin: SkinCareStore, vitamins: VitaminStore,
            mine: CustomSupplementStore, weather: WeatherStore,
        ): KindleServer? {
            val file = KindleSettings.default()
            val settings = KindleSettings.load(file)
            if (!settings.enabled) return null
            return try {
                val server = KindleServer(settings, store, link, skin, vitamins, mine, weather).start()
                val lines = lanAddresses().map { "http://$it:${server.port}/k/${settings.key}" }
                runCatching {
                    File(file.parentFile, "kindle-address.txt").writeText(
                        "Open this on the Kindle (Experimental browser), on the same Wi-Fi as this PC:\r\n\r\n" +
                            lines.joinToString("\r\n").ifEmpty { "(no home-network address found)" } + "\r\n",
                    )
                }
                AppLog.info("kindle", "page started", "port" to server.port)
                server
            } catch (e: Exception) {
                AppLog.warn("kindle", "page not started", "reason" to (e.message ?: e::class.simpleName))
                null
            }
        }
    }
}
