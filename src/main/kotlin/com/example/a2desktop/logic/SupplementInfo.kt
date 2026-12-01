package com.example.a2desktop.logic

// What the "!" button beside each supplement on the Supplements card tells you: what it is, why it is usually taken, its other benefits and what
// is good to know. Written plainly and kept careful: "contributes to" wording follows the EFSA-authorised claims, the "What it is" lines follow the
// NHS vitamins and minerals pages, and where the evidence is thin it says so. It does NOT know why the user takes any of them: that is the
// "Why I take it" box in the popup, in their own words. General information, not medical advice.

/** The text behind one "!" popup. An empty list means that section isn't shown. */
data class SupplementInfo(
    val emoji: String,
    val whatItIs: String,
    /** Why it is usually taken. */
    val main: List<String>,
    val other: List<String>,
    val goodToKnow: List<String>,
)

/** The popup text for one of the built-in supplements (Supplements.kt). */
fun infoFor(supplement: Supplement): SupplementInfo = when (supplement) {
    // The clove and the garlic began as products added by hand; their texts are those products'.
    Supplement.CLOVE -> infoFor(SupplementProduct.CLOVE_CHEWED)
    Supplement.GARLIC -> infoFor(SupplementProduct.CHOPPED_GARLIC)
    Supplement.VITAMIN_D3 -> SupplementInfo(
        "☀️",
        "The sunshine vitamin: your skin makes it from sunlight. From about October to March the UK sun is too weak for that, so the NHS advises everyone to take 10 µg (400 IU) a day in autumn and winter.",
        listOf(
            "Helps your body absorb calcium and phosphate, so bones, teeth and muscles stay healthy (NHS).",
            "Needed for a normally working immune system.",
            "Low levels are common after a UK summer; a daily 10 µg keeps them topped up through winter.",
        ),
        listOf(
            "Contributes to normal muscle function — low vitamin D is linked with muscle weakness.",
            "Studies link low vitamin D with low mood and tiredness; taking extra when you aren't low hasn't been shown to help.",
        ),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "NHS: no more than 100 µg (4,000 IU) a day. Never on the same day as the 4,000 IU softgel — together they would be 110 µg.",
        ),
    )
    Supplement.VITAMIN_D3_4000 -> SupplementInfo(
        "☀️",
        "A high-strength vitamin D3 softgel: 4,000 IU (100 µg), which is the whole NHS daily limit in one softgel. Mimi uses it on a few winter days a week instead of the 10 µg tablet.",
        listOf(
            "The same jobs as the 10 µg tablet — calcium absorption, bones, teeth, muscles and a normally working immune system (NHS).",
            "A stronger dose some days is a way to raise a low level faster than 10 µg a day would.",
        ),
        listOf("Contributes to normal muscle function."),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "100 µg is the NHS limit, so never take it with another vitamin D tablet the same day. Too much over a long time can raise the calcium in your blood.",
            "A blood test (25-OH vitamin D) is the way to know whether you need a high dose at all.",
        ),
    )
    Supplement.VITAMIN_K2 -> SupplementInfo(
        "🦴",
        "Vitamin K2 (menaquinone-7, MK-7) is the form made by bacteria and found in natto and some cheeses. It works alongside vitamin D.",
        listOf(
            "Vitamin K contributes to normal blood clotting and to the maintenance of normal bones.",
            "It switches on proteins that put calcium into bone and help keep it out of artery walls — the reason it is paired with vitamin D.",
        ),
        listOf("Small trials suggest MK-7 improves markers of bone health and artery stiffness; whether that means fewer fractures or heart problems isn't settled."),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "Vitamin K works against warfarin and similar blood thinners — ask your clinic before taking it if you are on one.",
            "NHS: 1 mg (1,000 µg) or less a day is unlikely to cause harm; this tablet is 200 µg.",
        ),
    )
    Supplement.CREATINE -> SupplementInfo(
        "💪",
        "A natural compound your muscles use to make quick energy for short, hard efforts. It is the most-studied sports supplement there is.",
        listOf(
            "More strength and power from resistance training, and a little more lean muscle over time (International Society of Sports Nutrition).",
            "Helps you get an extra rep or two on heavy sets by topping up the muscle's quick energy store.",
        ),
        listOf(
            "May help recovery between hard sessions.",
            "Early evidence that it helps memory and thinking when tired or sleep-deprived, and in people who eat no meat — the studies are small.",
        ),
        listOf(
            "It works by building up in the muscle, so take it every day; the time of day matters little.",
            "It can add a kilo or two of water weight at first — drink plenty of water.",
            "Ask a doctor first if you have kidney or liver problems.",
            "It is taken as the morning shot, mixed with apple cider vinegar, turmeric and cayenne powder — one group, one tick. Only the creatine counts in the safety check.",
            "Apple cider vinegar is acidic: don't sip it neat, and rinse your mouth with water afterwards to spare your teeth.",
            CAYENNE_NOTE,
        ),
    )
    Supplement.BEEF_ORGANS -> SupplementInfo(
        "🥩",
        "Freeze-dried beef liver, kidney and heart in capsules: a concentrated source of nutrients that ordinary muscle meat has little of.",
        listOf(
            "Liver is one of the richest foods for vitamin A (retinol), vitamin B12, folate, copper and well-absorbed (haem) iron.",
            "Heart is rich in CoQ10 and B vitamins; kidney in selenium and B12.",
        ),
        listOf(
            "A way to get 'nose-to-tail' nutrients without cooking offal.",
            "At 1.5–3 g a day the amounts are small next to eating liver itself, so think of it as a top-up. Good studies of the capsules themselves are lacking.",
        ),
        listOf(
            "NHS: no more than 1.5 mg (1,500 µg) of vitamin A a day from food and supplements together; no liver more than once a week if you take vitamin A; avoid liver in pregnancy.",
            "The vitamin A and copper from the capsules are counted in the safety check as a ceiling.",
        ),
    )
    Supplement.ZINC -> SupplementInfo(
        "🛡️",
        "Zinc helps the body make new cells and enzymes, handle carbohydrate, fat and protein, and heal wounds (NHS).",
        listOf(
            "Contributes to normal immune function and to normal wound healing.",
            "Contributes to the maintenance of normal skin, hair and nails.",
            "Contributes to the maintenance of normal testosterone levels and to normal fertility.",
        ),
        listOf(
            "Contributes to normal vision, normal cognitive function and the protection of cells from oxidative stress.",
            "Used for acne in some studies; the effect is modest compared with proper treatment.",
        ),
        listOf(
            "NHS: no more than 25 mg a day from supplements — more can lower the copper your body absorbs. One of these tablets is the whole limit, which is why Mimi plans three a week.",
            "Take it with food (it can make you feel sick on an empty stomach), and away from iron and calcium.",
        ),
    )
    Supplement.MAGNESIUM_B6 -> SupplementInfo(
        "🌙",
        "Magnesium helps turn food into energy and keeps nerves and muscles working; vitamin B6 helps the body use energy from protein and carbohydrate and make haemoglobin (NHS).",
        listOf(
            "Magnesium contributes to normal muscle function, to normal nervous-system function and to the reduction of tiredness and fatigue.",
            "Kept for the evening: many people find it relaxing, and some small studies link it with better sleep quality — the evidence is modest.",
        ),
        listOf(
            "Magnesium also contributes to electrolyte balance, normal energy metabolism and keeping bones and teeth normal.",
            "Vitamin B6 contributes to normal psychological function and to the reduction of tiredness and fatigue.",
        ),
        listOf(
            "NHS: 400 mg or less a day of magnesium from supplements is unlikely to cause harm (more can cause diarrhoea); no more than 10 mg a day of vitamin B6 unless a doctor advises — 200 mg or more can damage nerves.",
            "Take it with dinner.",
        ),
    )
    Supplement.OMEGA_3 -> SupplementInfo(
        "🐟",
        "The long-chain omega-3 fats EPA and DHA, from fish oil — fats the body can only make in tiny amounts, so they come from oily fish or a supplement.",
        listOf(
            "EPA and DHA contribute to normal heart function (at about 250 mg a day or more); DHA contributes to normal brain function and vision.",
            "At higher doses (about 2–4 g a day) they lower blood triglycerides; this softgel serving is 1.1 g, below that.",
        ),
        listOf(
            "Some evidence for easing joint stiffness and for mood; the results are mixed.",
            "Used by the body to make signalling molecules that help settle inflammation.",
        ),
        listOf(
            "Take it with a meal that has some fat — it is absorbed much better.",
            "Ask first if you take a blood thinner. Check the pack says fish oil, not cod liver oil (which adds vitamins A and D).",
        ),
    )
    Supplement.L_THEANINE_LEMON_BALM -> SupplementInfo(
        "🍃",
        "L-theanine is an amino acid from tea; lemon balm is a calming herb. Together they are taken to relax.",
        listOf(
            "L-theanine promotes relaxation without making you drowsy; studies show less stress and calmer mood in small groups.",
            "Lemon balm is a traditional herbal remedy for mild stress and trouble getting to sleep.",
        ),
        listOf(
            "Small trials link the pair with better sleep quality — larger studies are needed.",
            "L-theanine may soften the jitters from caffeine.",
        ),
        listOf(
            "Mimi doesn't know the amounts on your pack and counts nothing from it in the safety check — take it as the pack says.",
            "Ask a pharmacist first if you take sedatives or thyroid medicine.",
        ),
    )
    Supplement.AMINO_ACIDS -> SupplementInfo(
        "🏋️",
        "Essential amino acids are the building blocks muscle can't make for itself. This one also has BioPerine, a black-pepper extract.",
        listOf(
            "They switch on muscle protein synthesis around a workout, which is how training turns into muscle.",
            "Useful around training when a meal with protein isn't close.",
        ),
        listOf(
            "Can help hold on to muscle when you eat fewer calories or less protein.",
            "BioPerine can improve how well other nutrients are absorbed.",
        ),
        listOf(
            "If you already eat plenty of protein (about 1.6–2.2 g per kg of body weight for people who lift), the extra benefit is small.",
            "BioPerine can also raise how much of a medicine you absorb — ask a pharmacist if you take any — and Mimi keeps it away from the zinc.",
        ),
    )
}

