package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.Image
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.launch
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
    var detail by rememberSaveable { mutableStateOf<BundledFace?>(null) }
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
        Text("Chạm mặt số để xem ảnh và thao tác", style = MaterialTheme.typography.labelLarge, color = colors.primary)
        for (face in BundledFace.entries) {
            val action = state.galleryAction(face)
            Surface(onClick = { detail = face }, shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Image(painterResource(if (aod) face.ambient else face.preview),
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
    detail?.let { FaceAlbum(it, aod) { detail = null } }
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

private val BundledFace.ambient get() =
    if (this == BundledFace.DAILY) R.drawable.mochi_aod_daily else R.drawable.mochi_aod

internal data class FaceShot(val image: Int, val title: String, val hint: String)

internal fun BundledFace.album(): List<FaceShot> {
    if (this == BundledFace.PANDA) return listOf(
        FaceShot(preview, "Gấu trúc", "Khi màn hình sáng, Mochi chớp mắt, thở và nhìn quanh."),
        FaceShot(R.drawable.panda0, "Vẫy tay", "Chạm má trái để chào Mochi."),
        FaceShot(R.drawable.panda1, "Vuốt ve", "Chạm giữa mặt gấu để vuốt ve."),
        FaceShot(R.drawable.panda2, "Bật nhảy", "Chạm dưới cằm để gấu nhảy lên."),
        FaceShot(R.drawable.panda3, "Ăn tre", "Chạm hai lần liên tiếp để cho gấu ăn."),
        FaceShot(R.drawable.panda4, "Chơi bóng", "Chạm ba lần liên tiếp để chơi bóng cùng gấu."),
        FaceShot(R.drawable.panda5, "Rừng trúc", "Chạm má phải để gấu chạy theo đom đóm rồi quay lại."),
        FaceShot(ambient, "AOD · Gấu trúc", "Bật màn hình luôn sáng theo mặt chính để dùng đồng hồ kim trắng.")
    )
    val animals = listOf(
        R.drawable.daily0 to "Tý · Chuột", R.drawable.daily1 to "Sửu · Trâu",
        R.drawable.daily2 to "Dần · Hổ", R.drawable.daily3 to "Mão · Mèo",
        R.drawable.daily4 to "Thìn · Rồng", R.drawable.daily5 to "Tỵ · Rắn",
        R.drawable.daily6 to "Ngọ · Ngựa", R.drawable.daily7 to "Mùi · Dê",
        R.drawable.daily8 to "Thân · Khỉ", R.drawable.daily9 to "Dậu · Gà",
        R.drawable.daily10 to "Tuất · Chó", R.drawable.daily11 to "Hợi · Lợn"
    )
    return animals.map { (image, animal) ->
        FaceShot(image, animal, "Đổi theo địa chi từng ngày. Chạm trán để xoa đầu, má trái để chào, má phải để cười, dưới cằm để nhảy. Chạm lịch để xem can chi năm.")
    } + FaceShot(ambient, "AOD · 12 con giáp",
        "Kim trắng dịu, sáng hơn 12 vạch giờ. Thứ và ngày/tháng ở trên, pin ở dưới. Trên S5, bật AOD theo mặt chính.")
}

@Composable
private fun FaceAlbum(face: BundledFace, ambient: Boolean, dismiss: () -> Unit) {
    val pages = remember(face) { face.album() }
    val pager = rememberPagerState(if (ambient) pages.lastIndex else 0) { pages.size }
    val scope = rememberCoroutineScope()
    val current = pager.currentPage
    AlertDialog(onDismissRequest = dismiss,
        title = { Text("Mochi ${face.revision} · ${face.title}", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().aspectRatio(1f)) { index ->
                    Image(painterResource(pages[index].image), pages[index].title,
                        Modifier.fillMaxSize().clip(CircleShape).background(Color.Black))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { scope.launch { pager.animateScrollToPage(current - 1) } }, enabled = current > 0) { Text("Trước") }
                    Text("${current + 1} / ${pages.size}", style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = { scope.launch { pager.animateScrollToPage(current + 1) } }, enabled = current < pages.lastIndex) { Text("Tiếp") }
                }
                Text(pages[current].title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(pages[current].hint)
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Đóng") } })
}
