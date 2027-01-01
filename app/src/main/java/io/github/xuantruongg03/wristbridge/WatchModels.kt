package io.github.xuantruongg03.wristbridge

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import org.json.JSONObject

internal enum class WatchMode { S5, XMS, ZEPP, NOTICES }

internal data class WatchModel(
    val name: String,
    val brand: String,
    val companion: String,
    val appId: String,
    val mode: WatchMode = WatchMode.NOTICES,
    val screen: String = ""
) {
    val xms get() = mode == WatchMode.S5 || mode == WatchMode.XMS
    val zepp get() = mode == WatchMode.ZEPP
    val directNotices get() = mode == WatchMode.S5
    val alertSubtitle get() = if (xms) "$companion · Thông báo và WristKit" else "$companion · Thông báo"
    val subtitle get() = when (mode) {
        WatchMode.S5 -> "Mi Fitness · Bản đồ WristKit"
        WatchMode.XMS -> "Mi Fitness · Thử kết nối XMS"
        WatchMode.ZEPP -> "Zepp OS · Bản đồ thử nghiệm · $screen"
        WatchMode.NOTICES -> "$companion · Thông báo"
    }
    fun matches(query: String): Boolean {
        val fields = "$brand $name $companion".filter(Char::isLetterOrDigit)
        return fields.contains(query.filter(Char::isLetterOrDigit), ignoreCase = true)
    }
}

internal object WatchModels {
    private const val ZEPP = "com.huami.watch.hmwatchmanager"
    private const val ROUND = "Amazfit Cheetah (Round)"
    private fun mi(name: String, mode: WatchMode) =
        WatchModel(name, "Xiaomi", "Mi Fitness", MI_FITNESS, mode)
    val s5 = mi("Xiaomi Watch S5 · 46 mm Global", WatchMode.S5)

    val unselected = WatchModel("Chọn đồng hồ", "", "Ứng dụng ghép đôi", "")

    // The notification guide can target another device without changing the map profile.
    fun noticeModel(list: List<WatchModel>, selected: String?, planner: WatchModel): WatchModel {
        val name = selected ?: return planner
        return list.firstOrNull { it.name == name } ?: unselected
    }

    fun read(context: Context): List<WatchModel> =
        context.assets.open("zepp-models.json").bufferedReader().use { models(JSONObject(it.readText())) }

    fun models(catalog: JSONObject) = buildList {
        add(s5)
        listOf("Xiaomi Watch S4", "Xiaomi Watch S4 41 mm", "Xiaomi Watch S4 Sport",
            "Xiaomi Watch S3", "Redmi Watch 5", "Xiaomi Vela khác").forEach { add(mi(it, WatchMode.XMS)) }
        listOf("Redmi Watch 4", "Xiaomi Smart Band", "Xiaomi / Redmi khác").forEach {
            add(mi(it, WatchMode.NOTICES))
        }
        for (name in catalog.keys().asSequence().sorted()) {
            val size = catalog.getJSONObject(name)
            add(WatchModel(name, "Amazfit", "Zepp", ZEPP, WatchMode.ZEPP,
                "${size.getInt("w")} × ${size.getInt("h")}"))
        }
        add(WatchModel("Amazfit khác", "Amazfit", "Zepp", ZEPP))
        add(WatchModel("Samsung Galaxy Watch", "Khác", "Galaxy Wearable", "com.samsung.android.app.watchmanager"))
        add(WatchModel("Google Pixel Watch", "Khác", "Pixel Watch", "com.google.android.apps.wear.companion"))
        add(WatchModel("Garmin", "Khác", "Garmin Connect", "com.garmin.android.apps.connectmobile"))
        add(WatchModel("Huawei Watch / Band", "Khác", "Huawei Health", "com.huawei.health"))
        add(WatchModel("HONOR Watch", "Khác", "HONOR Health", "com.hihonor.health"))
        add(WatchModel("COROS", "Khác", "COROS", "com.yf.smart.coros.dist"))
        add(WatchModel("Polar", "Khác", "Polar Flow", "fi.polar.polarflow"))
        add(WatchModel("Suunto", "Khác", "Suunto", "com.stt.android.suunto"))
        add(WatchModel("Đồng hồ khác", "Khác", "Ứng dụng ghép đôi", ""))
    }

