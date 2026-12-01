package com.example.a2desktop.link

// The phone's "I'm here" message to the PC (2026-11-27), so the two find each other FAST instead of the PC knocking on a phone that may be asleep. The PC listens on UDP port LINK_HELLO_PORT; whenever
// the phone wakes up, joins the Wi-Fi, opens Mimi, or runs its regular check-in, it sends one short signed datagram there. The PC answers by asking the phone for its data at once, at the address the
// message came from — which is also how the PC learns the phone's new address after the router gave it a different one. Pure JVM (no Android APIs) and an identical copy of the desktop's LinkHello
// (only the package line differs; the interop test fails if they drift).
//
// The message says nothing secret and nothing that identifies the phone from one message to the next (the time and the random nonce are fresh each time, and there is no key fingerprint in it); what
// makes it believable is the signature, made with the pairing key — so a stranger on the Wi-Fi can neither pretend to be the phone nor find out whose phone it is. A hello that is too old or too new
// (the PCs and phones clocks may differ by LinkCrypto.MAX_CLOCK_SKEW_MILLIS), signed with another key, or not a hello at all, is simply ignored.

/** The UDP port the PC listens on for the phone's hello (just below the phone's own TCP ports, which start at LINK_DEFAULT_PORT). */
const val LINK_HELLO_PORT = 47320

object LinkHello {
    private const val MAGIC = "A2HELLO1"

    /** A hello is one short line; anything bigger is not one. */
    const val MAX_DATAGRAM_BYTES = 256

    /** What a good hello says: the TCP port the phone's link server is on, and when the phone made the message. */
    class Hello(val port: Int, val timeMillis: Long)

    // The method and path that go into the signature (the port is part of the signed text, so it can't be changed on the way).
    private const val SIGN_METHOD = "HELLO"
    private fun signPath(port: Int) = "/v1/hello/$port"

    /** The datagram the phone sends: "A2HELLO1 <port> <time> <nonce> <signature>" in plain ASCII. */
    fun encode(keys: LinkCrypto.Keys, port: Int, timeMillis: Long, nonce: String = LinkCrypto.newNonce()): ByteArray {
        val signature = LinkCrypto.sign(keys, SIGN_METHOD, signPath(port), timeMillis, nonce)
        return "$MAGIC $port $timeMillis $nonce $signature".toByteArray(Charsets.US_ASCII)
    }

    /** The nonce of a datagram that looks like a hello, or null — so a listener can drop a repeated one without checking its signature. */
    fun nonceOf(data: ByteArray): String? = parts(data)?.get(3)

    /**
     * What [data] says, if it is a hello signed with [keys] and made within the allowed clock difference of [nowMillis]; null for anything else
     * (not a hello, signed with another key, too old, from the future, or with a port that is not a port).
     */
    fun decode(keys: LinkCrypto.Keys, data: ByteArray, nowMillis: Long): Hello? {
        val fields = parts(data) ?: return null
        val port = fields[1].toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        val time = fields[2].toLongOrNull() ?: return null
        if (kotlin.math.abs(nowMillis - time) > LinkCrypto.MAX_CLOCK_SKEW_MILLIS) return null
        if (!LinkCrypto.verify(keys, SIGN_METHOD, signPath(port), time, fields[3], fields[4])) return null
        return Hello(port, time)
    }

    // The five space-separated fields of a datagram that has the right shape, else null.
    private fun parts(data: ByteArray): List<String>? {
        if (data.isEmpty() || data.size > MAX_DATAGRAM_BYTES) return null
        val fields = String(data, Charsets.US_ASCII).trim().split(' ')
        if (fields.size != 5 || fields[0] != MAGIC) return null
        if (fields[3].length != 32 || fields[3].any { it !in '0'..'9' && it !in 'a'..'f' }) return null
        return fields
    }
}
