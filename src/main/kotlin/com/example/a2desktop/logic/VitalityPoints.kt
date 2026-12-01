package com.example.a2desktop.logic

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.roundToInt

// The points behind the Vitality card (2026-11-25). A day is worth 100 points, shared out between what was on it: the vitamins and supplements (weight 50), the evening's skin care
// (30) and the recurring things settled that day — changing the bed sheets, the water change, a haircut (20). A part that wasn't on that day (a rest night, nothing recurring due)
// gives its share to the others, so a day with only vitamins is still worth the full 100. Bad habits take points off and the gym puts some back. Each thing may be missed
// twice in two months without costing anything (the allowance), and over the 60 days every square is worth points by its colour — blue +3 up to red −3 — which add up to a rank.
// Plain functions of plain values, unit-tested; nothing here draws.

/** The weights the day's 100 points are shared out by: vitamins, the evening's skin care, the recurring things. Only the parts that were on the day take part. */
const val VITAMIN_WEIGHT = 50
const val SKIN_WEIGHT = 30
const val CHORE_WEIGHT = 20

/** How much of its share a recurring thing earns when it is done late (on time earns all of it, not done in time none). */
const val LATE_CHORE_CREDIT = 0.5

/** How many misses of each thing are forgiven in any [FREE_MISS_DAYS] days — the life-happens allowance ("twice every two months"). */
const val FREE_MISSES = 2
const val FREE_MISS_DAYS = 60

/** The name the evening's skin care goes by in the allowance and on the day's lines. */
const val SKIN_KEY = "Skin care"

/** How well a recurring thing was done: on or before the day it was due, late, or not in time (it went overdue and nothing was ticked). */
enum class ChoreState { ON_TIME, LATE, MISSED }

/** A recurring thing settled on a day: [name], how it went, and for a late one how many days after its day it was done. */
data class ChoreOutcome(val name: String, val state: ChoreState, val daysLate: Int = 0) {
    /** The share of its points it earned: all when on time, [LATE_CHORE_CREDIT] when late, none when missed. */
    val credit: Double get() = when (state) {
        ChoreState.ON_TIME -> 1.0
        ChoreState.LATE -> LATE_CHORE_CREDIT
        ChoreState.MISSED -> 0.0
    }
}

/** The three things a day's points come from. */
enum class PartKind { VITAMINS, SKIN, CHORES }

/** One part of a day: its [weight] and how much of it was earned (0..1). */
data class PointPart(val kind: PartKind, val weight: Int, val earned: Double)

/** One part's points as whole numbers: [earned] out of [possible] (the possibles of a day add up to 100). */
data class PointShare(val kind: PartKind, val earned: Int, val possible: Int)

/** What was on the day, as parts: the vitamins if any dose was due, the skin care if an evening was on, the recurring things if any were settled. A forgiven miss counts as done. */
val DayVitality.parts: List<PointPart>
    get() = buildList {
        if (due > 0) add(PointPart(PartKind.VITAMINS, VITAMIN_WEIGHT, vitaminFraction))
        skin?.let { s -> add(PointPart(PartKind.SKIN, SKIN_WEIGHT, if (s == DoseState.NOT_TAKEN && SKIN_KEY !in excused) 0.0 else 1.0)) }
        if (chores.isNotEmpty()) add(PointPart(PartKind.CHORES, CHORE_WEIGHT, chores.map { if (it.state == ChoreState.MISSED && it.name in excused) 1.0 else it.credit }.average()))
    }

/**
 * Spreads [target] over [values] in whole numbers: each is rounded down and the leftover goes to the biggest fractions first (never past its cap in [caps], when given), so the parts add up
 * to exactly [target]; if rounding down overshoots it, the smallest fractions give a point back.
 */
internal fun shareOut(values: List<Double>, target: Int, caps: List<Int>? = null): List<Int> {
    val out = values.map { floor(it + 1e-9).toInt() }.toMutableList()
    val fraction = { i: Int -> values[i] - floor(values[i] + 1e-9) }
    var left = target - out.sum()
    for (i in values.indices.sortedWith(compareByDescending<Int> { fraction(it) }.thenBy { it })) {
        if (left <= 0) break
        if (caps != null && out[i] >= caps[i]) continue
        out[i] += 1
        left--
    }
    for (i in values.indices.sortedWith(compareBy<Int> { fraction(it) }.thenByDescending { it })) {
        if (left >= 0) break
        if (out[i] <= 0) continue
        out[i] -= 1
        left++
    }
    return out
}

