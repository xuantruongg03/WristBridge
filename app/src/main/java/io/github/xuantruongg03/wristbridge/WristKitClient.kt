package io.github.xuantruongg03.wristbridge

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xiaomi.xms.wearable.Wearable
import com.xiaomi.xms.wearable.auth.Permission
import com.xiaomi.xms.wearable.message.OnMessageReceivedListener
import com.xiaomi.xms.wearable.tasks.Task
import java.net.URL
import java.time.LocalDate
import javax.net.ssl.HttpsURLConnection
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.roundToInt
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject

data class WristKitStatus(
    val note: String = "Mở Mi Fitness và kết nối đồng hồ trước khi bật XMS.",
    val devices: List<String> = emptyList(),
    val running: Boolean = false,
    val waiting: Boolean = false,
    val sharing: Boolean = false,
    val inbox: Boolean = false,
    val actions: Boolean = false,
    val peerName: String = ""
)

internal suspend fun <T> Task<T>.resultOrThrow(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { if (c.isActive) c.resume(it) }
    addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
}

// XMS is opt-in, owns no Bluetooth socket, and never reads the AuthKey or the RPK cache.
class WristKitClient(private val app: Application) : AndroidViewModel(app) {
    private val mutable = MutableStateFlow(WristKitStatus())
    val status = mutable.asStateFlow()
    private var generation = 0L
    private var operation: Job? = null
    private var nodes = emptyList<Pair<String, String>>()
    private var listening: String? = null
    private val phone = Mutex()
    private val rates = Mutex()
    private val trail = Mutex()

    private val relay get() = (app as BridgeApp).inbox
    private var inboxEpoch = 0L
    private var viewedAt: Long? = null
    private var inboxUpdate: Job? = null

    fun inbox(enabled: Boolean) {
        val id = listening
        val on = enabled && id != null && mutable.value.running && relay.state.value.policy.enabled
        inboxEpoch++
        inboxUpdate?.cancel()
        viewedAt = null
        relay.attach(if (on) ::inboxChanged else null, if (on) ({ inbox(false) }) else null)
        mutable.value = mutable.value.copy(inbox = on, actions = false)
    }

    fun allowControls(value: Boolean) {
        if (!mutable.value.inbox) return
        inboxEpoch++
        val allowed = relay.enableActions(value)
        mutable.value = mutable.value.copy(actions = allowed)
        inboxChanged()
    }

    // No notification data in this hint. A visible Inbox requests its own fresh snapshot.
    private fun inboxChanged() {
        val id = listening ?: return
        val whenRead = viewedAt ?: return
        if (!mutable.value.inbox || android.os.SystemClock.elapsedRealtime()-whenRead > 46_000L) return
        val epoch = inboxEpoch
        inboxUpdate?.cancel()
        inboxUpdate = viewModelScope.launch {
            delay(200)
            if (epoch == inboxEpoch && mutable.value.inbox && listening == id) runCatching {
                val hint = JSONObject().put("v",1).put("type","wristkit.inbox.result").put("changed",1)
                Wearable.getMessageApi(app).sendMessage(id,hint.toString().toByteArray())
            }
        }
    }

    fun openInbox() {
        val id = listening ?: return
        if (!mutable.value.inbox) return
        val epoch = inboxEpoch
        viewModelScope.launch {
            val launched = runCatching {
                withTimeout(7000) { Wearable.getNodeApi(app).launchWearApp(id,"/Inbox").resultOrThrow() }
            }.isSuccess
            if (epoch == inboxEpoch) mutable.value = mutable.value.copy(note = if (launched)
                "Đã yêu cầu mở Hộp thư. Nếu chưa thấy, mở trong WristKit trên đồng hồ."
                else "Trên đồng hồ, mở WristKit → Hộp thư.")
        }
    }

