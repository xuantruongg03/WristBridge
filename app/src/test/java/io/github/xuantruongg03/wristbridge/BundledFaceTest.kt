package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BundledFaceTest {
    @get:Rule val temp = TemporaryFolder()
    private val watch = PairedDevice("12:00:00:00:01:02", "Xiaomi Watch S5 46mm")
    private val idle = ProbeState(devices = Devices(Access.READY, listOf(watch)),
        selection = watch.id, keyStatus = KeyStatus.READY)
    private val assets = listOf(File("src/main/assets"), File("build/generated/mochiAssets"))
    private fun BundledFace.asset() = assets.map { File(it, path) }.single { it.isFile }
    private fun BundledFace.load() = asset().inputStream().use { stage(it, temp.root) }

    @Test fun actualAssetsHaveDistinctApprovedWatchIdsAndMatchTheirTiles() {
        val faces = BundledFace.entries
        assertEquals(faces.size, faces.map { it.dialId }.distinct().size)
        assertEquals(faces.map { it.asset() }.toSet(), assets.flatMap { File(it, "faces").listFiles()!!.asList() }.toSet())
        for (face in faces) face.load().use { file ->
            assertTrue(file.isFace)
            assertEquals(face.dialId, file.packageName)
            assertEquals(face.revision, file.versionName)
            assertEquals(face.asset().length(), file.size.toLong())
            assertEquals(listOf(face), faces.filter { it.matches(file) })
        }
        assertTrue(temp.root.listFiles()!!.isEmpty())
    }

    @Test fun swappedOrDamagedAssetCannotReplaceTheCurrentSelection() {
        val face = BundledFace.DAILY
        assertThrows(WatchFailure::class.java) {
            BundledFace.PANDA.asset().inputStream().use { face.stage(it, temp.root) }
        }
        val bytes = face.asset().readBytes()
        bytes[100] = (bytes[100].toInt() xor 1).toByte()
        assertThrows(WatchFailure::class.java) { face.stage(bytes.inputStream(), temp.root) }
        assertTrue(temp.root.listFiles()!!.isEmpty())
    }

    @Test fun onlyTheConfirmedFaceWatchAndSessionCanReplaceAFile() {
        val face = BundledFace.DAILY
        val current = testRpk(temp.root)
        val watchState = idle.copy(rpk = current)
        face.load().use { file ->
            assertNull(watchState.acceptFace(face, current, watch.id, true))
            assertNull(watchState.acceptFace(BundledFace.PANDA, file, watch.id, true))
            assertNull(watchState.acceptFace(face, file, "another-watch", true))
            assertNull(watchState.acceptFace(face, file, watch.id, false))
            assertSame(current, watchState.rpk)
            val picked = watchState.acceptFace(face, file, watch.id, true)!!
            assertTrue(InstallRequest(file, watch.id).canStart(picked))
            val live = watchState.copy(busy = true, session = SessionStage.READY)
            assertNull(live.acceptFace(face, file, watch.id, true))
            val changed = live.acceptFace(face, file, watch.id, false)!!
            assertEquals(SessionStage.PREPARE, changed.confirmRpk(file, watch.id).session)
            val installed = picked.copy(installed = true)
            assertEquals(RpkAction.INSTALLED, installed.galleryAction(face))
            assertNull(installed.acceptFace(face, file, watch.id, true))
            assertEquals(RpkAction.CONNECT, installed.galleryAction(BundledFace.PANDA))
        }
    }

    @Test fun galleryUsesTheSameDeviceAndTransferGuardsAsThePicker() {
        val face = BundledFace.PANDA
        val other = PairedDevice(watch.id, "Other model")
        face.load().use { file ->
            for (blocked in listOf(
                idle.copy(devices = Devices(Access.READY, listOf(other))),
                idle.copy(devices = Devices(Access.DISABLED)),
                idle.copy(selection = null), idle.copy(keyStatus = KeyStatus.EMPTY),
                idle.copy(keyBusy = true), idle.copy(importing = true), idle.copy(checkingZip = true),
                idle.copy(busy = true, session = SessionStage.TRANSFER),
                idle.copy(busy = true, session = SessionStage.RESULT), idle.copy(verificationRound = 1),
                idle.copy(failedStage = SessionStage.TRANSFER), idle.copy(failedStage = SessionStage.AUTH)
            )) {
                assertEquals(blocked.copy(rpk = file).rpkAction, blocked.galleryAction(face))
                assertNull(blocked.acceptFace(face, file, watch.id, true))
                assertNull(blocked.acceptFace(face, file, watch.id, false))
            }
        }
    }
}
