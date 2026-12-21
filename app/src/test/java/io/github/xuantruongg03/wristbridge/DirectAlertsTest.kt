package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test

class DirectAlertsTest {
    private var now = 1797821234000L
    private val alerts = DirectAlerts { now }
    private fun enable(level: AlertLevel = AlertLevel.APP) {
        alerts.listener(true)
        alerts.configure(level, mapOf("selected" to "Trò chuyện"))
        alerts.start("S5")
    }
    private fun post(key: String, text: String = "Hẹn gặp", pkg: String = "selected", id: String = "S5") {
        alerts.offer(id,key,pkg,"Chào",text,now)
    }
    @Test fun optInBoundToWatchAndPackageAndNoReplay() {
        alerts.start("S5")
        assertFalse(alerts.enabled("S5"))
        post("early")
        enable()
        post("x",pkg = "other")
        post("y",id = "other")
        assertNull(alerts.poll("S5"))
        post("z")
        post("z")
        val item = alerts.poll("S5")!!
        assertEquals("Trò chuyện",item.title)
        assertFalse(item.body.contains("Hẹn"))
        assertNull(alerts.poll("S5"))
        alerts.delivered("S5",item,true)
        assertEquals(1,alerts.status.value.acknowledged)
        post("pending")
        alerts.listener(false)
        assertFalse(alerts.enabled("S5"))
        enable()
        assertNull(alerts.poll("S5"))
    }
    @Test fun levelsRedactAndFiltersSkipCommonSecrets() {
        enable(AlertLevel.TITLE)
        post("title")
        val title = alerts.poll("S5")!!
        assertEquals("Chào",title.title)
        assertFalse(title.body.contains("Hẹn"))
        enable(AlertLevel.BODY)
        for (code in listOf("1 2 3 4 5 6","OTP", "Verification code", "Mã xác thực", "Giao dịch", "123-456")) {
            post(code, code)
        }
        assertNull(alerts.poll("S5"))
        post("ok")
        assertEquals("Hẹn gặp",alerts.poll("S5")!!.body)
        assertFalse(alerts.status.value.toString().contains("Hẹn"))
    }
    @Test fun expireCapAndCancelOnStop() {
        enable(AlertLevel.BODY)
        post("old")
        now += 21_000
        assertNull(alerts.poll("S5"))
        repeat(15) { post("key$it","tin $it") }
        val first = alerts.poll("S5")!!
        assertEquals("tin 7",first.body)
        alerts.stop()
        assertFalse(alerts.current("S5",first))
        assertNull(alerts.poll("S5"))
    }
}
