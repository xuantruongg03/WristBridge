package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class Section(val label: String) {
    WATCH("Đồng hồ"), FACES("Mặt số"), MAP("Bản đồ"), WALLET("Cá nhân"), TOOLS("Tiện ích")
}
internal enum class Detail { DEVICES, KIT, LOG, PERSONAL, ALERTS }

@Composable
internal fun compactWindow(height: Int): Boolean {
    val size = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    return with(androidx.compose.ui.platform.LocalDensity.current) { size.height.toDp() < height.dp }
}

@Composable
internal fun BridgeNavigation(active: Section, busy: Boolean, go: (Section) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val compact = compactWindow(520)
    val top = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    Surface(color = colors.surface, shape = top, shadowElevation = 9.dp) {
        Row(Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 4.dp, vertical = if (compact) 2.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Section.entries.forEach { tab ->
                val chosen = tab == active
                val map = tab == Section.MAP
                val tint = if (chosen || map) colors.primary else colors.onSurfaceVariant
                Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp))
                    .selectable(chosen, role = Role.Tab, onClick = { go(tab) })
                    .heightIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    val diameter = if (compact) 34.dp else 44.dp
                    Box(Modifier.size(52.dp, diameter), contentAlignment = Alignment.Center) {
                        if (map) {
                            Box(Modifier.size(diameter).background(
                                Brush.linearGradient(listOf(Color(0xff079380), Color(0xff005b61))), CircleShape),
                                contentAlignment = Alignment.Center) {
                                TabGlyph(tab, Color.White)
                            }
                        } else {
                            Box(Modifier.size(48.dp, 32.dp)
                                .background(if (chosen) colors.primaryContainer else Color.Transparent, CircleShape),
                                contentAlignment = Alignment.Center) {
                                TabGlyph(tab, if (chosen) colors.onPrimaryContainer else tint)
                                if (tab == Section.WATCH && busy) {
                                    Box(Modifier.align(Alignment.TopEnd).size(8.dp).background(colors.primary, CircleShape))
                                }
                            }
                        }
                    }
                    Text(tab.label, fontSize = 12.sp, lineHeight = 17.sp, color = tint,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (chosen || map) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun TabGlyph(tab: Section, tint: Color) {
    Canvas(Modifier.size(if (tab == Section.MAP) 26.dp else 22.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            val line = Stroke(1.85f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun contour(path: Path.() -> Unit) = drawPath(Path().apply(path), tint, style = line)
            when (tab) {
                Section.WATCH -> {
                    drawCircle(tint, 7.3f, Offset(12f,12f), style = line)
                    contour { moveTo(8f,5.7f); lineTo(9f,1.5f); lineTo(15f,1.5f); lineTo(16f,5.7f) }
                    contour { moveTo(8f,18.3f); lineTo(9f,22.5f); lineTo(15f,22.5f); lineTo(16f,18.3f) }
                    contour { moveTo(12f,8f); lineTo(12f,12f); lineTo(15f,13.5f) }
                }
                Section.FACES -> {
                    drawCircle(tint, 9.4f, Offset(12f,12f), style = line)
                    drawCircle(tint, 1.6f, Offset(12f,12f))
                    contour {
                        moveTo(7f,8f); lineTo(12f,12f); lineTo(16.5f,7.5f)
                        moveTo(12f,17f); lineTo(12f,19f)
                    }
                }
                Section.MAP -> {
                    // Rounded navigation arrow with a cut-in tail.
                    drawPath(Path().apply {
                        moveTo(20.1f, 2.9f)
                        quadraticTo(22f, 2f, 21.1f, 3.9f)
                        lineTo(14.1f, 20.6f)
                        quadraticTo(13.3f, 22.6f, 12.4f, 20.5f)
                        lineTo(10f, 14f)
                        lineTo(3.5f, 11.6f)
                        quadraticTo(1.4f, 10.7f, 3.4f, 9.9f)
                        close()
                    }, tint)
                }
                Section.WALLET -> {
                    drawRoundRect(tint, Offset(2.5f, 6.5f), Size(19f, 14f), CornerRadius(3f), style = line)
                    contour {
                        moveTo(3f, 8f); quadraticTo(3f, 5.7f, 5.8f, 5f)
                        lineTo(15f, 2.4f); quadraticTo(18f, 1.7f, 18f, 4.7f); lineTo(18f, 6.5f)
                        moveTo(21f, 11f); lineTo(16f, 11f)
                        quadraticTo(12.5f, 13.5f, 16f, 16f); lineTo(21f, 16f)
                    }
                    drawCircle(tint, 1f, Offset(17.5f, 13.5f))
                }
                Section.TOOLS -> for (x in listOf(3f,14f)) for (y in listOf(3f,14f)) {
                    drawRoundRect(tint, Offset(x,y), Size(7f,7f), CornerRadius(1.8f), style = line)
                }
            }
        }
    }
}

@Composable
internal fun MenuRow(title: String, subtitle: String, icon: ImageVector, click: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = click, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = colors.primary, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ToolsScreen(running: Boolean, open: (Detail) -> Unit) {
    val guide = rememberSaveable { mutableStateOf(false) }
    if (guide.value) WatchSetup { guide.value = false }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tiện ích", fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 16.dp))
        MenuRow("Hướng dẫn cài đồng hồ", "Xiaomi, Amazfit và các hãng khác", Icons.Default.Info) { guide.value = true }
        MenuRow("Thông báo trên S5", "Zalo, Messenger, cuộc gọi và trả lời nhanh", Icons.Default.Notifications) { open(Detail.ALERTS) }
        MenuRow("Bộ sưu tập", "Mã 2FA, thẻ QR và đồng hồ thú cưng", Icons.Default.Lock) { open(Detail.PERSONAL) }
        MenuRow("WristKit", if (running) "Đang mở kênh XMS" else "Cài bản đi kèm và kết nối XMS", Icons.Default.Share) { open(Detail.KIT) }
        MenuRow("Thiết bị và kết nối", "Đổi đồng hồ, Mi Fitness và AuthKey", Icons.Default.Settings) { open(Detail.DEVICES) }
        MenuRow("Nhật ký", "Xem và sao chép báo cáo kết nối", Icons.AutoMirrored.Filled.List) { open(Detail.LOG) }
        Text("WristBridge ${BuildConfig.VERSION_NAME}  ·  Build ${BuildConfig.VERSION_CODE}",
            modifier = Modifier.padding(8.dp).align(Alignment.CenterHorizontally),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}
