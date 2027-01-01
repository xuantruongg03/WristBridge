package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
private fun Setting(label: String, value: Boolean, enabled: Boolean = true, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=50.dp).toggleable(value,enabled,Role.Switch,set),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f))
        Switch(checked=value,onCheckedChange=null,enabled=enabled)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InboxSettings(client: WristKitClient, xms: WristKitStatus, busy: Boolean,
                           listening: Boolean, grant: Boolean, refresh: Int, model: WatchModel) {
    val context=LocalContext.current
    val host=context.applicationContext as BridgeApp
    val companion = model.companion
    val pairing = if (model.appId.isBlank()) "ứng dụng ghép đôi" else companion
    val relay=host.inbox
    val status by relay.state.collectAsStateWithLifecycle()
    val cfg=status.policy
    val manager=host.getSystemService(NotificationManager::class.java)
    val colors=MaterialTheme.colorScheme
    val width=Modifier.fillMaxWidth()
    var post by remember(refresh) { mutableStateOf(manager.areNotificationsEnabled()) }
    var missing by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        post=manager.areNotificationsEnabled()
    }
    fun settings(intent: Intent) { missing=runCatching { context.startActivity(intent) }.isFailure }
    fun update(next: InboxPolicy) {
        if (xms.inbox) {
            if (!next.enabled || !next.hasSource) client.inbox(false) else client.allowControls(false)
        }
        relay.configure(next)
    }
    LaunchedEffect(listening) { if (!listening && xms.inbox) client.inbox(false) }
    Column(width,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Card(width,colors=CardDefaults.cardColors(containerColor=colors.secondaryContainer)) {
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                Text("Zalo và Messenger",style=MaterialTheme.typography.titleLarge)
                Text("Trong $pairing, bật chuyển thông báo của WristBridge. Thiết bị nhận bản sao do $pairing quyết định. Chọn mẫu ở đây chỉ đổi hướng dẫn và các nút hỗ trợ.",style=MaterialTheme.typography.bodyMedium)
                Setting("Chuyển thông báo",cfg.enabled,cfg.enabled || (listening && cfg.hasSource)) {
                    update(cfg.copy(enabled=it))
                }
                if (cfg.enabled && listening) Text("Đã nhận trên điện thoại · ${status.count}",style=MaterialTheme.typography.labelLarge)
                if (status.note.isNotEmpty()) Text(status.note,style=MaterialTheme.typography.bodySmall)
            }
        }
        Text("1. Quyền trên điện thoại",style=MaterialTheme.typography.titleMedium)
        Text("Quyền đọc áp dụng cho mọi thông báo. Tính năng này chỉ chuyển nguồn đã chọn trong hồ sơ hiện tại. Bản sao có thể xuất hiện trong lịch sử Android, trên đồng hồ và các thiết bị nhận thông báo khác. Bộ lọc mã xác thực có thể bỏ sót.",style=MaterialTheme.typography.bodyMedium)
        OutlinedButton({ settings(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },width) {
            Text(if (listening) "Đã cấp quyền đọc · Quản lý" else if (grant) "Chờ dịch vụ đọc · Kiểm tra" else "Cho phép đọc thông báo")
        }
        if (!post) {
            if (Build.VERSION.SDK_INT>=33) Button({ launcher.launch(Manifest.permission.POST_NOTIFICATIONS) },width) {
                Text("Cho phép gửi thông báo")
            }
            Text("Chưa bật gửi thông báo. Hãy kiểm tra quyền của WristBridge.",color=colors.error)
        }
        TextButton({settings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,host.packageName))}) {
            Text("Mở cài đặt các kênh thông báo")
        }
        if (missing) Text("Mở mục Thông báo trong Cài đặt Android.",color=colors.error)
        HorizontalDivider()
        Text("2. Nguồn và nội dung",style=MaterialTheme.typography.titleMedium)
        Column {
            Setting("Zalo",cfg.zalo) { update(cfg.copy(zalo=it)) }
            Setting("Messenger",cfg.messenger) { update(cfg.copy(messenger=it)) }
            Setting("Cuộc gọi đến",cfg.calls) { update(cfg.copy(calls=it)) }
        }
        Text("Gồm cuộc gọi từ nguồn đã chọn và ứng dụng điện thoại mặc định, khi có thông báo cuộc gọi Android.",style=MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
            for (level in AlertLevel.entries) FilterChip(cfg.level==level,{update(cfg.copy(level=level))},{Text(level.label)})
        }
        Text("Tin chỉ giữ trong bộ nhớ tạm tối đa 5 phút. Đổi cài đặt sẽ xóa các bản sao tạm và tắt điều khiển trong phiên WristKit.",style=MaterialTheme.typography.bodySmall)
        if (!cfg.hasSource) Text("Chọn ít nhất một nguồn.",color=colors.error)
        if (!cfg.enabled) Button({update(cfg.copy(enabled=true))},width,enabled=listening && cfg.hasSource) { Text("Bật chuyển thông báo") }
        CompanionButton(model)
        OutlinedButton(relay::test,width,enabled=post || xms.inbox) { Text("Gửi thông báo thử") }
        HorizontalDivider()
        TraySettings(status, relay, post, listening, ::update)
        if (!model.xms && !xms.inbox) return@Column
        HorizontalDivider()
        Text("4. Hộp thư WristKit · Tùy chọn",style=MaterialTheme.typography.titleMedium)
        Text("Cần WristKit 1.2.0 trở lên trên đồng hồ và Mi Fitness hỗ trợ XMS. Chọn đúng thiết bị trước khi chia sẻ. Kênh XMS dùng chung với bản đồ. Kết nối ở đây sẽ ngắt kênh bản đồ.",style=MaterialTheme.typography.bodyMedium)
        if (busy) Text("Đóng kết nối Bluetooth trực tiếp trước.",color=colors.error)
        if (xms.running) {
            Text(xms.peerName,color=colors.primary)
            Setting("Chia sẻ Hộp thư trong phiên này",xms.inbox,enabled=cfg.enabled && listening) { client.inbox(it) }
            if (xms.inbox) {
                if (cfg.level==AlertLevel.APP) Text("Chọn mức có tiêu đề để biết người nhận trước khi trả lời.")
                Setting("Trả lời và điều khiển cuộc gọi",xms.actions,enabled=cfg.level!=AlertLevel.APP) {
                    if (it) confirm=true else client.allowControls(false)
                }
                Text("Chỉ hiện nút mà thông báo gốc hỗ trợ. Cuộc gọi được xử lý trên điện thoại.",style=MaterialTheme.typography.bodyMedium)
                Button(client::openInbox,width) { Text("Mở Hộp thư") }
            }
        }
        Text(xms.note,style=MaterialTheme.typography.bodySmall,color=colors.onSurfaceVariant)
        xms.devices.forEachIndexed { i,label -> Button({client.connect(i)},width,enabled=!busy) { Text(label) } }
        if (xms.running || xms.waiting || xms.devices.isNotEmpty()) {
            TextButton(client::stop) { Text(if (xms.running) "Ngắt XMS" else "Hủy tìm") }
        } else Button(client::discover,width,enabled=!busy && listening && cfg.enabled) { Text("Tìm đồng hồ qua Mi Fitness") }
        Text("Bản sao qua Mi Fitness vẫn hoạt động khi đóng Hộp thư. Tắt Chuyển thông báo ở đầu trang để dừng.",style=MaterialTheme.typography.bodySmall)
    }
    if (confirm && xms.inbox) AlertDialog(
        onDismissRequest={confirm=false},title={Text("Cho phép thao tác từ đồng hồ?")},
        text={Text("Người cầm ${xms.peerName} có thể xác nhận gửi câu trả lời có sẵn, nhận hoặc từ chối cuộc gọi, kể cả khi điện thoại khóa nếu ứng dụng cho phép. Chỉ bật cho đồng hồ của bạn.")},
        confirmButton={TextButton({confirm=false;client.allowControls(true)}) {Text("Bật cho phiên này")}},
        dismissButton={TextButton({confirm=false}){Text("Hủy")}})
}

