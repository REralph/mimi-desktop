package com.example.a2desktop.logic

import java.time.LocalDate
import kotlin.math.roundToInt

// The Vitality card's SCORE, where its points go, and the companion's mood trail (2026-11-30, the user, voice: "remove the percentage and add the score, keep it as a number even if it goes from 100 to 10,000, so we can understand
// where I'm losing points and where I'm gaining them; and show the previous states of the emoji and where he can improve, slowly fading better and slowly fading worse"). Plain functions of plain values, unit-tested; nothing here draws.
//
//  * A day is still worth up to 100 points (see VitalityPoints.kt). The SCORE is what every recorded day has banked, added up and never rescaled — it keeps climbing with the days (a perfect day is +100), so it can reach thousands.
//    Today counts only what has really been done so far: a dose still to take, or tonight's skin care, earns nothing until it is ticked (the companion's mood and the squares still count them as coming, so he isn't sad at breakfast).
//  * "Where the points go" lists, for a stretch of days, what earned points and what lost them — a dose missed, the evening's skin care skipped, a recurring thing late or overdue, a bad habit.
//  * The companion's mood on each of the last days (his trail), and the ladder of moods from worst to best with what it takes to climb to the next one or to slip to the one below.

/** The most days the score counts back (about three years); the squares and the rank still use only the last [VITALITY_DAYS]. */
const val SCORE_MAX_DAYS = 1100

// ---- a day's points so far ----

/** The day's parts as they stand NOW: like [DayVitality.parts], but a dose still to take and tonight's skin care (today's) earn nothing until they are done. */
internal fun DayVitality.partsSoFar(): List<PointPart> = buildList {
    if (due > 0) add(PointPart(PartKind.VITAMINS, VITAMIN_WEIGHT, vitaminFractionSoFar))
    skin?.let { s -> add(PointPart(PartKind.SKIN, SKIN_WEIGHT, when (s) { DoseState.TAKEN -> 1.0; DoseState.NOT_TAKEN -> if (SKIN_KEY in excused) 1.0 else 0.0; else -> 0.0 })) }
    if (chores.isNotEmpty()) add(PointPart(PartKind.CHORES, CHORE_WEIGHT, chores.map { if (it.state == ChoreState.MISSED && it.name in excused) 1.0 else it.credit }.average()))
}

/**
 * The same arithmetic as [pointShares] — the parts' 100 points shared out in whole numbers, then each part's earned share — for any list of parts, with one difference: a part that earned nothing is never handed a stray
 * point by the rounding (when 62.5 and 37.5 are rounded to 63 and 37, the 38 earned by a part worth 37.5 used to leave its extra point with a part that had earned none). A test checks the two otherwise agree.
 */
internal fun sharesOf(parts: List<PointPart>): List<PointShare> {
    if (parts.isEmpty()) return emptyList()
    val weight = parts.sumOf { it.weight }.toDouble()
    val possible = parts.map { 100.0 * it.weight / weight }
    val possibleInt = shareOut(possible, 100)
    val earned = parts.mapIndexed { i, p -> possible[i] * p.earned }
    val caps = possibleInt.mapIndexed { i, cap -> if (parts[i].earned > 0.0) cap else 0 }
    val earnedInt = shareOut(earned, earned.sum().roundToInt(), caps = caps)
    return parts.mapIndexed { i, p -> PointShare(p.kind, earnedInt[i], possibleInt[i]) }
}

/** The points the day has earned before the habits, the gym and the bonus things, counting what is still to take today as taken (what the day's score counts): all 100 when nothing was on it. */
internal val DayVitality.earnedOptimistic: Int
    get() = sharesOf(parts).let { shares -> if (shares.isEmpty()) 100 else shares.sumOf { it.earned } }

/** The day's 100 points shared out as they stand now: what each part has earned so far, out of what it can give. */
fun DayVitality.pointSharesSoFar(): List<PointShare> = sharesOf(partsSoFar())

