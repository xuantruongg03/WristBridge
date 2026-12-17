package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocketException
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import io.github.xuantruongg03.wristbridge.protocol.WatchSession
import io.github.xuantruongg03.wristbridge.protocol.WatchProfile
import java.io.Closeable
import java.io.IOException
import java.lang.reflect.InvocationTargetException
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull

enum class Access { UNAVAILABLE, NEED_PERMISSION, DISABLED, READY, ERROR }

data class PairedDevice(val id: String, val name: String) {
    val suggested = WatchProfile.isS5(name)
    // Keep identifiers out of diagnostics, including generated data-class output.
    override fun toString() = "PairedDevice(suggested=$suggested)"
}

data class Devices(val access: Access, val items: List<PairedDevice> = emptyList(),
    val miFitness: MiFitnessAccess? = null)

interface ProbeLink : Closeable {
    fun connect()
    fun exchange(onSent: () -> Unit): Int
    fun observe()
}

interface SessionLink : ProbeLink {
    fun startSession(version: Int): WatchSession
}

interface L1Link : ProbeLink {
    fun negotiateL1(): L1Probe.Config
}

class NoLongerPaired : IOException()
class BluetoothOff : IOException()
class LowEnergyOnly : IOException()
class ObservationLimit : IOException()

// Never include an exception's raw message, which may contain device identifiers.
internal fun connectionFailure(error: IOException): String {
    val detail = error.message.orEmpty().lowercase()
    return when {
        "refused" in detail -> "Kết nối RFCOMM bị từ chối."
        "busy" in detail || "in use" in detail -> "Android báo kênh RFCOMM đang bận."
        "sdp" in detail || "service discovery" in detail -> "Không tìm được dịch vụ SPP qua SDP."
        "closed" in detail || "ret: -1" in detail -> "Không mở được RFCOMM. Android báo kênh đóng hoặc hết hạn khi kết nối."
        "timeout" in detail || "timed out" in detail -> "Android báo hết thời gian mở RFCOMM."
        else -> "Lỗi I/O khi mở kênh RFCOMM."
    }
}

// Keep API 34 classes out of the socket path on older Android versions.
@androidx.annotation.RequiresApi(34)
private object SocketErrorApi34 {
    fun code(error: IOException) = (error as? BluetoothSocketException)?.errorCode
}

internal fun socketErrorCode(error: IOException): Int? =
    if (Build.VERSION.SDK_INT >= 34) SocketErrorApi34.code(error) else null

private val serialPort = UUID.fromString("00001101-0000-1000-8000-00805f9b34fb")

