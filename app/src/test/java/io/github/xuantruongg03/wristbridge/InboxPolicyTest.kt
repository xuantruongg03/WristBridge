package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test

class InboxPolicyTest {
    private val chat = InboxCard("Zalo", "An", "Chào", false, true, false, false)
    private val ring = InboxCard("Messenger", "Lan", "Cuộc gọi đến", true, false, true, true)
    private fun entry(key: String = "1", card: InboxCard = chat, until: Long = 300_000L) =
        InboxEntry(key, if (card.ring) MESSENGER else ZALO, 1L, until, card)

    @Test fun explicitSourcesOnly() {
        val initial = InboxPolicy()
        assertFalse(initial.enabled)
        assertEquals(AlertLevel.APP, initial.level)
        val p = initial.copy(enabled=true)
        assertEquals("Zalo", p.source("com.zing.zalo",null))
        assertEquals("Messenger", p.source("com.facebook.orca",null))
        assertEquals("Điện thoại", p.source("phone","phone"))
        assertNull(p.source("com.zing.zalo.copy","phone"))
        assertNull(p.source("com.facebook.katana",null))
        assertNull(p.copy(calls=false).source("phone","phone"))
        val off = p.copy(zalo=false,messenger=false,calls=false)
        assertNull(off.source(ZALO,null))
        assertNull(off.source(MESSENGER,null))
        assertFalse(off.hasSource)
    }

    @Test fun onlyRingingCalls() {
        fun incoming(type: Int=0, category: Boolean=true, ongoing: Boolean=false,
                     fullScreen: Boolean=false, answer: Boolean=false, decline: Boolean=false,
                     text: String="") = InboxRules.incoming(type,category,ongoing,fullScreen,answer,decline,text)
        assertTrue(incoming(1,category=false))
        assertFalse(incoming(2,fullScreen=true,answer=true))
        assertFalse(incoming(3,answer=true,decline=true))
        assertTrue(incoming(text="Cuộc gọi đến"))
        assertTrue(incoming(category=false,ongoing=true,answer=true,decline=true))
        assertFalse(incoming(category=false,text="Cuộc gọi đến"))
        assertFalse(incoming(category=false,fullScreen=true,answer=true,text="Incoming"))
        assertFalse(incoming(fullScreen=true,text="Cuộc gọi nhỡ"))
        assertFalse(incoming(answer=true,text="Ongoing call"))
        assertFalse(incoming(ongoing=true,decline=true))
    }

    @Test fun exactActionLabelsAndReplies() {
        for (s in listOf("Nhận cuộc gọi"," Answer ", "TRẢ LỜI")) assertEquals(RingKey.ANSWER,InboxRules.ringKey(s))
        for (s in listOf("Từ chối","Decline")) assertEquals(RingKey.DECLINE,InboxRules.ringKey(s))
        for (s in listOf("Reply later","Decline with message","Từ chối và chặn","End call")) assertNull(InboxRules.ringKey(s))
        assertEquals(listOf("Được nhé", "Đang bận, mình gọi lại sau.", "Mình đang trên đường.", "Cảm ơn bạn!"),
            (0..3).map { InboxRules.reply("reply$it") })
        for (s in listOf("reply", "reply01", "reply4", "reply1 ", "archive", "Tin tự do")) assertNull(InboxRules.reply(s))
        assertFalse(chat.allows("answer"))
        assertFalse(ring.allows("reply0"))
        assertFalse(chat.copy(reply=false).allows("reply0"))
        assertFalse(ring.copy(decline=false).allows("decline"))
    }

    @Test fun grantsAreBoundToPeerAndSingleUse() {
        val q = InboxQueue()
        val first = entry()
        q.put(first)
        val code = q.grant("s5",first,0)
        assertNull(q.take("other",code,"reply0",1))
        assertNull(q.take("s5","wrong","reply0",1))
        assertSame(first,q.take("s5",code,"reply0",1))
        assertNull(q.take("s5",code,"reply0",2))
        val next = q.grant("s5",first,2)
        assertNull(q.take("s5",next,"reply123",3))
        assertNull(q.take("s5",next,"reply0",4))
    }

    @Test fun oldMessageCannotBeAnsweredAfterChangeOrRemoval() {
        for (op in listOf("replace", "remove", "revoke", "clear", "other")) {
            val e = entry()
            val q = InboxQueue()
            q.put(e)
            val token = q.grant("s5",e,1)
            when (op) {
                "replace" -> q.put(e.copy(posted=2))
                "remove" -> q.remove(e.sourceKey)
                "revoke" -> q.revoke()
                "clear" -> q.clear()
                "other" -> q.grant("s5",e,2)
            }
            assertNull(q.take("s5",token,"reply1",3))
        }
    }

    @Test fun shortTimeoutForCallsAndExpiredNotifications() {
        for ((e,t) in listOf(entry(card=ring) to 20000L, entry() to 45000L, entry(until=350L) to 350L)) {
            val q = InboxQueue()
            q.put(e)
            val op = if (e.card.ring) "answer" else "reply1"
            assertSame(e,q.take("s5",q.grant("s5",e,0),op,t-1))
            assertNull(q.take("s5",q.grant("s5",e,0),op,t))
        }
    }

    @Test fun prioritizeCallsAndBoundMemory() {
        val q = InboxQueue()
        val first = entry("0")
        q.put(first)
        val token = q.grant("s5",first,0)
        q.put(entry("1",ring,45_000))
        (2..8).forEach { q.put(entry("$it")) }
        assertNull(q.take("s5",token,"reply0",3))
        assertEquals(listOf("1","8","7","6","5","4","3","2"),q.newest().map { it.sourceKey })
        assertEquals("1",q.expire(45_000).single().sourceKey)
        assertEquals(7,q.expire(300_000).size)
        assertTrue(q.newest().isEmpty())
    }

    @Test fun sensitiveContentAndSafeTruncation() {
        for (s in listOf("Mã xác thực", "OTP", "5 8 9 7", "Mật khẩu", "Verification code")) {
            assertTrue(DirectAlerts.privateText.containsMatchIn(s))
        }
        assertFalse(DirectAlerts.privateText.containsMatchIn("Đến lúc 9h"))
        assertEquals("A B",InboxRules.clean("A\r\nB\u202e",10))
        assertEquals("A",InboxRules.clean("A🙂",2))
    }
}
