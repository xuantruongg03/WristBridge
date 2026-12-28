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
    const val VERSION = "0.24.0"
    const val CODE = 29L
    const val DIGEST = "6d96f1ec6dbcaf1c2fbd9a29854bdab35b7a3cd9f1f622169d5ba4e821771851"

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
