package io.github.xuantruongg03.wristbridge

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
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
internal fun PageHeader(title: String, back: (() -> Unit)?, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
        if (back != null) IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại") }
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        trailing()
    }
}

@Composable
internal fun WristKitScreen(
    state: ProbeState, client: WristKitClient, status: WristKitStatus,
    pickFile: () -> Unit, back: () -> Unit, manageKit: () -> Unit
) {
    val context = LocalContext.current
    BackHandler(onBack = back)
    Column(Modifier.safeDrawingPadding().padding(horizontal = 18.dp)) {
        PageHeader("WristKit", back)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Surface(shape = RoundedCornerShape(22.dp), color = Ink) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("WristKit  ·  Watch S5", color = Mint, fontWeight = FontWeight.Bold)
                    Text("Gói đồng hồ đã có trong WristBridge. Cài trực tiếp, sau đó kết nối lại Mi Fitness để dùng XMS.", color = androidx.compose.ui.graphics.Color.White)
                    Button(onClick = manageKit) { Text("Quản lý WristKit đi kèm") }
                    WatchSetupButton(tint = Mint)
                    val canPick = state.selected != null && !state.importing && !state.keyBusy && !state.checkingZip &&
                        (!state.busy || state.ready)
                    TextButton(onClick = {
                        val url = "https://raw.githubusercontent.com/xuantruongg03/WristBridge/34ffa3fba777e933054cf1115fdbf35cd347a36d/app/src/main/assets/watch/WristKit.rpk"
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                            .onFailure { Toast.makeText(context, "Không mở được liên kết. Chọn Quản lý WristKit đi kèm để dùng bản có sẵn.", Toast.LENGTH_LONG).show() }
                    }) { Text("Tải riêng WristKit ${BundledKit.VERSION} từ GitHub", color = Mint) }
                    if (canPick) {
                        Button(onClick = { back(); pickFile() }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                            Text("Chọn tệp RPK đã tải")
                        }
                    } else {
                        Text(if (state.selected == null) "Trở về và chọn đồng hồ đã ghép đôi trước."
                            else "Chờ thao tác đang chạy kết thúc.", color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
            if (state.devices?.miFitness == MiFitnessAccess.DENIED && !state.busy) {
                FitnessBluetoothCard(MiFitnessAccess.DENIED, state.locked, client::stop)
            }
            Surface(shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cầu nối qua Mi Fitness", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Sau khi cài, ngắt RFCOMM rồi mở lại Mi Fitness. Bật XMS để WristKit yêu cầu pin, nhiệt độ, dung lượng trống, loại mạng và chế độ tiết kiệm pin.", style = MaterialTheme.typography.bodyMedium)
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
                    Text("Giữ màn này mở để trả lời Pin ĐT. Kết nối RFCOMM sẽ tắt trả lời Pin ĐT.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
