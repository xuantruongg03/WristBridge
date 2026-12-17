package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import java.util.Locale

private val scheduleSaver = listSaver<N5Schedule, Any>(
    save = { listOf(it.minutes, it.startHour, it.endHour, it.deck.name, it.delivery.name, it.target) },
    restore = { N5Schedule(it[0] as Int, it[1] as Int, it[2] as Int, Deck.valueOf(it[3] as String),
        N5Delivery.valueOf(it[4] as String), it[5] as String) }
)

@Composable
internal fun ReminderScreen(state: ProbeState, onExit: () -> Unit, watch: () -> Unit) {
    val app = LocalContext.current.applicationContext as BridgeApp
    val controller = app.reminders
    val saved by controller.state.collectAsState()
    val link by controller.link.collectAsState()
    var plan by rememberSaveable(stateSaver = scheduleSaver) { mutableStateOf(saved.plan) }
    var watches by remember { mutableStateOf(emptyList<N5Watch>()) }
    var note by rememberSaveable { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var pendingTest by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val idle = !working && !state.busy && pendingTest == null
    val direct = plan.delivery == N5Delivery.XMS
    val denied = state.devices?.miFitness == MiFitnessAccess.DENIED
    val colors = MaterialTheme.colorScheme
    fun perform(action: suspend () -> String) {
        if (working) return
        working = true
        note = ""
        scope.launch {
            try {
                note = action()
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                note = reminderError(e)
            } finally {
                working = false
            }
        }
    }
    fun applyPlan(test: Boolean) {
        val snapshot = plan
        perform {
            if (test) controller.send(snapshot, test = true)
            else {
                controller.enable(snapshot)
                "Đã lưu lịch. Android có thể điều chỉnh giờ gửi để tiết kiệm pin."
            }
        }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        val action = pendingTest
        pendingTest = null
        if (grants.isNotEmpty() && grants.values.all { it } && action != null) applyPlan(action)
        else note = if (direct) "Cần quyền thông báo và Thiết bị ở gần cho kết nối nền." else "Chưa cho phép thông báo Android."
    }
    fun submit(test: Boolean) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= 33 && (!direct || !test)) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 31 && direct && !test) add(Manifest.permission.BLUETOOTH_CONNECT)
        }.filter { app.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isNotEmpty()) {
            pendingTest = test
            permission.launch(needed.toTypedArray())
        } else applyPlan(test)
    }
    BackHandler(onBack = onExit)
    Column(Modifier.safeDrawingPadding().widthIn(max = 620.dp).padding(horizontal = 18.dp)) {
        PageHeader("Lịch nhắc N5", null) {
            Text(if (saved.enabled) "Đang bật" else "Đang tắt", fontWeight = FontWeight.Bold, color = colors.primary)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StudyShortcut(watch)
            if (saved.enabled) {
                PanelN5 {
                    val s = saved.plan
                    Text("${s.noticeDeck.title} · ${s.minutes} phút/lần", fontWeight = FontWeight.Bold)
                    Text("${hour(s.startHour)} – ${hour(s.endHour)} · " +
                        if (s.delivery == N5Delivery.XMS) "XMS" else "Android")
                    if (saved.last.isNotBlank()) Text(saved.last, style = MaterialTheme.typography.bodySmall)
                    if (saved.watchPlan != null) {
                        Text(if (link.isEmpty()) "Kênh nền chưa chạy. Lịch hệ thống vẫn được lưu." else "Chạy nền · $link",
                            style = MaterialTheme.typography.bodyMedium)
                        if (link.isEmpty()) OutlinedButton(onClick = { controller.resumeLink() },
                            enabled = idle) { Text("Mở lại kênh nền") }
                    }
                    OutlinedButton(onClick = { controller.disable(); note = "Đã tắt lịch nhắc." },
                        enabled = !working && pendingTest == null) { Text("Tắt lịch nhắc") }
                }
            }
            PanelN5 {
                Text("Cách gửi đến đồng hồ", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (mode in N5Delivery.entries) {
                        FilterChip(selected = plan.delivery == mode, enabled = !working && pendingTest == null,
                            onClick = { plan = plan.copy(delivery = mode); note = "" },
                            label = { Text(if (mode == N5Delivery.XMS) "XMS trực tiếp" else "Qua Android") })
                    }
                }
                if (direct) {
                    Text("Mở Mi Fitness, kết nối S5 và cho phép gửi thông báo khi được hỏi.",
                        style = MaterialTheme.typography.bodyMedium)
                    Text("Bật lịch sẽ tự giữ kênh XMS khi bạn thoát hoặc vuốt ứng dụng. Cho phép quản lý thiết bị để theo dõi kết nối. Có thể tắt từ thông báo thường trực.",
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        perform {
                            watches = controller.discover()
                            if (watches.isEmpty()) "Mi Fitness chưa trả về đồng hồ nào."
                            else "Hãy chọn đúng đồng hồ trong danh sách."
                        }
                    }, enabled = idle && !denied) { Text("Tìm đồng hồ") }
                    for (device in watches) {
                        FilterChip(selected = device.token == plan.target, enabled = idle, onClick = {
                            plan = plan.copy(target = device.token)
                            note = ""
                        }, label = { Text(device.label) })
                    }
                    if (plan.target.isNotBlank()) {
                        if (watches.isEmpty()) Text("Dùng đồng hồ đã chọn trước đó.", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            perform {
                                controller.launchStudy(plan.target)
                                "Đã gửi yêu cầu mở N5. Kiểm tra trên S5."
                            }
                        }, enabled = idle && !denied) { Text("Mở N5 trên S5") }
                    }
                } else {
                    Text("Trong Mi Fitness, bật thông báo ứng dụng cho WristBridge. Điện thoại sẽ hiện thông báo để Mi Fitness chuyển đến đồng hồ.",
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (state.busy) Text("Ngắt kết nối RFCOMM trước khi thử. Lịch tự bỏ qua lúc truyền RPK.", color = colors.primary)
            if (denied && !state.busy) {
                Text("Cấp lại quyền Thiết bị ở gần cho Mi Fitness ở màn hình chính, rồi mở Mi Fitness để kết nối S5.", color = colors.error)
            }
            PanelN5 {
                Text("Lịch hằng ngày", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (direct) {
                        Column(Modifier.weight(1f)) {
                            Text("Nội dung", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(Deck.WORD.title, Modifier.padding(top = 12.dp), fontWeight = FontWeight.SemiBold)
                        }
                    } else Selection("Nội dung", plan.deck, Deck.entries, { it.title }, Modifier.weight(1f)) {
                        plan = plan.copy(deck = it); note = ""
                    }
                    Selection("Lặp lại", plan.minutes, N5Schedule.intervals, { "$it phút" }, Modifier.weight(1f)) {
                        plan = plan.copy(minutes = it); note = ""
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Selection("Từ", plan.startHour, (0..23).toList(), ::hour, Modifier.weight(1f)) {
                        plan = plan.copy(startHour = it); note = ""
                    }
                    Selection("Đến", plan.endHour, (0..23).toList(), ::hour, Modifier.weight(1f)) {
                        plan = plan.copy(endHour = it); note = ""
                    }
                }
                if (plan.startHour == plan.endHour) Text("Chọn hai giờ khác nhau.", color = colors.error)
                else if (plan.startHour > plan.endHour) Text("Lịch qua đêm.", style = MaterialTheme.typography.bodySmall)
                Text("Giờ gửi có thể lệch do chế độ tiết kiệm pin. Bật sáng màn hình khi có thông báo trên S5 nếu đồng hồ hỗ trợ.",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
        val tip = when {
            note.isNotBlank() -> note
            direct && plan.target.isBlank() -> "Tìm và chọn S5 để gửi qua XMS."
            saved.enabled && saved.plan != plan -> "Thay đổi chưa được lưu."
            else -> ""
        }
        if (tip.isNotBlank()) Text(tip, Modifier.fillMaxWidth().padding(vertical = 7.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodySmall, color = colors.primary)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val ready = idle && plan.valid && (!direct || !denied)
            OutlinedButton(onClick = { submit(true) }, enabled = ready, modifier = Modifier.weight(1f)) { Text("Gửi thử") }
            Button(onClick = { submit(false) }, enabled = ready && (!saved.enabled || plan != saved.plan),
                modifier = Modifier.weight(1f)) { Text(if (saved.enabled) "Lưu lịch" else "Bật lịch") }
        }
    }
}

private fun hour(h: Int) = String.format(Locale.ROOT, "%02d:00", h)

@Composable
private fun PanelN5(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
private fun <T> Selection(title: String, value: T, items: List<T>, label: (T) -> String, modifier: Modifier, pick: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton({ expanded = true }, Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text(label(value) + "  ▾")
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                items.forEach { item -> DropdownMenuItem(text = { Text(label(item)) },
                    onClick = { expanded = false; pick(item) }) }
            }
        }
    }
}

@Composable
private fun StudyShortcut(watch: () -> Unit) {
    Surface(shape = RoundedCornerShape(22.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Học trên WristKit", color = Mint, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically) {
                repeat(3) { slot ->
                    val mark = slot == 2
                    Box(Modifier.size(if (mark) 60.dp else 42.dp)
                        .background(if (mark) Color(0xFF073C43) else Color(0xFF263F54), CircleShape)
                        .then(if (mark) Modifier.border(2.dp, Mint, CircleShape) else Modifier),
                        contentAlignment = Alignment.Center) {
                        when (slot) {
                            0 -> Icon(Icons.Default.Phone, null, tint = Color.White)
                            1 -> Icon(Icons.Default.Settings, null, tint = Color.White)
                            2 -> {
                                Canvas(Modifier.size(48.dp)) {
                                    val unit = size.width / 192
                                    drawCircle(Color(0xFFFF896E), 33 * unit, Offset(119 * unit, 57 * unit))
                                    drawPath(Path().apply {
                                        moveTo(12 * unit, 125 * unit); lineTo(77 * unit, 50 * unit)
                                        lineTo(98 * unit, 50 * unit); lineTo(173 * unit, 125 * unit)
                                        close()
                                    }, Mint)
                                    drawPath(Path().apply {
                                        moveTo(48 * unit, 85 * unit); lineTo(77 * unit, 50 * unit)
                                        lineTo(98 * unit, 50 * unit); lineTo(130 * unit, 85 * unit)
                                        lineTo(102 * unit, 80 * unit); lineTo(86 * unit, 96 * unit)
                                        lineTo(74 * unit, 77 * unit); close()
                                    }, Color.White)
                                }
                                Text("N5", Modifier.offset(y = 11.dp).background(Color(0xFF073C43), CircleShape)
                                    .padding(horizontal = 3.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            Text("Trên S5, mở WristKit rồi chạm nút hình núi thứ ba ở hàng dưới, bên phải cài đặt.",
                color = Color.White, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = watch, contentPadding = PaddingValues(0.dp)) {
                Text("Xem cách cài WristKit", color = Mint)
            }
        }
    }
}
