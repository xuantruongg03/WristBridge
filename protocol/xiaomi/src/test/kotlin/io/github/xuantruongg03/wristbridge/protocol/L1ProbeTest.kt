package io.github.xuantruongg03.wristbridge.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

class L1ProbeTest {
    private fun hex(text: String) = text.split(" ").map { it.toInt(16).toByte() }.toByteArray()
    private val request = hex("a5 a5 02 00 16 00 1d 4d 01 01 03 00 01 00 00 02 02 00 00 fc 03 02 00 20 00 04 02 00 10 27")
    private val reply = hex("a5 a5 02 00 16 00 6e 58 02 01 03 00 01 00 00 02 02 00 00 fc 03 02 00 20 00 04 02 00 10 27")
    private val stop = hex("a5 a5 02 00 07 00 27 11 03 01 03 00 01 00 00")

    @Test fun v3ThenConfigAndStopShareAStreamAcrossReadSizes() {
        val hello = hex("ba dc fe 00 80 04 00 01 01 00 03 ef")
        for (size in listOf(1, 3, 12, 512)) {
            val input = object : ByteArrayInputStream(hello + reply + stop) {
                override fun read(buf: ByteArray, off: Int, len: Int) = super.read(buf, off, minOf(len, size))
            }
            val output = ByteArrayOutputStream()
            assertEquals(3, VersionProbe.exchange(input, output) {})
            assertEquals(L1Probe.Config(64512, 32, 10000), L1Probe.negotiate(input, output))
            assertArrayEquals(hex("ba dc fe 00 c0 03 00 00 01 00 ef") + request, output.toByteArray())
            assertThrows(L1Probe.SessionEnded::class.java) { L1Probe.observe(input) }
            assertEquals(0, input.available())
        }
    }

    @Test fun rejectsEchoStopBadCrcOversizeAndMalformedFields() {
        for (bytes in listOf(
            request, stop, reply.clone().apply { this[6] = 1 }, reply.copyOf(29),
            hex("a5 a5 02 00 ff ff 00 00"), hex("a5 a5 01 00 00 00 00 00"),
            hex("a5 a5 02 00 05 00 49 fc 02 01 03 00 01"),
            hex("a5 a5 02 00 06 00 79 9a 02 02 02 00 00 00"),
            hex("a5 a5 02 00 0b 00 8c 6a 02 02 02 00 04 00 02 02 00 04 00"),
            hex("a5 a5 02 00 01 00 81 c1 02")
        )) assertThrows(IOException::class.java) {
            L1Probe.negotiate(bytes.inputStream(), ByteArrayOutputStream())
        }
    }

    @Test fun ignoresIdentifyingAndExtensionFields() {
        val input = hex("a5 a5 02 00 0c 00 bf 65 02 02 02 00 00 08 05 03 00 41 42 43")
        assertEquals(L1Probe.Config(2048, null, null), L1Probe.negotiate(input.inputStream(), ByteArrayOutputStream()))
    }

    @Test fun emptyAckIsNotLivenessProof() {
        val ack = hex("a5 a5 01 00 00 00 00 00")
        assertThrows(EOFException::class.java) { L1Probe.observe(ack.inputStream()) }
        assertThrows(L1Probe.TrafficLimit::class.java) {
            L1Probe.observe(ByteArray(256 * 1024) { ack[it % ack.size] }.inputStream())
        }
    }
}
