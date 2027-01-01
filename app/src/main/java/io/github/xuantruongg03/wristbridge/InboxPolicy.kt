package io.github.xuantruongg03.wristbridge

import java.util.UUID

internal const val ZALO = "com.zing.zalo"
internal const val MESSENGER = "com.facebook.orca"

internal data class InboxPolicy(
    val enabled: Boolean = false,
    val zalo: Boolean = true,
    val messenger: Boolean = true,
    val calls: Boolean = true,
    val level: AlertLevel = AlertLevel.APP,
    val trayReplies: Boolean = false,
    val trayCalls: Boolean = false
) {
    val hasSource get() = zalo || messenger || calls
    fun normalized(): InboxPolicy {
        val on = enabled && hasSource
        val visible = on && level != AlertLevel.APP
        return copy(enabled = on, trayReplies = visible && (zalo || messenger) && trayReplies,
            trayCalls = visible && calls && trayCalls)
    }
    fun source(pkg: String, dialer: String?): String? = when (pkg) {
        ZALO -> if (zalo) "Zalo" else null
        MESSENGER -> if (messenger) "Messenger" else null
        else -> if (calls && pkg.isNotBlank() && pkg == dialer) "Điện thoại" else null
    }
}

internal enum class RingKey { ANSWER, DECLINE }
internal object InboxRules {
    val replies = listOf("Được nhé", "Đang bận, mình gọi lại sau.", "Mình đang trên đường.", "Cảm ơn bạn!")
    fun reply(op: String) = replies.getOrNull(when (op) {
        "reply0" -> 0
        "reply1" -> 1
        "reply2" -> 2
        "reply3" -> 3
        else -> -1
    })

    fun clean(s: String, n: Int) = s.replace(Regex("""[\p{Cc}\p{Cf}]+"""), " ").trim()
        .take(n).trimEnd { it.isHighSurrogate() }
    fun ringKey(text: String) = when (clean(text, 80).lowercase()) {
        "answer", "accept", "answer call", "accept call", "nghe", "nhận", "nhận cuộc gọi",
        "trả lời", "chấp nhận" -> RingKey.ANSWER
        "decline", "reject", "decline call", "reject call", "từ chối", "từ chối cuộc gọi" -> RingKey.DECLINE
        else -> null
    }

    // A message saying "call me" must never expose call controls.
    fun incoming(type: Int, category: Boolean, ongoing: Boolean, fullScreen: Boolean,
                 accept: Boolean, reject: Boolean, text: String): Boolean {
        if (type != 0) return type == 1 // Android CallStyle.INCOMING, never ONGOING or SCREENING.
        if (!category && !(accept && reject && (ongoing || fullScreen))) return false
        val lower = text.lowercase()
        if (listOf("missed", "ongoing", "outgoing", "calling…", "cuộc gọi nhỡ", "đang gọi đi",
                "đang diễn ra", "kết thúc", "đã kết thúc", "call ended").any { it in lower }) return false
        return accept || (category && fullScreen) ||
            listOf("incoming", "gọi đến", "đang gọi cho bạn", "đổ chuông").any { it in lower }
    }
}

internal data class InboxCard(
    val app: String, val title: String, val body: String,
    val ring: Boolean, val reply: Boolean, val answer: Boolean, val decline: Boolean
) {
    fun allows(op: String) = when (op) {
        "answer" -> ring && answer
        "decline" -> ring && decline
        else -> !ring && reply && InboxRules.reply(op) != null
    }
}
internal data class InboxEntry(
    val sourceKey: String, val pkg: String, val posted: Long, val until: Long,
    val card: InboxCard, val tag: String = UUID.randomUUID().toString()
)

// All operations run on the main looper. Never retain a PendingIntent or an Android
// notification. A grant belongs to the last card displayed to one authorized peer.
internal class InboxQueue {
    private val entries = linkedMapOf<String, InboxEntry>()
    private data class Grant(val peer: String, val entry: InboxEntry, val code: String, val until: Long)
    private var grant: Grant? = null
    fun revoke() { grant = null }
    fun lookup(key: String) = entries[key]
    fun remove(key: String): InboxEntry? {
        if (grant?.entry?.sourceKey == key) revoke()
        return entries.remove(key)
    }
    fun clear(): List<InboxEntry> {
        revoke()
        return entries.values.toList().also { entries.clear() }
    }
    fun put(e: InboxEntry): List<InboxEntry> {
        val old = remove(e.sourceKey)
        entries[e.sourceKey] = e
        val discarded = mutableListOf<InboxEntry>()
        if (old != null) discarded.add(old)
        if (entries.size > 8) remove(entries.keys.first())?.let { discarded.add(it) }
        return discarded
    }
    fun expire(now: Long) = entries.values.filter { now >= it.until }.onEach { remove(it.sourceKey) }
    fun newest() = entries.values.toList().asReversed().sortedByDescending { it.card.ring }
    fun grant(peer: String, entry: InboxEntry, now: Long): String {
        val code = UUID.randomUUID().toString()
        grant = Grant(peer, entry, code, minOf(entry.until, now + if (entry.card.ring) 20_000L else 45_000L))
        return code
    }
    fun take(peer: String, code: String, op: String, now: Long): InboxEntry? {
        val g = grant ?: return null
        if (g.peer != peer || g.code != code) return null
        revoke()
        return g.entry.takeIf { now < g.until && entries[it.sourceKey] === it && it.card.allows(op) }
    }
}
