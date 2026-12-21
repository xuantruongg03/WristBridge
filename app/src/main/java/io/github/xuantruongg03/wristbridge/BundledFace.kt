package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import java.io.File
import java.io.InputStream

internal enum class BundledFace(
    val revision: String, val dialId: String, val title: String, val description: String, val preview: Int
) {
    DAILY("2.3", "562081739", "12 con giáp",
        "Đổi thú theo địa chi mỗi ngày. Chạm trán để xoa đầu, chạm lịch để xem can chi năm.", R.drawable.mochi_daily),
    PANDA("1.10", "562081735", "Gấu trúc",
        "Chạm má trái để gấu vẫy tay, má phải để đuổi đom đóm trong rừng trúc.", R.drawable.mochi_panda);

    val path get() = "faces/Mochi-S5-$revision.face"

    fun matches(file: RpkPackage?) =
        file?.isFace == true && file.packageName == dialId && file.versionName == revision

    // An authentic but misplaced asset must not install the other tile's face.
    fun stage(input: InputStream, directory: File): RpkPackage {
        val file = RpkPackage.stageMochi(input, directory)
        if (matches(file)) return file
        file.close()
        throw WatchFailure("Tệp không khớp mặt đồng hồ đã chọn.")
    }
}

internal fun ProbeState.galleryAction(face: BundledFace): RpkAction = when {
    importing -> RpkAction.READING
    installed && face.matches(rpk) -> RpkAction.INSTALLED
    else -> installAction(face = true)
}

// Browsing or dismissing never replaces a file chosen on the Watch tab.
internal fun ProbeState.acceptFace(
    face: BundledFace, file: RpkPackage, deviceId: String, connectFirst: Boolean
): ProbeState? {
    if (!face.matches(file) || selected?.id != deviceId) return null
    val action = galleryAction(face)
    if (!action.canConfirm || connectFirst != (action != RpkAction.READY)) return null
    return copy(rpk = file, installed = false, fileError = null, transfer = null)
}
