package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import io.github.xuantruongg03.wristbridge.protocol.WatchSession
import java.io.IOException
import javax.crypto.SecretKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PairedConnectionTest {
    @get:Rule val folder = TemporaryFolder()
    private val watch = PairedDevice("01:02:03:04:05:06", "Private name")
    private fun state() = MutableStateFlow(ProbeState(
        devices = Devices(Access.READY, listOf(watch)), selection = watch.id,
        busy = true, keyStatus = KeyStatus.READY, session = SessionStage.CONNECTING
    ))

    private fun unusedVault() = AuthKeyVault(folder.root, object : WrappingKeys {
        override fun find(alias: String): SecretKey = error("Unexpected key access")
        override fun create(alias: String): SecretKey = error("Unexpected key creation")
        override fun delete(alias: String): Unit = error("Unexpected key deletion")
    })

    private class Link(val failure: IOException?) : SessionLink {
        var hellos = 0
        var closes = 0
        override fun connect() { failure?.let { throw it } }
        override fun exchange(onSent: () -> Unit): Int {
            hellos++
            onSent()
            return 3
        }
        override fun startSession(version: Int): WatchSession {
            check(version == 3)
            throw WatchFailure("L1 unavailable")
        }
        override fun observe(): Unit = error("No probe timer in an authenticated session")
        override fun close() { closes++ }
    }

    @Test fun transientOpenClosesOldSocketBeforeOneRetryAndNeverRetriesAfterHello() = runBlocking {
        val screen = state()
        val first = Link(IOException("socket closed or timeout ${watch.id}"))
        val second = Link(null)
        var opens = 0
        PairedConnection(screen, { id, _ ->
            assertEquals(watch.id, id)
            if (++opens == 1) first else {
                assertEquals(1, first.closes)
                second
            }
        }, unusedVault()).execute()
        assertEquals(2, opens)
        assertEquals(0, first.hellos)
        assertEquals(1, second.hellos)
        assertEquals(1, second.closes)
        assertFalse(screen.value.busy)
        assertEquals("L1 unavailable", screen.value.issue)
        assertFalse(screen.value.report().contains(watch.id))
    }

    @Test fun refusalStopsImmediatelyWithoutSendingAnything() = runBlocking {
        val screen = state()
        val link = Link(IOException("refused"))
        PairedConnection(screen, { _, _ -> link }, unusedVault()).execute()
        assertEquals(1, link.closes)
        assertEquals(0, link.hellos)
        assertNull(screen.value.session)
        assertFalse(screen.value.installed)
        assertFalse(screen.value.ready)
    }
}
