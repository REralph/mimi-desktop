package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.sampleSnapshot
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.link.StoredPairing
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * The screen's refresh loop around the phone link (2026-11-27): opening the app must not trigger anything the loop does later — no extra look at the phone, and
 * "today" must stay whatever the store says (a window that opens already in front is not "the window coming to the front"). This is what the calendar tests caught
 * when the loop first asked for a look as the window opened: it refreshed "today" to the real date and moved every pinned test day.
 */
@OptIn(ExperimentalComposeUiApi::class)
class LinkLoopUiTest {
    private val json = Json { encodeDefaults = true }
    private val pinnedDay = LocalDate.of(2026, 10, 14)

    private class CountingPhone(val answer: LinkResult.Ok) : SnapshotSource {
        var calls = 0
        override fun fetch(address: LinkAddress, pairingKey: String): LinkResult {
            calls++
            return answer
        }
    }

    @Test fun openingTheAppMakesNoExtraLookAtThePhoneAndLeavesTodayAlone() {
        val snapshot = sampleSnapshot(pinnedDay)
        val phone = CountingPhone(LinkResult.Ok(snapshot, json.encodeToString(snapshot)))
        val store = DesktopStore(pinnedDay)
        val storage = LinkStorage(Files.createTempDirectory("a2-loop").toFile()).also { it.savePairing(StoredPairing("192.168.1.23:47321", "ABCD-EFGH-JKLM-NPQR-STUV")) }
        val link = LinkController(store, storage, phone, CoroutineScope(Job()), Dispatchers.Unconfined)
        assertEquals(1, phone.calls, "the look as the app starts")
        val scene = ImageComposeScene(width = 1360, height = 860, density = Density(1f)) { A2Theme { A2App(store, link) } }
        try {
            var time = 0L
            repeat(40) { time += 50_000_000; scene.render(time).close() } // two seconds of the window being open
            assertEquals(1, phone.calls, "opening the window caused no second look at the phone")
            assertEquals(pinnedDay, store.today, "and today was not moved to the real date")
        } finally {
            scene.close()
        }
    }
}
