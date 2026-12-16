package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Map transport events to a redacted report, without exposing device IDs or payloads. */
internal class SessionProbe(
    private val screen: MutableStateFlow<ProbeState>,
    private val open: (String, ProbeMode, (String) -> Unit) -> ProbeLink,
    private val secondMs: Long = 1000
) {
    suspend fun execute() {
        val initial = screen.value
        val device = checkNotNull(initial.selected)
        val options = initial.options
        val start = System.nanoTime()
        fun elapsed() = (System.nanoTime() - start) / 1_000_000
        fun record(message: String) {
            val line = "+${elapsed()} ms  $message"
            screen.update { it.copy(history = it.history + line) }
        }
        val mode = if (options.mode == ProbeMode.COMPATIBILITY) "tương thích" else "chuẩn"
        val setup = if (options.l1) "Hello + L1" else "Hello"
        record("RFCOMM $mode · $setup · ${options.seconds} giây")
        val runner = ProbeRunner({ id, transport -> open(id, transport, ::record) }, secondMs = secondMs)
        var openingStart: Long? = null
        var holdStart: Long? = null
        var completed = false
        var error: String? = null
        try {
            runner.run(device.id, options,
                onVersion = { version ->
                    screen.update { it.copy(version = version) }
                    record("Đã nhận phiên bản SPP $version")
                },
                onConfig = { config ->
                    screen.update { it.copy(negotiated = true) }
                    record("Đã nhận L1 Start Response · MPS ${config.maxPacket ?: "—"} · " +
                        "cửa sổ ${config.window ?: "—"} · chờ ${config.timeoutMs ?: "—"} ms")
                },
                onSecond = { n ->
                    screen.update { it.copy(heldSeconds = maxOf(n, it.heldSeconds)) }
                    if (n % 10 == 0) record("Theo dõi RFCOMM · $n giây")
                }
            ) { phase ->
                screen.update { it.copy(phase = phase) }
                record(when (phase) {
                    Phase.PREPARING -> "Đang kiểm tra ghép đôi và tạo socket"
                    Phase.OPENING -> {
                        openingStart = elapsed()
                        "Đã tạo socket, đang mở RFCOMM"
                    }
                    Phase.CONNECTED -> "Đã kết nối Bluetooth Classic"
                    Phase.SENT -> "Đã gửi SPP Hello, đang chờ phản hồi"
                    Phase.NEGOTIATING -> "Thử thiết lập L1 trên cùng kênh RFCOMM"
                    Phase.HOLDING -> {
                        holdStart = elapsed()
                        "Bắt đầu theo dõi kênh · Không gửi thêm dữ liệu"
                    }
                })
            }
            completed = true
            record("Đủ thời gian theo dõi. WristBridge chủ động đóng kênh.")
        } catch (_: TimeoutCancellationException) {
            error = when (screen.value.phase) {
                Phase.SENT -> "Không nhận được phiên bản SPP trong 8 giây."
                Phase.NEGOTIATING -> "Không hoàn tất thiết lập L1 trong 8 giây."
                Phase.CONNECTED -> "Hết thời gian gửi yêu cầu SPP."
                else -> "Hết 12 giây chờ kết nối RFCOMM."
            }
        } catch (cancel: CancellationException) {
            error = "Đã dừng phép thử."
            throw cancel
        } catch (_: NoLongerPaired) {
            error = "Thiết bị không còn trong danh sách ghép đôi."
        } catch (_: LowEnergyOnly) {
            error = "Android chỉ thấy BLE. Hãy chọn mục Bluetooth Classic của đồng hồ."
        } catch (_: BluetoothOff) {
            error = "Bluetooth đã tắt. Hãy bật lại Bluetooth."
        } catch (_: VersionProbe.InvalidResponse) {
            error = "Kết nối kết thúc mà không có phản hồi phiên bản SPP hợp lệ."
        } catch (_: UnsupportedVersion) {
            error = "Chưa hỗ trợ thử L1 với phiên bản SPP này."
        } catch (_: L1Probe.InvalidFrame) {
            error = "Khung L1 không hợp lệ hoặc chưa được hỗ trợ."
        } catch (_: L1Probe.TrafficLimit) {
            error = "Đã dừng vì vượt giới hạn dữ liệu của phép thử."
        } catch (_: L1Probe.SessionEnded) {
            error = "Đồng hồ gửi lệnh thay đổi hoặc dừng phiên L1."
        } catch (_: SecurityException) {
            error = "Không có quyền kết nối Bluetooth."
        } catch (exception: IOException) {
            if (screen.value.phase == Phase.OPENING) {
                val duration = elapsed() - (openingStart ?: 0)
                val code = socketErrorCode(exception)?.let { " · Mã socket Android $it" }.orEmpty()
                record("Lỗi I/O khi mở RFCOMM sau $duration ms$code")
            }
            error = when (screen.value.phase) {
                Phase.HOLDING -> "Kênh RFCOMM ngắt trước thời hạn."
                Phase.NEGOTIATING -> "Mất kết nối khi thiết lập L1."
                Phase.SENT -> "Mất kết nối khi đọc phản hồi SPP."
                Phase.CONNECTED -> "Không gửi được yêu cầu SPP."
                Phase.PREPARING -> "Không tạo được socket RFCOMM."
                else -> connectionFailure(exception)
            }
        } catch (_: Exception) {
            error = "Android gặp lỗi khi thử Bluetooth. Hãy xem bước cuối trong Nhật ký."
        } finally {
            if (screen.value.phase == Phase.OPENING) {
                record("Chưa kết nối RFCOMM · Chưa gửi Hello · Chưa bắt đầu theo dõi")
            }
            holdStart?.let { record("Thời gian theo dõi thực tế · ${elapsed() - it} ms") }
            error?.let { record(it) }
            record("Kết thúc phiên thử")
            screen.update { it.copy(busy = false, phase = null, completed = completed, issue = error) }
        }
    }
}
