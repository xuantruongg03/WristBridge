package io.github.xuantruongg03.wristbridge

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import java.util.Locale

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
internal fun FitnessBluetoothCard(access: MiFitnessAccess, locked: Boolean, stopXms: () -> Unit) {
    val context = LocalContext.current
    Panel {
        Text("Mi Fitness · Bluetooth", fontWeight = FontWeight.Bold)
        Text(access.label, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
        val hint = when (access) {
            MiFitnessAccess.ALLOWED -> "Nếu khó kết nối, tạm chọn Quyền → Thiết bị ở gần → Không cho phép trong Mi Fitness. Quay lại đây để gửi tệp. Cấp lại quyền sau khi ngắt kết nối."
            MiFitnessAccess.DENIED -> "Có thể thử kết nối S5. Sau khi gửi, ngắt kết nối rồi cho phép lại Thiết bị ở gần và mở Mi Fitness để đồng bộ."
            MiFitnessAccess.STOPPED -> "Thử kết nối trước khi mở lại Mi Fitness. Nếu kênh vẫn bận, tạm tắt quyền Thiết bị ở gần của Mi Fitness trên Android 12 trở lên."
            MiFitnessAccess.DISABLED -> "Mở cài đặt để bật lại Mi Fitness khi bạn muốn đồng bộ."
            MiFitnessAccess.LEGACY -> "Nếu kênh bận, thử buộc dừng Mi Fitness trước khi kết nối. Mở lại để đồng bộ sau khi gửi."
        }
        Text(hint, style = MaterialTheme.typography.bodyMedium)
        Text("Giữ nguyên dữ liệu và ghép đôi.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = {
            stopXms()
            try {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$MI_FITNESS".toUri()))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, "Vào Cài đặt → Ứng dụng → Mi Fitness.", Toast.LENGTH_LONG).show()
            } catch (_: SecurityException) {
                Toast.makeText(context, "Android không cho mở trang cài đặt.", Toast.LENGTH_LONG).show()
            }
        }, enabled = !locked) { Text("Cài đặt Mi Fitness") }
    }
}

