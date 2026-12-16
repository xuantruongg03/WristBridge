package io.github.xuantruongg03.wristbridge

import java.io.EOFException
import java.io.InputStream
import java.util.zip.ZipException
import java.util.zip.ZipInputStream

enum class FitnessMatch {
    EXACT, PARTIAL, AMBIGUOUS, DIFFERENT, UNKNOWN, INVALID, LIMIT, UNREADABLE
}

/** A bounded, display-only summary. No raw line, address, device ID or file name is retained. */
data class FitnessSummary(
    val match: FitnessMatch,
    val firmware: String? = null,
    val appVersion: String? = null
) {
    val matches get() = match == FitnessMatch.EXACT || match == FitnessMatch.PARTIAL
}

internal object FitnessZip {
    private const val MIB = 1024 * 1024
    private const val MAX_ENTRIES = 128
    private const val MAX_FILE = 24 * MIB
    private const val MAX_TOTAL = 96 * MIB
    private const val MAX_LINE = 16384
    private val log = Regex("""XiaomiFit\.(device|main|persistent)\.log(?:\.bak\.[0-9]{1,3})?""")
    private val source = Regex("""^\d{4}-\d\d-\d\d \d\d:\d\d:\d\d\.\d{3}\|(\d{1,3}\.\d{1,3}\.\d{1,4}[a-z]?)\|""")
    private val firmware = Regex("""\bfirmwareVersion=(\d{1,4}\.\d{1,4}\.\d{1,5})(?=[, )]|$)""")
    private val address = Regex("""\bmac=((?:(?:[0-9a-fA-F]{2}:){4}|(?:XX:){4})[0-9a-fA-F]{2}:[0-9a-fA-F]{2})(?=[, )]|$)""")
    private val model = Regex("""\bmodel='([^']{1,80})'""")
    private const val RECORD = "DeviceInfo(device=Device("
    private const val S5 = "miwear.watch.p62g"
    private class Invalid : Exception()
    private class Limit : Exception()

    fun read(
        input: InputStream,
        selected: PairedDevice,
        bonded: List<PairedDevice>,
        checkpoint: () -> Unit = {}
    ): FitnessSummary = try {
        val matches = Records(selected, bonded)
        val archive = ArchiveSource(input)
        archive.buffered(32768).use { stream ->
            val zip = ZipInputStream(stream)
            try {
                val block = ByteArray(16384)
                val names = mutableSetOf<String>()
                var total = 0
                while (true) {
                    checkpoint()
                    val entry = zip.nextEntry ?: break
                    if (names.size >= MAX_ENTRIES || entry.size > MAX_FILE) throw Limit()
                    val name = entry.name
                    if (name.length > 512 || name.startsWith('/') || '\\' in name ||
                        ".." in name.split('/') || !names.add(name)) throw Invalid()
                    val parse = !entry.isDirectory && log.matches(name.substringAfterLast('/'))
                    var count = 0
                    // Count even skipped entries. closeEntry() alone could inflate an unbounded entry.
                    while (true) {
                        checkpoint()
                        val n = zip.read(block)
                        if (n < 0) break
                        count += n
                        total += n
                        if (count > MAX_FILE || total > MAX_TOTAL) throw Limit()
                        if (parse) matches.consume(block, n)
                    }
                    if (parse) matches.endLine()
                }
                // ZipInputStream does not require the central directory to be present.
                while (stream.read(block) >= 0) checkpoint()
                if (names.isEmpty() || !archive.complete(names.size)) throw Invalid()
            } finally {
                zip.close()
            }
        }
        matches.result()
    } catch (_: Limit) {
        FitnessSummary(FitnessMatch.LIMIT)
    } catch (_: Invalid) {
        FitnessSummary(FitnessMatch.INVALID)
    } catch (_: EOFException) {
        FitnessSummary(FitnessMatch.INVALID)
    } catch (_: ZipException) {
        FitnessSummary(FitnessMatch.INVALID)
    } catch (_: IllegalArgumentException) {
        FitnessSummary(FitnessMatch.INVALID)
    }

    // Only the single-device status line is relevant. Ignore large lines, including binary payloads.
    private class Records(private val selected: PairedDevice, private val bonded: List<PairedDevice>) {
        private val line = ByteArray(MAX_LINE)
        private var length = 0
        private var overflow = false
        private var other = false
        private var conflictingSuffix = false
        private var best: FitnessSummary? = null
        private var updated = ""

