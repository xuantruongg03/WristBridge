package io.github.xuantruongg03.wristbridge

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlin.math.*

private class Viewport(val camera: Camera, val size: IntSize, tilePx: Double) {
    val span = camera.span(tilePx)
    val midpoint = Offset(size.width / 2f, size.height / 2f)
    private val z = floor(camera.zoom).toInt()
    private val count = 1 shl z
    private val side = span / count
    private val left = camera.center.x * count - midpoint.x / side
    private val top = camera.center.y * count - midpoint.y / side

    fun offset(point: World) = midpoint + Offset((point.dx(camera.center) * span).toFloat(),
        ((point.y - camera.center.y) * span).toFloat())

    fun visible() = buildList<Pair<Tile, IntRect>> {
        for (x in floor(left).toInt() until ceil(left + this@Viewport.size.width / side).toInt()) {
            for (y in floor(top).toInt().coerceAtLeast(0) until ceil(top + this@Viewport.size.height / side).toInt().coerceAtMost(count)) {
                val rect = IntRect(((x - left) * side).roundToInt(), ((y - top) * side).roundToInt(),
                    ((x + 1 - left) * side).roundToInt(), ((y + 1 - top) * side).roundToInt())
                add(Tile(z, Math.floorMod(x, count), y) to rect)
            }
        }
    }
}

@Composable
private fun MapButton(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Surface(shape = CircleShape, color = Color.White, contentColor = Ink, shadowElevation = 3.dp) {
        IconButton(onClick, Modifier.size(40.dp).semantics { contentDescription = label }) { content() }
    }
}

