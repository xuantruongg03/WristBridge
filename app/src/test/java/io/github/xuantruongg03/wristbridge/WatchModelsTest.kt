package io.github.xuantruongg03.wristbridge

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class WatchModelsTest {
    private val models = WatchModels.models(JSONObject(File("../cheetah/catalog/zepp-models.json").readText()))

    @Test fun catalogAndModeBoundaries() {
        assertEquals(models.size, models.map { it.name }.toSet().size)
        assertEquals(WatchModels.s5, models.single { it.mode == WatchMode.S5 })
        assertTrue(models.any { it.matches("s4 sport") && it.xms })
        assertTrue(models.any { it.matches("Redmi Watch 5") && it.xms })
        assertTrue(models.any { it.matches("Smart Band") && !it.xms && !it.zepp })
        assertTrue(models.filter { it.brand == "Khác" }.all { !it.xms && !it.zepp })
        assertTrue(models.none { it.zepp && it.xms })
        assertEquals(32, models.count { it.zepp })
        assertEquals("454 × 454", models.single { it.matches("cheetah round") }.screen)
        assertEquals("390 × 450", models.single { it.matches("gts4") }.screen)
        assertTrue(models.any { it.matches("t rex 3 pro 44") && it.zepp })
        assertTrue(models.any { it.matches("balance 2") && it.zepp })
    }

    @Test fun notificationProfilesUseActualCompanionWithoutChangingMapProfile() {
        val unset = WatchModels.noticeModel(models,null,WatchModels.unselected)
        assertEquals(WatchModels.unselected,unset)
        assertFalse(unset.xms)
        assertFalse(unset.directNotices)
        assertEquals(unset, WatchModels.noticeModel(models,"removed", WatchModels.s5))
        val cheetah = WatchModels.noticeModel(models,null,models.single { it.matches("cheetah round") })
        assertEquals("Zepp",cheetah.companion)
        assertFalse(cheetah.xms)
        assertEquals(cheetah,WatchModels.noticeModel(models,cheetah.name,WatchModels.s5))
        val xiaomi = WatchModels.noticeModel(models,"Xiaomi Watch S4",cheetah)
        assertTrue(xiaomi.xms)
        assertFalse(xiaomi.directNotices)
        assertTrue(WatchModels.s5.directNotices)
        assertEquals("Galaxy Wearable", WatchModels.noticeModel(models,"Samsung Galaxy Watch",unset).companion)
        assertTrue(models.none { "S5" in it.alertSubtitle })
    }
}
