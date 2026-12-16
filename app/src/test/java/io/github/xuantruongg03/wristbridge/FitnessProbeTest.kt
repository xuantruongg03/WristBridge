package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import java.io.EOFException
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class FitnessProbeTest {
    private class Link(val version: Int, val failure: IOException? = null) : L1Link {
        val events = mutableListOf<String>()
        override fun connect() { events.add("open") }
        override fun exchange(onSent: () -> Unit): Int {
            events.add("hello")
            onSent()
            return version
        }
        override fun negotiateL1(): L1Probe.Config {
            events.add("config")
            failure?.let { throw it }
            return L1Probe.Config(512, 4, 2000)
        }
        override fun observe(): Unit = error("Unexpected idle wait")
        override fun close() { events.add("close") }
    }

    private fun run(link: Link): ProbeState = runBlocking {
        val watch = PairedDevice("12:00:00:00:AB:01", "Xiaomi Watch S5 46mm")
        val state = MutableStateFlow(ProbeState(
            devices = Devices(Access.READY, listOf(watch)), selection = watch.id,
            fitness = FitnessSummary(FitnessMatch.PARTIAL), busy = true, keyStatus = KeyStatus.EMPTY
        ))
        SessionProbe(state, { id, _ -> assertEquals(watch.id, id); link }).execute()
        state.value
    }

    @Test fun oneSocketEndsAtL1AndNeverBecomesAnAuthenticatedSession() {
        for (version in 2..3) {
            val link = Link(version)
            val state = run(link)
            assertEquals(listOf("open", "hello", "config", "close"), link.events)
            assertTrue(state.completed)
            assertEquals(version, state.version)
            assertTrue(state.report().contains("Đã nhận cấu hình L1"))
            assertNull(state.issue)
            assertFalse(state.ready)
            assertNull(state.session)
            assertEquals(0, state.heldSeconds)
            assertEquals(KeyStatus.EMPTY, state.keyStatus)
        }
    }

    @Test fun unsupportedVersionDoesNotSendL1() {
        val link = Link(1)
        val state = run(link)
        assertEquals(listOf("open", "hello", "close"), link.events)
        assertFalse(state.completed)
        assertTrue(state.issue!!.contains("Chưa hỗ trợ"))
    }

    @Test fun invalidOrMissingConfigDoesNotReportSuccessOrLeakPeerData() {
        for (error in listOf(L1Probe.InvalidFrame(), EOFException("untrusted peer data"))) {
            val link = Link(3, error)
            val state = run(link)
            assertEquals(listOf("open", "hello", "config", "close"), link.events)
            assertFalse(state.completed)
            assertFalse(state.busy)
            assertTrue(state.issue!!.contains("L1"))
            assertFalse(state.report().contains("untrusted"))
        }
    }
}
