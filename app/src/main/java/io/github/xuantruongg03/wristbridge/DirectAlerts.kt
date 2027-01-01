package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.WatchNotice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal enum class AlertLevel(val label: String) {
    APP("Tên ứng dụng"), TITLE("Tên và tiêu đề"), BODY("Cả nội dung")
}

internal data class AlertStatus(
    val active: Boolean = false, val level: AlertLevel = AlertLevel.APP,
    val apps: Map<String, String> = emptyMap(), val acknowledged: Int = 0,
    val listening: Boolean = false, val result: String = ""
)

// Session-only consent. No storage, no replay on reconnect, no notification text in StateFlow.
internal class DirectAlerts(private val clock: () -> Long = System::currentTimeMillis) {
    private val mutable = MutableStateFlow(AlertStatus())
    val status = mutable.asStateFlow()
    private var watch: String? = null
    private val pending = ArrayDeque<WatchNotice>()
    private val seen = LinkedHashSet<String>()
    private var sending: WatchNotice? = null
    private var uid = ((clock() / 1000) % 1_000_000_000).toInt()
    private var since = 0L

    @Synchronized fun listener(connected: Boolean) {
        if (!connected) stop()
        mutable.value = mutable.value.copy(listening = connected)
    }

    @Synchronized fun configure(level: AlertLevel, apps: Map<String, String>) {
        stop()
        mutable.value = mutable.value.copy(level = level, apps = apps.toMap(), result = "")
    }

    @Synchronized fun start(id: String) {
        val config = mutable.value
        if (!config.listening || config.apps.isEmpty() || id.isBlank()) return
        stop()
        watch = id
        since = clock()
        mutable.value = config.copy(active = true, acknowledged = 0, result = "")
    }

    @Synchronized fun stop() {
        watch = null
        pending.clear()
        seen.clear()
        sending = null
        mutable.value = mutable.value.copy(active = false)
    }

    @Synchronized fun enabled(id: String) = watch == id && mutable.value.active

    @Synchronized fun offer(id: String, key: String, pkg: String, title: String, text: String, at: Long) {
        if (!enabled(id) || at < since || clock() - at !in -1000L..20_000L) return
        val config = mutable.value
        val app = config.apps[pkg] ?: return
        if (pkg.length !in 1..255 || key.isEmpty() || !seen.add(key)) return
        if (seen.size > 128) seen.remove(seen.first())
        if (title.length > 1024 || text.length > 4096 || privateText.containsMatchIn("$title $text")) return
        val showTitle = config.level != AlertLevel.APP
        val label = app.clean(64)
        enqueue(WatchNotice(++uid, pkg, label, if (showTitle) title.clean(96).ifBlank { label } else label,
            if (config.level == AlertLevel.BODY) text.clean(280) else "Có thông báo mới", at))
    }

    @Synchronized fun test(id: String) {
        if (enabled(id)) enqueue(WatchNotice(++uid, "io.github.xuantruongg03.wristbridge",
            "WristBridge", "Kết nối trực tiếp", "Đây là thông báo thử qua Bluetooth.", clock()))
    }

    private fun enqueue(notice: WatchNotice) {
        if (pending.size >= 8) pending.removeFirst()
        pending.addLast(notice)
        mutable.value = mutable.value.copy(result = "Đang chờ gửi qua Bluetooth")
    }

    @Synchronized fun poll(id: String): WatchNotice? {
        if (!enabled(id)) return null
        while (pending.isNotEmpty()) {
            val item = pending.removeFirst()
            if (clock() - item.posted in -1000L..20_000L) {
                sending = item
                return item
            }
        }
        return null
    }

    @Synchronized fun current(id: String, notice: WatchNotice) = enabled(id) && sending === notice

    @Synchronized fun delivered(id: String, notice: WatchNotice, ack: Boolean) {
        if (!current(id, notice)) return
        sending = null
        val s = mutable.value
        mutable.value = s.copy(acknowledged = s.acknowledged + if (ack) 1 else 0,
            result = if (ack) "Đồng hồ đã nhận gói Bluetooth. Hãy kiểm tra màn hình đồng hồ." else "Chưa xác nhận gói thông báo.")
    }

    companion object {
        internal val privateText = Regex(
            """(?i)(?:otp|2fa|passcode|password|verification|security code|sign.in code|login code|authenticat|mật khẩu|mã (?:pin|xác|bảo|đăng|giao|dùng)|giao dịch|số dư|(?:\p{Nd}[\s.\-]*){4})"""
        )
        private fun String.clean(limit: Int) = replace(Regex("""[\p{Cc}\p{Cf}]+"""), " ").trim()
            .take(limit).trimEnd { it.isHighSurrogate() }
    }
}
