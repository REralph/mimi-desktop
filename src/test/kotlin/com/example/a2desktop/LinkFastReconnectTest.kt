package com.example.a2desktop

import com.example.a2desktop.data.DesktopStore
import com.example.a2desktop.data.sampleSnapshot
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkController
import com.example.a2desktop.link.LinkCrypto
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.LinkStorage
import com.example.a2desktop.link.LocalSubnet
import com.example.a2desktop.link.PhoneFinder
import com.example.a2desktop.link.SnapshotSource
import com.example.a2desktop.link.StoredPairing
import com.example.a2desktop.link.Unreachable
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Finding the phone again fast and without noise (2026-11-27): the phone's "I'm here" is followed up at once, the looks start quick and ease off, the whole network is
 * searched rarely instead of every few seconds, and what makes the phone unreachable is kept for the Phone page.
 */
class LinkFastReconnectTest {
    private val dir: File = Files.createTempDirectory("a2-fast-link-test").toFile()
    private val json = Json { encodeDefaults = true }
    private val today = LocalDate.of(2026, 11, 27)
    private val key = "ABCD-EFGH-JKLM-NPQR-STUV"
    private val saved = "192.168.1.23:47321"
    private var now = 1_000_000_000L

    @AfterTest fun cleanUp() {
        dir.deleteRecursively()
    }

    private fun ok(): LinkResult.Ok = sampleSnapshot(today).copy(deviceName = "Test Phone").let { LinkResult.Ok(it, json.encodeToString(it)) }

    /** A phone that answers only at the addresses in [answeringAt] and says [why] otherwise. */
    private class Phone(var answeringAt: Set<String> = emptySet(), var why: Unreachable? = Unreachable.SILENT) : SnapshotSource {
        val asked = mutableListOf<String>()
        var onFetch: (LinkAddress) -> Unit = {}
        lateinit var okResult: () -> LinkResult.Ok
        override fun fetch(address: LinkAddress, pairingKey: String): LinkResult {
            asked += address.toString()
            onFetch(address)
            return if (address.toString() in answeringAt) okResult() else LinkResult.Failed("Couldn't reach the phone at $address.", unreachable = true, why = why)
        }
    }

    private class Searches(var count: Int = 0)

    private fun finder(searches: Searches) = PhoneFinder(
        subnets = { searches.count++; listOf(LocalSubnet("192.168.1.5", 24)) },
        ping = { null }, // nobody turns up
        threads = 4,
    )

    private fun rig(phone: Phone, paired: Boolean = true, searches: Searches? = null): LinkController {
        phone.okResult = { ok() }
        val storage = LinkStorage(dir)
        if (paired) storage.savePairing(StoredPairing(saved, key))
        return LinkController(
            DesktopStore(today), storage, phone, CoroutineScope(Job()), Dispatchers.Unconfined,
            finder = searches?.let(::finder), clock = { now }, random = { 0.5 },
        )
    }

    // ---- the phone's hello ----

    @Test fun aHelloFromTheNewAddressIsFollowedUpAtOnceAndTheAddressRemembered() {
        val phone = Phone(answeringAt = setOf("192.168.1.40:47321"))
        val link = rig(phone)
        assertFalse(link.reachable, "the saved address is dead")
        link.phoneAnnounced("192.168.1.40", 47321)
        assertTrue(link.reachable)
        assertEquals("192.168.1.40:47321", link.pairing?.address)
        assertEquals("192.168.1.40:47321", LinkStorage(dir).loadPairing()?.address, "also on disk")
        assertNull(link.error)
        assertEquals(15_000, link.nextLookDelayMillis(), "answering again: back to the ordinary pace")
    }

    @Test fun aHelloThatCannotBeFollowedUpChangesNothingOnScreenOrInTheSchedule() {
        val phone = Phone(answeringAt = setOf(saved))
        val link = rig(phone)
        assertTrue(link.reachable)
        phone.answeringAt = emptySet() // the phone has gone again
        link.phoneAnnounced("192.168.1.99", 47321) // …and a stranger's hello (or the phone's last gasp) comes from somewhere else
        assertTrue(link.reachable, "still shown as connected: one hello that leads nowhere proves nothing")
        assertNull(link.error)
        assertEquals(15_000, link.nextLookDelayMillis())
    }

