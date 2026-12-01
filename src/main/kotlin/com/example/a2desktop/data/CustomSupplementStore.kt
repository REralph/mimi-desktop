package com.example.a2desktop.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.a2desktop.link.EditResult
import com.example.a2desktop.link.LinkCareCommand
import com.example.a2desktop.link.LinkVitamins
import com.example.a2desktop.logic.AddedContent
import com.example.a2desktop.logic.AddedSupplement
import com.example.a2desktop.logic.BUILT_IN_ROUTINE
import com.example.a2desktop.logic.CustomContent
import com.example.a2desktop.logic.CustomDose
import com.example.a2desktop.logic.CustomSupplement
import com.example.a2desktop.logic.DoseState
import com.example.a2desktop.logic.Ingredient
import com.example.a2desktop.logic.SupplementProduct
import com.example.a2desktop.logic.Slot
import com.example.a2desktop.logic.Supplement
import com.example.a2desktop.logic.VitaminState
import com.example.a2desktop.logic.toWire
import com.example.a2desktop.logic.planSlots
import com.example.a2desktop.logic.supplementState
import com.example.a2desktop.link.CrashLog
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class StoredContent(val ingredient: String? = null, val label: String, val daily: Double, val amountText: String = "")

@Serializable
internal data class StoredSupplement(
    val id: String,
    val name: String,
    val contents: List<StoredContent> = emptyList(),
    val slots: List<String> = emptyList(),
    val addedOn: Long,
    val product: String? = null,
)

/**
 * What is saved: the added supplements, which doses were ticked as taken (epoch day -> dose keys), the user's own "why I take it" notes (by
 * the key of the supplement they are about), the next id to hand out (so an id is never used twice, even after a removal) and whether the
 * starting entry has been put in already (so removing it doesn't bring it back).
 */
@Serializable
internal data class MySupplementsFile(
    val nextId: Int = 1,
    /** Older files: only said that the first starting entry (Wellman) had been put in. Still written (true once any starter is), so an older app doesn't put it in again. */
    val seeded: Boolean = false,
    /** The starting entries (by [SupplementProduct.name]) that have been put in already — see [CustomSupplementStore.seedOnce]. */
    val starters: List<String> = emptyList(),
    val items: List<StoredSupplement> = emptyList(),
    val taken: Map<Long, List<String>> = emptyMap(),
    val notes: Map<String, String> = emptyMap(),
    /** What each supplement is taken WITH ("apple cider vinegar shot, turmeric ..."), by the same key as [notes]; shown under its name on the card. */
    val alongside: Map<String, String> = emptyMap(),
)

private fun StoredSupplement.toSupplement(): CustomSupplement? {
    val slots = slots.mapNotNull { name -> Slot.entries.firstOrNull { it.name == name } }.ifEmpty { return null }
    return CustomSupplement(
        id = id,
        name = name,
        contents = contents.map { c -> CustomContent(Ingredient.entries.firstOrNull { it.name == c.ingredient }, c.label, c.daily, c.amountText) },
        slots = slots,
        addedOn = LocalDate.ofEpochDay(addedOn),
        product = product,
    )
}

private fun CustomSupplement.toStored() = StoredSupplement(
    id, name, contents.map { StoredContent(it.ingredient?.name, it.label, it.daily, it.amountText) }, slots.map { it.name }, addedOn.toEpochDay(), product,
)

/**
 * The supplements the user adds with the + button on the Supplements card, with what was ticked and the notes written in the "!" popups. They
 * are kept in one small file on this PC (`my-supplements.json` in `%APPDATA%\a2-desktop`). Since 2026-12-01 they are ALSO the phone's: once a phone that keeps them
 * is connected ([followPhone]) the list and its ticks are one — what is added, removed or ticked on either shows on the other; the notes and the "taken with" lines stay on this PC.
 * Until then (an older phone app, or no phone) they are kept here only, as before. [file] null keeps everything in memory (previews, tests, demo mode); a missing or unreadable file just means nothing added.
 *
 * Each one is taken every day from the day it was added ([CustomSupplement.addedOn]); its doses are ticked like the built-in ones: a tick means
 * taken, and from that first day an unticked dose counts as not taken once its day has passed (see [supplementState]). The days before it was
 * added have nothing on them.
 */
