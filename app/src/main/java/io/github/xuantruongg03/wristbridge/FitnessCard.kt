package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun FitnessCard(state: ProbeState, pick: () -> Unit, dismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val info = state.fitness
    val available = !state.locked && state.keyStatus != KeyStatus.CHECKING
    Surface(shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Nhật ký Mi Fitness", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (!state.checkingZip) {
                    FilledTonalButton(onClick = pick, enabled = available,
                        contentPadding = PaddingValues(horizontal = 16.dp)) {
                        Text(if (info == null) "Chọn ZIP" else "Đổi ZIP")
                    }
                }
            }
            when {
                state.checkingZip -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Đang đối chiếu thiết bị trên điện thoại…", style = MaterialTheme.typography.bodyMedium)
                }
                info == null -> Text(
                    "ZIP chỉ đối chiếu mẫu máy và firmware. Xem cách nhập khóa trong mục AuthKey.",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
                )
                else -> {
                    if (info.matches) {
                        Text("Watch S5 Global · p62g", fontWeight = FontWeight.SemiBold, color = colors.primary)
                        Text("Firmware ${info.firmware ?: "chưa rõ"} · Mi Fitness ${info.appVersion ?: "chưa rõ"}",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text(when (info.match) {
                        FitnessMatch.EXACT -> "Địa chỉ Bluetooth trùng khớp."
                        FitnessMatch.PARTIAL -> "Chỉ khớp phần cuối địa chỉ Bluetooth. Hãy xác nhận đúng đồng hồ trước khi kết nối."
                        FitnessMatch.DIFFERENT -> "Địa chỉ trong ZIP khác đồng hồ đang chọn. Kiểm tra lại thiết bị và tệp."
                        FitnessMatch.AMBIGUOUS -> "Chưa thể xác định đúng S5 từ phần địa chỉ còn hiển thị."
                        FitnessMatch.UNKNOWN -> "Không thấy bản ghi Watch S5 Global có địa chỉ phù hợp trong định dạng log được hỗ trợ."
                        FitnessMatch.INVALID -> "ZIP không hợp lệ, bị hỏng hoặc được mã hóa. Hãy chọn tệp gốc do Mi Fitness xuất."
                        FitnessMatch.LIMIT -> "ZIP vượt giới hạn đọc. Hãy chọn một lần xuất gần đây, tối đa 32 MiB."
                        FitnessMatch.UNREADABLE -> "Không đọc được ZIP. Hãy chọn lại từ bộ nhớ điện thoại."
                    }, style = MaterialTheme.typography.bodyMedium,
                        color = if (info.matches) colors.onSurface else colors.error)
                    if (info.matches) {
                        Text(if (state.checkL1) "Có thể thử SPP và L1. Cài RPK cần AuthKey."
                            else "Kết nối sẽ dùng khóa đã lưu trong WristBridge.",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    TextButton(onClick = dismiss, enabled = available,
                        contentPadding = PaddingValues(horizontal = 0.dp)) { Text("Bỏ kết quả ZIP") }
                }
            }
        }
    }
}
