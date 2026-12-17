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

    private class ShortSession(
        private val fail: SessionStage = SessionStage.READY,
        private val interrupted: TransferProgress? = null,
        private val writing: Boolean = true,
        private val targetVersion: Long? = null
    ) : WatchSession {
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
            return listOfNotNull(WatchApp("org.example.clock", "Clock", 1),
                targetVersion?.let { WatchApp("org.example.watch", "Test", it) })
        }
        override fun idle() {
            events += SessionStage.READY
            throw SppIoFailure(false, IOException("closed 01:02:03:04:05:06"))
        }
        override fun install(rpk: RpkPackage, step: (InstallStep) -> Unit, progress: (TransferProgress) -> Unit) {
            events += SessionStage.PREPARE
            step(InstallStep.PREPARE)
            step(InstallStep.TRANSFER)
            interrupted?.let { progress(it) }
            if (fail == SessionStage.TRANSFER) throw SppIoFailure(writing, IOException("broken pipe"))
            step(InstallStep.RESULT)
            if (fail == SessionStage.RESULT) throw SppIoFailure(false, java.io.EOFException())
        }
        override fun close() = Unit
    }

    private fun savedVault() = AuthKeyVault(folder.root, AuthKeyVaultTest.TestKeys()).apply {
        save(watch.id, ByteArray(16) { it.toByte() })
    }

    private fun dropped(written: Int = 3, writing: Boolean = false) = ShortSession(
        SessionStage.TRANSFER, TransferProgress(5, 32768, 0, 3, 2000, written, 0), writing)

    @Test(timeout = 5000) fun twoInterruptedSessionsCanRecoverUnderTheSameConfirmation() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val sessions = listOf(dropped(), dropped(1, writing = true), ShortSession())
        val channels = mutableListOf<Link>()
        val pauses = mutableListOf<Long>()
        PairedConnection(screen, { id, _ ->
            assertEquals(watch.id, id)
            channels.lastOrNull()?.let { assertEquals(1, it.closes) }
            Link(null, sessions[channels.size]).also { channels.add(it) }
        }, savedVault()) { ms ->
            assertEquals(SessionStage.RECOVERING, screen.value.session)
            assertSame(file, screen.value.rpk)
            assertEquals(1, channels.last().closes)
            pauses.add(ms)
        }.execute(InstallRequest(file, watch.id))
        assertEquals(listOf(3000L, 5000L), pauses)
        assertEquals(3, channels.size)
        assertTrue(screen.value.installed)
        for (peer in sessions) {
            assertEquals(listOf(SessionStage.AUTH, SessionStage.LISTING, SessionStage.PREPARE), peer.events.take(3))
            assertEquals(1, peer.events.count { it == SessionStage.PREPARE })
        }
        assertTrue(screen.value.report().contains("Bluetooth đã ghi 3/5 phần · Đồng hồ xác nhận 0/5"))
        assertFalse(screen.value.report().contains(file.sha256))
        assertFalse(screen.value.report().contains(watch.id))
    }

    @Test(timeout = 5000) fun repeatedLossStopsAfterTwoRecoveries() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        var opened = 0
        PairedConnection(screen, { _, _ ->
            check(++opened <= 3)
            Link(null, dropped())
        }, savedVault()) {}.execute(InstallRequest(file, watch.id))
        assertEquals(3, opened)
        assertEquals(RpkAction.INTERRUPTED, screen.value.rpkAction)
        assertFalse(screen.value.installed)
    }

    @Test(timeout = 5000) fun neverReplayPossibleLastPartEvenAtZeroAck() = runBlocking {
        val file = testRpk(folder.root)
        val vault = savedVault()
        val alreadyRetained = ShortSession(SessionStage.TRANSFER,
            TransferProgress(1, 32768, file.size, 3, 2000), writing = false)
        for (session in listOf(dropped(5), dropped(4, writing = true), alreadyRetained)) {
            val screen = state()
            screen.value = screen.value.copy(rpk = file)
            var opened = 0
            PairedConnection(screen, { _, _ -> opened++; Link(null, session) }, vault) {
                fail("May have sent the whole file")
            }.execute(InstallRequest(file, watch.id))
            assertEquals(1, opened)
            assertFalse(screen.value.installed)
            assertEquals(RpkAction.INTERRUPTED, screen.value.rpkAction)
        }
    }

    @Test(timeout = 5000) fun replacingSnapshotDuringBackoffCancelsConfirmation() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val link = Link(null, dropped())
        PairedConnection(screen, { _, _ -> link }, savedVault()) {
            screen.value = screen.value.copy(rpk = testRpk(folder.root))
        }.execute(InstallRequest(file, watch.id))
        assertEquals(1, link.closes)
        assertEquals(1, link.hellos)
        assertFalse(screen.value.installed)
        assertNotNull(screen.value.issue)
    }

    @Test(timeout = 5000) fun targetChangedOnRereadStopsBeforeAnotherInstall() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val second = ShortSession(targetVersion = 1)
        var opened = 0
        PairedConnection(screen, { _, _ -> Link(null, if (++opened == 1) dropped() else second) },
            savedVault()) {}.execute(InstallRequest(file, watch.id))
        assertEquals(listOf(SessionStage.AUTH, SessionStage.LISTING), second.events)
        assertFalse(screen.value.installed)
        assertTrue(screen.value.issue.orEmpty().contains("đã thay đổi"))
    }

    @Test(timeout = 5000) fun stopDuringUploadRecoveryNeverReopensTheSocket() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val link = Link(null, dropped())
        val job = launch {
            PairedConnection(screen, { _, _ -> link }, savedVault()).execute(InstallRequest(file, watch.id))
        }
        screen.first { it.session == SessionStage.RECOVERING }
        job.cancelAndJoin()
        assertEquals(1, link.closes)
        assertEquals(1, link.hellos)
        assertFalse(screen.value.busy)
        assertFalse(screen.value.installed)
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

    @Test fun transientOpenClosesOldSocketBeforeRetryAndStopsOnProtocolFailure() = runBlocking {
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
        }, unusedVault()) { assertEquals(3000L, it) }.execute()
        assertEquals(2, opens)
        assertEquals(0, first.hellos)
        assertEquals(1, second.hellos)
        assertEquals(1, second.closes)
        assertFalse(screen.value.busy)
        assertEquals("L1 unavailable", screen.value.issue)
        assertFalse(screen.value.report().contains(watch.id))
    }

    @Test fun refusalHasABoundedRetryBudgetWithoutSendingAnything() = runBlocking {
        val screen = state()
        val links = mutableListOf<Link>()
        val waits = mutableListOf<Long>()
        PairedConnection(screen, { _, _ ->
            Link(IOException("refused")).also { links.add(it) }
        }, unusedVault()) {
            assertEquals(1, links.last().closes)
            waits.add(it)
        }.execute()
        assertEquals(listOf(3000L, 4000L, 6000L), waits)
        assertEquals(4, links.size)
        assertTrue(links.all { it.hellos == 0 && it.closes == 1 })
        assertNull(screen.value.session)
        assertFalse(screen.value.installed)
        assertFalse(screen.value.ready)
    }

    @Test(timeout = 5000) fun oneConfirmationSurvivesBusyEmptyHelloAndDroppedList() = runBlocking {
        val screen = state()
        val file = testRpk(folder.root)
        screen.value = screen.value.copy(rpk = file)
        val peer = ShortSession()
        val interrupted = object : WatchSession by ShortSession() {
            override fun listApps(): List<WatchApp> = throw SppIoFailure(false, IOException("closed"))
        }
        val links = listOf(Link(IOException("busy")), Link(null), Link(null, interrupted), Link(null, peer))
        var attempts = 0
        PairedConnection(screen, { id, _ ->
            assertEquals(watch.id, id)
            val link = links[attempts++]
            if (attempts == 2) object : SessionLink by link {
                override fun exchange(onSent: () -> Unit): Int = VersionProbe.exchange(
                    byteArrayOf().inputStream(), java.io.ByteArrayOutputStream(), onSent)
            } else link
        }, savedVault()) {
            assertEquals(1, links[attempts - 1].closes)
            assertEquals(attempts + 1, screen.value.connectionAttempt)
        }.execute(InstallRequest(file, watch.id))
        assertEquals(4, attempts)
        assertTrue(links.all { it.closes == 1 })
        assertTrue(screen.value.installed)
        assertEquals(1, peer.events.count { it == SessionStage.PREPARE })
        assertFalse(screen.value.report().contains(watch.id))
    }

    @Test fun permanentErrorsStopOnFirstAttempt() = runBlocking {
        for (error in listOf(BluetoothOff(), NoLongerPaired(), LowEnergyOnly(), SecurityException(),
            VersionProbe.InvalidResponse(), L1Probe.InvalidFrame())) {
            var opens = 0
            PairedConnection(state(), { _, _ -> opens++; throw error }, unusedVault()) {
                fail("Unexpected retry")
            }.execute()
            assertEquals(1, opens)
        }
    }

    @Test(timeout = 5000) fun stopWhileBusyPreventsFurtherAttempts() = runBlocking {
        val screen = state()
        val link = Link(IOException("busy"))
        val job = launch { PairedConnection(screen, { _, _ -> link }, unusedVault()).execute() }
        screen.first { it.retrySeconds > 0 }
        job.cancelAndJoin()
        assertEquals(1, link.closes)
        assertEquals(0, screen.value.retrySeconds)
        assertFalse(screen.value.busy)
    }
}
