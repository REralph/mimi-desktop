package com.example.a2desktop.kindle

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Everything the Kindle page shows, already worked out from Mimi's stores (see [KindleServer]). Plain data, so the page
 * can be tested without the app.
 */
data class KindleView(
    val key: String,
    val today: LocalDate,
    val now: LocalTime,
    val shiftToday: String,
    val habits: List<HabitButton>,
    val skin: SkinTonight?,
    val supplements: List<SupplementGroup>,
    val month: YearMonth,
    val cells: List<CalendarCell>,
    val weather: List<DayWeather>?,
    val weatherPlace: String?,
    val message: String? = null,
    val phoneNote: String? = null,
    val buses: List<BusRow> = emptyList(),
)

data class HabitButton(val id: Long, val name: String, val on: Boolean)

/** Tonight's skin care: what it is, the products, and whether it is ticked. [rest] = a rest night, nothing to tick. */
data class SkinTonight(val label: String, val products: String, val done: Boolean, val rest: Boolean)

data class SupplementGroup(val slot: String, val items: List<SupplementButton>)

/** [id] is "b:ZINC" for a built-in supplement, "c:<dose key>" for one added with the + button. */
data class SupplementButton(val id: String, val name: String, val taken: Boolean)

/** One box of the month grid: the shift times, OFF, or nothing known. */
data class CalendarCell(val date: LocalDate, val inMonth: Boolean, val start: String?, val end: String?, val off: Boolean)

private val dayTitle = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)
private val monthTitle = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.UK)
private val hhmm = DateTimeFormatter.ofPattern("HH:mm")

fun escape(s: String): String = buildString {
    s.forEach {
        when (it) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(it)
        }
    }
}

/**
 * The page, as plain HTML with no scripts: every tick is a small form that posts and comes back to the same place, so it
 * works in the Kindle's simple browser. Black and white only, big tap targets, no countdowns (times only).
 */
