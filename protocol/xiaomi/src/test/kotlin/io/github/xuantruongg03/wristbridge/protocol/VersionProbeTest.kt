package io.github.xuantruongg03.wristbridge.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class VersionProbeTest {
    // Synthetic replies, deliberately independent of the production encoder.
    private val reply = hex("BA DC FE 00 80 04 00 01 01 00 02 EF")
    private val hello = hex("BA DC FE 00 C0 03 00 00 01 00 EF")
    private fun hex(s: String) = s.split(' ').map { it.toInt(16).toByte() }.toByteArray()

    private fun read(frame: ByteArray, maxChunk: Int = 512): Int {
        val source = object : ByteArrayInputStream(frame) {
            override fun read(b: ByteArray, off: Int, len: Int) =
                super.read(b, off, minOf(len, maxChunk))
        }
        val sink = ByteArrayOutputStream()
        var sent = 0
        val version = VersionProbe.exchange(source, sink) {
            assertArrayEquals(hello, sink.toByteArray())
            sent++
        }
        assertEquals(1, sent)
        assertArrayEquals(hello, sink.toByteArray())
        return version
    }

    @Test fun singleRequestAcrossAllReadSizes() {
        for (n in 1..reply.size) assertEquals(2, read(reply, n))
    }

    @Test fun readsFirstVersionByteAndPreservesUnknownVersions() {
        assertEquals(1, read(hex("BA DC FE 00 80 06 00 01 00 00 01 04 00 EF")))
        assertEquals(3, read(reply.clone().apply { this[10] = 3 }))
    }

    @Test fun recoversAfterNoiseEchoAndOtherChannels() {
        val noise = hex("AD BA DC 01 BA DC FE 00 00 FF FF")
        assertEquals(2, read(noise + hello + reply.clone().apply { this[3] = 2 } + reply, 3))
    }

    @Test fun rejectsEofTruncationAndInvalidFrames() {
        for (frame in listOf(
            byteArrayOf(), hello, reply.copyOf(10), reply.dropLast(1).toByteArray(),
            reply.clone().apply { this[11] = 0 }, reply.clone().apply { this[3] = 1 },
            reply.clone().apply { this[9] = 1 }, reply.clone().apply { this[10] = 0 },
            ByteArray(8192) + reply
        )) assertThrows(VersionProbe.InvalidResponse::class.java) { read(frame) }
    }

    @Test fun matchesBluetoothEditionNames() {
        listOf("Xiaomi Watch S5 46mm AB01", " WATCH S5 ", "Xiaomi Watch S5 abcd")
            .forEach { assertTrue(WatchProfile.isS5(it)) }
        listOf("Xiaomi Watch 5", "Xiaomi Watch S5 41mm", "Xiaomi Watch S5 eSIM 46mm", "S5")
            .forEach { assertFalse(WatchProfile.isS5(it)) }
    }
}