    private var shareEpoch = 0L
    fun share(enabled: Boolean) {
        shareEpoch++
        mutable.value = mutable.value.copy(sharing = enabled && mutable.value.running)
    }
    fun discover() {
        stop()
        val token = generation
        mutable.value = WristKitStatus("Đang tìm đồng hồ qua Mi Fitness…", waiting = true)
        operation = viewModelScope.launch {
            try {
                val result = withTimeout(15000) { Wearable.getNodeApi(app).connectedNodes.resultOrThrow() }
                if (token != generation) return@launch
                nodes = result.orEmpty().filter { !it.id.isNullOrBlank() }.distinctBy { it.id }.mapIndexed { i, node ->
                    node.id to "${i + 1} · ${node.name?.take(54)?.ifBlank { null } ?: "Đồng hồ"}"
                }
                mutable.value = if (nodes.isEmpty()) WristKitStatus("Mi Fitness chưa trả về đồng hồ. Hãy kiểm tra kết nối và thử lại.")
                    else WristKitStatus("Chọn đồng hồ để cấp quyền và bật cầu nối.", devices = nodes.map { it.second })
            } catch (_: Exception) {
                if (token == generation) mutable.value = WristKitStatus("Không truy cập được XMS. Mở Mi Fitness, kiểm tra phiên bản và kết nối đồng hồ.")
            }
        }
    }

    fun connect(index: Int) {
        val (id,name) = nodes.getOrNull(index) ?: return
        stop()
        if (!(app as BridgeApp).reserveXms(this, ::stop)) {
            mutable.value = WristKitStatus("Ngắt kết nối trực tiếp trước khi dùng XMS.")
            return
        }
        val token = generation
        mutable.value = WristKitStatus("Kiểm tra quyền DEVICE_MANAGER trong Mi Fitness…", waiting = true)
        operation = viewModelScope.launch {
            var issue = "Không thể kiểm tra quyền XMS."
            try {
                withTimeout(60000) {
                    val auth = Wearable.getAuthApi(app)
                    if (auth.checkPermission(id, Permission.DEVICE_MANAGER).resultOrThrow() != true) {
                        issue = "Chưa được cấp quyền quản lý thiết bị qua Mi Fitness."
                        auth.requestPermission(id, Permission.DEVICE_MANAGER).resultOrThrow()
                        check(auth.checkPermission(id, Permission.DEVICE_MANAGER).resultOrThrow() == true)
                    }
                    issue = "Chưa nhận diện WristKit. Kiểm tra đúng bản RPK hỗ trợ XMS rồi kết nối lại Mi Fitness."
                    check(Wearable.getNodeApi(app).isWearAppInstalled(id).resultOrThrow() == true)
                    issue = "Không đăng ký được kênh nhận tin XMS."
                    val listener = OnMessageReceivedListener { sender, bytes ->
                        if (sender == id && bytes.size in 1..1024) {
                            val message = bytes.copyOf()
                            viewModelScope.launch { handle(token, id, message) }
                        }
                    }
                    listening = id
                    Wearable.getMessageApi(app).addListener(id, listener).resultOrThrow()
                }
                if (token == generation) mutable.value = WristKitStatus("Đã kết nối WristKit qua Mi Fitness.", running = true, peerName = name)
            } catch (_: Exception) {
                if (token == generation) {
                    stop()
                    mutable.value = WristKitStatus(issue)
                }
            }
        }
    }

