package io.github.xuantruongg03.wristbridge.protocol

import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom

enum class InstallStep { PREPARE, MASS, TRANSFER, RESULT }

/** A successful socket write is not an acknowledgement from the watch. */
data class TransferProgress(
    val total: Int,
    val sliceBytes: Int,
    val offset: Int,
    val window: Int,
    val ackMs: Int,
    val written: Int = 0,
    val acknowledged: Int = 0,
    val retransmits: Int = 0
)

/**
 * One instance per paired RFCOMM socket, immediately after VersionProbe.exchange.
 * Calls are serialized by the foreground service. No pairing or account changes.
 */
interface WatchSession : Closeable {
    val config: L1Probe.Config
    fun authenticate(secret: ByteArray)
    fun listApps(): List<WatchApp>
    fun hasMochi(file: RpkPackage): Boolean = throw WatchFailure("Phiên này chưa hỗ trợ mặt đồng hồ.")
    fun postNotice(notice: WatchNotice): Boolean = false
    fun idle()
    fun install(rpk: RpkPackage, step: (InstallStep) -> Unit, progress: (TransferProgress) -> Unit)

    companion object {
        fun start(input: InputStream, output: OutputStream, version: Int): WatchSession {
            verify(version in 2..3, "Chưa hỗ trợ thiết lập phiên với phiên bản SPP này.")
            val config = L1Probe.negotiate(input, output)
            return SppSession(SppTransport(input, output, config), config)
        }
    }
}

private class SppSession(private val link: SppTransport, override val config: L1Probe.Config) : WatchSession {
    private var active = false
    private var listed = false

    /** Consumes the caller's temporary 16-byte key. */
    override fun authenticate(secret: ByteArray) {
        val phone = ByteArray(16)
        try {
            check(!active && link.keys == null)
            SecureRandom().nextBytes(phone)
            val response = link.request(1, 26, command(1, 26) {
                nested(30) { bytes(1, phone) }
            }).nested(31)
            val watch = response.bytes(1)
            val keys = SessionKeys.derive(secret, phone, watch, response.bytes(2))
            secret.fill(0)
            link.keys = keys
            val confirm = link.request(1, 27, keys.confirmation(phone, watch))
            verify(confirm.nested(33).int(1) == 1, "Đồng hồ không xác nhận phiên. Kiểm tra AuthKey.")
            link.activate()
            active = true
        } finally {
            secret.fill(0)
            phone.fill(0)
        }
    }

    override fun listApps(): List<WatchApp> {
        check(active)
        // Some firmwares expose only System.GET_ORDERED_APP_LIST.
        val primary = try {
            link.request(20, 0, command(20, 0)).nested(1)
        } catch (_: AppListUnavailable) {
            null
        }
        val list = primary ?: link.request(2, 29, command(2, 29)).nested(10)
        val items = list.list(1)
        verify(items.size <= 1024)
        return items.map { item ->
            val id = item.text(1)
            verify(id.length in 1..255 && id.none { it.isISOControl() })
            val nameField = if (primary == null) 2 else 5
            val name = if (item.has(nameField)) item.text(nameField).take(128).filterNot { it.isISOControl() } else ""
            WatchApp(id, name.ifBlank { id }, if (primary != null && item.has(3)) item.number(3) else 0)
        }.sortedBy { it.label.lowercase() }.also { listed = true }
    }

    override fun hasMochi(file: RpkPackage): Boolean {
        check(active && listed)
        return checkNotNull(file.dial).inList(link.request(4, 0, command(4, 0)))
    }

    override fun postNotice(notice: WatchNotice): Boolean {
        check(active && listed)
        return link.notice(notice.encodePacket())
    }

    override fun idle() {
        check(active)
        link.idle()
    }

    override fun install(
        rpk: RpkPackage,
        step: (InstallStep) -> Unit,
        progress: (TransferProgress) -> Unit
    ) {
        check(active && listed)
        step(InstallStep.PREPARE)
        rpk.checkSnapshot()
        val dial = rpk.dial
        val suggested = if (dial != null) {
            verify(!hasMochi(rpk), "Mã mặt ${dial.id} đã có trên đồng hồ. Giữ nguyên mặt hiện tại.")
            dial.prepare(link.request(4, 4, dial.request(rpk.size)))
        } else prepareApp(rpk)

        transferFile(rpk, suggested, step, progress)
    }

    private fun prepareApp(rpk: RpkPackage): Int? {
        val permission = link.request(20, 1, command(20, 1) {
            nested(2) {
                text(1, rpk.packageName)
                number(2, rpk.versionCode)
                number(3, rpk.size.toLong())
            }
        }).nested(3)
        ready(permission.int(1))
        return permission.optional(2)
    }

    private fun transferFile(rpk: RpkPackage, suggested: Int?, step: (InstallStep) -> Unit,
                             progress: (TransferProgress) -> Unit) {

        step(InstallStep.MASS)
        val transfer = link.request(22, 0, command(22, 0) {
            nested(1) {
                number(1, if (rpk.isFace) 16 else 64)
                bytes(2, rpk.md5)
                number(3, rpk.size.toLong())
            }
        }).nested(2)
        ready(transfer.int(2))
        verify(MessageDigest.isEqual(rpk.md5, transfer.bytes(1)), "Đồng hồ xác nhận một tệp khác.")
        verify((transfer.optional(3) ?: 0) == 0, "Đồng hồ yêu cầu chế độ nén chưa hỗ trợ.")
        val negotiated = transfer.optional(5) ?: suggested ?: 244
        val sliceSize = minOf(link.packetSize, negotiated,
            if (rpk.isFace) suggested ?: link.packetSize else link.packetSize)
        val offset = transfer.optional(4) ?: 0
        val result = MassSlices(rpk, offset, sliceSize).use { slices ->
            step(InstallStep.TRANSFER)
            link.transfer(slices, progress) { step(InstallStep.RESULT) }
        }
        if (rpk.dial != null) return rpk.dial.confirm(result)
        val code = result.int(1)
        if (code != 0) throw WatchFailure(when (code) {
            1 -> "Đồng hồ báo cài đặt thất bại."
            2 -> "Đồng hồ từ chối xác minh gói RPK."
            else -> "Đồng hồ báo lỗi cài đặt · mã $code."
        })
        val app = if (result.has(3)) result.nested(3) else null
        val id = app?.text(1) ?: if (result.has(2)) result.text(2) else null
        if (id == null) {
            // A bare success code is ambiguous. Require a matching package + version on reread.
            verify(listApps().any { it.packageName == rpk.packageName && it.versionCode == rpk.versionCode },
                "Chưa xác nhận được gói vừa cài. Hãy kiểm tra trên đồng hồ.")
        } else {
            verify(id == rpk.packageName && (app?.has(3) != true || app.number(3) == rpk.versionCode),
                "Kết quả cài đặt không khớp với gói đã chọn.")
        }
    }

    override fun close() {
        active = false
        link.close()
    }
}
