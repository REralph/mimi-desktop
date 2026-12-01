package com.example.a2desktop

import com.example.a2desktop.link.LinkSchedule
import com.example.a2desktop.link.LocalSubnet
import com.example.a2desktop.link.NetworkWatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How often the PC looks for the phone, how often it searches the network, and what makes it look again at once (2026-11-27). */
class LinkScheduleTest {
    private fun delay(failures: Int, random: Double = 0.5) = LinkSchedule.nextLookDelayMillis(failures, random)

    @Test fun whileThePhoneAnswersItsDataIsFetchedEveryFifteenSeconds() {
        assertEquals(15_000, delay(0))
        assertEquals(15_000, delay(-3), "a count below nothing is nothing")
    }

    @Test fun afterAFailureTheLooksStartQuickAndEaseOff() {
        val delays = (1..80).map { delay(it) }
        assertEquals(listOf(2_000L, 3_000L, 5_000L), delays.take(3), "a phone that has just been woken answers within seconds")
        assertEquals(List(5) { 8_000L }, delays.subList(3, 8))
        assertEquals(List(12) { 15_000L }, delays.subList(8, 20))
        assertEquals(List(20) { 30_000L }, delays.subList(20, 40))
        assertEquals(List(30) { 60_000L }, delays.subList(40, 70))
        assertEquals(120_000L, delays.last(), "never slower than every two minutes")
        assertTrue(delays.zipWithNext().all { (a, b) -> b >= a }, "the longer the phone stays away, the slower — never faster")
    }

    @Test fun theSpreadIsTwentyPercentEitherWayAndKeptInRange() {
        assertEquals(1_600, delay(1, 0.0))
        assertEquals(2_000, delay(1, 0.5))
        assertEquals(2_400, delay(1, 1.0))
        assertEquals(1_600, delay(1, -4.0))
        assertEquals(2_400, delay(1, 9.0))
        assertEquals(12_000, delay(0, 0.0))
        assertEquals(18_000, delay(0, 1.0))
    }

    @Test fun anHourAwayCostsAFractionOfTheLooksTheOldEightSecondLoopMade() {
        var elapsed = 0L
        var looks = 0
        var failures = 0
        while (elapsed < 3_600_000) {
            failures++
            elapsed += delay(failures)
            looks++
        }
        assertTrue(looks < 100, "looks in the first hour: $looks (it used to be 450)")
        assertTrue(looks > 40, "…but not so few that a phone that comes back is missed for long: $looks")
    }

    @Test fun theWholeNetworkIsSearchedLessAndLessOften() {
        assertEquals(listOf(0L, 20_000L, 60_000L, 300_000L, 900_000L, 1_800_000L, 1_800_000L, 1_800_000L), (0..7).map { LinkSchedule.searchGapMillis(it) })
        assertEquals(0L, LinkSchedule.searchGapMillis(-1))
    }

    // ---- what makes the PC look again at once ----

    private class Net(var networks: List<LocalSubnet>, var now: Long = 1_000_000L, var vpn: Boolean = false)

    private fun watch(net: Net) = NetworkWatch(networks = { net.networks }, clock = { net.now }, vpnActive = { net.vpn })

    private val home = LocalSubnet("192.168.0.15", 24)
    private val other = LocalSubnet("192.168.7.15", 24)

    @Test fun nothingIsNewWhileTheNetworkStaysTheSame() {
        val net = Net(listOf(home))
        val w = watch(net)
        repeat(4) { net.now += 5_000; assertNull(w.poll()) }
    }

    @Test fun aNewAddressOrANetworkThatComesBackIsAReasonToLookAtOnce() {
        val net = Net(listOf(home))
        val w = watch(net)
        assertNull(w.poll())
        net.now += 5_000; net.networks = listOf(other)
        assertEquals("the network changed", w.poll())
        net.now += 5_000
        assertNull(w.poll(), "said once")
        net.now += 5_000; net.networks = emptyList()
        assertNull(w.poll(), "the cable came out: there is nothing to look at yet")
        net.now += 5_000; net.networks = listOf(home)
        assertEquals("the network changed", w.poll(), "…until it comes back")
    }

    @Test fun aLongGapBetweenPollsMeansThePcWasAsleep() {
        val net = Net(listOf(home))
        val w = watch(net)
        assertNull(w.poll())
        net.now += 5_000
        assertNull(w.poll())
        net.now += 20_000
        assertNull(w.poll(), "20 seconds is a slow poll, not a sleep")
        net.now += 20_001
        assertEquals("the PC woke up", w.poll())
        net.now += 5_000
        assertNull(w.poll())
    }

    @Test fun aVpnBeingSwitchedOffIsAReasonToLookAtOnceButSwitchingItOnIsNot() {
        val net = Net(listOf(home), vpn = true)
        val w = watch(net)
        assertNull(w.poll(), "a VPN that was already on when the app opened is not news")
        net.now += 5_000
        assertNull(w.poll())
        net.now += 5_000; net.vpn = false
        assertEquals("the VPN was switched off", w.poll(), "the home network may be reachable again")
        net.now += 5_000
        assertNull(w.poll(), "said once")
        net.now += 5_000; net.vpn = true
        assertNull(w.poll(), "switching it on can only make things worse: nothing to look for")
    }

    @Test fun wakingUpWinsWhenTheNetworkAlsoChanged() {
        val net = Net(listOf(home))
        val w = watch(net)
        w.poll()
        net.now += 600_000; net.networks = listOf(other)
        assertEquals("the PC woke up", w.poll())
    }
}
