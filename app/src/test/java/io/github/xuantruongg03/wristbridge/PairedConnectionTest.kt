package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.*
import java.io.IOException
import javax.crypto.SecretKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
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

    private class Link(val failure: IOException?, val session: WatchSession? = null) : SessionLink {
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
            return session ?: throw WatchFailure("L1 unavailable")
        }
        override fun observe(): Unit = error("No probe timer in an authenticated session")
        override fun close() { closes++ }
    }

    private class ShortSession(private val fail: SessionStage = SessionStage.READY) : WatchSession {
        override val config = L1Probe.Config(32768, 3, null)
        val events = mutableListOf<SessionStage>()
        override fun authenticate(secret: ByteArray) {
            events += SessionStage.AUTH
            check(secret.size == 16)
            if (fail == SessionStage.AUTH) throw WatchFailure("Auth refused")
        }
        override fun listApps(): List<WatchApp> {
            events += SessionStage.LISTING
            if (fail == SessionStage.LISTING) throw WatchFailure("List refused")
            return listOf(WatchApp("org.example.clock", "Clock", 1))
        }
        override fun idle() {
            events += SessionStage.READY
            throw SppIoFailure(false, IOException("closed 01:02:03:04:05:06"))
        }
        override fun install(rpk: RpkPackage, step: (InstallStep) -> Unit, progress: (Int, Int) -> Unit) {
            events += SessionStage.PREPARE
            step(InstallStep.PREPARE)
            step(InstallStep.TRANSFER)
            if (fail == SessionStage.TRANSFER) throw SppIoFailure(true, IOException("broken pipe"))
            step(InstallStep.RESULT)
            if (fail == SessionStage.RESULT) throw SppIoFailure(false, java.io.EOFException())
        }
        override fun close() = Unit
    }

    private fun savedVault() = AuthKeyVault(folder.root, AuthKeyVaultTest.TestKeys()).apply {
        save(watch.id, ByteArray(16) { it.toByte() })
    }

    @Test(timeout = 7000) fun idleReadLossReauthenticatesOnlyOnceAndNeverSendsASelectedFile() = runBlocking {
        val screen = state()
        screen.value = screen.value.copy(rpk = testRpk(folder.root))
        val links = mutableListOf<Link>()
        PairedConnection(screen, { _, _ ->
            check(links.size < 2)
            links.lastOrNull()?.let { assertEquals(1, it.closes) }
            Link(null, ShortSession()).also { links.add(it) }
        }, savedVault()).execute()
        assertEquals(2, links.size)
        for (link in links) {
            assertEquals(1, link.closes)
            assertEquals(listOf(SessionStage.AUTH, SessionStage.LISTING, SessionStage.READY),
                (link.session as ShortSession).events)
        }
        assertEquals(RpkAction.RECONNECT, screen.value.rpkAction)
        assertTrue(screen.value.report().contains("đọc RFCOMM"))
        assertFalse(screen.value.report().contains(watch.id))
    }

    @Test(timeout = 5000) fun confirmFirstSendsImmediatelyThenRefreshesWithoutReplaying() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val session = ShortSession()
        val link = Link(null, session)
        PairedConnection(screen, { _, _ -> link }, savedVault()).execute(InstallRequest(file, watch.id))
        assertEquals(listOf(SessionStage.AUTH, SessionStage.LISTING, SessionStage.PREPARE,
            SessionStage.LISTING, SessionStage.READY), session.events)
        assertEquals(RpkAction.INSTALLED, screen.value.rpkAction)
        assertEquals(1, link.closes)
    }

    @Test(timeout = 5000) fun pickerRemainsActiveOnIdleLossAndSuppressesReconnect() = runBlocking {
        val screen = state()
        screen.value = screen.value.copy(importing = true)
        val link = Link(null, ShortSession())
        PairedConnection(screen, { _, _ -> link }, savedVault()).execute()
        assertEquals(1, link.closes)
        assertFalse(screen.value.busy)
        assertTrue(screen.value.importing)
        assertEquals(SessionStage.READY, screen.value.failedStage)
    }

    @Test(timeout = 5000) fun userStopDuringReconnectDelayClosesOnlyTheFirstSocket() = runBlocking {
        val screen = state()
        val link = Link(null, ShortSession())
        val job = launch { PairedConnection(screen, { _, _ -> link }, savedVault()).execute() }
        screen.first { it.history.any { line -> "Kết nối lại một lần" in line } }
        job.cancelAndJoin()
        assertEquals(1, link.closes)
        assertEquals(1, link.hellos)
        assertFalse(screen.value.busy)
        assertNull(screen.value.issue)
    }

    @Test(timeout = 5000) fun failedAuthenticationListTransferOrResultNeverReplaysConfirmation() = runBlocking {
        val file = testRpk(folder.root)
        val vault = savedVault()
        for (failure in listOf(SessionStage.AUTH, SessionStage.LISTING, SessionStage.TRANSFER, SessionStage.RESULT)) {
            val screen = state()
            screen.value = screen.value.copy(rpk = file)
            val session = ShortSession(failure)
            val link = Link(null, session)
            PairedConnection(screen, { _, _ -> link }, vault).execute(InstallRequest(file, watch.id))
            assertEquals(failure, screen.value.failedStage)
            assertEquals(1, link.closes)
            assertFalse(screen.value.installed)
            assertFalse(checkNotNull(screen.value.rpkAction).canConfirm)
            assertEquals(if (failure in PairedConnection.installing) 1 else 0,
                session.events.count { it == SessionStage.PREPARE })
            if (failure == SessionStage.TRANSFER) assertTrue(screen.value.report().contains("ghi RFCOMM"))
        }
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
