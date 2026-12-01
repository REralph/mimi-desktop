package com.example.a2desktop.logic

// The minimised Supplements card (2026-11-27): one row of names for the part of the day that still has something to take — morning first, then midday, evening, training — instead of the whole list. Pressing a name ticks
// it. Plain functions of plain values, unit-tested.

/** One dose as the minimised row sees it: the part of the day it is taken in and where it stands. */
data class StripDose(val slot: Slot, val state: DoseState)

/**
 * The part of the day the minimised row shows: the first part (in the order of the day) that still has a dose to take — one still planned, or said no to and open to be ticked late — so the morning stays up until the
 * morning's doses are ticked and then the row moves on to midday and the evening. When everything is taken it stays on the last part of the day that has any doses; null when nothing is on the plan at all.
 */
fun openSlot(doses: List<StripDose>): Slot? {
    val onTheDay = doses.filter { it.state.isOnTheDay }
    val slots = Slot.entries.filter { slot -> onTheDay.any { it.slot == slot } }
    return slots.firstOrNull { slot -> onTheDay.any { it.slot == slot && (it.state == DoseState.PLANNED || it.state == DoseState.NOT_TAKEN) } } ?: slots.lastOrNull()
}
