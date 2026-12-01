package com.example.a2desktop.logic

// Taking a product off the skin-care list (the gear on the Calendar's Skin care card). The evening plan itself (SkinCare.kt, shared with the phone) knows only the
// five built-in products, so a removed one is handled AFTER the plan is made: an evening that needs a removed product becomes the nearest evening that doesn't, and
// the spacing (which is the same for either exfoliant, and for any serum) is left exactly as the plan worked it out. Plain functions, unit-tested; desktop only.

/** The built-in products the user can take off their list — everything but the sunscreen, which is only advice and not one of their products. */
val REMOVABLE_PRODUCTS: List<Product> = listOf(Product.GLYCOLIC, Product.TONER, Product.NIACINAMIDE, Product.VITAMIN_C, Product.MOISTURISER)

/** Whether an evening of this kind can still happen with the [retired] products gone: every product it puts on must still be there. */
fun EveningKind.possibleWithout(retired: Set<Product>): Boolean = when (this) {
    EveningKind.GLYCOLIC -> Product.GLYCOLIC !in retired
    EveningKind.TONER -> Product.TONER !in retired
    EveningKind.CALM -> Product.NIACINAMIDE !in retired
    EveningKind.BRIGHTEN -> Product.VITAMIN_C !in retired
    EveningKind.BOTH -> Product.NIACINAMIDE !in retired && Product.VITAMIN_C !in retired
    EveningKind.REST -> true
}

/**
 * What an evening of this kind becomes with the [retired] products gone: itself if it can still happen; otherwise the other product of its sort (the toner for
 * the Findley treatment and back, Vitamin C for niacinamide and back, either serum for the heavier both-serums night); and a blank rest night if none is left.
 */
fun EveningKind.insteadWithout(retired: Set<Product>): EveningKind {
    if (possibleWithout(retired)) return this
    val order = when (this) {
        EveningKind.GLYCOLIC -> listOf(EveningKind.TONER)
        EveningKind.TONER -> listOf(EveningKind.GLYCOLIC)
        EveningKind.CALM -> listOf(EveningKind.BRIGHTEN)
        EveningKind.BRIGHTEN -> listOf(EveningKind.CALM)
        EveningKind.BOTH -> listOf(EveningKind.CALM, EveningKind.BRIGHTEN)
        EveningKind.REST -> emptyList()
    }
    return order.firstOrNull { it.possibleWithout(retired) } ?: EveningKind.REST
}

/** The evening kinds that can still be chosen for an evening with the [retired] products gone (all six when none is). */
fun availableKinds(retired: Set<Product>): List<EveningKind> = EveningKind.entries.filter { it.possibleWithout(retired) }

/**
 * This day of the plan with the [retired] products gone: the evening is the kind that can still happen ([insteadWithout]), it puts on only products still on the
 * list, and the line saying why says what was swapped. Nothing retired = the day as it was.
 */
fun DayRoutine.withoutProducts(retired: Set<Product>): DayRoutine {
    if (retired.isEmpty()) return this
    val kind = eveningKind.insteadWithout(retired)
    val otherExfoliant = if (exfoliant == Product.GLYCOLIC) Product.TONER else Product.GLYCOLIC
    return copy(
        eveningKind = kind,
        evening = eveningProducts(kind).filter { it !in retired },
        exfoliant = if (exfoliant in retired && otherExfoliant !in retired) otherExfoliant else exfoliant,
        why = when {
            kind == eveningKind -> why
            kind == EveningKind.REST -> "Rest night — ${eveningKind.label} is off your list, so nothing active tonight"
            else -> "${kind.label} tonight — ${eveningKind.label} is off your list"
        },
        missed = missed && kind != EveningKind.REST,
    )
}

/** The whole plan with the [retired] products gone, day by day ([withoutProducts]). */
fun List<DayRoutine>.withoutProducts(retired: Set<Product>): List<DayRoutine> = if (retired.isEmpty()) this else map { it.withoutProducts(retired) }
