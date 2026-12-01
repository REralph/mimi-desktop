package com.example.a2desktop.logic

import java.util.Locale

// The Vitality card's points per supplement, its tally and its "More information" (2026-11-27): what each tablet is worth (shown beside its name, and changeable), the day/week/streak/rank summary, plain notes on each supplement
// (what it is for, how sure that is, what to watch, when to take it, what it goes badly with, what missing it can mean) and a few insights and suggestions worked out from what was actually recorded — saying so when there is not
// enough recorded to say anything. General information, not medical advice. Plain functions of plain values, unit-tested.

/** What a dose is worth when nothing says otherwise for its name. */
const val FALLBACK_DOSE_POINTS = 3

/** The most points one dose can be given. */
const val MAX_DOSE_POINTS = 10

/** What each supplement is worth by default (by the name the card shows): the ones that matter most for the routine count for a little more. Changeable on the card. */
val DEFAULT_DOSE_POINTS: Map<String, Int> = mapOf(
    "Vitamin D3" to 5,
    "Vitamin D3 4,000 IU" to 5,
    "Zinc" to 4,
    "Vitamin K2" to 3,
    "Morning shot" to 3, // the creatine is the morning shot now (2026-11-29)
    "Creatine" to 3, // what an older saved record calls it
    "Beef organs" to 3,
    "Magnesium + B6" to 3,
    "Omega-3" to 3,
    "L-Theanine + Lemon Balm" to 2,
    "Amino acids" to 2,
    "Clove" to FALLBACK_DOSE_POINTS, // the chewed clove and the garlic are supplements of their own now (2026-11-29): worth what they were as hand-added ones, until changed on the card
    "Garlic" to FALLBACK_DOSE_POINTS,
)

/** The points the dose called [name] is worth: the user's own value for it ([custom]), else its default, else [FALLBACK_DOSE_POINTS]. Never below 0 or above [MAX_DOSE_POINTS]. */
fun dosePointsOf(name: String, custom: Map<String, Int>): Int = (custom[name] ?: DEFAULT_DOSE_POINTS[name] ?: FALLBACK_DOSE_POINTS).coerceIn(0, MAX_DOSE_POINTS)

// ---- the trend and the coach line ----

/** How much better (positive) or worse (negative) the last 7 days scored than the 7 before, on average — null when either week has fewer than 4 scored days (too little to compare). */
fun weekTrend(days: List<DayVitality>): Int? {
    val now = days.takeLast(VITALITY_RECENT_DAYS).mapNotNull { it.score }
    val before = days.dropLast(VITALITY_RECENT_DAYS).takeLast(VITALITY_RECENT_DAYS).mapNotNull { it.score }
    if (now.size < 4 || before.size < 4) return null
    return Math.round(now.average() - before.average()).toInt()
}

/** Which way the companion's score moved between two showings of the card: up (it cheers), down (it droops) or not at all — also not at all when either is unknown (the first showing). */
enum class ScoreMove { UP, DOWN, SAME }

fun scoreMove(before: Int?, after: Int?): ScoreMove = when {
    before == null || after == null -> ScoreMove.SAME
    after > before -> ScoreMove.UP
    after < before -> ScoreMove.DOWN
    else -> ScoreMove.SAME
}

/**
 * One line on what would help most right now, from today's record only: the doses still to take, the biggest points first ("Next best: Zinc +4, Creatine +3"); once they are done, what held today back (a
 * bad habit's cost) or that the plan is complete. Null when today has no record.
 */
fun coachLine(days: List<DayVitality>): String? {
    val today = days.lastOrNull()?.takeIf { it.hasRecord } ?: return null
    val next = today.pending.sortedByDescending { today.dosePoints[it] ?: 1 }.take(2)
    if (next.isNotEmpty()) return "Next best: " + next.joinToString(", ") { "$it +${today.dosePoints[it] ?: 1}" } + " pts"
    val cost = today.badHabits.sumOf { -(today.habitPoints[it] ?: -BAD_HABIT_DAMAGE) }
    if (cost > 0) return "Today's plan is done; a bad habit cost $cost points."
    return if ((today.score ?: 0) >= BLUE_DAY_SCORE) "Everything on today's plan is done — a blue day." else "Everything on today's plan is done."
}

// ---- the tally ----

