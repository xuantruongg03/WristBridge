package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SessionOptions(state: ProbeState, configure: (ProbeOptions) -> Unit) {
    val options = state.options
    var dialog by remember(state.selection) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val available = !state.locked
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Giữ kết nối", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { dialog = true }, enabled = available) {
                    Icon(Icons.Default.Settings, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Tùy chọn")
                }
            }
            Row(Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(14.dp))
                .background(colors.background).padding(4.dp)) {
                for (duration in listOf(30, 60)) {
                    val selected = options.seconds == duration
                    Box(Modifier.weight(1f).heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) colors.primary else colors.background)
                        .selectable(selected, available, Role.RadioButton) {
                            configure(options.copy(seconds = duration))
                        }, contentAlignment = Alignment.Center) {
                        Text("$duration giây", fontWeight = FontWeight.SemiBold,
                            color = if (selected) colors.onPrimary else colors.onSurfaceVariant)
                    }
                }
            }
            Text(
                (if (options.mode == ProbeMode.COMPATIBILITY) "RFCOMM tương thích" else "RFCOMM chuẩn") +
                    if (options.l1) " · Hello + L1" else " · Chỉ Hello",
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 10.dp)
            )
            Text("Vẫn theo dõi khi bạn chuyển sang Mi Fitness.", style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
    if (dialog) {
        var l1 by remember { mutableStateOf(options.l1) }
        var standard by remember { mutableStateOf(options.mode == ProbeMode.STANDARD) }
        AlertDialog(
            onDismissRequest = { dialog = false },
            title = { Text("Tùy chọn kết nối") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Thử thiết lập L1", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(modifier = Modifier.semantics { contentDescription = "Thử thiết lập L1" },
                            checked = l1, onCheckedChange = { l1 = it })
                    }
                    Text("Thử nghiệm sau Hello với SPP v2 hoặc v3. Chỉ trao đổi tham số phiên, không gửi AuthKey hay tệp.")
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Dùng RFCOMM chuẩn", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Switch(modifier = Modifier.semantics { contentDescription = "Dùng RFCOMM chuẩn" },
                            checked = standard, onCheckedChange = { standard = it })
                    }
                    Text("Chỉ bật để chẩn đoán. Mặc định dùng RFCOMM tương thích, không yêu cầu xác thực kênh Bluetooth.")
                }
            },
            confirmButton = {
                Button(onClick = {
                    dialog = false
                    configure(options.copy(l1 = l1,
                        mode = if (standard) ProbeMode.STANDARD else ProbeMode.COMPATIBILITY))
                }) { Text("Áp dụng") }
            },
            dismissButton = { TextButton(onClick = { dialog = false }) { Text("Hủy") } }
        )
    }
}

@Composable
internal fun SessionProgress(state: ProbeState) {
    val target = state.options.seconds
    val holding = state.phase == Phase.HOLDING
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (holding) "Theo dõi kết nối" else "Thiết lập kết nối",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                if (holding) {
                    Text("${state.heldSeconds} / $target s", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            }
            if (holding) {
                LinearProgressIndicator(progress = { state.heldSeconds.toFloat() / target },
                    modifier = Modifier.fillMaxWidth(), trackColor = colors.primaryContainer)
            } else LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = colors.primaryContainer)
            Text(if (holding) "Mở Mi Fitness và thử đồng bộ. Quay lại đây để xem kết quả hoặc dừng sớm."
                else "Bắt đầu tính giờ sau khi thiết lập xong. WristBridge sẽ tự đóng kênh khi hết giờ.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}
