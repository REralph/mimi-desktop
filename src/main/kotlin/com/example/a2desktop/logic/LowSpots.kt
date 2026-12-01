package com.example.a2desktop.logic

import java.util.Locale

// The Vitality card's "Where I'm low" (2026-11-26): for each section that has been running low — the vitamins and supplements (each one on its own), the skin care, the upkeep that is overdue,
// the gym, the bad habits — what the numbers are and how being low on it could be affecting you. The effects are general information in plain words ("can", "may"), not a diagnosis: a missed
// dose does not mean a deficiency. Plain functions of plain values, unit-tested.

/** How many of the latest days the "low" judgement looks at. */
const val LOW_WINDOW_DAYS = 30

/** A thing done on fewer than this share of the days it was on (in percent) counts as low... */
const val LOW_BELOW_PERCENT = 70

/** ...once at least this many of its days were counted, so one miss in two days is not "low". */
const val LOW_MIN_DAYS = 4

/** How many gym-less days in a row the latest week must show for the gym to count as low. */
const val LOW_GYM_DAYS = 7

/** The most items listed under one section (the worst first); the rest are counted. */
const val LOW_MAX_ITEMS = 6

/** How many bad-habit days in the window it takes for a habit to be listed. */
const val LOW_HABIT_TIMES = 2

enum class LowKind { VITAMINS, SKIN, UPKEEP, GYM, HABITS }

/** One thing that is low: its [name], what the count says ([stat]) and how that can affect you ([effect]). */
data class LowItem(val name: String, val stat: String, val effect: String)

/** One section that is low: its title and a one-line [stat] for the whole section, with the [items] under it (worst first) and how many more were left out. */
data class LowSection(val kind: LowKind, val emoji: String, val title: String, val stat: String, val items: List<LowItem>, val more: Int = 0)

/**
 * The sections that are low, from the last [LOW_WINDOW_DAYS] of [days] (oldest first): the vitamins and supplements taken on too few of their days, the skin care evenings not done, the recurring things
 * that are overdue now ([overdue]), the gym when none was recorded in the last week — judged only when [gymKnown] (the phone's data is recent, so a quiet week is really a quiet week) — and the bad habits logged
 * more than once. Empty when nothing is low.
 */
fun lowSections(days: List<DayVitality>, overdue: List<RecurringNeed>, gymKnown: Boolean): List<LowSection> {
    val recent = days.takeLast(LOW_WINDOW_DAYS).filter { it.hasRecord }
    val out = mutableListOf<LowSection>()

    // ---- vitamins and supplements, each by name ----
    val names = recent.flatMap { it.taken + it.missed }.distinct()
    val perName = names.map { name ->
        val taken = recent.count { name in it.taken }
        val missed = recent.count { name in it.missed }
        Triple(name, taken, taken + missed)
    }
    val lowDoses = perName.filter { (_, taken, counted) -> counted >= LOW_MIN_DAYS && taken * 100 < LOW_BELOW_PERCENT * counted }
        .sortedWith(compareBy({ (_, taken, counted) -> taken * 1000 / counted }, { it.first }))
    if (lowDoses.isNotEmpty()) {
        val takenAll = perName.sumOf { it.second }
        val countedAll = perName.sumOf { it.third }
        out += LowSection(
            LowKind.VITAMINS, "💊", "Vitamins & supplements", "${percent(takenAll, countedAll)}% of doses taken",
            lowDoses.take(LOW_MAX_ITEMS).map { (name, taken, counted) -> LowItem(name, "taken $taken of $counted days (${percent(taken, counted)}%)", supplementEffect(name)) },
            more = (lowDoses.size - LOW_MAX_ITEMS).coerceAtLeast(0),
        )
    }

    // ---- skin care ----
    val skinDone = recent.count { it.skin == DoseState.TAKEN }
    val skinCounted = recent.count { it.skin == DoseState.TAKEN || it.skin == DoseState.NOT_TAKEN }
    if (skinCounted >= LOW_MIN_DAYS && skinDone * 100 < LOW_BELOW_PERCENT * skinCounted) {
        out += LowSection(
            LowKind.SKIN, "🧴", "Skin care", "done $skinDone of $skinCounted evenings (${percent(skinDone, skinCounted)}%)",
            listOf(LowItem("Evening routine", "$skinDone of $skinCounted evenings done", SKIN_EFFECT)),
        )
    }

    // ---- upkeep that is overdue now ----
    val late = overdue.filter { it.overdue }.sortedBy { it.daysAway }
    if (late.isNotEmpty()) {
        out += LowSection(
            LowKind.UPKEEP, "🔁", "Upkeep", "${late.size} overdue",
            late.take(LOW_MAX_ITEMS).map { LowItem(it.title, it.label, upkeepEffect(it.title)) },
            more = (late.size - LOW_MAX_ITEMS).coerceAtLeast(0),
        )
    }

    // ---- the gym, when the phone's data is recent enough to say ----
    if (gymKnown && days.takeLast(LOW_GYM_DAYS).none { it.gym }) {
        out += LowSection(LowKind.GYM, "🏋", "Gym", "no gym in the last $LOW_GYM_DAYS days", listOf(LowItem("Training", "0 gym days in $LOW_GYM_DAYS", GYM_EFFECT)))
    }

    // ---- bad habits ----
    val habitDays = days.takeLast(LOW_WINDOW_DAYS).flatMap { it.badHabits }.groupingBy { it }.eachCount().filter { it.value >= LOW_HABIT_TIMES }
    if (habitDays.isNotEmpty()) {
        val worst = habitDays.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        out += LowSection(
            LowKind.HABITS, "💥", "Bad habits", "${worst.sumOf { it.value }} times in $LOW_WINDOW_DAYS days",
            worst.take(LOW_MAX_ITEMS).map { (name, n) -> LowItem(name, "$n times in $LOW_WINDOW_DAYS days", habitEffect(name)) },
            more = (worst.size - LOW_MAX_ITEMS).coerceAtLeast(0),
        )
    }
    return out
}

