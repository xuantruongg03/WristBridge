package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

// The XMS library declares this companion package in <queries>. Android does not
// expose which process owns the RFCOMM connection. These are configuration hints.
internal const val MI_FITNESS = "com.xiaomi.wearable"

enum class MiFitnessAccess(val label: String) {
    ALLOWED("Được phép dùng Bluetooth"),
    DENIED("Chưa có quyền Thiết bị ở gần"),
    STOPPED("Android đánh dấu đã dừng"),
    DISABLED("Ứng dụng đang bị tắt"),
    LEGACY("Không có quyền Bluetooth riêng trên Android này")
}

internal fun fitnessAccess(enabled: Boolean, stopped: Boolean, granted: Boolean?): MiFitnessAccess = when {
    !enabled -> MiFitnessAccess.DISABLED
    granted == false -> MiFitnessAccess.DENIED
    stopped -> MiFitnessAccess.STOPPED
    granted == true -> MiFitnessAccess.ALLOWED
    else -> MiFitnessAccess.LEGACY
}

@Suppress("DEPRECATION")
internal fun PackageManager.readFitnessAccess(): MiFitnessAccess? = try {
    val app = getApplicationInfo(MI_FITNESS, 0)
    val granted = if (Build.VERSION.SDK_INT >= 31) {
        checkPermission(Manifest.permission.BLUETOOTH_CONNECT, MI_FITNESS) == PackageManager.PERMISSION_GRANTED
    } else null
    fitnessAccess(app.enabled, app.flags and ApplicationInfo.FLAG_STOPPED != 0, granted)
} catch (_: PackageManager.NameNotFoundException) {
    null
} catch (_: SecurityException) {
    null
}