/**
 * The points the day has BANKED, 0 to 100 (null for a day with no record): what has really been earned — the vitamins taken (or forgiven), the skin care done, the recurring things settled — plus the gym, the bonus things and the
 * good habits, less the bad habits. For a day gone by it is the day's [DayVitality.score]; for today it is less until the rest is done.
 */
fun DayVitality.bankedPoints(): Int? {
    if (!hasRecord) return null
    val shares = pointSharesSoFar()
    val earned = if (shares.isEmpty()) 100 else shares.sumOf { it.earned }
    return (earned + habitDelta + (if (gym) gymPoints else 0) + choreBonus + BONUS_POINTS * bonus.size).coerceIn(0, 100)
}

/** The points today can still earn (a dose still to take, tonight's skin care): what [DayVitality.score] counts as coming, less what is banked. 0 for a day gone by. */
fun DayVitality.toEarn(): Int = ((score ?: 0) - (bankedPoints() ?: 0)).coerceAtLeast(0)

// ---- the score ----

/** What a day is worth at most: the score is read "out of" this many points for each day that counts. */
const val DAY_POINTS = 100

/** The Vitality score: every recorded day's banked points added up. */
fun vitalityTotal(days: List<DayVitality>): Int = days.sumOf { it.bankedPoints() ?: 0 }

/**
 * The stretches of days the score is read over (the buttons under the number; 2026-11-30, "let's make it out of... within three days or one week"): every day is worth up to [DAY_POINTS], so n days are worth up to n x 100 —
 * 100, 300, 700, 3,000, 9,000. [days] is null for "All": every day since the record began. [phrase] finishes "points ...".
 */
enum class VitalityPeriod(val label: String, val days: Int?, val phrase: String) {
    DAY("Today", 1, "today"),
    THREE_DAYS("3 days", 3, "in the last 3 days"),
    WEEK("Week", 7, "in the last 7 days"),
    MONTH("Month", 30, "in the last 30 days"),
    THREE_MONTHS("3 months", 90, "in the last 90 days"),
    ALL("All", null, "since the record began"),
    ;

    companion object {
        /** The stretch the card opens on until the user chooses. */
        val DEFAULT = WEEK
    }
}

/**
 * The points gathered over a [period] out of what they could have been: [gathered] is what the days banked, [possible] is [DAY_POINTS] for each of the [recordedDays] in the stretch that has a record (a day with none —
 * before ticking began — is not counted against you), [toEarn] what today can still add if today is in the stretch, [since] the first recorded day of the stretch.
 */
data class PeriodScore(val period: VitalityPeriod, val gathered: Int, val possible: Int, val recordedDays: Int, val toEarn: Int, val since: LocalDate?)

/** [record] (oldest first, ending today) read over [period]. */
fun periodScore(record: List<DayVitality>, period: VitalityPeriod): PeriodScore {
    val window = period.days?.let { record.takeLast(it) } ?: record
    val scored = window.filter { it.hasRecord }
    return PeriodScore(
        period, gathered = scored.sumOf { it.bankedPoints() ?: 0 }, possible = scored.size * DAY_POINTS, recordedDays = scored.size,
        toEarn = window.lastOrNull()?.takeIf { it.hasRecord }?.toEarn() ?: 0, since = scored.firstOrNull()?.date,
    )
}

/** What a day's cell in the Calendar says (2026-11-30): [plus] the points the day has banked (out of 100) and [minus] the points it is short of 100 — what was missed or taken off; what today can still earn is not counted as short. */
data class CellPoints(val plus: Int, val minus: Int)

/** The cell's points for the day (null for a day with no record, or one still to come). */
fun DayVitality.cellPoints(): CellPoints? = bankedPoints()?.let { banked -> CellPoints(banked, (DAY_POINTS - banked - toEarn()).coerceAtLeast(0)) }

/** The score up to and including each day: every recorded day's banked points added up, running along [record] (oldest first). */
fun runningTotals(record: List<DayVitality>): Map<LocalDate, Int> {
    var sum = 0
    val out = LinkedHashMap<LocalDate, Int>(record.size)
    record.forEach { day ->
        sum += day.bankedPoints() ?: 0
        out[day.date] = sum
    }
    return out
}

