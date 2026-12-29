package io.github.xuantruongg03.wristbridge.nova

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.xuantruongg03.wristbridge.R
import io.github.xuantruongg03.wristbridge.WatchModel

// A single simulated junction, rendered separately at each native watch scale.
// The arrow, instructions and labels stay at their real size. No GPS, network,
// watch connection or live map renderer is needed to try a different scale.
private val xiaomiFrames = intArrayOf(
    R.drawable.zoom_dial_1, R.drawable.zoom_dial_2, R.drawable.zoom_dial_3,
    R.drawable.zoom_dial_4, R.drawable.zoom_dial_5
)
private val zeppFrames = intArrayOf(
    R.drawable.zoom_zepp_1, R.drawable.zoom_zepp_2, R.drawable.zoom_zepp_3,
    R.drawable.zoom_zepp_4, R.drawable.zoom_zepp_5
)
private val factors = listOf("0,5×", "0,7×", "1×", "1,4×", "2×")
private fun label(level: Int) = if (level == 0) "Tự động" else factors[level + 2]

@Composable
internal fun WatchZoom(watch: WatchModel, saved: Int, onSave: (Int) -> Unit) {
    if (!watch.xms && !watch.zepp) return
    val frames = if (watch.zepp) zeppFrames else xiaomiFrames
    val colors = MaterialTheme.colorScheme
    var editing by rememberSaveable(watch.name) { mutableStateOf(false) }
    Surface(onClick = { editing = true }, shape = RoundedCornerShape(18.dp),
        color = colors.surfaceVariant.copy(alpha = .55f),
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(frames[saved + 2]), null, Modifier.size(54.dp).clip(CircleShape))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Thu phóng mặc định", fontWeight = FontWeight.SemiBold)
                Text(label(saved) + "  ·  Xem trước", color = colors.primary, fontSize = 14.sp)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.onSurfaceVariant)
        }
    }
    if (!editing) return
    var draft by rememberSaveable(watch.name, saved) { mutableIntStateOf(saved) }
    val dismiss = { editing = false }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = RoundedCornerShape(26.dp), color = colors.surface,
            modifier = Modifier.widthIn(max = 428.dp).fillMaxWidth().padding(12.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Thu phóng mặc định", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                Text(watch.name, style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Image(painterResource(frames[draft + 2]),
                    "Mô phỏng rẽ trái sau 30 m, mức " + label(draft),
                    Modifier.padding(vertical = 12.dp).widthIn(max = 252.dp)
                        .fillMaxWidth().aspectRatio(1f).clip(CircleShape))
                Text("Ảnh mẫu · Pasteur · " + if (watch.zepp) "EOX · © OSM" else "© OSM · OpenFreeMap",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(top = 14.dp).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    factors.forEachIndexed { i, name ->
                        val level = i - 2
                        val checked = level == draft
                        Surface(selected = checked, onClick = { draft = level },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                                role = Role.RadioButton
                                if (level == 0) contentDescription = "Tự động, 1×"
                            }, shape = RoundedCornerShape(14.dp),
                            color = if (checked) colors.primary else colors.surfaceVariant,
                            contentColor = if (checked) colors.onPrimary else colors.onSurfaceVariant) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Rộng", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(if (draft == 0) "Tự động · 1×" else label(draft),
                        fontWeight = FontWeight.Bold, color = colors.primary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        Text("Gần", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(if (watch.zepp)
                    "Dùng ZAB 1.1.5 và dán mã tuyến mới vào Zepp. Mở lại WristBridge trên đồng hồ để áp dụng. Mức 1× là tự động."
                    else "Đồng hồ vẫn tự phóng gần khi sắp rẽ. Mức thực tế tùy tốc độ và độ trễ gửi ảnh. Chọn 1× để về tự động.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(dismiss, Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Hủy") }
                    Button({ onSave(draft); dismiss() }, Modifier.weight(1.35f).heightIn(min = 48.dp)) {
                        Text("Lưu mặc định")
                    }
                }
            }
        }
    }
}
