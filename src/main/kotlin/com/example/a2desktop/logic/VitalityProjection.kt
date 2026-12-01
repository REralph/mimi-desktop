package com.example.a2desktop.logic

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

// The Vitality card's newer pieces (2026-12-01), plain functions of plain values, unit-tested; nothing here draws.
//  * What a day was like, line by line, each line a gain, a loss or neither — for the block that shows the day selected on the Calendar ("clicking different dates should change the Vitality status to show what that day was").
//  * Where the score sits inside its mood (so his portrait can follow the score smoothly) and what he looked like a week ago.
//  * The FUTURE him: the mood the week would have if the biggest things lost this week were put right — "if I start taking X and stop Y".

// ---- a day's status ----

/** Whether a line of a day's status earned points, lost them, or is just something to know. */
enum class StatusTone { GAIN, LOSS, NEUTRAL }

/** One line of a day's status. */
data class StatusLine(val text: String, val tone: StatusTone)

/** Which tone a line of [describeDay] has: what was missed or not done and the bad habits are losses, what earned points (the doses, the skin care, the repeating things, the good habits, the gym, the bonus things) are gains. */
fun toneOfStatusLine(line: String): StatusTone = when {
    line.startsWith("Missed") || line.startsWith("Bad habits") || (line.contains("not done") && !line.contains("forgiven")) -> StatusTone.LOSS
    line.startsWith("Excused") || line.startsWith("Still to come") || line.startsWith("No record") || line.contains("still to do") -> StatusTone.NEUTRAL
    line.startsWith("💊") || line.startsWith("🧴") || line.startsWith("🔁") -> if (line.contains("+0 of")) StatusTone.NEUTRAL else StatusTone.GAIN
    line.startsWith("Good habits") || line.startsWith("⚡") || line.startsWith("⭐") -> StatusTone.GAIN
    else -> StatusTone.NEUTRAL
}

/**
 * What the status block says about [date], under its heading: the lines of [describeDay] (without its head line, which the block writes bigger, with the points) — for a day the record has nothing on, or one still to come,
 * a plain line saying so. [day] is the record's entry for the date (null when the date is before the record began).
 */
fun statusLines(day: DayVitality?, date: LocalDate, today: LocalDate): List<StatusLine> {
    if (date.isAfter(today)) return listOf(StatusLine("Still to come.", StatusTone.NEUTRAL))
    if (day == null) return listOf(StatusLine("No record for this day.", StatusTone.NEUTRAL))
    return describeDay(day, today).drop(1).map { StatusLine(it, toneOfStatusLine(it)) }
}

private val statusDayFmt = DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.UK)

/** The status block's heading: "Today · Tue 1 Dec", "Yesterday · Mon 30 Nov", or just "Sat 28 Nov". */
fun statusHeading(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today · "
    today.minusDays(1) -> "Yesterday · "
    today.plusDays(1) -> "Tomorrow · "
    else -> ""
} + date.format(statusDayFmt)

// ---- how he looks ----

/** Where [score] sits inside its mood, 0 (the bottom of it) to 1 (the top), 0.5 when there is no score: the portrait follows the score through it, so he is not in one of six steps only. */
fun bandFraction(score: Int?): Float {
    if (score == null) return 0.5f
    val s = score.coerceIn(0, 100)
    val band = VitalityBand.of(s)
    val upper = VitalityBand.entries.getOrNull(band.ordinal - 1)?.min ?: 101
    return ((s - band.min).toFloat() / (upper - band.min).coerceAtLeast(1)).coerceIn(0f, 1f)
}

/** What mood he was in a week ago: the mood for the average of the 7 scored days before the last 7 (null when there are none, so there is nothing to show). */
fun bandAWeekAgo(days: List<DayVitality>): VitalityBand? =
    vitalityScore(days.dropLast(VITALITY_RECENT_DAYS))?.let { VitalityBand.of(it) }

// ---- the future him ----

/** Whether something should be started (a dose, the skin care or a repeating thing that keeps being missed) or stopped (a bad habit). */
enum class ChangeKind { START, STOP }

/** One thing to change, and the points a week it would give back. */
data class FutureChange(val kind: ChangeKind, val label: String, val points: Int)

/** How the week would look with the biggest losses put right: [band] is his mood, [average] the points a day, [gainPerDay] what that is more than now, [changes] what to start and stop. */
data class WeekProjection(val band: VitalityBand, val average: Int, val gainPerDay: Int, val changes: List<FutureChange>)

private fun changeLabel(move: PointMove): String = when (move.kind) {
    MoveKind.VITAMIN -> "💊 ${move.label}"
    MoveKind.SKIN -> "🧴 ${move.label}"
    MoveKind.CHORE -> "🔁 ${move.label}"
    else -> move.label
}

/**
 * The week as it would be if the [limit] biggest things it lost were put right (the doses, the skin care and the repeating things not done are started; the bad habits are stopped): the points they took, spread over the days
 * of the week, added to today's average. Null when nothing was lost, or there is no record to go by.
 */
fun projectWeek(days: List<DayVitality>, limit: Int = 3): WeekProjection? {
    val week = days.takeLast(VITALITY_RECENT_DAYS)
    val scored = week.count { it.hasRecord }
    val now = vitalityScore(days) ?: return null
    if (scored == 0) return null
    val picks = pointMovesOver(week).lost.filter { it.points > 0 && it.kind in setOf(MoveKind.VITAMIN, MoveKind.SKIN, MoveKind.CHORE, MoveKind.BAD_HABIT) }.take(limit)
    if (picks.isEmpty()) return null
    val gain = (picks.sumOf { it.points }.toDouble() / scored).roundToInt()
    if (gain <= 0) return null
    val average = (now + gain).coerceAtMost(100)
    return WeekProjection(
        band = VitalityBand.of(average),
        average = average,
        gainPerDay = average - now,
        changes = picks.map { FutureChange(if (it.kind == MoveKind.BAD_HABIT) ChangeKind.STOP else ChangeKind.START, changeLabel(it), it.points) },
    )
}