/** The day's 100 points shared out: each part's earned points out of what it could give, in whole numbers (empty when nothing was on the day). */
fun DayVitality.pointShares(): List<PointShare> {
    val ps = parts
    if (ps.isEmpty()) return emptyList()
    val weight = ps.sumOf { it.weight }.toDouble()
    val possible = ps.map { 100.0 * it.weight / weight }
    val possibleInt = shareOut(possible, 100)
    val earned = ps.mapIndexed { i, p -> possible[i] * p.earned }
    val earnedInt = shareOut(earned, earned.sum().roundToInt(), caps = possibleInt)
    return ps.mapIndexed { i, p -> PointShare(p.kind, earnedInt[i], possibleInt[i]) }
}

/** The points the day earned before bad habits and the gym: all 100 when nothing was on it. */
val DayVitality.earnedPoints: Int
    get() = pointShares().let { shares -> if (shares.isEmpty()) 100 else shares.sumOf { it.earned } }

/** The recurring things' share of the day split between them: each one's points earned and the most it could have given, in the order of [DayVitality.chores]. */
fun DayVitality.choreShares(): List<Pair<Int, Int>> {
    val share = pointShares().firstOrNull { it.kind == PartKind.CHORES } ?: return emptyList()
    val each = share.possible.toDouble() / chores.size
    val possible = shareOut(List(chores.size) { each }, share.possible)
    val earned = chores.mapIndexed { i, c -> possible[i] * (if (c.state == ChoreState.MISSED && c.name in excused) 1.0 else c.credit) }
    val earnedInt = shareOut(earned, share.earned, caps = possible)
    return earnedInt.zip(possible)
}

/** What a day missed, by name: the doses not taken, the evening's skin care if it wasn't done, the recurring things that went overdue. */
fun DayVitality.missedNames(): List<String> =
    missed + (if (skin == DoseState.NOT_TAKEN) listOf(SKIN_KEY) else emptyList()) + chores.filter { it.state == ChoreState.MISSED }.map { it.name }

/**
 * The allowance: each thing (a dose, the skin care, a recurring thing) may be missed [freeMisses] times in any [windowDays] days without costing anything. Goes through [days]
 * (oldest first) and marks the misses it forgives — a miss is forgiven when fewer than [freeMisses] earlier ones of the same thing were forgiven within the window before it.
 */
fun withAllowance(days: List<DayVitality>, freeMisses: Int = FREE_MISSES, windowDays: Int = FREE_MISS_DAYS): List<DayVitality> {
    val forgiven = mutableMapOf<String, MutableList<LocalDate>>()
    return days.map { day ->
        val excused = linkedMapOf<String, Int>()
        for (name in day.missedNames().distinct()) {
            val earlier = forgiven.getOrPut(name.lowercase()) { mutableListOf() }
            val inWindow = earlier.count { ChronoUnit.DAYS.between(it, day.date) < windowDays }
            if (inWindow < freeMisses) {
                excused[name] = inWindow + 1
                earlier.add(day.date)
            }
        }
        if (excused.isEmpty()) day else day.copy(excused = excused)
    }
}

// ---- the rank ----

/** What a square of each colour is worth in the rank: blue days add, the rest take away (a day with no record is worth nothing). */
fun tonePoints(tone: SquareTone): Int = when (tone) {
    SquareTone.BLUE -> 3
    SquareTone.SOFT -> 1
    SquareTone.VIOLET -> -1
    SquareTone.RED -> -3
    SquareTone.NONE -> 0
}

/** The rank points over [days]: every square's colour added up. */
fun rankPoints(days: List<DayVitality>): Int = days.sumOf { tonePoints(toneOf(it.score)) }

/** How many squares there are of each colour among [days]. */
fun toneCounts(days: List<DayVitality>): Map<SquareTone, Int> = days.groupingBy { toneOf(it.score) }.eachCount()

/** The rank for the 60 days' points. */
enum class VitalityRank(val emoji: String, val label: String, val min: Int) {
    LEGEND("👑", "Legend", 120),
    DIAMOND("💎", "Diamond", 90),
    GOLD("🥇", "Gold", 60),
    SILVER("🥈", "Silver", 30),
    BRONZE("🥉", "Bronze", 10),
    ROOKIE("🌱", "Rookie", Int.MIN_VALUE),
    ;

    /** The rank above this one, or null at the top. */
    val next: VitalityRank? get() = entries.getOrNull(ordinal - 1)

    companion object {
        fun of(points: Int): VitalityRank = entries.first { points >= it.min }
    }
}
