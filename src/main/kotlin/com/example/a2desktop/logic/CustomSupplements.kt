package com.example.a2desktop.logic

import java.time.LocalDate
import java.util.Locale

// Supplements the user adds with the + button on the Supplements card, on top of the built-in ten (Supplements.kt, shared with the phone).
// They live on this PC only. Each one is taken every day from the day it was added, split into one to three doses a day at times of day Mimi
// works out; each dose has its own tick. What is in them counts in the safety check together with the built-in tablets. Plain data and plain
// functions, unit-tested. General information, not medical advice.

/**
 * One thing inside an added supplement and how much of it is taken a DAY, in the ingredient's own unit ([Ingredient.baseUnit]). [ingredient] is
 * null for something Mimi has no limit for: then [amountText] is what the user typed, shown as it is and never counted.
 */
data class CustomContent(val ingredient: Ingredient?, val label: String, val daily: Double, val amountText: String = "")

/** An added supplement: what is in it, the time of day of each dose, and the day it was added (it is taken every day from then on). */
data class CustomSupplement(
    val id: String,
    /** What the card calls it. */
    val name: String,
    val contents: List<CustomContent>,
    /** The time of day of each dose, so one to three of them. */
    val slots: List<Slot>,
    val addedOn: LocalDate,
    /** The ready-made product it came from ([SupplementProduct.name]), or null. */
    val product: String? = null,
) {
    val doses: Int get() = slots.size

    /** Whether it is on the plan for [date]: every day from the day it was added. */
    fun scheduledOn(date: LocalDate): Boolean = !date.isBefore(addedOn)

    /** What each dose gives, as text: "500 mg", or the ingredient's amounts for a product. Null for a product. */
    fun perDoseText(): String? {
        val one = contents.singleOrNull() ?: return null
        val ingredient = one.ingredient ?: return one.amountText.ifBlank { null }
        return amountText(one.daily / doses, ingredient.baseUnit)
    }
}

/** One dose of an added supplement — the thing that gets a tick. */
data class CustomDose(val supplement: CustomSupplement, val index: Int) {
    /** What its tick is kept under. */
    val key: String get() = "${supplement.id}#$index"
    val slot: Slot get() = supplement.slots[index]

    /** "Vitamin C", or "Vitamin C 1/2" when the supplement has more than one dose a day. */
    val rowText: String get() = if (supplement.doses == 1) cardName(supplement.name) else "${cardName(supplement.name)} ${index + 1}/${supplement.doses}"
}

/** The doses of every supplement in [items] that are on the plan for [date], in the order added. */
fun customDosesOn(items: List<CustomSupplement>, date: LocalDate): List<CustomDose> =
    items.filter { it.scheduledOn(date) }.flatMap { s -> s.slots.indices.map { CustomDose(s, it) } }