/** The points banked over the last [VITALITY_RECENT_DAYS] days. */
fun weekBanked(days: List<DayVitality>): Int = days.takeLast(VITALITY_RECENT_DAYS).sumOf { it.bankedPoints() ?: 0 }

/** How the score reads: with thousands separated by a comma — 1,874 — and a real minus sign if it is ever below nought. */
fun scoreText(points: Int): String = (if (points < 0) "−" else "") + java.text.NumberFormat.getIntegerInstance(java.util.Locale.UK).format(kotlin.math.abs(points.toLong()))

// ---- where the points went ----

/** What kind of thing moved the points. */
enum class MoveKind { VITAMIN, SKIN, CHORE, GOOD_HABIT, GYM, BONUS, BAD_HABIT }

/** One line of "where the points go": what the card calls the thing ([label]), how many points it moved ([points], always positive — which list it is in says which way) and on how many days ([times]). */
data class PointMove(val kind: MoveKind, val label: String, val points: Int, val times: Int = 1)

/**
 * Where the points of a day, or of a stretch of days, went: [gained] what was earned, [lost] what was missed or taken off (a dose not taken, skin care not done, a recurring thing late or overdue — what it would have earned —
 * and each bad habit's cost) and [toEarn] what today can still earn. Biggest first.
 */
data class PointMoves(val gained: List<PointMove>, val lost: List<PointMove>, val toEarn: List<PointMove>) {
    val gainedPoints: Int get() = gained.sumOf { it.points }
    val lostPoints: Int get() = lost.sumOf { it.points }
    val toEarnPoints: Int get() = toEarn.sumOf { it.points }
}

private val NO_MOVES = PointMoves(emptyList(), emptyList(), emptyList())

/** What a dose is worth in sharing its part out (never negative); [allEqual] when every dose is worth nothing, so they count the same. */
private fun DayVitality.doseWeights(names: List<String>, allEqual: Boolean): List<Double> = names.map { if (allEqual) 1.0 else doseWeight(it).toDouble() }

/** Splits [total] over [names] by their weights, in whole numbers that add up to [total] (nothing for an empty list). */
private fun DayVitality.splitByWeight(total: Int, names: List<String>, allEqual: Boolean): List<Int> {
    if (names.isEmpty() || total <= 0) return List(names.size) { 0 }
    val w = doseWeights(names, allEqual)
    val sum = w.sum()
    if (sum <= 0.0) return shareOut(List(names.size) { total.toDouble() / names.size }, total)
    return shareOut(w.map { total * it / sum }, total)
}

/** The recurring things' share of the day split between them as it stands now: each one's points earned and the most it could have given, in the order of [DayVitality.chores]. */
internal fun DayVitality.choreSharesSoFar(): List<Pair<Int, Int>> {
    val share = pointSharesSoFar().firstOrNull { it.kind == PartKind.CHORES } ?: return emptyList()
    val each = share.possible.toDouble() / chores.size
    val possible = shareOut(List(chores.size) { each }, share.possible)
    val earned = chores.mapIndexed { i, c -> possible[i] * (if (c.state == ChoreState.MISSED && c.name in excused) 1.0 else c.credit) }
    return shareOut(earned, share.earned, caps = possible).zip(possible)
}

/**
 * Where one day's points went (nothing for a day with no record). The vitamins' share is split between the doses by what each is worth, the skin care and each recurring thing take theirs, then the gym, the bonus things and
 * the good habits add and the bad habits take off — and where the day hit the top (100) or the bottom (0) the extras or the costs are cut back, so that the gained points less the bad habits' costs are exactly [bankedPoints].
 */
