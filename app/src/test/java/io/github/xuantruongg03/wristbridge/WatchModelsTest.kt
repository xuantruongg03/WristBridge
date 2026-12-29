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
}
