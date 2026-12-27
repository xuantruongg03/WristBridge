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
    const val VERSION = "0.21.1"
    const val CODE = 26L
    const val DIGEST = "d768b5c1b9fdff73afdd95dfc04869a9196fc59e747d7035ee4fe4549c395afa"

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
