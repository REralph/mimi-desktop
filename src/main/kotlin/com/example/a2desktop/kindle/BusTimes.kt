package com.example.a2desktop.kindle

import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** One bus the Kindle page shows: route [line] at TfL stop [stopId] (e.g. 490000000A), called [label] on the page. */
@Serializable
data class BusWatch(val stopId: String, val line: String, val label: String = "")

/** A bus on its way: when it is due (clock time), how many minutes away when the page was made, and where it is going. */
data class BusArrival(val due: LocalTime, val minutes: Int, val destination: String)

/** What the page shows for one [BusWatch]: the next few buses, or null when TfL couldn't be reached. */
data class BusRow(val watch: BusWatch, val arrivals: List<BusArrival>?)

/** TfL's live arrivals for a stop (JSON array) -> the next [limit] buses of [line], soonest first, as clock times in [zone]. */
fun parseArrivals(body: String, line: String, now: Instant, zone: ZoneId, limit: Int = 3): List<BusArrival> =
    Json.parseToJsonElement(body).jsonArray.mapNotNull { el ->
        val o = el.jsonObject
        if (!o["lineName"]?.jsonPrimitive?.content.equals(line, ignoreCase = true)) return@mapNotNull null
        val at = o["expectedArrival"]?.jsonPrimitive?.content?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return@mapNotNull null
        val secs = o["timeToStation"]?.jsonPrimitive?.intOrNull ?: Duration.between(now, at).seconds.toInt()
        Triple(at, secs, o["destinationName"]?.jsonPrimitive?.content.orEmpty())
    }
        .filter { it.second >= -30 }
        .sortedBy { it.first }
        .take(limit)
        .map { (at, secs, dest) -> BusArrival(at.atZone(zone).toLocalTime().withSecond(0).withNano(0), maxOf(0, secs / 60), dest) }

/**
 * Live bus times from TfL (api.tfl.gov.uk — free, no key), fetched when the page is made but at most every [freshSeconds]
 * per stop, so reloading the page doesn't hammer TfL. A stop that can't be reached shows "unavailable", never old times.
 * [fetch] is swapped in tests, so they never touch the network.
 */
class BusTimesSource(
    private val watches: () -> List<BusWatch>,
    private val clock: () -> Instant = Instant::now,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val freshSeconds: Long = 30,
    private val fetch: (String) -> String = ::httpGet,
) {
    private val cache = ConcurrentHashMap<String, Pair<Instant, String>>()

    /** The rows to show now, one per watched bus, in the order they are listed in the settings. Blocks for at most a few seconds. */
    fun rows(): List<BusRow> {
        val now = clock()
        val bodies = watches().map { it.stopId }.distinct().associateWith { stop -> body(stop, now) }
        return watches().map { w ->
            BusRow(w, bodies[w.stopId]?.let { b -> runCatching { parseArrivals(b, w.line, now, zone) }.getOrNull() })
        }
    }

    private fun body(stop: String, now: Instant): String? {
        cache[stop]?.let { (at, b) -> if (Duration.between(at, now).seconds < freshSeconds) return b }
        return try {
            fetch(url(stop)).also { cache[stop] = now to it }
        } catch (_: Exception) {
            cache.remove(stop)
            null
        }
    }

    companion object {
        fun url(stopId: String) = "https://api.tfl.gov.uk/StopPoint/${URLEncoder.encode(stopId, Charsets.UTF_8)}/Arrivals"

        private val client by lazy { HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build() }

        private fun httpGet(url: String): String {
            val response = client.send(
                HttpRequest.newBuilder(URI(url)).timeout(Duration.ofSeconds(6)).GET().build(),
                HttpResponse.BodyHandlers.ofString(),
            )
            check(response.statusCode() == 200) { "HTTP ${response.statusCode()}" }
            return response.body()
        }
    }
}
