package io.github.xuantruongg03.wristbridge

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun PageHeader(title: String, back: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        trailing()
    }
}

@Composable
internal fun WristKitScreen(
    state: ProbeState, client: WristKitClient, status: WristKitStatus,
    choose: () -> Boolean, back: () -> Unit
) {
    BackHandler(onBack = back)
    Column(Modifier.safeDrawingPadding().padding(horizontal = 18.dp)) {
        PageHeader("WristKit", back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(22.dp), color = Ink) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("WristKit 0.7.0  ·  Watch S5", color = Mint, fontWeight = FontWeight.Bold)
                    Text("Học N5, lịch âm, máy tính, pin điện thoại và tỷ giá. Bản ghép có thể xuất hiện bên cạnh WristKit cũ, với dữ liệu riêng.", color = androidx.compose.ui.graphics.Color.White)
                    val canPick = state.selected != null && !state.importing && !state.keyBusy && !state.checkingZip &&
                        (!state.busy || state.ready)
                    Text(when {
                        state.selected == null -> "Trở về và chọn đồng hồ đã ghép đôi trước."
                        !canPick -> "Chờ thao tác đang chạy kết thúc."
                        else -> "Chọn gói đi kèm APK rồi bấm Gửi và cài RPK ở màn hình chính. Gói này sẽ thay tệp đang chọn."
                    }, color = androidx.compose.ui.graphics.Color.White)
                    if (canPick) Button({ if (choose()) back() }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                        Text("Chọn WristKit 0.7.0")
                    }
                }
            }
            Surface(shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cầu nối qua Mi Fitness", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Sau khi cài, ngắt RFCOMM rồi mở lại Mi Fitness. Bật XMS để WristKit yêu cầu pin, nhiệt độ, dung lượng trống, loại mạng và chế độ tiết kiệm pin. Khi cần tỷ giá, app chỉ tải bảng VND từ Frankfurter.", style = MaterialTheme.typography.bodyMedium)
                    Text(if (state.busy) "Quay lại và ngắt kết nối RFCOMM trước." else status.note,
                        color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                    if (status.waiting) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (status.waiting || status.running || status.devices.isNotEmpty()) {
                        status.devices.forEachIndexed { index, name ->
                            Button({ client.connect(index) }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text(name) }
                        }
                        OutlinedButton(client::stop) { Text(if (status.running) "Tắt XMS" else "Hủy") }
                    } else {
                        Button(client::discover, enabled = !state.busy) { Text("Tìm đồng hồ qua XMS") }
                    }
                    Text("Giữ WristBridge mở khi dùng XMS. Kết nối RFCOMM sẽ tắt XMS. Học N5 không cần bật cầu nối.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
