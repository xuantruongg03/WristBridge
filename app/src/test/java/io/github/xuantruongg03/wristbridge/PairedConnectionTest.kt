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
        private val targetVersion: Long? = null,
        private val resultFailure: IOException = SppIoFailure(false, java.io.EOFException())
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
            if (fail == SessionStage.RESULT) throw resultFailure
        }
        override fun close() = Unit
    }

    @Test(timeout = 20000) fun companionInstallsOnlyWhenMissingOrOlderAndClosesTheChannel() = runBlocking {
        val asset = java.io.File("src/main/assets", BundledKit.ASSET)
        asset.inputStream().use { BundledKit.stage(it, folder.root) }.use { file ->
            assertEquals(BundledKit.PACKAGE, file.packageName)
            assertEquals(BundledKit.CODE, file.versionCode)
            assertEquals(BundledKit.DIGEST, file.sha256)
            for (code in listOf(null, BundledKit.CODE - 1, BundledKit.CODE, BundledKit.CODE + 1, 0L)) {
                val session = ShortSession()
                val peer = object : WatchSession by session {
                    override fun listApps(): List<WatchApp> = listOfNotNull(
                        WatchApp("com.wristnova.app", "WristNova", 8),
                        code?.let { WatchApp(BundledKit.PACKAGE, "WristKit", it) })
                }
                val screen = state()
                screen.value = screen.value.copy(rpk = file)
                val channel = Link(null, peer)
                PairedConnection(screen, { _, _ -> channel }, savedVault())
                    .execute(InstallRequest(file, watch.id))
                assertEquals(if (code == null || code == BundledKit.CODE - 1) 1 else 0,
                    session.events.count { it == SessionStage.PREPARE })
                assertEquals(code != 0L, screen.value.installed)
                assertEquals(1, channel.closes)
                assertFalse(screen.value.busy)
                assertNull(screen.value.session)
            }
        }
    }

    @Test fun companionRejectsAmbiguousListsAndUnpinnedAssets() {
        val app = WatchApp(BundledKit.PACKAGE, "WristKit", 14)
        assertEquals(BundledKit.Action.UNKNOWN, BundledKit.decide(listOf(app, app)))
        val bytes = java.io.File("src/main/assets", BundledKit.ASSET).readBytes()
        bytes[0] = 0
        assertThrows(WatchFailure::class.java) { BundledKit.stage(bytes.inputStream(), folder.root) }
        assertTrue(folder.root.listFiles().orEmpty().none { it.name.startsWith("rpk-") })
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
        val fullyWritten = dropped(5)
        for (session in listOf(fullyWritten, dropped(4, writing = true), alreadyRetained)) {
            val screen = state()
            screen.value = screen.value.copy(rpk = file)
            var opened = 0
            PairedConnection(screen, { _, _ -> opened++; Link(null, session) }, vault) {}.execute(InstallRequest(file, watch.id))
            assertEquals(if (session === fullyWritten) 2 else 1, opened)
            assertEquals(1, session.events.count { it == SessionStage.PREPARE })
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
        assertNull(screen.value.issue)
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

    @Test(timeout = 5000) fun failedAuthenticationListOrTransferNeverReplaysConfirmation() = runBlocking {
        val file = testRpk(folder.root)
        val vault = savedVault()
        for (failure in listOf(SessionStage.AUTH, SessionStage.LISTING, SessionStage.TRANSFER)) {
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

    @Test(timeout = 5000) fun missingResultRechecksOnlyListsAndWaitsForWatchToPublishNewVersion() = runBlocking {
        val file = testRpk(folder.root, 2)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val upload = ShortSession(SessionStage.RESULT, TransferProgress(45, 12288, 0, 3, 6000, 45, 45),
            targetVersion = 1)
        val reader = ShortSession(targetVersion = 1)
        val delayed = object : WatchSession by reader {
            var lists = 0
            override fun listApps(): List<WatchApp> {
                val old = reader.listApps()
                return if (++lists < 3) old else listOf(WatchApp(file.packageName, "Test", 2))
            }
        }
        val links = listOf(Link(null, upload), Link(null, delayed))
        var opened = 0
        val delays = mutableListOf<Long>()
        PairedConnection(screen, { id, _ ->
            assertEquals(watch.id, id)
            if (opened > 0) assertEquals(1, links.first().closes)
            links[opened++]
        }, savedVault()) { ms ->
            assertEquals(RpkAction.VERIFYING, screen.value.rpkAction)
            assertEquals(1, links.first().closes)
            delays.add(ms)
        }.execute(InstallRequest(file, watch.id))
        assertEquals(listOf(5000L, 6000L, 10000L), delays)
        assertEquals(2, opened)
        assertTrue(links.all { it.closes == 1 })
        assertEquals(1, upload.events.count { it == SessionStage.PREPARE })
        assertEquals(listOf(SessionStage.AUTH) + List(3) { SessionStage.LISTING }, reader.events)
        assertEquals(2L, screen.value.apps.single().versionCode)
        assertEquals(RpkAction.INSTALLED, screen.value.rpkAction)
        assertNull(screen.value.issue)
        assertFalse(screen.value.busy)
        assertFalse(screen.value.report().contains(file.packageName))
    }

    @Test(timeout = 5000) fun timeoutOrSessionEndCanVerifyFreshInstallButRefusalIsFinal() = runBlocking {
        val file = testRpk(folder.root)
        val vault = savedVault()
        for (error in listOf(java.net.SocketTimeoutException(), L1Probe.SessionEnded(),
                WatchFailure("Rejected"), L1Probe.InvalidFrame())) {
            val screen = state()
            screen.value = screen.value.copy(rpk = file)
            val upload = ShortSession(SessionStage.RESULT, resultFailure = error)
            val check = ShortSession(targetVersion = file.versionCode)
            var opens = 0
            PairedConnection(screen, { _, _ -> Link(null, if (opens++ == 0) upload else check) }, vault) {}
                .execute(InstallRequest(file, watch.id))
            val verify = error is java.net.SocketTimeoutException || error is L1Probe.SessionEnded
            assertEquals(if (verify) 2 else 1, opens)
            assertEquals(verify, screen.value.installed)
            assertFalse(SessionStage.PREPARE in check.events)
            if (error is WatchFailure) assertTrue(screen.value.issue.orEmpty().contains("Rejected"))
        }
    }

    @Test(timeout = 5000) fun sameOrUnknownVersionStaleListAndAuthRefusalAreNotProofOfInstall() = runBlocking {
        val file = testRpk(folder.root)
        val vault = savedVault()
        for ((before, after) in listOf(1L to 1L, 0L to 1L, null to 0L, null to null, null to 2L, null to -1L)) {
            val screen = state()
            screen.value = screen.value.copy(rpk = file)
            val upload = ShortSession(SessionStage.RESULT, targetVersion = before)
            val check = ShortSession(if (after == -1L) SessionStage.AUTH else SessionStage.READY, targetVersion = after)
            var opens = 0
            PairedConnection(screen, { _, _ -> Link(null, if (opens++ == 0) upload else check) }, vault) {}
                .execute(InstallRequest(file, watch.id))
            assertEquals(2, opens)
            assertEquals(SessionStage.RESULT, screen.value.failedStage)
            assertEquals(RpkAction.INTERRUPTED, screen.value.rpkAction)
            assertFalse(screen.value.installed)
            assertFalse(SessionStage.PREPARE in check.events)
            assertEquals(0, screen.value.verificationRound)
            if (before == 1L) assertTrue(screen.value.issue.orEmpty().contains("cài lại"))
        }
    }

    @Test(timeout = 5000) fun readbackLosesSocketAgainAndOnlyReadsAppsOnReplacement() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val upload = ShortSession(SessionStage.RESULT)
        val stale = ShortSession()
        val idleReached = kotlinx.coroutines.CompletableDeferred<Unit>()
        val dropping = object : WatchSession by stale {
            override fun idle() {
                idleReached.complete(Unit)
                stale.idle()
            }
        }
        val fresh = ShortSession(targetVersion = file.versionCode)
        val links = listOf(Link(null, upload), Link(null, dropping), Link(null, fresh))
        var opened = 0
        PairedConnection(screen, { _, _ ->
            if (opened > 0) assertEquals(1, links[opened - 1].closes)
            links[opened++]
        }, savedVault()) { if (it == 6000L) idleReached.await() }
            .execute(InstallRequest(file, watch.id))
        assertEquals(3, opened)
        assertEquals(listOf(SessionStage.AUTH, SessionStage.LISTING, SessionStage.READY), stale.events)
        assertEquals(listOf(SessionStage.AUTH, SessionStage.LISTING), fresh.events)
        assertTrue(links.all { it.closes == 1 })
        assertTrue(screen.value.installed)
        assertNull(screen.value.issue)
    }

    @Test(timeout = 5000) fun changedSelectionDuringReadbackNeverOpensAnotherSocket() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val link = Link(null, ShortSession(SessionStage.RESULT))
        PairedConnection(screen, { _, _ -> link }, savedVault()) {
            screen.value = screen.value.copy(selection = null)
        }.execute(InstallRequest(file, watch.id))
        assertEquals(1, link.hellos)
        assertFalse(screen.value.installed)
        assertFalse(screen.value.busy)
    }

    @Test(timeout = 5000) fun stopDuringReadbackDelayNeverReopensOrResends() = runBlocking {
        val file = testRpk(folder.root)
        val screen = state()
        screen.value = screen.value.copy(rpk = file)
        val session = ShortSession(SessionStage.RESULT)
        val link = Link(null, session)
        val job = launch {
            PairedConnection(screen, { _, _ -> link }, savedVault()) { kotlinx.coroutines.awaitCancellation() }
                .execute(InstallRequest(file, watch.id))
        }
        screen.first { it.verificationRound > 0 }
        job.cancelAndJoin()
        assertEquals(1, link.closes)
        assertEquals(1, link.hellos)
        assertEquals(RpkAction.INTERRUPTED, screen.value.rpkAction)
        assertFalse(screen.value.busy)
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
        }, unusedVault()) { assertEquals(1000L, it) }.execute()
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
        assertEquals(listOf(1000L, 4000L, 6000L), waits)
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

    private fun s5State() = state().apply {
        value = value.copy(devices = Devices(Access.READY, listOf(watch.copy(name = "Xiaomi Watch S5 46mm   ")),
            MiFitnessAccess.DENIED))
    }

    private class Routes(
        var preferred: RfcommRoute = RfcommRoute.SPP,
        val socket: (RfcommRoute) -> SessionLink?
    ) : RfcommConnector {
        val attempts = mutableListOf<RfcommRoute>()
        val verified = mutableListOf<RfcommRoute>()
        var refreshes = 0
        override fun open(id: String, record: (String) -> Unit): SessionLink {
            attempts += RfcommRoute.SPP
            return checkNotNull(socket(RfcommRoute.SPP))
        }
        override fun openDirect(id: String, route: RfcommRoute, record: (String) -> Unit): SessionLink? {
            attempts += route
            return socket(route)
        }
        override suspend fun refreshServices(id: String, record: (String) -> Unit) { refreshes++ }
        override fun preferred(id: String) = preferred
        override fun remember(id: String, route: RfcommRoute) {
            preferred = route
            verified += route
        }
    }

    @Test(timeout = 5000) fun refusedSppUsesFiveThenRemembersOnlyAfterAuthAndAppList() = runBlocking {
        val vault = savedVault()
        val first = Link(IOException("read failed, socket closed or timeout 01:02:03:04:05:06"))
        val file = testRpk(folder.root)
        val routes = Routes { route ->
            if (route == RfcommRoute.SPP) first else {
                assertEquals(1, first.closes)
                Link(null, ShortSession())
            }
        }
        repeat(2) { index ->
            val screen = s5State()
            screen.value = screen.value.copy(rpk = file)
            val waits = mutableListOf<Long>()
            PairedConnection(screen, routes, vault) { waits += it }.execute(InstallRequest(file, watch.id))
            assertEquals(if (index == 0) listOf(1000L) else emptyList(), waits)
            assertTrue(screen.value.installed)
            assertTrue(screen.value.report().contains("Kênh 5"))
            assertTrue(screen.value.report().contains(MiFitnessAccess.DENIED.label))
            assertFalse(screen.value.report().contains(watch.id))
        }
        assertEquals(0, first.hellos)
        assertEquals(listOf(RfcommRoute.SPP, RfcommRoute.PORT_5, RfcommRoute.PORT_5), routes.attempts)
        assertEquals(List(2) { RfcommRoute.PORT_5 }, routes.verified)
        assertEquals(0, routes.refreshes)
    }

    @Test(timeout = 5000) fun nonSppReplyOnFiveNeverStartsL1AndOneMayWork() = runBlocking {
        val file = testRpk(folder.root)
        val screen = s5State()
        screen.value = screen.value.copy(rpk = file)
        val first = Link(IOException("refused"))
        val invalid = Link(null)
        val peer = ShortSession()
        val routes = Routes { route ->
            when (route) {
                RfcommRoute.SPP -> first
                RfcommRoute.PORT_5 -> object : SessionLink by invalid {
                    override fun exchange(onSent: () -> Unit): Int = 1
                    override fun startSession(version: Int): WatchSession = error("Wrong protocol")
                }
                RfcommRoute.PORT_1 -> Link(null, peer)
            }
        }
        PairedConnection(screen, routes, savedVault()) {}.execute(InstallRequest(file, watch.id))
        assertEquals(1, invalid.closes)
        assertEquals(1, peer.events.count { it == SessionStage.PREPARE })
        assertEquals(listOf(RfcommRoute.PORT_1), routes.verified)
        assertTrue(screen.value.installed)
    }

    @Test(timeout = 5000) fun unsupportedDirectUsesSdpOnceAndKeepsBoundedPublicRetries() = runBlocking {
        val screen = s5State()
        val routes = Routes { if (it == RfcommRoute.SPP) Link(IOException("busy")) else null }
        val delays = mutableListOf<Long>()
        PairedConnection(screen, routes, unusedVault()) { delays += it }.execute()
        assertEquals(1, routes.refreshes)
        assertEquals(5, routes.attempts.count { it == RfcommRoute.SPP })
        assertEquals(1, routes.attempts.count { it.channel != null })
        assertEquals(listOf(1000L, 1000L, 3000L, 6000L), delays)
        assertTrue(routes.verified.isEmpty())
        assertEquals(SessionStage.CONNECTING, screen.value.failedStage)
        assertTrue(screen.value.report().contains("Chưa gửi Hello"))
    }

    @Test(timeout = 5000) fun previousPortFallsBackToRefreshedSppAndRemembersIt() = runBlocking {
        val file = testRpk(folder.root)
        val screen = s5State()
        screen.value = screen.value.copy(rpk = file)
        val routes = Routes(RfcommRoute.PORT_1) {
            if (it == RfcommRoute.SPP) Link(null, ShortSession()) else Link(IOException("refused"))
        }
        PairedConnection(screen, routes, savedVault()) {}.execute(InstallRequest(file, watch.id))
        assertEquals(listOf(RfcommRoute.PORT_1, RfcommRoute.SPP), routes.attempts)
        assertEquals(listOf(RfcommRoute.SPP), routes.verified)
        assertEquals(1, routes.refreshes)
        assertTrue(screen.value.installed)
    }

    @Test(timeout = 5000) fun neverLearnOrChangePortsOnAuthOrListRejection() = runBlocking {
        val vault = savedVault()
        for (phase in listOf(SessionStage.AUTH, SessionStage.LISTING)) {
            val routes = Routes(RfcommRoute.PORT_5) { Link(null, ShortSession(phase)) }
            val screen = s5State()
            PairedConnection(screen, routes, vault) { fail("No retries after rejection") }.execute()
            assertEquals(listOf(RfcommRoute.PORT_5), routes.attempts)
            assertTrue(routes.verified.isEmpty())
            assertEquals(phase, screen.value.failedStage)
        }
    }

    @Test(timeout = 5000) fun stopDuringSdpClosesPreviousSocketAndPreventsAnyMoreOpens() = runBlocking {
        val screen = s5State()
        val first = Link(IOException("refused"))
        val routes = Routes { if (it == RfcommRoute.SPP) first else null }
        val started = kotlinx.coroutines.CompletableDeferred<Unit>()
        val blocked = object : RfcommConnector by routes {
            override suspend fun refreshServices(id: String, record: (String) -> Unit) {
                started.complete(Unit)
                kotlinx.coroutines.awaitCancellation()
            }
        }
        val job = launch { PairedConnection(screen, blocked, unusedVault()) {}.execute() }
        started.await()
        job.cancelAndJoin()
        assertEquals(1, first.closes)
        assertEquals(0, first.hellos)
        assertEquals(1, routes.attempts.count { it == RfcommRoute.SPP })
        assertFalse(screen.value.busy)
    }

    @Test fun miFitnessPermissionAndStopFlagsNeverClaimAnActiveConnection() {
        assertEquals(MiFitnessAccess.ALLOWED, fitnessAccess(true, false, true))
        assertEquals(MiFitnessAccess.DENIED, fitnessAccess(true, true, false))
        assertEquals(MiFitnessAccess.STOPPED, fitnessAccess(true, true, true))
        assertEquals(MiFitnessAccess.DISABLED, fitnessAccess(false, false, true))
        assertEquals(MiFitnessAccess.LEGACY, fitnessAccess(true, false, null))
    }
}