fun DayVitality.pointMoves(): PointMoves {
    if (!hasRecord) return NO_MOVES
    val gained = mutableListOf<PointMove>()
    val lost = mutableListOf<PointMove>()
    val toEarn = mutableListOf<PointMove>()
    val shares = pointSharesSoFar().associateBy { it.kind }

    shares[PartKind.VITAMINS]?.let { share ->
        val earnedDoses = taken + missed.filter { it in excused }
        val lostDoses = missed.filter { it !in excused }
        val pendingDoses = pending
        val allEqual = (taken + missed + pending).sumOf { doseWeight(it) } == 0
        val remainder = share.possible - share.earned
        val wLost = doseWeights(lostDoses, allEqual).sum()
        val wPending = doseWeights(pendingDoses, allEqual).sum()
        val (lostTotal, pendingTotal) = if (wLost + wPending <= 0.0) 0 to 0 else shareOut(listOf(remainder * wLost / (wLost + wPending), remainder * wPending / (wLost + wPending)), remainder).let { it[0] to it[1] }
        splitByWeight(share.earned, earnedDoses, allEqual).forEachIndexed { i, p -> if (p > 0) gained += PointMove(MoveKind.VITAMIN, earnedDoses[i], p) }
        splitByWeight(lostTotal, lostDoses, allEqual).forEachIndexed { i, p -> if (p > 0) lost += PointMove(MoveKind.VITAMIN, lostDoses[i], p) }
        splitByWeight(pendingTotal, pendingDoses, allEqual).forEachIndexed { i, p -> if (p > 0) toEarn += PointMove(MoveKind.VITAMIN, pendingDoses[i], p) }
    }
    shares[PartKind.SKIN]?.let { share ->
        if (share.earned > 0) gained += PointMove(MoveKind.SKIN, SKIN_KEY, share.earned)
        val rest = share.possible - share.earned
        if (rest > 0) {
            val left = PointMove(MoveKind.SKIN, SKIN_KEY, rest)
            if (skin == DoseState.PLANNED) toEarn.add(left) else lost.add(left) // tonight's is still to earn; an evening gone by without it is lost
        }
    }
    if (chores.isNotEmpty()) choreSharesSoFar().forEachIndexed { i, (earned, possible) ->
        if (earned > 0) gained += PointMove(MoveKind.CHORE, chores[i].name, earned)
        if (possible - earned > 0) lost += PointMove(MoveKind.CHORE, chores[i].name, possible - earned)
    }

    // What goes on top of the day's 100 and what comes off it: the good habits, the gym and the bonus things; the bad habits. The day is kept between 0 and 100, so any excess is taken back off the extras (the last first)
    // and any shortfall off the costs.
    val extras = mutableListOf<PointMove>()
    goodHabits.forEach { name -> (habitPoints[name] ?: 0).takeIf { it > 0 }?.let { extras += PointMove(MoveKind.GOOD_HABIT, name, it) } }
    if (gym) extras += PointMove(MoveKind.GYM, "⚡ Gym", gymPoints)
    if (choreBonus > 0) extras += PointMove(MoveKind.CHORE, "Repeating things done", choreBonus)
    bonus.forEach { extras += PointMove(MoveKind.BONUS, it, BONUS_POINTS) }
    val costs = badHabits.map { name -> PointMove(MoveKind.BAD_HABIT, name, (-(habitPoints[name] ?: -BAD_HABIT_DAMAGE)).coerceAtLeast(0)) }.filter { it.points > 0 }.toMutableList()
    val earnedParts = shares.values.sumOf { it.earned }.let { if (shares.isEmpty()) 100 else it }
    val raw = earnedParts + extras.sumOf { it.points } - costs.sumOf { it.points }
    var overflow = (raw - 100).coerceAtLeast(0)
    for (i in extras.indices.reversed()) {
        val cut = minOf(extras[i].points, overflow)
        extras[i] = extras[i].copy(points = extras[i].points - cut)
        overflow -= cut
    }
    var shortfall = (-raw).coerceAtLeast(0)
    for (i in costs.indices.reversed()) {
        val cut = minOf(costs[i].points, shortfall)
        costs[i] = costs[i].copy(points = costs[i].points - cut)
        shortfall -= cut
    }
    gained += extras.filter { it.points > 0 }
    lost += costs.filter { it.points > 0 }
    return PointMoves(gained, lost, toEarn)
}

