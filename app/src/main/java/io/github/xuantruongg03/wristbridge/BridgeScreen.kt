package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

internal val Day = lightColorScheme(
    secondaryContainer = Color(0xFFD7F6ED), onSecondaryContainer = Color(0xFF005848),
    primary = Color(0xFF006B60), onPrimary = Color.White,
    primaryContainer = Color(0xFFD7F6ED), onPrimaryContainer = Color(0xFF005848),
    background = Color(0xFFF3F6F9), onBackground = Ink,
    surface = Color.White, onSurface = Ink, onSurfaceVariant = Color(0xFF52647A),
    outlineVariant = Color(0xFFDDE5EB)
)
internal val Night = darkColorScheme(
    secondaryContainer = Color(0xFF143F3C), onSecondaryContainer = Mint,
    primary = Mint, onPrimary = Color(0xFF013E37),
    primaryContainer = Color(0xFF143F3C), onPrimaryContainer = Mint,
    background = Color(0xFF08111D), onBackground = Color(0xFFE2ECFA),
    surface = Color(0xFF142336), onSurface = Color(0xFFE2ECFA),
    onSurfaceVariant = Color(0xFFABBDD2), outlineVariant = Color(0xFF29394C)
)

@Composable
internal fun BridgeScreen(
    state: ProbeState,
    client: WristKitClient,
    pickZip: () -> Unit,
    dismissZip: () -> Unit,
    pickFile: () -> Unit,
    acceptFace: (BundledFace, RpkPackage, String, Boolean) -> Boolean,
    installKit: (String) -> Unit,
    install: (RpkPackage, String, Boolean) -> Unit,
    reload: () -> Unit,
    choose: (PairedDevice) -> Unit,
    probe: () -> Unit,
    configure: (ProbeOptions) -> Unit,
    saveKey: (String, ByteArray) -> Unit,
    deleteKey: (String) -> Unit,
    cancel: () -> Unit,
    refresh: () -> Unit,
    permission: () -> Unit,
    openSettings: () -> Unit,
    journeyRequest: Int
) {
    val app = LocalContext.current.applicationContext as BridgeApp
    val recorder by app.journeys.recording.collectAsStateWithLifecycle()
    val xms by client.status.collectAsStateWithLifecycle()
    var section by rememberSaveable(journeyRequest) {
        mutableStateOf(if (journeyRequest > 0) Section.JOURNEY else Section.WATCH)
    }
    var detail by rememberSaveable(journeyRequest) { mutableStateOf<Detail?>(null) }
    val pages = rememberSaveableStateHolder()
    var editing by remember(state.selection, state.keyStatus) { mutableStateOf(false) }
    fun go(target: Section) { section = target; detail = null }
    fun back() { if (detail != null) detail = null else go(Section.WATCH) }
    BackHandler(detail != null || section != Section.WATCH) { back() }
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day) {
        val current = state.selected
        if (editing && current != null && state.canEditKey(current.id)) {
            AuthKeyEditor(current, state.keyStatus != KeyStatus.EMPTY, { editing = false }, saveKey)
        }
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        val route = detail?.name ?: section.name
                        pages.SaveableStateProvider(route) {
                            when (detail) {
                                Detail.ALERTS -> AlertScreen(state, probe, cancel, ::back) { go(Section.WATCH) }
                                Detail.PERSONAL -> PersonalScreen(client, xms, ::back) { detail = Detail.KIT }
                                Detail.KIT -> WristKitScreen(state, client, xms, { go(Section.WATCH); pickFile() }, ::back) { go(Section.WATCH) }
                                Detail.LOG -> Column(Modifier.padding(horizontal = 18.dp)) {
                                    PageHeader("Chẩn đoán", ::back)
                                    Diagnostics(state)
                                }
                                Detail.DEVICES -> Column(Modifier.padding(horizontal = 18.dp)) {
                                    PageHeader("Thiết bị và kết nối", ::back)
                                    DeviceSettings(state, choose, refresh, configure, pickZip, dismissZip, deleteKey,
                                        client::stop, { editing = true }) { go(Section.WATCH) }
                                }
                                null -> when (section) {
                                    Section.WATCH -> WatchScreen(state, pickFile, install, installKit, reload, choose, probe, cancel,
                                        refresh, permission, openSettings, dismissZip, { editing = true },
                                        { go(Section.FACES) }) { detail = it }
                                    Section.FACES -> FaceGallery(state, { go(Section.WATCH) }) { face, file, id, first ->
                                        if (acceptFace(face, file, id, first)) {
                                            install(file, id, first)
                                            go(Section.WATCH)
                                            true
                                        } else false
                                    }
                                    Section.JOURNEY -> JourneyScreen(journeyRequest, client, xms, state.busy)
                                    Section.N5 -> ReminderScreen(state, ::back) { detail = Detail.KIT }
                                    Section.TOOLS -> ToolsScreen(xms.running) { detail = it }
                                }
                            }
                        }
                    }
                    BridgeNavigation(section, state.busy, recorder.active, ::go)
                }
            }
        }
    }
}