/** The popup text for a ready-made product. */
fun infoFor(product: SupplementProduct): SupplementInfo = when (product) {
    SupplementProduct.WELLMAN_ORIGINAL -> SupplementInfo(
        "🧔",
        "Vitabiotics' men's multivitamin and mineral, one tablet a day with the main meal, with Siberian ginseng and a few extras (CoQ10, L-carnitine and others).",
        listOf(
            "Covers small gaps in a diet: vitamins A, C, D, E and the B vitamins, with zinc, selenium, magnesium, iron, copper and iodine, in one tablet.",
            "Vitamins B6, B12, C and D, zinc, selenium and iron contribute to normal immune function; B vitamins and magnesium contribute to normal energy metabolism and less tiredness.",
            "Zinc contributes to the maintenance of normal testosterone levels; selenium to normal sperm formation.",
        ),
        listOf(
            "Vitamin A and zinc contribute to normal vision; vitamins C and E and selenium to protecting cells from oxidative stress.",
            "If your diet is already good, a multivitamin adds little; it is insurance rather than a boost.",
        ),
        listOf(
            "It already contains vitamin B6 (9 mg) and zinc (15 mg) — the same nutrients your Magnesium + B6 and Zinc tablets give. See the safety check under More: together they can go over the NHS limits (B6 10 mg, zinc 25 mg).",
            "Take it on a full stomach, not an empty one. The pack says to ask a doctor or pharmacist first if you are under medical supervision or have epilepsy, a thyroid condition or haemochromatosis.",
            "Amounts are from a retailer's listing of the pack; check your own. Niacin and the ginseng, CoQ10 and amino-acid extras aren't counted in the check.",
        ),
    )
    SupplementProduct.ASHWAGANDHA_KSM66 -> SupplementInfo(
        "🌿",
        "KSM-66 is a branded ashwagandha extract made from the root only and standardised to 5% withanolides, the main active compounds — here as one vegan capsule a day.",
        ASHWAGANDHA_MAIN,
        ASHWAGANDHA_OTHER,
        listOf(
            "The pack says 9,000 mg (15:1). A 15:1 extract is 15 g of root for each gram of extract, so that is about 600 mg of extract with about 30 mg of withanolides — the dose most KSM-66 trials used. Check your pack: Mimi can't see the label.",
        ) + ASHWAGANDHA_CAUTIONS,
    )
    SupplementProduct.CLOVE_WATER -> SupplementInfo(
        "🌿",
        "Whole cloves — the dried flower buds of the clove tree — left to soak in a glass of cold water overnight and drunk in the morning. It is a traditional home drink, not a tested supplement.",
        listOf(
            "Cloves are one of the richest food sources of eugenol, a compound with antibacterial and antioxidant activity in laboratory studies.",
            "Traditionally used for digestion and for toothache. Good human trials of clove water are lacking, so any benefit is unproven.",
        ),
        listOf("Cloves also contain manganese; a few buds give only a small amount."),
        CLOVE_CAUTIONS + "Make it with cold water the night before and drink it that morning.",
    )
    SupplementProduct.CLOVE_CHEWED -> SupplementInfo(
        "🌿",
        "A whole dried clove bud chewed slowly in the evening. It has a strong, peppery, numbing taste.",
        listOf(
            "Eugenol, the compound that gives cloves their taste, numbs the gums: cloves are an old home remedy for toothache, and eugenol is used in dental products.",
            "Traditionally chewed to freshen the breath and settle the stomach; there is little modern research on either.",
        ),
        emptyList(),
        CLOVE_CAUTIONS + "It can sting or numb the tongue and gums; don't hold a clove against the gum for long.",
    )
    SupplementProduct.CHOPPED_GARLIC -> SupplementInfo(
        "🧄",
        "Raw garlic cloves, chopped fresh. Chopping or crushing starts a reaction that makes allicin, the sulphur compound behind garlic's smell and most of what has been studied — letting it stand about ten minutes first lets it form.",
        listOf(
            "A long-used food and folk remedy for the heart. In trials (mostly garlic supplements rather than raw cloves) it lowered blood pressure a little in people with high blood pressure and total cholesterol slightly — the effects are modest.",
            "Allicin kills bacteria in laboratory studies, but good evidence that eating raw garlic prevents colds or infections is lacking.",
        ),
        listOf("Garlic can make blood slightly less sticky, which is why it matters with blood thinners (see below)."),
        listOf(
            "Mimi sets no amount for it and counts nothing in the safety check — it has no limit for garlic. Take what you normally do.",
            GARLIC_NOTE,
            "It also affects bleeding a little: mention it to the surgical or dental team before an operation if you eat a lot of it.",
        ),
    )
    SupplementProduct.CAYENNE_POWDER -> SupplementInfo(
        "🌶️",
        "Cayenne pepper: dried hot chillies ground to a powder. The heat comes from capsaicin.",
        listOf(
            "Small studies found capsaicin raised the calories burned after a meal a little and eased appetite slightly. The effect on weight over time is small and uncertain.",
            "A traditional spice for digestion and warmth; good evidence for either as a health benefit is thin.",
        ),
        emptyList(),
        listOf(
            "Mimi sets no amount for it and counts nothing in the safety check — it has no limit for cayenne. Start with a pinch.",
            CAYENNE_NOTE,
            "Ask a pharmacist first if you take a blood thinner or theophylline (an asthma medicine): cayenne may add to the thinning effect and may raise theophylline levels.",
        ),
    )
}

