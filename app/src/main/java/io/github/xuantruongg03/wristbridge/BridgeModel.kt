package io.github.xuantruongg03.wristbridge

import android.app.Application
import android.os.Build
import android.os.SystemClock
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
    val phase: Phase? = null,
    val version: Int? = null,
    val issue: String? = null,
    val history: List<String> = emptyList()
) {
    val selected get() = devices?.items?.find { it.id == selection }

    // Export only fixed event descriptions, elapsed durations and numeric versions.
    fun report() = buildString {
        appendLine("WristBridge ${BuildConfig.VERSION_NAME} · Android API ${Build.VERSION.SDK_INT}")
        appendLine("Bluetooth · ${devices?.access ?: "—"}")
        history.forEach { appendLine(it) }
    }.trimEnd()
}

class BridgeModel(app: Application) : AndroidViewModel(app) {
    private val bluetooth = BluetoothDevices(app)
    private val runner = ProbeRunner(bluetooth::open)
    private val mutable = MutableStateFlow(ProbeState())
    val state = mutable.asStateFlow()
    private var refreshJob: Job? = null
    private var probeJob: Job? = null

    fun refresh() {
        if (mutable.value.busy) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val devices = withContext(Dispatchers.IO) { bluetooth.list() }
            mutable.update { old ->
                val chosen = old.selection?.takeIf { id -> devices.items.any { it.id == id } }
                    ?: devices.items.singleOrNull { it.suggested }?.id
                old.copy(
                    devices = devices, selection = chosen,
                    version = old.version.takeIf { chosen == old.selection },
                    issue = old.issue.takeIf { chosen == old.selection }
                )
            }
        }
    }

    fun choose(device: PairedDevice) {
        if (mutable.value.busy || device.id == mutable.value.selection) return
        mutable.update { it.copy(selection = device.id, version = null, issue = null, history = emptyList()) }
    }

    fun probe() {
        val old = mutable.value
        val device = old.selected ?: return
        if (old.busy || old.devices?.access != Access.READY) return
        refreshJob?.cancel()
        val start = SystemClock.elapsedRealtime()
        fun record(message: String) {
            val log = "+${SystemClock.elapsedRealtime() - start} ms  $message"
            mutable.update { it.copy(history = it.history + log) }
        }
        mutable.value = old.copy(busy = true, phase = null, version = null, issue = null, history = emptyList())
        probeJob = viewModelScope.launch {
            var error: String? = null
            var version: Int? = null
            try {
                version = runner.run(device.id) { phase ->
                    mutable.update { it.copy(phase = phase) }
                    record(when (phase) {
                        Phase.OPENING -> "Đang mở RFCOMM"
                        Phase.CONNECTED -> "Đã kết nối Bluetooth Classic"
                        Phase.SENT -> "Đã gửi SPP Hello, đang chờ phản hồi"
                    })
                }
                record("Đã nhận phiên bản SPP $version")
            } catch (_: TimeoutCancellationException) {
                error = when (mutable.value.phase) {
                    Phase.SENT -> "Không nhận được phiên bản SPP trong 8 giây."
                    Phase.CONNECTED -> "Hết thời gian gửi yêu cầu SPP."
                    else -> "Hết 12 giây chờ kết nối RFCOMM."
                }
            } catch (_: CancellationException) {
                error = "Đã hủy phép thử."
            } catch (_: NoLongerPaired) {
                error = "Thiết bị không còn trong danh sách ghép đôi."
            } catch (_: VersionProbe.InvalidResponse) {
                error = "Kết nối kết thúc mà không có phản hồi phiên bản SPP hợp lệ."
            } catch (_: SecurityException) {
                error = "Không có quyền kết nối Bluetooth."
            } catch (_: Exception) {
                error = when (mutable.value.phase) {
                    Phase.SENT -> "Mất kết nối khi đọc phản hồi SPP."
                    Phase.CONNECTED -> "Không gửi được yêu cầu SPP."
                    else -> "Không mở được kết nối RFCOMM."
                }
            } finally {
                error?.let { record(it) }
                record("Kết thúc phiên thử")
                mutable.update { it.copy(busy = false, phase = null, version = version, issue = error) }
            }
        }
    }

    fun cancel() { probeJob?.cancel() }
}