class CustomSupplementStore(private val file: File? = null, private val clock: () -> Long = System::currentTimeMillis) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val loaded: MySupplementsFile = file?.let { f -> runCatching { json.decodeFromString<MySupplementsFile>(f.readText()) }.getOrNull() } ?: MySupplementsFile()

    private var nextId by mutableStateOf(maxOf(loaded.nextId, (loaded.items.mapNotNull { it.id.removePrefix("c").toIntOrNull() }.maxOrNull() ?: 0) + 1))

    /** The starting entries that have been put in already (so removing one makes it stay gone) — see [seedOnce]. A file from before the list existed only knew about Wellman. */
    private var starters by mutableStateOf(loaded.starters.toSet() + (if (loaded.seeded) setOf(SupplementProduct.WELLMAN_ORIGINAL.name) else emptySet()))

    /** Whether this list is the list of the phone it is following ([device]) too: it was handed over to that phone once (kept in the file, so it never happens twice) — see [followPhone]. False until a phone is followed. */
    private var shared by mutableStateOf(false)

    /** The phone being followed (its device name), set by [followPhone]. The hand-over is remembered PER PHONE, so a different phone — or one whose data was cleared and is paired again — gets this list handed over rather than wiping it. */
    private var device: String? = null

    /** Where changes go once the list is shared with the phone; null = made here only. */
    var sender: CareSender? = null

    /** Why the last change sent to the phone didn't happen (it couldn't be reached, or refused), or null. */
    var problem by mutableStateOf<String?>(null)
        private set

    /**
     * What was sent to the phone that its record doesn't show yet, and when ("add:c3", "rm:c3", "tick:20400:c3#0", "untick:20400:c3#0"): a record that is older than the change must not undo it. A thing is let go once the record
     * shows it, or after [IN_FLIGHT_MILLIS] (a change the phone refused doesn't hold the list back for ever).
     */
    private val inFlight = LinkedHashMap<String, Long>()

    /** The added supplements, in the order added. */
    var items by mutableStateOf(loaded.items.mapNotNull { it.toSupplement() })
        private set

    /** Which doses were ticked as taken: epoch day -> dose keys. */
    private var taken by mutableStateOf(loaded.taken.mapValues { it.value.toSet() })

    /** The user's own "why I take it" notes, by the key of the supplement they are about. */
    var notes by mutableStateOf(loaded.notes)
        private set

    /** What each supplement is taken WITH (the user's creatine shot: vinegar, turmeric, cayenne, garlic), by the key of the supplement it is about; shown under its name on the card. */
    var alongside by mutableStateOf(loaded.alongside)
        private set

    private fun save() {
        val f = file ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val temp = File(f.parentFile, f.name + ".tmp")
            val data = MySupplementsFile(
                nextId = nextId,
                seeded = starters.isNotEmpty(),
                starters = starters.sorted(),
                items = items.map { it.toStored() },
                taken = taken.filterValues { it.isNotEmpty() }.mapValues { it.value.sorted() },
                notes = notes.filterValues { it.isNotBlank() },
                alongside = alongside.filterValues { it.isNotBlank() },
            )
            temp.writeText(json.encodeToString(data))
            Files.move(temp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { CrashLog.record("Couldn't save the added supplements (my-supplements.json)", it) }
    }

    /** Adds one, taken every day from [today]; the id is handed out here. Returns it. */
    @Synchronized
    fun add(name: String, contents: List<CustomContent>, slots: List<Slot>, today: LocalDate, product: SupplementProduct? = null): CustomSupplement {
        require(slots.isNotEmpty()) { "a supplement needs at least one dose" }
        val item = CustomSupplement("c$nextId", name.trim(), contents, slots, today, product?.name)
        nextId += 1
        items = items + item
        save()
        offer(setCommand(item), "add:${item.id}")
        return item
    }

    /** Sends [command] to the phone when the list is shared with it (nothing otherwise); [flight] says what it is, so an older record doesn't undo it (see [inFlight]). */
    private fun offer(command: LinkCareCommand, flight: String) {
        val send = sender ?: return
        if (!shared) return
        inFlight[flight] = clock()
        problem = null
        send.send(listOf(command)) { result -> if (result is EditResult.Failed) problem = result.message }
    }

    /** Keeps a copy of the file as it is (`my-supplements.json.before-phone`, once) before the list is first shared with the phone. */
    fun keepCopyBeforePhone() {
        val f = file ?: return
        val copy = File(f.parentFile, f.name + ".before-phone")
        if (f.exists() && !copy.exists()) runCatching { Files.copy(f.toPath(), copy.toPath()) }
    }

    /**
     * Follows the phone's list (2026-12-01): called every time the phone's record arrives while the phone keeps the added supplements. The FIRST time, this PC's own list is handed over — every supplement the phone's record
     * doesn't have, and every tick it doesn't hold, sent as changes (kept and sent later if the phone can't be reached) after a copy of the file is kept — and from then on the list is the phone's: [applyRemote] shows it.
     * Nothing already added here is lost: it is on the phone and in the copy.
     */
    @Synchronized
    fun followPhone(doc: LinkVitamins, send: CareSender, phone: String) {
        sender = send
        device = phone
        val marker = sharedMarker(phone)
        shared = marker in starters
        if (!shared) {
            keepCopyBeforePhone()
            val remote = VitaminState.fromWire(doc)
            val remoteIds = remote.added.map { it.id }.toSet()
            val now = clock()
            val commands = ArrayList<LinkCareCommand>()
            items.filter { it.id !in remoteIds }.forEach { item ->
                commands += setCommand(item)
                inFlight["add:${item.id}"] = now
            }
            taken.forEach { (day, keys) ->
                val phoneHas = remote.addedTaken[LocalDate.ofEpochDay(day)].orEmpty()
                keys.filter { it !in phoneHas }.forEach { key ->
                    commands += LinkCareCommand("vit.addedTake", day, name = key, flag = true)
                    inFlight["tick:$day:$key"] = now
                }
            }
            starters = starters + marker
            shared = true
            save()
            // A phone that is out of reach is not a failure here: the request is kept and sent later (see LinkController.sendCare). Only one that is not kept and not done is.
            if (commands.isNotEmpty()) send.send(commands) { result -> if (result is EditResult.Failed) handOverFailed(marker, result.message) }
        }
        applyRemote(doc)
    }

    /** The hand-over did not happen (the phone said no, or the request could not be made): the list is not shared yet, so the next record from the phone starts it again — and nothing here is replaced by a record that lacks it. */
    @Synchronized
    private fun handOverFailed(marker: String, message: String) {
        problem = message
        starters = starters - marker
        if (device?.let { sharedMarker(it) } == marker) shared = false
        inFlight.clear()
        save()
    }

    /**
     * Shows the list as the phone's record holds it (what was added, removed or ticked on the phone, in the phone's order) — with the changes made here that the record doesn't show yet kept on top, so a record that was
     * on its way when a change was made can't undo it. Does nothing until the list is shared ([followPhone]).
     */
    @Synchronized
    fun applyRemote(doc: LinkVitamins) {
        if (!shared) return
        val remote = VitaminState.fromWire(doc)
        val now = clock()
        inFlight.entries.removeAll { now - it.value > IN_FLIGHT_MILLIS }
        val remoteItems = remote.added.mapNotNull { it.toCustom() }
        val remoteById = remoteItems.associateBy { it.id }
        var nextItems = remoteItems
        for (key in inFlight.keys.toList()) {
            when {
                key.startsWith("add:") -> {
                    val id = key.removePrefix("add:")
                    val mine = items.firstOrNull { it.id == id }
                    when {
                        mine == null || remoteById[id] == mine -> inFlight.remove(key)
                        remoteById[id] == null -> nextItems = nextItems + mine
                        else -> nextItems = nextItems.map { if (it.id == id) mine else it }
                    }
                }
                key.startsWith("rm:") -> {
                    val id = key.removePrefix("rm:")
                    if (id !in remoteById) inFlight.remove(key) else nextItems = nextItems.filterNot { it.id == id }
                }
            }
        }
        val remoteTaken: Map<Long, Set<String>> = remote.addedTaken.mapKeys { it.key.toEpochDay() }
        var nextTaken = remoteTaken
        for (key in inFlight.keys.toList()) {
            val parts = key.split(":", limit = 3)
            if (parts.size != 3 || (parts[0] != "tick" && parts[0] != "untick")) continue
            val day = parts[1].toLongOrNull() ?: continue
            val dose = parts[2]
            val phoneHas = dose in remoteTaken[day].orEmpty()
            if (parts[0] == "tick") {
                if (phoneHas) inFlight.remove(key) else nextTaken = nextTaken + (day to (nextTaken[day].orEmpty() + dose))
            } else {
                if (!phoneHas) inFlight.remove(key) else nextTaken = (nextTaken[day].orEmpty() - dose).let { left -> if (left.isEmpty()) nextTaken - day else nextTaken + (day to left) }
            }
        }
        problem = null
        if (nextItems != items || nextTaken != taken) {
            items = nextItems
            taken = nextTaken
            save()
        }
    }

    /**
     * Puts in each of the app's starting entries ([STARTERS]: Wellman, the ashwagandha and the clove water) the first time it sees it —
     * on the very first run, or when an update brings a new one — and never again, so removing one makes it stay gone. One the user has already
     * added themselves (the same product) is not added twice. Each is taken from [today], at the time Mimi works out for it (or its own fixed time of day).
     * The same goes for the creatine's "taken with" line ([MORNING_SHOT]): written once, so clearing it stays cleared. A file that still has the FIRST version of that
     * line ([FIRST_SHOT], which had the cayenne and the garlic inside it) gets it swapped for the new one — unless the user changed it, which is left alone.
     */
    @Synchronized
    fun seedOnce(today: LocalDate) {
        val pending = STARTERS.filter { it.name !in starters }
        val shotPending = MORNING_SHOT_MARKER !in starters
        val groupPending = MORNING_SHOT_GROUP_MARKER !in starters
        if (pending.isEmpty() && !shotPending && !groupPending) return
        pending.forEach { product ->
            starters = starters + product.name
            if (items.none { it.product == product.name }) {
                val slots = product.slot?.let { listOf(it) } ?: planSlots(product.contents.map { it.first }, 1, null, BUILT_IN_ROUTINE).slots
                add(product.short, product.toContents(), slots, today, product)
            }
        }
        if (shotPending) {
            val key = noteKey(Supplement.CREATINE)
            val current = alongside[key].orEmpty()
            val firstVersionWritten = FIRST_SHOT_MARKER in starters
            // New file: write it. The first version, never changed: swap it. One the user edited, or cleared after the first version: leave it.
            if (current == FIRST_SHOT || (current.isBlank() && !firstVersionWritten)) alongside = alongside + (key to MORNING_SHOT)
            starters = starters + MORNING_SHOT_MARKER + FIRST_SHOT_MARKER
        }
        if (groupPending) {
            groupMorningShot()
            starters = starters + MORNING_SHOT_GROUP_MARKER
        }
        save()
    }

    /**
     * The one-off tidy of 2026-11-29: the morning shot is ONE group ([Supplement.mix] says what is in it, the same on the phone), so (1) the old hand-written "taken with" line under the creatine (the one this
     * app wrote itself, unchanged) is dropped — the group's own line shows instead; (2) the cayenne powder, which had its own evening row, goes (it is in the shot now); and (3) the chewed clove and the chopped garlic
     * are renamed "Clove" and "Garlic" (their ticks stay: they are kept by id). A line the user wrote themselves is left alone.
     */
    private fun groupMorningShot() {
        val key = noteKey(Supplement.CREATINE)
        if (alongside[key] == MORNING_SHOT || alongside[key] == FIRST_SHOT) alongside = alongside - key
        items.filter { it.product == SupplementProduct.CAYENNE_POWDER.name }.forEach { cayenne ->
            items = items.filter { it.id != cayenne.id }
            taken = taken.mapValues { (_, keys) -> keys.filterNot { it.startsWith("${cayenne.id}#") }.toSet() }.filterValues { it.isNotEmpty() }
            notes = notes - noteKey(cayenne.id)
            alongside = alongside - noteKey(cayenne.id)
        }
        val renames = mapOf(SupplementProduct.CLOVE_CHEWED to ("Chewed clove" to "Clove"), SupplementProduct.CHOPPED_GARLIC to ("Chopped garlic" to "Garlic"))
        items = items.map { item ->
            val rename = renames.entries.firstOrNull { it.key.name == item.product && it.value.first == item.name }?.value
            if (rename != null) item.copy(name = rename.second) else item
        }
    }

    /** Takes one away, with its ticks and its note. */
    @Synchronized
    fun remove(id: String) {
        if (items.none { it.id == id }) return
        items = items.filter { it.id != id }
        taken = taken.mapValues { (_, keys) -> keys.filterNot { it.startsWith("$id#") }.toSet() }.filterValues { it.isNotEmpty() }
        notes = notes - noteKey(id)
        alongside = alongside - noteKey(id)
        save()
        offer(LinkCareCommand("vit.addedRemove", name = id), "rm:$id")
    }

    /** Moves a one-dose supplement to another time of day. */
    @Synchronized
    fun setSlot(id: String, slot: Slot) {
        val item = items.firstOrNull { it.id == id } ?: return
        if (item.doses != 1 || item.slots.first() == slot) return
        items = items.map { if (it.id == id) it.copy(slots = listOf(slot)) else it }
        save()
        items.firstOrNull { it.id == id }?.let { offer(setCommand(it), "add:$id") }
    }

    /** Whether [dose] was ticked as taken on [date]. */
    fun isTaken(date: LocalDate, dose: CustomDose): Boolean = dose.key in taken[date.toEpochDay()].orEmpty()

    /** Every day any dose of the supplement [id] was ticked as taken, oldest first. */
    fun takenDaysOf(id: String): List<LocalDate> =
        taken.filterValues { keys -> keys.any { it.startsWith("$id#") } }.keys.sorted().map(LocalDate::ofEpochDay)

    /** Ticks [dose] as taken on [date], or takes the tick back. */
    @Synchronized
    fun setTaken(date: LocalDate, dose: CustomDose, value: Boolean) {
        val day = date.toEpochDay()
        val now = taken[day].orEmpty()
        val next = if (value) now + dose.key else now - dose.key
        if (next == now) return
        taken = if (next.isEmpty()) taken - day else taken + (day to next)
        save()
        offer(LinkCareCommand("vit.addedTake", day, name = dose.key, flag = value), (if (value) "tick:" else "untick:") + "$day:${dose.key}")
    }

    /** Where [dose] stands on [date], as the built-in ticks do: ticked, planned (today and days to come), or — from the day it was added — not taken once its day has passed. */
    fun stateOf(date: LocalDate, today: LocalDate, dose: CustomDose): DoseState =
        supplementState(date, today, scheduled = dose.supplement.scheduledOn(date), mark = if (isTaken(date, dose)) true else null, tickFrom = dose.supplement.addedOn)

    /** What the supplement under [key] is taken with ("" if nothing). */
    fun alongsideOf(key: String): String = alongside[key].orEmpty()

    /** Keeps what the supplement under [key] is taken with (a blank one is forgotten). */
    @Synchronized
    fun setAlongside(key: String, text: String) {
        val next = if (text.isBlank()) alongside - key else alongside + (key to text)
        if (next == alongside) return
        alongside = next
        save()
    }

    /** The user's note about the supplement under [key] ("" if none). */
    fun note(key: String): String = notes[key].orEmpty()

    /** Keeps the note about the supplement under [key] (a blank one is forgotten). */
    @Synchronized
    fun setNote(key: String, text: String) {
        val next = if (text.isBlank()) notes - key else notes + (key to text)
        if (next == notes) return
        notes = next
        save()
    }

    companion object {
        /** Kept in [MySupplementsFile.starters], one per phone (by its device name), once the list has been handed over to that phone (see [followPhone]). */
        private fun sharedMarker(device: String) = "added:shared:$device"

        /** How long a change made here is held on top of the phone's record before the record is trusted again. */
        private const val IN_FLIGHT_MILLIS = 90_000L

        /** The ready-made products the real app puts in the list by itself, once each (see [seedOnce]). */
        val STARTERS = listOf(SupplementProduct.WELLMAN_ORIGINAL, SupplementProduct.ASHWAGANDHA_KSM66, SupplementProduct.CLOVE_WATER)

        /**
         * The products that stopped being added by hand (2026-11-29: the chewed clove and the garlic): they are supplements of their own now ([Supplement.CLOVE], [Supplement.GARLIC]) that the phone keeps too, begun on
         * the day the entry was added here — see [com.example.a2desktop.data.promoteToSharedSupplements]. They are no longer put in on a first run and no longer offered by the + button.
         */
        val PROMOTED: Map<SupplementProduct, Supplement> = mapOf(SupplementProduct.CLOVE_CHEWED to Supplement.CLOVE, SupplementProduct.CHOPPED_GARLIC to Supplement.GARLIC)

        /**
         * The user's morning shot, as the creatine's line (2026-11-26): the shot is apple cider vinegar, turmeric and creatine. The chopped garlic and the cayenne powder are
         * NOT in it any more — they are their own evening rows ([SupplementProduct.CHOPPED_GARLIC], [SupplementProduct.CAYENNE_POWDER]).
         */
        const val MORNING_SHOT = "Morning shot: apple cider vinegar, turmeric, creatine"

        /** What the line said from 2026-11-24 to 2026-11-26, with the cayenne and the garlic inside it; a file that still has exactly this gets [MORNING_SHOT]. */
        internal const val FIRST_SHOT = "apple cider vinegar shot, turmeric, cayenne powder, chopped garlic"

        /** Kept in [MySupplementsFile.starters] once the first version of the line ([FIRST_SHOT]) has been written. */
        private const val FIRST_SHOT_MARKER = "alongside:creatine-shot"

        /** Kept in [MySupplementsFile.starters] once [MORNING_SHOT] has been dealt with, so it is never written again. */
        private const val MORNING_SHOT_MARKER = "alongside:morning-shot"

        /**
         * Kept in [MySupplementsFile.starters] once the morning shot became ONE group with the cayenne inside it (2026-11-29, see [Supplement.mix]) and the chewed clove and the chopped garlic were
         * renamed "Clove" and "Garlic" — done once, so nothing the user does afterwards is undone.
         */
        private const val MORNING_SHOT_GROUP_MARKER = "group:morning-shot"

        /** What a built-in supplement's note is kept under. */
        fun noteKey(supplement: com.example.a2desktop.logic.Supplement): String = "builtin:${supplement.name}"

        /** What an added supplement's note is kept under. */
        fun noteKey(id: String): String = "custom:$id"

        /** The real file, next to the pairing in `%APPDATA%\a2-desktop`. The first time it is opened, Wellman is put in (see [seedOnce]). */
        fun default(today: LocalDate = LocalDate.now()): CustomSupplementStore =
            CustomSupplementStore(File(File(System.getenv("APPDATA") ?: System.getProperty("user.home"), "a2-desktop"), "my-supplements.json")).also { it.seedOnce(today) }
    }
}

/** The supplement as it travels to the phone (and is kept in its record). */
private fun CustomSupplement.toAddedSupplement() = AddedSupplement(
    id, name, slots.map { it.name }, addedOn, product, contents.map { AddedContent(it.ingredient?.name, it.label, it.daily, it.amountText) },
)

/** The change that gives the phone (adds, or replaces) [item]. */
private fun setCommand(item: CustomSupplement) = LinkCareCommand("vit.addedSet", added = item.toAddedSupplement().toWire())

/** The supplement as this PC works with it, or null for one that has no dose at a time of day this version knows. */
private fun AddedSupplement.toCustom(): CustomSupplement? {
    val slotList = slots.mapNotNull { name -> Slot.entries.firstOrNull { it.name == name } }.ifEmpty { return null }
    return CustomSupplement(
        id = id,
        name = name,
        contents = contents.map { c -> CustomContent(Ingredient.entries.firstOrNull { it.name == c.ingredient }, c.label, c.daily, c.amountText) },
        slots = slotList,
        addedOn = addedOn,
        product = product,
    )
}
