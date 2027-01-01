package io.github.xuantruongg03.wristbridge

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val RUN = "run"
private const val STOP = "stop"
private const val CHANNEL = "connection_test"
private const val NOTIFICATION = 31

// A foreground service owns the socket. Activity recreation cannot duplicate a session.
// The in-process state contains no key material and nothing is restored on process death.
class BridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Stop the retired periodic job on upgrade. Keep personal data and other channels intact.
        val migrations = getSharedPreferences("migrations", MODE_PRIVATE)
        if (!migrations.getBoolean("v211", false)) {
            getSystemService(android.app.job.JobScheduler::class.java).cancel(5054)
            getSystemService(NotificationManager::class.java).apply {
                cancel(54)
                cancel(55)
                deleteNotificationChannel("watch_n5")
                deleteNotificationChannel("watch_link")
            }
            migrations.edit().putBoolean("v211", true).apply()
        }
    }

    // Xiaomi removes message listeners by node. Hand the channel over on an explicit
    // connection request, so closing a map cannot detach a newer WristKit listener.
    private var xmsOwner: Any? = null
    private var disconnect: Runnable? = null

    fun reserveXms(owner: Any, close: Runnable): Boolean {
        if (screen.value.busy) return false
        if (xmsOwner !== owner) disconnect?.run()
        xmsOwner = owner
        disconnect = close
        return true
    }

    fun releaseXms(owner: Any) {
        if (xmsOwner === owner) {
            xmsOwner = null
            disconnect = null
        }
    }

    internal val alerts = DirectAlerts()
    internal val inbox by lazy { InboxRelay(this) }
    internal val coasts by lazy { readCoasts(resources) }
    internal val journeys by lazy { Journeys(this) }
    internal val vault by lazy { AuthKeyVault(noBackupFilesDir, AndroidWrappingKeys()) }
    internal val importScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val screen = MutableStateFlow(ProbeState())
    internal var generation = 0
        private set
    internal var running: Job? = null
    private var pendingInstall: InstallRequest? = null

    internal fun takeInstall(): InstallRequest? = pendingInstall.also { pendingInstall = null }

    internal fun startProbe(install: InstallRequest? = null) {
        val old = screen.value
        if (old.locked || old.selected == null || old.keyStatus == KeyStatus.CHECKING || old.devices?.access != Access.READY) return
        if (install != null && !install.canStart(old)) return
        disconnect?.run()
        generation++
        pendingInstall = install
        screen.value = old.copy(busy = true, phase = null, version = null, issue = null, failedStage = null,
            session = if (old.keyStatus == KeyStatus.READY) SessionStage.CONNECTING else null,
            transfer = null, apps = emptyList(),
            heldSeconds = 0, leftAt = null, returnedAt = null, completed = false, history = emptyList())
        try {
            startForegroundService(Intent(this, ProbeService::class.java).putExtra(RUN, generation))
        } catch (_: RuntimeException) {
            startFailed()
        }
    }

    internal fun startFailed() {
        pendingInstall = null
        val message = "Android không cho chạy phiên Bluetooth. Kiểm tra quyền Thiết bị ở gần rồi thử lại."
        screen.update { it.copy(busy = false, session = null, issue = message, history = listOf(message)) }
    }

    internal fun cancelProbe() {
        if (!screen.value.busy) return
        pendingInstall = null
        alerts.stop()
        val job = running
        if (job != null) job.cancel()
        else screen.update { it.copy(busy = false, session = null, issue = "Đã hủy trước khi mở kết nối.") }
    }
}

class ProbeService : Service() {
    private val host get() = application as BridgeApp
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val run = intent?.getIntExtra(RUN, -1)
        if (intent?.action == STOP) {
            if (run == host.generation) host.cancelProbe()
            if (!host.screen.value.busy) stopSelfResult(startId)
            return START_NOT_STICKY
        }
        if (run == null || run != host.generation || !host.screen.value.busy || host.running != null) {
            if (!host.screen.value.busy) stopSelfResult(startId)
            return START_NOT_STICKY
        }
        try {
            startForeground(NOTIFICATION, notification(run))
        } catch (_: RuntimeException) {
            host.startFailed()
            stopSelfResult(startId)
            return START_NOT_STICKY
        }
        val job = scope.launch {
            val devices = BluetoothDevices(host)
            if (host.screen.value.session != null) {
                PairedConnection(host.screen, devices, host.vault).execute(host.takeInstall(), host.alerts)
            } else {
                SessionProbe(host.screen, devices::open).execute()
            }
        }
        host.running = job
        job.invokeOnCompletion {
            if (host.running === job) host.running = null
            if (host.generation == run) {
                host.alerts.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun notification(run: Int): Notification {
        val channel = NotificationChannel(CHANNEL, "Kết nối đồng hồ", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags)
        val stop = PendingIntent.getService(this, run, Intent(this, ProbeService::class.java)
            .setAction(STOP).putExtra(RUN, run), flags)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.bridge_mark_mono)
            .setContentTitle("WristBridge · Bluetooth")
            .setContentText(if (host.screen.value.session != null) "Phiên ứng dụng đang hoạt động. Chạm để xem tiến độ."
                else if (host.screen.value.checkL1) "Đang kiểm tra SPP và cấu hình L1"
                else "Theo dõi ${host.screen.value.options.seconds} giây sau khi nhận phản hồi SPP")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Ngắt kết nối", stop).build())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!host.alerts.status.value.active) host.cancelProbe()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        host.alerts.stop()
        scope.cancel()
        super.onDestroy()
    }
}
