package io.github.xuantruongg03.wristbridge.protocol

import java.io.Closeable
import java.io.FileInputStream
import java.io.SequenceInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32

/** Only the current slice and the link's small resend window are held in memory. */
internal class MassSlices(rpk: RpkPackage, val offset: Int, val packetSize: Int) : Closeable {
    val isFace = rpk.isFace
    private val crc = CRC32()
    private val partBytes = packetSize - 6 // L2 channel/opcode plus total and part number
    private val bodyBytes = 22 + rpk.size - offset
    private val source: SequenceInputStream
    private var position = 0
    private var index = 0
    val count: Int

    init {
        verify(offset in 0..rpk.size, "Vị trí tiếp tục truyền không hợp lệ.")
        verify(partBytes in 1..64506, "Kích thước gói MASS không hợp lệ.")
        count = (bodyBytes + 4 + partBytes - 1) / partBytes
        verify(count in 1..65535, "Tệp quá lớn so với kích thước gói đồng hồ cho phép.")
        val header = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN)
            .put(0).put(if (rpk.isFace) 16 else 64).put(rpk.md5).putInt(rpk.size - offset).array()
        val file = FileInputStream(rpk.file)
        try {
            file.channel.position(offset.toLong())
            source = SequenceInputStream(header.inputStream(), file)
        } catch (e: Exception) {
            file.close()
            throw e
        }
    }

    fun next(): ByteArray {
        check(index < count)
        val size = minOf(partBytes, bodyBytes + 4 - position)
        val chunk = ByteArray(4 + size)
        ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(count.toShort()).putShort((++index).toShort())
        var at = 4
        while (at < chunk.size && position < bodyBytes) {
            val n = source.read(chunk, at, minOf(bodyBytes - position, chunk.size - at))
            verify(n > 0, "Tệp bị gián đoạn khi đọc.")
            crc.update(chunk, at, n)
            at += n
            position += n
        }
        while (at < chunk.size) {
            chunk[at++] = (crc.value ushr ((position++ - bodyBytes) * 8)).toByte()
        }
        return chunk
    }

    override fun close() = source.close()
}
