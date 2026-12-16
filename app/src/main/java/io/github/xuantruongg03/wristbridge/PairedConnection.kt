package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.InstallStep
import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import io.github.xuantruongg03.wristbridge.protocol.WatchSession
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

enum class SessionStage(val title: String) {
    CONNECTING("Mở RFCOMM tương thích"), HELLO("Đọc phiên bản SPP"),
    LINK("Thiết lập phiên L1"), AUTH("Xác thực đồng hồ"),
    LISTING("Đọc ứng dụng"), READY("Đã kết nối"),
    PREPARE("Kiểm tra yêu cầu cài đặt"), MASS("Thỏa thuận truyền tệp"),
    TRANSFER("Đang truyền RPK"), RESULT("Chờ kết quả cài đặt")
}

/** The service is the sole owner of the socket, including while the picker is in front. */
internal class PairedConnection(
    private val state: MutableStateFlow<ProbeState>,
    private val open: (String, (String) -> Unit) -> SessionLink,
    private val vault: AuthKeyVault
) {
    private val start = System.nanoTime()
    private fun now() = (System.nanoTime() - start) / 1_000_000
    private fun log(text: String) {
        val line = "+${now()} ms  $text"
        state.update { it.copy(history = (it.history + line).takeLast(160)) }
    }

    private fun stage(value: SessionStage) {
        state.update { it.copy(session = value) }
        log(value.title)
    }

    suspend fun execute() {
        var message: String? = null
        try {
            val id = checkNotNull(state.value.selected).id
            withContext(Dispatchers.IO) {
                for (attempt in 1..2) {
                    currentCoroutineContext().ensureActive()
                    stage(SessionStage.CONNECTING)
                    val socket = open(id, ::log)
                    Channel(socket).use { channel ->
                        val since = now()
                        try {
                            withTimeout(12000) { channel.blocking { connect() } }
                        } catch (e: IOException) {
                            if (e is NoLongerPaired || e is BluetoothOff) throw e
                            val elapsed = now() - since
                            val code = socketErrorCode(e)?.let { " · Mã socket Android $it" }.orEmpty()
                            log("Lần $attempt · Lỗi mở RFCOMM sau $elapsed ms$code · Chưa gửi Hello")
                            val closed = e.message.orEmpty().lowercase().let { "closed" in it || "ret: -1" in it }
                            if (attempt == 1 && closed && elapsed < 2000) {
                                channel.close()
                                log("Chờ 1 giây rồi thử lại một lần cùng kiểu RFCOMM")
                                delay(1000)
                                return@use
                            }
                            throw WatchFailure(connectionFailure(e))
                        }
                        log("Đã mở Bluetooth Classic")
                        runSession(channel, socket, id)
                        return@withContext
                    }
                }
            }
        } catch (_: TimeoutCancellationException) {
            message = "Hết thời gian chờ ở bước ${state.value.session?.title}."
        } catch (cancel: CancellationException) {
            message = if (state.value.session in installing) "Đã dừng." else null
            throw cancel
        } catch (e: WatchFailure) {
            message = e.reason
        } catch (_: NoLongerPaired) {
            message = "Không còn tìm thấy đồng hồ trong danh sách ghép đôi."
        } catch (_: BluetoothOff) {
            message = "Bluetooth đã tắt."
        } catch (_: LowEnergyOnly) {
            message = "Hãy chọn thiết bị Bluetooth Classic của đồng hồ."
        } catch (_: VersionProbe.InvalidResponse) {
            message = "Không nhận được phiên bản SPP hợp lệ."
        } catch (_: L1Probe.InvalidFrame) {
            message = "Khung L1 không hợp lệ hoặc sai CRC."
        } catch (_: L1Probe.SessionEnded) {
            message = "Đồng hồ yêu cầu kết thúc hoặc thiết lập lại phiên."
        } catch (_: SocketTimeoutException) {
            message = "Đồng hồ không phản hồi · ${state.value.session?.title}."
        } catch (_: IOException) {
            message = "Mất kết nối hoặc lỗi đọc ghi · ${state.value.session?.title}."
        } catch (_: SecurityException) {
            message = "Kiểm tra quyền Thiết bị ở gần."
        } catch (_: Exception) {
            message = "Không thể hoàn tất bước ${state.value.session?.title}. Kiểm tra nhật ký."
        } finally {
            if (state.value.session in installing) {
                message = listOfNotNull(message, "Chưa xác nhận cài đặt. Kiểm tra trên đồng hồ trước khi thử lại.").joinToString(" ")
                log("Không tự gửi lại RPK.")
            }
            message?.let { log(it) }
            log("Đã đóng phiên RFCOMM")
            state.update { it.copy(busy = false, session = null, issue = message) }
        }
    }

    private suspend fun runSession(channel: Channel, socket: SessionLink, id: String) {
        stage(SessionStage.HELLO)
        val version = withTimeout(8000) { channel.blocking { exchange { log("Đã gửi SPP Hello") } } }
        state.update { it.copy(version = version) }
        log("Đã nhận phiên bản SPP $version")
        stage(SessionStage.LINK)
        val session = withTimeout(10000) { channel.blocking { socket.startSession(version) } }
        session.use {
            log("L1 · MPS ${it.config.maxPacket ?: "—"} · Cửa sổ ${it.config.window ?: "—"}")
            stage(SessionStage.AUTH)
            withTimeout(35000) {
                channel.blocking {
                    vault.withKey(id) { secret -> session.authenticate(secret) }
                }
            }
            log("Đồng hồ đã xác nhận phiên")
            stage(SessionStage.LISTING)
            var lastUse = now()
            while (true) {
                currentCoroutineContext().ensureActive()
                when (val task = state.value.session) {
                    SessionStage.LISTING -> {
                        val apps = withTimeout(33000) { channel.blocking { session.listApps() } }
                        state.update { s -> s.copy(apps = apps) }
                        log("Đã nhận danh sách · ${apps.size} ứng dụng")
                        lastUse = now()
                        stage(SessionStage.READY)
                    }
                    SessionStage.READY -> {
                        if (now() - lastUse >= 600000) {
                            log("Tự đóng sau 10 phút không thao tác")
                            return
                        }
                        withTimeout(5000) { channel.blocking { session.idle() } }
                    }
                    SessionStage.PREPARE -> {
                        sendFile(channel, session)
                        state.update { s -> s.copy(installed = true, session = SessionStage.LISTING) }
                        log("Đồng hồ báo cài đặt thành công · Đang cập nhật danh sách")
                    }
                    else -> error("Unexpected stage $task")
                }
            }
        }
    }

    private suspend fun sendFile(channel: Channel, session: WatchSession) = coroutineScope {
        val file = checkNotNull(state.value.rpk)
        val lastActivity = AtomicLong(now())
        val guard = launch {
            while (true) {
                delay(2000)
                if (now() - lastActivity.get() > 75000) {
                    channel.close()
                    throw WatchFailure("Phiên truyền không tiến triển. Đã ngắt kết nối.")
                }
            }
        }
        var bucket = -1
        try {
            channel.blocking {
                session.install(file, step = { part ->
                    lastActivity.set(now())
                    stage(when (part) {
                        InstallStep.PREPARE -> SessionStage.PREPARE
                        InstallStep.MASS -> SessionStage.MASS
                        InstallStep.TRANSFER -> SessionStage.TRANSFER
                        InstallStep.RESULT -> SessionStage.RESULT
                    })
                }, progress = { n, total ->
                    lastActivity.set(now())
                    state.update { it.copy(sent = n, total = total) }
                    val next = n * 10 / total
                    if (next != bucket) {
                        bucket = next
                        log("Đã xác nhận $n/$total phần")
                    }
                })
            }
        } finally {
            guard.cancel()
        }
    }

    companion object {
        val installing = setOf(SessionStage.PREPARE, SessionStage.MASS, SessionStage.TRANSFER, SessionStage.RESULT)
    }
}