    private suspend fun handle(token: Long, id: String, bytes: ByteArray) {
        fun active() = token == generation && listening == id && mutable.value.running
        if (!active()) return
        if (mutable.value.inbox) {
            val packet = runCatching { JSONObject(bytes.decodeToString(throwOnInvalidSequence = true)) }.getOrNull()
            if (packet != null && packet.optInt("v") == 1 && packet.optString("type") == "wristkit.inbox.get") {
                val epoch = inboxEpoch
                runCatching {
                    withTimeout(6000L) {
                        check(Wearable.getAuthApi(app).checkPermission(id, Permission.DEVICE_MANAGER).resultOrThrow() == true)
                        if (!active() || epoch != inboxEpoch || !mutable.value.inbox) return@withTimeout
                        val reply = relay.respond(id,packet) ?: return@withTimeout
                        viewedAt = android.os.SystemClock.elapsedRealtime()
                        if (reply.size <= 1024) Wearable.getMessageApi(app).sendMessage(id,reply).resultOrThrow()
                    }
                }
                return
            }
        }
        val req = WristKitMessages.request(bytes)
        if (req == null) {
            val batch = WatchTrail.parse(bytes, System.currentTimeMillis())
            if (batch != null) {
                trail.withLock {
                    if (!active()) return
                    try {
                        withTimeout(10_000) {
                            check(Wearable.getAuthApi(app).checkPermission(id, Permission.DEVICE_MANAGER).resultOrThrow() == true)
                            if (!active()) return@withTimeout
                            val saved = try {
                                (app as BridgeApp).journeys.saveWatch(batch.points)
                                true
                            } catch (cancel: CancellationException) { throw cancel }
                            catch (_: Exception) { false }
                            if (!active()) return@withTimeout
                            mutable.value = mutable.value.copy(note = if (saved) "Đã lưu lô hành trình từ đồng hồ."
                                else "Không lưu được lô hành trình. Đồng hồ vẫn giữ dữ liệu.")
                            Wearable.getMessageApi(app).sendMessage(id, batch.receipt(saved)).resultOrThrow()
                        }
                    } catch (_: Exception) {
                        if (active()) mutable.value = mutable.value.copy(note = "Chưa xác nhận đồng bộ. Thử lại trên đồng hồ.")
                    }
                }
                return
            }
            if (!mutable.value.sharing) return
            val epoch = shareEpoch
            runCatching {
                withTimeout(7000L) {
                    val request = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
                    if (request.optString("type") != "wristkit.personal.get") return@withTimeout
                    check(Wearable.getAuthApi(app).checkPermission(id, Permission.DEVICE_MANAGER).resultOrThrow() == true)
                    val reply = withContext(Dispatchers.IO) { PersonalStore.reply(app,request) } ?: return@withTimeout
                    val encoded = reply.toString().toByteArray()
                    if (active() && epoch == shareEpoch && mutable.value.sharing && encoded.size <= 1024)
                        Wearable.getMessageApi(app).sendMessage(id,encoded).resultOrThrow()
                }
            }
            return
        }
        val mutex = if (req.fx) rates else phone
        if (!mutex.tryLock()) return
        try {
            val title = if (req.fx) "tỷ giá" else "thông tin điện thoại"
            val status = withTimeout(if (req.fx) 9500L else 8000L) {
                check(Wearable.getAuthApi(app).checkPermission(id, Permission.DEVICE_MANAGER).resultOrThrow() == true)
                val reply = withContext(Dispatchers.IO) { WristKitMessages.reply(app, req) }
                if (!active()) return@withTimeout null
                val encoded = reply.toString().toByteArray()
                check(encoded.size <= 1024)
                Wearable.getMessageApi(app).sendMessage(id, encoded).resultOrThrow()
                if (req.fx && reply.getJSONArray("rates").length() == 0) "Chưa lấy được tỷ giá. Đồng hồ có thể dùng bảng đã lưu."
                else "Đã gửi $title qua XMS."
            }
            if (active() && status != null) mutable.value = mutable.value.copy(note = status)
        } catch (_: Exception) {
            if (active()) mutable.value = mutable.value.copy(note = "Lỗi phản hồi XMS. Hãy kiểm tra Mi Fitness hoặc kết nối lại.")
        } finally {
            mutex.unlock()
        }
    }

    fun stop() {
        if (mutable.value.inbox) inbox(false)
        (app as BridgeApp).releaseXms(this)
        generation++
        operation?.cancel()
        nodes = emptyList()
        listening?.let { runCatching { Wearable.getMessageApi(app).removeListener(it) } }
        listening = null
        mutable.value = WristKitStatus()
    }

