package io.github.xuantruongg03.wristbridge.protocol

import java.io.Closeable
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.SocketTimeoutException
import java.util.ArrayDeque
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Distinguish socket failures from protocol errors without logging any packet or address. */
class SppIoFailure(
    val writing: Boolean, val error: IOException, val writtenBytes: Int = 0, val frameSize: Int = 0
) : IOException()

/** One writer per session. The reader only frames bytes, never uses keys or changes session state. */
internal class SppTransport(
    input: InputStream,
    private val output: OutputStream,
    config: L1Probe.Config
) : Closeable {
    private val incoming = ArrayBlockingQueue<Result<L1Probe.Frame>>(32)
    private val window = (config.window ?: 1).coerceIn(1, 12)
    private val ackMs = (config.timeoutMs ?: 4000).coerceIn(1500, 10000)
    val packetSize = minOf(config.maxPacket ?: 2048, 64512)
    private var tx = 0
    private var rx = 0
    var keys: SessionKeys? = null
    private var authenticated = false
    private val reader = thread(isDaemon = true, name = "WristBridge-SPP") {
        val stream = DataInputStream(input)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val frame = runCatching { L1Probe.read(stream) }
                incoming.put(frame)
                if (frame.isFailure) break
            }
        } catch (_: InterruptedException) {
            // close() releases queue backpressure. The caller owns and closes the socket.
        }
    }

    fun activate() {
        check(keys != null)
        authenticated = true
    }

    private fun send(bytes: ByteArray) {
        if (reader.isInterrupted) throw EOFException()
        // Keep the negotiated MASS/L1 boundaries and CRC. Only split the Android
        // socket writes, with one writer and one flush per complete frame.
        var offset = 0
        try {
            while (offset < bytes.size) {
                val size = minOf(512, bytes.size - offset)
                output.write(bytes, offset, size)
                offset += size
            }
            output.flush()
        } catch (e: IOException) {
            throw SppIoFailure(true, e, offset, bytes.size)
        }
    }

    private fun data(payload: ByteArray): ByteArray {
        verify(payload.size <= packetSize, "Kích thước khung vượt giới hạn đồng hồ.")
        val frame = L1Probe.frame(3, tx, payload)
        tx = (tx + 1) and 255
        return frame
    }

    private fun receive(timeoutMs: Long): L1Probe.Frame? {
        val result = incoming.poll(timeoutMs.coerceAtLeast(0), TimeUnit.MILLISECONDS) ?: return null
        return result.getOrElse { error ->
            if (error !is IOException || error is L1Probe.InvalidFrame) throw error
            throw SppIoFailure(false, error)
        }
    }

    private fun process(frame: L1Probe.Frame, awaitingInstall: Boolean = false): Reply? {
        if (frame.type == 2) throw L1Probe.SessionEnded()
        if (frame.type != 3) {
            verify(frame.data.isEmpty())
            return null
        }
        val body = frame.data
        verify(body.size >= 2)
        val channel = body[0].toInt() and 255
        if (!frame.free && channel != 7 && channel != 10) {
            if (frame.seq != rx) {
                val ahead = ((frame.seq - rx) and 255) < 128
                send(if (ahead) L1Probe.frame(0, rx) else L1Probe.frame(1, (rx - 1) and 255))
                return null
            }
            try {
                send(L1Probe.frame(1, rx))
            } catch (e: SppIoFailure) {
                // The watch can close immediately after delivering its verdict. Preserve
                // only an in-order encrypted install result, including a rejection.
                if (!awaitingInstall || !authenticated || channel != 1) throw e
                val reply = decode(body)
                if (reply == null || !reply.encrypted || !(reply.matchesResult(false) || reply.matchesResult(true))) throw e
                rx = (rx + 1) and 255
                return reply
            }
            rx = (rx + 1) and 255
        }
        if (channel != 1) return null
        return decode(body)
    }

    private fun decode(body: ByteArray): Reply? {
        val encrypted = body[1].toInt() == 2
        if (!encrypted && (authenticated || body[1].toInt() != 1)) return null
        val fields = body.copyOfRange(2, body.size)
        val clear = if (encrypted) (keys ?: return null).receive(fields) else fields
        val reply = Reply(Fields(clear), encrypted)
        if (reply.type == 22 && reply.id == 1 && authenticated) {
            val op = reply.payload().nested(3).int(1)
            throw WatchFailure("Đồng hồ yêu cầu dừng truyền · mã $op.")
        }
        return reply
    }

    /** Each request has one response selector. A response can arrive before its transport ACK. */
    fun request(type: Int, id: Int, packet: ByteArray): Fields {
        check(authenticated == (type != 1))
        val seq = tx
        val body = if (authenticated) byteArrayOf(1, 2) + checkNotNull(keys).send(packet)
            else byteArrayOf(1, 1) + packet
        val request = data(body)
        send(request)
        val deadline = after(15000)
        var retries = 0
        var acknowledged = false
        while (true) {
            val remaining = left(deadline)
            if (remaining <= 0 && acknowledged && type == 20 && id == 0) throw AppListUnavailable()
            if (remaining <= 0) throw SocketTimeoutException()
            val f = receive(if (acknowledged) remaining else minOf(ackMs.toLong(), remaining))
            if (f == null || f.type == 0 && f.seq == seq) {
                if (f == null && acknowledged && type == 20 && id == 0) throw AppListUnavailable()
                if (acknowledged || ++retries > 2 || left(deadline) <= 0) throw SocketTimeoutException()
                send(request)
                continue
            }
            if (f.type == 1 && f.seq == seq) acknowledged = true
            val reply = process(f) ?: continue
            if (reply.type != type || reply.id != id) continue
            verify(!authenticated || reply.encrypted)
            if (type == 20 && id == 0 && reply.packet.optional(100) == 1) throw AppListUnavailable()
            val payload = reply.payload()
            if (type == 1 && payload.has(3)) {
                throw WatchFailure("Đồng hồ từ chối xác thực · mã ${payload.int(3)}. Giữ nguyên ghép đôi.")
            }
            return payload
        }
    }

    // ADD_NOTIFY has no required application reply. A transport ACK does not imply display.
    fun notice(packet: ByteArray): Boolean {
        check(authenticated)
        if (packet.size + 32 > packetSize) return false
        val seq = tx
        send(data(byteArrayOf(1, 2) + checkNotNull(keys).send(packet)))
        val deadline = after(ackMs)
        while (left(deadline) > 0) {
            val frame = receive(left(deadline)) ?: break
            val reply = process(frame)
            if (reply?.type == 7 && reply.id == 0 && reply.packet.has(100)) return false
            if (frame.seq == seq && frame.type == 1) return true
            // Losing an L1 sequence could disrupt later transfers. End the session on a NACK.
            if (frame.seq == seq && frame.type == 0) throw WatchFailure("Đồng hồ từ chối khung thông báo.")
        }
        throw SocketTimeoutException()
    }

    /** Pump inbound frames and acknowledge them even while the user is choosing a file. */
    fun idle() {
        receive(200)?.let { process(it) }
    }

    private class Pending(val frame: ByteArray) {
        val seq get() = frame[3].toInt() and 255
    }

    private fun Reply.matchesResult(face: Boolean) =
        if (face) type == 4 && id == 5 else type == 20 && id == 2

    fun transfer(slices: MassSlices, progress: (TransferProgress) -> Unit, waiting: () -> Unit): Fields {
        check(authenticated)
        val pending = ArrayDeque<Pending>()
        var sent = 0
        var retries = 0
        var retransmits = 0
        var deadline = 0L
        fun report() = progress(TransferProgress(slices.count, slices.packetSize, slices.offset,
            window, ackMs, sent, sent - pending.size, retransmits))
        report()
        fun resend() {
            if (++retries > 3) {
                if (sent == slices.count) throw SocketTimeoutException()
                throw WatchFailure("Không nhận được xác nhận các phần tệp sau 3 lần gửi lại.")
            }
            retransmits++
            report()
            pending.forEach { send(it.frame) }
            deadline = after(ackMs)
        }
        while (sent < slices.count || pending.isNotEmpty()) {
            // Drain queued ACKs, NACKs or a disconnect before writing another large
            // frame. A slow write may have consumed the timeout with an ACK queued.
            val canSend = sent < slices.count && pending.size < window
            val f = receive(if (canSend) 0L else left(deadline))
            if (f == null) {
                if (!canSend) {
                    resend()
                    continue
                }
                // The Xiaomi MASS channel is specified as raw data, not encrypted protobuf.
                val frame = data(byteArrayOf(2, 1) + slices.next())
                send(frame)
                if (pending.isEmpty()) deadline = after(ackMs)
                pending.addLast(Pending(frame))
                sent++
                report()
                continue
            }
            val reply = process(f, awaitingInstall = sent == slices.count)
            if (reply != null && reply.matchesResult(slices.isFace)) {
                // Some watches deliver the install result before their final cumulative ACK.
                if (slices.isFace) {
                    verify(sent == slices.count, "Kết quả mặt đồng hồ đến trước khi gửi đủ tệp.")
                    return reply.payload().nested(7)
                }
                val result = reply.payload().nested(4)
                verify(sent == slices.count || result.int(1) != 0, "Đồng hồ báo kết quả quá sớm.")
                return result
            }
            if (pending.isEmpty() || (f.type != 0 && f.type != 1)) continue
            // NACK identifies the first missing sequence. ACK covers everything up to its sequence.
            val accepted = ((f.seq - pending.first.seq) and 255) + if (f.type == 1) 1 else 0
            if (accepted > pending.size) continue // old ACK, including across 255 -> 0
            if (accepted > 0) {
                repeat(accepted) { pending.removeFirst() }
                retries = 0
                deadline = after(ackMs)
                report()
            }
            if (f.type == 0 && pending.isNotEmpty()) resend()
        }
        waiting()
        val end = after(60000)
        while (left(end) > 0) {
            val f = receive(left(end)) ?: break
            val reply = process(f, awaitingInstall = true) ?: continue
            if (reply.matchesResult(slices.isFace)) return reply.payload().nested(if (slices.isFace) 7 else 4)
        }
        throw SocketTimeoutException()
    }

    private fun after(ms: Int) = System.nanoTime() + ms * 1_000_000L
    private fun left(deadline: Long) = (deadline - System.nanoTime()) / 1_000_000L

    override fun close() {
        reader.interrupt()
        keys?.close()
        keys = null
        authenticated = false
        incoming.clear()
    }
}
