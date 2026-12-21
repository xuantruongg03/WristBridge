package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.RpkPackage

/** The same decision controls the pinned action, confirmation and the service hand-off. */
internal enum class RpkAction(val hint: String) {
    READING("Đang kiểm tra tệp…"),
    INVALID("Tệp chưa hợp lệ. Hãy chọn tệp khác."),
    PERMISSION("Cần quyền Thiết bị ở gần để kết nối."),
    BLUETOOTH_OFF("Hãy bật Bluetooth để kết nối."),
    UNAVAILABLE("Chưa truy cập được Bluetooth."),
    SELECT("Chọn đồng hồ đã ghép đôi để gửi RPK."),
    FACE_DEVICE("Mochi chỉ dành cho Xiaomi Watch S5 46 mm."),
    CHECKING_ZIP("Đang đối chiếu nhật ký Mi Fitness…"),
    CHECKING_KEY("Đang kiểm tra AuthKey trên máy…"),
    NO_KEY("Bấm Nhập AuthKey cho đồng hồ đã chọn."),
    UNREADABLE("Không đọc được AuthKey. Bạn có thể nhập lại."),
    PROBING("Đang thử kênh Bluetooth. Cần AuthKey để gửi."),
    CONNECT("Sẽ kết nối, xác thực và gửi sau khi bạn xác nhận."),
    RECONNECT("Đã ngắt khi chờ. Xác nhận để kết nối lại và gửi."),
    CONNECTING("Đang kết nối với đồng hồ…"),
    RECOVERING("Tệp chưa gửi hết. Đang chờ kết nối lại…"),
    AUTHENTICATING("Đang xác thực với đồng hồ…"),
    AUTH_FAILED("Xác thực chưa thành công. Hãy kiểm tra đúng đồng hồ."),
    LISTING("Đang đọc danh sách ứng dụng…"),
    LIST_FAILED("Chưa đọc được danh sách ứng dụng. Hãy kết nối lại."),
    READY("Đã xác thực. Sẵn sàng gửi RPK."),
    SENDING("Đang gửi yêu cầu và truyền RPK…"),
    RESULT("Đã gửi tệp. Chờ đồng hồ xác nhận cài đặt."),
    VERIFYING("Đang kiểm tra phiên bản trên đồng hồ. Không gửi lại RPK."),
    NOT_SENT("Chưa truyền tệp. Kiểm tra nhật ký và kết nối lại."),
    INTERRUPTED("Chưa rõ kết quả. Kiểm tra đồng hồ trước khi gửi lại."),
    INSTALLED("Đã xác nhận cài đặt gói này trên đồng hồ.");

    val canConfirm get() = this == READY || this == CONNECT || this == RECONNECT
}

internal val ProbeState.rpkAction: RpkAction?
    get() = when {
        importing -> RpkAction.READING
        fileError != null -> RpkAction.INVALID
        rpk == null -> null
        installed -> RpkAction.INSTALLED
        else -> installAction(rpk.isFace)
    }

internal fun ProbeState.installAction(face: Boolean): RpkAction =
    when {
        verificationRound > 0 -> RpkAction.VERIFYING
        session == SessionStage.RESULT -> RpkAction.RESULT
        session in PairedConnection.installing -> RpkAction.SENDING
        devices?.access == Access.NEED_PERMISSION -> RpkAction.PERMISSION
        devices?.access == Access.DISABLED -> RpkAction.BLUETOOTH_OFF
        devices?.access != Access.READY -> RpkAction.UNAVAILABLE
        selected == null -> RpkAction.SELECT
        face && selected?.suggested != true -> RpkAction.FACE_DEVICE
        checkingZip -> RpkAction.CHECKING_ZIP
        keyBusy || keyStatus == KeyStatus.CHECKING -> RpkAction.CHECKING_KEY
        busy && session == null -> RpkAction.PROBING
        keyStatus == KeyStatus.EMPTY -> RpkAction.NO_KEY
        keyStatus == KeyStatus.UNREADABLE -> RpkAction.UNREADABLE
        session == SessionStage.RECOVERING -> RpkAction.RECOVERING
        session == SessionStage.AUTH -> RpkAction.AUTHENTICATING
        session == SessionStage.LISTING -> RpkAction.LISTING
        ready -> RpkAction.READY
        busy || session != null -> RpkAction.CONNECTING
        failedStage == SessionStage.AUTH -> RpkAction.AUTH_FAILED
        failedStage == SessionStage.LISTING -> RpkAction.LIST_FAILED
        failedStage == SessionStage.PREPARE || failedStage == SessionStage.MASS -> RpkAction.NOT_SENT
        failedStage in PairedConnection.installing -> RpkAction.INTERRUPTED
        failedStage == SessionStage.READY -> RpkAction.RECONNECT
        else -> RpkAction.CONNECT
    }

/** A confirmation belongs to one file and watch for the lifetime of one service run. */
internal class InstallRequest(private val file: RpkPackage, private val deviceId: String) {
    fun matches(state: ProbeState) = state.rpk === file && state.selected?.id == deviceId &&
        (!file.isFace || state.selected?.suggested == true) && state.keyStatus == KeyStatus.READY && !state.installed && !state.importing &&
        !state.keyBusy && !state.checkingZip && state.fileError == null && state.devices?.access == Access.READY

    fun canStart(state: ProbeState) = matches(state) && !state.locked && state.session == null &&
        state.rpkAction?.canConfirm == true

    fun afterList(state: ProbeState, connectedId: String): ProbeState {
        check(state.verificationRound == 0)
        check(matches(state) && deviceId == connectedId && state.busy && state.session == SessionStage.LISTING)
        return state.copy(session = SessionStage.PREPARE, transfer = null)
    }
}

// A confirmation from a replaced file or another watch must never enqueue an install.
internal fun ProbeState.confirmRpk(file: RpkPackage, deviceId: String): ProbeState {
    if (rpkAction != RpkAction.READY || selection != deviceId || rpk !== file) return this
    return copy(session = SessionStage.PREPARE, transfer = null)
}
