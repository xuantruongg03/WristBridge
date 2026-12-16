package io.github.xuantruongg03.wristbridge

import java.io.IOException
import java.io.EOFException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.async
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
        val failConnect: Boolean = false,
        val connectError: IOException? = null,
        val version: Int = 3,
        val dropEarly: Boolean = false
    ) : ProbeLink {
        val closed = CountDownLatch(1)
        val blocked = CompletableDeferred<Unit>()
        var writes = 0
        var closes = 0
        var observations = 0

        private fun waitUntilClosed() {
            blocked.complete(Unit)
            check(closed.await(4, TimeUnit.SECONDS)) { "Cancellation did not close the link" }
            throw IOException("interrupted")
        }

        override fun connect() {
            connectError?.let { throw it }
            if (failConnect) throw IOException()
            if (blockAt == Phase.OPENING) waitUntilClosed()
        }

        override fun exchange(onSent: () -> Unit): Int {
            writes++
            onSent()
            if (blockAt == Phase.SENT) waitUntilClosed()
            return version
        }

        override fun observe() {
            observations++
            if (dropEarly) throw EOFException("Sensitive remote data")
            waitUntilClosed()
        }

        override fun close() {
            closes++
            closed.countDown()
        }
    }

    @Test fun helloAndObservationUseTheSameChannel() = runBlocking {
        val link = FakeLink()
        val events = mutableListOf<Phase>()
        val opened = mutableListOf<String>()
        val ticks = mutableListOf<Int>()
        val runner = ProbeRunner({ id -> opened.add(id); link }, secondMs = 10)
        val result = async {
            runner.run("test", onVersion = { assertEquals(3, it) }, onSecond = { ticks.add(it) }) {
                events.add(it)
            }
        }
        withTimeout(2000) { link.blocked.await() }
        assertEquals(1L, link.closed.count)
        assertTrue(result.isActive)
        assertEquals(3, result.await())
        assertEquals(listOf(Phase.PREPARING, Phase.OPENING, Phase.CONNECTED, Phase.SENT, Phase.HOLDING), events)
        assertEquals(listOf("test"), opened)
        assertEquals(30, ticks.last())
        assertEquals(1, link.observations)
        assertEquals(1, link.writes)
        assertEquals(1, link.closes)
    }

    @Test fun longerObservationAlsoSendsExactlyOneHello() = runBlocking {
        val link = FakeLink()
        val runner = ProbeRunner({ link }, secondMs = 3)
        var elapsed = 0
        runner.run("test", ProbeOptions(seconds = 60), onSecond = { elapsed = it }) {}
        assertEquals(60, elapsed)
        assertEquals(1, link.writes)
        assertEquals(1, link.observations)
        assertEquals(1, link.closes)
    }

    @Test fun helloIsReadOnlyRegardlessOfReportedVersion() = runBlocking {
        for (v in listOf(1, 2, 3, 4)) {
            val link = FakeLink(version = v)
            val version = ProbeRunner({ link }, secondMs = 2).run("test") {}
            assertEquals(v, version)
            assertEquals(1, link.writes)
            assertEquals(1, link.observations)
            assertEquals(1, link.closes)
        }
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

    @Test fun cancellationClosesAllBlockingStagesExactlyOnce() = runBlocking {
        for (phase in listOf(Phase.OPENING, Phase.SENT, Phase.HOLDING)) {
            val link = FakeLink(phase)
            val job = launch { ProbeRunner({ link }).run("test") {} }
            withTimeout(2000) {
                link.blocked.await()
                job.cancelAndJoin()
            }
            assertTrue(job.isCancelled)
            assertEquals(1, link.closes)
        }
    }

    private fun selected() = MutableStateFlow(
        ProbeState(Devices(Access.READY, listOf(PairedDevice("AA:BB:CC:11:22:33", "PrivateName"))),
            "AA:BB:CC:11:22:33", busy = true)
    )

    @Test fun earlyEofPreservesHelloAndDoesNotClaimSuccessOrLeakDetails() = runBlocking {
        val state = selected()
        val link = FakeLink(dropEarly = true)
        SessionProbe(state, { _, _ -> link }).execute()
        assertEquals(3, state.value.version)
        assertTrue(state.value.issue!!.contains("trước thời hạn"))
        assertFalse(state.value.busy)
        assertFalse(state.value.completed)
        assertEquals(1, link.closes)
        for (secret in listOf("PrivateName", "AA:BB:CC", "Sensitive remote data")) {
            assertFalse(state.value.report().contains(secret))
        }
    }

    @Test fun cancellationIsDistinctFromObservationDeadline() = runBlocking {
        val state = selected()
        val link = FakeLink()
        val job = launch { SessionProbe(state, { _, _ -> link }).execute() }
        withTimeout(2000) { link.blocked.await(); job.cancelAndJoin() }
        assertFalse(state.value.busy)
        assertFalse(state.value.completed)
        assertTrue(state.value.issue!!.contains("dừng"))
        assertEquals(1, link.closes)
    }

    @Test fun onlyObservationDeadlineReportsComplete() = runBlocking {
        val state = selected()
        SessionProbe(state, { _, _ -> FakeLink() }, secondMs = 4).execute()
        assertTrue(state.value.report().contains("RFCOMM tương thích · Chỉ Hello · 30 giây"))
        assertEquals(30, state.value.heldSeconds)
        assertTrue(state.value.completed)
        assertFalse(state.value.busy)
        assertNull(state.value.issue)
    }

    @Test fun failedOpenStopsAfterOneSocket() = runBlocking {
        val state = selected()
        val opened = mutableListOf<String>()
        SessionProbe(state, { id, _ -> opened.add(id); FakeLink(failConnect = true) }).execute()
        assertEquals(listOf(state.value.selection), opened)
        assertFalse(state.value.completed)
        assertNull(state.value.version)
    }

    @Test fun closedDuringOpenNeverStartsHelloOrObservation() = runBlocking {
        val state = selected()
        val link = FakeLink(connectError = IOException("socket closed or timeout, read ret: -1 AA:BB:CC"))
        SessionProbe(state, { _, _ -> link }).execute()
        val report = state.value.report()
        assertTrue(report.contains("Lỗi I/O khi mở RFCOMM sau"))
        assertTrue(report.contains("Chưa gửi Hello · Chưa bắt đầu theo dõi"))
        assertFalse(report.contains("Hết 12 giây"))
        assertFalse(report.contains("AA:BB:CC"))
        assertFalse(report.contains("Thời gian theo dõi thực tế"))
        assertEquals(0, link.writes)
        assertEquals(0, link.observations)
        assertEquals(1, link.closes)
        assertFalse(state.value.completed)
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
