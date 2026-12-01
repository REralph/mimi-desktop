package com.example.a2desktop.kindle

import com.example.a2desktop.data.Place
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Half a day of weather: the highest chance of rain in it and the wettest weather code (WMO, as Open-Meteo gives it). */
data class HalfDay(val rainPct: Int, val code: Int)

/** One day for the Kindle page's two-column weather: morning (06:00–12:00) and evening (17:00–23:00), plus its high and low. */
data class DayWeather(val date: LocalDate, val morning: HalfDay?, val evening: HalfDay?, val hi: Double?, val lo: Double?)

data class HourPoint(val time: LocalDateTime, val rainPct: Int, val code: Int)

/** Hours that count as morning and evening (start inclusive, end exclusive). */
val MORNING_HOURS = 6 until 12
val EVENING_HOURS = 17 until 23

/** Splits the hourly forecast into a morning and an evening per day. A half with no hours (the forecast ends) is null. */
fun halvesByDay(hours: List<HourPoint>, hiLo: Map<LocalDate, Pair<Double, Double>>): List<DayWeather> {
    fun half(list: List<HourPoint>) = if (list.isEmpty()) null else HalfDay(list.maxOf { it.rainPct }, list.maxOf { it.code })
    val days = (hours.map { it.time.toLocalDate() } + hiLo.keys).distinct().sorted()
    return days.map { d ->
        val ofDay = hours.filter { it.time.toLocalDate() == d }
        DayWeather(
            d,
            half(ofDay.filter { it.time.hour in MORNING_HOURS }),
            half(ofDay.filter { it.time.hour in EVENING_HOURS }),
            hiLo[d]?.first,
            hiLo[d]?.second,
        )
    }
}

/** A short word for a weather code, for a screen with no colour and no icons. */
fun weatherWord(code: Int): String = when (code) {
    0, 1 -> "Clear"
    2 -> "Some cloud"
    3 -> "Cloudy"
    45, 48 -> "Fog"
    in 51..57 -> "Drizzle"
    in 61..67 -> "Rain"
    in 71..77, 85, 86 -> "Snow"
    in 80..82 -> "Showers"
    in 95..99 -> "Storm"
    else -> "Cloudy"
}

/** Open-Meteo's answer (hourly rain chance + code, daily high/low) -> one [DayWeather] per day. */
fun parseRainForecast(body: String): List<DayWeather> {
    val root = Json.parseToJsonElement(body).jsonObject
    val hourly = root["hourly"]!!.jsonObject
    val times = hourly.arr("time")
    val rain = hourly.arr("precipitation_probability")
    val codes = hourly.arr("weather_code")
    val hours = times.indices.mapNotNull { i ->
        val code = codes.getOrNull(i)?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
        HourPoint(LocalDateTime.parse(times[i].jsonPrimitive.content), rain.getOrNull(i)?.jsonPrimitive?.intOrNull ?: 0, code)
    }
    val daily = root["daily"]?.jsonObject
    val hiLo = buildMap {
        if (daily != null) {
            val dt = daily.arr("time")
            val hi = daily.arr("temperature_2m_max")
            val lo = daily.arr("temperature_2m_min")
            dt.indices.forEach { i ->
                val h = hi.getOrNull(i)?.jsonPrimitive?.doubleOrNull
                val l = lo.getOrNull(i)?.jsonPrimitive?.doubleOrNull
                if (h != null && l != null) put(LocalDate.parse(dt[i].jsonPrimitive.content), h to l)
            }
        }
    }
    return halvesByDay(hours, hiLo)
}

private fun JsonObject.arr(name: String): JsonArray = this[name]?.jsonArray ?: JsonArray(emptyList())

/**
 * The forecast for the Kindle page, fetched in the background at most every [freshMinutes] and kept when a fetch fails
 * (for up to [keepHours]; after that the page says the weather is unavailable rather than showing old numbers).
 * [fetch] is swapped in tests, so they never touch the network.
 */
class RainForecastSource(
    private val place: () -> Place?,
    private val clock: () -> Long = System::currentTimeMillis,
    private val freshMinutes: Long = 30,
    private val keepHours: Long = 6,
    private val fetch: (String) -> String = ::httpGet,
) {
    @Volatile private var held: Pair<Long, List<DayWeather>>? = null
    @Volatile private var heldFor: Place? = null
    @Volatile private var busy = false

    /** What to show now; starts a refresh in the background when the forecast is old. */
    fun current(): List<DayWeather>? {
        val p = place() ?: return null
        val h = held
        val stale = h == null || heldFor != p || clock() - h.first > freshMinutes * 60_000
        if (stale && !busy) {
            busy = true
            Thread({ refreshNow(p) }, "kindle-weather").apply { isDaemon = true }.start()
        }
        return h?.takeIf { heldFor == p && clock() - it.first < keepHours * 3_600_000 }?.second
    }

    /** Fetches now, on the calling thread (used by [current] in the background, and by tests). */
    fun refreshNow(p: Place) {
        try {
            held = clock() to parseRainForecast(fetch(url(p)))
            heldFor = p
        } catch (_: Exception) {
            // keep what was held
        } finally {
            busy = false
        }
    }

    companion object {
        fun url(p: Place): String {
            fun c(v: Double) = String.format(Locale.ROOT, "%.2f", v)
            return "https://api.open-meteo.com/v1/forecast?latitude=${c(p.latitude)}&longitude=${c(p.longitude)}" +
                "&hourly=precipitation_probability,weather_code&daily=temperature_2m_max,temperature_2m_min" +
                "&timezone=auto&forecast_days=7"
        }

        private val client by lazy { HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build() }

        private fun httpGet(url: String): String {
            val response = client.send(
                HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(15)).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )
            check(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
            return response.body()
        }
    }
}
