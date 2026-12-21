package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext

@Composable
internal fun FaceGallery(
    state: ProbeState, watch: () -> Unit,
    confirm: (BundledFace, RpkPackage, String, Boolean) -> Boolean
) {
    val colors = MaterialTheme.colorScheme
    val device = state.selected
    var aod by rememberSaveable { mutableStateOf(false) }
    var pending by remember(device) { mutableStateOf<BundledFace?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { pending = null }
    val problem = BundledFace.entries.map { state.galleryAction(it) }
        .firstOrNull { !it.canConfirm && it != RpkAction.INSTALLED }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Mặt đồng hồ", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { aod = !aod }) { Text(if (aod) "Xem mặt chính" else "Xem AOD") }
        }
        Text(if (aod) "Màn hình luôn bật · Kim trắng" else "Có sẵn trên máy · Xiaomi Watch S5 46 mm",
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        if (problem != null) {
            Surface(shape = RoundedCornerShape(16.dp), color = colors.primaryContainer) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(problem.hint.replace("RPK", "mặt đồng hồ"), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = watch, contentPadding = PaddingValues(0.dp)) { Text("Mở tab Đồng hồ") }
                }
            }
        }
        for (face in BundledFace.entries) {
            val action = state.galleryAction(face)
            Surface(shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Image(painterResource(if (aod) R.drawable.mochi_aod else face.preview),
                            contentDescription = if (aod) "AOD đồng hồ kim" else "Mặt chính · ${face.title}",
                            modifier = Modifier.fillMaxWidth(.43f).widthIn(max = 168.dp).aspectRatio(1f)
                                .border(2.dp, colors.outlineVariant, CircleShape).clip(CircleShape).background(Color.Black))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Mochi ${face.revision}", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                            Text(face.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(face.description, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                    Button(onClick = { pending = face }, enabled = pending == null && action.canConfirm,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(15.dp)) {
                        Text(if (action == RpkAction.INSTALLED) "Đã cài trên đồng hồ" else "Cài lên đồng hồ")
                    }
                }
            }
        }
        Text("Sau khi cài, nhấn giữ mặt chính trên S5 để chọn Mochi. Để xem kim trắng, bật AOD theo mặt chính.",
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
    }
    val face = pending
    if (face != null && device != null) {
        val action = state.galleryAction(face)
        if (action.canConfirm) key(face, device) {
            FaceConfirmation(face, device, action != RpkAction.READY, state.fitness?.match, { pending = null }, confirm)
        } else LaunchedEffect(action) { pending = null }
    }
}

@Composable
private fun FaceConfirmation(
    face: BundledFace, device: PairedDevice, connectFirst: Boolean, match: FitnessMatch?,
    dismiss: () -> Unit, confirm: (BundledFace, RpkPackage, String, Boolean) -> Boolean
) {
    val app = LocalContext.current.applicationContext
    var staged by remember { mutableStateOf<RpkPackage?>(null) }
    var adopted by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // Keep this private snapshot only while the dialog is visible or the service owns it.
    LaunchedEffect(Unit) {
        var file: RpkPackage? = null
        try {
            withContext(Dispatchers.IO) {
                val dir = File(app.cacheDir, "rpk").apply { mkdirs() }
                file = app.assets.open(face.path).use { face.stage(it, dir) }
            }
            staged = file
            awaitCancellation()
        } catch (_: IOException) {
            error = "Không đọc hoặc xác minh được mặt số. Kiểm tra dung lượng trống và bản cài WristBridge."
        } finally {
            if (!adopted) file?.close()
        }
    }
    val file = staged
    val problem = error
    when {
        problem != null -> AlertDialog(onDismissRequest = dismiss, title = { Text("Chưa gửi mặt số") },
            text = { Text(problem) }, confirmButton = { TextButton(onClick = dismiss) { Text("Đóng") } })
        file == null -> AlertDialog(onDismissRequest = dismiss, title = { Text("Đang kiểm tra Mochi ${face.revision}") },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = dismiss) { Text("Hủy") } })
        else -> ConfirmInstall(file, device, false, connectFirst, match, dismiss) {
            if (!adopted) {
                adopted = confirm(face, file, device.id, connectFirst)
                if (adopted) dismiss() else error = "Trạng thái kết nối đã thay đổi. Kiểm tra lại đồng hồ rồi chọn mặt số."
            }
        }
    }
}