internal class BluetoothDevices(private val context: Context) : RfcommConnector {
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
            Devices(Access.READY, items, context.packageManager.readFitnessAccess())
        } catch (_: SecurityException) {
            Devices(Access.NEED_PERMISSION)
        } catch (_: RuntimeException) {
            Devices(Access.ERROR)
        }
    }

    // A routing hint only. Keep the address and any key material out of preferences.
    private val routes by lazy { context.getSharedPreferences("s5_rfcomm", Context.MODE_PRIVATE) }
    private fun routeKey(id: String) = MessageDigest.getInstance("SHA-256")
        .digest(id.toByteArray()).joinToString("") { "%02x".format(it) }

    override fun preferred(id: String): RfcommRoute {
        val port = routes.getInt(routeKey(id), 0)
        return RfcommRoute.entries.firstOrNull { it.channel == port } ?: RfcommRoute.SPP
    }

    override fun remember(id: String, route: RfcommRoute) {
        if (preferred(id) == route) return
        routes.edit {
            if (route.channel == null) remove(routeKey(id)) else putInt(routeKey(id), route.channel)
        }
    }

    @SuppressLint("MissingPermission")
    private fun paired(id: String): BluetoothDevice {
        if (!allowed()) throw SecurityException()
        val bt = adapter?.takeIf { it.isEnabled } ?: throw BluetoothOff()
        val device = bt.bondedDevices.orEmpty().firstOrNull { it.address == id } ?: throw NoLongerPaired()
        if (device.bondState != BluetoothDevice.BOND_BONDED) throw NoLongerPaired()
        return device
    }

    // ACTION_UUID is only a wake-up signal. Never take the address, route or service
    // UUID to use for a connection from this broadcast.
    @SuppressLint("MissingPermission", "UnspecifiedRegisterReceiverFlag")
    override suspend fun refreshServices(id: String, record: (String) -> Unit) {
        val device = paired(id)
        val signal = CompletableDeferred<Unit>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != BluetoothDevice.ACTION_UUID) return
                val peer = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                }
                if (peer == device) signal.complete(Unit)
            }
        }
        val filter = IntentFilter(BluetoothDevice.ACTION_UUID)
        var listening = false
        try {
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
            else context.registerReceiver(receiver, filter)
            listening = true
            record("SDP · Yêu cầu cập nhật dịch vụ trên đồng hồ đã chọn")
            if (!device.fetchUuidsWithSdp()) {
                record("SDP · Android không bắt đầu cập nhật")
            } else if (withTimeoutOrNull(4000L) { signal.await() } == null) {
                record("SDP · Không có phản hồi sau 4 giây")
            } else {
                record(if (device.uuids.orEmpty().any { it.uuid == serialPort })
                    "SDP · Đã cập nhật, có SPP" else "SDP · Đã cập nhật, chưa thấy SPP")
            }
        } catch (e: SecurityException) {
            if (!allowed()) throw e
            record("SDP · Android từ chối cập nhật dịch vụ")
        } catch (_: IllegalStateException) {
            currentCoroutineContext().ensureActive()
            record("SDP · Chưa cập nhật được dịch vụ")
        } finally {
            if (listening) runCatching { context.unregisterReceiver(receiver) }
        }
        currentCoroutineContext().ensureActive()
    }

    override fun open(id: String, record: (String) -> Unit) =
        checkNotNull(openSocket(id, RfcommRoute.SPP, record))

    override fun openDirect(id: String, route: RfcommRoute, record: (String) -> Unit) =
        openSocket(id, route, record)

    // Optional on Android. If unavailable, go straight back to the public UUID API.
    private fun directSocket(device: BluetoothDevice, port: Int): BluetoothSocket? = try {
        val method = BluetoothDevice::class.java.getMethod("createInsecureRfcommSocket", Int::class.javaPrimitiveType)
        method.invoke(device, port) as? BluetoothSocket
    } catch (e: InvocationTargetException) {
        when (val reason = e.cause) {
            is SecurityException -> if (!allowed()) throw reason else null
            is IOException -> throw reason
            else -> null
        }
    } catch (_: ReflectiveOperationException) {
        null
    } catch (_: SecurityException) {
        null
    }

    @SuppressLint("MissingPermission")
    private fun openSocket(id: String, route: RfcommRoute, record: (String) -> Unit): SessionLink? {
        val device = paired(id)
        val bt = adapter ?: throw BluetoothOff()
        if (route.channel != null && !WatchProfile.isS5(device.name.orEmpty())) return null
        record(when (device.type) {
            BluetoothDevice.DEVICE_TYPE_LE -> throw LowEnergyOnly()
            BluetoothDevice.DEVICE_TYPE_DUAL -> "Loại thiết bị · Classic + BLE"
            BluetoothDevice.DEVICE_TYPE_CLASSIC -> "Loại thiết bị · Classic"
            else -> "Loại thiết bị · Chưa xác định"
        })
        // Android's SDP cache can be incomplete. It must never gate the connection.
        val services = runCatching { device.uuids }.getOrNull()
        record(when {
            services.isNullOrEmpty() -> "SDP · Chưa có danh sách dịch vụ"
            services.any { it.uuid == serialPort } -> "SDP · Đã thấy SPP trong bộ nhớ đệm"
            else -> "SDP · Chưa thấy SPP trong bộ nhớ đệm"
        })
        val mayStopDiscovery = Build.VERSION.SDK_INT < 31 ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        record(if (mayStopDiscovery) {
            try {
                when {
                    !bt.isDiscovering -> "Android không dò thiết bị"
                    bt.cancelDiscovery() -> "Đã yêu cầu dừng dò thiết bị"
                    else -> "Chưa dừng được dò thiết bị"
                }
            } catch (_: SecurityException) {
                "Không có quyền dừng dò thiết bị"
            }
        } else "Bỏ qua dừng dò thiết bị do thiếu quyền")
        // The watch already has a bond. Verify the application-level proof before any RPK command.
        val socket = if (route.channel == null) device.createInsecureRfcommSocketToServiceRecord(serialPort)
            else directSocket(device, route.channel) ?: return null
        return object : SessionLink, L1Link {
            private val input by lazy { socket.inputStream.buffered() }

            override fun connect() {
                if (device.bondState != BluetoothDevice.BOND_BONDED) throw NoLongerPaired()
                socket.connect()
            }

            override fun exchange(onSent: () -> Unit): Int =
                VersionProbe.exchange(input, socket.outputStream, onSent)

            override fun startSession(version: Int) = WatchSession.start(input, socket.outputStream, version)

            override fun negotiateL1() = L1Probe.negotiate(input, socket.outputStream)

            override fun observe() {
                val scratch = ByteArray(1024)
                var total = 0
                while (total < 256 * 1024) {
                    // isConnected() alone doesn't detect an idle peer closing the channel.
                    val count = input.read(scratch)
                    if (count <= 0) throw java.io.EOFException()
                    total += count
                }
                throw ObservationLimit()
            }

            override fun close() = socket.close()
        }
    }
}
