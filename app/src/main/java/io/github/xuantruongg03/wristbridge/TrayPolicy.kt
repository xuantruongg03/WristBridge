package io.github.xuantruongg03.wristbridge

import java.util.UUID

internal enum class TrayOp(val label: String, val key: String) {
    REPLY("Trả lời", "reply"), DECLINE("Từ chối", "decline"), ANSWER("Nhận", "answer")
}

internal object TrayRules {
    fun offered(policy: InboxPolicy, entry: InboxEntry): List<TrayOp> {
        if (!policy.enabled || policy.level == AlertLevel.APP) return emptyList()
        val chat = when (entry.pkg) {
            ZALO -> policy.zalo
            MESSENGER -> policy.messenger
            else -> false
        }
        val c = entry.card
        if (!c.ring) return if (chat && policy.trayReplies && c.reply)
            listOf(TrayOp.REPLY) else emptyList()
        // parse() only assigns the dialer label after checking Android's default dialer package.
        if (!policy.calls || !policy.trayCalls || (!chat && c.app != "Điện thoại")) return emptyList()
        return buildList {
            if (c.decline) add(TrayOp.DECLINE)
            if (c.answer) add(TrayOp.ANSWER)
        }
    }

    // Only plain text typed or picked by the user. Never interpret reply text as a call command.
    fun reply(raw: CharSequence?): String? {
        if (raw == null || raw.length !in 1..500) return null
        return raw.toString().trim().takeIf {
            it.isNotBlank() && it.any { c -> c.category != CharCategory.FORMAT && !c.isWhitespace() } &&
                it.none { c -> c.isISOControl() && c != '\n' && c != '\r' && c != '\t' }
        }
    }

    fun numberHint(title: String, body: String): String? {
        if (!Regex("""\+?[\d ()-]{7,24}""").matches(title.trim()) ||
            DirectAlerts.privateText.containsMatchIn(body)) return null
        val digits = title.filter(Char::isDigit)
        return if (digits.length in 7..15) "Số …" + digits.takeLast(3) else null
    }
}

internal data class TrayTicket(val tag: String, val op: TrayOp, val until: Long, val demo: Boolean)

// In-memory capabilities. Android and a companion may both mirror the same PendingIntent.
// Consume all buttons for that one notification atomically, without affecting other chats.
internal class TrayTickets {
    private val issued = mutableMapOf<String, TrayTicket>()
    fun issue(tag: String, op: TrayOp, until: Long, demo: Boolean): String {
        val id = UUID.randomUUID().toString()
        issued[id] = TrayTicket(tag,op,until,demo)
        return id
    }
    fun revoke(tag: String) { issued.entries.removeAll { it.value.tag == tag } }
    fun clear() { issued.clear() }
    fun take(id: String, at: Long): TrayTicket? {
        val ticket = issued[id] ?: return null
        revoke(ticket.tag)
        return ticket.takeIf { at < ticket.until }
    }
}
