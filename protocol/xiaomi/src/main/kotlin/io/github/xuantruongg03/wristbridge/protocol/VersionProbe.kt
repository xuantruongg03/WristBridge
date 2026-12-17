package io.github.xuantruongg03.wristbridge.protocol

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Only the pre-session version channel is used. No bind or account messages. */
object VersionProbe {
    private const val START = 0xba
    private const val END = 0xef
    private const val MAX_BODY = 1024
    private const val MAX_READ = 8192

    // Legacy envelope. Channel 0, read, reply requested, serial 1, no payload.
    private fun request() = byteArrayOf(
        START.toByte(), 0xdc.toByte(), 0xfe.toByte(), 0, 0xc0.toByte(),
        3, 0, 0, 1, 0, END.toByte()
    )

    class InvalidResponse(val emptyStream: Boolean = false) : IOException()

    /** The caller must close the transport on timeout or cancellation to interrupt read(). */
    fun exchange(input: InputStream, output: OutputStream, onSent: () -> Unit): Int {
        output.write(request())
        output.flush()
        onSent()
        val buffer = ByteArray(MAX_READ)
        var size = 0
        var start = 0
        var needed = 7
        fun octet(i: Int) = buffer[i].toInt() and 0xff
        while (size < MAX_READ) {
            // Leave any bytes of the next protocol frame on the same stream.
            val count = input.read(buffer, size, minOf(needed, MAX_READ - size))
            if (count < 0) throw InvalidResponse(emptyStream = size == 0)
            if (count == 0) throw IOException()
            size += count

            // RFCOMM is a byte stream. Keep an incomplete frame across socket reads.
            needed = 1
            while (size - start >= 7) {
                if (octet(start) != START || octet(start + 1) != 0xdc ||
                    octet(start + 2) != 0xfe || octet(start + 3) != 0
                ) {
                    start++
                    continue
                }
                val body = octet(start + 5) or (octet(start + 6) shl 8)
                if (body !in 3..MAX_BODY) {
                    start++
                    continue
                }
                val end = start + 7 + body
                if (end >= size) {
                    needed = end + 1 - size
                    break
                }
                if (octet(end) != END) {
                    start++
                    continue
                }
                // Exclude echoed requests, empty acknowledgements and encrypted data.
                if (body >= 4 && octet(start + 9) == 0) {
                    val version = octet(start + 10)
                    if (version > 0) return version
                }
                start = end + 1
            }
        }
        throw InvalidResponse()
    }
}
