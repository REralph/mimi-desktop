package com.example.a2desktop.link

import com.example.a2desktop.diag.AppLog
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress

/**
 * Listens for the phone's "I'm here" (see [LinkHello]) on UDP port [LINK_HELLO_PORT] (2026-11-27). The phone sends one whenever it wakes up, joins the Wi-Fi, opens Mimi
 * or runs its regular check-in; [onHello] is then told the address the message came from and the port of the phone's link server, and the PC asks the phone for its
 * data at once — instead of knocking on a phone that may be asleep, and long before its own schedule would have looked.
 *
 * Only a hello signed with this PC's pairing key counts ([keys] gives the derived keys, or null while there is no pairing), only from a home-network address, and a
 * message that has been heard before (the same nonce) is ignored, so a copy replayed by someone on the Wi-Fi does nothing; a source that sends a flood is cut off
 * for the rest of the second. The sender's address is never written down. If the port is already taken (a second copy of Mimi) there is simply no listening here and
 * the PC finds the phone by looking, as it always did.
 */
class HelloListener(
    private val keys: () -> LinkCrypto.Keys?,
    private val onHello: (host: String, port: Int) -> Unit,
    private val port: Int = LINK_HELLO_PORT,
    private val clock: () -> Long = System::currentTimeMillis,
) : AutoCloseable {
    @Volatile private var socket: DatagramSocket? = null
    private val seen = LinkedHashMap<String, Long>() // nonce -> when heard
    private val perSource = HashMap<String, Pair<Long, Int>>() // host -> (start of the second, how many in it)

    /** Starts listening; returns the port bound, or null if it could not be (the port is taken). */
    @Synchronized
    fun start(): Int? {
        if (socket != null) return socket?.localPort
        val fresh = DatagramSocket(null as java.net.SocketAddress?)
        val bound = try {
            fresh.also { it.bind(InetSocketAddress(port)) }
        } catch (e: Exception) {
            runCatching { fresh.close() } // never leave a half-made socket behind
            AppLog.warn("link", "hello listener could not start", "why" to (e::class.simpleName ?: "error"))
            return null
        }
        socket = bound
        Thread({ listen(bound) }, "mimi-hello").apply { isDaemon = true }.start()
        AppLog.info("link", "hello listener started")
        return bound.localPort
    }

    private fun listen(bound: DatagramSocket) {
        val buffer = ByteArray(512)
        while (!bound.isClosed) {
            val packet = DatagramPacket(buffer, buffer.size)
            try {
                bound.receive(packet)
            } catch (_: Exception) {
                if (bound.isClosed) return
                try { Thread.sleep(200) } catch (_: InterruptedException) { return } // never a busy loop on a repeating error
                continue
            }
            runCatching { handle(packet.data.copyOf(packet.length), packet.address) }
        }
    }

    /** One datagram that arrived from [from]: true if it was a good hello (and [onHello] has been told). */
    @Synchronized
    internal fun handle(data: ByteArray, from: InetAddress): Boolean {
        if (from !is Inet4Address || !(from.isSiteLocalAddress || from.isLinkLocalAddress || from.isLoopbackAddress)) return false
        val host = from.hostAddress ?: return false
        val now = clock()

        // At most a few datagrams a second from any one source, whatever they hold.
        val (second, count) = perSource[host]?.takeIf { now - it.first in 0 until 1_000 } ?: (now to 0)
        perSource[host] = second to count + 1
        if (count + 1 > MAX_PER_SECOND) return false
        if (perSource.size > 64) perSource.entries.removeAll { now - it.value.first !in 0 until 1_000 }

        val nonce = LinkHello.nonceOf(data) ?: return false
        seen.entries.removeAll { now - it.value > 2 * LinkCrypto.MAX_CLOCK_SKEW_MILLIS }
        if (nonce in seen) return false
        val k = keys() ?: return false
        val hello = LinkHello.decode(k, data, now) ?: return false
        seen[nonce] = now
        onHello(host, hello.port)
        return true
    }

    override fun close() {
        runCatching { socket?.close() }
        socket = null
    }

    companion object {
        private const val MAX_PER_SECOND = 10
    }
}