    private fun selectedName(prefs: SharedPreferences): String {
        val fallback = when {
            prefs.getBoolean("zepp", false) -> ROUND
            // Older versions saved zoom for the original default without a model key.
            prefs.getInt("watchZoom.${s5.name}", Int.MIN_VALUE) in -2..2 -> s5.name
            else -> unselected.name
        }
        return prefs.getString("watchModel", fallback) ?: fallback
    }

    fun restore(list: List<WatchModel>, prefs: SharedPreferences): WatchModel {
        val name = selectedName(prefs)
        return list.find { it.name == name } ?: unselected
    }

    // Use the same stable model names as the picker, even before the first pairing.
    @JvmStatic fun selectedZoom(prefs: SharedPreferences) = zoom(prefs, selectedName(prefs))

    fun zoom(prefs: SharedPreferences, model: String): Int =
        prefs.getInt("watchZoom.$model", 0).takeIf { it in -2..2 } ?: 0

    fun saveZoom(prefs: SharedPreferences, model: String, level: Int) {
        require(level in -2..2)
        prefs.edit { putInt("watchZoom.$model", level) }
    }

    fun select(prefs: SharedPreferences, watch: WatchModel) {
        prefs.edit {
            putString("watchModel", watch.name)
            remove("zepp")
        }
    }
}

@Composable
internal fun WatchPicker(list: List<WatchModel>, active: WatchModel, subtitle: String = active.subtitle, choose: (WatchModel) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(onClick = { open = true }, shape = RoundedCornerShape(18.dp),
        color = colors.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(active.name, fontWeight = FontWeight.Bold)
                Text(if (active == WatchModels.unselected) "Tìm theo tên mẫu hoặc hãng" else subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Text(if (active == WatchModels.unselected) "Chọn" else "Đổi", Modifier.padding(start = 10.dp), fontWeight = FontWeight.SemiBold)
        }
    }
    if (!open) return
    var search by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf("") }
    val results = remember(search, brand, list) {
        list.filter { (brand.isBlank() || it.brand == brand) && it.matches(search) }
    }
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Chọn đồng hồ") },
        text = {
            Column {
                OutlinedTextField(search, { search = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, null) }, placeholder = { Text("Tên mẫu hoặc hãng") })
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Xiaomi", "Amazfit", "Khác").forEach { label ->
                        Surface(selected = brand == label, onClick = { brand = if (brand == label) "" else label },
                            shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f),
                            color = if (brand == label) colors.primaryContainer else colors.surfaceVariant) {
                            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                if (results.isEmpty()) Text("Không tìm thấy mẫu. Thử bỏ bộ lọc hoặc chọn Đồng hồ khác.")
                LazyColumn(Modifier.heightIn(max = 350.dp)) {
                    items(results, key = { it.name }) { row ->
                        Surface(onClick = { open = false; choose(row) }, color = colors.surfaceContainerHigh) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.name, fontWeight = FontWeight.SemiBold)
                                    Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                }
                                if (active == row) Icon(Icons.Default.Check, "Đang chọn", tint = colors.primary)
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Đóng") } }
    )
}

@Composable
internal fun CompanionButton(watch: WatchModel) {
    if (watch.appId.isEmpty()) return
    val context = LocalContext.current
    OutlinedButton(onClick = {
        val intent = context.packageManager.getLaunchIntentForPackage(watch.appId)
        if (intent == null || runCatching { context.startActivity(intent) }.isFailure) {
            Toast.makeText(context, "Hãy mở ${watch.companion} trên điện thoại để kiểm tra ghép đôi.", Toast.LENGTH_LONG).show()
        }
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Mở ${watch.companion}") }
}
