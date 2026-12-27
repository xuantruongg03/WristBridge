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
    val attemptLimit: Int = 0,
    val retrySeconds: Int = 0,
    val failedStage: SessionStage? = null,
    val apps: List<WatchApp> = emptyList(),
    val rpk: RpkPackage? = null,
    val importing: Boolean = false,
    val fileError: String? = null,
    val transfer: TransferProgress? = null,
    val installed: Boolean = false,
    val verificationRound: Int = 0,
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

    fun deleteKey(id: String) = updateKey(id, null)

    /** Consumes the temporary buffer, even if the user switched devices or a session started. */
    fun saveKey(id: String, key: ByteArray) = updateKey(id, key)

    private fun updateKey(id: String, key: ByteArray?) {
        val old = mutable.value
        if (!old.canEditKey(id) || !mutable.compareAndSet(old, old.copy(keyBusy = true, keyError = null))) {
            key?.fill(0)
            return
        }
        refreshJob?.cancel()
        keyJob?.cancel()
        // Finish an accepted write even if Android destroys the Activity mid-commit.
        val job = host.importScope.launch {
            val problem = try {
                if (key == null) vault.delete(id) else vault.save(id, key)
                null
            } catch (_: Exception) {
                if (key == null) "Chưa xóa được AuthKey trên máy. Hãy thử lại."
                else "Chưa lưu được AuthKey. Mở khóa điện thoại và thử lại."
            }
            val status = vault.status(id)
            val error = problem ?: if (key != null && status != KeyStatus.READY)
                "Chưa đọc lại được AuthKey. Hãy kiểm tra khóa trên máy." else null
            mutable.update { it.afterKeyChange(id, status, error) }
        }
        job.invokeOnCompletion { cause ->
            key?.fill(0)
            if (cause != null) mutable.update {
                if (it.selection == id && it.keyBusy) it.afterKeyChange(id, KeyStatus.UNREADABLE, "Chưa cập nhật được khóa.")
                else it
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
        mutable.update {
            it.copy(rpk = null, fileError = null, installed = false, transfer = null,
                failedStage = it.failedStage?.takeUnless { step -> step in PairedConnection.installing })
        }
        host.importScope.launch {
            val result = runCatching {
                old.rpk?.close()
                val resolver = host.contentResolver
                val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
                val face = name?.endsWith(".face", ignoreCase = true) == true
                if (name?.endsWith(".zip", ignoreCase = true) == true) {
                    throw WatchFailure("Giải nén ZIP trước rồi chọn tệp .face hoặc .rpk bên trong.")
                }
                if (name != null && !face && !name.endsWith(".rpk", ignoreCase = true)) {
                    throw WatchFailure("Chọn ứng dụng .rpk hoặc mặt đồng hồ .face.")
                }
                val dir = File(host.cacheDir, "rpk").apply { mkdirs() }
                dir.listFiles()?.filter { it.name.startsWith("rpk-") }?.forEach { it.delete() }
                checkNotNull(resolver.openInputStream(uri)).use {
                    if (face) RpkPackage.stageMochi(it, dir) else RpkPackage.stage(it, dir)
                }
            }
            val error = result.exceptionOrNull()?.let {
                (it as? WatchFailure)?.reason ?: "Không đọc được tệp đã chọn. Hãy chọn lại từ bộ nhớ máy."
            }
            mutable.update { it.copy(importing = false, rpk = result.getOrNull(), fileError = error) }
        }
    }

    // Called once after confirming the target. Preserve the selected file if staging fails.
    fun installKit(deviceId: String) {
        val original = mutable.value
        if (original.selected?.id != deviceId || !original.installAction(false).canConfirm || !beginRpk()) return
        host.importScope.launch {
            val result = runCatching {
                val dir = File(host.cacheDir, "rpk").apply { mkdirs() }
                host.assets.open(BundledKit.ASSET).use { BundledKit.stage(it, dir) }
            }
            val kit = result.getOrNull()
            val accepted = withContext(Dispatchers.Main.immediate) {
                val old = mutable.value
                val action = old.installAction(false)
                if (kit != null && old.importing && old.selected?.id == deviceId && action.canConfirm &&
                    old.keyStatus == KeyStatus.READY && !old.checkingZip && !old.keyBusy &&
                    mutable.compareAndSet(old, old.copy(importing = false, rpk = kit, installed = false,
                        fileError = null, transfer = null, issue = null))) {
                    install(kit, deviceId, action != RpkAction.READY)
                    true
                } else {
                    mutable.update { it.copy(importing = false, issue =
                        (result.exceptionOrNull() as? WatchFailure)?.reason
                            ?: "Không thể chuẩn bị WristKit. Kiểm tra thiết bị và thử lại.") }
                    false
                }
            }
            if (accepted) original.rpk?.close() else kit?.close()
        }
    }

    internal fun acceptFace(face: BundledFace, file: RpkPackage, deviceId: String, connectFirst: Boolean): Boolean {
        val old = mutable.value
        val next = old.acceptFace(face, file, deviceId, connectFirst) ?: return false
        if (!mutable.compareAndSet(old, next)) return false
        old.rpk?.let { previous -> host.importScope.launch { previous.close() } }
        return true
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