/** A ready-made product the + button offers, with what its pack says is in it (per day, in each ingredient's own unit). */
enum class SupplementProduct(
    val label: String,
    val short: String,
    val contents: List<Pair<Ingredient, Double>>,
    /** What the "!" popup's "Your dose" says about how it is taken and what is counted. */
    val directions: String,
    /** The time of day it always goes at, for one that isn't about a nutrient (the clove ones); null = Mimi works it out around the other tablets. */
    val slot: Slot? = null,
) {
    /**
     * Vitabiotics Wellman Original, 1 tablet a day with the main meal. The amounts are from one retailer's listing of the pack's table
     * (Ocado, read 2026-11-16 — the maker's own page could not be read), so the user's pack should be checked. Niacin (20 mg NE: the pack
     * doesn't say which form, and the NHS limit differs by form) and the extras without a limit (Siberian ginseng 20 mg, CoQ10 2 mg, L-carnitine
     * 30 mg, citrus bioflavonoids, L-arginine, L-methionine, silicon, PABA) are not counted.
     */
    WELLMAN_ORIGINAL(
        "Vitabiotics Wellman Original", "Wellman Original",
        listOf(
            Ingredient.VITAMIN_A to 750.0, Ingredient.VITAMIN_D to 10.0, Ingredient.VITAMIN_E to 20.0, Ingredient.VITAMIN_C to 60.0,
            Ingredient.THIAMIN to 12.0, Ingredient.RIBOFLAVIN to 5.0, Ingredient.VITAMIN_B6 to 9.0, Ingredient.FOLIC_ACID to 400.0,
            Ingredient.VITAMIN_B12 to 9.0, Ingredient.BIOTIN to 50.0, Ingredient.PANTOTHENIC_ACID to 10.0, Ingredient.MAGNESIUM to 60.0,
            Ingredient.IRON to 6.0, Ingredient.ZINC to 15.0, Ingredient.COPPER to 1.0, Ingredient.MANGANESE to 3.0, Ingredient.SELENIUM to 150.0,
            Ingredient.CHROMIUM to 50.0, Ingredient.IODINE to 150.0, Ingredient.BETA_CAROTENE to 2.0,
        ),
        "One tablet a day with your main meal. Its nutrients are counted in the safety check.",
    ),

    /**
     * Ashwagandha KSM-66 "9000 mg (15:1)", 5% withanolides, one vegan capsule a day. A 15:1 extract is 15 g of root for each gram of extract, so 9,000 mg
     * of root is about 600 mg of extract (9,000 ÷ 15) with about 30 mg of withanolides (5%) — the dose most KSM-66 trials used. That is worked out from
     * the pack's own wording, not read off a label table: the user's pack should be checked. No limit exists to check it against.
     */
    ASHWAGANDHA_KSM66(
        "Ashwagandha KSM-66® 9,000 mg (15:1) root extract, 5% withanolides, 1 capsule daily", "Ashwagandha KSM-66",
        listOf(Ingredient.ASHWAGANDHA to 600.0),
        "One capsule a day. The pack says 9,000 mg (15:1), which works out at about 600 mg of extract with about 30 mg of withanolides (5%) — check your pack. " +
            "Nothing from it is counted in the safety check, because no limit has been set for it.",
    ),

    /**
     * Whole cloves left in a glass of cold water overnight and drunk in the morning (the user's own home routine, 2026-11-24). It has no ingredient Mimi
     * knows, so nothing is counted in the safety check; its time of day is fixed ([slot]) rather than worked out. The user said they can take up to three
     * cloves a day in all, shared with [CLOVE_CHEWED] — Mimi doesn't set a number for either.
     */
    CLOVE_WATER(
        "Clove water — whole cloves left in cold water overnight, drunk in the morning", "Clove water",
        emptyList(),
        "Cold water with whole cloves, left overnight and drunk in the morning. Up to three cloves a day in all (the figure you gave Mimi), shared with the chewed clove " +
            "in the evening. Nothing is counted in the safety check — Mimi has no limit for cloves.",
        Slot.MORNING,
    ),

    /** A whole clove chewed in the evening — the other half of the user's "up to three cloves a day" (see [CLOVE_WATER]). */
    CLOVE_CHEWED(
        "Clove — a whole clove chewed in the evening", "Clove",
        emptyList(),
        "A whole clove chewed slowly in the evening, part of the same up to three cloves a day (the figure you gave Mimi) as the clove water. " +
            "Nothing is counted in the safety check — Mimi has no limit for cloves.",
        Slot.EVENING,
    ),

    /**
     * Chopped raw garlic, its OWN evening row (2026-11-26). It was first written into the creatine's "taken with" line (2026-11-24); the user then said it belongs on its
     * own in the evening, not inside the morning shot. No ingredient Mimi knows, so nothing is counted in the safety check, and no amount is set.
     */
    CHOPPED_GARLIC(
        "Garlic — raw garlic, chopped and left to stand, taken in the evening", "Garlic",
        emptyList(),
        "Raw garlic, chopped and left to stand for about ten minutes, taken in the evening. Mimi sets no amount for it: take what you normally do. " +
            "Nothing is counted in the safety check — Mimi has no limit for garlic.",
        Slot.EVENING,
    ),

    /** Cayenne powder, its OWN evening row (2026-11-26) — see [CHOPPED_GARLIC]: it used to be part of the creatine's shot line. */
    CAYENNE_POWDER(
        "Cayenne powder — a pinch of cayenne pepper, taken in the evening", "Cayenne powder",
        emptyList(),
        "A pinch of cayenne powder in the evening. Mimi sets no amount for it: start with a pinch and go by how it sits. " +
            "Nothing is counted in the safety check — Mimi has no limit for cayenne.",
        Slot.EVENING,
    ),
    ;

    fun toContents(): List<CustomContent> = contents.map { (ingredient, daily) -> CustomContent(ingredient, ingredient.label, daily) }

    companion object {
        fun fromName(name: String?): SupplementProduct? = entries.firstOrNull { it.name == name }
    }
}

