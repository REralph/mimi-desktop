package com.example.a2desktop.logic

import kotlin.math.ceil

// What Mimi knows about the vitamins and minerals a person can add with the + button on the Supplements card: the published daily limit for
// each, the most worth taking at once, when in the day it goes best, and which ones shouldn't share a meal. Plain data and plain functions,
// unit-tested. This is separate from the built-in routine in Supplements.kt (which is shared with the phone app): the built-in ten are left
// exactly as they are, and what is added here is kept on this PC only.
//
// Where the limits come from (the NHS "vitamins and minerals" pages, read 2026-11-16; the pages themselves were last reviewed in August 2020,
// so check the NHS site for anything new). Each says "unlikely to cause harm" for that much a day from supplements:
//  - vitamin C 1,000 mg (less than); vitamin E 540 mg (800 IU); vitamin B12 2 mg; folic acid 1 mg (more can hide a B12 deficiency);
//    biotin 0.9 mg; thiamin (B1) 100 mg; riboflavin (B2) 40 mg; pantothenic acid 200 mg; calcium 1,500 mg; iron 17 mg; iodine 0.5 mg;
//    selenium 350 µg; manganese 4 mg (0.5 mg for older people); chromium 10 mg from food and supplements; beta-carotene 7 mg (and none at
//    all for smokers or people exposed to asbestos).
//  - The limits for vitamin D, K, A, B6, zinc, copper, magnesium, omega-3 and creatine are the ones in [Nutrient] (Supplements.kt).
//  - "Most at once" (vitamin C 500 mg, calcium 500 mg) is common dietetic advice, not a published limit: past about that much in one go
//    little extra is absorbed, and it is more likely to upset the stomach, so the daily amount is split over the day. (Not medical advice.)
//  - Meals to keep apart: iron with calcium or zinc, and calcium with zinc — each can lower how much of the other is absorbed when taken
//    together. The usual advice, not a hard rule. (Zinc and copper are not on the list: high zinc lowers the copper absorbed over weeks,
//    which is what the zinc limit is for, not something a few hours' gap changes.)
// General information, not medical advice.

/** Whether a supplement goes best with food. */
enum class FoodAdvice(val text: String) {
    WITH_MEAL("With a meal"),
    WITH_FAT("With a meal that has some fat in it"),
    ANY("With or without food"),
}

