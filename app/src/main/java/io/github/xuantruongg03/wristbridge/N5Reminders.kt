package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import com.xiaomi.xms.wearable.Wearable
import com.xiaomi.xms.wearable.auth.Permission
import com.xiaomi.xms.wearable.node.DataItem
import com.xiaomi.xms.wearable.node.DataSubscribeResult
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex

private const val JOB_ID = 5054
private const val CHANNEL_ID = "watch_n5"
private const val NOTICE_ID = 54

internal data class ReminderState(val plan: N5Schedule, val enabled: Boolean, val last: String) {
    val watchPlan get() = plan.takeIf { enabled && it.valid && it.delivery == N5Delivery.XMS }
}

internal class N5Reminders(private val app: BridgeApp) {
    private val prefs = app.getSharedPreferences("watch-n5-notices", Context.MODE_PRIVATE)
    private val jobs = app.getSystemService(JobScheduler::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val gate = Mutex()
    private var generation = 0
    private val current = MutableStateFlow(ReminderState(
        N5Schedule(
            prefs.getInt("minutes", 60), prefs.getInt("start", 8), prefs.getInt("end", 21),
            Deck.entries.firstOrNull { it.name == prefs.getString("deck", "") } ?: Deck.WORD,
            if (prefs.getBoolean("mirror", false)) N5Delivery.ANDROID else N5Delivery.XMS,
            prefs.getString("target", "").orEmpty()
        ),
        prefs.getBoolean("enabled", false),
        prefs.getString("last", "").orEmpty()
    ))
    val state = current.asStateFlow()
    internal val link = MutableStateFlow("")
    private val service get() = Intent(app, WatchLinkService::class.java)

    private fun schedule(plan: N5Schedule): Boolean {
        val info = JobInfo.Builder(JOB_ID, ComponentName(app, N5ReminderJob::class.java))
            .setPeriodic(plan.intervalMs)
            .setPersisted(true)
            .build()
        return jobs.schedule(info) == JobScheduler.RESULT_SUCCESS
    }

    // Android requires a visible user action to start a new foreground service.
    // Jobs never start it or request permissions in the background.
    fun resumeLink() {
        val settings = current.value
        if (!settings.enabled || !settings.plan.valid) return
        try {
            if (jobs.getPendingJob(JOB_ID) == null && !schedule(settings.plan)) {
                current.value = settings.copy(last = "Không khôi phục được lịch hệ thống. Tắt và bật lại lịch.")
            }
            if (settings.watchPlan == null || link.value.isNotEmpty()) return
            app.startForegroundService(service)
        } catch (_: RuntimeException) {
            link.value = ""
        }
    }

    private fun stopLink() {
        app.stopService(service)
        link.value = ""
    }

    internal suspend fun monitor(plan: N5Schedule, update: (String) -> Unit) {
        if (app.packageManager.readFitnessAccess() in setOf(MiFitnessAccess.DISABLED, MiFitnessAccess.DENIED, MiFitnessAccess.STOPPED)) {
            throw ReminderProblem("Mở lại Mi Fitness và cấp quyền kết nối.")
        }
        val id = withTimeout(18000L) { authorized(plan.target, Permission.DEVICE_MANAGER, false) }
        val api = Wearable.getNodeApi(app)
        val owner = CoroutineScope(currentCoroutineContext())
        val task = owner.coroutineContext.job
        try {
            withTimeout(12000L) {
                api.subscribe(id, DataItem.ITEM_CONNECTION) { sender, item, data ->
                    if (sender == id && item.type == DataItem.ITEM_CONNECTION.type) {
                        val connected = data.connectedStatus == DataSubscribeResult.RESULT_CONNECTION_CONNECTED
                        owner.launch {
                            if (task.isActive) update(if (connected) "Đã kết nối S5" else "S5 đang ngoại tuyến")
                        }
                    }
                }.resultOrThrow()
            }
            update("Đang theo dõi kết nối S5")
            awaitCancellation()
        } finally {
            runCatching { api.unsubscribe(id, DataItem.ITEM_CONNECTION) }
        }
    }

    private fun idle() {
        if (app.screen.value.busy) throw ReminderProblem("Đang dùng Bluetooth trực tiếp. Ngắt kết nối WristBridge trước.")
    }

    private suspend fun nodes() = withTimeout(12000L) {
        idle()
        Wearable.getNodeApi(app).connectedNodes.resultOrThrow().orEmpty()
            .filter { !it.id.isNullOrBlank() }.distinctBy { it.id }
    }

    suspend fun discover(): List<N5Watch> = nodes().mapIndexed { index, node ->
        N5Watch(n5Target(node.id), "${index + 1} · " + (node.name?.take(54)?.ifBlank { null } ?: "Đồng hồ"))
    }

    // Permission dialogs are only requested by a foreground action. A scheduled
    // job must never prompt, auto-launch a watch app or select a different node.
    private suspend fun authorized(token: String, permission: Permission, ask: Boolean): String {
        val id = resolveWatch(token, nodes().map { it.id })
        idle()
        val auth = Wearable.getAuthApi(app)
        if (!auth.checkPermission(id, permission).resultOrThrow()) {
            if (ask) {
                idle()
                auth.requestPermission(id, permission).resultOrThrow()
            }
            if (!ask || !auth.checkPermission(id, permission).resultOrThrow()) {
                throw ReminderProblem("Mi Fitness chưa cấp quyền XMS. Mở Nhắc N5 và thử lại.")
            }
        }
        return id
    }

    suspend fun launchStudy(target: String) = withTimeout(60000L) {
        val id = authorized(target, Permission.DEVICE_MANAGER, true)
        idle()
        val api = Wearable.getNodeApi(app)
        if (!api.isWearAppInstalled(id).resultOrThrow()) throw ReminderProblem("Chưa nhận diện WristKit đã ký cùng APK trên S5.")
        idle()
        api.launchWearApp(id, "/Study").resultOrThrow()
        Unit
    }

    private fun checkAndroid() {
        if (Build.VERSION.SDK_INT >= 33 && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) throw ReminderProblem("Cho phép thông báo của WristBridge để dùng cách này.")
        notifications.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Nhắc N5", NotificationManager.IMPORTANCE_DEFAULT))
        if (!notifications.areNotificationsEnabled() ||
            notifications.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) {
            throw ReminderProblem("Hãy bật thông báo Nhắc N5 trong cài đặt Android.")
        }
    }

    private fun post(notice: N5Notice) {
        checkAndroid()
        val message = Notification.Builder(app, CHANNEL_ID)
            .setSmallIcon(R.drawable.bridge_mark_mono)
            .setContentTitle(notice.title)
            .setContentText(notice.message)
            .setStyle(Notification.BigTextStyle().bigText(notice.message))
            .setCategory(Notification.CATEGORY_REMINDER)
            .setTimeoutAfter(15 * 60_000L)
            .setAutoCancel(true)
            .build()
        notifications.notify(NOTICE_ID, message)
    }

    suspend fun enable(plan: N5Schedule) = withTimeout(60000L) {
        require(plan.valid)
        val stamp = generation
        idle()
        if (plan.delivery == N5Delivery.XMS) {
            if (Build.VERSION.SDK_INT >= 31 && app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)
                != PackageManager.PERMISSION_GRANTED) throw ReminderProblem("Cho phép Thiết bị ở gần để giữ kết nối nền.")
            authorized(plan.target, Permission.NOTIFY, true)
            authorized(plan.target, Permission.DEVICE_MANAGER, true)
        } else checkAndroid()
        idle()
        if (stamp != generation) throw ReminderProblem("Lịch nhắc đã thay đổi.")
        if (!schedule(plan)) throw ReminderProblem("Android chưa lưu được lịch. Hãy thử lại.")
        generation++
        prefs.edit {
            putBoolean("enabled", true)
            putInt("minutes", plan.minutes)
            putInt("start", plan.startHour)
            putInt("end", plan.endHour)
            putString("deck", plan.deck.name)
            putBoolean("mirror", plan.delivery == N5Delivery.ANDROID)
            putString("target", plan.target)
            putLong("sentAt", System.currentTimeMillis())
            remove("last")
        }
        current.value = ReminderState(plan, true, "")
        if (plan.delivery == N5Delivery.XMS) resumeLink() else stopLink()
    }

