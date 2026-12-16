package io.github.xuantruongg03.wristbridge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SessionOptions(state: ProbeState, configure: (ProbeOptions) -> Unit) {
    val options = state.options
    val colors = MaterialTheme.colorScheme
    val available = !state.locked
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Thời gian theo dõi", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
            Row(Modifier.fillMaxWidth().selectableGroup().clip(RoundedCornerShape(14.dp))
                .background(colors.background).padding(4.dp)) {
                for (duration in listOf(30, 60)) {
                    val selected = options.seconds == duration
                    Box(Modifier.weight(1f).heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) colors.primary else colors.background)
                        .selectable(selected, available, Role.RadioButton) {
                            configure(options.copy(seconds = duration))
                        }, contentAlignment = Alignment.Center) {
                        Text("$duration giây", fontWeight = FontWeight.SemiBold,
                            color = if (selected) colors.onPrimary else colors.onSurfaceVariant)
                    }
                }
            }
            Text("RFCOMM tương thích · Chỉ Hello", color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
            Text("Bắt đầu tính giờ khi đồng hồ trả lời SPP Hello.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
internal fun SessionProgress(state: ProbeState) {
    if (state.session != null) {
        ConnectionProgress(state)
        return
    }
    val target = state.options.seconds
    val holding = state.phase == Phase.HOLDING
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (holding) "Theo dõi kết nối" else "Thiết lập kết nối",
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                if (holding) {
                    Text("${state.heldSeconds} / $target s", color = colors.primary, fontWeight = FontWeight.Bold)
                }
            }
            if (holding) {
                LinearProgressIndicator(progress = { state.heldSeconds.toFloat() / target },
                    modifier = Modifier.fillMaxWidth(), trackColor = colors.primaryContainer)
            } else LinearProgressIndicator(Modifier.fillMaxWidth(), trackColor = colors.primaryContainer)
            Text(if (state.checkL1) "Kiểm tra SPP và L1 trên cùng kết nối. Dừng trước khi xác thực."
                else if (holding) "Đã nhận phản hồi SPP. WristBridge giữ nguyên kênh và không gửi thêm dữ liệu."
                else "Đang mở kênh và kiểm tra phiên bản SPP. Chưa bắt đầu tính giờ.",
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}
