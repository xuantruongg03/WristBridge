package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private fun FileDetails(file: RpkPackage) {
    val size = if (file.size >= 1048576) String.format(Locale.ROOT, "%.2f MiB", file.size / 1048576.0)
        else "${(file.size + 1023) / 1024} KiB"
    Text(file.name, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(file.packageName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    Text("v${file.versionName} (${file.versionCode})  ·  $size",
        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun RpkCard(state: ProbeState, pick: () -> Unit) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Gói ứng dụng", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (!state.ready || state.rpk != null && !state.installed) {
                FilledTonalButton(onClick = pick, enabled = !state.importing && !state.keyBusy && !state.checkingZip) {
                    Text(if (state.rpk == null) "Chọn RPK" else "Đổi tệp")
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
            else -> Text("Chọn tệp .rpk từ điện thoại để xem thông tin trước khi cài.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun ConfirmInstall(file: RpkPackage, device: PairedDevice, update: Boolean,
                            dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(if (update) "Cập nhật ứng dụng?" else "Cài lên đồng hồ?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FileDetails(file)
                HorizontalDivider()
                Text("Thiết bị · ${device.name} (…${device.id.takeLast(5)})")
                Text("SHA-256 · ${file.sha256}", style = MaterialTheme.typography.bodySmall)
                Text("Chỉ cài tệp từ nguồn bạn tin cậy. Đồng hồ sẽ kiểm tra gói. Kênh truyền tệp Xiaomi không mã hóa nội dung RPK ở tầng ứng dụng.")
            }
        },
        confirmButton = { Button(onClick = confirm) { Text(if (update) "Cập nhật" else "Cài đặt") } },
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
        Text(stage.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        when {
            stage == SessionStage.READY -> Text("Đã xác thực · ${state.apps.size} ứng dụng")
            stage == SessionStage.TRANSFER && state.total > 0 -> {
                val fraction = state.sent.toFloat() / state.total
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth())
                Text("${state.sent * 100 / state.total}%  ·  ${state.sent} / ${state.total} phần đã xác nhận")
            }
            else -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (stage == SessionStage.RESULT) Text("Đã truyền xong. Chờ đồng hồ xác nhận cài đặt.")
            }
        }
    }
}