    @Test fun aHelloNeverStartsASearchOfTheWholeNetwork() {
        val searches = Searches()
        val link = rig(Phone(), searches = searches)
        val before = searches.count
        link.phoneAnnounced("192.168.1.40", 47321)
        assertEquals(before, searches.count, "the hello came from the phone itself: its address is known")
    }

    @Test fun twoHellosFromTheSameAddressWithinAFewSecondsAreOne() {
        val phone = Phone(answeringAt = setOf("192.168.1.40:47321"))
        val link = rig(phone)
        link.phoneAnnounced("192.168.1.40", 47321)
        val after = phone.asked.size
        now += 1_000
        link.phoneAnnounced("192.168.1.40", 47321)
        assertEquals(after, phone.asked.size, "the screen came on in the same second as the Wi-Fi changed")
        now += 3_000
        link.phoneAnnounced("192.168.1.40", 47321)
        assertTrue(phone.asked.size > after, "a few seconds later it is heard again")
    }

    @Test fun aHelloThatArrivesWhileALookIsInProgressIsFollowedUpWhenItEnds() {
        val phone = Phone() // nobody answers at first
        val link = rig(phone)
        assertFalse(link.reachable)
        phone.answeringAt = setOf("192.168.1.40:47321")
        var told = false
        phone.onFetch = { // while this look is running, the phone's hello arrives
            if (!told) { told = true; link.phoneAnnounced("192.168.1.40", 47321) }
        }
        link.refreshQuietly()
        assertTrue(link.reachable, "not lost: it is looked into as soon as the running look is over")
        assertEquals("192.168.1.40:47321", link.pairing?.address)
    }

    @Test fun aHelloWithNoPhonePairedDoesNothing() {
        val phone = Phone(answeringAt = setOf("192.168.1.40:47321"))
        val link = rig(phone, paired = false)
        link.phoneAnnounced("192.168.1.40", 47321)
        assertTrue(phone.asked.isEmpty())
        assertNull(link.pairing)
    }

    @Test fun theKeysAHelloIsCheckedWithComeFromThePairingAndGoWithIt() {
        val link = rig(Phone(answeringAt = setOf(saved)))
        val keys = assertNotNull(link.helloKeys())
        assertEquals(LinkCrypto.keyId(LinkCrypto.deriveKeys(LinkCrypto.normalizePairingKey(key)!!)), LinkCrypto.keyId(keys))
        link.forget()
        assertNull(link.helloKeys())
        assertNull(rig(Phone(), paired = false).helloKeys())
    }

    // ---- when to look ----

    @Test fun theLooksStartQuickWhenThePhoneIsAwayAndEaseOffAsItStaysAway() {
        val link = rig(Phone())
        assertEquals(2_000, link.nextLookDelayMillis(), "the first look, at start, failed")
        link.refreshQuietly()
        assertEquals(3_000, link.nextLookDelayMillis())
        link.refreshQuietly()
        assertEquals(5_000, link.nextLookDelayMillis())
        repeat(5) { link.refreshQuietly() }
        assertEquals(8_000, link.nextLookDelayMillis())
        repeat(40) { link.refreshQuietly() }
        assertTrue(link.nextLookDelayMillis() >= 30_000, "after a while it is every half minute or slower")
    }

    @Test fun whenThePhoneAnswersTheLooksGoBackToFifteenSeconds() {
        val phone = Phone()
        val link = rig(phone)
        repeat(6) { link.refreshQuietly() }
        assertTrue(link.nextLookDelayMillis() > 5_000)
        phone.answeringAt = setOf(saved)
        link.refreshQuietly()
        assertTrue(link.reachable)
        assertEquals(15_000, link.nextLookDelayMillis())
    }

