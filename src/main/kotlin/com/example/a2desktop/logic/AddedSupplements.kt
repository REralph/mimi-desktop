package com.example.a2desktop.logic

import com.example.a2desktop.link.LinkAddedContent
import com.example.a2desktop.link.LinkAddedSupplement
import java.time.LocalDate

// The supplements the user adds with the + button (2026-12-01: on the phone as well as the desktop, one list on both — "any supplement added must sync to the phone and vice versa"). Each is taken every day from the day it was
// added, in one to three doses a day at a time of day each, and every dose has its own tick. They live in the care record ([VitaminState.added]), which the phone keeps and the desktop shows, so they travel with everything else
// in it. The desktop's own richer picture of one (what is in it, in ingredients it knows limits for) is carried along in [AddedSupplement.contents] for the desktop's safety check; the phone only needs the name and the times.
// This file is a COPY on the desktop (only the package names differ). Plain data and plain functions, unit-tested.

/** The most doses a day an added supplement can have. */
const val ADDED_MAX_DOSES = 3

/** One thing inside an added supplement: the ingredient the desktop knows it as (by name; null for something with no limit), what it is called, how much is taken a DAY in the ingredient's own unit, and the user's own words for an amount that isn't counted. */
data class AddedContent(val ingredient: String? = null, val label: String, val daily: Double, val amountText: String = "")

/** A supplement the user added: its [id] (the desktop hands out "c1", "c2"…, the phone "p…" — never the same twice), what the card calls it, the time of day ([Slot] names) of each of its one to three doses, the day it was added, the ready-made product it came from, and what is in it. */
data class AddedSupplement(
    val id: String,
    val name: String,
    val slots: List<String>,
    val addedOn: LocalDate,
    val product: String? = null,
    val contents: List<AddedContent> = emptyList(),
) {
    /** How many doses a day. */
    val doses: Int get() = slots.size

    /** Whether it is on the plan for [date]: every day from the day it was added. */
    fun scheduledOn(date: LocalDate): Boolean = !date.isBefore(addedOn)

    /** The time of day of dose [index] (the morning if the name isn't one this version knows). */
    fun slotOf(index: Int): Slot = Slot.entries.firstOrNull { it.name == slots.getOrNull(index) } ?: Slot.MORNING

    /** What dose [index]'s tick is kept under. */
    fun doseKey(index: Int): String = "$id#$index"
}

/** One dose of an added supplement — the thing that gets a tick. */
data class AddedDose(val supplement: AddedSupplement, val index: Int) {
    /** What its tick is kept under. */
    val key: String get() = supplement.doseKey(index)
    val slot: Slot get() = supplement.slotOf(index)

    /** "Vitamin C", or "Vitamin C 1/2" when the supplement has more than one dose a day. */
    val rowText: String get() = if (supplement.doses == 1) cardName(supplement.name) else "${cardName(supplement.name)} ${index + 1}/${supplement.doses}"
}

/** The longest a name is on the Supplements card; a longer one is cut short there. */
const val CARD_NAME_MAX = 32

/**
 * A name short enough for a row of the card: a product title pasted from a shop ("Ashwagandha KSM 66® 9000 mg (15:1), Organic Root Extract with 5%
 * Withanolides, High Strength, Only 1 Capsule Daily, Vegan, No Additives") keeps what comes before its first comma, and is cut at [CARD_NAME_MAX]
 * characters with an ellipsis if that is still long.
 */
fun cardName(name: String): String {
    val first = name.substringBefore(',').trim().ifEmpty { name.trim() }
    if (first.length <= CARD_NAME_MAX) return first
    // Cut at the last space (not in the middle of a word or a bracket) unless that would leave very little.
    val cut = first.take(CARD_NAME_MAX - 1)
    val atSpace = cut.lastIndexOf(' ').takeIf { it >= CARD_NAME_MAX / 2 }
    return (if (atSpace != null) cut.substring(0, atSpace) else cut).trimEnd() + "…"
}

/** The doses of every supplement in [items] that are on the plan for [date], in the order added. */
fun addedDosesOn(items: List<AddedSupplement>, date: LocalDate): List<AddedDose> =
    items.filter { it.scheduledOn(date) }.flatMap { s -> s.slots.indices.map { AddedDose(s, it) } }

/** A new id for a supplement added on the phone ("p" and a number that is not in use), so it can never be the same as one the desktop hands out ("c1", "c2"…). */
fun nextPhoneAddedId(existing: List<AddedSupplement>): String {
    val used = existing.mapNotNull { item -> if (item.id.startsWith("p")) item.id.drop(1).toIntOrNull() else null }
    return "p${(used.maxOrNull() ?: 0) + 1}"
}

/** The supplement as it travels. */
fun AddedSupplement.toWire(): LinkAddedSupplement =
    LinkAddedSupplement(id, name, slots, addedOn.toEpochDay(), product, contents.map { LinkAddedContent(it.ingredient, it.label, it.daily, it.amountText) })

/** The supplement as the record holds it, or null for one that can't be used (no id or name, or no dose at a time of day this version knows). */
fun LinkAddedSupplement.toAdded(): AddedSupplement? {
    val known = slots.filter { name -> Slot.entries.any { it.name == name } }.take(ADDED_MAX_DOSES)
    if (id.isBlank() || name.isBlank() || known.isEmpty()) return null
    return AddedSupplement(id, name.trim(), known, LocalDate.ofEpochDay(addedOn), product, contents.map { AddedContent(it.ingredient, it.label, it.daily, it.amountText) })
}