    override fun onCleared() = stop()
}

internal object WristKitMessages {
    private const val ENDPOINT = "https://api.frankfurter.dev/v2/rates?base=VND&quotes=USD,EUR,CNY,JPY,KRW,GBP,THB,SGD"
    private val currencies = setOf("USD", "EUR", "CNY", "JPY", "KRW", "GBP", "THB", "SGD")
    private val identifier = Regex("[0-9]{1,16}-[0-9]{1,10}")
    data class Request(val id: String, val fx: Boolean)

    fun request(bytes: ByteArray): Request? = runCatching {
        require(bytes.size in 1..1024)
        val obj = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        val id = obj.get("id") as String
        require(obj.get("v") == 1 && identifier.matches(id))
        when (obj.get("type")) {
            "wristkit.phone.get" -> Request(id, false)
            "wristkit.fx.get" -> Request(id, true)
            else -> null
        }
    }.getOrNull()

    fun reply(context: Context, request: Request): JSONObject {
        val out = JSONObject().put("id", request.id).put("v", 1)
        if (request.fx) return out.put("type", "wristkit.fx.rates")
            .put("rates", runCatching { fetch() }.getOrElse { JSONArray() })
        val battery = checkNotNull(context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)))
        val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val status = battery.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        require(scale > 0 && level in 0..scale && status in BatteryManager.BATTERY_STATUS_CHARGING..BatteryManager.BATTERY_STATUS_FULL)
        out.put("type", "wristkit.phone.status")
            .put("battery", (100f * level / scale).roundToInt())
            .put("charging", status == BatteryManager.BATTERY_STATUS_CHARGING)
        if (battery.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) {
            out.put("tempC", battery.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10.0)
        }
        context.getSystemService(PowerManager::class.java)?.let { out.put("powerSave", it.isPowerSaveMode) }
        runCatching {
            val bytes = StatFs(Environment.getDataDirectory().path).availableBytes
            out.put("freeGB", (bytes / 100000000.0).roundToInt() / 10.0)
        }
        runCatching {
            val manager = checkNotNull(context.getSystemService(ConnectivityManager::class.java))
            val net = manager.getNetworkCapabilities(manager.activeNetwork)
            out.put("network", when {
                net == null -> "offline"
                net.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "vpn"
                net.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
                net.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile"
                net.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
                else -> "other"
            })
        }
        return out
    }

    // Never accept URLs, currency codes or amounts from a watch for an Internet request.
    private fun fetch(): JSONArray {
        val c = URL(ENDPOINT).openConnection() as HttpsURLConnection
        return try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 2500
            c.readTimeout = 3500
            c.setRequestProperty("Accept", "application/json")
            require(c.responseCode == 200)
            c.inputStream.use { stream ->
                val buf = ByteArray(6001)
                var n = 0
                while (n < buf.size) {
                    val count = stream.read(buf, n, buf.size - n)
                    if (count < 0) break
                    require(count > 0)
                    n += count
                }
                require(n < buf.size)
                validateRates(String(buf, 0, n, Charsets.UTF_8))
            }
        } finally {
            c.disconnect()
        }
    }

    fun validateRates(text: String): JSONArray {
        val raw = JSONArray(text)
        require(raw.length() == currencies.size)
        val left = currencies.toMutableSet()
        val rows = JSONArray()
        for (i in 0 until raw.length()) {
            val row = raw.getJSONObject(i)
            val quote = row.getString("quote")
            val rate = row.getDouble("rate")
            val date = LocalDate.parse(row.getString("date"))
            require(row.getString("base") == "VND" && left.remove(quote) && rate.isFinite() && rate > 0)
            rows.put(JSONObject().put("base", "VND").put("quote", quote).put("rate", rate).put("date", date.toString()))
        }
        return rows
    }
}