    @Test fun somethingThatSaysLookNowStartsTheLooksQuickAgainAndRapidAsksAreOne() {
        val link = rig(Phone())
        repeat(30) { link.refreshQuietly() }
        assertTrue(link.nextLookDelayMillis() >= 30_000)
        link.nudge("the network changed")
        link.refreshQuietly() // the look that follows the nudge fails
        assertEquals(2_000, link.nextLookDelayMillis(), "…and the looks are quick again")
        link.refreshQuietly()
        assertEquals(3_000, link.nextLookDelayMillis())
        link.nudge("the window came to the front") // within two seconds of the last: the same ask
        assertEquals(3_000, link.nextLookDelayMillis(), "not reset again")
        now += 2_000
        link.nudge("the window came to the front")
        link.refreshQuietly()
        assertEquals(2_000, link.nextLookDelayMillis(), "two seconds later it counts")
    }

    // ---- searching the network ----

    @Test fun theNetworkIsSearchedAtStartThenRarelyInsteadOfEveryFewSeconds() {
        val searches = Searches()
        val link = rig(Phone(), searches = searches)
        assertEquals(1, searches.count, "once as the app opens")
        repeat(10) { link.refreshQuietly() }
        assertEquals(1, searches.count, "ten quiet looks in the same minute search nothing more")
        now += 21_000
        link.refreshQuietly()
        assertEquals(2, searches.count, "after 20 seconds, once more")
        now += 30_000
        link.refreshQuietly()
        assertEquals(2, searches.count, "the next waits a minute")
        now += 31_000
        link.refreshQuietly()
        assertEquals(3, searches.count)
        now += 299_000
        link.refreshQuietly()
        assertEquals(3, searches.count, "then five minutes")
        now += 2_000
        link.refreshQuietly()
        assertEquals(4, searches.count)
    }

    @Test fun aSearchThatIsAskedForIsNeverHeldBack() {
        val searches = Searches()
        val link = rig(Phone(), searches = searches)
        link.syncNow()
        link.syncNow()
        assertEquals(3, searches.count, "the Sync now button always searches")
        link.refreshQuietly()
        assertEquals(3, searches.count)
        link.nudge("the PC woke up")
        link.refreshQuietly()
        assertEquals(4, searches.count, "the network changed, so it is worth searching again at once")
    }

    @Test fun noSearchIsMadeWhileThisPcItselfBlocksTheHomeNetwork() {
        val searches = Searches()
        val link = rig(Phone(why = Unreachable.BLOCKED), searches = searches)
        assertEquals(Unreachable.BLOCKED, link.whyUnreachable)
        link.syncNow()
        link.refreshQuietly()
        assertEquals(0, searches.count, "with a VPN blocking every address there is nothing a search could find")
    }

    @Test fun aSearchOnlyHappensWhenThePhoneCouldNotBeReachedNotWhenItSaidNo() {
        val searches = Searches()
        val refusing = object : SnapshotSource {
            override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("The phone rejected the request — wrong pairing key.")
        }
        val storage = LinkStorage(dir).also { it.savePairing(StoredPairing(saved, key)) }
        val link = LinkController(DesktopStore(today), storage, refusing, CoroutineScope(Job()), Dispatchers.Unconfined, finder = finder(searches), clock = { now }, random = { 0.5 })
        link.refreshQuietly()
        assertEquals(0, searches.count)
    }

    // ---- why ----

    @Test fun whyThePhoneCannotBeReachedIsKeptUntilItAnswers() {
        val phone = Phone(why = Unreachable.REFUSED)
        val link = rig(phone)
        assertEquals(Unreachable.REFUSED, link.whyUnreachable)
        phone.why = Unreachable.SILENT
        link.refreshQuietly()
        assertEquals(Unreachable.SILENT, link.whyUnreachable)
        phone.answeringAt = setOf(saved)
        link.refreshQuietly()
        assertNull(link.whyUnreachable)
        assertTrue(link.reachable)
    }

    @Test fun aPhoneThatAnsweredNoIsNotCalledUnreachable() {
        val refusing = object : SnapshotSource {
            override fun fetch(address: LinkAddress, pairingKey: String) = LinkResult.Failed("The phone rejected the request — wrong pairing key.", why = Unreachable.REFUSED)
        }
        val storage = LinkStorage(dir).also { it.savePairing(StoredPairing(saved, key)) }
        val link = LinkController(DesktopStore(today), storage, refusing, CoroutineScope(Job()), Dispatchers.Unconfined, clock = { now }, random = { 0.5 })
        assertNull(link.whyUnreachable, "it answered, so it is not about the network")
    }
}
