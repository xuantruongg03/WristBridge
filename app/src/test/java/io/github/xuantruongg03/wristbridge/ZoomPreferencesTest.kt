package io.github.xuantruongg03.wristbridge

import android.content.SharedPreferences
import java.lang.reflect.Proxy
import org.junit.Assert.*
import org.junit.Test

class ZoomPreferencesTest {
    // Only the preferences file survives a simulated process recreation.
    private fun reopen(file: MutableMap<String, Any>): SharedPreferences {
        val type = SharedPreferences::class.java
        val editor = SharedPreferences.Editor::class.java
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            when (method.name) {
                "getInt", "getString", "getBoolean" -> file[args[0]] ?: args[1]
                "edit" -> Proxy.newProxyInstance(editor.classLoader, arrayOf(editor)) { proxy, op, a ->
                    when (op.name) {
                        "putInt", "putString" -> { file[a[0] as String] = a[1]; proxy }
                        "remove" -> { file.remove(a[0]); proxy }
                        "apply" -> null
                        else -> error(op.name)
                    }
                }
                else -> error(method.name)
            }
        } as SharedPreferences
    }

    @Test fun noImplicitModelForANewPhoneAndRespectExistingProfiles() {
        val file = mutableMapOf<String, Any>()
        val prefs = reopen(file)
        val models = listOf(WatchModels.s5, WatchModel("Amazfit Cheetah (Round)", "Amazfit", "Zepp", "", WatchMode.ZEPP))
        assertEquals(WatchModels.unselected, WatchModels.restore(models,prefs))
        WatchModels.saveZoom(prefs,WatchModels.s5.name,1)
        assertEquals(WatchModels.s5, WatchModels.restore(models,prefs))
        file["zepp"] = true
        assertEquals(models.last(), WatchModels.restore(models,prefs))
        file["watchModel"] = "unavailable"
        assertEquals(WatchModels.unselected, WatchModels.restore(models,prefs))
    }

    @Test fun eachModelRetainsItsSavedScaleWhenReopened() {
        val file = mutableMapOf<String, Any>()
        val phone = reopen(file)
        val s5 = WatchModels.s5
        val cheetah = WatchModel("Amazfit Cheetah (Round)", "Amazfit", "Zepp", "", WatchMode.ZEPP)
        assertEquals(0, WatchModels.selectedZoom(phone))
        WatchModels.saveZoom(phone, s5.name, 1)
        assertEquals(1, WatchModels.selectedZoom(reopen(file)))
        WatchModels.select(phone, cheetah)
        assertEquals(0, WatchModels.selectedZoom(phone))
        WatchModels.saveZoom(phone, cheetah.name, -2)
        assertEquals(-2, WatchModels.selectedZoom(reopen(file)))
        WatchModels.select(phone, s5)
        assertEquals(1, WatchModels.selectedZoom(reopen(file)))
        WatchModels.saveZoom(phone, s5.name, 0)
        assertEquals(0, WatchModels.selectedZoom(reopen(file)))
        assertEquals(-2, WatchModels.zoom(phone, cheetah.name))
    }

    @Test fun invalidLevelsCannotIndexThePreviewOrAffectOtherSettings() {
        val file = mutableMapOf<String, Any>("watchZoom.${WatchModels.s5.name}" to 999, "seconds" to 5)
        val prefs = reopen(file)
        assertEquals(0, WatchModels.selectedZoom(prefs))
        assertThrows(IllegalArgumentException::class.java) { WatchModels.saveZoom(prefs, WatchModels.s5.name, -3) }
        assertEquals(5, prefs.getInt("seconds", 0))
    }
}
