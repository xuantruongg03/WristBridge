package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AuthKeyInputTest {
    @get:Rule val folder = TemporaryFolder()
    private val watch = PairedDevice("12:00:00:00:01:02", "Watch")
    private val other = PairedDevice("12:00:00:00:01:03", "Other")
    private val state = ProbeState(devices = Devices(Access.READY, listOf(watch, other)),
        selection = watch.id, keyStatus = KeyStatus.EMPTY)
    private val sample = (0..15).joinToString("") { (it * 17).toString(16).padStart(2, '0') }

    @Test fun acceptsHexWithOptionalPrefixAndByteSeparators() {
        for (separator in listOf("", " ", ":", "-")) {
            val text = "  0X" + sample.uppercase().chunked(2).joinToString(separator) + "\n"
            assertEquals(32, AuthKeyInput.length(text))
            assertArrayEquals(ByteArray(16) { (it * 17).toByte() }, AuthKeyInput.decode(text))
        }
        assertArrayEquals(AuthKeyInput.decode(sample), AuthKeyInput.decode("0x$sample"))
    }

    @Test fun rejectsInvalidDraftWithoutTruncationOrScanning() {
        for (bad in listOf("", "0x", sample.drop(1), sample+"a", "0x0x$sample", "key=$sample",
            sample.replace('a','g'), "０"+sample.drop(1), "1:"+sample.drop(1), sample+":",
            sample+"\n"+sample, sample.chunked(2).joinToString("::"), "0x $sample")) {
            assertNull(AuthKeyInput.decode(bad))
        }
    }

    @Test fun blocksWrongOrBusyDevice() {
        assertTrue(state.canEditKey(watch.id))
        assertTrue(state.copy(keyStatus = KeyStatus.READY).canEditKey(watch.id))
        assertTrue(state.copy(keyStatus = KeyStatus.UNREADABLE).canEditKey(watch.id))
        assertFalse(state.canEditKey(other.id))
        for (locked in listOf(state.copy(checkingZip=true),state.copy(devices=null),state.copy(busy=true),
            state.copy(keyBusy=true),state.copy(importing=true),state.copy(keyStatus=KeyStatus.CHECKING))) {
            assertFalse(locked.canEditKey(watch.id))
        }
        assertSame(state, state.afterKeyChange(other.id, KeyStatus.READY, null))
    }

    @Test fun manualInputSurvivesReopenAndNeverAppearsInReport() {
        val provider = AuthKeyVaultTest.TestKeys()
        val bytes = requireNotNull(AuthKeyInput.decode(sample))
        AuthKeyVault(folder.root, provider).save(watch.id, bytes)
        assertArrayEquals(ByteArray(16), bytes)
        val reopened = AuthKeyVault(folder.root, provider)
        reopened.withKey(watch.id) { assertArrayEquals(AuthKeyInput.decode(sample), it) }
        assertEquals(KeyStatus.EMPTY, reopened.status(other.id))
        val next = state.copy(keyBusy = true).afterKeyChange(watch.id, reopened.status(watch.id), null)
        assertEquals(KeyStatus.READY, next.keyStatus)
        assertFalse(next.locked)
        assertFalse(next.ready)
        assertFalse(next.report().contains(sample))
    }

    @Test fun replacingAfterAuthenticationFailureReenablesSelectedFileWithoutAutoSending() {
        val file = testRpk(folder.root)
        val failed = state.copy(keyStatus = KeyStatus.READY, rpk = file, failedStage = SessionStage.AUTH,
            issue = "Authentication failed", history = listOf("Failure"))
        val saved = failed.copy(keyBusy = true).afterKeyChange(watch.id, KeyStatus.READY, null)
        assertSame(file,saved.rpk)
        assertEquals(RpkAction.CONNECT,saved.rpkAction)
        assertNull(saved.issue)
        assertTrue(saved.history.isEmpty())
        assertFalse(saved.busy)
        val warning = failed.copy(failedStage = SessionStage.RESULT).afterKeyChange(watch.id, KeyStatus.READY, null)
        assertEquals(RpkAction.INTERRUPTED, warning.rpkAction)
        val failure = failed.afterKeyChange(watch.id, KeyStatus.READY,"Save failed")
        assertEquals("Save failed",failure.keyError)
        assertEquals(RpkAction.AUTH_FAILED,failure.rpkAction)
        file.close()
    }
}
