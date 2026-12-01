package com.example.a2desktop

import com.example.a2desktop.link.HelloListener
import com.example.a2desktop.link.LinkClient
import com.example.a2desktop.link.LinkCrypto
import com.example.a2desktop.link.LinkAddress
import com.example.a2desktop.link.LinkHello
import com.example.a2desktop.link.LinkResult
import com.example.a2desktop.link.Unreachable
import com.example.a2desktop.link.unreachableWhy
import java.io.IOException
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.NoRouteToHostException
import java.net.ServerSocket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.http.HttpConnectTimeoutException
import java.net.http.HttpTimeoutException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The phone's "I'm here" arriving at the PC (HelloListener), and why a phone that cannot be reached cannot be (Unreachable). */
class HelloListenerTest {
    private val key = LinkCrypto.normalizePairingKey("ABCD-EFGH-JKLM-NPQR-STUV")!!
    private val keys = LinkCrypto.deriveKeys(key)
    private val otherKeys = LinkCrypto.deriveKeys(LinkCrypto.normalizePairingKey("WXYZ-2345-6789-ABCD-EFGH")!!)
    private val now = 1_800_000_000_000L
    private val phone = InetAddress.getByName("192.168.0.16")
    private val heard = CopyOnWriteArrayList<Pair<String, Int>>()
    private val listeners = mutableListOf<HelloListener>()

    @AfterTest fun closeAll() = listeners.forEach { it.close() }

    private fun listener(keys: LinkCrypto.Keys? = this.keys, clock: () -> Long = { now }): HelloListener =
        HelloListener(keys = { keys }, onHello = { host, port -> heard += host to port }, port = 0, clock = clock).also { listeners += it }

    private fun hello(port: Int = 47321, at: Long = now, signedWith: LinkCrypto.Keys = keys) = LinkHello.encode(signedWith, port, at)

    // ---- which messages count ----

    @Test fun aHelloFromThePhoneIsPassedOnWithItsAddressAndPort() {
        assertTrue(listener().handle(hello(47322), phone))
        assertEquals(listOf("192.168.0.16" to 47322), heard.toList())
    }

    @Test fun aHelloSignedWithAnotherKeyOrWhileNothingIsPairedIsIgnored() {
        assertFalse(listener().handle(hello(signedWith = otherKeys), phone))
        assertFalse(listener(keys = null).handle(hello(), phone))
        assertTrue(heard.isEmpty())
    }

    @Test fun aHelloThatIsTooOldOrFromTheFutureIsIgnored() {
        assertFalse(listener().handle(hello(at = now - LinkCrypto.MAX_CLOCK_SKEW_MILLIS - 1), phone))
        assertFalse(listener().handle(hello(at = now + LinkCrypto.MAX_CLOCK_SKEW_MILLIS + 1), phone))
        assertTrue(heard.isEmpty())
    }

    @Test fun aCopyOfAHelloReplayedBySomeoneElseDoesNothing() {
        val l = listener()
        val data = hello()
        assertTrue(l.handle(data, phone))
        assertFalse(l.handle(data, InetAddress.getByName("192.168.0.99")), "the same message again, from anywhere")
        assertEquals(1, heard.size)
    }

    @Test fun onlyHomeNetworkAddressesAreListenedTo() {
        val l = listener()
        assertFalse(l.handle(hello(), InetAddress.getByName("8.8.8.8")))
        assertFalse(l.handle(hello(), InetAddress.getByName("fe80::1")))
        assertTrue(heard.isEmpty())
        assertTrue(l.handle(hello(), InetAddress.getByName("10.0.0.7")))
        assertTrue(l.handle(hello(), InetAddress.getByName("127.0.0.1")))
        assertEquals(2, heard.size)
    }

    @Test fun anythingThatIsNotAHelloIsIgnored() {
        val l = listener()
        listOf(ByteArray(0), "hello".toByteArray(), "GET / HTTP/1.1\r\n\r\n".toByteArray(), ByteArray(400) { 7 }).forEach { assertFalse(l.handle(it, phone)) }
        assertTrue(heard.isEmpty())
    }

    @Test fun aSourceThatFloodsIsCutOffForTheRestOfTheSecond() {
        var t = now
        val l = listener(clock = { t })
        val accepted = (1..25).count { l.handle(hello(), phone) }
        assertEquals(10, accepted, "ten a second from one source, then it is cut off")
        assertTrue(l.handle(hello(), InetAddress.getByName("192.168.0.17")), "another source is unaffected")
        t += 1_000
        assertTrue(l.handle(hello(), phone), "and the next second it is heard again")
    }

    // ---- over a real socket ----

