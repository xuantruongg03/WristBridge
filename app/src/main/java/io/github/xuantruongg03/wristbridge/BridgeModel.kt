package io.github.xuantruongg03.wristbridge

import android.app.Application
import android.os.Build
import android.os.SystemClock
import java.io.IOException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ProbeState(
    val devices: Devices? = null,
    val selection: String? = null,
    val busy: Boolean = false,
    val keyStatus: KeyStatus = KeyStatus.CHECKING,
    val keyBusy: Boolean = false,
    val keyError: String? = null,
    val offerCompatibility: Boolean = false,
    val phase: Phase? = null,
    val version: Int? = null,
    val issue: String? = null,
    val history: List<String> = emptyList()
) {
    val selected get() = devices?.items?.find { it.id == selection }

    val locked get() = busy || keyBusy

    // Export only fixed event descriptions, elapsed durations and numeric versions.
    fun report() = buildString {
        appendLine("WristBridge ${BuildConfig.VERSION_NAME} · Android API ${Build.VERSION.SDK_INT}")
        appendLine("Bluetooth · ${devices?.access ?: "—"}")
        history.forEach { appendLine(it) }
    }.trimEnd()
}

class BridgeModel(app: Application) : AndroidViewModel(app) {
    private val bluetooth = BluetoothDevices(app)
    private val vault by lazy { AuthKeyVault(app.noBackupFilesDir, AndroidWrappingKeys()) }
    private var keyJob: Job? = null
    private val mutable = MutableStateFlow(ProbeState())
    val state = mutable.asStateFlow()
    private var refreshJob: Job? = null
    private var probeJob: Job? = null

    fun refresh() {
        if (mutable.value.locked) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val devices = withContext(Dispatchers.IO) { bluetooth.list() }
            mutable.update { old ->
                val chosen = old.selection?.takeIf { id -> devices.items.any { it.id == id } }
                    ?: devices.items.singleOrNull { it.suggested }?.id
                if (chosen != old.selection) ProbeState(devices = devices, selection = chosen)
                else old.copy(devices = devices)
            }
            checkKey()
        }
    }

    fun choose(device: PairedDevice) {
        val old = mutable.value
        if (old.locked || device.id == old.selection) return
        mutable.value = ProbeState(devices = old.devices, selection = device.id)
        checkKey()
    }

    private fun checkKey() {
        keyJob?.cancel()
        val id = mutable.value.selected?.id ?: return
        keyJob = viewModelScope.launch {
            val status = withContext(Dispatchers.IO) { vault.status(id) }
            mutable.update { if (it.selection == id) it.copy(keyStatus = status) else it }
        }
    }

    fun saveKey(id: String, bytes: ByteArray) {
        val job = changeKey(id, "Không lưu được AuthKey. Hãy kiểm tra Android Keystore và thử lại.") {
            vault.save(id, bytes)
        }
        // Covers stale dialogs and cancellation before the I/O dispatcher starts.
        if (job == null) bytes.fill(0) else job.invokeOnCompletion { bytes.fill(0) }
    }

    fun deleteKey(id: String) {
        changeKey(id, "Chưa xóa được AuthKey trên máy. Hãy thử lại.") { vault.delete(id) }
    }

    private fun changeKey(id: String, failure: String, operation: () -> Unit): Job? {
        val old = mutable.value
        if (old.locked || old.selected?.id != id || old.keyStatus == KeyStatus.CHECKING) return null
        refreshJob?.cancel()
        keyJob?.cancel()
        mutable.value = old.copy(keyBusy = true, keyError = null)
        return viewModelScope.launch {
            val (status, problem) = withContext(Dispatchers.IO) {
                val failed = try {
                    operation()
                    false
                } catch (_: Exception) {
                    true
                }
                vault.status(id) to failure.takeIf { failed }
            }
            mutable.update { it.copy(keyBusy = false, keyStatus = status, keyError = problem) }
        }.also { keyJob = it }
    }

    fun probe(mode: ProbeMode) {
        val old = mutable.value
        val device = old.selected ?: return
        if (old.locked || old.devices?.access != Access.READY) return
        val compatibility = mode == ProbeMode.COMPATIBILITY
        if (compatibility && !old.offerCompatibility) return
        refreshJob?.cancel()
        val start = SystemClock.elapsedRealtime()
        fun record(message: String) {
            val log = "+${SystemClock.elapsedRealtime() - start} ms  $message"
            mutable.update { it.copy(history = it.history + log) }
        }
        mutable.value = old.copy(
            busy = true, phase = null, version = null, issue = null, offerCompatibility = false,
            history = if (compatibility) old.history else emptyList()
        )
        record(if (compatibility) "RFCOMM tương thích · Chỉ đọc phiên bản" else "RFCOMM chuẩn · Chỉ đọc phiên bản")
        val runner = ProbeRunner({ id -> bluetooth.open(id, mode, ::record) })
        probeJob = viewModelScope.launch {
            var error: String? = null
            var version: Int? = null
            var failedToOpen = false
            try {
                version = runner.run(device.id) { phase ->
                    mutable.update { it.copy(phase = phase) }
                    record(when (phase) {
                        Phase.PREPARING -> "Đang kiểm tra ghép đôi và tạo socket"
                        Phase.OPENING -> "Đã tạo socket, đang mở RFCOMM"
                        Phase.CONNECTED -> "Đã kết nối Bluetooth Classic"
                        Phase.SENT -> "Đã gửi SPP Hello, đang chờ phản hồi"
                    })
                }
                record("Đã nhận phiên bản SPP $version")
            } catch (_: TimeoutCancellationException) {
                failedToOpen = mutable.value.phase == Phase.OPENING
                error = when (mutable.value.phase) {
                    Phase.SENT -> "Không nhận được phiên bản SPP trong 8 giây."
                    Phase.CONNECTED -> "Hết thời gian gửi yêu cầu SPP."
                    else -> "Hết 12 giây chờ kết nối RFCOMM."
                }
            } catch (_: CancellationException) {
                error = "Đã hủy phép thử."
            } catch (_: NoLongerPaired) {
                error = "Thiết bị không còn trong danh sách ghép đôi."
            } catch (_: LowEnergyOnly) {
                error = "Android chỉ thấy BLE. Hãy chọn mục Bluetooth Classic của đồng hồ."
            } catch (_: BluetoothOff) {
                error = "Bluetooth đã tắt. Hãy bật lại Bluetooth."
            } catch (_: VersionProbe.InvalidResponse) {
                error = "Kết nối kết thúc mà không có phản hồi phiên bản SPP hợp lệ."
            } catch (_: SecurityException) {
                error = "Không có quyền kết nối Bluetooth."
            } catch (exception: IOException) {
                failedToOpen = mutable.value.phase == Phase.OPENING || mutable.value.phase == Phase.PREPARING
                error = when (mutable.value.phase) {
                    Phase.SENT -> "Mất kết nối khi đọc phản hồi SPP."
                    Phase.CONNECTED -> "Không gửi được yêu cầu SPP."
                    Phase.PREPARING -> "Không tạo được socket RFCOMM."
                    else -> connectionFailure(exception)
                }
            } catch (_: Exception) {
                error = "Android gặp lỗi khi thử Bluetooth. Hãy xem bước cuối trong Nhật ký."
            } finally {
                error?.let { record(it) }
                record("Kết thúc phiên thử")
                mutable.update {
                    it.copy(busy = false, phase = null, version = version, issue = error,
                        offerCompatibility = failedToOpen && !compatibility)
                }
            }
        }
    }

    fun cancel() { probeJob?.cancel() }
}
