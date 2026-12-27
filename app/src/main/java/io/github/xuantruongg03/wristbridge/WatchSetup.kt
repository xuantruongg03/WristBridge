package io.github.xuantruongg03.wristbridge

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri

// Keep instructions available without networking or a paired watch.
@Composable
internal fun WatchSetup(initialZepp: Boolean = false, onClose: () -> Unit) {
    val context = LocalContext.current
    var zepp by rememberSaveable { mutableStateOf(initialZepp) }
    val companion = if (zepp) "Zepp" else "Mi Fitness"
    val appId = if (zepp) "com.huami.watch.hmwatchmanager" else MI_FITNESS
    val colors = MaterialTheme.colorScheme
    fun open(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
            .onFailure { Toast.makeText(context, "Không mở được liên kết. Kiểm tra trình duyệt.", Toast.LENGTH_LONG).show() }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cài đặt đồng hồ") },
        text = {
            Column {
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Xiaomi", "Amazfit").forEachIndexed { i, name ->
                        val selected = zepp == (i == 1)
                        Surface(selected = selected, onClick = { zepp = i == 1 },
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.weight(1f),
                            color = if (selected) colors.primaryContainer else colors.surfaceVariant,
                            contentColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant) {
                            Box(Modifier.heightIn(min = 48.dp).padding(6.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
                key(zepp) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (zepp) {
                            Text("Amazfit Cheetah Round", fontWeight = FontWeight.Bold, color = colors.primary)
                            Text("Ghép đồng hồ trong Zepp. Bạn có thể nhận chỉ dẫn và chuyển tuyến GPX mà không cần cài thêm ứng dụng trên đồng hồ.")
                            Text("Nhận chỉ dẫn", fontWeight = FontWeight.Bold)
                            Text("Bật thông báo WristBridge trong Android và bật chuyển thông báo của WristBridge trong Zepp. Vào Bản đồ → Đồng hồ → Amazfit Cheetah Round → Thử thông báo đồng hồ.")
                            Text("Chuyển tuyến GPX", fontWeight = FontWeight.Bold)
                            Text("Tìm tuyến trước. Trong mục Amazfit, chọn Chia sẻ tuyến với Zepp. Nếu Zepp không hiện trong danh sách, chọn Lưu GPX rồi nhập tệp trong Zepp. Gửi tuyến tới đồng hồ nếu thiết bị hỗ trợ.")
                            Text("Bản thử Zepp OS", fontWeight = FontWeight.Bold)
                            Text("Gói ZAB dành cho nhà phát triển. Cài qua mã QR của Zeus. Chọn Sao chép WB3 và mở Zepp. Dán mã vào cài đặt WristBridge trong Zepp. Bật Vệ tinh EOX để nhận ảnh qua Bluetooth. Zepp gửi vùng bản đồ tới EOX. Có thể bật Mô phỏng để thử khi đứng yên. Mở lại ứng dụng trên đồng hồ sau khi chỉnh.")
                            TextButton(onClick = { open("https://github.com/xuantruongg03/WristBridge/tree/main/cheetah") }) {
                                Text("Xem hướng dẫn Zepp OS")
                            }
                        } else {
                            Text("Xiaomi Watch S5 · 46 mm Global", fontWeight = FontWeight.Bold, color = colors.primary)
                            Text("Đã có WristKit ${BundledKit.VERSION}?", fontWeight = FontWeight.Bold)
                            Text("Giữ kết nối Mi Fitness. Ở tab Đồng hồ, chạm Mở bản đồ S5 qua Mi Fitness. Chọn S5 và cấp quyền lần đầu.")
                            Text("Cài lần đầu hoặc cập nhật", fontWeight = FontWeight.Bold)
                            Text("1. Ghép S5 trong Mi Fitness. Bật Bluetooth, cấp quyền Thiết bị ở gần cho WristBridge và chọn đúng S5 ở tab Đồng hồ.")
                            Text("2. Nếu chưa lưu khóa, chọn Nhập AuthKey và xem hướng dẫn tại đó. Chỉ dùng khóa của đồng hồ bạn sở hữu. Giữ kín khóa và nhật ký.")
                            Text("3. Chọn Cài / cập nhật WristKit → Kiểm tra và cài. RPK đã có sẵn trong APK. Nếu Bluetooth bận, tạm ngắt kết nối trực tiếp của ứng dụng khác và giữ ghép đôi.")
                            Text("4. Chờ xác nhận, kết thúc Bluetooth trực tiếp rồi mở lại Mi Fitness. Khi S5 đã đồng bộ, mở bản đồ như hướng dẫn trên.")
                            Text("Thử bản đồ", fontWeight = FontWeight.Bold)
                            Text("Trong Bản đồ → Đồng hồ → Xiaomi Watch S5, chọn 3 s hoặc 5 s. Quay lại bản đồ và chọn Thử tuyến TP.HCM khi chưa nhập điểm đi và đến.")
                        }
                        TextButton(onClick = { open("https://play.google.com/store/apps/details?id=$appId") }) {
                            Text("Tìm $companion trên Google Play")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Đóng") } }
    )
}

@Composable
internal fun WatchSetupButton(zepp: Boolean = false, tint: Color = MaterialTheme.colorScheme.primary) {
    var visible by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { visible = true }, colors = ButtonDefaults.textButtonColors(contentColor = tint)) {
        Icon(Icons.Default.Info, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (zepp) "Hướng dẫn cài Amazfit" else "Hướng dẫn cài Xiaomi")
    }
    if (visible) WatchSetup(zepp) { visible = false }
}
