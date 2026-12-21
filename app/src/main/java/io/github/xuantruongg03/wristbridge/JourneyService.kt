package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.annotation.SuppressLint
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal const val OPEN_JOURNEY = "io.github.xuantruongg03.wristbridge.JOURNEY"
private const val CHANNEL = "journey_recording"
private const val NOTIFICATION = 61
private const val BEGIN = "journey.start"
private const val END = "journey.stop"

internal fun Context.precise() = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
    PackageManager.PERMISSION_GRANTED
internal fun Context.gpsEnabled() = getSystemService(LocationManager::class.java)
    .isProviderEnabled(LocationManager.GPS_PROVIDER)
internal fun Context.showRecorder(): Boolean {
    val manager = getSystemService(NotificationManager::class.java)
    return manager.areNotificationsEnabled() &&
        manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
}

internal fun Location.freshFix(session: Long): Fix? {
    val age = SystemClock.elapsedRealtimeNanos() - elapsedRealtimeNanos
    if (!hasAccuracy() || age !in 0..60_000_000_000L) return null
    return Fix(time, Position(latitude, longitude), accuracy, session).takeIf { it.valid }
}

internal abstract class GpsListener : LocationListener {
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}
    @Deprecated("Legacy Android callback")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
}

internal data class Recording(val active: Boolean = false, val message: String? = null, val last: Fix? = null)

internal class Journeys(private val app: BridgeApp) {
    private val store by lazy { JourneyStore(app) }
    private val writer = Dispatchers.IO.limitedParallelism(1)
    val recording = MutableStateFlow(Recording())
    val revision = MutableStateFlow(0L)

    fun start() {
        try {
            app.startForegroundService(Intent(app, JourneyService::class.java).setAction(BEGIN))
        } catch (_: RuntimeException) {
            recording.value = Recording(message = "Không khởi động được dịch vụ. Hãy mở lại ứng dụng và kiểm tra quyền.")
        }
    }

    fun stop() {
        app.stopService(Intent(app, JourneyService::class.java))
        recording.value = Recording()
    }

    suspend fun load(day: LocalDate, zone: ZoneId, source: FixSource = FixSource.PHONE) = withContext(Dispatchers.IO) { summarize(store.read(day, zone, source)) }

    suspend fun delete(day: LocalDate, zone: ZoneId, source: FixSource = FixSource.PHONE) = withContext(writer) {
        store.delete(day, zone, source)
        revision.update { it + 1 }
    }

    suspend fun saveWatch(points: List<Fix>) = withContext(writer) {
        store.saveWatch(points)
        revision.update { it + 1 }
    }

    fun save(fix: Fix, done: (Boolean) -> Unit) {
        app.importScope.launch(writer) {
            val saved = try {
                store.save(fix)
                revision.update { it + 1 }
                true
            } catch (_: Exception) { false }
            withContext(Dispatchers.Main.immediate) { done(saved) }
        }
    }
}

/** Only a visible user action can start a new recording. No boot receiver or scheduled starts. */
class JourneyService : Service() {
    private val journeys get() = (application as BridgeApp).journeys
    private val gps by lazy { getSystemService(LocationManager::class.java) }
    private val session = UUID.randomUUID().mostSignificantBits
    private var listening = false
    private var lastTime = 0L
    private val listener = object : GpsListener() {
        override fun onLocationChanged(location: Location) {
            if (!listening) return
            if (!showRecorder() || !precise()) {
                finish("Đã dừng vì thiếu quyền vị trí hoặc thông báo.")
                return
            }
            val fix = location.freshFix(session)
            if (fix == null) {
                journeys.recording.update { it.copy(message = "Đang chờ tín hiệu GPS chính xác hơn") }
                return
            }
            if (fix.at <= lastTime) return
            lastTime = fix.at
            journeys.save(fix) { saved ->
                if (!listening) return@save
                if (saved) journeys.recording.value = Recording(active = true, last = fix)
                else finish("Đã dừng vì không lưu được hành trình. Kiểm tra dung lượng và khóa bảo mật.")
            }
        }
        override fun onProviderDisabled(provider: String) {
            if (listening) finish("GPS đã tắt. Bật vị trí rồi bắt đầu ghi lại.")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Ghi hành trình", NotificationManager.IMPORTANCE_LOW))
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(this, NOTIFICATION, Intent(this, MainActivity::class.java)
            .setAction(OPEN_JOURNEY).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags)
        val stop = PendingIntent.getService(this, NOTIFICATION, Intent(this, JourneyService::class.java).setAction(END), flags)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.bridge_mark_mono)
            .setContentTitle("Đang ghi hành trình")
            .setContentText("GPS điện thoại · Chạm để xem bản đồ")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .addAction(Notification.Action.Builder(null, "Dừng ghi", stop).build())
            .apply { if (Build.VERSION.SDK_INT >= 31) setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE) }
            .build()
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent != null && intent.action != BEGIN) return finish(null)
        if (listening) return START_STICKY
        return try {
            if (!precise() || !gpsEnabled() || !showRecorder()) return finish("Cần GPS, vị trí chính xác và thông báo.")
            startForeground(NOTIFICATION, notification())
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 30_000L, 0f, listener, mainLooper)
            listening = true
            journeys.recording.value = Recording(active = true, message = "Đang tìm tín hiệu GPS…")
            START_STICKY
        } catch (_: RuntimeException) {
            finish("Không thể ghi. Hãy kiểm tra GPS và quyền của WristBridge.")
        }
    }

    private fun unsubscribe() {
        listening = false
        try { gps.removeUpdates(listener) } catch (_: RuntimeException) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun finish(reason: String?): Int {
        unsubscribe()
        journeys.recording.value = Recording(message = reason)
        stopSelf()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (listening) {
            unsubscribe()
            journeys.recording.value = Recording()
        }
        super.onDestroy()
    }
}