@Composable
private fun DeviceSettings(
    state: ProbeState, choose: (PairedDevice) -> Unit, refresh: () -> Unit, configure: (ProbeOptions) -> Unit,
    pickZip: () -> Unit, dismissZip: () -> Unit, deleteKey: (String) -> Unit, stopXms: () -> Unit,
    editKey: () -> Unit, watch: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val device = state.selected
    val access = state.devices?.access
    LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)) {
        if (access != Access.READY) {
            item { FilledTonalButton(onClick = watch) { Text("Thiết lập Bluetooth") } }
        } else {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Đã ghép đôi", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = refresh, enabled = !state.locked) {
                        Icon(Icons.Default.Refresh, "Làm mới danh sách", tint = colors.primary)
                    }
                }
            }
            val list = state.devices.items
            if (list.isEmpty()) {
                item {
                    InfoCard("Chưa thấy thiết bị", "Hãy kiểm tra đồng hồ trong phần Bluetooth của điện thoại rồi làm mới danh sách. Giữ nguyên liên kết với Mi Fitness.")
                }
            }
            items(list, key = { it.id }) { entry ->
                DeviceRow(entry, entry.id == state.selection, !state.locked) { choose(entry) }
            }
            if (device != null) {
                item { AuthKeyCard(device, state, editKey, deleteKey) }
                if (!state.busy) {
                    state.devices.miFitness?.let { info ->
                        item { FitnessBluetoothCard(info, state.locked, stopXms) }
                    }
                    item { FitnessCard(state, pickZip, dismissZip) }
                    if (!state.checkL1 && state.keyStatus != KeyStatus.READY) {
                        item { SessionOptions(state, configure) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WatchScreen(
    state: ProbeState, pickFile: () -> Unit, install: (RpkPackage, String, Boolean) -> Unit, installKit: (String) -> Unit,
    reload: () -> Unit, choose: (PairedDevice) -> Unit, probe: () -> Unit, cancel: () -> Unit, refresh: () -> Unit,
    permission: () -> Unit, openSettings: () -> Unit, dismissZip: () -> Unit, editKey: () -> Unit,
    openFaces: () -> Unit, open: (Detail) -> Unit
) {
    val send = state.rpkAction
    var confirmFile by remember(send, state.rpk, state.selection) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        confirmFile = false
    }
    var stopTransfer by remember(state.busy) { mutableStateOf(false) }
    var confirmId by remember(state.selection) { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    val device = state.selected
    val access = state.devices?.access
    val context = LocalContext.current
    val listState = rememberLazyListState()
    LaunchedEffect(state.busy) { if (state.busy) listState.scrollToItem(0) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("WristBridge", fontWeight = FontWeight.Bold, fontSize = 24.sp,
                letterSpacing = (-0.7).sp, modifier = Modifier.weight(1f))
            TextButton(onClick = { open(Detail.LOG) }) {
                Icon(Icons.AutoMirrored.Filled.List, null)
                Spacer(Modifier.width(6.dp))
                Text("Nhật ký")
            }
        }
        LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(
                    onClick = {
                        context.startActivity(android.content.Intent(context, io.github.xuantruongg03.wristbridge.nova.MapActivity::class.java)
                            .putExtra("search", true))
                    },
                    shape = RoundedCornerShape(20.dp), color = colors.primaryContainer
                ) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Search, null, tint = colors.onPrimaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Text("Tìm đường", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.LocationOn, null, tint = colors.primary)
                    }
                }
            }
            item { Hero(state) }
            if (state.busy && !state.ready) item { SessionProgress(state) }
            if (!state.busy && (state.issue != null || state.completed)) item { Result(state) }
            if (state.installed && BundledKit.matches(state.rpk)) {
                item { InfoCard("WristKit đã sẵn sàng",
                    "Giữ bản mới nhất trên S5. Chờ Mi Fitness kết nối lại, mở biểu tượng bản đồ trong WristKit rồi chọn Bản đồ bên dưới.") }
            } else if (state.installed) {
                item { InfoCard("Cài đặt thành công", if (state.rpk?.isFace == true)
                    when (val revision = state.rpk?.versionName) {
                        "2.0", "2.1", "2.2", "2.3" -> "Nhấn giữ mặt chính và chọn Mochi $revision. Chạm trán để xoa đầu, má trái để chào, má phải để cười, dưới cằm để nhảy. " +
                            "Chạm hai lần để cho ăn, ba lần để chơi bóng. Chạm lịch để xem can chi năm. Bật AOD theo mặt chính để dùng kim trắng."
                        "1.6", "1.7", "1.8", "1.9", "1.10" -> "Nhấn giữ mặt chính và chọn Mochi $revision. Chạm má phải để đuổi đom đóm, dưới cằm để nhảy, má trái để vẫy tay và giữa mặt để vuốt ve. " +
                            "Chạm hai lần để cho ăn, ba lần để chơi bóng. Bật AOD theo mặt chính để xem đồng hồ kim trắng."
                        "1.5" -> "Nhấn giữ mặt chính và chọn Mochi 1.5. Chạm má trái để vẫy, má phải để nhảy, dưới cằm để chạy, giữa mặt để vuốt ve. " +
                            "Chạm hai lần để cho ăn, ba lần để chơi bóng. Bật AOD theo mặt chính để xem đồng hồ kim trắng."
                        "1.3", "1.4" -> "Nhấn giữ mặt chính và chọn Mochi $revision. Chạm gấu 1 lần để vuốt ve, 2 lần để cho ăn, 3 lần để chơi bóng. " +
                            "Vuốt ngang để vẫy tay, lên để nhảy hoặc xuống để chạy ra xa. Bật AOD theo mặt chính để xem đồng hồ kim."
                        "1.2" -> "Nhấn giữ mặt chính, chọn Mochi 1.2 rồi tắt và bật màn hình để gấu thức dậy."
                        else -> "Nhấn giữ mặt đồng hồ chính trên S5 và chọn Mochi nếu mặt chưa đổi."
                    }
                else "Đã xác nhận ${state.rpk?.name.orEmpty()} trên đồng hồ.") }
            }
            if (device != null && !state.busy) {
                if (state.keyStatus == KeyStatus.EMPTY || state.keyStatus == KeyStatus.UNREADABLE ||
                    state.failedStage == SessionStage.AUTH) item {
                    FilledTonalButton(onClick = editKey, enabled = state.canEditKey(device.id), modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.keyStatus == KeyStatus.EMPTY) "Nhập AuthKey" else "Thay AuthKey")
                    }
                }
                state.keyError?.let { error -> item { Text(error, color = colors.error) } }
            }
            if (!state.busy || state.ready) {
                item { CompanionCard(state, installKit) }
            }
            if (device != null && (state.ready || !state.busy)) {
                item { RpkCard(state, pickFile, openFaces) }
            }
            if (device != null && !state.busy) item {
                val summary = when (state.keyStatus) {
                    KeyStatus.READY -> "Đã lưu · Quản lý AuthKey"
                    KeyStatus.UNREADABLE -> "Lỗi đọc khóa"
                    KeyStatus.CHECKING -> "Đang kiểm tra"
                    KeyStatus.EMPTY -> "Chưa có khóa"
                }
                MenuRow("Thiết bị và kết nối", "…${device.id.takeLast(5)} · $summary", Icons.Default.Settings) {
                    open(Detail.DEVICES)
                }
            }
            if (state.ready || (!state.busy && state.apps.isNotEmpty())) {
                item { WatchAppsCard(state, reload) }
            }
            if (access == Access.READY && device == null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Đã ghép đôi", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = refresh, enabled = !state.locked) {
                            Icon(Icons.Default.Refresh, "Làm mới danh sách", tint = colors.primary)
                        }
                    }
                }
                val list = state.devices.items
                if (list.isEmpty()) {
                    item {
                        InfoCard("Chưa thấy thiết bị", "Hãy kiểm tra đồng hồ trong phần Bluetooth của điện thoại rồi làm mới danh sách. Giữ nguyên liên kết với Mi Fitness.")
                    }
                }
                items(list, key = { it.id }) { entry ->
                    DeviceRow(entry, false, !state.locked) { choose(entry) }
                }
            } else if (access != Access.READY) {
                item {
                    Spacer(Modifier.height(8.dp))
                    when (access) {
                        null -> CircularProgressIndicator()
                        Access.NEED_PERMISSION -> InfoCard(
                            "Cho phép kết nối Bluetooth",
                            "WristBridge cần quyền Thiết bị ở gần để hiển thị đồng hồ đã ghép đôi và thử kết nối. Mục Hành trình hoạt động độc lập."
                        )
                        Access.DISABLED -> InfoCard("Bluetooth đang tắt", "Bật Bluetooth trên điện thoại rồi quay lại đây.")
                        Access.UNAVAILABLE -> InfoCard("Không hỗ trợ Bluetooth", "Cần điện thoại Android hỗ trợ Bluetooth Classic.")
                        else -> InfoCard("Chưa đọc được thiết bị", "Kiểm tra Bluetooth rồi thử làm mới danh sách.")
                    }
                }
            }
        }
        val (label, action) = when {
            state.verificationRound > 0 -> "Dừng kiểm tra" to cancel
            state.ready && send != null -> "Ngắt kết nối" to cancel
            state.ready -> "Chọn RPK hoặc mặt số" to pickFile
            state.session in PairedConnection.installing -> "Dừng cài đặt" to { stopTransfer = true }
            state.busy -> "Dừng và ngắt kết nối" to cancel
            access == Access.NEED_PERMISSION -> "Cấp quyền Bluetooth" to permission
            access == Access.DISABLED || (access == Access.READY && state.devices.items.isEmpty()) ->
                "Mở cài đặt Bluetooth" to openSettings
            access == Access.ERROR -> "Thử lại" to refresh
            state.checkingZip -> "Hủy đọc ZIP" to dismissZip
            else -> (when {
                state.keyStatus == KeyStatus.READY -> "Kết nối và đọc ứng dụng"
                state.checkL1 -> "Kiểm tra SPP và L1"
                state.history.isEmpty() -> "Thử kết nối"
                else -> "Thử lại"
            }) to {
                if (device?.suggested == true && state.fitness?.match != FitnessMatch.PARTIAL) probe()
                else confirmId = device?.id
            }
        }
        val canAct = access != Access.UNAVAILABLE && access != null && !state.keyBusy && !state.importing &&
            (state.checkingZip || state.busy || access != Access.READY || state.devices.items.isEmpty() ||
                device != null && state.keyStatus != KeyStatus.CHECKING)
        if (send != null) {
            SendRpkButton(send, state.rpk?.isFace == true) { confirmFile = true }
            if (canAct) {
                TextButton(onClick = action) {
                    Text(label, color = if (state.busy && !state.ready) colors.error else colors.primary)
                }
            }
        } else if (access != Access.UNAVAILABLE && access != null) {
            Button(
                onClick = action, enabled = canAct,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp)
            ) {
                Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (state.ready && send == null) {
            TextButton(onClick = cancel) { Text("Ngắt kết nối") }
        } else if (access == Access.NEED_PERMISSION) {
            TextButton(onClick = openSettings) { Text("Mở cài đặt quyền") }
        } else if (send == null) Spacer(Modifier.height(10.dp))
        if (confirmFile && state.rpk != null && device != null && send?.canConfirm == true) {
            val connectFirst = send != RpkAction.READY
            ConfirmInstall(state.rpk, device, state.apps.any { it.packageName == state.rpk.packageName },
                connectFirst = connectFirst, match = state.fitness?.match,
                dismiss = { confirmFile = false },
                confirm = { confirmFile = false; install(state.rpk, device.id, connectFirst) })
        }
        if (stopTransfer && state.verificationRound == 0 && state.session in PairedConnection.installing) {
            AlertDialog(onDismissRequest = { stopTransfer = false },
                title = { Text("Dừng cài đặt?") },
                text = { Text("WristBridge sẽ ngắt kênh. Nếu đã nhận đủ tệp, đồng hồ vẫn có thể tiếp tục cài đặt.") },
                confirmButton = { TextButton(onClick = { stopTransfer = false; cancel() }) { Text("Ngắt kênh") } },
                dismissButton = { TextButton(onClick = { stopTransfer = false }) { Text("Tiếp tục") } })
        }
        if (device != null && confirmId == device.id) {
            AlertDialog(
                onDismissRequest = { confirmId = null },
                title = { Text("Xác nhận đồng hồ") },
                text = {
                    Text(if (state.fitness?.match == FitnessMatch.PARTIAL)
                        "Mi Fitness đã che một phần địa chỉ. Hãy kiểm tra ${device.name} (…${device.id.takeLast(5)}) có đúng là đồng hồ của bạn."
                    else "Tên “${device.name}” chưa khớp với Watch S5 46 mm. Chỉ tiếp tục nếu đây là đồng hồ của bạn đã được đổi tên.")
                },
                confirmButton = { TextButton(onClick = { confirmId = null; probe() }) { Text("Đúng đồng hồ") } },
                dismissButton = { TextButton(onClick = { confirmId = null }) { Text("Quay lại") } }
            )
        }
    }
}