        fun consume(bytes: ByteArray, count: Int) {
            for (i in 0 until count) {
                val b = bytes[i]
                if (b == 10.toByte() || b == 13.toByte()) endLine()
                else if (length < line.size) line[length++] = b
                else overflow = true
            }
        }

        fun endLine() {
            if (!overflow && length >= 50 && line[0] == '2'.code.toByte()) {
                // Filter on DeviceInfo before creating a String.
                for (i in 24..length - RECORD.length) {
                    if (line[i] == 'D'.code.toByte() && RECORD.indices.all { line[i + it] == RECORD[it].code.toByte() }) {
                        record(String(line, 0, length, Charsets.UTF_8))
                        break
                    }
                }
            }
            length = 0
            overflow = false
        }

        private fun record(text: String) {
            val version = source.find(text)?.groupValues?.get(1) ?: return
            val start = text.indexOf(RECORD)
            if (start < 0 || text.indexOf("DeviceInfo(", start + 1) >= 0) return
            val models = model.findAll(text, start).map { it.groupValues[1] }.distinct().take(2).toList()
            if (models.singleOrNull() != S5) return
            val mac = address.findAll(text, start).map { it.groupValues[1].uppercase() }
                .distinct().take(2).singleOrNull() ?: return
            val match = when {
                mac.equals(selected.id, ignoreCase = true) -> FitnessMatch.EXACT
                mac.startsWith("XX:") && selected.id.endsWith(mac.takeLast(5), ignoreCase = true) -> FitnessMatch.PARTIAL
                else -> {
                    other = true
                    if (selected.id.endsWith(mac.takeLast(5), ignoreCase = true)) conflictingSuffix = true
                    return
                }
            }
            val before = best
            val timestamp = text.take(23)
            val fw = firmware.find(text, start)?.groupValues?.get(1)
            if (before != null) {
                if (before.match == FitnessMatch.EXACT && match != before.match) return
                if (match == before.match && (before.firmware != null && fw == null ||
                        (before.firmware == null) == (fw == null) && timestamp <= updated)) return
            }
            updated = timestamp
            best = FitnessSummary(match, fw, version)
        }

        fun result(): FitnessSummary {
            val found = best ?: return FitnessSummary(if (other) FitnessMatch.DIFFERENT else FitnessMatch.UNKNOWN)
            if (found.match == FitnessMatch.PARTIAL) {
                val suffix = selected.id.takeLast(5)
                if (!selected.suggested || conflictingSuffix ||
                    bonded.count { it.id.endsWith(suffix, ignoreCase = true) } != 1) {
                    return FitnessSummary(FitnessMatch.AMBIGUOUS)
                }
            }
            return found
        }
    }

    /** Track only a bounded tail for the ZIP end record, including an optional archive comment. */
    private class ArchiveSource(private val input: InputStream) : InputStream() {
        private val tail = ByteArray(65535 + 22)
        private var total = 0
        override fun read(): Int {
            val one = ByteArray(1)
            return if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 255
        }
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = input.read(b, off, len)
            if (n <= 0) return n
            if (total + n > 32 * MIB) throw Limit()
            val start = total % tail.size
            val first = minOf(n, tail.size - start)
            b.copyInto(tail, start, off, off + first)
            if (n > first) b.copyInto(tail, 0, off + first, off + n)
            total += n
            return n
        }

        fun complete(entries: Int): Boolean {
            fun byte(i: Int) = tail[i % tail.size].toInt() and 255
            fun word(i: Int) = byte(i) + (byte(i + 1) shl 8)
            fun uint(i: Int) = word(i).toLong() + (word(i + 2).toLong() shl 16)
            for (i in total - 22 downTo maxOf(0, total - tail.size)) {
                if (byte(i) == 0x50 && uint(i) == 0x06054b50L && i + 22 + word(i + 20) == total &&
                    uint(i + 4) == 0L && word(i + 8) == entries && word(i + 10) == entries &&
                    uint(i + 12) >= 46L * entries && uint(i + 12) + uint(i + 16) == i.toLong()) return true
            }
            return false
        }
    }
}