/**
 * The day, week and 60 days at a glance: [today] is today's score (null when today has no record yet), [weekPoints] and [totalPoints] add up the scores of the recorded days of the last 7 ([weekDays]) and of all 60
 * ([recordedDays]), [blueRun] is how many blue days there are in a row up to now, [bluesInLastTen] how many of the last ten days were blue, and [rank], [next] and [toNext] and [progress] (0..1) say how far along the way
 * to the next rank the colour points are.
 */
data class VitalityTally(
    val today: Int?,
    val weekPoints: Int,
    val weekDays: Int,
    val totalPoints: Int,
    val recordedDays: Int,
    val blueRun: Int,
    val bluesInLastTen: Int,
    val rank: VitalityRank,
    val next: VitalityRank?,
    val toNext: Int,
    val progress: Float,
)

fun tallyOf(days: List<DayVitality>): VitalityTally {
    val points = rankPoints(days)
    val rank = VitalityRank.of(points)
    val next = rank.next
    val floor = if (rank.min == Int.MIN_VALUE) 0 else rank.min
    val progress = if (next == null) 1f else ((points - floor).toFloat() / (next.min - floor)).coerceIn(0f, 1f)
    val week = days.takeLast(VITALITY_RECENT_DAYS).mapNotNull { it.score }
    val scored = days.mapNotNull { it.score }
    return VitalityTally(
        today = days.lastOrNull()?.score,
        weekPoints = week.sum(), weekDays = week.size,
        totalPoints = scored.sum(), recordedDays = scored.size,
        blueRun = blueRun(days),
        bluesInLastTen = days.takeLast(10).count { it.isBlue },
        rank = rank, next = next, toNext = if (next == null) 0 else next.min - points, progress = progress,
    )
}

// ---- notes on each supplement ----

/** What the card can say about one supplement: [what] it is for, [evidence] how sure that is, what to [watch] for, [timing], what it goes badly [together] with, and what [missing] it can mean. */
data class SupplementNote(val key: String, val what: String, val evidence: String, val watch: String, val timing: String, val together: String, val missing: String)