@Composable
private fun TraySettings(status: RelayStatus, relay: InboxRelay, canPost: Boolean,
                         listening: Boolean, update: (InboxPolicy) -> Unit) {
    val cfg = status.policy
    val ready = cfg.enabled && listening && canPost
    var pending by remember(cfg) { mutableStateOf<TrayOp?>(null) }
    Text("3. Thao tác ngay trên thông báo", style = MaterialTheme.typography.titleMedium)
    Text("Không cần mở WristKit. Thử riêng từng chức năng trên đồng hồ trước khi bật. " +
        "Tùy ứng dụng ghép đôi và đồng hồ, bạn có thể chỉ thấy nội dung.",
        style = MaterialTheme.typography.bodyMedium)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Kiểm tra bằng dữ liệu mẫu", style = MaterialTheme.typography.titleSmall)
            Text("Không gửi tin hay gọi thật. Chỉ bấm trên đồng hồ rồi xem kết quả tại đây.",
                style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ relay.tryButtons(false) }, Modifier.weight(1f), enabled = canPost,
                    contentPadding = PaddingValues(8.dp)) { Text("Thử trả lời") }
                OutlinedButton({ relay.tryButtons(true) }, Modifier.weight(1f), enabled = canPost,
                    contentPadding = PaddingValues(8.dp)) { Text("Thử nút gọi") }
            }
            if (status.trayNote.isNotBlank()) {
                Text(status.trayNote, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary)
            }
        }
    }
    Column {
        Setting("Trả lời trên thông báo", cfg.trayReplies,
            cfg.trayReplies || (ready && (cfg.zalo || cfg.messenger))) {
            if (it) pending = TrayOp.REPLY else update(cfg.copy(trayReplies = false))
        }
        Setting("Nhận hoặc từ chối cuộc gọi", cfg.trayCalls,
            cfg.trayCalls || (ready && cfg.calls)) {
            if (it) pending = TrayOp.ANSWER else update(cfg.copy(trayCalls = false))
        }
    }
    if (!ready) {
        Text("Cấp quyền đọc, gửi và bật Chuyển thông báo để dùng với tin thật.",
            style = MaterialTheme.typography.bodySmall)
    }
    Text("Chỉ áp dụng cho thông báo mới có thao tác tương thích. Tin nhắn hỗ trợ tối đa 500 ký tự. " +
        "Điện thoại xử lý cuộc gọi. Nghe trên đồng hồ cần kết nối âm thanh cuộc gọi Bluetooth.",
        style = MaterialTheme.typography.bodySmall)
    val choice = pending
    if (choice != null && ready) {
        val reply = choice == TrayOp.REPLY
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(if (reply) "Bật trả lời trực tiếp?" else "Bật nút nhận và từ chối?") },
            text = {
                val effect = if (reply) "gửi tin nhắn" else "nhận hoặc từ chối cuộc gọi ngay khi chạm"
                val level = if (cfg.level == AlertLevel.APP)
                    "Để bạn nhận ra người liên hệ, mức hiển thị sẽ đổi sang Tên và tiêu đề. " else ""
                Text(level + "Điện thoại, các thiết bị ghép đôi và ứng dụng có quyền đọc thông báo có thể " +
                    effect + " qua các nút này, kể cả khi điện thoại khóa nếu ứng dụng gốc cho phép. " +
                    "Lựa chọn được lưu cho đến khi tắt. Chỉ bật khi bạn tin cậy các thiết bị và ứng dụng đó.")
            },
            confirmButton = {
                TextButton({
                    pending = null
                    update(cfg.copy(
                        level = if (cfg.level == AlertLevel.APP) AlertLevel.TITLE else cfg.level,
                        trayReplies = reply || cfg.trayReplies,
                        trayCalls = !reply || cfg.trayCalls))
                }) { Text("Đồng ý bật") }
            },
            dismissButton = { TextButton({ pending = null }) { Text("Hủy") } })
    }
}
