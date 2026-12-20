package io.github.xuantruongg03.wristbridge.protocol

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipFile

/** A private snapshot avoids rereading a changed document after user confirmation. */
class RpkPackage internal constructor(
    internal val file: File,
    val packageName: String,
    val name: String,
    val versionCode: Long,
    val versionName: String,
    val size: Int,
    val sha256: String,
    internal val md5: ByteArray,
    internal val dial: Mochi? = null
) : Closeable {
    val isFace: Boolean get() = dial != null
    override fun close() { file.delete() }

    internal fun checkSnapshot() {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(32768)
            while (true) {
                val count = input.read(buf)
                if (count < 0) break
                digest.update(buf, 0, count)
            }
        }
        verify(file.length() == size.toLong() && hex(digest.digest()) == sha256,
            "Tệp đã thay đổi sau khi kiểm tra. Hãy chọn lại tệp.")
    }

    companion object {
        const val LIMIT = 32 * 1024 * 1024
        private const val MANIFEST_LIMIT = 256 * 1024
        private fun hex(data: ByteArray) = data.joinToString("") { "%02x".format(it) }

        // Explicit entry points prevent an invalid application from falling through to the dial installer.
        fun stage(input: InputStream, directory: File) = read(input,directory,false)
        fun stageMochi(input: InputStream, directory: File) = read(input,directory,true)
        private fun read(input: InputStream, directory: File, face: Boolean): RpkPackage {
            val target = File.createTempFile("rpk-", ".tmp", directory)
            try {
                val sha = MessageDigest.getInstance("SHA-256")
                val md5 = MessageDigest.getInstance("MD5") // MASS protocol identifier, not a signature
                var size = 0
                target.outputStream().use { output ->
                    val buffer = ByteArray(32768)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        val limit = if (face) 4 * 1024 * 1024 else LIMIT
                        verify(n > 0 && size + n <= limit, "Tệp quá lớn hoặc bị gián đoạn khi đọc.")
                        size += n
                        output.write(buffer, 0, n)
                        sha.update(buffer, 0, n)
                        md5.update(buffer, 0, n)
                    }
                }
                if (face) {
                    val digest = hex(sha.digest())
                    verify(size > 0, "Tệp mặt đồng hồ trống. Hãy tải lại.")
                    val header = ByteArray(minOf(64, size))
                    java.io.DataInputStream(target.inputStream()).use { it.readFully(header) }
                    if (header.size >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4b.toByte()) {
                        throw WatchFailure("Tệp đang ở dạng ZIP. Giải nén rồi chọn tệp .face bên trong.")
                    }
                    val text = String(header, Charsets.US_ASCII).trimStart()
                    if (text.startsWith("<!doctype", true) || text.startsWith("<html", true)) {
                        throw WatchFailure("Đây là trang web. Đăng nhập GitHub và tải tệp .face trong mục Artifacts.")
                    }
                    val dial = Mochi.verified(digest, size)
                    return RpkPackage(target,dial.id,"Mochi · S5 46 mm",65536L,dial.revision,size,
                        digest,md5.digest(),dial = dial)
                }
                val fields = manifest(target)
                val id = fields["package"].orEmpty()
                val code = fields["versionCode"]?.toLongOrNull() ?: 0L
                verify(id.length in 3..255 && id.matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")),
                    "Tên gói trong manifest.json không hợp lệ.")
                verify(code in 1..0xffffffffL, "RPK thiếu versionCode hợp lệ.")
                return RpkPackage(target, id, display(fields["name"], id), code,
                    display(fields["versionName"], code.toString()), size, hex(sha.digest()), md5.digest())
            } catch (e: Exception) {
                target.delete()
                if (e is WatchFailure) throw e
                if (face) throw WatchFailure("Không thể đọc tệp mặt đồng hồ.")
                throw WatchFailure("Không đọc được RPK. Kiểm tra cấu trúc ZIP và manifest.json.")
            }
        }

        private fun display(field: String?, fallback: String): String =
            field?.trim()?.takeIf { it.length in 1..128 && it.none { c ->
                c.isISOControl() || Character.getType(c) == Character.FORMAT.toInt()
            } } ?: fallback

        private fun manifest(file: File): Map<String, String> {
            val manifest = ByteArrayOutputStream()
            val names = HashSet<String>()
            var total = 0L
            var content = false
            ZipFile(file).use { zip ->
                val buffer = ByteArray(16384)
                for (entry in zip.entries()) {
                    val name = entry.name
                    verify(names.size < 4096 && names.add(name) && name.length in 1..512 &&
                        !name.startsWith('/') && '\\' !in name && ".." !in name.split('/') &&
                        '\u0000' !in name, "RPK có đường dẫn hoặc số lượng mục không hợp lệ.")
                    if (entry.isDirectory) continue
                    val crc = CRC32()
                    var bytes = 0L
                    zip.getInputStream(entry).use { stream ->
                        while (true) {
                            val n = stream.read(buffer)
                            if (n < 0) break
                            total += n
                            bytes += n
                            verify(n > 0 && total <= LIMIT * 3L, "Nội dung giải nén vượt giới hạn 96 MiB.")
                            crc.update(buffer, 0, n)
                            if (name == "manifest.json") {
                                verify(bytes <= MANIFEST_LIMIT, "manifest.json quá lớn.")
                                manifest.write(buffer, 0, n)
                            } else if (!name.startsWith("META-INF/")) content = true
                        }
                    }
                    verify(bytes == entry.size && crc.value == entry.crc, "Kích thước hoặc CRC của tệp RPK sai.")
                }
            }
            verify(content && manifest.size() > 0, "Thiếu manifest.json ở thư mục gốc hoặc nội dung ứng dụng.")
            val json = Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(manifest.toByteArray())).toString()
            val values = mutableMapOf<String, String>()
            JsonReader(json.reader()).use { reader ->
                reader.strictness = Strictness.STRICT
                reader.beginObject()
                val keys = HashSet<String>()
                while (reader.hasNext()) {
                    val key = reader.nextName()
                    verify(keys.add(key), "Trường trùng trong manifest.json.")
                    when (key) {
                        "name", "versionName", "package", "versionCode" -> values[key] = reader.nextString()
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                verify(reader.peek() == JsonToken.END_DOCUMENT)
            }
            return values
        }
    }
}
