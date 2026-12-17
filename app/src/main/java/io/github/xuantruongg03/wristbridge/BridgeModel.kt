package io.github.xuantruongg03.wristbridge

import android.app.Application
import android.os.Build
import android.net.Uri
import android.provider.OpenableColumns
import io.github.xuantruongg03.wristbridge.protocol.RpkPackage
import io.github.xuantruongg03.wristbridge.protocol.TransferProgress
import io.github.xuantruongg03.wristbridge.protocol.WatchApp
import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import java.io.File
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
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
    val checkingZip: Boolean = false,
    val fitness: FitnessSummary? = null,
    val session: SessionStage? = null,
    val connectionAttempt: Int = 0,
    val retrySeconds: Int = 0,
    val failedStage: SessionStage? = null,
    val apps: List<WatchApp> = emptyList(),
    val rpk: RpkPackage? = null,
    val importing: Boolean = false,
    val fileError: String? = null,
    val transfer: TransferProgress? = null,
    val installed: Boolean = false,
    val options: ProbeOptions = ProbeOptions(),
    val heldSeconds: Int = 0,
    val leftAt: Int? = null,
    val returnedAt: Int? = null,
    val completed: Boolean = false,
    val phase: Phase? = null,
    val version: Int? = null,
    val issue: String? = null,
    val history: List<String> = emptyList()
) {
    val selected get() = devices?.items?.find { it.id == selection }

    val locked get() = busy || keyBusy || importing || checkingZip
    val ready get() = busy && session == SessionStage.READY
    val checkL1 get() = fitness?.matches == true && keyStatus != KeyStatus.READY

    fun withFitness(result: FitnessSummary?) = copy(
        checkingZip = false, fitness = result, completed = false, issue = null, version = null,
        phase = null, failedStage = null, leftAt = null, returnedAt = null, heldSeconds = 0, history = emptyList()
    )

    // Export only fixed event descriptions, elapsed durations and numeric versions.
    fun report() = buildString {
        appendLine("WristBridge ${BuildConfig.VERSION_NAME} · Build ${BuildConfig.VERSION_CODE} · Android API ${Build.VERSION.SDK_INT}")
        appendLine("Bluetooth · ${devices?.access ?: "—"}")
        fitness?.let { appendLine("ZIP Mi Fitness · ${it.match.name}") }
        history.forEach { appendLine(it) }
        leftAt?.let { appendLine("WristBridge ra nền ở giây $it khi theo dõi") }
        returnedAt?.let { appendLine("WristBridge trở lại ở giây $it khi theo dõi") }
    }.trimEnd()
}