private const val GARLIC_NOTE = "Raw garlic can upset the stomach and cause heartburn. Let it stand about ten minutes after chopping so its allicin forms. It may add to the effect of blood thinners and lowers the level of the HIV medicine saquinavir, so ask a pharmacist if you take either."
private const val CAYENNE_NOTE = "Cayenne powder (capsaicin) burns: it can irritate the mouth, stomach and gullet and make reflux worse. Start with a pinch, and take it with food if it hurts."

private val CLOVE_CAUTIONS = listOf(
    "You told Mimi you can take up to three cloves a day, shared between the clove water and the chewed one. That is your own figure, not a published limit. Mimi has no limit for cloves, so nothing here is counted in the safety check.",
    "Eugenol can slow blood clotting. Whole cloves in food-sized amounts are normally fine, but ask a pharmacist or doctor first if you take a blood thinner (warfarin, apixaban, rivaroxaban, clopidogrel, daily aspirin), have a bleeding disorder or are having surgery.",
    "Keep to whole cloves: clove oil, and large amounts of clove powder, can damage the liver (children most of all) and burn the mouth and throat. Ask first if you are pregnant or breastfeeding.",
)

/**
 * The small line under a supplement's name on the card. A line that already says what it is — it has a colon, like the creatine's "Morning shot: apple cider vinegar,
 * turmeric, creatine" — is shown as written; anything else reads "with ...". Blank in, blank out.
 */
