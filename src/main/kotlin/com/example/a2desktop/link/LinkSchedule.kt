package com.example.a2desktop.link

// How often the PC looks for the phone, and how often it searches the whole home network for it (2026-11-27). Before this the PC looked every 8 seconds for as long as the phone was away — for
// hours — and each look could end in a search that asked every device on the network (about 250 connections) whether it was the phone. Now the looks start quick (a phone that has just
// been woken, or a network that has just come back, answers within seconds), then ease off the longer the phone stays away, and the network search is rare. Plain numbers, unit-tested.
// The phone does the other half of the work: it tells the PC when it wakes up or joins the Wi-Fi (LinkHello), and that makes the PC look at once whatever this schedule says.

object LinkSchedule {
    /** While the phone answers, its data is fetched this often. */
    const val ANSWERING_MILLIS = 15_000L

    /**
     * The pause before the next quiet look at the phone. [failures] is how many looks in a row found the phone not answering (0 = the last one worked);
     * [random] is a number from 0 to 1 that spreads each pause by 20% either way, so the looks never fall into step with anything else (the phone's own
     * check-ins, say). About 10 seconds in total over the first three failures, a minute over the first eight, then slower and slower, and never slower than every two minutes.
     */
    fun nextLookDelayMillis(failures: Int, random: Double): Long {
        val base = when {
            failures <= 0 -> ANSWERING_MILLIS
            failures == 1 -> 2_000L
            failures == 2 -> 3_000L
            failures == 3 -> 5_000L
            failures <= 8 -> 8_000L
            failures <= 20 -> 15_000L
            failures <= 40 -> 30_000L
            failures <= 70 -> 60_000L
            else -> 120_000L
        }
        return (base * (0.8 + 0.4 * random.coerceIn(0.0, 1.0))).toLong()
    }

    // After a search of the whole network that finds nothing, the next one waits this long: the first search is at once, then after 20 seconds, 1 minute,
    // 5 minutes, 15 minutes, and every half hour from then on. A search that is asked for — "Sync now", a hello, the PC's network changing, the PC waking
    // up — is never held back, and starts the list again.
    private val SCAN_GAPS = longArrayOf(0, 20_000, 60_000, 300_000, 900_000, 1_800_000)

    /** How long after one search of the network that found nothing the next may begin; [searchesSoFar] counts the ones since the phone last answered. */
    fun searchGapMillis(searchesSoFar: Int): Long = SCAN_GAPS[searchesSoFar.coerceIn(0, SCAN_GAPS.lastIndex)]
}