@Composable
internal fun JourneyMap(
    day: Journey, current: Fix?, focus: Position?, selected: Stay?, onStay: (Stay) -> Unit,
    onFit: () -> Unit, onLocate: () -> Unit, expanded: Boolean, expand: () -> Unit, bounds: DpSize
) {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val tilePx = with(LocalDensity.current) { 172.dp.toPx().toDouble() }
    val size = with(LocalDensity.current) { IntSize(bounds.width.roundToPx(), bounds.height.roundToPx()) }
    val tracks = remember(day) { day.tracks.map { t -> t.points.map { it.project() } } }
    val fit = remember(tracks, size, tilePx) {
        Camera.fit(tracks.flatten(), (size.width / tilePx * 0.64).coerceAtLeast(0.1),
            (size.height / tilePx * 0.60).coerceAtLeast(0.1))
    }
    var manual by remember(focus) { mutableStateOf<Camera?>(null) }
    var country by remember() { mutableStateOf(false) }
    LaunchedEffect(focus) { if (focus != null) country = false }
    val regional = manual == null && (country || focus == null && tracks.isEmpty())
    val nation = remember(size, tilePx) {
        Camera.fit(countryFrame, (size.width / tilePx * .88).coerceAtLeast(.1),
            (size.height / tilePx * .85).coerceAtLeast(.1))
    }
    val coasts = if (regional) (context.applicationContext as BridgeApp).coasts else emptyList()
    val camera = if (regional) nation else manual ?: focus?.let { Camera(it.project(), 16.0) } ?: fit
    val view = remember(camera, size, tilePx) { Viewport(camera, size, tilePx) }
    val latest by rememberUpdatedState(view)
    val tiles = remember(view, regional) { if (regional) emptyList() else view.visible() }
    val images = remember { mutableStateMapOf<Tile, ImageBitmap?>() }
    var retry by remember { mutableIntStateOf(0) }
    val wanted = tiles.map { it.first }.toSet()
    LaunchedEffect(wanted) { images.keys.toList().filterNot { it in wanted }.forEach { images.remove(it) } }
    for (id in wanted) key(id, retry) {
        LaunchedEffect(Unit) {
            if (images[id] == null) {
                delay(200)
                images[id] = StreetTiles.load(context, id)?.asImageBitmap()
            }
        }
    }
    val stops = day.stays.map { it to view.offset(it.center.project()) }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER
        isFakeBoldText = true; color = android.graphics.Color.WHITE } }
    fun zoom(step: Double) { manual = camera.copy(zoom = (camera.zoom + step).coerceIn(2.0, 18.0)) }

    Box(Modifier.size(bounds).clip(RoundedCornerShape(22.dp)).background(Color(0xFFE4EDEB))) {
        Canvas(Modifier.fillMaxSize().semantics { contentDescription = if (regional) "Việt Nam, Hoàng Sa và Trường Sa" else "Bản đồ hành trình, ${stops.size} điểm dừng" }
            .pointerInput(tilePx) {
                detectTransformGestures { centroid, pan, scale, _ ->
                    val old = latest
                    val next = old.camera.copy(zoom = (old.camera.zoom + log2(scale.toDouble())).coerceIn(2.0, 18.0))
                    val anchor = centroid - old.midpoint
                    val span = next.span(tilePx)
                    manual = next.copy(center = old.camera.center.move(
                        anchor.x / old.span - (anchor.x + pan.x) / span,
                        anchor.y / old.span - (anchor.y + pan.y) / span))
                }
            }.pointerInput(stops) {
                detectTapGestures(onDoubleTap = { zoom(1.0) }) { tap ->
                    stops.minByOrNull { (it.second - tap).getDistance() }
                        ?.takeIf { (it.second - tap).getDistance() < 25.dp.toPx() }?.let { onStay(it.first) }
                }
            }) {
            for ((id, rect) in tiles) images[id]?.let {
                drawImage(it, dstOffset = rect.topLeft, dstSize = rect.size, filterQuality = FilterQuality.Low)
            }
            drawVietnam(coasts, regional, camera.zoom, view::offset)
            val blue = Color(0xFF1665D8)
            val teal = Color(0xFF007A70)
            fun dot(pos: Offset, color: Color) {
                drawCircle(Color.White, 8.dp.toPx(), pos)
                drawCircle(color, 5.5.dp.toPx(), pos)
            }
            for (track in tracks) {
                val path = Path()
                var previous: Offset? = null
                for (w in track) {
                    val pos = view.offset(w)
                    if (previous == null || abs(previous.x - pos.x) > view.span / 2) path.moveTo(pos.x, pos.y)
                    else path.lineTo(pos.x, pos.y)
                    previous = pos
                }
                for ((c, width) in listOf(Color.White to 7.dp, teal to 4.dp)) {
                    drawPath(path, c, style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                dot(view.offset(track.first()), teal)
                if (track.size > 1) dot(view.offset(track.last()), Ink)
            }
            stops.forEachIndexed { i, (stay, pos) ->
                drawCircle(Color.White, 14.dp.toPx(), pos)
                drawCircle(if (stay == selected) Color(0xFFB34412) else Ink, 12.dp.toPx(), pos)
                paint.textSize = 12.dp.toPx()
                drawContext.canvas.nativeCanvas.drawText((i + 1).toString(), pos.x, pos.y - (paint.ascent() + paint.descent()) / 2, paint)
            }
            current?.let {
                val pos = view.offset(it.point.project())
                drawCircle(blue.copy(alpha = 0.18f), 21.dp.toPx(), pos)
                dot(pos, blue)
            }
        }
        Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MapButton(if (expanded) "Thu gọn" else "Mở rộng bản đồ", expand) {
                Text(if (expanded) "↙" else "↗", fontSize = 22.sp)
            }
            if (!regional) {
                Surface(onClick = { onFit(); manual = null; country = true }, color = Color.White,
                    contentColor = Ink, shape = CircleShape) {
                    Text("Việt Nam", Modifier.padding(horizontal = 10.dp, vertical = 10.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            if ((manual != null || focus != null || country) && tracks.isNotEmpty()) {
                Surface(onClick = { manual = null; country = false; onFit() }, color = Color.White, contentColor = Ink, shape = CircleShape) {
                    Text("Toàn tuyến", Modifier.padding(horizontal = 12.dp, vertical = 10.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (size.height / tilePx > 0.86) {
                MapButton("Phóng to", { zoom(1.0) }) { Icon(Icons.Default.Add, null) }
                MapButton("Thu nhỏ", { zoom(-1.0) }) { Text("−", fontSize = 24.sp) }
            }
            MapButton("Vị trí hiện tại", { manual = null; country = false; onLocate() }) { Icon(Icons.Default.LocationOn, null, tint = Color(0xFF1665D8)) }
        }
        Column(Modifier.align(Alignment.BottomStart), horizontalAlignment = Alignment.Start) {
            val failed = wanted.any { it in images && images[it] == null }
            if (failed) Text("Thiếu nền bản đồ · Tải lại", Modifier.background(Ink, RoundedCornerShape(topEnd = 12.dp))
                .clickable { images.keys.toList().filter { images[it] == null }.forEach { images.remove(it) }; retry++ }
                .padding(horizontal = 10.dp, vertical = 6.dp), color = Color.White, fontSize = 12.sp)
            else if (wanted.any { it !in images }) LinearProgressIndicator(Modifier.width(110.dp).height(3.dp))
            Text(if (regional) "Tổng quan · Natural Earth" else "© OpenStreetMap contributors", Modifier.background(Color.White.copy(alpha = 0.92f))
                .clickable { runCatching { uri.openUri(if (regional) "https://www.naturalearthdata.com/" else "https://www.openstreetmap.org/copyright") } }
                .padding(horizontal = 12.dp, vertical = 3.dp), fontSize = 10.sp, lineHeight = 13.sp, color = Ink)
        }
    }
}
