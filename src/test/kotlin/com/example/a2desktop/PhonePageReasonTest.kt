package com.example.a2desktop

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.link.StoredPairing
import com.example.a2desktop.link.Unreachable
import com.example.a2desktop.theme.A2Theme
import com.example.a2desktop.ui.A2App
import com.example.a2desktop.ui.Page
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job

/**
 * What the Phone page says when the phone cannot be reached (2026-11-27): the advice follows from WHY — asleep, link off on the phone, blocked on this PC — instead of one
 * line for everything. Each is drawn and saved to build/test-shots, and the page must draw without trouble for every kind (with and without a VPN running).
 */
@OptIn(ExperimentalComposeUiApi::class)
class PhonePageReasonTest {
    private class FailingPhone(val why: Unreachable?) : SnapshotSource {
        override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("Couldn't reach the phone at $address.", unreachable = true, why = why)
    }

    private fun shot(name: String, why: Unreachable?, vpn: Boolean) {
        val store = DesktopStore().also { it.loadSampleData() }
        val storage = LinkStorage(Files.createTempDirectory("a2-reason").toFile()).also { it.savePairing(StoredPairing("192.168.0.16:47321", "ABCD-EFGH-JKLM-NPQR-STUV")) }
        val link = LinkController(store, storage, FailingPhone(why), CoroutineScope(Job()), Dispatchers.Unconfined, vpnCheck = { vpn })
        assertEquals(why, link.whyUnreachable, "the controller kept why it failed")
        val scene = ImageComposeScene(width = 1360, height = 860, density = Density(1f)) { A2Theme { A2App(store, link, Page.PHONE) } }
        try {
            var time = 0L
            var image: org.jetbrains.skia.Image? = null
            repeat(10) { time += 50_000_000; image?.close(); image = scene.render(time) }
            val png = image!!.encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)!!.bytes
            assertTrue(png.size > 5_000, "the page drew")
            File("build/test-shots").also { it.mkdirs() }.resolve("phone_reason_$name.png").writeBytes(png)
            image!!.close()
        } finally {
            scene.close()
        }
    }

    @Test fun thePhonePageDrawsForEveryKindOfNotReachable() {
        shot("silent", Unreachable.SILENT, vpn = false)
        shot("refused", Unreachable.REFUSED, vpn = false)
        shot("no_route", Unreachable.NO_ROUTE, vpn = false)
        shot("blocked_vpn", Unreachable.BLOCKED, vpn = true)
        shot("unknown", null, vpn = false)
    }
}