@Composable
private fun Hero(state: ProbeState) {
    val compact = compactWindow(680)
    val heroHeight = if (compact) 122.dp else 162.dp
    val label = when {
        state.verificationRound > 0 -> "Kiểm tra cài đặt"
        state.session != null -> when (state.session) {
            SessionStage.READY -> "Đã kết nối"
            SessionStage.AUTH -> "Đang xác thực"
            SessionStage.TRANSFER -> "Đang truyền"
            SessionStage.PREPARE, SessionStage.MASS, SessionStage.RESULT -> "Đang cài đặt"
            SessionStage.LISTING -> "Đọc ứng dụng"
            else -> "Đang kết nối"
        }
        state.busy -> when (state.phase) {
            Phase.CONNECTED -> "Đang gửi SPP Hello"
            Phase.SENT -> "Đang chờ phản hồi"
            Phase.NEGOTIATING -> "Đang kiểm tra L1"
            Phase.HOLDING -> "Đang giữ kênh"
            else -> "Đang kết nối"
        }
        state.completed && state.checkL1 -> "L1 đã phản hồi"
        state.completed -> "Đã đóng theo hẹn"
        state.issue != null -> "Đã ngắt"
        state.version != null -> "Đã đóng phiên"
        state.selected != null -> "Sẵn sàng"
        else -> "Chưa kết nối"
    }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0A162B), Ink, Color(0xFF105260))))
            .semantics { liveRegion = LiveRegionMode.Polite }
    ) {
        WatchArt(Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.45f).height(heroHeight))
        Column(
            Modifier.fillMaxWidth(0.59f).heightIn(min = heroHeight)
                .padding(start = 20.dp, top = if (compact) 12.dp else 22.dp, bottom = if (compact) 12.dp else 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(state.version?.let { "BLUETOOTH  ·  SPP $it" } ?: "BLUETOOTH CLASSIC", fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = Mint)
            Text(
                when {
                    state.selected == null -> "Đồng hồ"
                    state.selected?.suggested == true -> "Watch S5"
                    else -> state.selected?.name.orEmpty()
                },
                maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color.White,
                fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 32.sp,
                modifier = Modifier.padding(vertical = if (compact) 5.dp else 12.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.background(Color.White.copy(alpha = 0.11f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                if (state.busy && !state.ready) CircularProgressIndicator(Modifier.size(12.dp), color = Mint, strokeWidth = 2.dp)
                else Box(Modifier.size(7.dp).background(if (state.selected != null) Mint else Color.LightGray, CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(label, color = Color.White, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun DeviceRow(item: PairedDevice, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.primary else c.outlineVariant, shape)
            .selectable(selected, enabled, Role.RadioButton, onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(item.name, color = c.onSurface, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                (if (item.suggested) "Khớp tên Watch S5" else "Đã ghép đôi") + "  ·  …" + item.id.takeLast(5),
                fontSize = 13.sp, color = c.onSurfaceVariant
            )
        }
        RadioButton(selected = selected, onClick = null, enabled = enabled)
    }
}

@Composable
private fun InfoCard(title: String, detail: String) {
    Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Result(state: ProbeState) {
    val options = state.options
    if (state.completed && state.checkL1) {
        InfoCard("Đồng hồ đã trả lời SPP và L1",
            "Đã đóng kênh sau khi nhận cấu hình. Chưa xác thực với đồng hồ. Cần AuthKey để đọc ứng dụng và cài RPK.")
    } else if (state.completed) {
        InfoCard("Đã theo dõi đủ ${options.seconds} giây",
            "Không ghi nhận ngắt kênh. WristBridge đã chủ động đóng kết nối. Chưa xác thực với đồng hồ.")
    } else {
        val detail = when {
            state.installed -> "Đã xác nhận cài đặt. Bạn có thể kết nối lại để cập nhật danh sách."
            state.failedStage == SessionStage.CONNECTING ->
                "Chưa mở được Bluetooth Classic. Hãy bật màn hình đồng hồ, để gần điện thoại rồi thử lại. Xem Nhật ký để biết kênh đã thử."
            state.failedStage == SessionStage.READY -> "Bạn có thể chọn tệp và bấm gửi. WristBridge sẽ kết nối lại sau khi bạn xác nhận."
            state.failedStage in PairedConnection.installing && state.transfer != null ->
                "Bluetooth đã ghi ${state.transfer.written}/${state.transfer.total} phần. Đồng hồ đã xác nhận ${state.transfer.acknowledged} phần trong lần truyền cuối."
            state.keyStatus == KeyStatus.READY -> "Phiên đã kết thúc. Xem Nhật ký để kiểm tra bước cuối."
            state.checkL1 && state.version != null -> "Đã nhận SPP v${state.version}. Phép thử chưa đến bước xác thực."
            state.version != null -> "Đã nhận SPP v${state.version}. Theo dõi được ${state.heldSeconds}/${options.seconds} giây."
            else -> "Xem Nhật ký để biết bước bị gián đoạn. Giữ nguyên ghép đôi và dữ liệu Mi Fitness."
        }
        InfoCard(state.issue.orEmpty(), detail)
    }
}

@Composable
private fun Diagnostics(state: ProbeState) {
    val context = LocalContext.current
    LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            if (state.busy) SessionProgress(state)
            else InfoCard("Phiên gần nhất", "Nhật ký chỉ nằm trong bộ nhớ của ứng dụng. Báo cáo không chứa tên, địa chỉ Bluetooth, khóa hay dữ liệu gói tin.")
        }
        item {
            Surface(color = Ink, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    state.report() + (if (state.history.isEmpty()) "\n\nChưa có lần thử nào." else ""),
                    fontFamily = FontFamily.Monospace, color = Mint,
                    lineHeight = 22.sp, fontSize = 13.sp, modifier = Modifier.padding(20.dp)
                )
            }
        }
        item {
            OutlinedButton(
                enabled = state.history.isNotEmpty() && !state.busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                onClick = {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("WristBridge", state.report()))
                    if (Build.VERSION.SDK_INT < 33) Toast.makeText(context, "Đã sao chép", Toast.LENGTH_SHORT).show()
                }
            ) { Text("Sao chép báo cáo") }
        }
    }
}
