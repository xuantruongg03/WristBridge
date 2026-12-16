package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import io.github.xuantruongg03.wristbridge.protocol.WatchProfile
import java.io.Closeable
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

enum class Access { UNAVAILABLE, NEED_PERMISSION, DISABLED, READY, ERROR }

data class PairedDevice(val id: String, val name: String) {
    val suggested = WatchProfile.isS5(name)
    // Keep identifiers out of diagnostics, including generated data-class output.
    override fun toString() = "PairedDevice(suggested=$suggested)"
}

data class Devices(val access: Access, val items: List<PairedDevice> = emptyList())

interface ProbeLink : Closeable {
    fun connect()
    fun exchange(onSent: () -> Unit): Int
}

class NoLongerPaired : IOException()

class BluetoothDevices(private val context: Context) {
    private val adapter get() = context.getSystemService(BluetoothManager::class.java)?.adapter
    private fun allowed() = Build.VERSION.SDK_INT < 31 ||
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    // Permission is checked before using the adapter, and revocation is handled explicitly.
    @SuppressLint("MissingPermission")
    fun list(): Devices {
        val bt = adapter ?: return Devices(Access.UNAVAILABLE)
        if (!allowed()) return Devices(Access.NEED_PERMISSION)
        return try {
            if (!bt.isEnabled) return Devices(Access.DISABLED)
            val items = bt.bondedDevices.orEmpty().filter { it.bondState == BluetoothDevice.BOND_BONDED }
                .map { PairedDevice(it.address, it.name?.ifBlank { null } ?: "Thiết bị không tên") }
                .sortedWith(compareByDescending<PairedDevice> { it.suggested }.thenBy { it.name }.thenBy { it.id })
            Devices(Access.READY, items)
        } catch (_: SecurityException) {
            Devices(Access.NEED_PERMISSION)
        } catch (_: RuntimeException) {
            Devices(Access.ERROR)
        }
    }

    @SuppressLint("MissingPermission")
    fun open(id: String): ProbeLink {
        if (!allowed()) throw SecurityException()
        val bt = adapter?.takeIf { it.isEnabled } ?: throw IOException()
        val device = bt.bondedDevices.orEmpty().firstOrNull { it.address == id } ?: throw NoLongerPaired()
        if (device.bondState != BluetoothDevice.BOND_BONDED) throw NoLongerPaired()
        val socket = device.createRfcommSocketToServiceRecord(
            UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")
        )
        return object : ProbeLink {
            override fun connect() {
                if (device.bondState != BluetoothDevice.BOND_BONDED) throw NoLongerPaired()
                socket.connect()
            }

            override fun exchange(onSent: () -> Unit): Int =
                VersionProbe.exchange(socket.inputStream, socket.outputStream, onSent)

            override fun close() = socket.close()
        }
    }
}

enum class Phase { OPENING, CONNECTED, SENT }

class ProbeRunner(
    private val open: (String) -> ProbeLink,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val connectMs: Long = 12_000,
    private val replyMs: Long = 8_000
) {
    suspend fun run(id: String, event: (Phase) -> Unit): Int = withContext(io) {
        event(Phase.OPENING)
        open(id).use { link ->
            interruptible(link, connectMs) { link.connect() }
            event(Phase.CONNECTED)
            interruptible(link, replyMs) { link.exchange { event(Phase.SENT) } }
        }
    }

    // BluetoothSocket.connect and socket reads block. Cancellation must close the socket
    // while the I/O thread is still blocked, including when the timeout fires.
    private suspend fun <T> interruptible(link: ProbeLink, ms: Long, operation: () -> T): T =
        withTimeout(ms) {
            suspendCancellableCoroutine { pending ->
                pending.invokeOnCancellation { runCatching { link.close() } }
                if (pending.isActive) {
                    try {
                        pending.resume(operation())
                    } catch (error: Exception) {
                        pending.resumeWithException(error)
                    }
                }
            }
        }
}