    @Test fun aRealDatagramSentToTheListeningSocketIsHeard() {
        val got = CountDownLatch(1)
        val l = HelloListener(keys = { keys }, onHello = { host, port -> heard += host to port; got.countDown() }, port = 0).also { listeners += it }
        val port = assertNotNull(l.start())
        DatagramSocket().use { socket ->
            val data = LinkHello.encode(keys, 47399, System.currentTimeMillis())
            socket.send(DatagramPacket(data, data.size, InetAddress.getByName("127.0.0.1"), port))
        }
        assertTrue(got.await(5, TimeUnit.SECONDS), "the hello arrived")
        assertEquals("127.0.0.1" to 47399, heard.single())
    }

    @Test fun aSecondListenerOnTheSamePortCannotStartAndSaysSo() {
        val first = HelloListener(keys = { keys }, onHello = { _, _ -> }, port = 0).also { listeners += it }
        val port = assertNotNull(first.start())
        val second = HelloListener(keys = { keys }, onHello = { _, _ -> }, port = port).also { listeners += it }
        assertNull(second.start(), "the port is taken, so there is no listening here — and nothing breaks")
    }

    @Test fun aClosedListenerStopsHearing() {
        val l = HelloListener(keys = { keys }, onHello = { host, port -> heard += host to port }, port = 0).also { listeners += it }
        val port = assertNotNull(l.start())
        l.close()
        DatagramSocket().use { socket ->
            val data = LinkHello.encode(keys, 47399, System.currentTimeMillis())
            socket.send(DatagramPacket(data, data.size, InetAddress.getByName("127.0.0.1"), port))
        }
        Thread.sleep(300)
        assertTrue(heard.isEmpty())
    }

    // ---- why a phone cannot be reached ----

    @Test fun aSilentPhoneARefusingOneAndNoWayThereAreToldApart() {
        assertEquals(Unreachable.SILENT, unreachableWhy(HttpConnectTimeoutException("HTTP connect timed out")))
        assertEquals(Unreachable.SILENT, unreachableWhy(HttpTimeoutException("request timed out")))
        assertEquals(Unreachable.SILENT, unreachableWhy(SocketTimeoutException("Read timed out")))
        assertEquals(Unreachable.SILENT, unreachableWhy(ConnectException("Connection timed out: connect")))
        assertEquals(Unreachable.REFUSED, unreachableWhy(ConnectException("Connection refused: no further information")))
        assertEquals(Unreachable.REFUSED, unreachableWhy(ConnectException()), "a connection error with no words is a refusal")
        assertEquals(Unreachable.NO_ROUTE, unreachableWhy(NoRouteToHostException("No route to host: connect")))
        assertEquals(Unreachable.NO_ROUTE, unreachableWhy(ConnectException("Network is unreachable: connect")))
        assertEquals(Unreachable.OTHER, unreachableWhy(IOException("boom")))
        assertEquals(Unreachable.REFUSED, unreachableWhy(IOException("wrapped", ConnectException("Connection refused"))))
    }

    @Test fun theChainsJavaReallyGivesForTheThreeCasesAreToldApart() {
        // Captured on this PC (jshell, JDK 17, HttpClient): a refused connection (nothing listening), one Windows blocked at once (the VPN up), one nobody answered.
        val refused = ConnectException().apply { initCause(ConnectException().apply { initCause(java.nio.channels.ClosedChannelException()) }) }
        val blocked = ConnectException("Permission denied: getsockopt").apply { initCause(ConnectException("Permission denied: getsockopt").apply { initCause(SocketException("Permission denied: getsockopt")) }) }
        val silent = HttpConnectTimeoutException("HTTP connect timed out").apply { initCause(ConnectException("HTTP connect timed out")) }
        assertEquals(Unreachable.REFUSED, unreachableWhy(refused))
        assertEquals(Unreachable.BLOCKED, unreachableWhy(blocked), "a block on this PC is not the phone's link being off")
        assertEquals(Unreachable.SILENT, unreachableWhy(silent))
        assertEquals(Unreachable.BLOCKED, unreachableWhy(SocketException("An attempt was made to access a socket in a way forbidden by its access permissions")))
    }

    @Test fun aRealRefusedConnectionIsReportedAsRefusedAndASilentOneAsNeither() {
        val closed = ServerSocket(0).use { it.localPort } // a port nobody listens on
        val result = LinkClient().fetch(LinkAddress("127.0.0.1", closed), key)
        assertTrue(result is LinkResult.Failed && result.unreachable, "unreachable: $result")
        assertEquals(Unreachable.REFUSED, (result as LinkResult.Failed).why)
    }

    @Test fun everyReasonThePhonePageGivesSaysWhatToDo() {
        assertTrue("asleep" in Unreachable.SILENT.hint && "Opening Mimi on the phone" in Unreachable.SILENT.hint)
        assertTrue("Keep it on" in Unreachable.REFUSED.hint && "Desktop link" in Unreachable.REFUSED.hint)
        assertTrue("same network" in Unreachable.NO_ROUTE.hint)
        assertTrue("VPN" in Unreachable.BLOCKED.hint && "firewall" in Unreachable.BLOCKED.hint)
        assertEquals("", Unreachable.OTHER.hint, "an unknown cause gets the page's general advice instead")
    }
}
