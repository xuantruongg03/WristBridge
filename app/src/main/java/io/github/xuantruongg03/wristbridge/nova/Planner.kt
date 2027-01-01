package io.github.xuantruongg03.wristbridge.nova

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.xuantruongg03.wristbridge.Day
import io.github.xuantruongg03.wristbridge.WatchSetupButton
import io.github.xuantruongg03.wristbridge.WatchModels
import io.github.xuantruongg03.wristbridge.WatchMode
import io.github.xuantruongg03.wristbridge.WatchModel
import io.github.xuantruongg03.wristbridge.WatchPicker
import io.github.xuantruongg03.wristbridge.CompanionButton
import io.github.xuantruongg03.wristbridge.Night
import kotlinx.coroutines.*
import org.json.JSONArray
import org.maplibre.android.maps.MapView
import java.text.SimpleDateFormat
import java.util.*

private val modes = linkedMapOf("motorcycle" to "Xe máy", "car" to "Ô tô", "bike" to "Xe đạp", "foot" to "Đi bộ")
private val colors @Composable get() = MaterialTheme.colorScheme
private enum class Pane { Map, Start, Destination, Watch, Tools, Steps, Safety, Layers }

/** The MapView stays mounted during search and sheet changes. Location belongs to the service. */
internal class Planner {
    var foreground by mutableStateOf(false)
    var backgroundInfo by mutableStateOf("")
    var cameraSaved by mutableIntStateOf(-1)
    var cameraBusy by mutableStateOf(false)
    var cameraMessage by mutableStateOf("")
    var cameraCount by mutableIntStateOf(0)
    var extraCount by mutableIntStateOf(0)
    var roadText by mutableStateOf("")
    var mirroring by mutableStateOf(false)
    var preparing by mutableStateOf(false)
    var editing by mutableStateOf(false)
    var offline by mutableStateOf(false)
    var locked by mutableStateOf(false)
    var objective by mutableStateOf("")
    var googleRouting by mutableStateOf(false)
    var alternatives by mutableStateOf<List<Route>>(emptyList())
    var viet by mutableStateOf(false)
    private var sharedQuery by mutableStateOf("")
    fun shared(value: String) {
        sharedQuery = value
        pane = Pane.Destination
    }
    var viaCount by mutableIntStateOf(0)
    var origin by mutableStateOf("")
    var target by mutableStateOf("")
    private lateinit var watches: List<WatchModel>
    private var watch by mutableStateOf(WatchModels.unselected)
    private var savedZoom by mutableIntStateOf(0)

    @Composable
    private fun ZoomSetting() {
        if (watch == WatchModels.unselected) return
        WatchZoom(watch, savedZoom) { level ->
            WatchModels.saveZoom(host.getSharedPreferences("planner", 0), watch.name, level)
            savedZoom = level
            host.applyWatchZoom(watch.zepp)
        }
    }

    private fun choose(next: WatchModel) {
        if (next == watch) return
        host.changeWatch()
        watch = next
        val prefs = host.getSharedPreferences("planner", 0)
        WatchModels.select(prefs, next)
        savedZoom = WatchModels.zoom(prefs, next.name)
    }
    fun openWatch(): Boolean {
        pane = Pane.Watch
        return watch.xms
    }

    var profile by mutableStateOf("motorcycle")
    var route by mutableStateOf<Route?>(null)
    var guidance by mutableStateOf("")
    var remaining by mutableStateOf("")
    var satellite by mutableStateOf(true)
    var mapTime by mutableIntStateOf(0)
    var mapLayer by mutableIntStateOf(0)
    private val layerTitle get() = when {
        offline -> "Ngoại tuyến"
        google -> "Ảnh Google"
        googleRouting -> "Chỉ tuyến"
        satellite -> "Vệ tinh"
        mapLayer == 2 -> "Chỉ tuyến"
        mapTime == 1 -> "Đường sáng"
        mapTime == 2 -> "Đường tối"
        else -> "Đường tự động"
    }

    private fun layers() {
        if (offline) { close(); host.offlineMenu() }
        else pane = Pane.Layers
    }
    var google by mutableStateOf(false)
    var googleHint by mutableStateOf("")
    var simulating by mutableStateOf(false)
    var paused by mutableStateOf(false)
    var fraction by mutableFloatStateOf(0f)
    var multiplier by mutableIntStateOf(1)
    var trialCue by mutableStateOf("")
    var trialRoad by mutableStateOf("")
    var trialRemaining by mutableStateOf("")
    var compass by mutableStateOf("")
    var followPin by mutableStateOf(false)
    var active by mutableStateOf(false)
    var locating by mutableStateOf(false)
    var busy by mutableStateOf("")
    var error by mutableStateOf("")
    var device by mutableStateOf("")
    var photoTiming by mutableStateOf("")
    var connected by mutableStateOf(false)
    var seconds by mutableIntStateOf(0)
    var mapError by mutableStateOf(false)
    var pickingOrigin by mutableStateOf(false)
    private var pane by mutableStateOf(Pane.Map)
    private lateinit var host: MapActivity