/**
 * One line that reconciles the lists with the score: "607 earned − 15 taken off by bad habits = 592 banked" — the bad habits' costs are the only thing under "losing" that comes off the score; the rest is what was never earned. [banked]
 * is the points the same days banked.
 */
fun movesSummary(moves: PointMoves, banked: Int): String {
    val costs = moves.lost.filter { it.kind == MoveKind.BAD_HABIT }.sumOf { it.points }
    return if (costs > 0) "${scoreText(moves.gainedPoints)} earned − ${scoreText(costs)} taken off by bad habits = ${scoreText(banked)} banked" else "${scoreText(moves.gainedPoints)} earned = ${scoreText(banked)} banked"
}

/** Several days' moves added up by thing (the same dose on three days is one line, ×3), biggest first. */
fun pointMovesOver(days: List<DayVitality>): PointMoves {
    fun sum(pick: (PointMoves) -> List<PointMove>): List<PointMove> =
        days.flatMap { pick(it.pointMoves()) }.groupBy { it.kind to it.label }
            .map { (key, moves) -> PointMove(key.first, key.second, moves.sumOf { it.points }, moves.sumOf { it.times }) }
            .sortedWith(compareByDescending<PointMove> { it.points }.thenBy { it.label })
    return PointMoves(sum { it.gained }, sum { it.lost }, sum { it.toEarn })
}

// ---- the companion's trail and ladder ----

/** How many of the latest days the companion's trail shows. */
const val MOOD_TRAIL_DAYS = 7

/** How the companion was on [date]: the mood for the average score of the (up to) 7 scored days ending then — null when none of them has a score (he was asleep). */
data class MoodDay(val date: LocalDate, val band: VitalityBand?)

/** The companion's mood on each of the last [count] days of [days], oldest first — the last one is the mood he has now. */
fun moodTrail(days: List<DayVitality>, count: Int = MOOD_TRAIL_DAYS): List<MoodDay> =
    days.indices.toList().takeLast(count).map { i -> MoodDay(days[i].date, vitalityScore(days.subList(0, i + 1))?.let { VitalityBand.of(it) }) }

/** One rung of the ladder of moods: [band], and how far it is from the one he is on — positive for a better mood, negative for a worse one, 0 for his own. */
data class MoodStep(val band: VitalityBand, val offset: Int)

/** The moods from the worst to the best, each with its distance from [now] (all 0 when he is asleep). */
fun moodLadder(now: VitalityBand?): List<MoodStep> = VitalityBand.entries.reversed().map { MoodStep(it, if (now == null) 0 else now.ordinal - it.ordinal) }

/** How strongly a rung is drawn: his own in full, the neighbours fading with the distance, better or worse alike (and every rung faintly when he is asleep). */
fun ladderAlpha(offset: Int, asleep: Boolean = false): Float = if (asleep) 0.25f else when (kotlin.math.abs(offset)) {
    0 -> 1f
    1 -> 0.62f
    2 -> 0.40f
    3 -> 0.26f
    else -> 0.16f
}

/** How strongly a day of the trail is drawn: today in full, each day before it a little fainter ([index] 0 is the oldest of [count]). */
fun trailAlpha(index: Int, count: Int): Float = if (count <= 1) 1f else 0.30f + 0.70f * (index + 1).toFloat() / count

/** What the average would have to do to climb to the next mood or slip to the one below ([better] and [worse] are null at the top or the bottom, or when he is asleep). */
data class MoodHints(val better: String?, val worse: String?)

fun moodHints(average: Int?, band: VitalityBand?): MoodHints {
    if (average == null || band == null) return MoodHints(null, null)
    val up = VitalityBand.entries.getOrNull(band.ordinal - 1)
    val down = VitalityBand.entries.getOrNull(band.ordinal + 1)
    return MoodHints(
        better = up?.let { "${it.emoji} ${it.label} from an average of ${it.min} a day — ${it.min - average} more a day to get there" },
        worse = down?.let { "${it.emoji} ${it.label} under ${band.min} a day — you are ${average - band.min + 1} above that" },
    )
}