fun alongsideLine(text: String): String = text.trim().let { if (it.isEmpty() || ':' in it) it else "with $it" }

/**
 * What to know about whatever a supplement is taken WITH ([text], the line under its name on the card): a note for each of vinegar, turmeric, cayenne and garlic that
 * the line mentions, found by its word, and one more when the stomach is being asked to take several hot or sharp ones at once. Nothing is invented about what the
 * user takes: words that aren't recognised get no note, and an empty line gets none.
 */
fun mixNotes(text: String): List<String> {
    val t = text.lowercase()
    val notes = mutableListOf<String>()
    val vinegar = "vinegar" in t
    val turmeric = "turmeric" in t
    val cayenne = "cayenne" in t
    val garlic = "garlic" in t
    if (vinegar) notes += "Apple cider vinegar is acidic: neat, it can wear tooth enamel and irritate the throat. Dilute a shot in a glass of water, use a straw if you can, and rinse your mouth with water afterwards (brush later, not straight away). Ask a pharmacist first if you take diabetes medicine, a water tablet (diuretic) or digoxin."
    if (turmeric) notes += "Turmeric as a spice in food amounts is fine. On its own very little is absorbed (black pepper helps, and also changes how some medicines are absorbed). High-dose turmeric or curcumin supplements have been linked to rare liver problems, and turmeric may add to the effect of blood thinners."
    if (cayenne) notes += CAYENNE_NOTE
    if (garlic) notes += GARLIC_NOTE
    if (listOf(vinegar, cayenne, garlic).count { it } >= 2) notes += "Vinegar, cayenne and raw garlic together are a lot for an empty stomach and gullet. If it burns, dilute it more or take it with food."
    if (notes.isNotEmpty()) notes += "Mimi has no limit for any of these, so none of them is counted in the safety check."
    return notes
}

