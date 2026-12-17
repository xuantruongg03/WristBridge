package io.github.xuantruongg03.wristbridge.protocol

import com.google.protobuf.CodedInputStream
import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer

/** Safe to display: only fixed descriptions and numeric protocol status codes. */
class WatchFailure(val reason: String) : IOException(reason)

internal fun verify(ok: Boolean, reason: String = "Phản hồi của đồng hồ không hợp lệ.") {
    if (!ok) throw WatchFailure(reason)
}

// The WearPacket subset used for an already paired device. Tags are wire numbers,
// not enum ordinals. Never default a missing result/status to zero (success).
internal class Encoder(private val out: CodedOutputStream) {
    fun number(tag: Int, value: Long) = out.writeUInt64(tag, value)
    fun bytes(tag: Int, value: ByteArray) = out.writeByteArray(tag, value)
    fun text(tag: Int, value: String) = out.writeString(tag, value)
    fun nested(tag: Int, block: Encoder.() -> Unit) = bytes(tag, encode(block))
}

internal fun encode(block: Encoder.() -> Unit): ByteArray {
    val buffer = ByteArrayOutputStream()
    val out = CodedOutputStream.newInstance(buffer)
    Encoder(out).block()
    out.flush()
    return buffer.toByteArray()
}

internal fun command(type: Int, id: Int, block: (Encoder.() -> Unit)? = null) = encode {
    number(1, type.toLong())
    number(2, id.toLong())
    if (block != null) nested(type + 2, block) // Account 3, System 4, ThirdpartyApp 22, Mass 24
}

internal class Fields(data: ByteArray) {
    private val fields = mutableMapOf<Int, MutableList<Any>>()
    init {
        val input = CodedInputStream.newInstance(data)
        var count = 0
        try {
            while (!input.isAtEnd) {
                verify(++count <= 4096)
                val tag = input.readTag()
                val value: Any = when (tag and 7) {
                    0 -> input.readUInt64()
                    1 -> input.readFixed64().toDouble()
                    2 -> input.readByteArray()
                    5 -> input.readFixed32().toFloat()
                    else -> throw WatchFailure("Kiểu trường protobuf chưa hỗ trợ.")
                }
                fields.getOrPut(tag ushr 3) { mutableListOf() }.add(value)
            }
        } catch (e: IOException) {
            throw WatchFailure("Không đọc được phản hồi protobuf.")
        }
    }
    fun has(tag: Int) = fields.containsKey(tag)
    private fun one(tag: Int) = fields[tag]?.singleOrNull() ?: throw WatchFailure("Thiếu hoặc trùng trường phản hồi.")
    fun number(tag: Int): Long {
        val n = one(tag) as? Long ?: throw WatchFailure("Sai kiểu số trong phản hồi.")
        verify(n in 0..0xffffffffL)
        return n
    }
    fun int(tag: Int): Int = number(tag).also { verify(it <= Int.MAX_VALUE) }.toInt()
    fun optional(tag: Int) = if (has(tag)) int(tag) else null
    fun bytes(tag: Int) = one(tag) as? ByteArray ?: throw WatchFailure("Sai kiểu dữ liệu trong phản hồi.")
    fun text(tag: Int) = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes(tag))).toString()
    fun nested(tag: Int) = Fields(bytes(tag))
    fun list(tag: Int) = fields[tag].orEmpty().map {
        Fields(it as? ByteArray ?: throw WatchFailure("Danh sách ứng dụng không hợp lệ."))
    }
}

internal class AppListUnavailable : IOException()

internal class Reply(val packet: Fields, val encrypted: Boolean) {
    val type = packet.int(1)
    val id = packet.int(2)
    fun payload(): Fields {
        if (packet.has(100)) throw WatchFailure("Đồng hồ từ chối lệnh · mã ${packet.int(100)}.")
        return packet.nested(type + 2)
    }
}

data class WatchApp(val packageName: String, val label: String, val versionCode: Long)

internal fun ready(status: Int) {
    if (status == 0) return
    val cause = when (status) {
        1 -> "Đồng hồ đang bận"
        2 -> "Gói đã tồn tại"
        3 -> "Không đủ bộ nhớ trên đồng hồ"
        4 -> "Pin đồng hồ quá thấp"
        5 -> "Đồng hồ từ chối hạ phiên bản"
        6 -> "Đồng hồ không hỗ trợ thao tác này"
        7 -> "Đã đạt giới hạn số mục có thể cài"
        8 -> "Đồng hồ báo lỗi mạng"
        else -> "Đồng hồ từ chối yêu cầu"
    }
    throw WatchFailure("$cause · mã $status.")
}