private fun trimmed(value: Double): String = when {
    value == Math.rint(value) -> value.toLong().toString()
    value < 10 -> String.format(Locale.ROOT, "%.2f", value).trimEnd('0').trimEnd('.')
    else -> String.format(Locale.ROOT, "%.1f", value).trimEnd('0').trimEnd('.')
}

/** "500 mg", "0.5 mg", "2.5 g" — [value] in [unit], without trailing zeros. */
fun amountText(value: Double, unit: String): String = "${trimmed(value)} $unit"

/** One total for a day against its limit, ready to show: either a built-in nutrient with the added supplements counted in, or an ingredient with its own check. */
data class CheckLine(
    val label: String,
    val unit: String,
    val amount: Double,
    val limit: Double?,
    val usualMax: Double?,
    val verdict: Verdict,
    val rule: String,
) {
    /** How much of the limit (or the usual dose) it is, 0..1+ — for a bar. */
    val fraction: Double get() = amount / (limit ?: usualMax ?: amount.coerceAtLeast(1.0))

    val amountText: String get() = amountText(amount, unit)
}

/** Roughly how close to a limit counts as "close" (the same as the built-in check). */
private const val CLOSE_FRACTION = 0.8

private fun verdictForLimit(limit: Double?, amount: Double): Verdict = when {
    limit == null -> Verdict.WITHIN
    amount > limit + 1e-9 -> Verdict.OVER
    amount >= limit * CLOSE_FRACTION - 1e-9 -> Verdict.CLOSE
    else -> Verdict.WITHIN
}

/**
 * The day's totals against their limits: what the built-in tablets give ([lines], as [checkDay] counts them) plus everything in the added
 * supplements on the plan for [date], added up by nutrient — so zinc from the Zinc tablet and from Wellman are one zinc total. The built-in
 * nutrients come first, then the ones only the added supplements have.
 */
fun combinedChecks(lines: List<DoseLine>, customs: List<CustomSupplement>, date: LocalDate): List<CheckLine> {
    val totals = Nutrient.entries.associateWith { nutrient -> lines.filter { it.taken }.sumOf { it.nutrients[nutrient] ?: 0.0 } }.toMutableMap()
    val own = LinkedHashMap<Ingredient, Double>()
    customs.filter { it.scheduledOn(date) }.forEach { supplement ->
        supplement.contents.forEach { content ->
            val ingredient = content.ingredient ?: return@forEach
            val nutrient = ingredient.nutrient
            if (nutrient != null) totals[nutrient] = (totals[nutrient] ?: 0.0) + content.daily
            else own[ingredient] = (own[ingredient] ?: 0.0) + content.daily
        }
    }
    val builtIn = Nutrient.entries.mapNotNull { nutrient ->
        val total = totals[nutrient] ?: 0.0
        if (total <= 0.0) null else CheckLine(nutrient.label, nutrient.unit, total, nutrient.limit, nutrient.usualMax, verdictFor(nutrient, total), nutrient.rule)
    }
    // Something with no limit (ashwagandha) has nothing to be checked against: no row, rather than a full green bar that says "well within".
    val extra = own.filterKeys { it.limit != null }.map { (ingredient, total) ->
        CheckLine(ingredient.label, ingredient.baseUnit, total, ingredient.limit, null, verdictForLimit(ingredient.limit, total), ingredient.rule)
    }
    return builtIn + extra
}

/** How a line of the preview is meant: a plain fact, something to be careful about, or something over a limit. */
enum class NoteLevel { INFO, CAUTION, OVER }

