package io.github.xuantruongg03.wristbridge

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocketException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import io.github.xuantruongg03.wristbridge.protocol.WatchSession
import io.github.xuantruongg03.wristbridge.protocol.WatchProfile
import java.io.Closeable
import java.io.IOException
import java.util.UUID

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
    fun open(id: String, record: (String) -> Unit): SessionLink {
        if (!allowed()) throw SecurityException()
        val bt = adapter?.takeIf { it.isEnabled } ?: throw BluetoothOff()
        val device = bt.bondedDevices.orEmpty().firstOrNull { it.address == id } ?: throw NoLongerPaired()
        if (device.bondState != BluetoothDevice.BOND_BONDED) throw NoLongerPaired()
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
        val socket = device.createInsecureRfcommSocketToServiceRecord(serialPort)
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
