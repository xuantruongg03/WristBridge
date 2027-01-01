package io.github.xuantruongg03.wristbridge

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AlertScreen(state: ProbeState, client: WristKitClient, xms: WristKitStatus, connect: () -> Unit, disconnect: () -> Unit, back: () -> Unit, watch: () -> Unit) {
    val context = LocalContext.current
    val host = context.applicationContext as BridgeApp
    val manager = host.alerts
    val models = remember { WatchModels.read(context) }
    val prefs = remember { host.getSharedPreferences("inbox_v1", 0) }
    var model by remember {
        val planner = host.getSharedPreferences("planner", 0)
        mutableStateOf(WatchModels.noticeModel(models, prefs.getString("watch", null),
            WatchModels.restore(models, planner)))
    }
    val mode by manager.status.collectAsStateWithLifecycle()
    val target = state.selected?.takeIf { it.suggested }
    val ready = state.ready && target != null
    val listener = remember { ComponentName(host, AlertListener::class.java) }
    var grant by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf(false) }
    var direct by remember { mutableStateOf(mode.active) }
    var filter by remember { mutableStateOf("") }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refresh++
        grant = if (Build.VERSION.SDK_INT >= 27) host.getSystemService(NotificationManager::class.java)
            .isNotificationListenerAccessGranted(listener)
        else mode.listening
        if (!grant) manager.stop()
    }
    val packages by produceState(emptyList<Pair<String, String>>(), refresh, direct) {
        if (!direct) return@produceState
        value = withContext(Dispatchers.IO) {
            val pm = host.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0).mapNotNull { item ->
                val pkg = item.activityInfo.packageName
                if (pkg == host.packageName || pkg == "android" || pkg == "com.android.systemui") null
                else pkg to runCatching { item.loadLabel(pm).toString().take(64) }.getOrDefault(pkg)
            }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
        }
    }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 18.dp)) {
        PageHeader("Thông báo trên đồng hồ", back)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            item {
                WatchPicker(models, model, model.alertSubtitle) { next ->
                    if (model != next) {
                        if (xms.inbox || xms.waiting || xms.devices.isNotEmpty()) client.stop()
                        if (mode.active) manager.stop()
                        host.inbox.changedWatch()
                        direct = false
                        model = next
                        prefs.edit { putString("watch", next.name) }
                    }
                }
            }
            if (model.directNotices || mode.active || direct) item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !direct, onClick = { direct = false },
                        label = { Text("Qua ${model.companion}") })
                    FilterChip(selected = direct, onClick = { direct = true },
                        label = { Text("Bluetooth trực tiếp") })
                }
            }
            if (!direct) {
                item { InboxSettings(client,xms,state.busy,mode.listening,grant,refresh,model) }
                return@LazyColumn
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = colors.secondaryContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (mode.active) "Đang chuyển · ${mode.acknowledged} gói đã nhận" else "Bluetooth trực tiếp",
                            style = MaterialTheme.typography.titleMedium)
                        Text(when {
                            target == null || state.keyStatus != KeyStatus.READY -> "Chọn đồng hồ tương thích và lưu AuthKey trong tab Đồng hồ."
                            ready -> "${target.name} · Đã xác thực"
                            state.busy -> state.session?.title ?: "Đang kết nối"
                            else -> "Kết nối trực tiếp sẽ dừng kênh XMS. Nếu kênh bận, tạm ngắt Mi Fitness và Notify."
                        }, style = MaterialTheme.typography.bodyMedium)
                        if (mode.active) {
                            if (mode.result.isNotBlank()) Text(mode.result, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { target?.let { manager.test(it.id) } }, enabled = ready) { Text("Gửi thử") }
                            Button(onClick = manager::stop) { Text("Tắt chuyển thông báo") }
                        } else if (ready) {
                            Button(onClick = { target?.let { manager.start(it.id) } },
                                enabled = mode.listening && mode.apps.isNotEmpty()) { Text("Bật cho phiên này") }
                        } else if (!state.busy) {
                            if (target == null || state.keyStatus != KeyStatus.READY || state.devices?.access != Access.READY) {
                                Button(onClick = watch) { Text("Mở tab Đồng hồ") }
                            } else {
                                Button(onClick = connect, enabled = !state.locked) { Text("Kết nối trực tiếp") }
                                state.issue?.let { Text(it, color = colors.error) }
                            }
                        }
                        if (ready) TextButton(onClick = disconnect) { Text("Ngắt kết nối") }
                    }
                }
            }
            item {
                Text("Quyền đọc thông báo", style = MaterialTheme.typography.titleMedium)
                Text("Android cấp quyền xem thông báo trên máy. WristBridge chỉ chuyển tin mới từ ứng dụng đã chọn, không lưu nội dung. Tin có thể còn trên đồng hồ sau khi tắt. Bộ lọc mã xác thực có thể bỏ sót.",
                    style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = {
                    problem = runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }.isFailure
                }) {
                    Text(when {
                        mode.listening -> "Đã cấp quyền · Quản lý"
                        grant -> "Chờ Android mở dịch vụ · Kiểm tra"
                        else -> "Cấp quyền cho WristBridge"
                    })
                }
                if (problem) Text("Mở Cài đặt Android và tìm Quyền truy cập thông báo.", color = colors.error)
                Text("Hiển thị trên đồng hồ", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (level in AlertLevel.entries) FilterChip(selected = level == mode.level, enabled = !mode.active,
                        onClick = { manager.configure(level, mode.apps) }, label = { Text(level.label) })
                }
                Text(if (mode.active) "Tắt chuyển thông báo để đổi lựa chọn. Khi phiên Bluetooth kết thúc, chuyển tin tự tắt."
                    else "Chọn ứng dụng rồi bật ở đầu trang. Chỉ giữ lựa chọn trong lần chạy này.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            item {
                OutlinedTextField(filter, { filter = it }, singleLine = true,
                    label = { Text("Tìm ứng dụng · Đã chọn ${mode.apps.size}") }, modifier = Modifier.fillMaxWidth())
            }
            items(packages.filter { it.second.contains(filter, true) || it.first.contains(filter, true) },
                key = { it.first }) { (pkg, label) ->
                val selected = pkg in mode.apps
                Row(Modifier.fillMaxWidth().toggleable(selected, enabled = !mode.active, role = Role.Checkbox) { enable ->
                    manager.configure(mode.level, if (enable) mode.apps + (pkg to label) else mode.apps - pkg)
                }.heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label)
                        Text(pkg, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Checkbox(selected, onCheckedChange = null, enabled = !mode.active)
                }
            }
        }
    }
}
