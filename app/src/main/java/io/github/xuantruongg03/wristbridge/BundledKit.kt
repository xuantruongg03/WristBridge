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
    const val VERSION = "1.0.0"
    const val CODE = 31L
    const val DIGEST = "e6efd7c691cc249ba7e76b254ea0e6118f18566d495c01372ec65d78f8eba74b"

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
