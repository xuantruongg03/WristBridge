package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
internal fun AuthKeyCard(
    device: PairedDevice,
    state: ProbeState,
    save: (String, ByteArray) -> Unit,
    delete: (String) -> Unit
) {
    var edit by remember(device.id) { mutableStateOf(false) }
    var confirmDelete by remember(device.id) { mutableStateOf(false) }
    var importing by remember(device.id) { mutableStateOf(false) }
    var account by remember(device.id) { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        edit = false
        confirmDelete = false
        importing = false
        account = false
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
                FilledTonalButton(
                    enabled = enabled, onClick = { edit = true },
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer
                    )
                ) {
                    Text(if (existing) "Đổi khóa" else "Nhập AuthKey")
                }
            }
            Text(
                when {
                    state.keyBusy -> "Đang cập nhật khóa…"
                    state.keyStatus == KeyStatus.CHECKING -> "Đang kiểm tra khóa trên máy…"
                    state.ready -> "Đã xác thực với đồng hồ"
                    state.keyStatus == KeyStatus.READY -> "Đã lưu trên máy · Android Keystore"
                    state.keyStatus == KeyStatus.UNREADABLE -> "Không đọc được khóa. Hãy thử mở lại ứng dụng trước khi đổi hoặc xóa khóa."
                    else -> "Chưa lưu khóa. Nhập AuthKey hoặc dùng liên kết chia sẻ thiết bị."
                },
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }
            )
            state.keyError?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodyMedium) }
            if (!state.busy) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = enabled, onClick = { importing = true },
                        contentPadding = PaddingValues(4.dp), modifier = Modifier.weight(1f)
                    ) { Text("Nhập từ OronBox") }
                    TextButton(
                        enabled = enabled, onClick = { account = true },
                        contentPadding = PaddingValues(4.dp), modifier = Modifier.weight(1f)
                    ) { Text("Tài khoản Xiaomi") }
                }
            }
        }
    }
    if (account && enabled) {
        XiaomiAccountDialog(dismiss = { account = false }, openShare = {
            account = false
            importing = true
        })
    }
    if (importing && enabled) {
        DeviceShareDialog(device, existing, dismiss = { importing = false }) {
            importing = false
            save(device.id, it)
        }
    }
    if (edit) {
        EditKeyDialog(device, existing, dismiss = { edit = false }) {
            edit = false
            save(device.id, it)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Xóa AuthKey trên máy?") },
            text = { Text("Chỉ xóa khóa của ${device.name} (…${device.id.takeLast(5)}) trong WristBridge. Ghép đôi và dữ liệu Mi Fitness được giữ nguyên.") },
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
private fun EditKeyDialog(
    device: PairedDevice,
    existing: Boolean,
    dismiss: () -> Unit,
    submit: (ByteArray) -> Unit
) {
    // Intentionally not rememberSaveable. No plaintext is restored after recreation.
    val input = remember { TextFieldState() }
    DisposableEffect(input) { onDispose { input.edit { replace(0, length, "") } } }
    val count = AuthKeyInput.count(input.text)
    val invalid = count < 0 || count > 32
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        onDismissRequest = dismiss,
        title = { Text(if (existing) "Đổi AuthKey" else "Nhập AuthKey") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${device.name} · …${device.id.takeLast(5)}", fontWeight = FontWeight.SemiBold)
                Text("Nhập 32 ký tự hệ 16. Có thể thêm 0x ở đầu.")
                BasicSecureTextField(
                    state = input,
                    textObfuscationMode = TextObfuscationMode.Hidden,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Khóa AuthKey" }
                        .border(1.dp, if (invalid) colors.error else colors.primary, RoundedCornerShape(12.dp))
                        .padding(14.dp)
                )
                Text(
                    when {
                        count < 0 -> "Chỉ dùng các ký tự 0–9, a–f và A–F."
                        count > 32 -> "Khóa quá dài. Cần đúng 32 ký tự."
                        count == 32 -> "32/32 · Đúng định dạng"
                        else -> "$count/32 ký tự"
                    },
                    color = if (invalid) colors.error else colors.primary, style = MaterialTheme.typography.bodySmall
                )
                Text("Khóa được bảo vệ bằng Android Keystore. WristBridge dùng khóa để xác thực với đồng hồ, không gửi trực tiếp AuthKey.")
                if (existing) Text("Lưu khóa mới sẽ thay thế khóa cũ trên máy.", fontWeight = FontWeight.Medium)
            }
        },
        confirmButton = {
            Button(enabled = count == 32, onClick = { AuthKeyInput.decode(input.text)?.let(submit) }) {
                Text(if (existing) "Thay khóa" else "Lưu khóa")
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Hủy") } }
    )
}