private fun percent(part: Int, whole: Int): Int = if (whole == 0) 0 else Math.round(100.0 * part / whole).toInt()

/** The line under the list: what it is, and what it is not. */
const val LOW_DISCLAIMER = "General information, not medical advice — a missed dose is not a diagnosis."

private const val SKIN_EFFECT = "Skipping the evening routine can leave skin duller, drier or more congested, and the exfoliating nights do less when they aren't kept up."
private const val GYM_EFFECT = "A week without training lets strength and fitness start to slip, and you lose a boost to mood, sleep and energy."

/** How missing a supplement can affect you, found by words in its name (whatever the capitals); a plain line for one that isn't known. */
fun supplementEffect(name: String): String {
    val n = name.lowercase(Locale.ROOT)
    return when {
        "zinc" in n -> "Helps your immune system, wound and skin healing, and taste and smell — low intake can mean more colds and slower healing."
        "k2" in n -> "Helps put calcium into your bones rather than your arteries — low intake over years may weaken bones and affect blood vessels."
        "creatine" in n || "morning shot" in n -> "Fuels muscle and brain energy — skipping it means less strength and endurance gain."
        "d3" in n || "vitamin d" in n -> "Supports bones, muscles, immunity and mood, especially through UK winters — low levels can mean tiredness, low mood and bone or muscle aches."
        "omega" in n -> "Supports heart, brain and joints and helps calm inflammation — low intake may affect concentration, mood and joint comfort."
        "magnesium" in n -> "Helps sleep, muscle relaxation and the stress response — low intake can mean cramps, twitches and restless sleep."
        "theanine" in n -> "Promotes calm focus and easier sleep — skipping it may mean more restlessness."
        "ashwagandha" in n -> "Taken to ease stress and help sleep — skipping it loses that calming effect."
        "beef organ" in n -> "A source of iron, B12, vitamin A and folate — low intake can mean tiredness and low iron."
        "wellman" in n -> "A multivitamin that covers many small vitamin and mineral gaps — missing it leaves those gaps open."
        "vitamin c" in n -> "Supports immunity, skin and healing — low intake over time can mean slower healing and sore, bleeding gums."
        "amino" in n -> "Helps muscle repair after training — skipping it may slow recovery."
        "clove" in n -> "A mild antioxidant that is also kind to the mouth — little harm in missing it."
        "garlic" in n -> "A kitchen staple with a small, modest effect on blood pressure and cholesterol — little harm in missing it."
        "cayenne" in n -> "A spice taken for warmth and digestion — little harm in missing it."
        else -> "Missing it means losing what it is for — the ! beside it on the Supplements card says what that is."
    }
}

/** How leaving a recurring thing overdue can affect you, found by words in its title. */
fun upkeepEffect(title: String): String {
    val t = title.lowercase(Locale.ROOT)
    return when {
        "water change" in t -> "Waste builds up in the water, which stresses whatever lives in it and encourages algae."
        Regex("""\bbed\b""").containsMatchIn(t) || "sheet" in t || "duvet" in t -> "Sweat, skin cells and dust mites build up in bedding — it can aggravate allergies and skin and disturb sleep."
        "haircut" in t || "hair cut" in t -> "Mostly looks — split ends and an unkempt cut; low impact on health."
        else -> "Things left overdue pile up and take longer to catch up on."
    }
}

/** How a bad habit can affect you, found by words in its name. */
fun habitEffect(name: String): String {
    val n = name.lowercase(Locale.ROOT)
    return when {
        "smok" in n || "vape" in n || "cigarette" in n || "nicotine" in n -> "Harms the lungs, heart and circulation, and ages skin faster."
        "alcohol" in n || "drink" in n || "beer" in n || "wine" in n || "pub" in n -> "Poorer sleep, mood and hydration, and strain on the liver."
        listOf("takeaway", "pizza", "junk", "fast food", "burger", "chips", "sugar", "sweet", "chocolate", "crisps").any { it in n } ->
            "Extra salt, sugar and fat — energy crashes, weight gain and, over years, heart and blood-sugar health."
        else -> "Each one costs $BAD_HABIT_DAMAGE points a day, and repeating it makes it harder to break."
    }
}
