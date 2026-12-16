package io.github.xuantruongg03.wristbridge

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class ProbeRunnerTest {
    private class FakeLink(
        val blockAt: Phase? = null,
        val failConnect: Boolean = false
    ) : ProbeLink {
        val closed = CountDownLatch(1)
        val blocked = CompletableDeferred<Unit>()
        var writes = 0

        private fun waitUntilClosed() {
            blocked.complete(Unit)
            check(closed.await(4, TimeUnit.SECONDS)) { "Cancellation did not close the link" }
            throw IOException("interrupted")
        }

        override fun connect() {
            if (failConnect) throw IOException()
            if (blockAt == Phase.OPENING) waitUntilClosed()
        }

        override fun exchange(onSent: () -> Unit): Int {
            writes++
            onSent()
            if (blockAt == Phase.SENT) waitUntilClosed()
            return 2
        }

        override fun close() = closed.countDown()
    }

    @Test fun closesBeforeReportingVersion() = runBlocking {
        val link = FakeLink()
        val events = mutableListOf<Phase>()
        val result = ProbeRunner({ link }).run("test") { events.add(it) }
        assertEquals(listOf(Phase.PREPARING, Phase.OPENING, Phase.CONNECTED, Phase.SENT), events)
        assertEquals(2, result)
        assertEquals(1, link.writes)
        assertEquals(0L, link.closed.count)
    }

    @Test fun failedConnectNeverWrites() {
        val link = FakeLink(failConnect = true)
        assertThrows(IOException::class.java) {
            runBlocking { ProbeRunner({ link }).run("test") {} }
        }
        assertEquals(0, link.writes)
        assertEquals(0L, link.closed.count)
    }

    @Test fun timeoutClosesBlockedConnectAndRead() {
        for (at in listOf(Phase.OPENING, Phase.SENT)) {
            val link = FakeLink(at)
            assertThrows(TimeoutCancellationException::class.java) {
                runBlocking {
                    ProbeRunner({ link }, connectMs = 200, replyMs = 200).run("test") {}
                }
            }
            assertEquals(0L, link.closed.count)
        }
    }

    @Test fun cancellationWakesReader() = runBlocking {
        val link = FakeLink(Phase.SENT)
        val job = launch { ProbeRunner({ link }).run("test") {} }
        withTimeout(2000) {
            link.blocked.await()
            job.cancelAndJoin()
        }
        assertEquals(0L, link.closed.count)
    }

    @Test fun socketCreationIsSeparateFromFailedConnect() {
        val events = mutableListOf<Phase>()
        assertThrows(IOException::class.java) {
            runBlocking { ProbeRunner({ throw IOException() }).run("test") { events.add(it) } }
        }
        assertEquals(listOf(Phase.PREPARING), events)
    }

    @Test fun errorDetailsNeverEchoIdentifiers() {
        val address = "00:11:22:33:44:55"
        for (detail in listOf("closed or timeout", "refused", "busy", "SDP failed", "timed out", "other")) {
            val message = connectionFailure(IOException("$detail $address"))
            assertFalse(message.contains(address))
        }
        assertTrue(connectionFailure(IOException("connection refused")).contains("từ chối"))
        assertTrue(connectionFailure(IOException("busy")).contains("bận"))
    }

    @Test fun reportExcludesDeviceNameAndAddress() {
        val device = PairedDevice("00:11:22:33:44:55", "CustomName")
        val report = ProbeState(Devices(Access.READY, listOf(device)), device.id).report()
        assertFalse(report.contains(device.name))
        assertFalse(report.contains(device.id))
    }
}
