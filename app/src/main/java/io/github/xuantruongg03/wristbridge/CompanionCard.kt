package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
internal fun CompanionCard(state: ProbeState, install: (String) -> Unit) {
    val device = state.selected
    val action = state.installAction(false)
    val canInstall = device != null && !state.importing && action.canConfirm
    var confirm by remember(device?.id, canInstall) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { confirm = false }
    Surface(shape = RoundedCornerShape(22.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = Mint)
                Spacer(Modifier.width(8.dp))
                Text("WristKit · ${BundledKit.VERSION}", fontWeight = FontWeight.Bold, color = Mint)
            }
            Text(when {
                state.ready -> "Ngắt kết nối trực tiếp trước khi mở bản đồ qua Mi Fitness."
                device == null -> "Chọn đồng hồ đã ghép đôi để cài WristKit."
                state.importing -> "Đang kiểm tra tệp…"
                !canInstall -> action.hint
                else -> "Sẵn sàng cài đặt. WristBridge tự kiểm tra phiên bản trên đồng hồ."
            }, color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (device != null) {
                    Button(onClick = { confirm = true }, enabled = canInstall, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink,
                            disabledContentColor = Mint.copy(alpha = .52f))) {
                        Text("Cài / cập nhật WristKit")
                    }
                }
            }
        }
    }
    if (confirm && canInstall) {
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Text("Cài hoặc cập nhật WristKit?") },
            text = { Text("${device.name} · …${device.id.takeLast(5)}\n\nWristBridge sẽ đọc danh sách ứng dụng rồi cài WristKit ${BundledKit.VERSION} nếu chưa có, hoặc cập nhật bản cũ tại chỗ. Bản bằng hoặc mới hơn được giữ nguyên.\n\nKênh XMS sẽ dừng khi dùng Bluetooth trực tiếp. Sau khi xong, chờ Mi Fitness kết nối lại.") },
            confirmButton = { Button(onClick = { confirm = false; install(device.id) }) { Text("Kiểm tra và cài") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Hủy") } })
    }
}