    fun mount(activity: MapActivity, view: MapView) {
        host = activity
        watches = WatchModels.read(host)
        val prefs = host.getSharedPreferences("planner", 0)
        watch = WatchModels.restore(watches, prefs)
        savedZoom = WatchModels.zoom(prefs, watch.name)
        activity.enableEdgeToEdge()
        activity.setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Night else Day) {
                Surface(Modifier.fillMaxSize(), color = colors.background) {
                    BoxWithConstraints(Modifier.safeDrawingPadding()) {
                        val side = maxWidth > maxHeight && maxWidth >= 540.dp
                        val panel = if (side) minOf(404.dp, maxWidth * .49f) else maxWidth
                        val maxPanel = if (side) maxHeight else maxHeight * .58f
                        Row {
                            Column(Modifier.weight(1f)) {
                                MapArea(view, Modifier.weight(1f).fillMaxWidth())
                                if (!side) Controls(Modifier.fillMaxWidth().heightIn(max = maxPanel))
                            }
                            if (side) Controls(Modifier.width(panel).fillMaxHeight())
                        }
                    }
                }
                when (pane) {
                    Pane.Map -> BackHandler(pickingOrigin || (!active && target.isNotEmpty())) { back() }
                    Pane.Start, Pane.Destination -> Search(host, pane == Pane.Start, ::close) { point, name, from ->
                        close()
                        host.select(point, name, from)
                    }
                    else -> Options()
                }
            }
        }
    }

    fun openSearch() { pane = Pane.Destination }

    private fun close() { sharedQuery = ""; pane = Pane.Map; pickingOrigin = false }

    private fun back() {
        when {
            editing -> editing = false
            simulating -> host.stopPreview()
            pickingOrigin -> close()
            !active && target.isNotEmpty() -> host.reset()
            else -> host.finish()
        }
    }

    @Composable
    private fun MapArea(view: MapView, modifier: Modifier) {
        Box(modifier) {
            AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
            if (followPin && (active || simulating)) {
                // The camera tracks the fix. This overlay never inherits MapLibre marker offsets.
                Canvas(Modifier.align(Alignment.Center).size(44.dp).semantics {
                    contentDescription = "Vị trí hiện tại"
                }) {
                    val blue = Color(0xff0968ef)
                    if (compass.isEmpty()) {
                        drawCircle(Color.White, size.width * .27f)
                        drawCircle(blue, size.width * .19f)
                    } else {
                        val arrow = Path().apply {
                            moveTo(center.x, 4.dp.toPx())
                            lineTo(36.dp.toPx(), 37.dp.toPx())
                            lineTo(center.x, 30.dp.toPx())
                            lineTo(8.dp.toPx(), 37.dp.toPx())
                            close()
                        }
                        drawPath(arrow, blue)
                        drawPath(arrow, Color.White, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Floating(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", ::back)
                Spacer(Modifier.weight(1f))
                Surface({ pane = Pane.Watch }, shape = CircleShape, shadowElevation = 3.dp) {
                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 15.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Glyph("watch", colors.primary)
                        Spacer(Modifier.width(5.dp))
                        Text(if (connected) if (seconds > 0) "XMS · ${seconds}s" else "XMS" else "Đồng hồ",
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        if (connected) Box(Modifier.padding(start = 7.dp).size(8.dp).background(Color(0xff10b981), CircleShape))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Floating(Icons.Default.MoreVert, "Tùy chọn tuyến", { pane = Pane.Tools })
            }
            if (editing) {
                Icon(Icons.Default.Add, "Điểm đi qua", modifier = Modifier.align(Alignment.Center)
                    .size(40.dp).background(Color.White.copy(alpha = .9f), CircleShape), tint = Color(0xffc34700))
                Surface(modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp), shape = CircleShape) {
                    Text("Kéo bản đồ để đặt điểm đi qua", Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
            if (compass.isNotEmpty() && (active || simulating)) {
                Surface(modifier = Modifier.align(Alignment.TopCenter).padding(top = 70.dp),
                    color = Color(0xff0d1b2a), shape = CircleShape, shadowElevation = 3.dp) {
                    Text(compass, color = Color(0xff96f5cd), fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp))
                }
            }
            Surface(::layers, modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 34.dp),
                shape = RoundedCornerShape(16.dp), shadowElevation = 3.dp) {
                Row(Modifier.heightIn(min = 46.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    MapSwatch(if (satellite) -1 else mapTime, Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(layerTitle, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
            if (google && googleHint.isNotEmpty() && !mapError && !pickingOrigin) {
                Surface(shape=RoundedCornerShape(14.dp), color=colors.inverseSurface,
                    modifier=Modifier.align(Alignment.Center).padding(horizontal=24.dp)) {
                    Text(googleHint, Modifier.padding(horizontal=16.dp, vertical=10.dp), fontSize=14.sp)
                }
            }
            if (mapError || pickingOrigin) {
                Surface(onClick = { if (mapError) host.load() else close() }, shape = CircleShape,
                    color = colors.inverseSurface, modifier = Modifier.align(Alignment.Center)) {
                    Text(if (mapError) "Không tải được bản đồ · Thử lại" else "Giữ trên bản đồ để đặt điểm đi  ×",
                        modifier = Modifier.padding(14.dp), fontSize = 14.sp)
                }
            }
            Surface(host::info, modifier = Modifier.align(Alignment.BottomStart), color = colors.surface.copy(.90f),
                shape = RoundedCornerShape(topEnd = 10.dp)) {
                Text(if(offline) "© OpenStreetMap · ODbL" else if(googleRouting) "Google Maps · Tuyến" else if(google) "Google Maps · Nguồn ảnh" else if (satellite) "© EOX · OSM · OpenFreeMap" else "© OpenStreetMap · OpenFreeMap", fontSize = if(google || googleRouting) 14.sp else 10.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Row(Modifier.align(Alignment.BottomEnd).padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (route != null) Floating(null, "Xem toàn tuyến", host::overview, "overview")
                Floating(null, if (simulating) "Theo điểm mô phỏng" else if (active) "Theo vị trí của bạn" else "Dùng GPS làm điểm đi", host::locate, "gps")
            }
        }
    }

    @Composable
    private fun Playback() {
        var scrubbing by remember { mutableStateOf<Float?>(null) }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0xFFFFD886), shape = RoundedCornerShape(9.dp)) {
                    Text("MÔ PHỎNG", Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF432700))
                }
                Spacer(Modifier.width(10.dp))
                Text("Còn $trialRemaining", color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(host::stopPreview) { Text("Thoát", color = colors.error) }
            }
            Text(trialCue, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 26.sp, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            Text(trialRoad.ifEmpty { "Đang thử hiển thị" }, color = colors.primary,
                fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Slider(value = scrubbing ?: fraction, onValueChange = { scrubbing = it },
                onValueChangeFinished = { scrubbing?.let { host.previewSeek(it) }; scrubbing = null },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Tua theo tuyến mô phỏng" })
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(host::previewToggle, Modifier.weight(1.2f).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(if (fraction >= 1f) "Phát lại" else if (paused) "Tiếp tục" else "Tạm dừng",fontSize = 14.sp)
                }
                FilledTonalButton(host::previewSpeed, Modifier.widthIn(min = 54.dp).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp)) { Text("$multiplier×") }
                FilledTonalButton(host::previewNext, Modifier.weight(1f).heightIn(min = 48.dp),
                    enabled = fraction < 1f, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("Tới chỗ rẽ", fontSize = 14.sp)
                }
            }
        }
    }

    @Composable
    private fun Controls(modifier: Modifier) {
        Surface(modifier, color = colors.surface, shadowElevation = 10.dp,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                if (editing) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton({ editing = false }) { Text("Hủy") }
                        Button(host::insertStop, Modifier.weight(1f)) { Text("Đi qua tâm bản đồ") }
                    }
                    return@Column
                }
                if (simulating) {
                    Playback()
                    return@Column
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    if (mirroring) {
                        TextButton(host::mirror) { Text("Google Maps → Xiaomi   ·   Dừng chuyển chỉ dẫn") }
                    }
                    if (active) {
                        if (roadText.isNotEmpty()) {
                            Text(roadText, color = if ("Vượt" in roadText) colors.error else colors.primary,
                                fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(bottom = 6.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Glyph("go", colors.primary, 38)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(guidance, fontSize = 23.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
                                Text("Còn $remaining · $target", color = colors.onSurfaceVariant, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                            }
                        }
                    } else {
                        var expanded by remember(target, route != null) { mutableStateOf(false) }
                        if (route != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(target, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    Text(listOfNotNull(modes[profile], if (viaCount > 0) "$viaCount điểm dừng" else null,
                                        origin.ifEmpty { "Vị trí của bạn" }).joinToString("  ·  "),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = colors.onSurfaceVariant, fontSize = 13.sp)
                                }
                                TextButton({ expanded = !expanded }) {
                                    Text(if (expanded) "Thu gọn" else "Chỉnh sửa")
                                }
                                if (!expanded) IconButton(host::reset) { Icon(Icons.Default.Close, "Xóa tuyến") }
                            }
                        }
                        if (route == null || expanded) {
                            Endpoints()
                            Spacer(Modifier.height(9.dp))
                            Transport()
                        }
                        if (target.isEmpty() && origin.isEmpty() && !mirroring && busy.isEmpty()) {
                            TextButton(host::sample, Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.PlayArrow, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Thử tuyến TP.HCM · Không cần GPS")
                            }
                        }
                        if (busy.isNotEmpty() || error.isNotEmpty() || guidance.isNotEmpty()) {
                            Row(Modifier.padding(top = 9.dp).semantics { liveRegion = LiveRegionMode.Polite },
                                verticalAlignment = Alignment.CenterVertically) {
                                if (busy.isNotEmpty()) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(10.dp))
                                }
                                Text(busy.ifEmpty { error.ifEmpty { guidance } }, fontSize = 14.sp,
                                    color = if (error.isNotEmpty()) colors.error else colors.primary)
                            }
                        }
                        route?.let { trip ->
                            Summary(trip)
                            if (trip.google) GoogleChoices(trip)
                            else if (trip.vietKey.isEmpty() && !active && !simulating) Choices(trip)
                            val provider = if (trip.vietKey.isNotEmpty()) "VIETMAP" else if (profile == "motorcycle") "Valhalla và máy chủ đã bật" else if (profile == "car") "OSRM và Valhalla" else "OSRM"
                            if (!trip.google) Text((if (locked) "Giữ tuyến đã chọn và báo khi đi lệch." else "Khi đi lệch, GPS và các điểm còn lại được gửi tới $provider để tính lại, cả khi khóa màn hình.") +
                                if (profile == "motorcycle") " Tuân theo biển cấm xe máy." else "",
                                fontSize = 12.sp, lineHeight = 16.sp, color = colors.onSurfaceVariant,
                                modifier = Modifier.clickable(onClick = host::info))
                        }
                    }
                }
                if (active || target.isNotEmpty()) {
                    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (route != null) {
                            FilledTonalIconButton({ pane = Pane.Steps }, Modifier.size(54.dp)) {
                                Icon(Icons.AutoMirrored.Filled.List, "Từng chặng")
                            }
                        }
                        if (route != null && !active && !mirroring) {
                            FilledTonalButton(host::simulate, Modifier.weight(1f).heightIn(min = 54.dp),
                                shape = RoundedCornerShape(18.dp), enabled = !preparing && !cameraBusy && busy.isEmpty(),
                                contentPadding = PaddingValues(horizontal = 4.dp)) {
                                Text("Mô phỏng", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            }
                        }
                        Button(host::primary, Modifier.weight(1f).heightIn(min = 54.dp), enabled = busy.isEmpty() && !preparing && !cameraBusy,
                            contentPadding = PaddingValues(horizontal = 6.dp), shape = RoundedCornerShape(18.dp),
                            colors = if (active) ButtonDefaults.buttonColors(colors.error, colors.onError)
                                else ButtonDefaults.buttonColors()) {
                            if (active) Box(Modifier.size(15.dp).background(colors.onError, RoundedCornerShape(3.dp)))
                            else Glyph("go", LocalContentColor.current)
                            Spacer(Modifier.width(8.dp))
                            Text(when {
                                active -> "Dừng chỉ đường"
                                route != null -> "Bắt đầu"
                                busy.isNotEmpty() -> "Đang chuẩn bị"
                                origin.isEmpty() -> "Lấy lại GPS"
                                else -> "Tính lại tuyến"
                            }, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Endpoints() {
        if (target.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Bản đồ", fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.7).sp)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    TextButton({ pane = Pane.Start }) {
                        Icon(Icons.Default.LocationOn, null, Modifier.size(18.dp))
                        Text(origin.ifEmpty { "Vị trí của bạn" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Surface({ pane = Pane.Destination }, color = colors.background, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, tint = colors.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Tìm điểm đến, dán link hoặc tọa độ", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp, color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    IconButton({ host.saved(false) }) { Icon(Icons.Default.Star, "Địa điểm đã lưu", tint = colors.primary) }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Endpoint(origin.ifEmpty { "Vị trí của bạn" }, true)
                    HorizontalDivider(Modifier.padding(start = 32.dp), color = colors.outlineVariant)
                    if (viaCount > 0) TextButton(host::clearStops, enabled = !simulating && !active) {
                        Text("$viaCount điểm dừng  ·  Bỏ điểm dừng")
                    }
                    Endpoint(target, false)
                }
                IconButton(host::swap, enabled = origin.isNotEmpty() && !locating) {
                    Glyph("swap", LocalContentColor.current, description = "Đảo chiều")
                }
                IconButton(host::reset) { Icon(Icons.Default.Close, "Xóa tuyến") }
            }
        }
    }

    @Composable
    private fun Endpoint(label: String, from: Boolean) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
            .clickable { pane = if (from) Pane.Start else Pane.Destination }
            .semantics { contentDescription = if (from) "Đổi điểm đi" else "Đổi điểm đến" },
            verticalAlignment = Alignment.CenterVertically) {
            if (from) Glyph("gps", colors.primary, 22)
            else Icon(Icons.Default.LocationOn, null, Modifier.size(22.dp), tint = Color(0xffe86444))
            Spacer(Modifier.width(10.dp))
            Text(label, fontWeight = if (from) FontWeight.Medium else FontWeight.Bold,
                fontSize = if (from) 15.sp else 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    @Composable
    private fun Transport() {
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            modes.forEach { (id, label) ->
                val selected = id == profile
                val tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                    .background(if (selected) colors.primaryContainer else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { host.mode(id) }
                    .padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Glyph(id, tint)
                    Text(label, fontSize = 13.sp, lineHeight = 18.sp, color = tint,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }

    @Composable
    private fun GoogleChoices(trip: Route) {
        val selected = alternatives.indexOf(trip) + 1
        Text("Google Maps  ·  Chọn tuyến để xem trước", fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp), fontSize = 14.sp)
        if (alternatives.size > 1) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup()
                .padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                alternatives.forEachIndexed { index, item ->
                    val picked = item === trip
                    Surface(selected = picked, onClick = { host.chooseRoute(item) },
                        enabled = busy.isEmpty(), shape = RoundedCornerShape(14.dp),
                        color = if (picked) colors.primaryContainer else colors.surfaceVariant) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text((if (picked) "✓ " else "") + "Tuyến ${index + 1} · ${item.minutes} phút",
                                fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(Route.distance(item.reportedDistance.toDouble()).replace('.', ','), fontSize = 13.sp)
                        }
                    }
                }
            }
        } else {
            Text(if (viaCount > 0) "Google chỉ trả một tuyến khi có điểm dừng." else "Có một tuyến phù hợp.",
                color = colors.onSurfaceVariant, fontSize = 13.sp)
        }
        if (trip.description.isNotBlank()) Text(trip.description, fontWeight = FontWeight.Medium)
        Text("Giữ tuyến ${selected.coerceAtLeast(1)} khi bắt đầu. Đi lệch sẽ có cảnh báo, không tự đổi tuyến.",
            fontSize = 13.sp, color = colors.onSurfaceVariant)
        if (profile != "car") Text("Chỉ đường thử nghiệm. Một số lối đi có thể không phù hợp hoặc thiếu thông tin. Tuân theo biển báo thực tế.",
            fontSize = 13.sp, color = colors.onSurfaceVariant)
        trip.warnings.forEach { Text(it, fontSize = 13.sp, color = colors.onSurfaceVariant) }
    }

    @Composable
    private fun Choices(trip: Route) {
        trip.warnings.forEach { Text(it, color = colors.error, fontSize = 13.sp) }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            alternatives.forEachIndexed { n, option ->
                val picked = option === trip
                Surface(selected = picked, onClick = { host.chooseRoute(option) },
                    enabled = busy.isEmpty(), shape = RoundedCornerShape(16.dp),
                    color = if (picked) colors.primaryContainer else colors.surfaceVariant) {
                    Column(Modifier.padding(horizontal = 13.dp, vertical = 8.dp)) {
                        Text((if (picked) "✓ " else "") + Route.distance(option.length).replace('.', ',') + " · ${option.minutes} phút",
                            fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("${option.source} · ${Services.turns(option)} lần rẽ", fontSize = 12.sp)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AssistChip(host::settings, { Text(objective) })
            if (!offline) FilterChip(locked, { host.lock(!locked) }, { Text(if (locked) "Đã khóa tuyến" else "Khóa tuyến") })
            if (viaCount < 3) AssistChip({ editing = true }, { Text("Kéo chỉnh tuyến") }, enabled = busy.isEmpty())
        }
    }

    @Composable
    private fun Summary(trip: Route) {
        val minutes = trip.minutes
        var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
        LaunchedEffect(trip, foreground) {
            while (foreground) { now = System.currentTimeMillis(); delay(30000) }
        }
        val eta = SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(now + minutes * 60000L))
        Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (minutes < 60) "$minutes phút" else "${minutes / 60} g ${minutes % 60} p",
                color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 21.sp)
            Text(Route.distance(if (trip.google) trip.reportedDistance.toDouble() else trip.length).replace('.', ','), fontWeight = FontWeight.SemiBold)
            Text("Đến $eta", fontSize = 14.sp, color = colors.onSurfaceVariant)
        }
        Surface(onClick = { pane = Pane.Safety }, color = colors.surfaceVariant,
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Notifications, null, Modifier.size(19.dp), tint = colors.primary)
                Spacer(Modifier.width(8.dp))
                Text(if (cameraBusy) "Đang đọc tệp…" else if (!motorized) "Chạy nền"
                    else if (cameraCount > 0) "$cameraCount camera trên tuyến" else "Chưa có dữ liệu camera trên tuyến",
                    Modifier.weight(1f), fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp))
                Text(if (backgroundInfo.isEmpty()) "Tùy chọn" else "Kiểm tra", fontSize = 13.sp,
                    color = if (backgroundInfo.isEmpty()) colors.primary else colors.error)
            }
        }
    }

    private val motorized get() = profile == "motorcycle" || profile == "car"

    @Composable
    private fun Safety() {
        var confirmDelete by remember { mutableStateOf(false) }
        LaunchedEffect(cameraBusy) {
            if (cameraSaved < 0 && !cameraBusy) {
                val saved = withContext(Dispatchers.IO) {
                    runCatching { CameraFile.read(CameraFile.file(host)).size }.getOrDefault(-2)
                }
                if (!cameraBusy) cameraSaved = saved
            }
        }
        Text("Khi khóa màn hình", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(backgroundInfo.ifEmpty { "Không phát hiện hạn chế GPS, thông báo hoặc chạy nền của Android." },
            color = if (backgroundInfo.isEmpty()) colors.primary else colors.error,
            fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
        Text("Bắt đầu chỉ đường khi đang mở bản đồ. Khóa màn hình sau khi có thông báo. Chạm thông báo để trở lại hoặc chọn Dừng. Mô phỏng sẽ dừng khi rời bản đồ.",
            color = colors.onSurfaceVariant, fontSize = 14.sp)
        TextButton(host::appSettings) { Text("Mở cài đặt ứng dụng") }
        HorizontalDivider(Modifier.padding(vertical = 10.dp))
        Text("Camera cố định", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(when {
            !motorized -> "Cảnh báo áp dụng cho xe máy và ô tô."
            route == null -> "Chọn tuyến để lọc camera theo đường và chiều di chuyển."
            cameraCount == 0 -> "Chưa có điểm trùng tuyến. Vẫn có thể có camera ngoài thực tế."
            else -> "$cameraCount điểm trên tuyến  ·  $extraCount điểm bổ sung từ tệp"
        }, fontWeight = FontWeight.Medium, modifier = Modifier.padding(vertical = 6.dp))
        Text("Nguồn có sẵn gồm OpenStreetMap và các điểm tự đánh dấu. Tệp riêng chỉ bổ sung camera tốc độ hoặc đèn đỏ. Luôn theo biển báo.",
            fontSize = 14.sp, color = colors.onSurfaceVariant)
        if (cameraSaved > 0) Text("Tệp trên máy  ·  $cameraSaved điểm", color = colors.primary,
            modifier = Modifier.padding(top = 10.dp))
        if (cameraSaved == -2) Text("Không đọc được tệp cũ.", color = colors.error)
        if (cameraMessage.isNotEmpty()) Text(cameraMessage, fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp).semantics { liveRegion = LiveRegionMode.Polite })
        if (active || simulating) {
            Text("Dừng hành trình để thay đổi tệp camera.", modifier = Modifier.padding(top = 10.dp))
            return
        }
        Text("Chọn CSV hoặc GeoJSON bạn có quyền sử dụng. Tối đa 10.000 điểm và 2 MiB. Nhập mới sẽ thay tệp cũ.",
            fontSize = 14.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(host::pickCameras, enabled = !cameraBusy && busy.isEmpty()) {
                Text(if (cameraBusy) "Đang nhập…" else if (cameraSaved > 0) "Thay tệp" else "Nhập tệp camera")
            }
            if (cameraSaved > 0 || cameraSaved == -2) TextButton({ confirmDelete = true },
                enabled = !cameraBusy && busy.isEmpty()) { Text("Xóa tệp", color = colors.error) }
        }
        Text("CSV dùng lat,lon,type,bearing. GeoJSON dùng Point [lon,lat] và properties.type. Loại speed hoặc red_light. Hướng đi từ 0 đến 359°, để trống nếu áp dụng cả hai chiều.",
            fontSize = 13.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
        if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa tệp camera?") },
            text = { Text("Các điểm tự đánh dấu và dữ liệu có sẵn vẫn được giữ.") },
            confirmButton = { TextButton({ confirmDelete = false; host.clearCameras() }) { Text("Xóa tệp") } },
            dismissButton = { TextButton({ confirmDelete = false }) { Text("Hủy") } })
    }

    @Composable
    private fun MapSwatch(mode: Int, modifier: Modifier) {
        Canvas(modifier.clip(RoundedCornerShape(8.dp))) {
            val w = size.width
            val h = size.height
            val satelliteTile = mode == -1
            drawRect(when (mode) {
                -1 -> Color(0xff426749)
                2 -> Color(0xff142433)
                else -> Color(0xffd7e0df)
            })
            if (mode == 0) drawRect(Color(0xff142433), Offset(w / 2, 0f))
            val road = if (mode == 2) Color(0xff8caaba) else Color.White
            drawLine(if (satelliteTile) Color(0xff738658) else Color(0xff70bbea),
                Offset(w * .1f, -h * .2f), Offset(w * .9f, h * 1.2f), w * .12f)
            drawLine(road, Offset(w * .20f, h), Offset(w * .32f, 0f), w * .055f)
            drawLine(Color(0xffffcd6b), Offset(0f, h * .77f), Offset(w, h * .21f), w * .09f)
            val route = Path().apply {
                moveTo(w * .53f, h); lineTo(w * .54f, h * .45f); lineTo(w, h * .21f)
            }
            drawPath(route, Color(0xff247bff), style = Stroke(w * .085f, join = StrokeJoin.Round))
        }
    }

    @Composable
    private fun Layers() {
        if (google || googleRouting) {
            Text("Tắt ảnh Google và chọn nguồn tuyến thông thường để dùng nền đường phố OpenStreetMap. Tuyến Google dùng nền Google hoặc sơ đồ riêng.",
                color = colors.onSurfaceVariant, fontSize = 14.sp)
            SatelliteProvider()
            return
        }
        Text("Áp dụng cho điện thoại và đồng hồ Xiaomi khi dẫn đường hoặc mô phỏng.",
            fontSize = 14.sp, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(14.dp))
        val names = mapOf(1 to "Đường phố sáng", 2 to "Đường phố tối", 0 to "Tự động", -1 to "Vệ tinh")
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(listOf(1, 2), listOf(0, -1)).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { mode ->
                        val selected = if (satellite) mode == -1 else mapTime == mode && mapLayer != 2
                        Surface(selected = selected, onClick = {
                            if (!selected) host.chooseMap(mode, if (mapLayer == 1) 1 else 0)
                            close()
                        }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp),
                            color = if (selected) colors.primaryContainer else colors.surfaceVariant,
                            border = if (selected) BorderStroke(2.dp, colors.primary) else null) {
                            Column(Modifier.padding(10.dp)) {
                                MapSwatch(mode, Modifier.fillMaxWidth().height(52.dp))
                                Text((if (selected) "✓ " else "") + names.getValue(mode),
                                    fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 8.dp))
                            }
                        }
                    }
                }
            }
        }
        Text("Tự động dùng nền sáng từ 6 giờ đến trước 18 giờ theo giờ điện thoại. Nền tối dùng từ 18 giờ đến trước 6 giờ.",
            fontSize = 13.sp, color = colors.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
        if (!satellite) {
            Text("Chi tiết đường phố", fontWeight = FontWeight.SemiBold)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Gọn", "Đầy đủ", "Chỉ tuyến trên đồng hồ").forEachIndexed { layer, title ->
                    FilterChip(mapLayer == layer, { if (mapLayer != layer) host.chooseMap(mapTime, layer) },
                        { Text(title) })
                }
            }
        }
        Text("© OpenStreetMap · OpenFreeMap. Vệ tinh EOX Sentinel-2 năm 2025 · CC BY-NC-SA 4.0. Ảnh vệ tinh chỉ dùng phi thương mại.",
            fontSize = 12.sp, lineHeight = 17.sp, color = colors.onSurfaceVariant)
    }

    @Composable
    private fun SatelliteProvider() {
        var entry by remember { mutableStateOf(false) }
        var secret by remember { mutableStateOf("") }
        Text("Nền vệ tinh", fontWeight=FontWeight.Bold)
        if (google) {
            Text("Google Maps · Điện thoại và Xiaomi · Chỉ trực tuyến",fontSize=14.sp)
            TextButton({ host.useGoogle(""); close() }) { Text("Tắt ảnh Google và quên khóa ảnh") }
        } else {
            TextButton({entry=!entry;secret=""}) {Text(if(entry)"Đóng" else "Google Maps · Dùng khóa riêng")}
            if(entry){
                Text("Cần dự án Google Cloud đã bật thanh toán và Map Tiles API. Phí theo lượt tải ảnh. Khi di chuyển, cả hai màn hình có thể phát sinh yêu cầu liên tục, kể cả lúc khóa điện thoại. Nên đặt hạn mức trước khi thử.",fontSize=14.sp)
                Text("Google nhận vùng bản đồ đang xem. Khóa chỉ ở bộ nhớ điện thoại trong phiên. Nền ảnh và nhãn đường từ Google. Cảnh báo riêng của WristBridge. Xiaomi cần WristKit 0.20 trở lên.",fontSize=13.sp,color=colors.onSurfaceVariant)
                OutlinedTextField(secret,{secret=it.trim().take(100)},singleLine=true,
                    label={Text("Khóa Map Tiles API")},modifier=Modifier.fillMaxWidth(),
                    visualTransformation=androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions=KeyboardOptions(keyboardType=androidx.compose.ui.text.input.KeyboardType.Password))
                Button({host.useGoogle(secret);secret="";close()},enabled=GoogleTiles.validKey(secret)){
                    Text("Bật Google Maps cho phiên này")
                }
            }
        }
        HorizontalDivider(Modifier.padding(vertical=10.dp))
    }

    @Composable
    private fun Provider() {
        var input by remember { mutableStateOf(false) }
        var key by remember { mutableStateOf("") }
        var entry by remember { mutableStateOf(false) }
        var tiles by remember { mutableStateOf(false) }
        Text("Nguồn tuyến", fontWeight = FontWeight.Bold)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            FilterChip(!viet && !googleRouting && !input && !entry,
                { input = false; entry = false; key = ""; host.provider("") }, { Text("Mặc định") })
            FilterChip(entry || (googleRouting && !input),
                { entry = !entry; input = false; key = "" }, { Text("Google Routes") })
            FilterChip(input || (viet && !entry),
                { input = !input; entry = false; key = "" }, { Text("VIETMAP") })
        }
        if (googleRouting && !entry && !input) {
            Text("Đang dùng Google Routes. Chạm Google Routes để thay khóa hoặc chọn Mặc định để quên khóa tuyến.")
        }
        if (entry) {
            Text("Bật Routes API và thanh toán trong Google Cloud. Mỗi lần tìm đường có thể mất phí. Google nhận điểm đi, đích, điểm dừng và phương tiện. Khóa chỉ giữ trong bộ nhớ điện thoại.",
                fontSize = 14.sp)
            OutlinedTextField(key, { key = it.trim().take(101) }, singleLine = true,
                label = { Text("Khóa Routes API của bạn") }, modifier = Modifier.fillMaxWidth(),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
            if (!google) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(tiles, { tiles = it })
                    Text("Dùng cùng khóa cho ảnh vệ tinh Google Maps", fontWeight = FontWeight.Medium)
                }
                Text(if (tiles) "Cần bật thêm Map Tiles API. Google nhận vùng xem và tính phí ảnh riêng, kể cả khi khóa điện thoại."
                    else "Hiện sơ đồ tuyến trên nền trơn. Có thể bật riêng nền Google trong Nền vệ tinh.",
                    fontSize = 13.sp, color = colors.onSurfaceVariant)
            }
            Button({
                if (tiles && !google) host.useGoogle(key)
                host.routesProvider(key)
                key = ""
                close()
            }, enabled = GoogleTiles.validKey(key), modifier = Modifier.fillMaxWidth()) {
                Text(if (target.isEmpty()) "Dùng Google Routes" else "Tính tuyến bằng Google Routes")
            }
        }
        if (input) {
            OutlinedTextField(key, { key = it.trim().take(256) }, singleLine = true,
                label = { Text("Khóa API Route v4 của bạn") },
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password))
            Text("Chỉ giữ khóa trong bộ nhớ. VIETMAP nhận khóa, điểm đi và đích khi tìm hoặc tính lại tuyến. Có thể mất phí.",
                color = colors.onSurfaceVariant, fontSize = 13.sp)
            Button({ host.provider(key); key = ""; input = false; close() }, enabled = key.isNotBlank()) {
                Text("Dùng VIETMAP")
            }
        }
        Text("VIETMAP hỗ trợ xe máy và ô tô. Mặc định gửi tọa độ cho Valhalla với xe máy, OSRM và Valhalla với ô tô, OSRM với đi bộ hoặc xe đạp. Google có thể trả một tuyến nếu có điểm dừng.",
            color = colors.onSurfaceVariant, fontSize = 13.sp)
        HorizontalDivider(Modifier.padding(vertical = 10.dp))
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun Options() {
        val prefs = remember { host.getSharedPreferences("planner", Context.MODE_PRIVATE) }
        ModalBottomSheet(onDismissRequest = ::close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface) {
            LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
                item {
                    Text(when (pane) {
                        Pane.Layers -> "Nền bản đồ"
                        Pane.Safety -> "Camera và chạy nền"
                        Pane.Watch -> "Đồng hồ"
                        Pane.Steps -> if (googleRouting) "Từng chặng · Google Maps" else "Từng chặng"
                        else -> "Tùy chọn tuyến"
                    }, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                }
                when (pane) {
                    Pane.Layers -> item { Layers(); ZoomSetting() }
                    Pane.Safety -> item { Safety() }
                    Pane.Watch -> item {
                        var pending by remember { mutableStateOf<WatchModel?>(null) }
                        WatchPicker(watches, watch) { next ->
                            if (next != watch && connected) pending = next else choose(next)
                        }
                        pending?.let { next ->
                            AlertDialog(onDismissRequest = { pending = null },
                                title = { Text("Đổi sang ${next.name}?") },
                                text = { Text("Kết nối bản đồ Xiaomi hiện tại sẽ ngắt. Điện thoại vẫn giữ tuyến WristBridge.") },
                                dismissButton = { TextButton({ pending = null }) { Text("Giữ kết nối") } },
                                confirmButton = { TextButton({ pending = null; choose(next) }) { Text("Đổi đồng hồ") } })
                        }
                        ZoomSetting()
                        WatchSetupButton(initial = watch)
                        if (watch == WatchModels.unselected) {
                            Text("Chọn đồng hồ để xem cách kết nối, bản đồ và cài đặt phù hợp.", color = colors.onSurfaceVariant)
                        } else if (watch.xms) {
                            if (watch.mode == WatchMode.XMS) {
                                Text("Chỉ dùng khi Mi Fitness nhận đồng hồ qua XMS và máy đã có WristKit tương thích. Chỉ dùng bộ cài phù hợp với thiết bị. Nếu thiếu XMS, hãy bật thông báo WristBridge trong Mi Fitness.",
                                    color = colors.onSurfaceVariant, fontSize = 14.sp)
                            }
                            if (!connected) Button(host::watchLink, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                                Text(if (watch.mode == WatchMode.XMS) "Kiểm tra XMS và mở bản đồ" else "Mở trên đồng hồ qua Mi Fitness")
                            }
                            Text(device, color = colors.primary, fontWeight = FontWeight.Medium)
                            if (connected && photoTiming.isNotEmpty() && (simulating || active)) {
                                Text(photoTiming, color = colors.onSurfaceVariant, fontSize = 13.sp,
                                    modifier = Modifier.padding(top = 4.dp))
                            }
                            var saving by remember { mutableStateOf(prefs.getBoolean("watchSaver", true)) }
                            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Tiết kiệm pin đồng hồ", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Switch(checked = saving, onCheckedChange = {
                                    saving = it
                                    host.savePower(it)
                                }, modifier = Modifier.semantics { contentDescription = "Tiết kiệm pin đồng hồ" })
                            }
                            Text("Giảm gửi ảnh khi đi thẳng. WristKit 1.1 tạm dừng nhận ảnh mới khi ẩn bản đồ. Vẫn báo rẽ khi dẫn đường.",
                                color = colors.onSurfaceVariant, fontSize = 13.sp)
                            var buzz by remember { mutableStateOf(prefs.getBoolean("turnHaptics",true)) }
                            Surface(shape = RoundedCornerShape(18.dp), color = colors.surfaceVariant.copy(alpha=.5f),
                                modifier = Modifier.fillMaxWidth().padding(vertical=10.dp)) {
                                Column(Modifier.padding(horizontal=14.dp, vertical=8.dp)) {
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                                        Text("Rung theo hướng rẽ", fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                                        Switch(checked=buzz,onCheckedChange={
                                            buzz=it
                                            prefs.edit().putBoolean("turnHaptics",it).apply()
                                        },modifier=Modifier.semantics{contentDescription="Rung theo hướng rẽ trên đồng hồ"})
                                    }
                                    listOf("Trái / chếch trái","Phải / chếch phải","Vòng xuyến","Quay đầu").forEachIndexed { i, label ->
                                        Row(Modifier.fillMaxWidth().padding(vertical=3.dp), verticalAlignment=Alignment.CenterVertically) {
                                            Text(label,Modifier.weight(1f),fontSize=14.sp)
                                            repeat(i+1){Box(Modifier.padding(end=4.dp).size(8.dp).background(if(buzz)colors.primary else colors.outline,CircleShape))}
                                            Text("  ${i+1} nhịp",fontSize=14.sp,fontWeight=FontWeight.Bold)
                                        }
                                    }
                                    val ranges=when(profile){"foot"->"50 m và 15 m";"bike"->"100 m và 30 m";else->"200 m và 50 m"}
                                    Text(if(simulating)"Mô phỏng luôn im lặng." else if (!buzz) "Đã tắt rung rẽ trên đồng hồ. Cảnh báo đường vẫn hoạt động."
                                        else if(mirroring)"Google Maps báo khi nhận ra hướng rẽ trong 150 m."
                                        else "Nhắc ở $ranges khi GPS đủ chính xác. Cảnh báo đường rung dài riêng.",
                                        color=colors.onSurfaceVariant,fontSize=13.sp,modifier=Modifier.padding(top=6.dp))
                                    if (connected && buzz && !simulating && !active && !mirroring && !preparing) {
                                        TextButton(host::testTurn){Text("Thử từng kiểu rung trên đồng hồ")}
                                    }
                                }
                            }
                            if (connected) {
                                if (!active && !simulating) {
                                    FilledTonalButton(host::mirror, Modifier.fillMaxWidth()) {
                                        Text(if (mirroring) "Dừng Google Maps" else "Theo chỉ dẫn Google Maps")
                                    }
                                    Text("Chuyển thông báo chỉ đường Google Maps lên đồng hồ trong phiên này. Không lưu nội dung. Bắt đầu tuyến WristBridge sẽ dừng chuyển.",
                                        color = colors.onSurfaceVariant, fontSize = 13.sp)
                                }
                                if (!mirroring) {
                                    Text("Cập nhật bản đồ khi chỉ đường", modifier = Modifier.padding(top = 14.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(3,5,10,0).forEach { s ->
                                            FilterChip(seconds == s, { host.interval(s) }, {
                                                Text(if (s == 0) "Tắt" else "$s s")
                                            })
                                        }
                                    }
                                    Text("Vị trí khoảng 2 giây/lần. Ảnh tùy tốc độ kết nối. Cập nhật nhanh tốn pin hơn.",
                                        color = colors.onSurfaceVariant, fontSize = 13.sp)
                                    TextButton(::layers) { Text("Nền bản đồ  ·  $layerTitle") }
                                    if (offline) Text("Đồng hồ dùng đường bộ trong gói đã tải.")
                                    else if (google || googleRouting) Text("Google Maps · Chỉ truyền trực tiếp, không tải trước.", fontSize = 13.sp)
                                    else Text("Bản đồ tự phóng gần ngã rẽ và khúc cua. Chạm + hoặc − trên đồng hồ để chỉnh thêm.",
                                        color = colors.onSurfaceVariant, fontSize = 13.sp)
                                    if (!offline && !google && !googleRouting && !active && !simulating && route != null) {
                                        FilledTonalButton(host::preload, Modifier.fillMaxWidth()) {
                                            Text(if (preparing) "Hủy tải trước" else "Tải trước bản đồ lên đồng hồ")
                                        }
                                        Text("Chờ đồng hồ nhận đủ tối đa 6 ảnh. Đồng hồ tự chuyển sang ảnh trực tiếp khi ảnh tải trước quá xa để thấy rõ giao lộ.",
                                            fontSize = 13.sp, color = colors.onSurfaceVariant)
                                    }
                                }
                                Text("Chạm bản đồ trên đồng hồ để chỉnh + / − hoặc đổi hướng. Chạm hệ số để về tự động cho chuyến này. Tuyến mới dùng mức đã lưu.",
                                    fontSize = 13.sp, color = colors.onSurfaceVariant)
                                Option("Mở bản đồ trên đồng hồ", Icons.Default.LocationOn, host::openMap)
                                if (!offline && !google && !googleRouting && !satellite && !simulating && !mirroring && !preparing) Option("Gửi ảnh giữa bản đồ", Icons.AutoMirrored.Filled.Send) { close(); host.snapshot() }
                                OutlinedButton(host::watchLink, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                                    Text("Ngắt kết nối Xiaomi")
                                }
                            }
                        } else if (watch.zepp) {
                            Text("Trong Zepp, bật thông báo WristBridge để nhận hướng rẽ và cảnh báo, hoặc bật Google Maps để theo chỉ dẫn của Google. Có thể nhập tuyến GPX vào Zepp.",
                                color = colors.onSurfaceVariant)
                            if (googleRouting) Text("Tuyến Google chỉ hỗ trợ xem trực tiếp trên Android và Xiaomi.")
                            else if (route != null) {
                                Button({ close(); host.export(true) }, Modifier.fillMaxWidth().heightIn(min = 50.dp)) {
                                    Text("Chia sẻ tuyến với Zepp")
                                }
                                val scaled = savedZoom != 0
                                val code = if (scaled) "WB4" else "WB3"
                                Text("WristBridge 1.1.5 trên Zepp OS · Dán $code trong cài đặt WristBridge của Zepp. Chọn đường phố sáng, tối hoặc vệ tinh rồi mở lại ứng dụng trên đồng hồ. Mã có tọa độ và tên đường. Zepp tải ảnh qua mạng và gửi qua Bluetooth.",
                                    fontSize = 13.sp, color = colors.onSurfaceVariant)
                                Option("Sao chép $code và mở Zepp", Icons.Default.Share) {
                                    host.copyRoute(if (scaled) 4 else 3, true)
                                }
                                if (scaled) Option("Mã WB3 cho bản cũ · Thu phóng tự động", Icons.Default.Share) {
                                    host.copyRoute(3, true)
                                }
                                Option("Mã WB2 cho bản cũ", Icons.Default.Share) { host.copyRoute(2, true) }
                                Option("Mã WB1 cho bản cũ", Icons.Default.Share) { host.copyRoute(1, false) }
                            } else Text("Chọn điểm đến trước khi chuyển tuyến.", color = colors.primary)
                            Text("Khi đứng yên, đồng hồ tự giảm số lần vẽ lại. Chọn Chỉ tuyến trong Zepp để tắt tải ảnh.",
                                color = colors.onSurfaceVariant, fontSize = 13.sp)
                        } else {
                            Text("Bật chuyển thông báo WristBridge trong ${watch.companion}. Thử một lần trước chuyến đi. Nếu đồng hồ có chức năng nhập GPX, bạn có thể chuyển tuyến vào ứng dụng của hãng.",
                                color = colors.onSurfaceVariant)
                        }
                        if (!watch.zepp && route != null && !googleRouting) {
                            Option("Chia sẻ tuyến GPX", Icons.Default.Share) { close(); host.export(true) }
                        }
                        CompanionButton(watch)
                        Option("Thử thông báo đồng hồ", Icons.Default.Notifications, host::testAlert)
                        if (route != null && !googleRouting) Option("Lưu GPX", Icons.Default.Share) { close(); host.export(false) }
                    }
                    Pane.Steps -> items(route?.cues.orEmpty()) { cue ->
                        Row(Modifier.padding(vertical = 14.dp)) {
                            Text(Route.distance(cue.offset), Modifier.width(94.dp), color = colors.primary, fontWeight = FontWeight.SemiBold)
                            Text(cue.instruction, Modifier.weight(1f))
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                    else -> item {
                        Option("Nền bản đồ  ·  $layerTitle", Icons.Default.LocationOn, ::layers)
                        Option("Camera và chạy nền", Icons.Default.Notifications) { pane = Pane.Safety }
                        if (!active && !simulating) {
                            Option(if (offline) "Ngoại tuyến · Quản lý vùng hoặc trở về trực tuyến" else "Bản đồ ngoại tuyến", Icons.Default.LocationOn) { close(); host.offlineMenu() }
                            if (!googleRouting && !viet) {
                                Option("Ưu tiên và tránh đường · $objective", Icons.Default.Edit) { close(); host.settings() }
                                Text("Lọc theo dữ liệu nguồn cung cấp. Đường cấm, đường đất và phí có thể thiếu. Luôn theo biển báo.", fontSize = 13.sp, color = colors.onSurfaceVariant)
                                if (!offline && profile == "motorcycle") Option("GraphHopper · Máy chủ riêng", Icons.Default.Settings) { close(); host.hopper() }
                            }
                            if (!offline) Provider()
                        }
                        if (!offline) SatelliteProvider()
                        if (!active && !simulating) {
                            if (target.isNotEmpty()) {
                                Option("Ghi hoặc xóa cảnh báo tại đích", Icons.Default.Notifications) { close(); host.markHere() }
                            }
                        }
                        if (route != null) {
                            Option("Xem toàn tuyến", Icons.Default.LocationOn) { close(); host.overview() }
                            Option("Từng chặng từ điểm đi", Icons.AutoMirrored.Filled.List) { pane = Pane.Steps }
                        }
                        if (target.isNotEmpty()) Option("Lưu điểm đến", Icons.Default.Star) { close(); host.saved(true) }
                        if (!active && !simulating) {
                            Option("Quản lý địa điểm đã lưu", Icons.Default.Edit) { close(); host.saved(false) }
                            if (origin.isNotEmpty() || target.isNotEmpty())
                                Option("Xóa tuyến và hai điểm", Icons.Default.Delete) { close(); host.reset() }
                        }
                        Option("Tải lại bản đồ", Icons.Default.Refresh) { close(); host.load() }
                        Option("Dữ liệu và quyền riêng tư", Icons.Default.Info, host::info)
                    }
                }
            }
        }
    }

    @Composable
    private fun SharedTrip(trip: MapsShare.Place, dismiss: () -> Unit) {
        val keyboard = LocalSoftwareKeyboardController.current
        val choices = remember { mutableStateListOf<Pair<String,String>?>().apply {
            trip.stops.forEach { raw ->
                val point = Coordinates.parse(raw)
                add(when {
                    raw.isEmpty() -> "Vị trí của bạn" to ""
                    point != null -> raw to point
                    else -> null
                })
            }
        } }
        var resolving by remember { mutableIntStateOf(-1) }
        var options by remember { mutableStateOf(emptyList<Pair<String,String>>()) }
        var waiting by remember { mutableStateOf(false) }
        LaunchedEffect(trip) { keyboard?.hide() }
        LaunchedEffect(resolving) {
            if (resolving < 0) return@LaunchedEffect
            val name = trip.stops[resolving]
            waiting = true
            options = emptyList()
            try {
                options = runInterruptible(Dispatchers.IO) {
                    Services.search(name).map { it.name to it.point.display() }.distinct()
                }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { options = emptyList() }
            finally { waiting = false }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Hành trình từ Google Maps", fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Text("Kiểm tra các điểm theo thứ tự. WristBridge sẽ tính lại đường đi bằng nguồn đã chọn. Tuyến có thể khác Google Maps.",
                fontSize = 14.sp, color = colors.onSurfaceVariant)
            trip.stops.forEachIndexed { i, raw ->
                val choice = choices[i]
                val title = when (i) { 0 -> "Điểm đi"; trip.stops.lastIndex -> "Điểm đến"; else -> "Điểm dừng $i" }
                val lookup = raw.isNotEmpty() && Coordinates.parse(raw) == null
                Surface(shape = RoundedCornerShape(16.dp), color = colors.surfaceVariant) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(title, color = colors.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(choice?.first ?: raw, fontSize = 16.sp)
                        if (lookup) {
                            if (choice != null) Text(choice.second, fontSize = 13.sp)
                            TextButton({ resolving = if (resolving == i) -1 else i }) {
                                Text(if (resolving == i) "Đóng" else if (choice != null) "Đổi địa điểm" else "Tìm theo tên trên Photon")
                            }
                            if (resolving == i) {
                                if (waiting) LinearProgressIndicator(Modifier.fillMaxWidth())
                                else if (options.isEmpty()) Text("Chưa có kết quả. Thử liên kết chứa tọa độ.")
                                options.forEach { result ->
                                    Option(result.first + "  ·  " + result.second, Icons.Default.LocationOn) {
                                        choices[i] = result
                                        resolving = -1
                                    }
                                }
                            }
                        }
                    }
                }
            }
            val selected = trip.profile.ifEmpty { profile }
            Button({
                val confirmed = choices.filterNotNull()
                if (confirmed.size == trip.stops.size) {
                    dismiss()
                    host.importDirections(confirmed.map { it.second }, confirmed.first().first, confirmed.last().first, selected)
                }
            },enabled = choices.all { it != null }, modifier = Modifier.fillMaxWidth().heightIn(min=52.dp)) {
                Text("Tính tuyến · "+modes[selected].orEmpty())
            }
            choices.last()?.let { last ->
                TextButton({ dismiss(); host.select(last.second, last.first, false) }) { Text("Chỉ dùng điểm đến") }
            }
        }
    }

    @Composable
    private fun Search(activity: MapActivity, from: Boolean, dismiss: () -> Unit, select: (String,String,Boolean) -> Unit) {
        val near = remember { activity.searchNear() }
        val prefs = remember { activity.getSharedPreferences("places", Context.MODE_PRIVATE) }
        var recent by remember {
            mutableStateOf(runCatching {
                val data = JSONArray(prefs.getString("routeRecent", "[]"))
                List(data.length()) { data.getJSONArray(it).run { getString(0) to getString(1) } }
            }.getOrDefault(emptyList()))
        }
        fun saveHistory(items: List<Pair<String,String>>) {
            recent = items
            val json = JSONArray()
            items.forEach { json.put(JSONArray().put(it.first).put(it.second)) }
            prefs.edit().putString("routeRecent", json.toString()).apply()
        }
        var query by remember(sharedQuery) { mutableStateOf(sharedQuery) }
        val saved = remember {
            runCatching {
                val data = JSONArray(activity.getSharedPreferences("places", Context.MODE_PRIVATE).getString("saved","[]"))
                List(data.length()) { n ->
                    val item = data.getJSONObject(n)
                    val coord = item.getString("point")
                    item.optString("name").ifBlank { coord } to coord
                }
            }.getOrDefault(emptyList())
        }
        var directions by remember(query) { mutableStateOf<MapsShare.Place?>(null) }
        var results by remember(query) { mutableStateOf(emptyList<Pair<String,String>>()) }
        var message by remember { mutableStateOf("") }
        var submitted by remember { mutableIntStateOf(0) }
        val term = query.trim()
        val web = term.contains("://")
        val coord = remember(term) { if (web) null else Coordinates.parse(term) }
        LaunchedEffect(term, submitted) {
            results = emptyList()
            message = ""
            if (term.isEmpty()) return@LaunchedEffect
            if (offline && web) { message = "Ngoại tuyến chỉ tìm tên đường hoặc tọa độ."; return@LaunchedEffect }
            if (coord != null) {
                results = listOf(coord to coord)
                return@LaunchedEffect
            }
            if (!web && (term.startsWith("geo:") || term.matches(Regex("[-+., 0-9]+")))) {
                message = "Cần tọa độ hợp lệ, ví dụ 21.0285, 105.8542."
                return@LaunchedEffect
            }
            if (term.length < 2) return@LaunchedEffect
            message = "Đang tìm…"
            if (submitted == 0) delay(550)
            try {
                val place = if (web) runInterruptible(Dispatchers.IO) { MapsShare.resolve(term) } else null
                if (!from && place != null && place.stops.isNotEmpty()) {
                    directions = place
                    message = ""
                    return@LaunchedEffect
                }
                results = runInterruptible(Dispatchers.IO) {
                    if (place?.point != null) listOf(place.name to place.point)
                    else {
                        val list = when {
                            offline -> Services.nearby(LocalStore.open(activity).read(listOf(near), .037), near, term)
                            submitted < 0 -> Services.nominatim(term)
                            else -> Services.search(place?.name ?: term, near)
                        }
                        list.map { it.name to it.point.display() }.distinct()
                    }
                }
                message = if (results.isEmpty()) "Không tìm thấy. Thử thêm tên quận hoặc tỉnh." else ""
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { message = if (offline) "Chưa tìm được đường gần đây. Kiểm tra vùng đã tải." else if (web && e.message == "stops") "Liên kết cần có đích và tối đa 3 điểm dừng." else if (web) "Chưa đọc được đích. Chia sẻ một địa điểm Google Maps hoặc dán tọa độ." else "Không thể tìm. Kiểm tra mạng rồi bấm Tìm để thử lại." }
        }
        Dialog(dismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val focus = remember { FocusRequester() }
            val keyboard = LocalSoftwareKeyboardController.current
            LaunchedEffect(Unit) { focus.requestFocus() }
            Surface(Modifier.fillMaxSize(), color = colors.surface) {
                Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal = 12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).background(colors.background, RoundedCornerShape(20.dp)),
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton(dismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
                        val hint = if (from) "Tìm điểm đi" else "Bạn muốn đến đâu?"
                        BasicTextField(query, { query = it.take(4096); submitted = 0 },
                            Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = hint },
                            singleLine = true, textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                keyboard?.hide()
                                if (coord != null) select(coord, coord, from) else submitted = maxOf(0, submitted) + 1
                            }), cursorBrush = SolidColor(colors.primary),
                            decorationBox = { input -> Box { if (query.isEmpty()) Text(hint, color = colors.onSurfaceVariant); input() } })
                        if (query.isNotEmpty()) IconButton({ query = "" }) { Icon(Icons.Default.Close,"Xóa chữ") }
                        else Spacer(Modifier.width(12.dp))
                    }
                    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                        directions?.let { trip ->
                            item { key(trip) { SharedTrip(trip, dismiss) } }
                        }
                        if (directions == null && (web || term.isEmpty())) item {
                            Text(if (offline) "Tìm tên đường quanh điểm đi hoặc tâm bản đồ, hoặc dán tọa độ." else if (web) "Xác nhận điểm đến. WristBridge sẽ tính lại tuyến nên đường đi có thể khác Google Maps."
                                else "Bạn cũng có thể dán liên kết Google Maps hoặc tọa độ.",
                                Modifier.padding(12.dp), color = colors.primary, fontSize = 14.sp)
                        }
                        if (term.isEmpty()) item {
                            if (from) Option("Dùng vị trí của bạn", Icons.Default.LocationOn) { dismiss(); host.locate() }
                            Option(if (from) "Chọn điểm đi trên bản đồ" else "Nhấn giữ bản đồ để đặt đích", Icons.Default.LocationOn) {
                                dismiss(); pickingOrigin = from
                            }
                        }
                        val matches = saved.filter { Services.fold(it.first).contains(Services.fold(term)) }
                        if (matches.isNotEmpty()) item { Text("Đã lưu", Modifier.padding(10.dp), color = colors.primary) }
                        items(matches) { (title, point) -> Option(title, Icons.Default.Star) { select(point,title,from) } }
                        val last = recent.filter { Services.fold(it.first).contains(Services.fold(term)) && it !in matches }
                        if (last.isNotEmpty()) {
                            item { TextButton({ saveHistory(emptyList()) }) { Text("Gần đây   ·   Xóa lịch sử") } }
                            items(last) { (name, point) -> Option(name, Icons.Default.LocationOn) { select(point, name, from) } }
                        }
                        if (message.isNotEmpty()) {
                            item { Text(message, Modifier.padding(14.dp), color = colors.onSurfaceVariant) }
                        }
                        items(results) { (name, point) ->
                            Row(Modifier.fillMaxWidth().clickable {
                                if (!from && !web) saveHistory((listOf(name to point) + recent.filter { it.second != point }).take(6))
                                select(point,name,from)
                            }.padding(horizontal = 10.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, null, tint = colors.primary)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(if (name == point) name else name.substringBefore(", "), fontWeight = FontWeight.Bold)
                                    if (name != point) Text(name.substringAfter(", ",point), fontSize = 14.sp, color = colors.onSurfaceVariant)
                                }
                            }
                            HorizontalDivider(color = colors.outlineVariant)
                        }
                        if (directions == null) item {
                            if (!offline && !web && term.length > 2 && coord == null)
                                TextButton({ submitted = minOf(0, submitted)-1; keyboard?.hide() }) { Text("Tìm thêm ở Việt Nam · Nominatim") }
                            Text(if (offline) "© OpenStreetMap · Tìm trong vùng đã tải" else if (submitted < 0) "© OpenStreetMap contributors · Nominatim" else "Gợi ý gần điểm đi hoặc tâm bản đồ từ Photon. Chọn đích để tự lấy GPS và tính tuyến qua nguồn đã chọn.",
                                Modifier.padding(12.dp).clickable(onClick = host::info), color = colors.onSurfaceVariant, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Option(title: String, icon: ImageVector, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = action).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.primary)
        Spacer(Modifier.width(14.dp))
        Text(title, fontSize = 16.sp)
    }
}

@Composable
private fun Floating(icon: ImageVector?, label: String, action: () -> Unit, symbol: String = "") {
    Surface(action, Modifier.size(48.dp), shape = CircleShape, shadowElevation = 3.dp) {
        Box(contentAlignment = Alignment.Center) {
            if (icon != null) Icon(icon, label)
            else Glyph(symbol, colors.primary, description = label)
        }
    }
}

@Composable
private fun Glyph(id: String, tint: Color, dpSize: Int = 24, description: String? = null) {
    Canvas(Modifier.size(dpSize.dp).semantics { if (description != null) contentDescription = description }) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            val line = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun stroke(vararg points: Int) {
                val path = Path()
                path.moveTo(points[0].toFloat(), points[1].toFloat())
                for (i in 2 until points.size step 2) path.lineTo(points[i].toFloat(), points[i+1].toFloat())
                drawPath(path, tint, style = line)
            }
            fun ring(x: Int,y: Int,r: Float) = drawCircle(tint,r,Offset(x.toFloat(),y.toFloat()),style = line)
            when (id) {
                "gps" -> {
                    ring(12,12,8f); drawCircle(tint,3.6f)
                    stroke(12,1,12,4); stroke(12,20,12,23); stroke(1,12,4,12); stroke(20,12,23,12)
                }
                "watch" -> {
                    ring(12,12,7.5f); stroke(8,5,9,1,15,1,16,5); stroke(8,19,9,23,15,23,16,19)
                    stroke(12,8,12,12,15,14)
                }
                "swap" -> { stroke(4,8,8,4,12,8); stroke(8,4,8,17); stroke(12,16,16,20,20,16); stroke(16,20,16,7) }
                "go" -> drawPath(Path().apply { moveTo(12f,1f); lineTo(22f,22f); lineTo(12f,17f); lineTo(2f,22f); close() }, tint)
                "car" -> {
                    stroke(3,17,3,12,6,6,18,6,21,12,21,17,3,17)
                    stroke(4,11,20,11); stroke(5,17,5,19); stroke(19,17,19,19); stroke(6,14,8,14); stroke(16,14,18,14)
                }
                "bike" -> {
                    ring(5,16,3.6f); ring(19,16,3.6f)
                    stroke(5,16,9,9,16,9,12,16,5,16); stroke(12,16,8,6,6,6); stroke(19,16,15,4,18,4)
                }
                "motorcycle" -> {
                    ring(5,16,3.4f); ring(19,16,3.4f)
                    stroke(2,9,8,11,12,9,16,9); stroke(19,16,15,5,12,5)
                    stroke(5,16,9,11,12,16,16,9); stroke(5,16,12,16)
                }
                "foot" -> {
                    drawCircle(tint,2.2f,Offset(14f,3f))
                    stroke(5,13,7,9,12,7,16,11,20,11); stroke(12,7,10,14,15,17,16,22); stroke(10,14,8,19,4,22)
                }
                else -> { ring(5,18,3f); ring(19,6,3f); stroke(8,18,18,18,20,15,18,12,6,12,4,9,6,6,16,6) }
            }
        }
    }
}
