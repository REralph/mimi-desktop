package com.example.a2desktop.link

/**
 * Notices the things that make a phone that was unreachable worth looking for again straight away (2026-11-27): this PC's network changing (the cable or Wi-Fi came
 * back, or it got a new address), this PC waking up from sleep, and a VPN being switched OFF (while it is on it can stop the PC reaching anything on the home network
 * — even the router — so the moment it goes is the moment the phone may be there again). [poll] is called every few seconds — it only reads the list of network
 * adapters, which costs nothing — and says why a look is due now, or null. The screen's refresh loop turns that into [LinkController.nudge].
 */
class NetworkWatch(
    private val networks: () -> List<LocalSubnet> = LocalNetworks::current,
    private val clock: () -> Long = System::currentTimeMillis,
    /** A gap between two polls longer than this means the PC was asleep (or frozen) in between. */
    private val sleepGapMillis: Long = 20_000,
    /** True while a VPN adapter is up on this PC. */
    private val vpnActive: () -> Boolean = LocalNetworks::vpnActive,
) {
    private var last: Set<LocalSubnet>? = null
    private var lastVpn: Boolean? = null
    private var lastPollAt = clock()

    /** "the PC woke up", "the network changed", "the VPN was switched off", or null if nothing is new. */
    fun poll(): String? {
        val now = clock()
        val gap = now - lastPollAt
        lastPollAt = now
        val current = networks().toSet()
        val before = last
        last = current
        val vpn = vpnActive()
        val vpnBefore = lastVpn
        lastVpn = vpn
        return when {
            gap > sleepGapMillis -> "the PC woke up"
            before != null && before != current && current.isNotEmpty() -> "the network changed"
            vpnBefore == true && !vpn -> "the VPN was switched off"
            else -> null
        }
    }
}
