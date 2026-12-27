package io.github.xuantruongg03.wristbridge

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.xuantruongg03.wristbridge.nova.MapActivity

@Composable
internal fun CompanionCard(state: ProbeState, install: (String) -> Unit) {
    val context = LocalContext.current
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
                device == null -> "Bản đồ dùng được ngay. Chọn đồng hồ để cài WristKit."
                state.importing -> "Đang kiểm tra tệp…"
                !canInstall -> action.hint
                else -> "Bản đồ trên S5, chỉ dẫn và rung trước khi rẽ. Đã kèm ứng dụng đồng hồ."
            }, color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { context.startActivity(Intent(context, MapActivity::class.java)) },
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink),
                    contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Bản đồ") }
                if (device != null) {
                    TextButton(onClick = { confirm = true }, enabled = canInstall,
                        colors = ButtonDefaults.textButtonColors(contentColor = Mint,
                            disabledContentColor = Mint.copy(alpha = .52f))) {
                        Text("Cài / cập nhật")
                    }
                }
            }
        }
    }
    if (confirm && canInstall && device != null) {
        AlertDialog(onDismissRequest = { confirm = false },
            title = { Text("Cài hoặc cập nhật WristKit?") },
            text = { Text("${device.name} · …${device.id.takeLast(5)}\n\nWristBridge sẽ đọc danh sách ứng dụng rồi cài WristKit ${BundledKit.VERSION} nếu chưa có, hoặc cập nhật bản cũ tại chỗ. Bản bằng hoặc mới hơn được giữ nguyên.\n\nKênh XMS sẽ dừng khi dùng Bluetooth trực tiếp. Sau khi xong, chờ Mi Fitness kết nối lại.") },
            confirmButton = { Button(onClick = { confirm = false; install(device.id) }) { Text("Kiểm tra và cài") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Hủy") } })
    }
}
