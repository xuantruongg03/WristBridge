package io.github.xuantruongg03.wristbridge.protocol

import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * SPP session negotiation and framing. WatchSession handles application commands.
 * A version byte of 3 is a reason to try L1, never proof that the peer supports it.
 */
object L1Probe {
    private const val COMMAND = 2
    private const val START_REQUEST = 1
    private const val START_RESPONSE = 2
    private const val MAX_PAYLOAD = 64512
    private const val MAX_CONFIG = 1024

    class InvalidFrame : IOException()
    class SessionEnded : IOException()
    class TrafficLimit : IOException()

    data class Config(val maxPacket: Int?, val window: Int?, val timeoutMs: Int?)

    private fun crc(data: ByteArray): Int {
        var value = 0
        for (byte in data) {
            value = value xor (byte.toInt() and 255)
            repeat(8) {
                value = if (value and 1 == 1) (value ushr 1) xor 0xa001 else value ushr 1
            }
        }
        return value
    }

    private fun startFrame(): ByteArray {
        // One config command with little-endian type / length / value fields.
        val body = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
            .put(START_REQUEST.toByte())
            .put(1).putShort(3).put(1).put(0).put(0)
            .put(2).putShort(2).putShort(MAX_PAYLOAD.toShort())
            .put(3).putShort(2).putShort(32)
            .put(4).putShort(2).putShort(10_000)
            .array()
        return frame(COMMAND, 0, body)
    }

    private fun checkFrame(ok: Boolean) {
        if (!ok) throw InvalidFrame()
    }

    internal class Frame(val type: Int, val seq: Int, val free: Boolean, val data: ByteArray)

    internal fun frame(type: Int, seq: Int, body: ByteArray = byteArrayOf()): ByteArray {
        checkFrame(type in 0..3 && seq in 0..255 && body.size <= MAX_PAYLOAD)
        return ByteBuffer.allocate(8 + body.size).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(0xa5a5.toShort()).put(type.toByte()).put(seq.toByte())
            .putShort(body.size.toShort()).putShort(crc(body).toShort()).put(body).array()
    }

    internal fun read(input: DataInputStream, configOnly: Boolean = false): Frame {
        fun word() = input.readUnsignedByte() or (input.readUnsignedByte() shl 8)
        checkFrame(word() == 0xa5a5)
        val flags = input.readUnsignedByte()
        val type = flags and 15
        checkFrame(flags and 0xe0 == 0 && type in 0..3)
        val seq = input.readUnsignedByte()
        val size = word()
        val expected = word()
        if (configOnly) checkFrame(type == COMMAND)
        if (type == COMMAND) checkFrame(size in 1..MAX_CONFIG)
        checkFrame(size <= MAX_PAYLOAD)
        val data = ByteArray(size)
        input.readFully(data)
        checkFrame(crc(data) == expected)
        return Frame(type, seq, flags and 0x10 != 0, data)
    }

    fun negotiate(input: InputStream, output: OutputStream): Config {
        output.write(startFrame())
        output.flush()
        val payload = read(DataInputStream(input), configOnly = true).data
        val fields = ByteBuffer.wrap(payload).order(ByteOrder.LITTLE_ENDIAN)
        checkFrame(fields.get().toInt() == START_RESPONSE)
        val seen = mutableSetOf<Int>()
        val values = mutableMapOf<Int, Int>()
        while (fields.hasRemaining()) {
            checkFrame(fields.remaining() >= 3)
            val tag = fields.get().toInt() and 255
            val length = fields.short.toInt() and 65535
            checkFrame(length <= fields.remaining() && seen.add(tag))
            if (tag in 2..4) {
                checkFrame(length == 2)
                val value = fields.short.toInt() and 65535
                checkFrame(value > 0)
                values[tag] = value
            } else {
                if (tag == 1) checkFrame(length == 3)
                // Including device names and any future extension fields.
                fields.position(fields.position() + length)
            }
        }
        checkFrame(seen.any { it in 1..4 })
        return Config(values[2], values[3], values[4])
    }

    /** A fresh config or stop command means this session is no longer the one we opened. */
    fun observe(input: InputStream): Nothing {
        val stream = DataInputStream(input)
        var total = 0
        while (total < 256 * 1024) {
            val frame = read(stream, configOnly = false)
            if (frame.type == COMMAND) throw SessionEnded()
            total += 8 + frame.data.size
        }
        throw TrafficLimit()
    }
}
