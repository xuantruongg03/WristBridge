package io.github.xuantruongg03.wristbridge

import java.io.ByteArrayOutputStream
import java.util.concurrent.CancellationException
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.*
import org.junit.Test

class FitnessZipTest {
    private val watch = PairedDevice("12:34:56:78:AB:01", "Xiaomi Watch S5 46mm")
    private val anonymous = "XX:XX:XX:XX:AB:01"
    private val name = "XiaomiFit.device.log"

    private fun record(mac: String = anonymous, fw: String = "3.111.002", date: String = "2026-01-01") =
        "$date 13:20:50.111|3.59.1i|I|Model|test:DeviceInfo(device=Device(did='private-id', " +
            "model='miwear.watch.p62g', name='private-name', detail=Detail(mac=$mac)), firmwareVersion=$fw, " +
            "sn=private-serial, mac=$mac, model='miwear.watch.p62g')"

    private fun archive(vararg entries: Pair<String, String>, comment: String = ""): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z ->
            z.setComment(comment)
            for ((path, text) in entries) {
                z.putNextEntry(ZipEntry(path))
                z.write(text.toByteArray())
                z.closeEntry()
            }
        }
        return out.toByteArray()
    }

    private fun read(bytes: ByteArray, devices: List<PairedDevice> = listOf(watch)) =
        FitnessZip.read(bytes.inputStream(), watch, devices)

    @Test fun matchByMaskedSuffixIsOnlyAHint() {
        val summary = read(archive(name to record()))
        assertEquals(FitnessSummary(FitnessMatch.PARTIAL, "3.111.002", "3.59.1i"), summary)
        val state = ProbeState(fitness = summary, keyStatus = KeyStatus.EMPTY)
        assertTrue(state.checkL1)
        assertFalse(state.ready)
        assertFalse(state.copy(keyStatus = KeyStatus.READY).checkL1)
        for (value in listOf("private-", "AB:01", name, "3.111.002", "3.59.1i")) {
            assertFalse(state.report().contains(value))
        }
    }

    @Test fun exactBeatsMaskedAndMostRecentFirmwareWinsAcrossBackups() {
        val bytes = archive(
            "folder/XiaomiFit.main.log" to record(watch.id.lowercase(), "3.100.005", "2026-02-03"),
            "folder/$name.bak.1" to record(watch.id, "3.100.002", "2026-01-03"),
            "folder/$name" to record(anonymous, "3.100.099", "2026-03-05"),
            comment = "export"
        )
        assertEquals(FitnessSummary(FitnessMatch.EXACT, "3.100.005", "3.59.1i"), read(bytes))
    }

    @Test fun sameSuffixCannotOverrideAFullAddressOrChooseBetweenDevices() {
        val other = PairedDevice("22:34:56:78:AB:01", watch.name)
        assertEquals(FitnessMatch.DIFFERENT, read(archive(name to record(other.id))).match)
        assertEquals(FitnessMatch.AMBIGUOUS, read(archive(name to record()), listOf(watch, other)).match)
        val conflicting = record() + "\n" + record(other.id)
        assertEquals(FitnessMatch.AMBIGUOUS, read(archive(name to conflicting)).match)
        val unknown = watch.copy(name = "speaker")
        assertEquals(FitnessMatch.AMBIGUOUS, FitnessZip.read(archive(name to record()).inputStream(),
            unknown, listOf(unknown)).match)
    }

    @Test fun noCrossLineOrCrossDeviceJoin() {
        for (text in listOf(
            record().replace("p62g", "p62"),
            record().replace("XX:XX:XX:XX:AB:01", "unknown"),
            record().replaceFirst("p62g", "other"),
            record().replaceFirst(anonymous, "XX:XX:XX:XX:CD:02"),
            record() + record(),
            record().replace("DeviceInfo(", "OtherInfo("),
            record().replace("detail=", "\ndetail=")
        )) {
            assertEquals(FitnessMatch.UNKNOWN, read(archive(name to text)).match)
        }
        assertEquals(FitnessMatch.UNKNOWN, read(archive("other.log" to record())).match)
        assertEquals(FitnessMatch.UNKNOWN, read(archive("other.zip" to record())).match)
        assertEquals(FitnessMatch.UNKNOWN, read(archive("manifest.json" to record())).match)
    }

    @Test fun skippedVeryLongLinesAndCrLfDoNotSpoilFollowingRecord() {
        val ignored = "2" + "x".repeat(90000) + record()
        val input = ignored + "\r\n" + record(fw = "bad-value") + "\r\n" + record()
        assertEquals("3.111.002", read(archive(name to input)).firmware)
        assertNull(read(archive(name to record(fw = "bad-value"))).firmware)
    }

    @Test fun malformedUnsafeAndTruncatedInputsCannotGiveAPartialSuccess() {
        val bytes = archive(name to record())
        val corrupt = bytes.clone().also { it[76] = (it[76].toInt() xor 127).toByte() }
        for (bad in listOf(byteArrayOf(1, 2), archive("../$name" to record()), corrupt,
            bytes.copyOf(bytes.size / 2), bytes.copyOf(bytes.size - 1), archive())) {
            assertEquals(FitnessMatch.INVALID, read(bad).match)
        }
    }

    @Test fun entryCountAndUncompressedBytesIncludeIgnoredEntries() {
        val many = archive(*(1..129).map { "$it.txt" to "" }.toTypedArray())
        assertEquals(FitnessMatch.LIMIT, read(many).match)
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(record().toByteArray())
            zip.putNextEntry(ZipEntry("ignored.bin"))
            val block = ByteArray(16384)
            repeat(1537) { zip.write(block) }
        }
        assertEquals(FitnessMatch.LIMIT, read(out.toByteArray()).match)
    }

    @Test fun cancellationPropagatesAndClearingResetsTheOldProbe() {
        val bytes = archive(name to record())
        assertThrows(CancellationException::class.java) {
            FitnessZip.read(bytes.inputStream(), watch, listOf(watch)) { throw CancellationException() }
        }
        val state = ProbeState(fitness = read(bytes), completed = true, history = listOf("before"), version = 3)
        val cleared = state.withFitness(null)
        assertFalse(cleared.completed)
        assertNull(cleared.version)
        assertTrue(cleared.history.isEmpty())
        assertFalse(cleared.checkL1)
        assertTrue(cleared.copy(checkingZip = true).locked)
    }
}
