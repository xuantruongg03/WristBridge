package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test

class TrayPolicyTest {
    private val enabled = InboxPolicy(enabled = true, level = AlertLevel.TITLE,
        trayReplies = true, trayCalls = true)
    private val message = InboxEntry("thread", ZALO, 1, 300_000,
        InboxCard("Zalo", "Hà", "Chào", false, true, false, false))
    private val call = InboxEntry("call", MESSENGER, 2, 45_000,
        InboxCard("Messenger", "An", "Cuộc gọi đến", true, false, true, true))

    @Test fun upgradeDoesNotEnableActions() {
        val before = InboxPolicy(enabled = true, level = AlertLevel.BODY)
        assertTrue(TrayRules.offered(before,message).isEmpty())
        assertTrue(TrayRules.offered(before,call).isEmpty())
        for (p in listOf(enabled.copy(enabled = false),enabled.copy(level = AlertLevel.APP),
            enabled.copy(zalo = false,messenger = false,calls = false))) {
            assertFalse(p.normalized().trayCalls)
            assertFalse(p.normalized().trayReplies)
            assertTrue(TrayRules.offered(p.normalized(),message).isEmpty())
            assertTrue(TrayRules.offered(p.normalized(),call).isEmpty())
        }
    }

    @Test fun independentControlsRequireCompatibleSourceActions() {
        assertEquals(listOf(TrayOp.REPLY), TrayRules.offered(enabled,message))
        assertEquals(listOf(TrayOp.REPLY), TrayRules.offered(enabled,message.copy(pkg = MESSENGER)))
        assertTrue(TrayRules.offered(enabled,message.copy(pkg = "wrong")).isEmpty())
        assertTrue(TrayRules.offered(enabled,message.copy(card = message.card.copy(reply = false))).isEmpty())
        assertTrue(TrayRules.offered(enabled.copy(trayReplies = false),message).isEmpty())
        assertTrue(TrayRules.offered(enabled.copy(zalo = false),message).isEmpty())
        assertFalse(enabled.copy(zalo = false,messenger = false).normalized().trayReplies)
        assertFalse(enabled.copy(calls = false).normalized().trayCalls)
        assertEquals(listOf(TrayOp.DECLINE,TrayOp.ANSWER), TrayRules.offered(enabled.copy(trayReplies = false),call))
        assertEquals(listOf(TrayOp.ANSWER), TrayRules.offered(enabled,call.copy(card = call.card.copy(decline = false))))
        assertEquals(listOf(TrayOp.DECLINE), TrayRules.offered(enabled,call.copy(card = call.card.copy(answer = false))))
        assertTrue(TrayRules.offered(enabled.copy(messenger = false),call).isEmpty())
        assertTrue(TrayRules.offered(enabled,call.copy(pkg = "unknown")).isEmpty())
        val dialer = call.copy(pkg = "phone",card = call.card.copy(app = "Điện thoại"))
        assertEquals(2, TrayRules.offered(enabled.copy(zalo = false,messenger = false),dialer).size)
        assertTrue(TrayRules.offered(enabled.copy(trayCalls = false),call).isEmpty())
        assertTrue(TrayRules.offered(enabled.copy(calls = false),call).isEmpty())
        assertTrue(TrayRules.offered(enabled,call.copy(card = call.card.copy(answer = false,decline = false))).isEmpty())
    }

    @Test fun replyIsPlainTextAndNeverACallCommand() {
        assertEquals("Được nhé 🙂", TrayRules.reply("  Được nhé 🙂 "))
        assertEquals("answer", TrayRules.reply("answer"))
        assertEquals("decline", TrayRules.reply("decline"))
        assertEquals("A\nB", TrayRules.reply("A\nB"))
        assertEquals(500, TrayRules.reply("z".repeat(500))?.length)
        for (bad in listOf(null, "", "  ", "\u200f", "hey\u0000there", "z".repeat(501))) {
            assertNull(TrayRules.reply(bad))
        }
    }

    @Test fun phoneNumberHintsDoNotExposeFullNumberOrSensitiveText() {
        assertEquals("Số …678", TrayRules.numberHint("+84 901-234-678","Cuộc gọi đến"))
        assertNull(TrayRules.numberHint("Mã xác thực 01234567",""))
        assertNull(TrayRules.numberHint("0123456789","OTP 654321"))
        assertNull(TrayRules.numberHint("4321",""))
        assertNull(TrayRules.numberHint("Người gọi",""))
    }

    @Test fun pressingOneButtonInvalidatesTheOtherAndOnlyThatCall() {
        val tickets = TrayTickets()
        val accept = tickets.issue(call.tag,TrayOp.ANSWER,40000,false)
        val reject = tickets.issue(call.tag,TrayOp.DECLINE,40000,false)
        val reply = tickets.issue(message.tag,TrayOp.REPLY,300000,false)
        assertNull(tickets.take("answer",100))
        assertEquals(TrayOp.ANSWER,tickets.take(accept,100)?.op)
        assertNull(tickets.take(accept,101))
        assertNull(tickets.take(reject,102))
        assertEquals(message.tag,tickets.take(reply,200)?.tag)
    }

    @Test fun demosNeverBecomeRealActions() {
        val tickets = TrayTickets()
        val sample = tickets.issue("demo",TrayOp.REPLY,60000,true)
        val live = tickets.issue(message.tag,TrayOp.REPLY,300000,false)
        assertTrue(tickets.take(sample,1)!!.demo)
        assertNull(tickets.take(sample,2))
        assertFalse(tickets.take(live,3)!!.demo)
    }

    @Test fun replacementTimeoutAndResetInvalidateOutstandingTickets() {
        val tickets = TrayTickets()
        val before = tickets.issue(message.tag,TrayOp.REPLY,25000,false)
        tickets.revoke(message.tag)
        val after = tickets.issue("replacement",TrayOp.REPLY,25000,false)
        assertNull(tickets.take(before,1))
        assertNull(tickets.take(after,25000))
        val current = tickets.issue("latest",TrayOp.ANSWER,40000,false)
        tickets.clear()
        assertNull(tickets.take(current,1))
        assertNull(TrayTickets().take(current,1))
    }
}
