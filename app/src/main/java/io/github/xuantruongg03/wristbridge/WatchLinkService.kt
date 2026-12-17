package io.github.xuantruongg03.wristbridge

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** Holds only the selected XMS connection subscription, never the RPK socket. */
class WatchLinkService : Service() {
    private val host get() = application as BridgeApp
    private val reminders get() = host.reminders
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var worker: Job? = null
    private var lastMessage = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            if (reminders.state.value.watchPlan != null) reminders.disable()
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (reminders.state.value.watchPlan == null || !show("Đang kiểm tra kết nối S5")) {
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (worker == null) worker = scope.launch {
            combine(reminders.state, host.screen) { state, screen -> state.watchPlan to screen.busy }
                .distinctUntilChanged()
                .collectLatest { (plan, busy) ->
                    when {
                        plan == null -> stopSelf()
                        busy -> show("Tạm nghỉ trong phiên Bluetooth trực tiếp")
                        else -> maintain(plan)
                    }
                }
        }
        return START_STICKY
    }

    private suspend fun maintain(plan: N5Schedule) = coroutineScope {
        // This delay does not wake a sleeping phone. JobScheduler remains the
        // independent fallback after process death and across device reboots.
        launch {
            delay(reminders.untilNext(plan))
            while (isActive) {
                reminders.tick()
                val next = reminders.untilNext(plan)
                delay(if (next > 0) next else plan.intervalMs)
            }
        }
        var retry = 60_000L
        while (isActive) {
            try {
                show("Đang kiểm tra kết nối S5")
                reminders.monitor(plan) { show(it) }
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                show("Chờ kết nối S5 qua Mi Fitness")
                delay(retry)
                retry = (retry * 2).coerceAtMost(15 * 60_000L)
            }
        }
    }

    private fun show(message: String): Boolean {
        if (message == lastMessage) return true
        return try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Kết nối nền S5", NotificationManager.IMPORTANCE_LOW))
            val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val open = PendingIntent.getActivity(this, 54, Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags)
            val stop = PendingIntent.getService(this, 54, Intent(this, WatchLinkService::class.java)
                .setAction(ACTION_STOP), flags)
            val notification = Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.bridge_mark_mono)
                .setContentTitle("WristBridge · Nhắc N5 qua XMS")
                .setContentText(message)
                .setContentIntent(open)
                .addAction(Notification.Action.Builder(null, "Tắt lịch nhắc", stop).build())
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build()
            startForeground(ID, notification)
            reminders.link.value = message
            lastMessage = message
            true
        } catch (_: RuntimeException) {
            stopSelf()
            false
        }
    }

    override fun onDestroy() {
        scope.cancel()
        reminders.link.value = ""
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    private companion object {
        const val CHANNEL = "watch_link"
        const val ACTION_STOP = "stop_watch_link"
        const val ID = 55
    }
}
