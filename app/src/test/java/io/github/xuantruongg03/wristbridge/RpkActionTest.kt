package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RpkActionTest {
    @get:Rule val directory = TemporaryFolder()
    private val watch = PairedDevice("12:00:00:00:01:02", "Xiaomi Watch S5 46mm")

    private fun connected() = ProbeState(
        devices = Devices(Access.READY, listOf(watch)), selection = watch.id, busy = true,
        keyStatus = KeyStatus.READY, session = SessionStage.READY, rpk = testRpk(directory.root)
    )

    private fun assertBlocked(state: ProbeState, reason: RpkAction) {
        assertEquals(reason, state.rpkAction)
        assertFalse(reason.canConfirm)
        assertTrue(reason.hint.isNotBlank())
        state.rpk?.let {
            assertSame(state, state.confirmRpk(it, watch.id))
            assertFalse(InstallRequest(it, watch.id).canStart(state))
        }
    }

    @Test fun controlsShowUpAsSoonAsFileCheckingStarts() {
        val state = ProbeState()
        assertNull(state.rpkAction)
        assertBlocked(state.copy(importing = true), RpkAction.READING)
        assertBlocked(state.copy(fileError = "Tệp lỗi"), RpkAction.INVALID)
    }

    @Test fun displayTheMissingRequirementEvenWhenAFileWasChosenFirst() {
        val state = connected().copy(busy = false, session = null)
        assertBlocked(state.copy(devices = null), RpkAction.UNAVAILABLE)
        assertBlocked(state.copy(devices = Devices(Access.NEED_PERMISSION)), RpkAction.PERMISSION)
        assertBlocked(state.copy(devices = Devices(Access.DISABLED)), RpkAction.BLUETOOTH_OFF)
        assertBlocked(state.copy(selection = null), RpkAction.SELECT)
        assertBlocked(state.copy(keyStatus = KeyStatus.CHECKING), RpkAction.CHECKING_KEY)
        assertBlocked(state.copy(keyStatus = KeyStatus.UNREADABLE), RpkAction.UNREADABLE)
        assertBlocked(state.copy(keyBusy = true), RpkAction.CHECKING_KEY)
        assertBlocked(state.copy(checkingZip = true), RpkAction.CHECKING_ZIP)
        assertEquals(RpkAction.CONNECT, state.rpkAction)
        assertTrue(InstallRequest(checkNotNull(state.rpk), watch.id).canStart(state))
    }

    @Test fun evenAnExactArchiveMatchAndSuccessfulL1ProbeCannotEnableSending() {
        val state = connected().copy(
            busy = false, session = null, keyStatus = KeyStatus.EMPTY, completed = true, version = 3,
            fitness = FitnessSummary(FitnessMatch.EXACT)
        )
        assertBlocked(state, RpkAction.NO_KEY)
        assertBlocked(state.copy(busy = true), RpkAction.PROBING)
    }

    @Test fun connectionAndTransferProgressNeverEnableASecondSend() {
        val state = connected()
        for (stage in SessionStage.entries) {
            val reason = when (stage) {
                SessionStage.RECOVERING -> RpkAction.RECOVERING
                SessionStage.CONNECTING, SessionStage.HELLO, SessionStage.LINK -> RpkAction.CONNECTING
                SessionStage.AUTH -> RpkAction.AUTHENTICATING
                SessionStage.LISTING -> RpkAction.LISTING
                SessionStage.READY -> continue
                SessionStage.PREPARE, SessionStage.MASS, SessionStage.TRANSFER -> RpkAction.SENDING
                SessionStage.RESULT -> RpkAction.RESULT
            }
            assertBlocked(state.copy(session = stage), reason)
        }
        assertBlocked(state.copy(installed = true), RpkAction.INSTALLED)
        for (stage in SessionStage.entries) {
            assertBlocked(state.copy(session = stage, verificationRound = 1), RpkAction.VERIFYING)
        }
        assertBlocked(state.copy(busy = false), RpkAction.CONNECTING)
        assertBlocked(state.copy(keyStatus = KeyStatus.EMPTY), RpkAction.NO_KEY)
    }

    @Test fun disconnectKeepsTheSpecificReasonForTheDisabledAction() {
        val state = connected().copy(session = null, busy = false)
        assertBlocked(state.copy(failedStage = SessionStage.AUTH), RpkAction.AUTH_FAILED)
        assertBlocked(state.copy(failedStage = SessionStage.LISTING), RpkAction.LIST_FAILED)
        for (stage in PairedConnection.installing) {
            val reason = if (stage == SessionStage.PREPARE || stage == SessionStage.MASS)
                RpkAction.NOT_SENT else RpkAction.INTERRUPTED
            assertBlocked(state.copy(failedStage = stage), reason)
        }
    }

    @Test fun onlyTheConfirmedWatchAndSnapshotCanStartTheTransferOnce() {
        val state = connected()
        val file = checkNotNull(state.rpk)
        assertEquals(RpkAction.READY, state.rpkAction)
        assertSame(state, state.confirmRpk(file, "other-device"))
        val replacement = testRpk(directory.root)
        assertEquals(file.sha256, replacement.sha256)
        assertSame(state, state.confirmRpk(replacement, watch.id))
        val prepared = state.confirmRpk(file, watch.id)
        assertEquals(SessionStage.PREPARE, prepared.session)
        assertSame(prepared, prepared.confirmRpk(file, watch.id))
    }

    @Test fun afterIdleLossUserCanConfirmBeforeReopeningTheSameWatch() {
        val state = connected().copy(session = null, busy = false, failedStage = SessionStage.READY,
            fitness = FitnessSummary(FitnessMatch.PARTIAL))
        val file = checkNotNull(state.rpk)
        val request = InstallRequest(file, watch.id)
        assertEquals(RpkAction.RECONNECT, state.rpkAction)
        assertTrue(request.canStart(state))
        assertFalse(InstallRequest(file, "other-device").canStart(state))
        assertFalse(request.canStart(state.copy(rpk = testRpk(directory.root))))
        assertFalse(request.canStart(state.copy(busy = true)))
        assertSame(state, state.confirmRpk(file, watch.id))
        val listing = state.copy(session = SessionStage.LISTING, busy = true)
        val sending = request.afterList(listing, watch.id)
        assertEquals(SessionStage.PREPARE, sending.session)
        assertFalse(request.canStart(sending))
        assertThrows(IllegalStateException::class.java) { request.afterList(sending, watch.id) }
    }

    @Test fun neverTransferWhenConfirmationIsStaleOrSessionNotAtListResponse() {
        val state = connected().copy(session = SessionStage.LISTING)
        val request = InstallRequest(checkNotNull(state.rpk), watch.id)
        assertThrows(IllegalStateException::class.java) { request.afterList(state, "other-device") }
        for (invalid in listOf(state.copy(selection = null), state.copy(rpk = testRpk(directory.root)),
            state.copy(installed = true), state.copy(busy = false), state.copy(session = SessionStage.AUTH),
            state.copy(keyStatus = KeyStatus.UNREADABLE), state.copy(devices = Devices(Access.DISABLED)))) {
            assertThrows(IllegalStateException::class.java) { request.afterList(invalid, watch.id) }
        }
    }
}

internal fun testRpk(directory: java.io.File, versionCode: Long = 1): RpkPackage {
    val data = ByteArrayOutputStream()
    ZipOutputStream(data).use {
        it.putNextEntry(ZipEntry("manifest.json"))
        it.write("""{"package":"org.example.watch","name":"Test","versionCode":$versionCode,"versionName":"1.0"}""".toByteArray())
        it.closeEntry()
        it.putNextEntry(ZipEntry("main.js"))
        it.write(byteArrayOf(0))
    }
    return RpkPackage.stage(data.toByteArray().inputStream(), directory)
}