class BridgeModel(app: Application) : AndroidViewModel(app) {
    private val bluetooth = BluetoothDevices(app)
    private val vault get() = host.vault
    private var keyJob: Job? = null
    private val host = app as BridgeApp
    private val mutable = host.screen
    val state = mutable.asStateFlow()
    private var refreshJob: Job? = null
    private var zipJob: Job? = null
    private var zipTarget: String? = null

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
                    rpk = old.rpk, fileError = old.fileError,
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
        mutable.value = ProbeState(devices = old.devices, selection = device.id, rpk = old.rpk, fileError = old.fileError)
        checkKey()
    }

    // Pin the chosen bond while Android's document picker is in the foreground.
    fun beginZip(): Boolean {
        val state = mutable.value
        if (state.locked || state.keyStatus == KeyStatus.CHECKING) return false
        zipTarget = state.selected?.id ?: return false
        return true
    }

    fun selectZip(uri: Uri?) {
        val id = zipTarget ?: return
        zipTarget = null
        val before = mutable.value
        val device = before.selected ?: return
        if (uri == null || uri.scheme != "content" || device.id != id || before.locked) return
        val bonded = before.devices?.items ?: return
        refreshJob?.cancel()
        mutable.value = before.copy(checkingZip = true)
        zipJob = viewModelScope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    try {
                        checkNotNull(host.contentResolver.openInputStream(uri)).use { input ->
                            FitnessZip.read(input, device, bonded) { ensureActive() }
                        }
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        FitnessSummary(FitnessMatch.UNREADABLE)
                    }
                }
                mutable.update { if (it.selection == id && it.checkingZip) it.withFitness(summary) else it }
            } finally {
                mutable.update { it.copy(checkingZip = false) }
                refresh()
            }
        }
    }

    fun dismissZip() {
        val old = mutable.value
        if (old.checkingZip) zipJob?.cancel()
        else if (!old.locked) mutable.value = old.withFitness(null)
    }

    private fun checkKey() {
        keyJob?.cancel()
        val id = mutable.value.selected?.id ?: return
        keyJob = viewModelScope.launch {
            val status = withContext(Dispatchers.IO) { vault.status(id) }
            mutable.update { if (it.selection == id) it.copy(keyStatus = status) else it }
        }
    }

    fun deleteKey(id: String) {
        val old = mutable.value
        if (old.locked || old.selected?.id != id || old.keyStatus == KeyStatus.CHECKING) return
        refreshJob?.cancel()
        keyJob?.cancel()
        mutable.value = old.copy(keyBusy = true, keyError = null)
        keyJob = viewModelScope.launch {
            val (status, problem) = withContext(Dispatchers.IO) {
                val failed = try {
                    vault.delete(id)
                    false
                } catch (_: Exception) {
                    true
                }
                vault.status(id) to "Chưa xóa được AuthKey trên máy. Hãy thử lại.".takeIf { failed }
            }
            mutable.update {
                val next = if (it.keyStatus != status) it.withFitness(it.fitness) else it
                next.copy(keyBusy = false, keyStatus = status, keyError = problem)
            }
        }.also { job ->
            job.invokeOnCompletion { cause ->
                if (cause != null) mutable.update {
                    if (it.selection == id && it.keyBusy) it.copy(keyBusy = false, keyStatus = KeyStatus.UNREADABLE)
                    else it
                }
            }
        }
    }

    // Reserve the picker before leaving the Activity. A short-lived idle channel can
    // disappear while DocumentsUI is open. A reconnect must not discard its result.
    fun beginRpk(): Boolean {
        val old = mutable.value
        if (old.checkingZip || old.importing || old.keyBusy || (old.busy && !old.ready)) return false
        refreshJob?.cancel()
        return mutable.compareAndSet(old, old.copy(importing = true))
    }

    fun selectRpk(uri: Uri?) {
        val old = mutable.value
        if (!old.importing) return
        if (uri == null || uri.scheme != "content") {
            mutable.update { it.copy(importing = false) }
            return
        }
        importPackage(uri)
    }

    fun chooseWristKit(): Boolean {
        if (mutable.value.selected == null || !beginRpk()) return false
        importPackage(null)
        return true
    }

    // A cancelled DocumentsUI request never reaches this function.
    private fun importPackage(uri: Uri?) {
        val old = mutable.value
        mutable.update {
            it.copy(rpk = null, fileError = null, installed = false, transfer = null,
                failedStage = it.failedStage?.takeUnless { step -> step in PairedConnection.installing })
        }
        host.importScope.launch {
            val result = runCatching {
                old.rpk?.close()
                val resolver = host.contentResolver
                val name = if (uri == null) "WristKit.rpk" else resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
                if (name != null && !name.endsWith(".rpk", ignoreCase = true)) {
                    throw WatchFailure("Vui lòng chọn một tệp có đuôi .rpk.")
                }
                val dir = File(host.cacheDir, "rpk").apply { mkdirs() }
                dir.listFiles()?.filter { it.name.startsWith("rpk-") }?.forEach { it.delete() }
                val stream = if (uri == null) host.assets.open("WristKit.rpk") else checkNotNull(resolver.openInputStream(uri))
                stream.use { RpkPackage.stage(it, dir) }.also { file ->
                    if (uri == null && file.packageName != host.packageName) {
                        file.close()
                        throw WatchFailure("Gói WristKit không khớp với bản Android.")
                    }
                }
            }
            val error = result.exceptionOrNull()?.let {
                (it as? WatchFailure)?.reason ?: if (uri == null) "Thiếu WristKit trong bản này. Hãy dùng APK chính từ GitHub Actions."
                else "Không đọc được tệp đã chọn. Hãy chọn lại từ bộ nhớ máy."
            }
            mutable.update { it.copy(importing = false, rpk = result.getOrNull(), fileError = error) }
        }
    }

    fun reloadApps() {
        mutable.update { if (it.ready && !it.importing) it.copy(session = SessionStage.LISTING) else it }
    }

    fun install(file: RpkPackage, deviceId: String, connectFirst: Boolean) {
        if (connectFirst) {
            refreshJob?.cancel()
            host.startProbe(InstallRequest(file, deviceId))
        } else {
            mutable.update { it.confirmRpk(file, deviceId) }
        }
    }

    fun configure(options: ProbeOptions) {
        mutable.update {
            if (it.locked || it.options == options) it
            else it.copy(options = options, version = null, issue = null, completed = false,
                heldSeconds = 0)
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