private val NOTES = listOf(
    SupplementNote(
        "vitamin d", "Helps the body use calcium for bones and teeth and supports muscles and the immune system.",
        "Well established for bones; the benefit for mood and immunity is less certain.",
        "The NHS advises no more than 100 µg (4,000 IU) a day — too much over a long time can raise blood calcium.",
        "With a meal that has some fat in it, any time of day.", "Don't add a second vitamin D product on top of the 4,000 IU softgel.", supplementEffect("vitamin d3"),
    ),
    SupplementNote(
        "vitamin k2", "Helps direct calcium to the bones and away from the arteries.",
        "Plausible and still being studied; the evidence for bone and heart benefits is mixed.",
        "Can interfere with blood-thinning medicines such as warfarin — ask a pharmacist first if you take one.",
        "With a meal that has some fat in it.", "Often taken with vitamin D; warfarin-type medicines.", supplementEffect("vitamin k2"),
    ),
    SupplementNote(
        "morning shot", "Helps muscles make quick energy for hard efforts (the creatine in it); the apple cider vinegar, turmeric and cayenne powder are mixed in with it.",
        "Well established for strength and short, intense exercise; the effect on the brain is less certain.",
        "Drink water with it; ask a doctor first with kidney or liver problems. A little water weight gain is common.",
        "Any time — what matters is taking it daily.", "Nothing notable.", supplementEffect("creatine"),
    ),
    SupplementNote(
        "beef organ", "A source of iron, vitamin B12, vitamin A and folate from liver and other organs.",
        "Nutritionally sound as a food source; the claimed wider benefits are not well tested.",
        "Too much vitamin A or copper over time can be harmful — keep to the label, and avoid it in pregnancy.",
        "With a meal.", "Count it with any other vitamin A, copper or zinc you take.", supplementEffect("beef organs"),
    ),
    SupplementNote(
        "zinc", "Supports the immune system, skin and wound healing, and taste and smell.",
        "Well established as an essential mineral; extra zinc for colds is modest and mixed.",
        "The NHS says no more than 25 mg a day from supplements — more can lower the copper the body absorbs and upset the stomach.",
        "With food (it can upset an empty stomach), apart from magnesium and iron if you can.", "Compete for absorption with iron and calcium; long-term high zinc lowers copper.", supplementEffect("zinc"),
    ),
    SupplementNote(
        "magnesium", "Helps muscles relax and nerves work, and is involved in sleep and energy.",
        "Well established as a nutrient; the effect of extra magnesium on sleep or cramps is modest and mixed.",
        "The NHS says 400 mg or less a day of supplements is unlikely to harm (more can cause diarrhoea); no more than 10 mg a day of vitamin B6.",
        "In the evening, with food.", "Can reduce the absorption of some antibiotics and bone medicines — leave a few hours between them.", supplementEffect("magnesium"),
    ),
    SupplementNote(
        "omega", "EPA and DHA fats that support the heart and brain and help calm inflammation.",
        "Well established for lowering triglycerides; benefits for mood, joints and the heart are mixed.",
        "Can have a mild blood-thinning effect at high doses; fishy burps are common — taking it with food helps.",
        "With a meal that has some fat in it.", "Blood-thinning medicines.", supplementEffect("omega-3"),
    ),
    SupplementNote(
        "theanine", "An amino acid from tea that promotes calm without drowsiness; lemon balm is a gentle calming herb.",
        "Some evidence for relaxation and focus; the studies are small.",
        "Can add to the effect of sedatives and blood-pressure medicines.",
        "In the evening, or when you want to feel calmer.", "Sedatives and blood-pressure medicines.", supplementEffect("l-theanine"),
    ),
    SupplementNote(
        "ashwagandha", "A herb used to ease stress and help sleep.",
        "Some small studies suggest a modest effect on stress; long-term safety is not well known.",
        "Not for pregnancy, and it can affect thyroid levels and some medicines — ask a pharmacist if you take any.",
        "Morning or evening, with food.", "Thyroid medicines, sedatives and immune-suppressing medicines.", supplementEffect("ashwagandha"),
    ),
    SupplementNote(
        "amino", "Essential amino acids — the building blocks of muscle protein — with a black-pepper extract (BioPerine) that helps absorption.",
        "Helpful when protein intake is low; no clear extra benefit when it is already enough.",
        "The pepper extract can raise how much of other medicines or supplements is absorbed.",
        "Around training.", "Take it away from medicines and the zinc tablet.", supplementEffect("amino acids"),
    ),
    SupplementNote(
        "clove", "A whole clove bud chewed slowly in the evening; the eugenol in it numbs the gums and freshens the breath.",
        "Traditional use: there is little modern research on chewing cloves for health.",
        "Eugenol can slow blood clotting — ask a pharmacist first if you take a blood thinner. Keep to whole cloves: clove oil and large amounts of powder can harm the liver.",
        "In the evening, after food.", "Blood-thinning medicines.", supplementEffect("clove"),
    ),
    SupplementNote(
        "garlic", "Raw garlic, chopped and left to stand so its allicin forms — a food with a long use for the heart.",
        "Small effects on blood pressure and cholesterol in trials (mostly of supplements); no good evidence that it prevents colds.",
        "It can upset the stomach and cause heartburn, and it thins the blood a little — mention it before an operation if you eat a lot.",
        "In the evening, with food; chop it and let it stand about ten minutes first.", "Blood-thinning medicines.", supplementEffect("garlic"),
    ),
    SupplementNote(
        "wellman", "A multivitamin and mineral tablet covering many small gaps.",
        "Fills gaps if the diet is lacking; little proven benefit if it is already varied.",
        "Check the vitamin A, B6 and zinc against the other supplements — doubling up is the risk.",
        "With a meal.", "Overlaps with vitamin D, zinc and B6 in other products.", supplementEffect("wellman"),
    ),
)

/** The note for the supplement called [name] (found by words in its name, whatever the capitals), or null for one the card has no note on. */
fun supplementNote(name: String): SupplementNote? {
    val n = name.lowercase(Locale.ROOT)
    return NOTES.firstOrNull { it.key in n }
}

// ---- what the recorded days say ----

/** At least this many recorded days are needed before anything is said about how the routine is going. */
const val INSIGHT_MIN_DAYS = 7

/**
 * Things the recorded days show, in plain words and only from what was recorded: how often each supplement was taken lately, whether the last week was better or worse than the one before, the gym, bad habits. [gymKnown]
 * says the gym and habits are up to date (otherwise they are left out). With fewer than [INSIGHT_MIN_DAYS] recorded days it says there is not enough yet — and it says nothing about sleep, diet or running, which are not
 * recorded here. Nothing is a diagnosis and nothing claims one thing causes another.
 */
