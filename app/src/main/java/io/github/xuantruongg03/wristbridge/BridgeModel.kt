package io.github.xuantruongg03.wristbridge

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
    val options: ProbeOptions = ProbeOptions(),
    val heldSeconds: Int = 0,
    val leftAt: Int? = null,
    val returnedAt: Int? = null,
    val completed: Boolean = false,
    val negotiated: Boolean = false,
    val phase: Phase? = null,
    val version: Int? = null,
    val issue: String? = null,
    val history: List<String> = emptyList()
) {
    val selected get() = devices?.items?.find { it.id == selection }

    val locked get() = busy || keyBusy

    // Export only fixed event descriptions, elapsed durations and numeric versions.
    fun report() = buildString {
        appendLine("WristBridge ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE} · Android API ${Build.VERSION.SDK_INT}")
        appendLine("Bluetooth · ${devices?.access ?: "—"}")
        history.forEach { appendLine(it) }
        leftAt?.let { appendLine("WristBridge ra nền ở giây $it khi theo dõi") }
        returnedAt?.let { appendLine("WristBridge trở lại ở giây $it khi theo dõi") }
    }.trimEnd()
}

class BridgeModel(app: Application) : AndroidViewModel(app) {
    private val bluetooth = BluetoothDevices(app)
    private val vault by lazy { AuthKeyVault(app.noBackupFilesDir, AndroidWrappingKeys()) }
    private var keyJob: Job? = null
    private val host = app as BridgeApp
    private val mutable = host.screen
    val state = mutable.asStateFlow()
    private var refreshJob: Job? = null

    fun refresh() {
        if (mutable.value.locked) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val devices = withContext(Dispatchers.IO) { bluetooth.list() }
            mutable.update { old ->
                if (old.locked) return@update old
                val chosen = old.selection?.takeIf { id -> devices.items.any { it.id == id } }
                    ?: devices.items.singleOrNull { it.suggested }?.id
                if (chosen != old.selection) ProbeState(
                    devices = devices, selection = chosen,
                    history = if (chosen == null) old.history else emptyList()
                )
                else old.copy(devices = devices)
            }
            if (!mutable.value.locked) checkKey()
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
        }.also { job ->
            keyJob = job
            job.invokeOnCompletion { cause ->
                // The shared screen outlives an Activity finishing during a write.
                if (cause != null) mutable.update {
                    if (it.selection == id && it.keyBusy) it.copy(keyBusy = false, keyStatus = KeyStatus.UNREADABLE)
                    else it
                }
            }
        }
    }

    fun configure(options: ProbeOptions) {
        mutable.update {
            if (it.locked || it.options == options) it
            else it.copy(options = options, version = null, issue = null, completed = false,
                heldSeconds = 0, negotiated = false)
        }
    }

    fun probe() {
        if (mutable.value.locked || mutable.value.selected == null) return
        refreshJob?.cancel()
        host.startProbe()
    }

    fun visibility(visible: Boolean) {
        // Record only WristBridge's first departure/return, never the other app's identity.
        mutable.update {
            when {
                it.phase != Phase.HOLDING -> it
                !visible && it.leftAt == null -> it.copy(leftAt = it.heldSeconds)
                visible && it.leftAt != null && it.returnedAt == null -> it.copy(returnedAt = it.heldSeconds)
                else -> it
            }
        }
    }

    fun cancel() = host.cancelProbe()
}
