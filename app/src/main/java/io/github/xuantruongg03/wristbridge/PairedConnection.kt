package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.InstallStep
import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import io.github.xuantruongg03.wristbridge.protocol.SppIoFailure
import io.github.xuantruongg03.wristbridge.protocol.TransferProgress
import io.github.xuantruongg03.wristbridge.protocol.VersionProbe
import io.github.xuantruongg03.wristbridge.protocol.WatchFailure
import io.github.xuantruongg03.wristbridge.protocol.WatchApp
import io.github.xuantruongg03.wristbridge.protocol.WatchSession
import java.io.EOFException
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
    RECOVERING("Đang chờ kết nối lại để gửi tiếp"),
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
    private val vault: AuthKeyVault,
    private val pause: suspend (Long) -> Unit = { delay(it) }
) {
    private var confirmed: InstallRequest? = null
    private var previousVersions: List<Long>? = null
    private var recoveries = 0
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

    private fun describe(e: SppIoFailure): String {
        val detail = e.error.message.orEmpty().lowercase()
        val operation = if (e.writing) "ghi" else "đọc"
        val problem = when {
            e.error is EOFException -> "Kết thúc luồng"
            e.error is SocketTimeoutException -> "Hết thời gian chờ"
            "reset" in detail -> "Kết nối bị đặt lại"
            "closed" in detail || "ret: -1" in detail || "broken pipe" in detail -> "Kênh đã đóng"
            else -> "Lỗi Bluetooth"
        }
        val code = socketErrorCode(e.error)?.let { " · Mã socket Android $it" }.orEmpty()
        val partial = if (e.writing && e.frameSize > 0)
            " · Đã ghi ${e.writtenBytes}/${e.frameSize} byte của khung" else ""
        return "$problem khi $operation RFCOMM$code$partial."
    }

    // A write failure can leave the current frame on the wire. Never replay a
    // possible final part, even when its ACK and install response are both missing.
    private fun canRecover(s: ProbeState, failure: SppIoFailure): Boolean {
        if (recoveries >= 2 || !s.busy || confirmed?.matches(s) != true) return false
        return when (s.session) {
            SessionStage.LISTING, SessionStage.PREPARE, SessionStage.MASS -> true
            SessionStage.TRANSFER -> {
                val p = s.transfer ?: return false
                val possiblyWritten = p.written + if (failure.writing) 1 else 0
                p.offset < checkNotNull(s.rpk).size && possiblyWritten < p.total
            }
            else -> false
        }
    }

    private fun summary(p: TransferProgress) =
        "Bluetooth đã ghi ${p.written}/${p.total} phần · Đồng hồ xác nhận ${p.acknowledged}/${p.total}"

    suspend fun execute(install: InstallRequest? = null) {
        confirmed = install
        var message: String? = null
        try {
            val id = checkNotNull(state.value.selected).id
            withContext(Dispatchers.IO) {
                var retriedIdle = false
                if (install != null) log("Đã xác nhận gửi RPK sau khi đọc ứng dụng")
                while (true) {
                    currentCoroutineContext().ensureActive()
                    establish(id).use { link ->
                        try {
                            runSession(link, id)
                        } catch (e: SppIoFailure) {
                            currentCoroutineContext().ensureActive()
                            log("Thời gian từ lúc mở được RFCOMM · ${now() - link.openedAt} ms")
                            val current = state.value
                            if (canRecover(current, e)) {
                                if (!state.compareAndSet(current, current.copy(session = SessionStage.RECOVERING,
                                        version = null, transfer = null))) throw e
                                link.close()
                                current.transfer?.let { log(summary(it)) }
                                log(describe(e))
                                recoveries++
                                val waitSeconds = if (recoveries == 1) 3 else 5
                                log("Khôi phục truyền RPK · Lần $recoveries/2 sau $waitSeconds giây")
                                pause(waitSeconds * 1000L)
                                currentCoroutineContext().ensureActive()
                                check(confirmed?.matches(state.value) == true)
                                return@use
                            }
                            if (retriedIdle || confirmed != null || !current.ready || current.installed ||
                                current.importing || !state.compareAndSet(current,
                                    current.copy(session = SessionStage.CONNECTING, version = null))) throw e
                            retriedIdle = true
                            link.close()
                            log(describe(e))
                            log("Ngắt khi chờ · Kết nối lại một lần sau 1 giây để đọc ứng dụng")
                            pause(1000)
                            return@use
                        }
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
        } catch (e: SppIoFailure) {
            message = describe(e)
        } catch (_: IOException) {
            message = "Mất kết nối hoặc lỗi đọc ghi · ${state.value.session?.title}."
        } catch (_: SecurityException) {
            message = "Kiểm tra quyền Thiết bị ở gần."
        } catch (_: Exception) {
            message = "Không thể hoàn tất bước ${state.value.session?.title}. Kiểm tra nhật ký."
        } finally {
            confirmed = null
            if (state.value.session == SessionStage.PREPARE || state.value.session == SessionStage.MASS) {
                message = listOfNotNull(message, "Chưa gửi dữ liệu RPK.").joinToString(" ")
            } else if (state.value.session in installing) {
                state.value.transfer?.let { log(summary(it)) }
                message = listOfNotNull(message, "Chưa xác nhận cài đặt. Kiểm tra trên đồng hồ trước khi thử lại.").joinToString(" ")
                log(if (recoveries >= 2) "Đã hết 2 lần khôi phục. Dừng gửi RPK."
                    else "Đã dừng. Không tự gửi lại RPK.")
            }
            message?.let { log(it) }
            log("Đã đóng phiên RFCOMM")
            state.update {
                it.copy(busy = false, session = null, issue = message, connectionAttempt = 0, retrySeconds = 0,
                    failedStage = it.session.takeIf { message != null })
            }
        }
    }

    private class ActiveLink(
        val channel: Channel, val session: WatchSession, val openedAt: Long, val apps: List<WatchApp>
    ) : java.io.Closeable {
        private var closed = false
        override fun close() {
            if (closed) return
            closed = true
            try { session.close() } finally { channel.close() }
        }
    }

    // Only connection setup retries here. No install command or file data may cross this boundary.
    private suspend fun establish(id: String): ActiveLink {
        val delays = intArrayOf(3, 4, 6)
        val until = now() + 35000
        for (index in 0..delays.size) {
            currentCoroutineContext().ensureActive()
            val attempt = index + 1
            val since = now()
            state.update { it.copy(session = SessionStage.CONNECTING, connectionAttempt = attempt,
                retrySeconds = 0, version = null) }
            log("Mở RFCOMM tương thích · Lần $attempt/4")
            var channel: Channel? = null
            var session: WatchSession? = null
            var keep = false
            try {
                val socket = open(id, ::log)
                val link = Channel(socket)
                channel = link
                withTimeout(minOf(12000L, (until - now()).coerceAtLeast(1L))) {
                    link.blocking { connect() }
                }
                val opened = now()
                log("Đã mở Bluetooth Classic")
                stage(SessionStage.HELLO)
                val version = withTimeout(8000) { link.blocking { exchange { log("Đã gửi SPP Hello") } } }
                state.update { it.copy(version = version) }
                log("Đã nhận phiên bản SPP $version")
                stage(SessionStage.LINK)
                val watch = withTimeout(10000) { link.blocking { socket.startSession(version) } }
                session = watch
                log("L1 · MPS ${watch.config.maxPacket ?: "—"} · Cửa sổ ${watch.config.window ?: "—"}")
                stage(SessionStage.AUTH)
                withTimeout(35000) {
                    link.blocking { vault.withKey(id) { secret -> watch.authenticate(secret) } }
                }
                currentCoroutineContext().ensureActive()
                log("Đồng hồ đã xác nhận phiên")
                stage(SessionStage.LISTING)
                val apps = withTimeout(33000) { link.blocking { watch.listApps() } }
                currentCoroutineContext().ensureActive()
                keep = true
                return ActiveLink(link, watch, opened, apps)
            } catch (e: Exception) {
                // A user stop (including while blocked in connect) always wins over a retry.
                currentCoroutineContext().ensureActive()
                val phase = state.value.session
                val retryable = when (e) {
                    is BluetoothOff, is NoLongerPaired, is LowEnergyOnly, is WatchFailure,
                    is L1Probe.InvalidFrame, is L1Probe.SessionEnded -> false
                    is VersionProbe.InvalidResponse -> e.emptyStream
                    is SppIoFailure -> true
                    is TimeoutCancellationException -> phase != SessionStage.AUTH
                    is IOException -> phase != SessionStage.AUTH
                    else -> false
                }
                if (!retryable) throw e
                val reason = when {
                    e is TimeoutCancellationException -> "Hết thời gian chờ"
                    e is SppIoFailure -> describe(e)
                    e is IOException && phase == SessionStage.CONNECTING -> {
                        val code = socketErrorCode(e)?.let { " · Mã socket Android $it" }.orEmpty()
                        connectionFailure(e) + code + " · Chưa gửi Hello"
                    }
                    else -> "Kênh ngắt lúc bắt tay"
                }
                log("Lần $attempt/4 · ${phase?.title} · ${now() - since} ms · $reason")
                if (index == delays.size || now() + delays[index] * 1000L >= until) {
                    throw WatchFailure("Chưa kết nối được sau $attempt lần. $reason")
                }
            } finally {
                if (!keep) {
                    runCatching { session?.close() }
                    runCatching { channel?.close() }
                }
            }
            val wait = delays[index]
            log("Thử lại sau $wait giây · Cùng đồng hồ và RFCOMM tương thích")
            state.update { it.copy(session = SessionStage.CONNECTING, version = null,
                connectionAttempt = attempt + 1, retrySeconds = wait) }
            pause(wait * 1000L)
            currentCoroutineContext().ensureActive()
            check(state.value.selected?.id == id && state.value.busy)
        }
        error("No connection attempts left")
    }

    private suspend fun runSession(link: ActiveLink, id: String) {
        val channel = link.channel
        val session = link.session
        var initial: List<WatchApp>? = link.apps
        var lastUse = now()
        while (true) {
            currentCoroutineContext().ensureActive()
            when (val task = state.value.session) {
                SessionStage.LISTING -> {
                    val apps = initial ?: withTimeout(33000) { channel.blocking { session.listApps() } }
                    initial = null
                    currentCoroutineContext().ensureActive()
                    val request = confirmed
                    if (request != null && previousVersions != null) {
                        val pkg = checkNotNull(state.value.rpk).packageName
                        val versions = apps.filter { it.packageName == pkg }.map { it.versionCode }.sorted()
                        if (versions != previousVersions) {
                            state.update { s -> s.copy(apps = apps) }
                            throw WatchFailure("Gói trên đồng hồ đã thay đổi. Đã dừng gửi lại. Kiểm tra ứng dụng trên đồng hồ.")
                        }
                    }
                    state.update { s ->
                        val next = request?.afterList(s, id) ?: s.copy(session = SessionStage.READY)
                        next.copy(apps = apps)
                    }
                    log("Đã nhận danh sách · ${apps.size} ứng dụng")
                    lastUse = now()
                    log(if (request == null) SessionStage.READY.title else "Gửi ngay RPK đã xác nhận")
                }
                SessionStage.READY -> {
                    if (now() - lastUse >= 600000) {
                        log("Tự đóng sau 10 phút không thao tác")
                        return
                    }
                    try {
                        withTimeout(5000) { channel.blocking { session.idle() } }
                    } catch (e: IOException) {
                        log("Thời gian chờ sau khi đọc ứng dụng · ${now() - lastUse} ms")
                        throw e
                    }
                }
                SessionStage.PREPARE -> {
                    // Also bind confirmations made in an already open session.
                    val current = state.value
                    val file = checkNotNull(current.rpk)
                    if (confirmed == null) confirmed = InstallRequest(file, id)
                    check(confirmed?.matches(current) == true)
                    if (previousVersions == null) {
                        previousVersions = current.apps.filter { it.packageName == file.packageName }
                            .map { it.versionCode }.sorted()
                    }
                    sendFile(channel, session)
                    confirmed = null
                    previousVersions = null
                    recoveries = 0
                    state.update { s -> s.copy(installed = true, session = SessionStage.LISTING) }
                    log("Đồng hồ báo cài đặt thành công · Đang cập nhật danh sách")
                }
                else -> error("Unexpected stage $task")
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
        var previous: TransferProgress? = null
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
                }, progress = { p ->
                    lastActivity.set(now())
                    val before = previous
                    previous = p
                    state.update { it.copy(transfer = p) }
                    if (before == null) {
                        log("MASS · Tệp ${file.size} byte · Đồng hồ đã giữ ${p.offset} byte · Phần ${p.sliceBytes} byte")
                        log("RFCOMM · Ghi tối đa 512 byte/lần · Cửa sổ ${p.window} · Chờ ACK ${p.ackMs} ms")
                    } else if (before.retransmits != p.retransmits && p.retransmits <= 5) {
                        log("L1 · Gửi lại khung chưa xác nhận · Lần ${p.retransmits}")
                    }
                    val next = p.acknowledged * 10 / p.total
                    val firstAck = before?.acknowledged == 0 && p.acknowledged > 0
                    val recordWrite = p.written != before?.written && (p.written <= 3 || p.written == p.total)
                    if (next != bucket || firstAck || recordWrite) {
                        bucket = next
                        log(summary(p))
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
