package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.*

private const val PIN = 10

@Composable
private fun SecretField(title: String, value: String, numeric: Boolean = false, change: (String) -> Unit) {
    OutlinedTextField(value, {
        if (numeric && it.length <= PIN && it.all { c -> c in '0'..'9' } || !numeric && it.length <= 128) change(it)
    }, Modifier.fillMaxWidth(), label = { Text(title) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.NumberPassword else KeyboardType.Password))
}

@Composable
internal fun PersonalScreen(client: WristKitClient, status: WristKitStatus, back: () -> Unit, link: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf<CollectionData?>(null) }
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf<Boolean?>(null) }
    var notice by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var epoch by remember { mutableIntStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    var document by remember { mutableStateOf<Pair<Int, Uri>?>(null) }
    val image = rememberLauncherForActivityResult(GetContent()) { if (it != null) document = 0 to it }
    val export = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { if (it != null) document = 1 to it }
    val restore = rememberLauncherForActivityResult(OpenDocument()) { if (it != null) document = 2 to it }
    fun lock() {
        epoch++
        pin = ""
        again = ""
        loaded = null
        client.share(false)
        notice = ""
    }
    LifecycleStartEffect(Unit) {
        val window = (context as? android.app.Activity)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onStopOrDispose { lock(); window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    LaunchedEffect(epoch, busy) {
        if (!busy) runCatching { withContext(Dispatchers.IO) { PersonalStore.exists(context) } }
            .onSuccess { saved = it }.onFailure { notice = "Không thể đọc kho. Dữ liệu hiện tại được giữ nguyên." }
    }
    LaunchedEffect(loaded) {
        if (loaded != null) { delay(180000); lock() }
    }
    fun operation(message: String, work: () -> CollectionData) {
        if (busy) return
        val session = epoch
        busy = true
        notice = "Đang xử lý…"
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { work() }
                if (session == epoch) {
                    loaded = result
                    again = ""
                    notice = message
                    saved = true
                }
            } catch (_: Exception) {
                delay(1200)
                if (session == epoch) notice = "Không mở hoặc lưu được. Kiểm tra PIN, tệp và mật khẩu."
            } finally { busy = false }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        PageHeader("Bộ sưu tập", back) {
            if (loaded != null) TextButton(onClick = ::lock) { Text("Khóa") }
        }
        if (notice.isNotEmpty()) Text(notice, color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 8.dp))
        val data = loaded
        if (data == null) {
            Column(Modifier.verticalScroll(rememberScrollState()).imePadding().padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (saved == false) {
                    Text("Tạo PIN 10 số dùng cho kho này và mục 2FA trên đồng hồ. Chọn số ngẫu nhiên, khác mã mở máy.")
                    Text("Đồng hồ không có kho khóa đã kiểm chứng. Nếu sao chép được tệp, người khác có thể thử dò PIN. QR và giao diện đồng hồ mở được không cần PIN trên đồng hồ.")
                    Text("Cài lại app? Tạo PIN rồi vào Sao lưu để khôi phục tệp đã mã hóa trước khi đồng bộ.")
                }
                if (document != null) Text("Đã chọn tệp. Mở khóa để tiếp tục.")
                SecretField("PIN 10 số",pin,true) { if (!busy) pin = it }
                if (saved == false) SecretField("Xác nhận PIN",again,true) { if (!busy) again = it }
                Button(onClick = {
                    val value = pin
                    val exists = saved == true
                    operation("") {
                        if (exists) PersonalStore.unlock(context,value)
                        else PersonalStore.save(context,CollectionData(),value,null)
                    }
                },enabled = !busy && saved != null && pin.length == PIN && (saved == true || pin == again),
                    modifier = Modifier.fillMaxWidth()) { Text(if (saved == false) "Tạo kho" else "Mở khóa") }
                if (!status.running) TextButton(onClick = link) { Text("Mở kết nối XMS với đồng hồ") }
            }
        } else {
            val version = data.version
            val secret = pin
            fun save(next: CollectionData) {
                operation("Đã lưu trên điện thoại. Mở lại mục cá nhân trên đồng hồ để cập nhật.") {
                    PersonalStore.save(context,next,secret,version)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("2FA","QR","Thú cưng","Sao lưu").forEachIndexed { i, label ->
                    FilterChip(tab == i,{ tab = i; notice = ""; document = null },{ Text(label) },enabled = !busy)
                }
            }
            key(tab,version) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (status.running) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Cho đồng hồ đồng bộ qua XMS · ${status.peerName}",Modifier.weight(1f))
                            Switch(status.sharing,client::share)
                        }
                        if (status.sharing) Text("Giữ màn hình này mở. Trên đồng hồ, mở biểu tượng ví hoặc chạm đồng bộ. Kiểm tra tên thiết bị trước khi chia sẻ.", style = MaterialTheme.typography.bodySmall)
                    } else TextButton(onClick = link) { Text("Kết nối XMS để chuyển sang đồng hồ") }
                    if (!busy) when (tab) {
                        0,1 -> CardsEditor(data,tab == 0,document?.second,{ document = null },
                            { runCatching { image.launch("image/*") }.onFailure { notice = "Không mở được ảnh." } },::save)
                        2 -> FaceEditor(data,::save)
                        3 -> BackupEditor(document, {
                            document = null
                            runCatching {
                                if (it) export.launch("WristBridge.wbk") else restore.launch(arrayOf("*/*"))
                            }.onFailure { notice = "Không mở được trình chọn tệp." }
                        }) { doc, pass ->
                            document = null
                            operation(if (doc.first == 1) "Đã xuất bản sao mã hóa." else "Đã khôi phục. Đồng bộ lại với đồng hồ.") {
                                require(doc.second.scheme == "content")
                                if (doc.first == 1) {
                                    val bytes = PersonalBackup.pack(data,pass)
                                    checkNotNull(context.contentResolver.openOutputStream(doc.second,"wt")).use { it.write(bytes) }
                                    data
                                } else {
                                    val bytes = checkNotNull(context.contentResolver.openInputStream(doc.second)).use {
                                        val raw = ByteArray(65537)
                                        var n = 0
                                        while (n < raw.size) {
                                            val r = it.read(raw,n,raw.size-n)
                                            if (r <= 0) break
                                            n += r
                                        }
                                        raw.copyOf(n)
                                    }
                                    PersonalStore.save(context,PersonalBackup.unpack(bytes,pass),secret,version)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BackupEditor(document: Pair<Int,Uri>?, pick: (Boolean) -> Unit, apply: (Pair<Int,Uri>,String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    Text("Sao lưu tài khoản 2FA, QR và giao diện vào tệp mã hóa. Lưu riêng tệp, mật khẩu và mã khôi phục do dịch vụ cấp. Tạo bản mới sau mỗi lần thay đổi.")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { pick(true) }) { Text("Tạo tệp") }
        OutlinedButton(onClick = { pick(false) }) { Text("Khôi phục") }
    }
    if (document != null) {
        val writing = document.first == 1
        if (!writing) Text("Khôi phục sẽ thay thế bộ sưu tập hiện tại và giữ PIN đang dùng.",color = MaterialTheme.colorScheme.error)
        SecretField("Mật khẩu từ 12 ký tự",pass) { pass = it }
        if (writing) SecretField("Nhập lại mật khẩu",repeat) { repeat = it }
        Button(enabled = pass.length >= 12 && (!writing || repeat == pass),onClick = { apply(document,pass) }) {
            Text(if (writing) "Mã hóa và lưu" else "Xác nhận thay thế")
        }
    }
}

@Composable
private fun FaceEditor(data: CollectionData, save: (CollectionData) -> Unit) {
    var tone by remember { mutableIntStateOf(data.tone) }
    var pet by remember { mutableIntStateOf(data.pet) }
    var seconds by remember { mutableStateOf(data.seconds) }
    val colors = listOf(Color(0xFF63E6C1),Color(0xFFFFC575),Color(0xFF9AC4FF),Color(0xFFFF9DB9))
    Column(Modifier.size(192.dp).background(Color.Black,CircleShape),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(if (seconds) "10:09:36" else "10:09",color = colors[tone],fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(listOf("🐱","🐰","")[pet],fontSize = 42.sp)
    }
    Text("Đồng hồ trong WristKit",style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        colors.forEachIndexed { i,c ->
            Surface(onClick = { tone = i },color = c,shape = CircleShape,modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) { Text(if (tone == i) "✓" else "",color = Color.Black) }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Mèo","Thỏ","Ẩn").forEachIndexed { i,n -> FilterChip(pet == i,{ pet = i },{ Text(n) }) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(seconds,{ seconds = it }); Text("Hiện giây") }
    Button(onClick = { save(data.copy(tone=tone,pet=pet,seconds=seconds)) }) { Text("Lưu giao diện") }
}

@Composable
private fun CardsEditor(data: CollectionData, auth: Boolean, image: Uri?, consumed: () -> Unit,
                        gallery: () -> Unit, save: (CollectionData) -> Unit) {
    val context = LocalContext.current
    var scan by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Account?>(null) }
    var editing by remember { mutableIntStateOf(-1) }
    var remove by remember { mutableIntStateOf(-1) }
    var reveal by remember { mutableIntStateOf(-1) }
    fun accept(raw: String?) {
        scan = false
        error = ""
        if (raw == null) { error = "Chưa đọc được QR. Hãy chọn ảnh rõ nét."; return }
        if (auth) {
            pending = runCatching { Account.parse(raw) }.getOrNull()
            label = pending?.name.orEmpty()
            if (pending == null) error = "Chọn QR đăng ký TOTP riêng của tài khoản. Chưa hỗ trợ HOTP hoặc QR xuất hàng loạt."
        } else if (qrOk(raw)) text = raw
        else error = "QR quá dài hoặc chứa thông tin đăng nhập. Với 2FA, dùng mục 2FA."
    }
    val camera = rememberLauncherForActivityResult(RequestPermission()) {
        if (it) scan = true else error = "Chưa cấp quyền máy ảnh. Bạn có thể chọn ảnh."
    }
    LaunchedEffect(image) {
        if (image != null) {
            val value = runCatching { withContext(Dispatchers.IO) { readQr(context,image) } }.getOrNull()
            accept(value)
            consumed()
        }
    }
    BackHandler(scan) { scan = false }
    val names = if (auth) data.accounts.map { it.name } else data.cards.map { it.name }
    Text(if (auth) "Xác thực hai bước · ${names.size}/8" else "Thẻ QR · ${names.size}/8",style = MaterialTheme.typography.titleLarge)
    Text(if (auth) "Quét QR đăng ký TOTP của bạn. Kiểm tra mã với dịch vụ trước khi đổi ứng dụng xác thực. Đặt tên riêng cho từng tài khoản."
        else "Nhập chữ, liên kết hoặc đọc QR từ ảnh. Với ảnh thường, dùng liên kết đến ảnh. Chỉ lưu nội dung công khai vì đồng hồ hiển thị QR không cần PIN.",
        style = MaterialTheme.typography.bodyMedium)
    if (scan) {
        LiveScanner(Modifier.fillMaxWidth().aspectRatio(0.75f),::accept)
        TextButton(onClick = { scan = false }) { Text("Đóng máy ảnh") }
    } else {
        if ((names.size < 8 || editing >= 0) && (!auth || editing < 0)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { camera.launch(Manifest.permission.CAMERA) }) { Text("Quét QR") }
                OutlinedButton(onClick = gallery) { Text("Chọn ảnh QR") }
            }
        }
        if (error.isNotEmpty()) Text(error,color = MaterialTheme.colorScheme.error)
        if ((!auth || pending != null) && (names.size < 8 || editing >= 0)) {
            OutlinedTextField(label,{ if (it.length <= 18) label = it },Modifier.fillMaxWidth(),singleLine = true,
                label = { Text("Tên ngắn · tối đa 18 ký tự") })
            if (!auth) OutlinedTextField(text,{ if (it.length <= 256) text = it },Modifier.fillMaxWidth(),
                label = { Text("Chữ hoặc liên kết") },supportingText = { Text("${text.toByteArray().size}/192 byte") })
            else pending?.let { Code(it) }
            Button(enabled = label.isNotBlank() && (auth || qrOk(text)),onClick = {
                val next = runCatching {
                    if (auth) {
                        val rows = data.accounts.toMutableList()
                        val item = checkNotNull(pending).renamed(label.trim())
                        if (editing >= 0) rows[editing] = item else rows.add(item)
                        data.copy(accounts = rows)
                    } else {
                        val rows = data.cards.toMutableList()
                        val item = QrItem(label.trim(),text)
                        if (editing >= 0) rows[editing] = item else rows.add(item)
                        data.copy(cards = rows)
                    }
                }.getOrNull()
                if (next == null) error = "Kiểm tra tên trùng, ký tự đặc biệt hoặc nội dung QR." else save(next)
            }) { Text(if (editing >= 0) "Lưu thay đổi" else "Thêm vào kho") }
            if (editing >= 0 || pending != null) TextButton(onClick = {
                editing = -1; pending = null; label = ""; text = ""
            }) { Text("Hủy") }
        }
        names.forEachIndexed { i,name ->
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name,Modifier.weight(1f),fontWeight = FontWeight.Bold)
                TextButton(onClick = { reveal = if (reveal == i) -1 else i }) { Text(if (reveal == i) "Ẩn" else "Xem") }
                TextButton(onClick = {
                    label = name; editing = i
                    if (auth) pending = data.accounts[i] else text = data.cards[i].text
                }) { Text("Sửa") }
                TextButton(onClick = { remove = i }) { Text("Xóa") }
            }
            if (reveal == i) {
                if (auth) Code(data.accounts[i]) else {
                    val bitmap = remember(i) { renderQr(data.cards[i].text).asImageBitmap() }
                    Image(bitmap,"QR $name",Modifier.size(224.dp))
                    Text(data.cards[i].text)
                }
            }
        }
        if (remove >= 0) {
            AlertDialog(onDismissRequest = { remove = -1 },title = { Text("Xóa ${names[remove]}?") },
                text = { Text("Đồng hồ sẽ xóa mục này trong lần đồng bộ tiếp theo. Hãy giữ bản sao lưu trước khi xóa.") },
                confirmButton = { TextButton(onClick = {
                    save(if (auth) data.copy(accounts = data.accounts.filterIndexed { i,_ -> i != remove })
                        else data.copy(cards = data.cards.filterIndexed { i,_ -> i != remove }))
                }) { Text("Xác nhận xóa") } },
                dismissButton = { TextButton(onClick = { remove = -1 }) { Text("Hủy") } })
        }
    }
}

@Composable
private fun Code(item: Account) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()/1000) }
    LaunchedEffect(item) { while (isActive) { now = System.currentTimeMillis()/1000; delay(500) } }
    Text("${item.code(now)}   ·   ${item.remaining(now)} giây",style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.primary)
}
