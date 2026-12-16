package io.github.xuantruongg03.wristbridge

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

@Composable
internal fun XiaomiAccountDialog(dismiss: () -> Unit, openShare: () -> Unit) {
    val context = LocalContext.current
    val host = BuildConfig.XIAOMI_LOGIN_HOST
    var failure by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Tài khoản Xiaomi") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (host.isEmpty()) {
                    Text("Bản này chưa có cấu hình đăng nhập Xiaomi.", fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Trình duyệt sẽ mở $host và chuyển đến account.xiaomi.com. Chỉ đăng nhập trên trang của Xiaomi.")
                }
                Text("Quyền đọc thiết bị của Xiaomi cho phép xem danh sách đồng hồ và vòng đeo tay trong trình duyệt. Quyền này không cấp AuthKey cho WristBridge.")
                Text("Nếu đã có liên kết Share QR từ OronBox, bạn có thể nhập khóa trên điện thoại. Không cần ghép đôi lại.")
                if (failure) Text("Không mở được trình duyệt.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            if (host.isEmpty()) {
                Button(onClick = openShare) { Text("Nhập từ OronBox") }
            } else {
                Button(onClick = {
                    // No callback intent, Bluetooth address, account ID, or secrets in this URL.
                    val url = Uri.Builder().scheme("https").authority(host).path("/xiaomi/login").build()
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE))
                        dismiss()
                    } catch (_: ActivityNotFoundException) {
                        failure = true
                    } catch (_: SecurityException) {
                        failure = true
                    }
                }) { Text("Đăng nhập Xiaomi") }
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Đóng") } }
    )
}

// Only a user gesture can read a single plain text item. Never resolve clipboard URIs.
private fun readExport(context: Context, selected: String): DeviceShare.Result = try {
    val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
    val text = clip?.takeIf { it.itemCount == 1 }?.getItemAt(0)?.text
    DeviceShare.read(text, selected)
} catch (_: RuntimeException) {
    DeviceShare.Result.Invalid
}

@Composable
internal fun DeviceShareDialog(
    device: PairedDevice,
    existing: Boolean,
    dismiss: () -> Unit,
    submit: (ByteArray) -> Unit
) {
    val context = LocalContext.current
    var result by remember(device.id) { mutableStateOf<DeviceShare.Result?>(null) }
    val match = result as? DeviceShare.Result.Match
    fun discard() {
        (result as? DeviceShare.Result.Match)?.clear()
        result = null
    }
    DisposableEffect(device.id) { onDispose { discard() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { discard() }
    AlertDialog(
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        onDismissRequest = dismiss,
        title = { Text("Nhập từ OronBox") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${device.name} · …${device.id.takeLast(5)}", fontWeight = FontWeight.SemiBold)
                if (match == null) {
                    Text("Trong OronBox, chọn thiết bị đã có khóa, mở Share QR rồi bấm Copy. Không chọn ghép đôi lại.")
                    Text("Chỉ bấm Dán khi đã sao chép liên kết của bạn. WristBridge kiểm tra địa chỉ Bluetooth trên máy và không mở liên kết.")
                }
                val hint = when (result) {
                    null -> null
                    DeviceShare.Result.Invalid -> "Không đọc được liên kết. Hãy sao chép lại từ Share QR."
                    DeviceShare.Result.DifferentDevice -> "Địa chỉ Bluetooth không khớp. Hãy chọn lại đúng đồng hồ."
                    DeviceShare.Result.MissingKey -> "Liên kết này không có AuthKey. Chưa lưu thay đổi nào."
                    is DeviceShare.Result.Match -> "Địa chỉ Bluetooth khớp. Sau khi lưu, bấm Kết nối và đọc ứng dụng để xác thực khóa."
                }
                if (hint != null) {
                    Text(
                        hint, color = if (match != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (match != null && existing) {
                    Text("Khóa mới sẽ thay thế khóa đang lưu trong WristBridge.", fontWeight = FontWeight.SemiBold)
                }
                Text("Liên kết có thể chứa khóa. Không gửi cho người khác và nhớ xóa lịch sử sao chép sau khi dùng.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            if (match == null) {
                Button(onClick = {
                    discard()
                    result = readExport(context, device.id)
                }) { Text("Dán và kiểm tra") }
            } else {
                Button(onClick = { match.take()?.let(submit) }) {
                    Text(if (existing) "Thay khóa" else "Lưu khóa")
                }
            }
        },
        dismissButton = { TextButton(onClick = dismiss) { Text("Hủy") } }
    )
}
