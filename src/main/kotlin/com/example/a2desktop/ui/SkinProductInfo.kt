package com.example.a2desktop.ui

import androidx.compose.ui.graphics.Color
import com.example.a2desktop.logic.Product

/** One product the user has: what it is, and when it is used. Shown on the Skin care page, in the "!" window beside an evening and in the gear window. */
internal class OwnedProduct(
    val product: Product,
    val chip: String,
    val color: Color,
    val name: String,
    val kind: String,
    val whenToUse: String,
    val note: String,
)

internal val ownedProducts = listOf(
    OwnedProduct(
        Product.GLYCOLIC, "G", GlycolicColor, "Findley Glycolic acid + Vitamin C", "Exfoliating treatment",
        "Evenings only. One of at most 2 exfoliating nights a week, taking turns with the toner — never both on one night, never two exfoliating nights in a row. A blank night follows. Planned for nights when tomorrow's sun is low or you aren't out in it.",
        "Some Findley glycolic serums also list retinol — check your bottle. If yours does, it is a strong night on its own.",
    ),
    OwnedProduct(
        Product.TONER, "T", TonerColor, "The Ordinary Glycolic Acid 7% Exfoliating Toner", "Exfoliating toner",
        "Evenings only, taking turns with the Findley treatment and counting towards the same 2 a week. The Ordinary says: start at 2–3 times a week, patch test first, don't combine it with other direct acids in the same routine, and use sunscreen and limit sun while using it and for a week after.",
        "Skip it on sensitive, peeling or sore skin.",
    ),
    OwnedProduct(
        Product.VITAMIN_C, "C", BrightenColor, "Minimalist Vitamin C 10%", "Brightening serum",
        "Evenings, on serum nights — taking turns with the niacinamide, and together with it on your heavier night (code NC). Never on an exfoliating night, and the night after a serum night is blank.",
        "Usually a morning serum; kept to evenings because that's when you use your products.",
    ),
    OwnedProduct(
        Product.NIACINAMIDE, "N", CalmColor, "The Ordinary Niacinamide 10% + Zinc 1%", "Calming, tone-evening serum",
        "Evenings, on serum nights — taking turns with the Vitamin C, and together with it on your heavier night (code NC).",
        "Fine in the morning too, but your mornings stay light.",
    ),
    OwnedProduct(
        Product.MOISTURISER, "M", RestColor, "CeraVe Moisturising Cream", "Moisturiser",
        "The last step on every evening that has something on — and the only thing in your light morning. Rest nights are left blank; add it then only if your skin feels dry.",
        "",
    ),
)

/** What is known about [product], or null for one that isn't the user's own (the sunscreen is only advice). */
internal fun ownedProductFor(product: Product): OwnedProduct? = ownedProducts.firstOrNull { it.product == product }
