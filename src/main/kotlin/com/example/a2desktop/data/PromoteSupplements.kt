package com.example.a2desktop.data

/**
 * Hands the clove and the garlic over to the phone (2026-11-29: "sync the clove and garlic to the phone too"). They began as supplements added by hand on this PC only ([CustomSupplementStore], which the phone never sees); now they
 * are supplements both apps keep ([com.example.a2desktop.logic.Supplement.CLOVE], [com.example.a2desktop.logic.Supplement.GARLIC]), on the card from the day each was begun.
 *
 * It does nothing until a phone that keeps them is connected ([DesktopStore.phoneKeepsBegunSupplements] — an older phone app would throw their ticks away) and the phone's record is being followed ([VitaminStore.sender] set). Then,
 * for each one still in the list added by hand ([CustomSupplementStore.PROMOTED]):
 *  1. it is begun in the record, on the day it was added here (sent to the phone, which answers with its record — this runs again when that arrives);
 *  2. once the phone's record has it begun, every day it was ticked is ticked on the supplement; and when the phone's record holds all of them, its note and its "taken with" line follow it and the entry added by hand is taken away.
 *
 * Every step SETS something rather than flipping it, so a step that is repeated (a restart half-way, an answer that comes twice) does no harm; nothing is taken away before the phone has been given what it needs.
 */
fun promoteToSharedSupplements(store: DesktopStore, vitamins: VitaminStore, mine: CustomSupplementStore) {
    if (!store.phoneKeepsBegunSupplements || vitamins.sender == null) return
    for ((product, supplement) in CustomSupplementStore.PROMOTED) {
        val item = mine.items.firstOrNull { it.product == product.name } ?: continue
        if (vitamins.settings.began[supplement] == null) {
            vitamins.begin(supplement, item.addedOn)
            continue
        }
        val missing = mine.takenDaysOf(item.id).filter { day -> vitamins.markOn(day, supplement) != true }
        if (missing.isNotEmpty()) {
            missing.forEach { day -> vitamins.setMark(day, supplement, true) }
            continue // the phone's answer brings this back; the entry goes once it holds every tick
        }
        val note = CustomSupplementStore.noteKey(supplement)
        val oldNote = CustomSupplementStore.noteKey(item.id)
        if (mine.note(note).isBlank() && mine.note(oldNote).isNotBlank()) mine.setNote(note, mine.note(oldNote))
        if (mine.alongsideOf(note).isBlank() && mine.alongsideOf(oldNote).isNotBlank()) mine.setAlongside(note, mine.alongsideOf(oldNote))
        mine.remove(item.id)
    }
}
