package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
internal fun AuthKeyCard(
    device: PairedDevice,
    state: ProbeState,
    delete: (String) -> Unit
) {
    var confirmDelete by remember(device.id) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        confirmDelete = false
    }
    val colors = MaterialTheme.colorScheme
    val existing = state.keyStatus == KeyStatus.READY || state.keyStatus == KeyStatus.UNREADABLE
    val enabled = !state.locked && state.keyStatus != KeyStatus.CHECKING
    Surface(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Lock, null, tint = colors.primary, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text("AuthKey", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (existing) {
                    TextButton(enabled = enabled, contentPadding = PaddingValues(4.dp), onClick = { confirmDelete = true }) {
                        Text("Xóa", color = if (enabled) colors.error else colors.onSurfaceVariant)
                    }
                }
            }
            Text(
                when {
                    state.keyBusy -> "Đang xóa khóa…"
                    state.keyStatus == KeyStatus.CHECKING -> "Đang kiểm tra khóa trên máy…"
                    state.ready -> "Đã xác thực với đồng hồ"
                    state.keyStatus == KeyStatus.READY -> "Đã lưu trên máy · Android Keystore"
                    state.keyStatus == KeyStatus.UNREADABLE -> "Không đọc được khóa đã lưu. Hãy mở lại ứng dụng."
                    else -> "Chưa có khóa đã lưu. ZIP chỉ dùng để nhận diện và thử kết nối."
                },
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
            state.keyError?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa AuthKey trên máy?") },
            text = { Text("Chỉ xóa khóa của ${device.name} (…${device.id.takeLast(5)}) trong WristBridge. Bản này không thể nhập lại khóa đã xóa. Ghép đôi và dữ liệu Mi Fitness được giữ nguyên.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; delete(device.id) }) {
                    Text("Xóa khóa", color = colors.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Hủy") } }
        )
    }
}
