package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.net.toUri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.*

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
private fun time(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).format(timeFormat)
private fun duration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes >= 60 -> "${minutes / 60} giờ ${minutes % 60}′"
        minutes == 0L && ms > 0L -> "< 1 phút"
        else -> "$minutes phút"
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun LocateOnce(done: (Fix?, String?) -> Unit) {
    val context = LocalContext.current
    val callback by rememberUpdatedState(done)
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { callback(null, null) }
    LaunchedEffect(Unit) {
        val gps = context.getSystemService(LocationManager::class.java)
        val result = CompletableDeferred<Fix>()
        val listener = object : GpsListener() {
            override fun onLocationChanged(location: Location) {
                location.freshFix(0)?.let { result.complete(it) }
            }
        }
        try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, context.mainLooper)
            val fix = withTimeoutOrNull(45_000) { result.await() }
            callback(fix, if (fix == null) "Chưa bắt được GPS. Thử lại ở nơi thoáng." else null)
        } catch (e: CancellationException) {
            throw e
        } catch (_: RuntimeException) {
            callback(null, "Không lấy được vị trí. Kiểm tra GPS và quyền vị trí chính xác.")
        } finally {
            runCatching { gps.removeUpdates(listener) }
        }
    }
}

@Composable
internal fun JourneyScreen(openRequest: Int, client: WristKitClient, xms: WristKitStatus, linkBusy: Boolean) {
    val context = LocalContext.current
    val repo = (context.applicationContext as BridgeApp).journeys
    val recording by repo.recording.collectAsStateWithLifecycle()
    val revision by repo.revision.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var zone by remember { mutableStateOf(ZoneId.systemDefault()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        now = System.currentTimeMillis()
        zone = ZoneId.systemDefault()
    }
    LaunchedEffect(Unit) {
        while (isActive) { delay(15_000); now = System.currentTimeMillis() }
    }
    val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    var source by rememberSaveable(openRequest) { mutableStateOf(FixSource.PHONE) }
    val watch = source == FixSource.WATCH
    var sync by remember { mutableStateOf(false) }
    var chosen by rememberSaveable(openRequest) { mutableStateOf<Long?>(null) }
    val day = chosen?.let { LocalDate.ofEpochDay(it) } ?: today
    var history by remember(day, zone, source) { mutableStateOf<Journey?>(null) }
    var failed by remember(day, zone, source) { mutableStateOf(false) }
    var confirmDelete by remember(day, source) { mutableStateOf(false) }
    var confirmStart by remember { mutableStateOf(false) }
    var pendingStart by rememberSaveable { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var setting by remember { mutableStateOf<String?>(null) }
    var current by remember(day, source) { mutableStateOf<Fix?>(null) }
    var selectedFrom by remember(day, source) { mutableStateOf<Long?>(null) }
    var centerHere by remember(day, source) { mutableStateOf(false) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(day, zone, revision, source) {
        try {
            history = repo.load(day, zone, source)
            failed = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { failed = true }
    }
    LaunchedEffect(day, source) { list.scrollToItem(0) }
    val track = history ?: Journey()
    val selected = track.stays.find { it.from == selectedFrom }
    val fresh = if (day == today) listOfNotNull(recording.last.takeUnless { watch }, current)
        .filter { now - it.at in -60_000..90_000 }.maxByOrNull { it.at } else null

    fun selectDate(date: LocalDate) {
        chosen = date.takeIf { it < today }?.toEpochDay()
        locating = false
        notice = null
        setting = null
    }
    fun proceed(start: Boolean) {
        setting = null
        notice = null
        when {
            !context.precise() -> {
                notice = "Bật vị trí chính xác khi dùng ứng dụng."
                setting = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
            }
            !context.gpsEnabled() -> {
                notice = "Hãy bật GPS trên điện thoại."
                setting = Settings.ACTION_LOCATION_SOURCE_SETTINGS
            }
            start && !context.showRecorder() -> {
                notice = "Bật thông báo để luôn có nút dừng ghi."
                setting = Settings.ACTION_APP_NOTIFICATION_SETTINGS
            }
            start -> {
                selectDate(today)
                selectedFrom = null
                centerHere = false
                repo.start()
            }
            else -> {
                selectDate(today)
                selectedFrom = null
                if (fresh != null) centerHere = true else locating = true
            }
        }
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        proceed(pendingStart)
    }
    fun ask(start: Boolean) {
        val permissions = buildList {
            if (!context.precise()) {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (start && Build.VERSION.SDK_INT >= 33 &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (permissions.isEmpty()) proceed(start)
        else { pendingStart = start; request.launch(permissions.toTypedArray()) }
    }

    if (locating) LocateOnce { fix, message ->
        locating = false
        current = fix
        notice = message
        centerHere = fix != null
        now = System.currentTimeMillis()
    }
    BackHandler(expanded) { expanded = false }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (!expanded && !compactWindow(490)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 58.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Hành trình", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 23.sp)
                Surface(shape = CircleShape, color = if (recording.active && !watch) colors.primaryContainer else colors.surface) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(if (if (watch) xms.running else recording.active) colors.primary else colors.outline, CircleShape))
                        Text(if (watch) if (xms.running) "XMS đã bật" else "XMS" else if (recording.active) "Đang ghi" else "GPS", Modifier.padding(start = 6.dp), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (!expanded) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in listOf(FixSource.WATCH, FixSource.PHONE)) {
                FilterChip(selected = source == option, onClick = {
                    source = option
                    locating = false
                    notice = null
                    setting = null
                }, label = { Text(option.label + if (option == FixSource.PHONE && recording.active) " •" else "") })
            }
        }
        DayPicker(day, today, ::selectDate)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val sideBySide = !expanded && maxWidth >= 490.dp && maxHeight < 340.dp
            val mapHeight = if (expanded || sideBySide) maxHeight else (maxHeight * 0.57f).coerceAtMost(490.dp)
            val mapWidth = if (sideBySide) maxWidth * 0.51f else maxWidth
            Box(Modifier.fillMaxSize()) {
                key(day, source) {
                    JourneyMap(track, fresh, selected?.center ?: if (centerHere) fresh?.point else null, selected,
                        onStay = { stay ->
                            selectedFrom = stay.from
                            centerHere = false
                            if (!expanded) scope.launch { list.animateScrollToItem(track.stays.indexOf(stay) + 2) }
                        },
                        onFit = { selectedFrom = null; centerHere = false },
                        onLocate = { if (!locating) ask(false) },
                        expanded = expanded, expand = { expanded = !expanded },
                        bounds = androidx.compose.ui.unit.DpSize(mapWidth, mapHeight))
                }
                if (!expanded) {
                    val details = if (sideBySide) Modifier.padding(start = mapWidth + 12.dp)
                        else Modifier.padding(top = mapHeight)
                    LazyColumn(details.fillMaxSize(), state = list,
                        contentPadding = PaddingValues(top = if (sideBySide) 0.dp else 10.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { JourneyStats(track) }
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Điểm dừng", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                                if (track.last != null || failed) {
                                    IconButton({ confirmDelete = true }, enabled = watch || !(day == today && recording.active)) {
                                        Icon(Icons.Default.Delete, "Xóa ngày đã chọn", tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                        itemsIndexed(track.stays) { i, stay ->
                            Surface(onClick = { selectedFrom = stay.from; centerHere = false },
                                color = if (selected == stay) colors.primaryContainer else colors.surface,
                                shape = RoundedCornerShape(16.dp)) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(30.dp).background(Ink, CircleShape), contentAlignment = Alignment.Center) {
                                        Text("${i+1}", color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                        Text("${time(stay.from, zone)} – ${time(stay.until, zone)}", fontWeight = FontWeight.Bold)
                                        Text(stay.source.label, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(duration(stay.until - stay.from), color = colors.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        item {
                            Text(when {
                                failed -> "Không đọc được lịch sử đã lưu trên máy."
                                history == null -> "Đang đọc hành trình…"
                                track.last == null && watch -> "Mở GPS trong WristKit 0.10.0 để ghi khi không mang điện thoại. Dừng ghi rồi đồng bộ qua XMS."
                                track.last == null -> if (day == today && !recording.active)
                                    "Bắt đầu ghi để lưu lộ trình. Chạm biểu tượng ghim để xem vị trí một lần."
                                    else "Chưa có điểm GPS trong ngày này."
                                track.stays.isEmpty() -> "Khi ở trong vùng 60 m ít nhất 5 phút, bạn sẽ thấy thời gian dừng ở đây."
                                else -> "Chạm một điểm dừng để xem trên bản đồ. Thời gian là ước tính từ các lần đo GPS."
                            }, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                        if (track.tracks.size > 1) item {
                            Text("${track.tracks.size} đoạn riêng. Quãng nghỉ giữa các phiên và lúc mất GPS được bỏ qua.",
                                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
            if (expanded && selected != null) {
                Surface(Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp), shape = CircleShape) {
                    Text("${time(selected.from, zone)} – ${time(selected.until, zone)}  ·  ${duration(selected.until - selected.from)}",
                        Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
                }
            }
        }
        val status = when {
            locating -> "Đang tìm vị trí…"
            notice != null -> notice
            fresh != null && centerHere -> "Điện thoại · ${time(fresh.at, zone)} · Chính xác ±${fresh.accuracy.toInt()} m"
            watch -> track.last?.let { "Đồng hồ · ${track.samples} điểm · Lần cuối ${time(it.at, zone)} · ±${it.accuracy.toInt()} m" }
            recording.message != null -> recording.message
            recording.active -> recording.last?.let { "Đã ghi lúc ${time(it.at, zone)} · Sai số ±${it.accuracy.toInt()} m" }
            else -> null
        }
        if (status != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(status, Modifier.weight(1f).padding(vertical = 4.dp), style = MaterialTheme.typography.bodySmall)
            setting?.let { action ->
                TextButton(onClick = {
                    val intent = Intent(action)
                    if (action == Settings.ACTION_APPLICATION_DETAILS_SETTINGS) intent.data = "package:${context.packageName}".toUri()
                    if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) intent.putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    runCatching { context.startActivity(intent) }
                    notice = null
                    setting = null
                }) { Text("Cài đặt") }
            }
        }
        if (watch && !expanded) {
            Button(onClick = { sync = true }, Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 50.dp),
                shape = RoundedCornerShape(16.dp)) { Text("Đồng bộ từ đồng hồ") }
        } else if (!watch && (!expanded || recording.active)) {
            Button(onClick = {
                if (recording.active) repo.stop()
                else if (day != today) selectDate(today)
                else confirmStart = true
            }, Modifier.fillMaxWidth().padding(vertical = 8.dp).heightIn(min = 50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (recording.active) colors.error else colors.primary,
                    contentColor = if (recording.active) colors.onError else colors.onPrimary)) {
                Text(if (recording.active) "Dừng ghi" else if (day != today) "Về hôm nay" else "Bắt đầu ghi",
                    fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
    if (sync) AlertDialog(
        onDismissRequest = { sync = false }, title = { Text("Đồng bộ từ đồng hồ") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Dừng ghi trên đồng hồ. Ngắt kết nối trực tiếp trong WristBridge rồi kết nối lại Mi Fitness.")
                Text("2. Chọn đồng hồ qua XMS bên dưới. Trên đồng hồ, mở WristKit → Ghi GPS → XMS → Xác nhận.")
                Text("3. Đợi số lô chờ về 0 rồi chọn ngày cần xem. Chỉ các lô đã lưu trên máy mới được xóa tự động khỏi đồng hồ.")
                Text(if (linkBusy) "Kênh trực tiếp đang bận." else xms.note, color = colors.primary)
                if (xms.waiting) LinearProgressIndicator(Modifier.fillMaxWidth())
                xms.devices.forEachIndexed { i, name ->
                    Button({ client.connect(i) }, enabled = !linkBusy) { Text(name) }
                }
                if (xms.running || xms.waiting || xms.devices.isNotEmpty()) {
                    OutlinedButton(client::stop) { Text(if (xms.running) "Tắt XMS" else "Hủy tìm") }
                } else Button(client::discover, enabled = !linkBusy) { Text("Tìm đồng hồ qua XMS") }
            }
        }, confirmButton = { TextButton({ sync = false }) { Text("Xem bản đồ") } })
    if (confirmStart) AlertDialog(onDismissRequest = { confirmStart = false },
        title = { Text("Ghi hành trình bằng điện thoại?") },
        text = { Text("GPS sẽ hoạt động cả khi tắt màn hình và có thể tốn pin. Dừng bất cứ lúc nào từ thông báo hoặc tại đây.\n\nTọa độ được mã hóa trên máy. Khi xem bản đồ, OpenStreetMap nhận IP và khu vực bản đồ cần tải.") },
        confirmButton = { TextButton({ confirmStart = false; ask(true) }) { Text("Cho phép và ghi") } },
        dismissButton = { TextButton({ confirmStart = false }) { Text("Hủy") } })
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
        title = { Text("Xóa hành trình ${day.format(dateFormat)}?") },
        text = { Text("Chỉ xóa điểm và thời gian dừng từ nguồn ${source.label} trong ngày này trên điện thoại. Không thể hoàn tác.") },
        confirmButton = {
            TextButton({
                confirmDelete = false
                scope.launch {
                    try {
                        repo.delete(day, zone, source)
                        current = null
                        selectedFrom = null
                        centerHere = false
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { notice = "Không xóa được hành trình." }
                }
            }) { Text("Xóa ngày", color = colors.error) }
        }, dismissButton = { TextButton({ confirmDelete = false }) { Text("Hủy") } })
}

@Composable
private fun JourneyStats(track: Journey) {
    Surface(shape = RoundedCornerShape(18.dp)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val km = String.format(Locale.forLanguageTag("vi-VN"), "%.2f km", track.meters / 1000)
            for ((value, label) in listOf(km to "Quãng đường", duration(track.observedMs) to "Thời gian ghi",
                track.stays.size.toString() to "Lần dừng")) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPicker(day: LocalDate, today: LocalDate, choose: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton({ choose(day.minusDays(1)) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Ngày trước") }
        TextButton({ show = true }) {
            Text((if (day == today) "Hôm nay · " else "") + day.format(dateFormat), fontWeight = FontWeight.Bold)
            Icon(Icons.Default.ArrowDropDown, null)
        }
        IconButton({ choose(day.plusDays(1)) }, enabled = day < today) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Ngày sau") }
    }
    if (show) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = day.toEpochDay() * 86_400_000,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= today.toEpochDay() * 86_400_000
            })
        DatePickerDialog(onDismissRequest = { show = false }, confirmButton = {
            TextButton(onClick = {
                picker.selectedDateMillis?.let { choose(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) }
                show = false
            }) { Text("Xem ngày") }
        }, dismissButton = { TextButton({ show = false }) { Text("Hủy") } }) {
            DatePicker(state = picker, showModeToggle = false, title = null, headline = null)
        }
    }
}
