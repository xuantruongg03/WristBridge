package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import io.github.xuantruongg03.wristbridge.protocol.WatchApp
import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import java.io.File
import java.io.InputStream

/** Only this signed, pinned companion gets the automatic update policy. */
internal object BundledKit {
    const val ASSET = "watch/WristKit.rpk"
    const val PACKAGE = "io.github.xuantruongg03.wristbridge"
    const val VERSION = "1.1.0"
    const val CODE = 32L
    const val DIGEST = "b9e6653e259f94ff175c26e7ee9d992a83b7026ac8b0f3c707957dde8505eda4"

    fun matches(file: RpkPackage?) = file != null && !file.isFace &&
        file.packageName == PACKAGE && file.versionCode == CODE &&
        file.versionName == VERSION && file.sha256 == DIGEST

    fun stage(input: InputStream, directory: File): RpkPackage {
        val file = RpkPackage.stage(input, directory)
        if (matches(file)) return file
        file.close()
        throw WatchFailure("Bản WristKit đi kèm APK không khớp. Chưa gửi tệp.")
    }

    enum class Action { INSTALL, UPDATE, CURRENT, NEWER, UNKNOWN }

    fun decide(apps: List<WatchApp>): Action {
        val entries = apps.filter { it.packageName == PACKAGE }
        if (entries.isEmpty()) return Action.INSTALL
        val code = entries.singleOrNull()?.versionCode ?: return Action.UNKNOWN
        return when {
            code <= 0 -> Action.UNKNOWN
            code > CODE -> Action.NEWER
            code == CODE -> Action.CURRENT
            else -> Action.UPDATE
        }
    }
}