fun kindlePageHtml(v: KindleView): String {
    val k = escape(v.key)
    val sb = StringBuilder()
    fun toggle(kind: String, id: String, label: String, on: Boolean, anchor: String) {
        sb.append("<form method=\"post\" action=\"/k/$k/do\" class=\"f\">")
            .append("<input type=\"hidden\" name=\"a\" value=\"$kind\">")
            .append("<input type=\"hidden\" name=\"id\" value=\"${escape(id)}\">")
            .append("<input type=\"hidden\" name=\"m\" value=\"${v.month}\">")
            .append("<input type=\"hidden\" name=\"at\" value=\"$anchor\">")
            .append("<button type=\"submit\" class=\"t${if (on) " on" else ""}\">")
            .append(if (on) "&#10003; " else "")
            .append(escape(label))
            .append("</button></form>")
    }

    sb.append(
        """<!DOCTYPE html><html lang="en"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta http-equiv="refresh" content="${if (v.buses.isEmpty()) 600 else 120}; url=/k/$k?m=${v.month}">
<title>Mimi</title><style>
html,body{background:#fff;color:#000;margin:0}
body{font-family:sans-serif;font-size:26px;line-height:1.25;padding:18px 22px 40px}
h1{font-size:40px;margin:0}
h2{font-size:26px;letter-spacing:.06em;text-transform:uppercase;margin:30px 0 10px;border-bottom:3px solid #000;padding-bottom:4px}
.sub{font-size:24px;color:#333;margin-top:4px}
.sub a{color:#000;font-weight:bold}
.shift{font-size:36px;font-weight:bold;margin-top:10px}
.msg{border:3px solid #000;padding:10px 14px;margin-top:14px;font-weight:bold}
.note{font-size:20px;color:#444;margin-top:8px}
.f{display:inline-block;margin:0 10px 12px 0}
.t{font:inherit;font-size:26px;min-height:64px;min-width:64px;padding:8px 20px;background:#fff;color:#000;border:3px solid #000;border-radius:14px}
.t.on{background:#000;color:#fff;font-weight:bold}
.slot{font-size:20px;font-weight:bold;color:#444;margin:6px 0 6px}
.skin{font-size:30px;font-weight:bold}
.prod{font-size:22px;color:#333;margin:4px 0 12px}
table{border-collapse:collapse;width:100%}
.cal td,.cal th{border:2px solid #000;width:14.28%;vertical-align:top;padding:4px 6px;height:92px}
.cal th{height:auto;font-size:20px;padding:4px}
.cal .d{font-size:22px;font-weight:bold}
.cal .s{font-size:20px;font-weight:bold}
.cal .e{font-size:20px;color:#444}
.cal .o{font-size:20px;font-weight:bold;margin-top:6px}
.cal .x{color:#999;border-color:#bbb}
.cal .today{border:6px solid #000}
.cal .today .d{background:#000;color:#fff;padding:0 6px}
.nav{display:flex;justify-content:space-between;align-items:center;margin-bottom:8px}
.nav a{color:#000;font-weight:bold;text-decoration:none;border:3px solid #000;border-radius:12px;padding:6px 16px}
.w td,.w th{border-bottom:2px solid #000;padding:10px 6px;text-align:left;font-size:24px}
.w th{font-size:20px;text-transform:uppercase}
.w .wet{font-weight:bold}
.w .wet span{background:#000;color:#fff;padding:0 6px}
.w .hl{white-space:nowrap;text-align:right}
.foot{font-size:20px;color:#444;margin-top:26px}
.bus td{border-bottom:2px solid #000;padding:10px 6px;vertical-align:top}
.bus .ln{font-size:34px;font-weight:bold;background:#000;color:#fff;padding:2px 10px;border-radius:8px;white-space:nowrap}
.bus .where{font-size:22px;color:#333}
.bus .next{font-size:32px;font-weight:bold}
.bus .later{font-size:24px}
.foot a{color:#000}
</style></head><body>"""
    )

    sb.append("<h1>${escape(v.today.format(dayTitle))}</h1>")
    sb.append("<div class=\"sub\">Updated ${v.now.format(hhmm)} &middot; <a href=\"/k/$k?m=${v.month}\">Refresh</a></div>")
    sb.append("<div class=\"shift\">${escape(v.shiftToday)}</div>")
    v.message?.let { sb.append("<div class=\"msg\">${escape(it)}</div>") }

    // ---- live buses (clock time first, minutes as of "Updated")
    if (v.buses.isNotEmpty()) {
        sb.append("<h2 id=\"buses\">Buses</h2><table class=\"bus\">")
        v.buses.forEach { row ->
            val to = row.arrivals?.firstOrNull()?.destination?.takeIf { it.isNotBlank() }
            sb.append("<tr><td style=\"width:1%\"><span class=\"ln\">${escape(row.watch.line)}</span></td><td>")
            sb.append("<div class=\"where\">${escape(row.watch.label.ifBlank { row.watch.stopId })}${to?.let { " &rarr; " + escape(it) } ?: ""}</div>")
            val arrivals = row.arrivals
            when {
                arrivals == null -> sb.append("<div class=\"later\">Bus times unavailable</div>")
                arrivals.isEmpty() -> sb.append("<div class=\"later\">No buses due</div>")
                else -> {
                    val first = arrivals.first()
                    sb.append("<div class=\"next\">${first.due.format(hhmm)} &middot; ${if (first.minutes == 0) "due" else "${first.minutes} min"}</div>")
                    if (arrivals.size > 1) sb.append("<div class=\"later\">then ${arrivals.drop(1).joinToString(", ") { it.due.format(hhmm) }}</div>")
                }
            }
            sb.append("</td></tr>")
        }
        sb.append("</table>")
    }

    // ---- habits
    sb.append("<h2 id=\"habits\">Habits today</h2>")
    if (v.habits.isEmpty()) sb.append("<div class=\"note\">No habits yet.</div>")
    v.habits.forEach { toggle("habit", it.id.toString(), it.name, it.on, "habits") }

    // ---- skin care
    sb.append("<h2 id=\"skin\">Skin care tonight</h2>")
    val skin = v.skin
    when {
        skin == null -> sb.append("<div class=\"note\">Skin care isn't set up.</div>")
        skin.rest -> sb.append("<div class=\"skin\">Rest night</div><div class=\"prod\">Just moisturiser &ndash; nothing to tick.</div>")
        else -> {
            sb.append("<div class=\"skin\">${escape(skin.label)}</div>")
            if (skin.products.isNotBlank()) sb.append("<div class=\"prod\">${escape(skin.products)}</div>")
            toggle("skin", "tonight", if (skin.done) "Done" else "Tap when done", skin.done, "skin")
        }
    }

    // ---- supplements
    sb.append("<h2 id=\"supps\">Vitamins today</h2>")
    if (v.supplements.isEmpty()) sb.append("<div class=\"note\">Nothing to take today.</div>")
    v.supplements.forEach { g ->
        sb.append("<div class=\"slot\">${escape(g.slot.uppercase(Locale.UK))}</div><div>")
        g.items.forEach { toggle("supp", it.id, it.name, it.taken, "supps") }
        sb.append("</div>")
    }

    // ---- shift calendar
    sb.append("<h2 id=\"cal\">Shifts</h2><div class=\"nav\">")
    sb.append("<a href=\"/k/$k?m=${v.month.minusMonths(1)}#cal\">&lsaquo; ${escape(v.month.minusMonths(1).month.getDisplayName(TextStyle.SHORT, Locale.UK))}</a>")
    sb.append("<b>${escape(v.month.format(monthTitle))}</b>")
    sb.append("<a href=\"/k/$k?m=${v.month.plusMonths(1)}#cal\">${escape(v.month.plusMonths(1).month.getDisplayName(TextStyle.SHORT, Locale.UK))} &rsaquo;</a></div>")
    sb.append("<table class=\"cal\"><tr>")
    DayOfWeek.entries.forEach { sb.append("<th>${it.getDisplayName(TextStyle.SHORT, Locale.UK)}</th>") }
    sb.append("</tr>")
    v.cells.chunked(7).forEach { week ->
        sb.append("<tr>")
        week.forEach { c ->
            val cls = listOfNotNull(if (!c.inMonth) "x" else null, if (c.date == v.today) "today" else null).joinToString(" ")
            sb.append("<td${if (cls.isNotEmpty()) " class=\"$cls\"" else ""}><div class=\"d\">${c.date.dayOfMonth}</div>")
            when {
                c.start != null -> sb.append("<div class=\"s\">${escape(c.start)}</div><div class=\"e\">${escape(c.end ?: "")}</div>")
                c.off -> sb.append("<div class=\"o\">OFF</div>")
            }
            sb.append("</td>")
        }
        sb.append("</tr>")
    }
    sb.append("</table>")

    // ---- weather, two columns
    sb.append("<h2 id=\"weather\">Weather${v.weatherPlace?.let { " &middot; " + escape(it) } ?: ""}</h2>")
    val weather = v.weather
    if (weather == null) {
        sb.append("<div class=\"note\">${if (v.weatherPlace == null) "No town set for the weather." else "Weather unavailable right now."}</div>")
    } else {
        sb.append("<table class=\"w\"><tr><th>Day</th><th>Morning</th><th>Evening</th><th class=\"hl\">High / low</th></tr>")
        weather.filter { !it.date.isBefore(v.today) }.forEach { d ->
            val name = if (d.date == v.today) "Today" else d.date.format(DateTimeFormatter.ofPattern("EEE d", Locale.UK))
            sb.append("<tr><td><b>${escape(name)}</b></td>")
            listOf(d.morning, d.evening).forEach { h -> sb.append(halfCell(h)) }
            val hl = if (d.hi != null && d.lo != null) "${d.hi.roundToInt()}&deg; / ${d.lo.roundToInt()}&deg;" else ""
            sb.append("<td class=\"hl\">$hl</td></tr>")
        }
        sb.append("</table><div class=\"note\">Morning 06:00&ndash;12:00 &middot; Evening 17:00&ndash;23:00 &middot; % = highest chance of rain</div>")
    }

    v.phoneNote?.let { sb.append("<div class=\"foot\">${escape(it)}</div>") }
    sb.append("</body></html>")
    return sb.toString()
}

/** "Rain 80%" in black when rain is likely (50%+), plain "Cloudy 20%" otherwise. */
private fun halfCell(h: HalfDay?): String {
    if (h == null) return "<td>&ndash;</td>"
    val wet = h.rainPct >= 50
    val word = if (wet && h.code < 51) "Rain" else weatherWord(h.code)
    return if (wet) "<td class=\"wet\"><span>${escape(word)} ${h.rainPct}%</span></td>"
    else "<td>${escape(word)} ${h.rainPct}%</td>"
}

/** The month grid: Monday-first weeks covering [month], each box with its shift, OFF, or nothing. */
fun monthCells(
    month: YearMonth,
    shift: (LocalDate) -> Pair<LocalTime, LocalTime>?,
    off: (LocalDate) -> Boolean,
): List<CalendarCell> {
    val first = month.atDay(1)
    val start = first.minusDays((first.dayOfWeek.value - 1).toLong())
    val last = month.atEndOfMonth()
    val end = last.plusDays((7 - last.dayOfWeek.value).toLong())
    return generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.map { d ->
        val s = shift(d)
        CalendarCell(d, YearMonth.from(d) == month, s?.first?.format(hhmm), s?.second?.format(hhmm), s == null && off(d))
    }.toList()
}