@Composable
private fun FileDetails(file: RpkPackage) {
    val size = if (file.size >= 1048576) String.format(Locale.ROOT, "%.2f MiB", file.size / 1048576.0)
        else "${(file.size + 1023) / 1024} KiB"
    Text(file.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (file.isFace) {
        Text("Đã xác minh · ${file.size} byte · SHA-256 ${file.sha256.take(12)}…",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(file.packageName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    Text(if (file.isFace) "Mochi ${file.versionName}  ·  $size" else "v${file.versionName} (${file.versionCode})  ·  $size",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun RpkCard(state: ProbeState, pick: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(when (state.rpk?.isFace) {
                true -> "Mặt hệ thống"
                false -> "Gói ứng dụng"
                null -> "Ứng dụng và mặt số"
            }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (!state.ready || state.rpkAction != null) {
                FilledTonalButton(onClick = pick, enabled = !state.importing && !state.keyBusy && !state.checkingZip) {
                    Text(if (state.rpk == null) "Chọn tệp" else "Đổi tệp")
                }
            }
        }
        when {
            state.importing -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text("Đang kiểm tra tệp…")
            }
            state.fileError != null -> Text(state.fileError, color = MaterialTheme.colorScheme.error)
            state.rpk != null -> FileDetails(state.rpk)
            else -> Text("Chọn ứng dụng .rpk hoặc tệp Mochi-S5-2.1.face cho S5 46 mm.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!state.importing && state.rpk == null) {
            val context = LocalContext.current
            TextButton(onClick = {
                val uri = "https://github.com/xuantruongg03/WristKit/actions/runs/50718663720/artifacts/17403347678".toUri()
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, "Mở GitHub trong trình duyệt để tải Mochi 2.1.", Toast.LENGTH_LONG).show()
                } catch (_: SecurityException) {
                    Toast.makeText(context, "Android không cho mở liên kết GitHub.", Toast.LENGTH_LONG).show()
                }
            }) { Text("Tải Mochi 2.1 từ GitHub") }
        }
    }
}

@Composable
internal fun SendRpkButton(action: RpkAction, face: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val enabled = action.canConfirm
    val icon = when (action) {
        RpkAction.READY, RpkAction.INSTALLED -> Icons.Default.CheckCircle
        RpkAction.NO_KEY, RpkAction.AUTH_FAILED, RpkAction.UNREADABLE -> Icons.Default.Lock
        else -> Icons.Default.Info
    }
    HorizontalDivider(color = colors.outlineVariant)
    Row(
        Modifier.padding(vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, null, Modifier.size(17.dp), tint = colors.primary)
        Text(if (face) action.hint.replace("RPK", "mặt đồng hồ") else action.hint, style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) colors.primary else colors.onSurfaceVariant)
    }
    Button(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = colors.outlineVariant,
            disabledContentColor = colors.onSurfaceVariant
        )
    ) {
        Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(if (face) "Cài mặt đồng hồ Mochi" else "Gửi và cài RPK", fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun ConfirmInstall(file: RpkPackage, device: PairedDevice, update: Boolean,
                            connectFirst: Boolean, match: FitnessMatch?,
                            dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(when {
            file.isFace -> "Cài mặt hệ thống Mochi?"
            connectFirst -> "Kết nối và cài RPK?"
            update -> "Cập nhật ứng dụng?"
            else -> "Cài lên đồng hồ?"
        }) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FileDetails(file)
                HorizontalDivider()
                Text("Thiết bị · ${device.name} (…${device.id.takeLast(5)})")
                if (file.isFace) {
                    Text("Bản thử cho Watch S5 46 mm Global, 480 × 480. Xác nhận đúng mẫu trước khi cài. Đồng hồ có thể chuyển sang Mochi sau khi nhận tệp.")
                    if (file.versionName == "2.1") {
                        Text("Mochi 2.1 có 12 con giáp, chuyển động tối đa 60 FPS khi chạm và giảm nhịp khi nghỉ. Tốc độ thực tế phụ thuộc S5. Tiến độ nuôi lưu riêng với bản 2.0.")
                    } else if (file.versionName == "2.0") {
                        Text("Mochi 2.0 đổi chân dung theo địa chi của từng ngày. Chạm vào lịch để xem can chi năm âm. Mười hai con giáp dùng chung tiến độ, tách riêng với bản gấu trúc.")
                    } else if (file.versionName == "1.10") {
                        Text("Mochi 1.10 giữ cận mặt gấu trên nền đen. Chạm má phải để xem gấu bật chạy và đổi hướng trong rừng trúc. Tiến độ nuôi gấu được lưu riêng cho bản này.")
                    } else if (file.versionName == "1.9") {
                        Text("Mochi 1.9 giữ cận mặt gấu trên nền đen. Chạm má phải để gấu nhìn theo đom đóm rồi chạy vào rừng trúc. Tiến độ nuôi gấu được lưu riêng cho bản này.")
                    } else if (file.versionName == "1.8") {
                        Text("Mochi 1.8 hiển thị cận mặt gấu trên nền đen. Chỉ khi chạm má phải để gấu chạy, rừng trúc mới phủ kín mặt đồng hồ. Tiến độ nuôi gấu được lưu riêng cho bản này.")
                    } else if (file.versionName == "1.7") {
                        Text("Mochi 1.7 có rừng trúc phủ kín mặt đồng hồ. Chạm má trái để gấu vẫy tay tại chỗ. Tiến độ nuôi gấu được lưu riêng cho bản này.")
                    } else if (file.versionName == "1.6") {
                        Text("Mochi 1.6 có cảnh rừng tre và biểu cảm theo trạng thái đồng hồ. Tiến độ nuôi gấu lưu riêng với bản cũ.")
                    } else if (file.versionName == "1.5") {
                        Text("Mochi 1.5 dùng thao tác chạm. Vuốt dành cho hệ thống. Tiến độ nuôi gấu tách riêng với bản cũ.")
                    } else if (file.versionName == "1.4") {
                        Text("Mochi 1.4 có dáng ngồi và nhảy mới. Bạn có thể giữ bản cũ nếu còn chỗ. Mỗi mặt có tiến độ nuôi gấu riêng.")
                    } else if (file.versionName == "1.3") {
                        Text("Mochi 1.3 có lịch âm, phần trăm pin và AOD dạng kim. Tiến độ nuôi gấu tách riêng với bản cũ.")
                    } else if (file.versionName == "1.2") {
                        Text("Mochi tự thở, chớp mắt và nhìn quanh khi màn hình sáng. Bản 1.2 lưu tiến độ riêng với bản cũ.")
                    }
                    Text("Đã đối chiếu mã băm. WristBridge sẽ kiểm tra danh sách mặt và chỉ truyền nếu S5 đồng ý. Không xóa mặt cũ.")
                } else if (connectFirst) {
                    if (match == FitnessMatch.PARTIAL || !device.suggested) {
                        Text("Hãy kiểm tra đúng đồng hồ. Tên hoặc địa chỉ chỉ khớp một phần.",
                            color = MaterialTheme.colorScheme.error)
                    }
                    Text("Sau khi xác thực và đọc danh sách, WristBridge sẽ gửi ngay để cài hoặc cập nhật ứng dụng cùng tên gói.")
                }
                Text("SHA-256 · ${file.sha256}", style = MaterialTheme.typography.bodySmall)
                Text("Nếu mất kết nối trước phần cuối, ứng dụng có thể tự kết nối lại tối đa 2 lần để gửi tiếp. Bạn có thể dừng bất cứ lúc nào.",
                    style = MaterialTheme.typography.bodySmall)
                Text("Chỉ cài tệp từ nguồn bạn tin cậy. Kênh truyền tệp Xiaomi không mã hóa nội dung tệp ở tầng ứng dụng.")
            }
        },
        confirmButton = { Button(onClick = confirm) { Text(when {
            connectFirst -> "Kết nối và gửi"
            update -> "Cập nhật"
            else -> "Cài đặt"
        }) } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Hủy") } }
    )
}

@Composable
internal fun WatchAppsCard(state: ProbeState, reload: () -> Unit) {
    var show by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Ứng dụng trên đồng hồ", fontWeight = FontWeight.Bold)
                Text("${state.apps.size} ứng dụng" + if (state.ready) "" else " · Lần đọc cuối",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.ready) IconButton(onClick = reload, enabled = !state.importing) {
                Icon(Icons.Default.Refresh, contentDescription = "Đọc lại ứng dụng")
            }
            TextButton(onClick = { show = true }, enabled = state.apps.isNotEmpty()) { Text("Xem") }
        }
    }
    if (show) {
        AlertDialog(onDismissRequest = { show = false }, title = { Text("Ứng dụng (${state.apps.size})") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.apps) { app ->
                        Column {
                            Text(app.label, fontWeight = FontWeight.Bold)
                            Text(app.packageName, style = MaterialTheme.typography.bodySmall)
                            if (app.versionCode != 0L) Text("Mã phiên bản · ${app.versionCode}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { show = false }) { Text("Đóng") } })
    }
}

@Composable
internal fun ConnectionProgress(state: ProbeState) {
    val stage = state.session ?: return
    Panel {
        val checking = state.verificationRound > 0
        val title = if (checking) "Đối chiếu ứng dụng · Lần ${state.verificationRound}/3" else stage.title
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (checking && stage != SessionStage.RESULT) Text(stage.title)
        if (stage == SessionStage.CONNECTING && state.connectionAttempt > 0) {
            Text(if (state.retrySeconds > 0) "Sẽ thử lần ${state.connectionAttempt}/${state.attemptLimit} sau ${state.retrySeconds} giây"
                else "Lần ${state.connectionAttempt}/${state.attemptLimit} · Bạn có thể dừng bất cứ lúc nào.")
        }
        when {
            stage == SessionStage.READY -> Text("Đã xác thực · ${state.apps.size} ứng dụng")
            stage == SessionStage.TRANSFER && state.transfer != null -> {
                val p = state.transfer
                val fraction = p.acknowledged.toFloat() / p.total
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                Text("Đã ghi qua Bluetooth · ${p.written}/${p.total} phần")
                Text("Đồng hồ đã xác nhận · ${p.acknowledged}/${p.total} phần")
                if (p.offset > 0) Text("Gửi tiếp từ byte ${p.offset}")
            }
            else -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (checking) Text("Thiếu phản hồi cuối. WristBridge chỉ đọc danh sách để kiểm tra gói và phiên bản.")
                else if (stage == SessionStage.RESULT) Text("Đã truyền xong. Chờ đồng hồ xác nhận cài đặt.")
            }
        }
    }
}
