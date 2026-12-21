package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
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
    edit: () -> Unit,
    delete: (String) -> Unit
) {
    var confirmDelete by remember(device.id) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        confirmDelete = false
    }
    val colors = MaterialTheme.colorScheme
    val existing = state.keyStatus == KeyStatus.READY || state.keyStatus == KeyStatus.UNREADABLE
    val enabled = state.canEditKey(device.id)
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
                    state.keyBusy -> "Đang cập nhật khóa…"
                    state.keyStatus == KeyStatus.CHECKING -> "Đang kiểm tra khóa trên máy…"
                    state.ready -> "Đã xác thực với đồng hồ"
                    state.keyStatus == KeyStatus.READY -> "Đã lưu trên máy · Android Keystore"
                    state.keyStatus == KeyStatus.UNREADABLE -> "Không đọc được khóa đã lưu. Bạn có thể nhập lại."
                    else -> "Nhập khóa để đọc ứng dụng và cài tệp. ZIP chỉ dùng để nhận diện thiết bị."
                },
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
            FilledTonalButton(onClick = edit, enabled = enabled, modifier = Modifier.padding(top = 8.dp)) {
                Text(if (existing) "Thay AuthKey" else "Nhập AuthKey")
            }
            if (state.busy) Text("Hãy kết thúc phiên kết nối trước khi sửa khóa.", style = MaterialTheme.typography.bodySmall)
            state.keyError?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa AuthKey trên máy?") },
            text = { Text("Chỉ xóa khóa của ${device.name} (…${device.id.takeLast(5)}) trong WristBridge. Bạn sẽ cần nhập lại khóa để xác thực. Ghép đôi và dữ liệu Mi Fitness được giữ nguyên.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; delete(device.id) }) {
                    Text("Xóa khóa", color = colors.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Hủy") } }
        )
    }
}

@Composable
internal fun AuthKeyEditor(
    device: PairedDevice,
    replacing: Boolean,
    dismiss: () -> Unit,
    save: (String, ByteArray) -> Unit
) {
    // Intentionally never saved to the instance state, navigation stack or ViewModel.
    var draft by remember(device.id) { mutableStateOf("") }
    val count = AuthKeyInput.length(draft)
    val invalid = count < 0 || count > 32
    fun close() {
        draft = ""
        dismiss()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { close() }
    AlertDialog(
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        onDismissRequest = ::close,
        title = { Text(if (replacing) "Thay AuthKey?" else "Nhập AuthKey") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${device.name} · …${device.id.takeLast(5)}", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("AuthKey của đồng hồ") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = invalid,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = ImeAction.Done
                    ),
                    supportingText = {
                        Text(when {
                            count < 0 -> "Chỉ nhập ký tự 0–9, A–F. Có thể thêm 0x ở đầu."
                            count > 32 -> "Khóa quá dài. Cần đúng 32 ký tự hex."
                            else -> "$count/32 ký tự hex · 0–9, A–F"
                        })
                    }
                )
                Text(if (replacing) "Lưu sẽ thay khóa của đồng hồ này. Hãy kiểm tra đúng thiết bị trước khi thay."
                    else "Khóa được mã hóa trên điện thoại. Không cần ZIP Mi Fitness.",
                    style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            Button(enabled = count == 32, onClick = {
                val key = AuthKeyInput.decode(draft) ?: return@Button
                close()
                save(device.id, key)
            }) { Text(if (replacing) "Thay khóa" else "Lưu khóa") }
        },
        dismissButton = { TextButton(onClick = ::close) { Text("Hủy") } }
    )
}