data class PreviewNote(val level: NoteLevel, val text: String)

/** What Mimi works out for something about to be added: how it is split over the day, when each dose goes, and how the day's total sits against its limit. */
data class SupplementPreview(
    val ingredient: Ingredient?,
    /** The daily amount in the ingredient's own unit (0 for a product or something Mimi doesn't know). */
    val daily: Double,
    val doses: Int,
    val plan: SlotPlan,
    val food: FoodAdvice,
    val notes: List<PreviewNote>,
    /** The day's total for this ingredient with everything else counted, or for a product the lines that are close to or over a limit. */
    val checks: List<CheckLine>,
)

/**
 * The calculation behind the + button. [ingredient] is what is being added (null for something Mimi doesn't know, or a [product]); [daily] the
 * amount a day in its own unit; [wantedDoses] how many doses a day the user chose (null = work it out: one, or more if the amount is over the most
 * worth taking at once); [wantedSlot] the time of day the user chose for a single dose (null = work it out). [others] are the supplements already
 * added and [todayLines] the built-in tablets for [date] (see [dosesOn]), which the total is checked against and the times are planned around.
 */
fun previewSupplement(
    ingredient: Ingredient?,
    product: SupplementProduct?,
    daily: Double,
    wantedDoses: Int?,
    wantedSlot: Slot?,
    others: List<CustomSupplement>,
    todayLines: List<DoseLine>,
    date: LocalDate,
): SupplementPreview {
    val ingredients = product?.contents?.map { it.first } ?: listOfNotNull(ingredient)
    val doses = if (product != null) 1 else (wantedDoses ?: suggestedDoses(ingredient, daily)).coerceIn(1, MAX_DOSES_PER_DAY)
    val taken = LinkedHashMap<Slot, Set<Ingredient>>().also { map ->
        BUILT_IN_ROUTINE.forEach { (slot, set) -> map[slot] = set }
        others.forEach { other -> other.slots.forEach { slot -> map[slot] = map[slot].orEmpty() + other.contents.mapNotNull { it.ingredient } } }
    }
    val plan = planSlots(ingredients, doses, wantedSlot, taken)
    val notes = mutableListOf<PreviewNote>()
    val most = ingredient?.perDoseMax
    if (most != null && daily > 0) {
        val perDose = daily / doses
        if (wantedDoses == null && doses > 1) {
            notes += PreviewNote(NoteLevel.INFO, "${amountText(daily, ingredient.baseUnit)} is more than the ${amountText(most, ingredient.baseUnit)} worth taking at once, so it is split into $doses doses of ${amountText(perDose, ingredient.baseUnit)}.")
        } else if (perDose > most + 1e-9) {
            notes += PreviewNote(NoteLevel.CAUTION, "${amountText(perDose, ingredient.baseUnit)} in one go is more than the ${amountText(most, ingredient.baseUnit)} worth taking at once — little extra is absorbed and it can upset the stomach. Splitting it helps.")
        }
    }
    plan.notes.forEach { notes += PreviewNote(NoteLevel.CAUTION, it) }
    // Something that has no limit can't be checked: say so (with why), rather than show nothing.
    ingredients.filter { it.limit == null && it.usualMax == null }.forEach { notes += PreviewNote(NoteLevel.CAUTION, "${it.label}: ${it.rule}.") }

    // The day's totals with this one counted in, next to what is already planned.
    val trial = CustomSupplement(
        id = "preview", name = "preview", slots = plan.slots, addedOn = date,
        contents = product?.toContents() ?: listOfNotNull(ingredient?.takeIf { daily > 0 }?.let { CustomContent(it, it.label, daily) }),
    )
    val after = combinedChecks(todayLines, others + trial, date)
    val mine = ingredients.map { it.checkLabel }.toSet()
    // A single ingredient always shows its total; a product (twenty of them) only the totals that are close to or over a limit.
    val checks = after.filter { line -> line.label in mine && (product == null || line.verdict.severity > 0) }
    return SupplementPreview(ingredient, if (product != null) 0.0 else daily, doses, plan, ingredient?.food ?: FoodAdvice.WITH_MEAL, notes, checks)
}
