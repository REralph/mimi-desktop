package com.example.a2desktop.logic

// The small line above an evening on the Skin care card (2026-11-28): whether it is a rest day, and what went on the evening before it — so a rest day is not just a blank, it says what it is resting from. An evening nobody
// ticked counts as a REST night (2026-11-29: "I missed it — just change it into rest night automatically"), both as the evening itself and as the evening before. The phone and the desktop carry this same file (only the
// package line differs), and a test fails if the two ever differ.

/**
 * What the small line says for an evening of [kind], when the evening before it was [before] (what was used on it, or what is planned; null when the routine has no evening before this one) and [beforeSkipped] says that one was
 * not done — which makes it a rest night. "Rest day · day before: Vitamin C", "Day before: rest", "Rest day · day before: rest", or just "Rest day" when nothing is known about the evening before.
 */
fun skinNote(kind: EveningKind, before: EveningKind?, beforeSkipped: Boolean): String {
    val rest = kind == EveningKind.REST
    val earlier = when {
        before == null -> null
        beforeSkipped -> "rest"
        before == EveningKind.REST -> "rest"
        else -> before.label
    }
    return when {
        rest && earlier != null -> "Rest day · day before: $earlier"
        rest -> "Rest day"
        earlier != null -> "Day before: $earlier"
        else -> ""
    }
}

/** [skinNote] for [day] of [routine]: its own kind (what was ticked, else what is planned) and the evening before it. */
fun skinNoteFor(day: DayRoutine, routine: List<DayRoutine>, log: SkinCareLog): String {
    val previous = routine.firstOrNull { it.date == day.date.minusDays(1) }
    return skinNote(
        // An evening nobody ticked (it dropped off the plan) counts as a rest night.
        kind = if (day.missed) EveningKind.REST else (log.usedOn(day.date) ?: day.eveningKind),
        before = previous?.let { log.usedOn(it.date) ?: it.eveningKind },
        beforeSkipped = previous?.missed == true,
    )
}