private val ASHWAGANDHA_MAIN = listOf(
    "In trials, 300–600 mg a day of root extract for 8 weeks or more was linked with lower perceived stress and lower morning cortisol than placebo in stressed adults.",
    "A review of five trials found a modest improvement in sleep quality, stronger at 600 mg a day or more and after 8 weeks or longer.",
)

private val ASHWAGANDHA_OTHER = listOf(
    "In small trials of men doing strength training it was linked with bigger gains in strength and muscle size and higher testosterone. Several of those were paid for by the makers, so treat the size of the effect with caution.",
    "Some small studies found better recovery and endurance in athletes.",
)

private val ASHWAGANDHA_CAUTIONS = listOf(
    "Mimi has no limit to check it against. The UK Food Standards Agency says no safe level of ashwagandha in food supplements has been established; it advises anyone who is pregnant or has a liver condition to avoid it. Denmark banned it in 2023 and the Dutch health institute advised against it in 2024. Check the FSA website for the current UK position.",
    "It can raise thyroid hormone levels: ask a doctor or pharmacist first if you have a thyroid condition or take thyroid medicine. Also ask first if you take sedatives, blood-pressure or diabetes medicine or immunosuppressants, or have an autoimmune condition.",
    "Stop and see a doctor if you get yellow skin or eyes, dark urine, itching or unusual tiredness — rare liver problems have been reported.",
    "Take it with a meal. It can make some people drowsy or upset their stomach, so the evening suits, and it adds to the calming effect of the L-theanine, lemon balm and magnesium already there. Most trials ran 8–12 weeks; long-term use isn't well studied.",
)