fun insightsOf(days: List<DayVitality>, gymKnown: Boolean): List<String> {
    val recorded = days.filter { it.hasRecord }
    if (recorded.size < INSIGHT_MIN_DAYS) return listOf("Not enough days recorded yet (${recorded.size} so far) to say much — keep ticking and this fills in.")
    val out = mutableListOf<String>()
    val week = days.takeLast(VITALITY_RECENT_DAYS).filter { it.hasRecord }
    val names = week.flatMap { it.taken + it.missed }.distinct()
    names.map { name -> Triple(name, week.count { name in it.missed }, week.count { name in it.taken || name in it.missed }) }
        .filter { (_, missed, counted) -> counted >= 4 && missed * 2 >= counted }
        .sortedByDescending { it.second.toDouble() / it.third }
        .take(2)
        .forEach { (name, missed, counted) -> out += "$name was missed on $missed of the last $counted days it was due." }
    val prior = days.dropLast(VITALITY_RECENT_DAYS).takeLast(VITALITY_RECENT_DAYS).mapNotNull { it.score }
    val now = week.mapNotNull { it.score }
    if (prior.size >= 4 && now.size >= 4) {
        val a = now.average()
        val b = prior.average()
        out += when {
            a - b >= 8 -> "The last week scored better than the week before (${a.toInt()} against ${b.toInt()})."
            b - a >= 8 -> "The last week scored lower than the week before (${a.toInt()} against ${b.toInt()})."
            else -> "The last week is about the same as the week before (${a.toInt()} against ${b.toInt()})."
        }
    }
    if (gymKnown) {
        val gym = days.takeLast(VITALITY_RECENT_DAYS).count { it.gym }
        val routine = week.count { (it.score ?: 0) >= 70 }
        if (gym >= 4 && week.isNotEmpty() && routine * 100 < 60 * week.size) {
            out += "You trained on $gym of the last 7 days while the routine scored 70 or more on only $routine of ${week.size} — worth a look at recovery. (This notices a pattern; it doesn't say one causes the other.)"
        } else if (gym == 0) {
            out += "No gym recorded in the last 7 days."
        }
        val habits = days.takeLast(14).sumOf { it.badHabits.size }
        if (habits >= 3) out += "$habits bad habits logged in the last 14 days (each costs $BAD_HABIT_DAMAGE points a day)."
    }
    out += "Sleep, food and running aren't recorded here, so nothing is said about them."
    return out
}

/**
 * Up to three suggestions, most useful first, only from what the days show: the supplement missed most, the ones taken on less than half their days (a prompt to review the routine, not to take more), and
 * timing and overlap notes for what is being missed. Empty when there is nothing to suggest — or not enough recorded.
 */
fun recommendationsOf(days: List<DayVitality>): List<String> {
    val recorded = days.takeLast(30).filter { it.hasRecord }
    if (recorded.size < INSIGHT_MIN_DAYS) return emptyList()
    val perName = recorded.flatMap { it.taken + it.missed }.distinct().map { name ->
        val taken = recorded.count { name in it.taken }
        val counted = taken + recorded.count { name in it.missed }
        Triple(name, taken, counted)
    }.filter { it.third >= 4 }
    val out = mutableListOf<String>()
    perName.minByOrNull { it.second.toDouble() / it.third }?.takeIf { it.second * 100 < 70 * it.third }?.let { (name, taken, counted) ->
        val note = supplementNote(name)
        out += "$name is the one missed most (taken $taken of $counted days)." + (note?.let { " Timing: ${it.timing.replaceFirstChar { c -> c.lowercase() }}" } ?: "")
    }
    val rarely = perName.filter { it.second * 2 < it.third }
    if (rarely.size >= 2) out += "${rarely.size} supplements were taken on fewer than half their days (${rarely.joinToString(", ") { it.first }}) — a good moment to review the routine and drop what you won't keep up."
    val skin = recorded.filter { it.skin != null && it.skin != DoseState.PLANNED }
    if (skin.size >= 4 && skin.count { it.skin == DoseState.TAKEN } * 2 < skin.size) out += "The skin care evenings were done on under half the evenings — the routine may be too long to keep up; the minimised card keeps just tonight in view."
    return out.take(3)
}
