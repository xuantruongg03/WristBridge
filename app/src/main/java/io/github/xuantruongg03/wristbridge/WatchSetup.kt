package io.github.xuantruongg03.wristbridge

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
internal fun WatchSetup(initial: WatchModel? = null, onClose: () -> Unit) {
    val context = LocalContext.current
    val list = remember { WatchModels.read(context) }
    var modelName by rememberSaveable {
        mutableStateOf((initial ?: WatchModels.restore(list, context.getSharedPreferences("planner", 0))).name)
    }
    val model = list.find { it.name == modelName } ?: WatchModels.s5
    val companion = model.companion
    val appId = model.appId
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
                WatchPicker(list, model) { modelName = it.name }
                key(model) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (model.zepp) {
                            Text("Ghép đồng hồ trong Zepp. Bật thông báo để nhận chỉ dẫn. Có thể chuyển tuyến GPX nếu mẫu hỗ trợ nhập tuyến.")
                            Text("Nhận chỉ dẫn", fontWeight = FontWeight.Bold)
                            Text("Bật thông báo WristBridge trong Android và bật chuyển thông báo của WristBridge trong Zepp. Vào Bản đồ → Đồng hồ → Đổi → ${model.name} → Thử thông báo đồng hồ.")
                            Text("Chuyển tuyến GPX", fontWeight = FontWeight.Bold)
                            Text("Tìm tuyến trước. Trong mục Amazfit, chọn Chia sẻ tuyến với Zepp. Nếu Zepp không hiện trong danh sách, chọn Lưu GPX rồi nhập tệp trong Zepp. Gửi tuyến tới đồng hồ nếu thiết bị hỗ trợ.")
                            Text("Bản thử Zepp OS", fontWeight = FontWeight.Bold)
                            Text("Gói ZAB dành cho nhà phát triển. Cài qua mã QR của Zeus. Tại Thu phóng mặc định, xem thử và lưu mức muốn dùng. Chọn Sao chép WB4 và mở Zepp nếu đã đổi mức, hoặc WB3 khi dùng tự động. Dán mã vào cài đặt WristBridge trong Zepp. Chọn Đường phố sáng, Đường phố tối hoặc Vệ tinh EOX để tải nền qua Bluetooth. Zepp gửi vùng bản đồ tới EOX. Chọn Chỉ tuyến để tắt tải ảnh. Có thể bật Mô phỏng để thử khi đứng yên. Mở lại ứng dụng trên đồng hồ sau khi chỉnh.")
                            TextButton(onClick = { open("https://github.com/xuantruongg03/WristBridge/tree/main/cheetah") }) {
                                Text("Xem hướng dẫn Zepp OS")
                            }
                        } else if (model.mode == WatchMode.S5) {
                            Text("Xiaomi Watch S5 · 46 mm Global", fontWeight = FontWeight.Bold, color = colors.primary)
                            Text("Trong Bản đồ → Đồng hồ, chọn Thu phóng mặc định để xem trước và lưu cho các chuyến sau.")
                            Text("Đã có WristKit ${BundledKit.VERSION}?", fontWeight = FontWeight.Bold)
                            Text("Giữ kết nối Mi Fitness. Ở tab Đồng hồ, chạm Mở bản đồ S5 qua Mi Fitness. Chọn S5 và cấp quyền lần đầu.")
                            Text("Cài lần đầu hoặc cập nhật", fontWeight = FontWeight.Bold)
                            Text("1. Ghép S5 trong Mi Fitness. Bật Bluetooth, cấp quyền Thiết bị ở gần cho WristBridge và chọn đúng S5 ở tab Đồng hồ.")
                            Text("2. Nếu chưa lưu khóa, chọn Nhập AuthKey và xem hướng dẫn tại đó. Chỉ dùng khóa của đồng hồ bạn sở hữu. Giữ kín khóa và nhật ký.")
                            Text("3. Chọn Cài / cập nhật WristKit → Kiểm tra và cài. RPK đã có sẵn trong APK. Nếu Bluetooth bận, tạm ngắt kết nối trực tiếp của ứng dụng khác và giữ ghép đôi.")
                            Text("4. Chờ xác nhận, kết thúc Bluetooth trực tiếp rồi mở lại Mi Fitness. Khi S5 đã đồng bộ, mở bản đồ như hướng dẫn trên.")
                            Text("Thử bản đồ", fontWeight = FontWeight.Bold)
                            Text("Trong Bản đồ → Đồng hồ → Đổi → Xiaomi Watch S5, chọn 3 s hoặc 5 s. Quay lại bản đồ và chọn Thử tuyến TP.HCM khi chưa nhập điểm đi và đến.")
                        } else {
                            if (model.mode == WatchMode.XMS) {
                                Text("Thử bản đồ qua Mi Fitness", fontWeight = FontWeight.Bold)
                                Text("Giữ Mi Fitness kết nối. Trong Bản đồ → Đồng hồ → Đổi, chọn ${model.name}. Nếu máy đã có WristKit tương thích, chọn Kiểm tra XMS và mở bản đồ, sau đó xác nhận đúng đồng hồ và cấp quyền. Chưa xác nhận cài đặt trên mẫu này. Không dùng bộ cài Bluetooth của S5.")
                            }
                            Text("Nhận thông báo chỉ đường", fontWeight = FontWeight.Bold)
                            Text("Ghép đồng hồ trong $companion. Cấp quyền thông báo cho WristBridge và bật chuyển thông báo WristBridge trong ứng dụng ghép đôi. Tại Bản đồ → Đồng hồ, chọn Thử thông báo đồng hồ. Nếu không nhận được, kiểm tra chế độ Không làm phiền.")
                            Text("Nếu mẫu hỗ trợ nhập tuyến, chọn một tuyến rồi dùng Chia sẻ tuyến GPX hoặc Lưu GPX và nhập tệp trong ứng dụng của hãng. Điều này tùy thuộc vào đồng hồ và ứng dụng.")
                        }
                        CompanionButton(model)
                        if (model.brand != "Khác") TextButton(onClick = { open("https://play.google.com/store/apps/details?id=$appId") }) {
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
internal fun WatchSetupButton(initial: WatchModel = WatchModels.s5, tint: Color = MaterialTheme.colorScheme.primary) {
    var visible by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { visible = true }, colors = ButtonDefaults.textButtonColors(contentColor = tint)) {
        Icon(Icons.Default.Info, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("Hướng dẫn cài đặt")
    }
    if (visible) WatchSetup(initial) { visible = false }
}