/** The popup text for something with an ingredient Mimi knows (a supplement added with the + button). */
fun infoFor(ingredient: Ingredient): SupplementInfo = when (ingredient) {
    Ingredient.VITAMIN_C -> SupplementInfo(
        "🍊",
        "Vitamin C (ascorbic acid) helps protect cells, keeps skin, blood vessels, bones and cartilage healthy and helps wounds heal (NHS).",
        listOf(
            "Needed to make collagen, so it supports skin, gums, bones and wound healing.",
            "Helps you absorb iron from plant foods — take it with an iron-rich meal.",
            "Contributes to normal immune function.",
        ),
        listOf(
            "An antioxidant: it protects cells from oxidative stress.",
            "Doesn't prevent colds in most people; taken regularly it may shorten them slightly.",
        ),
        listOf(
            "The NHS says adults need about 40 mg a day, which most people get from food, so a supplement is mainly a top-up.",
            "More than 1,000 mg a day can cause stomach pain, diarrhoea and wind (NHS).",
            "Above about 500 mg at once little extra is absorbed, so bigger amounts are split over the day.",
        ),
    )
    Ingredient.VITAMIN_E -> SupplementInfo(
        "🌰",
        "Vitamin E helps maintain healthy skin and eyes and supports the immune system (NHS).",
        listOf(
            "An antioxidant that protects the fats in cell membranes from damage.",
            "Contributes to the protection of cells from oxidative stress; most people get enough from nuts, seeds and plant oils.",
        ),
        listOf("Large trials haven't shown that vitamin E supplements prevent heart disease or cancer."),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "NHS: 540 mg (800 IU) or less a day of supplements is unlikely to cause harm; there isn't enough evidence on higher doses. High doses can add to the effect of blood thinners — ask first.",
        ),
    )
    Ingredient.THIAMIN -> SupplementInfo(
        "⚡",
        "Thiamin (vitamin B1) helps release energy from food and keeps the nervous system healthy (NHS).",
        listOf("Needed to turn carbohydrate into energy.", "Contributes to normal nerve and heart function."),
        emptyList(),
        listOf(
            "Water-soluble: what you don't use is passed in your urine.",
            "People who drink heavily or eat very little are the ones most likely to be low.",
            "NHS: 100 mg or less a day of supplements is unlikely to cause harm.",
        ),
    )
    Ingredient.RIBOFLAVIN -> SupplementInfo(
        "⚡",
        "Riboflavin (vitamin B2) helps keep skin, eyes and the nervous system healthy and helps release energy from food (NHS).",
        listOf("Contributes to normal energy metabolism and to the maintenance of normal skin and vision.", "Contributes to the reduction of tiredness and fatigue."),
        emptyList(),
        listOf(
            "It turns urine bright yellow — harmless.",
            "NHS: 40 mg or less a day of supplements is unlikely to cause harm.",
        ),
    )
    Ingredient.PANTOTHENIC_ACID -> SupplementInfo(
        "⚡",
        "Pantothenic acid (vitamin B5) helps release energy from food (NHS).",
        listOf("Part of the molecule the body uses to turn fats and carbohydrate into energy.", "Contributes to normal mental performance and to the reduction of tiredness and fatigue."),
        emptyList(),
        listOf("NHS: 200 mg or less a day in supplements is unlikely to cause harm. Most people get enough from food."),
    )
    Ingredient.VITAMIN_B12 -> SupplementInfo(
        "🩸",
        "Vitamin B12 helps make red blood cells, keeps the nervous system healthy, releases energy from food and helps the body use folate (NHS).",
        listOf(
            "A shortage causes a type of anaemia and nerve problems; a supplement prevents that.",
            "Matters most for vegans and vegetarians, older people and anyone on metformin or acid-reducing medicines, who absorb less.",
        ),
        listOf("Contributes to the reduction of tiredness and fatigue — but you only notice a difference if you were low."),
        listOf(
            "The NHS says about 1.5 µg a day is needed. 2 mg (2,000 µg) or less a day in supplements is unlikely to cause harm.",
            "Water-soluble; the time of day doesn't matter.",
        ),
    )
    Ingredient.FOLIC_ACID -> SupplementInfo(
        "🩸",
        "Folic acid (folate, vitamin B9) helps make healthy red blood cells and lowers the risk of neural tube defects in pregnancy (NHS).",
        listOf(
            "Needed to make DNA and new cells, including red blood cells.",
            "In pregnancy, 400 µg a day until week 12 lowers the risk of spina bifida.",
        ),
        listOf("Works with vitamins B12 and B6 in handling homocysteine."),
        listOf(
            "More than 1 mg a day can hide the signs of a B12 deficiency (NHS).",
            "If you are planning a pregnancy or take epilepsy medicine, ask a doctor about the dose.",
        ),
    )
    Ingredient.BIOTIN -> SupplementInfo(
        "💇",
        "Biotin (vitamin B7) helps the body make fatty acids (NHS).",
        listOf("Contributes to normal energy metabolism and to the maintenance of normal hair and skin."),
        listOf("Evidence that extra biotin thickens hair or strengthens nails in people who aren't low is weak."),
        listOf(
            "High-dose biotin can distort some blood tests (heart-attack and thyroid tests among them). Tell the lab or doctor — many advise stopping for a couple of days beforehand.",
            "NHS: 0.9 mg (900 µg) or less a day in supplements is unlikely to cause harm.",
        ),
    )
    Ingredient.IRON -> SupplementInfo(
        "🩸",
        "Iron is important in making red blood cells, which carry oxygen around the body (NHS).",
        listOf(
            "Prevents and treats iron-deficiency anaemia (tiredness, breathlessness, pale skin).",
            "Contributes to normal energy metabolism and to the reduction of tiredness and fatigue.",
        ),
        listOf("Contributes to normal cognitive function and a normal immune system."),
        listOf(
            "Men need about 8.7 mg a day, mostly from food, and rarely need more — unless a blood test says you are low, extra iron adds little and can build up.",
            "Best absorbed away from calcium, zinc, tea and coffee; vitamin C helps.",
            "NHS: 17 mg or less a day of supplements. Very high doses can be fatal for children — keep it out of their reach.",
        ),
    )
    Ingredient.CALCIUM -> SupplementInfo(
        "🦴",
        "Calcium keeps bones and teeth strong and helps muscles (the heart included) contract and blood clot (NHS).",
        listOf(
            "Adults need about 700 mg a day, mostly from dairy, fortified plant milks, green vegetables and tinned fish with the bones.",
            "A supplement only tops up what food doesn't give.",
        ),
        listOf("Contributes to normal nerve and muscle function; together with vitamin D it supports bone strength."),
        listOf(
            "Best absorbed in doses of about 500 mg or less, with a meal.",
            "Keep it away from iron and zinc.",
            "NHS: 1,500 mg or less a day is unlikely to cause harm; more can cause stomach pain and diarrhoea.",
        ),
    )
    Ingredient.IODINE -> SupplementInfo(
        "🦋",
        "Iodine helps make thyroid hormones, which keep cells and the metabolic rate healthy (NHS).",
        listOf(
            "Needed for normal thyroid hormone production and energy metabolism.",
            "Vegans and people who eat no fish, eggs or dairy may fall short (NHS).",
        ),
        listOf("Contributes to normal cognitive function and the maintenance of normal skin."),
        listOf(
            "NHS: 0.5 mg (500 µg) or less a day of supplements; high doses over a long time can change how the thyroid works.",
            "If you have a thyroid condition, ask a doctor first.",
        ),
    )
    Ingredient.SELENIUM -> SupplementInfo(
        "🌰",
        "Selenium helps the immune system work properly and supports reproduction (NHS).",
        listOf(
            "Part of the body's antioxidant enzymes, which protect cells.",
            "Contributes to normal thyroid function and to normal sperm formation.",
        ),
        listOf("Contributes to the maintenance of normal hair and nails."),
        listOf(
            "NHS: 350 µg or less a day of supplements; too much causes selenosis — hair and nail loss in its mildest form.",
            "Brazil nuts are very rich in it — a few a day can cover what you need.",
        ),
    )
    Ingredient.MANGANESE -> SupplementInfo(
        "⚙️",
        "Manganese helps the body make and activate some of its enzymes (NHS).",
        listOf("Contributes to normal bone formation, connective tissue and energy metabolism."),
        emptyList(),
        listOf(
            "Almost everyone gets enough from food (tea, nuts, grains).",
            "NHS: 4 mg or less a day of supplements for most people (0.5 mg or less for older people).",
        ),
    )
    Ingredient.CHROMIUM -> SupplementInfo(
        "⚙️",
        "Chromium is a trace mineral involved in how the body handles carbohydrate.",
        listOf("Contributes to normal macronutrient metabolism and to maintaining normal blood glucose."),
        listOf("Studies of chromium for weight loss or blood-sugar control show little or inconsistent benefit."),
        listOf("NHS: 10 mg or less a day from food and supplements is unlikely to cause harm; typical supplements are far below that."),
    )
    Ingredient.BETA_CAROTENE -> SupplementInfo(
        "🥕",
        "Beta-carotene is the orange pigment in carrots and sweet potato; the body turns it into vitamin A as it needs it.",
        listOf("A safe source of vitamin A — the body only converts what it needs.", "An antioxidant."),
        emptyList(),
        listOf(
            "Smokers and people exposed to asbestos shouldn't take beta-carotene supplements: they raised lung-cancer risk in trials (NHS).",
            "NHS: no more than 7 mg a day of supplements unless a doctor advises.",
            "A lot can turn the skin slightly orange — harmless.",
        ),
    )
    Ingredient.VITAMIN_D -> SupplementInfo(
        "☀️",
        "The sunshine vitamin: your skin makes it from sunlight, and in the UK from October to March the NHS advises 10 µg (400 IU) a day. 40 IU is 1 µg.",
        listOf(
            "Helps your body absorb calcium and phosphate, so bones, teeth and muscles stay healthy (NHS).",
            "Needed for a normally working immune system.",
        ),
        listOf("Contributes to normal muscle function."),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "NHS: no more than 100 µg (4,000 IU) a day in total — this is added to your built-in vitamin D in the safety check.",
        ),
    )
    Ingredient.VITAMIN_K -> SupplementInfo(
        "🦴",
        "Vitamin K helps blood clot and keeps bones normal. K1 is in leafy greens; K2 (MK-7) comes from natto and fermented foods.",
        listOf("Contributes to normal blood clotting and to the maintenance of normal bones.", "Helps put calcium into bone."),
        emptyList(),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "It works against warfarin and similar blood thinners — ask your clinic first if you take one.",
            "NHS: 1 mg (1,000 µg) or less a day of supplements is unlikely to cause harm.",
        ),
    )
    Ingredient.VITAMIN_A -> SupplementInfo(
        "👁️",
        "Vitamin A (retinol) helps the immune system work properly, helps vision in dim light and keeps skin and the linings of the body healthy (NHS).",
        listOf("Contributes to normal vision, skin and immune function."),
        emptyList(),
        listOf(
            "Fat-soluble: take it with a meal that has some fat in it.",
            "NHS: 1.5 mg (1,500 µg) or less a day from food and supplements together; no liver more than once a week; avoid it in pregnancy. Too much over years can weaken bones.",
        ),
    )
    Ingredient.VITAMIN_B6 -> SupplementInfo(
        "⚡",
        "Vitamin B6 (pyridoxine) helps the body use and store energy from protein and carbohydrate and make haemoglobin (NHS).",
        listOf("Contributes to normal energy metabolism, protein metabolism and red blood cell formation.", "Contributes to the reduction of tiredness and fatigue."),
        listOf("Contributes to normal psychological function and a normal nervous system."),
        listOf("NHS: no more than 10 mg a day in supplements unless a doctor advises — 200 mg or more can damage nerves (loss of feeling in the arms and legs). This is added to your built-in B6 in the safety check."),
    )
    Ingredient.MAGNESIUM -> SupplementInfo(
        "🌙",
        "Magnesium helps turn food into energy and keeps nerves, muscles and bones working.",
        listOf("Contributes to normal muscle function, nervous-system function and the reduction of tiredness and fatigue."),
        listOf("Some small studies link it with better sleep quality; the evidence is modest."),
        listOf(
            "NHS: 400 mg or less a day from supplements is unlikely to cause harm; more can cause diarrhoea. This is added to your built-in magnesium in the safety check.",
            "Best with a meal, in the evening.",
        ),
    )
    Ingredient.ZINC -> SupplementInfo(
        "🛡️",
        "Zinc helps the body make new cells and enzymes, handle carbohydrate, fat and protein, and heal wounds (NHS).",
        listOf("Contributes to normal immune function, wound healing and the maintenance of normal skin, hair and nails.", "Contributes to normal testosterone levels."),
        emptyList(),
        listOf(
            "NHS: no more than 25 mg a day from supplements — more can lower the copper you absorb. This is added to your built-in zinc in the safety check.",
            "Take it with food, away from iron and calcium.",
        ),
    )
    Ingredient.COPPER -> SupplementInfo(
        "⚙️",
        "Copper helps make red and white blood cells and keeps nerves and the immune system healthy (NHS).",
        listOf("Contributes to normal iron transport, connective tissue and energy metabolism."),
        emptyList(),
        listOf("NHS: 10 mg or less a day from food, water and supplements together. High zinc lowers the copper you absorb."),
    )
    Ingredient.OMEGA_3 -> SupplementInfo(
        "🐟",
        "The long-chain omega-3 fats EPA and DHA, from fish oil.",
        listOf("EPA and DHA contribute to normal heart function (about 250 mg a day or more); DHA to normal brain function and vision."),
        listOf("At about 2–4 g a day they lower blood triglycerides. Evidence for joints and mood is mixed."),
        listOf("Take it with a meal that has some fat. Ask first if you take a blood thinner. This is added to your built-in omega-3 in the safety check."),
    )
    Ingredient.CREATINE -> SupplementInfo(
        "💪",
        "A natural compound your muscles use for quick energy in short, hard efforts.",
        listOf("More strength and power from resistance training, and a little more lean muscle over time."),
        listOf("Early evidence for memory and thinking when tired."),
        listOf("3–5 g a day is the usual dose. Take it every day; drink water; ask a doctor first with kidney or liver problems. This is added to your built-in creatine in the safety check."),
    )
    Ingredient.ASHWAGANDHA -> SupplementInfo(
        "🌿",
        "Ashwagandha (Withania somnifera) is a root used for centuries in Ayurvedic medicine and sold today as an 'adaptogen' — something taken to help the body cope with stress.",
        ASHWAGANDHA_MAIN,
        ASHWAGANDHA_OTHER,
        ASHWAGANDHA_CAUTIONS,
    )
}

/** What the popup says for something Mimi has no notes on (an added supplement whose name it didn't recognise). */
val UNKNOWN_SUPPLEMENT_INFO = SupplementInfo(
    "💊",
    "Mimi has no notes on this one.",
    emptyList(),
    emptyList(),
    listOf(
        "Take it as the pack says; Mimi has no limit for it, so it isn't counted in the safety check.",
        "Use the box above to keep your own note on why you take it.",
        "Ask a pharmacist or doctor if you take medicines or have a health condition.",
    ),
)

/** The popup text for an added supplement: its product's, else its first known ingredient's, else the plain 'no notes' one. */
fun infoFor(supplement: CustomSupplement): SupplementInfo =
    SupplementProduct.fromName(supplement.product)?.let(::infoFor)
        ?: supplement.contents.firstNotNullOfOrNull { it.ingredient }?.let(::infoFor)
        ?: UNKNOWN_SUPPLEMENT_INFO
