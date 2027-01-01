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
import kotlinx.coroutines.CoroutineStart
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
    TRANSFER("Đang truyền tệp"), RESULT("Chờ kết quả cài đặt")
}

/** The service is the sole owner of the socket, including while the picker is in front. */
internal class PairedConnection(
    private val state: MutableStateFlow<ProbeState>,
    private val connector: RfcommConnector,
    private val vault: AuthKeyVault,
    private val pause: suspend (Long) -> Unit = { delay(it) }
) {
    private var confirmed: InstallRequest? = null
    private var previousVersions: List<Long>? = null
    private var recoveries = 0
    private var waitingSince: Long? = null
    private val start = System.nanoTime()
    private fun now() = (System.nanoTime() - start) / 1_000_000
    private fun log(text: String) {
        val note = if (state.value.rpk?.isFace == true) text.replace("RPK", "mặt đồng hồ") else text
        val line = "+${now()} ms  $note"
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

    private fun IOException.connectionLost() =
        this is SppIoFailure || this is L1Probe.SessionEnded || this is SocketTimeoutException

    private fun ProbeState.mayHaveFinished(): Boolean {
        if (session == SessionStage.RESULT) return true
        val p = transfer ?: return false
        return session == SessionStage.TRANSFER && p.total > 0 && p.written == p.total
    }

    // Keep acknowledging inbound L1 traffic during the gap between two reads.
    // If the peer closes, still respect the delay before opening another socket.
    private suspend fun waitToRead(link: ActiveLink?, ms: Long): ActiveLink? = coroutineScope {
        if (link == null) {
            pause(ms)
            return@coroutineScope null
        }
        val timer = launch(start = CoroutineStart.UNDISPATCHED) { pause(ms) }
        try {
            while (!timer.isCompleted) link.channel.blocking { link.session.idle() }
            link
        } catch (e: IOException) {
            currentCoroutineContext().ensureActive()
            if (!e.connectionLost()) throw e
            link.close()
            log("Mất kênh trong khi chờ đối chiếu · Sẽ mở lại để đọc danh sách")
            null
        }
    }

    // This path may only open a session and read lists. It never re-enters runSession
    // or passes a pending install to the next connection.
    private suspend fun verifyInstallation(id: String, request: InstallRequest) = withTimeout(65000L) {
        val file = checkNotNull(state.value.rpk)
        val before = checkNotNull(previousVersions)
        confirmed = null
        previousVersions = null
        state.update { it.copy(verificationRound = 1, session = SessionStage.RESULT,
            version = null, apps = emptyList()) }
        log("Chưa nhận đủ thông tin cài đặt · Chỉ đọc danh sách, không gửi lại RPK")
        fun checkTarget() {
            val current = state.value
            if (!current.busy || !request.matches(current)) {
                throw WatchFailure("Đã đổi thiết bị hoặc tệp. Dừng kiểm tra.")
            }
        }
        var link: ActiveLink? = null
        var detail = "Chưa thấy gói vừa gửi."
        try {
            for ((index, seconds) in listOf(5, 6, 10).withIndex()) {
                val round = index + 1
                state.update { it.copy(verificationRound = round, session = SessionStage.RESULT) }
                log("Đối chiếu ${if (file.isFace) "mặt đồng hồ" else "ứng dụng"} · Lần $round/3 sau $seconds giây")
                val existing = waitToRead(link, seconds * 1000L)
                currentCoroutineContext().ensureActive()
                checkTarget()
                if (file.isFace) {
                    val current = existing ?: establish(id).also { link = it }
                    checkTarget()
                    val found = try {
                        withTimeout(18000) { current.channel.blocking { current.session.hasMochi(file) } }
                    } catch (e: IOException) {
                        if (!e.connectionLost()) throw e
                        current.close()
                        link = null
                        false
                    }
                    checkTarget()
                    if (found) {
                        log("Đã xác nhận Mochi ${file.versionName} mới xuất hiện trong danh sách mặt đồng hồ")
                        state.update { it.copy(installed = true, verificationRound = 0, session = null) }
                        return@withTimeout
                    }
                    detail = "Chưa thấy Mochi ${file.versionName} trong danh sách mặt đồng hồ."
                    continue
                }
                val refreshed = if (existing == null) null else try {
                    stage(SessionStage.LISTING)
                    withTimeout(33000) { existing.channel.blocking { existing.session.listApps() } }
                } catch (e: IOException) {
                    currentCoroutineContext().ensureActive()
                    if (!e.connectionLost()) throw e
                    existing.close()
                    log("Mất kênh khi đối chiếu · Mở lại để đọc danh sách")
                    null
                }
                val apps = refreshed ?: establish(id).also { link = it }.apps
                currentCoroutineContext().ensureActive()
                checkTarget()
                state.update { it.copy(apps = apps) }
                val versions = apps.filter { it.packageName == file.packageName }.map { it.versionCode }
                detail = when {
                    versions.isEmpty() -> "Chưa thấy gói vừa gửi."
                    versions.size != 1 || versions.single() == 0L -> "Không xác định được mã phiên bản trên đồng hồ."
                    versions.single() != file.versionCode -> "Đồng hồ vẫn hiển thị mã phiên bản ${versions.single()}, cần ${file.versionCode}."
                    file.versionCode in before -> "Bản này đã có trước khi gửi. Chưa xác nhận được lần cài lại."
                    before.size > 1 || 0L in before -> "Không rõ phiên bản trước khi gửi. Chưa xác nhận được thay đổi."
                    else -> {
                        log("Đã xác nhận qua danh sách · Đúng gói và mã phiên bản ${file.versionCode}")
                        state.update { it.copy(installed = true, verificationRound = 0, session = null) }
                        return@withTimeout
                    }
                }
                if (versions.singleOrNull() == file.versionCode) break
                if (round < 3) log(detail)
            }
            throw WatchFailure(detail)
        } finally {
            link?.close()
        }
    }

    suspend fun execute(install: InstallRequest? = null, alerts: DirectAlerts? = null) {
        confirmed = install
        var message: String? = null
        try {
            val id = checkNotNull(state.value.selected).id
            withContext(Dispatchers.IO) {
                var retriedIdle = false
                state.value.devices?.miFitness?.let { log("Mi Fitness khi bắt đầu · ${it.label}") }
                if (install != null) log("Đã xác nhận gửi RPK sau khi đọc ứng dụng")
                while (true) {
                    currentCoroutineContext().ensureActive()
                    establish(id).use { link ->
                        try {
                            runSession(link, id, alerts)
                        } catch (e: IOException) {
                            currentCoroutineContext().ensureActive()
                            if (!e.connectionLost()) throw e
                            log("Thời gian từ lúc mở được RFCOMM · ${now() - link.openedAt} ms")
                            val current = state.value
                            val request = confirmed
                            if (current.installed && request == null) {
                                log("Kênh đã đóng sau khi xác nhận cài đặt thành công")
                                return@withContext
                            }
                            if (current.mayHaveFinished() && current.busy && request?.matches(current) == true) {
                                link.close()
                                current.transfer?.let { log(summary(it)) }
                                waitingSince?.let { log("Đã chờ kết quả cài đặt · ${now() - it} ms") }
                                log(when (e) {
                                    is SppIoFailure -> describe(e)
                                    is L1Probe.SessionEnded -> "Đồng hồ đã kết thúc phiên L1."
                                    else -> "Hết thời gian chờ phản hồi sau khi ghi tệp."
                                })
                                verifyInstallation(id, request)
                                return@withContext
                            }
                            if (e !is SppIoFailure) throw e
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
            message = when {
                state.value.verificationRound > 0 -> "Đã dừng kiểm tra."
                state.value.session in installing -> "Đã dừng."
                else -> null
            }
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
            if (state.value.verificationRound > 0) {
                message = listOfNotNull(message, "Kiểm tra trên đồng hồ trước khi gửi lại.").joinToString(" ")
            } else if (state.value.session == SessionStage.PREPARE || state.value.session == SessionStage.MASS) {
                message = listOfNotNull(message, "Chưa gửi dữ liệu tệp.").joinToString(" ")
            } else if (state.value.session in installing) {
                state.value.transfer?.let { log(summary(it)) }
                message = listOfNotNull(message, "Chưa xác nhận cài đặt. Kiểm tra trên đồng hồ trước khi thử lại.").joinToString(" ")
                log(if (recoveries >= 2) "Đã hết 2 lần khôi phục. Dừng gửi RPK."
                    else "Đã dừng. Không tự gửi lại RPK.")
            }
            message?.let { log(it) }
            log("Đã đóng phiên RFCOMM")
            state.update {
                it.copy(busy = false, session = null, issue = message, connectionAttempt = 0, retrySeconds = 0, attemptLimit = 0,
                    verificationRound = 0, failedStage = when {
                        it.verificationRound > 0 -> SessionStage.RESULT
                        message != null -> it.session
                        else -> null
                    })
            }
        }
    }

    private inner class ActiveLink(
        val channel: Channel, val session: WatchSession, val openedAt: Long, val apps: List<WatchApp>
    ) : java.io.Closeable {
        private var closed = false
        override fun close() {
            if (closed) return
            closed = true
            try {
                session.close()
            } finally {
                try {
                    channel.close()
                } catch (_: IOException) {
                    // Closing an already disconnected socket must not mask the result.
                    log("Android báo lỗi khi đóng kênh RFCOMM")
                }
            }
        }
    }

    // Only connection setup retries here. No install command or file data may cross this boundary.
    private suspend fun establish(id: String): ActiveLink {
        val until = now() + 35000
        val s5 = state.value.selected?.suggested == true
        val preferred = if (s5) connector.preferred(id) else RfcommRoute.SPP
        val routes = RfcommRoutes(s5, preferred)
        val delays = routes.delays
        if (preferred != RfcommRoute.SPP) log("Ưu tiên lần kết nối thành công trước · ${preferred.title}")
        for (index in 0..delays.size) {
            currentCoroutineContext().ensureActive()
            check(state.value.selected?.id == id && state.value.busy)
            val attempt = index + 1
            val since = now()
            state.update { it.copy(session = SessionStage.CONNECTING, connectionAttempt = attempt, attemptLimit = routes.limit,
                retrySeconds = 0, version = null) }
            log("Mở RFCOMM tương thích · Lần $attempt/${routes.limit}")
            var channel: Channel? = null
            var session: WatchSession? = null
            var keep = false
            try {
                val socket = routes.open(connector, id, ::log)
                val link = Channel(socket)
                channel = link
                val direct = routes.current.channel != null
                currentCoroutineContext().ensureActive()
                check(state.value.selected?.id == id && state.value.busy)
                val connectStart = now()
                log("Đã tạo socket · Bắt đầu mở RFCOMM")
                withTimeout(minOf(if (direct) 3000L else 10000L, (until - now()).coerceAtLeast(1L))) {
                    link.blocking { connect() }
                }
                val opened = now()
                log("Đã mở Bluetooth Classic · ${routes.current.title} · ${opened - connectStart} ms")
                stage(SessionStage.HELLO)
                val version = withTimeout(if (direct) 3000L else 8000L) {
                    link.blocking { exchange { log("Đã gửi SPP Hello") } }
                }
                if (direct && version !in 2..3) throw VersionProbe.InvalidResponse()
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
                if (s5) {
                    connector.remember(id, routes.current)
                    log("Đã xác thực và đọc ứng dụng · ${routes.current.title}")
                }
                keep = true
                return ActiveLink(link, watch, opened, apps)
            } catch (e: Exception) {
                // A user stop (including while blocked in connect) always wins over a retry.
                currentCoroutineContext().ensureActive()
                val phase = state.value.session
                val retryable = when (e) {
                    is BluetoothOff, is NoLongerPaired, is LowEnergyOnly, is WatchFailure,
                    is L1Probe.InvalidFrame, is L1Probe.SessionEnded -> false
                    is VersionProbe.InvalidResponse -> e.emptyStream ||
                        (phase == SessionStage.HELLO && routes.current.channel != null)
                    is SppIoFailure -> true
                    is TimeoutCancellationException -> phase != SessionStage.AUTH
                    is IOException -> phase != SessionStage.AUTH
                    else -> false
                }
                if (!retryable) throw e
                val reason = when {
                    e is TimeoutCancellationException && phase == SessionStage.CONNECTING ->
                        "Hết thời gian mở RFCOMM · Chưa gửi Hello"
                    e is TimeoutCancellationException -> "Hết thời gian chờ"
                    e is VersionProbe.InvalidResponse -> "Chưa có phản hồi SPP hợp lệ"
                    e is SppIoFailure -> describe(e)
                    e is IOException && phase == SessionStage.CONNECTING -> {
                        val code = socketErrorCode(e)?.let { " · Mã socket Android $it" }.orEmpty()
                        connectionFailure(e) + code + " · Chưa gửi Hello"
                    }
                    else -> "Kênh ngắt lúc bắt tay"
                }
                log("Lần $attempt/${routes.limit} · ${phase?.title} · ${now() - since} ms · $reason")
                if (index == delays.size || now() + delays[index] * 1000L >= until) {
                    throw WatchFailure("Chưa kết nối được sau $attempt lần. $reason")
                }
                if (phase == SessionStage.CONNECTING || phase == SessionStage.HELLO) routes.onOpenFailure()
            } finally {
                if (!keep) {
                    runCatching { session?.close() }
                    runCatching { channel?.close() }
                }
            }
            val wait = delays[index]
            log("Thử lại sau $wait giây · ${routes.current.title} · Cùng đồng hồ")
            state.update { it.copy(session = SessionStage.CONNECTING, version = null,
                connectionAttempt = attempt + 1, retrySeconds = wait) }
            pause(wait * 1000L)
            currentCoroutineContext().ensureActive()
            check(state.value.selected?.id == id && state.value.busy)
        }
        error("No connection attempts left")
    }

    private suspend fun runSession(link: ActiveLink, id: String, alerts: DirectAlerts?) {
        val channel = link.channel
        val session = link.session
        var initial: List<WatchApp>? = link.apps
        var freshList = false
        var lastUse = now()
        while (true) {
            currentCoroutineContext().ensureActive()
            when (val task = state.value.session) {
                SessionStage.LISTING -> {
                    val apps = initial ?: withTimeout(33000) { channel.blocking { session.listApps() } }
                    initial = null
                    currentCoroutineContext().ensureActive()
                    val request = confirmed
                    if (request != null && previousVersions != null && state.value.rpk?.isFace == false) {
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
                    freshList = request != null
                    log("Đã nhận danh sách · ${apps.size} ứng dụng")
                    lastUse = now()
                    log(if (request == null) SessionStage.READY.title else "Kiểm tra RPK đã xác nhận")
                }
                SessionStage.READY -> {
                    if (alerts?.enabled(id) != true && now() - lastUse >= 600000) {
                        log("Tự đóng sau 10 phút không thao tác")
                        return
                    }
                    try {
                        val notice = alerts?.poll(id)
                        if (notice == null) {
                            withTimeout(5000) { channel.blocking { session.idle() } }
                        } else {
                            val ack = withTimeout(12500) {
                                channel.blocking { alerts.current(id, notice) && session.postNotice(notice) }
                            }
                            alerts.delivered(id, notice, ack)
                            lastUse = now()
                        }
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
                    if (BundledKit.matches(file)) {
                        // A user confirming in a long-lived open session also gets a fresh list.
                        val apps = if (freshList) current.apps else withTimeout(33000) {
                            channel.blocking { session.listApps() }
                        }
                        currentCoroutineContext().ensureActive()
                        check(confirmed?.matches(state.value) == true && state.value.session == SessionStage.PREPARE)
                        state.update { it.copy(apps = apps) }
                        when (BundledKit.decide(apps)) {
                            BundledKit.Action.UNKNOWN -> throw WatchFailure("Không xác định được phiên bản WristKit. Đã giữ nguyên ứng dụng.")
                            BundledKit.Action.NEWER, BundledKit.Action.CURRENT -> {
                                log("WristKit đã đủ mới. Không gửi lại và không hạ phiên bản.")
                                confirmed = null
                                state.update { it.copy(installed = true, session = null, transfer = null) }
                                return
                            }
                            BundledKit.Action.INSTALL -> log("Cài mới WristKit")
                            BundledKit.Action.UPDATE -> log("Cập nhật tại chỗ, không gỡ WristKit")
                        }
                        previousVersions = apps.filter { it.packageName == file.packageName }.map { it.versionCode }
                    }
                    if (previousVersions == null) {
                        previousVersions = if (file.isFace) emptyList() else current.apps.filter { it.packageName == file.packageName }
                            .map { it.versionCode }.sorted()
                    }
                    if (file.isFace) {
                        if (current.selected?.suggested != true || current.version != 3)
                            throw WatchFailure("Cần Watch S5 46 mm và SPP 3 để thử mặt Mochi.")
                        log("Đọc danh sách mặt đồng hồ và kiểm tra quyền cài Mochi")
                    }
                    sendFile(channel, session)
                    confirmed = null
                    previousVersions = null
                    recoveries = 0
                    if (BundledKit.matches(file)) {
                        // The watch returned a successful install result. Release RFCOMM for Mi Fitness.
                        state.update { it.copy(installed = true, session = null, apps = emptyList()) }
                        log("Đồng hồ đã xác nhận WristKit. Đóng kênh để kết nối lại Mi Fitness.")
                        return
                    }
                    if (file.isFace) {
                        state.update { it.copy(installed = true, session = null) }
                        log("Đồng hồ đã xác nhận cài mặt Mochi")
                        return
                    }
                    state.update { s -> s.copy(installed = true, session = SessionStage.LISTING) }
                    log("Đồng hồ báo cài đặt thành công · Đang cập nhật danh sách")
                }
                else -> error("Unexpected stage $task")
            }
        }
    }

    private suspend fun sendFile(channel: Channel, session: WatchSession) = coroutineScope {
        val file = checkNotNull(state.value.rpk)
        waitingSince = null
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
                        InstallStep.RESULT -> {
                            waitingSince = now()
                            SessionStage.RESULT
                        }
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