/** Something a supplement can contain that Mimi knows the limit and the best timing for. */
enum class Ingredient(
    val label: String,
    /** The unit its limit is in; amounts are kept in this unit. */
    val baseUnit: String,
    /** The units an amount can be typed in. */
    val units: List<String>,
    /** The built-in nutrient it adds into (so it is counted together with the built-in tablets), or null for one with its own check. */
    val nutrient: Nutrient?,
    private val ownLimit: Double?,
    private val ownRule: String,
    /** The most worth taking in one go; a bigger daily amount is split over the day. Null = no such advice. */
    val perDoseMax: Double?,
    val slot: Slot,
    val food: FoodAdvice,
    /** Lower-case words that tell the name someone typed is this one. */
    val keywords: List<String>,
) {
    VITAMIN_C("Vitamin C", "mg", listOf("mg", "g"), null, 1000.0, "NHS: less than 1,000 mg a day of supplements is unlikely to cause harm (more can cause stomach pain, diarrhoea and wind)", 500.0, Slot.MORNING, FoodAdvice.ANY, listOf("vitamin c", "ascorbic", "ester-c", "ester c")),
    VITAMIN_E("Vitamin E", "mg", listOf("mg"), null, 540.0, "NHS: 540 mg (800 IU) or less a day of supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.WITH_FAT, listOf("vitamin e", "tocopherol")),
    THIAMIN("Thiamin (vitamin B1)", "mg", listOf("mg"), null, 100.0, "NHS: 100 mg or less a day of supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("thiamin", "thiamine", "vitamin b1", "b1")),
    RIBOFLAVIN("Riboflavin (vitamin B2)", "mg", listOf("mg"), null, 40.0, "NHS: 40 mg or less a day of supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("riboflavin", "vitamin b2", "b2")),
    PANTOTHENIC_ACID("Pantothenic acid (vitamin B5)", "mg", listOf("mg"), null, 200.0, "NHS: 200 mg or less a day in supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("pantothenic", "vitamin b5", "b5")),
    VITAMIN_B12("Vitamin B12", "µg", listOf("µg", "mcg", "mg"), null, 2000.0, "NHS: 2 mg (2,000 µg) or less a day in supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("b12", "cobalamin", "methylcobalamin", "cyanocobalamin")),
    FOLIC_ACID("Folic acid (folate)", "µg", listOf("µg", "mcg", "mg"), null, 1000.0, "NHS: 1 mg (1,000 µg) or less a day of folic acid is unlikely to cause harm; more can hide the signs of a B12 deficiency", null, Slot.MORNING, FoodAdvice.ANY, listOf("folic", "folate")),
    BIOTIN("Biotin", "µg", listOf("µg", "mcg", "mg"), null, 900.0, "NHS: 0.9 mg (900 µg) or less a day in supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("biotin", "vitamin b7", "b7")),
    IRON("Iron", "mg", listOf("mg"), null, 17.0, "NHS: 17 mg or less a day of supplements is unlikely to cause harm (unless a GP says to take more)", null, Slot.MORNING, FoodAdvice.ANY, listOf("iron", "ferrous", "ferric")),
    CALCIUM("Calcium", "mg", listOf("mg", "g"), null, 1500.0, "NHS: 1,500 mg or less a day is unlikely to cause harm (more can cause stomach pain and diarrhoea)", 500.0, Slot.EVENING, FoodAdvice.WITH_MEAL, listOf("calcium")),
    IODINE("Iodine", "µg", listOf("µg", "mcg", "mg"), null, 500.0, "NHS: 0.5 mg (500 µg) or less a day of supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("iodine", "kelp")),
    SELENIUM("Selenium", "µg", listOf("µg", "mcg", "mg"), null, 350.0, "NHS: 350 µg or less a day of supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("selenium")),
    MANGANESE("Manganese", "mg", listOf("mg"), null, 4.0, "NHS: 4 mg or less a day of supplements is unlikely to cause harm for most people (0.5 mg for older people)", null, Slot.MORNING, FoodAdvice.ANY, listOf("manganese")),
    CHROMIUM("Chromium", "µg", listOf("µg", "mcg", "mg"), null, 10000.0, "NHS: 10 mg or less a day from food and supplements is unlikely to cause harm", null, Slot.MORNING, FoodAdvice.ANY, listOf("chromium")),
    BETA_CAROTENE("Beta-carotene", "mg", listOf("mg"), null, 7.0, "NHS: no more than 7 mg a day of supplements unless a doctor advises it; none at all for smokers or people exposed to asbestos", null, Slot.MORNING, FoodAdvice.WITH_FAT, listOf("beta-carotene", "beta carotene", "betacarotene")),

    VITAMIN_D("Vitamin D", "µg", listOf("µg", "IU", "mcg"), Nutrient.VITAMIN_D, null, "", null, Slot.MORNING, FoodAdvice.WITH_FAT, listOf("vitamin d", "cholecalciferol", "d3")),
    VITAMIN_K("Vitamin K", "µg", listOf("µg", "mcg", "mg"), Nutrient.VITAMIN_K, null, "", null, Slot.MORNING, FoodAdvice.WITH_FAT, listOf("vitamin k", "k2", "k1", "menaquinone", "mk-7", "mk7")),
    VITAMIN_A("Vitamin A", "µg", listOf("µg", "mcg", "mg"), Nutrient.VITAMIN_A, null, "", null, Slot.MORNING, FoodAdvice.WITH_FAT, listOf("vitamin a", "retinol")),
    VITAMIN_B6("Vitamin B6", "mg", listOf("mg"), Nutrient.VITAMIN_B6, null, "", null, Slot.MORNING, FoodAdvice.ANY, listOf("b6", "pyridox*")),
    MAGNESIUM("Magnesium", "mg", listOf("mg", "g"), Nutrient.MAGNESIUM, null, "", null, Slot.EVENING, FoodAdvice.WITH_MEAL, listOf("magnesium")),
    ZINC("Zinc", "mg", listOf("mg"), Nutrient.ZINC, null, "", null, Slot.MIDDAY, FoodAdvice.WITH_MEAL, listOf("zinc")),
    COPPER("Copper", "mg", listOf("mg"), Nutrient.COPPER, null, "", null, Slot.EVENING, FoodAdvice.ANY, listOf("copper")),
    OMEGA_3("Omega-3 (EPA + DHA)", "g", listOf("g", "mg"), Nutrient.OMEGA_3, null, "", null, Slot.EVENING, FoodAdvice.WITH_FAT, listOf("omega", "fish oil", "epa", "dha", "krill")),
    CREATINE("Creatine", "g", listOf("g", "mg"), Nutrient.CREATINE, null, "", null, Slot.MORNING, FoodAdvice.ANY, listOf("creatine")),

    // No limit to check against: the UK Food Standards Agency says no safe level of ashwagandha in food supplements has been established (it advises
    // people who are pregnant or have a liver condition to avoid it; read 2026-11-16). Trials used 300-600 mg a day of root extract. Kept in the evening:
    // it can make people drowsy and adds to the calming supplements already there.
    ASHWAGANDHA(
        "Ashwagandha (root extract)", "mg", listOf("mg", "g"), null, null,
        "No NHS or UK limit: the UK Food Standards Agency says no safe level has been established; trials used 300–600 mg a day of root extract",
        null, Slot.EVENING, FoodAdvice.WITH_MEAL, listOf("ashwagandha", "withania", "ksm-66", "ksm66", "ksm 66"),
    ),
    ;

    /** The most a day (in [baseUnit]) the published guidance calls unlikely to cause harm, or null when there is none to measure against. */
    val limit: Double? get() = nutrient?.limit ?: ownLimit

    /** The usual top dose where there is a usual dose rather than a limit (creatine), else null. */
    val usualMax: Double? get() = nutrient?.usualMax

    /** The published wording the limit comes from. */
    val rule: String get() = nutrient?.rule ?: ownRule

    /** What the check for this ingredient is called. */
    val checkLabel: String get() = nutrient?.label ?: label

    /** Turns [amount] typed in [unit] into this ingredient's [baseUnit], or null if that unit makes no sense for it. */
    fun toBase(amount: Double, unit: String): Double? {
        val from = massMicrograms(unit, this)
        val to = massMicrograms(baseUnit, this)
        return if (from == null || to == null) null else amount * from / to
    }
}

/** How many micrograms one [unit] is (an IU only means something for vitamin D: 40 IU = 1 µg), or null for a unit that isn't a mass. */
private fun massMicrograms(unit: String, ingredient: Ingredient): Double? = when (unit.lowercase()) {
    "µg", "mcg", "ug" -> 1.0
    "mg" -> 1_000.0
    "g" -> 1_000_000.0
    "iu" -> if (ingredient == Ingredient.VITAMIN_D) 0.025 else null
    else -> null
}

/** The ingredient a typed name is about ("500mg vitamin c", "Iron bisglycinate", "Methylcobalamin"), or null if it isn't one Mimi knows. */
fun matchIngredient(name: String): Ingredient? {
    val text = name.trim().lowercase()
    if (text.isEmpty()) return null
    // The most specific (longest) keyword that appears wins when a name has two ("vitamin d with k2" is taken for the first-listed of equals).
    return Ingredient.entries
        .mapNotNull { ingredient ->
            val hit = ingredient.keywords.filter { keywordIn(it, text) }.maxByOrNull { it.length }
            hit?.let { ingredient to it.length }
        }
        .maxByOrNull { it.second }?.first
}

/**
 * Whether [keyword] is in [text] as a whole word or phrase, not as part of another word ("b1" is not in "b12"; "iron" is not in "environment").
 * A keyword ending in `*` is a stem that may carry on into a longer word ("pyridox*" is "pyridoxine" and "pyridoxal").
 */
private fun keywordIn(keyword: String, text: String): Boolean {
    val stem = keyword.endsWith("*")
    val word = keyword.removeSuffix("*")
    var from = 0
    while (true) {
        val at = text.indexOf(word, from)
        if (at < 0) return false
        val before = at == 0 || !text[at - 1].isLetterOrDigit()
        val end = at + word.length
        val after = stem || end == text.length || !text[end].isLetterOrDigit()
        if (before && after) return true
        from = at + 1
    }
}

/** Pairs that are better not taken at the same meal (each can lower how much of the other is absorbed). */
private val MEAL_CLASHES: Set<Set<Ingredient>> = setOf(
    setOf(Ingredient.IRON, Ingredient.CALCIUM),
    setOf(Ingredient.IRON, Ingredient.ZINC),
    setOf(Ingredient.CALCIUM, Ingredient.ZINC),
)

/** Whether [a] and [b] are better apart. */
fun clashAtMeal(a: Ingredient, b: Ingredient): Boolean = setOf(a, b) in MEAL_CLASHES

/**
 * What the ten built-in supplements give, by the time of day (Supplements.kt) — the part of the routine the planner keeps its new
 * entries clear of. Zinc is counted every day, since it is on three days a week and the planner should keep clear on those.
 */
val BUILT_IN_ROUTINE: Map<Slot, Set<Ingredient>> = mapOf(
    Slot.MORNING to setOf(Ingredient.VITAMIN_D, Ingredient.VITAMIN_K, Ingredient.CREATINE, Ingredient.VITAMIN_A, Ingredient.COPPER),
    Slot.MIDDAY to setOf(Ingredient.ZINC),
    Slot.EVENING to setOf(Ingredient.MAGNESIUM, Ingredient.VITAMIN_B6, Ingredient.OMEGA_3),
)

/** The most doses a day an entry is split into. */
const val MAX_DOSES_PER_DAY = 3

/** How many doses a [daily] amount of [ingredient] is best taken in: one, or more if it is over the most worth taking at once (never more than [MAX_DOSES_PER_DAY]). */
fun suggestedDoses(ingredient: Ingredient?, daily: Double): Int {
    val most = ingredient?.perDoseMax ?: return 1
    if (daily <= most + 1e-9) return 1
    return ceil(daily / most - 1e-9).toInt().coerceIn(1, MAX_DOSES_PER_DAY)
}

/** The times of day for [doses] doses: one at [first], two at morning and evening, three at morning, midday and evening. */
private fun spread(doses: Int, first: Slot): List<Slot> = when (doses.coerceIn(1, MAX_DOSES_PER_DAY)) {
    1 -> listOf(first)
    2 -> listOf(Slot.MORNING, Slot.EVENING)
    else -> listOf(Slot.MORNING, Slot.MIDDAY, Slot.EVENING)
}

/** Where an entry goes in the day, and anything worth saying about it. */
data class SlotPlan(val slots: List<Slot>, val notes: List<String>)

private val DAY_SLOTS = listOf(Slot.MORNING, Slot.MIDDAY, Slot.EVENING)

/**
 * The times of day for something made of [contents] taken [doses] times a day, given what is already [taken] at each time. One dose goes at
 * [wanted] if the user chose a time, else at the time suited to its main ingredient — moved to the nearest other time if that meal already has
 * something it clashes with (see [clashAtMeal]) and the time wasn't chosen. Two or three doses are spread over the day (morning and evening;
 * morning, midday and evening). A dose that can't avoid a clash stays where it is, with a note.
 */
fun planSlots(contents: List<Ingredient>, doses: Int, wanted: Slot?, taken: Map<Slot, Set<Ingredient>>): SlotPlan {
    val notes = mutableListOf<String>()
    val first = wanted ?: contents.firstOrNull()?.slot ?: Slot.MORNING
    val spreadOut = spread(doses, first)
    fun clashesAt(slot: Slot): List<Pair<Ingredient, Ingredient>> =
        contents.flatMap { mine -> taken[slot].orEmpty().filter { clashAtMeal(mine, it) }.map { mine to it } }
    val slots = spreadOut.map { slot ->
        val clash = clashesAt(slot)
        if (clash.isEmpty()) return@map slot
        val (mine, theirs) = clash.first()
        val free = if (wanted == null && spreadOut.size == 1) DAY_SLOTS.sortedBy { Math.abs(it.ordinal - slot.ordinal) }.firstOrNull { clashesAt(it).isEmpty() } else null
        if (free != null) {
            notes += "Moved to ${free.label.substringBefore(',').lowercase()} so ${mine.label.lowercase()} isn't taken with your ${theirs.label.lowercase()} — each can lower how much of the other you absorb."
            free
        } else {
            notes += "${mine.label} and ${theirs.label.lowercase()} are taken at the same meal; keeping them apart helps each be absorbed."
            slot
        }
    }
    return SlotPlan(slots, notes)
}