    fun disable() {
        generation++
        prefs.edit { putBoolean("enabled", false) }
        current.value = current.value.copy(enabled = false)
        jobs.cancel(JOB_ID)
        stopLink()
        notifications.cancel(NOTICE_ID)
    }

    private suspend fun nextCard(plan: N5Schedule): N5Notice = withContext(Dispatchers.IO) {
        val cards = StudyDeck.read { app.assets.open("n5/$it.txt").bufferedReader().use { file -> file.readLines() } }
            .cards.filter { it.deck == plan.noticeDeck }
        n5Notice(cards, prefs.getInt("cursor_${plan.noticeDeck.name}", 0), plan.delivery)
    }

    suspend fun send(plan: N5Schedule, test: Boolean): String {
        require(plan.valid)
        if (!gate.tryLock()) throw ReminderProblem("Đang gửi một lời nhắc khác.")
        val stamp = generation
        val radio = app.generation
        fun checkCurrent() {
            idle()
            if (radio != app.generation || stamp != generation ||
                !test && (!current.value.enabled || current.value.plan != plan)) {
                throw ReminderProblem("Đã đổi lịch hoặc phiên Bluetooth. Bỏ qua lượt này.")
            }
        }
        try {
            checkCurrent()
            if (!test && plan.delivery == N5Delivery.XMS) {
                when (app.packageManager.readFitnessAccess()) {
                    MiFitnessAccess.DENIED, MiFitnessAccess.DISABLED, MiFitnessAccess.STOPPED ->
                        throw ReminderProblem("Mi Fitness đang tắt hoặc thiếu quyền. Đã bỏ qua lượt nhắc.")
                    else -> Unit
                }
            }
            val notice = nextCard(plan)
            checkCurrent()
            val token = if (plan.delivery == N5Delivery.XMS) withTimeout(if (test) 60000L else 14000L) {
                authorized(plan.target, Permission.NOTIFY, test)
            } else null
            currentCoroutineContext().ensureActive()
            checkCurrent()
            val result = if (token != null) {
                val status = withTimeout(10000L) {
                    Wearable.getNotifyApi(app).sendNotify(token, notice.title, notice.message).resultOrThrow()
                }
                if (!status.isSuccess) throw ReminderProblem("XMS từ chối thông báo · mã ${status.code}. Thử chuyển tiếp qua Android.")
                "XMS đã nhận thông báo. Kiểm tra trên S5."
            } else {
                post(notice)
                "Đã tạo thông báo Android. Kiểm tra chuyển tiếp trên S5."
            }
            if (!test && stamp == generation) prefs.edit {
                putInt("cursor_${plan.noticeDeck.name}", notice.next)
                putLong("sentAt", System.currentTimeMillis())
            }
            return result
        } finally {
            gate.unlock()
        }
    }

    internal fun untilNext(plan: N5Schedule): Long {
        val elapsed = System.currentTimeMillis() - prefs.getLong("sentAt", 0)
        return if (elapsed < 0L) 0L else (plan.intervalMs - elapsed).coerceIn(0L, plan.intervalMs)
    }

    suspend fun tick() {
        val settings = current.value
        if (!settings.enabled || !settings.plan.due(LocalTime.now(), System.currentTimeMillis(),
                prefs.getLong("sentAt", 0))) return
        // The active link timer and the persistent job can both wake up.
        if (settings.watchPlan != null && untilNext(settings.plan) > 60_000L) return
        val stamp = generation
        val message = try {
            send(settings.plan, test = false)
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            reminderError(e)
        }
        if (stamp != generation) return
        val last = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM HH:mm")) + " · " + message
        prefs.edit { putString("last", last) }
        current.value = current.value.copy(last = last)
    }
}

internal fun reminderError(e: Exception) = when (e) {
    is ReminderProblem -> e.reason
    is TimeoutCancellationException -> "XMS chưa phản hồi. Kiểm tra Mi Fitness và đồng hồ."
    else -> "Chưa thực hiện được. Kiểm tra kết nối Mi Fitness hoặc chọn thông báo Android."
}

class N5ReminderJob : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var running: Job? = null

    override fun onStartJob(params: JobParameters): Boolean {
        running = scope.launch {
            try {
                (application as BridgeApp).reminders.tick()
            } finally {
                if (isActive) jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        running?.cancel()
        return false
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
