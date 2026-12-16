package io.github.xuantruongg03.wristbridge

import java.io.Closeable
import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

enum class Phase { PREPARING, OPENING, CONNECTED, SENT, NEGOTIATING, HOLDING }

data class ProbeOptions(val seconds: Int = 30) {
    init { require(seconds == 30 || seconds == 60) }
}

// Timeout, cancellation and normal completion can race to close the same socket.
internal class Channel(private val link: ProbeLink) : Closeable {
    private val closed = AtomicBoolean()

    override fun close() {
        if (closed.compareAndSet(false, true)) link.close()
    }

    // Bluetooth reads cannot be interrupted by cancelling the coroutine alone.
    suspend fun <T> blocking(operation: ProbeLink.() -> T): T =
        suspendCancellableCoroutine { pending ->
            pending.invokeOnCancellation { runCatching { close() } }
            if (pending.isActive) {
                try {
                    pending.resume(link.operation())
                } catch (error: Exception) {
                    pending.resumeWithException(error)
                }
            }
        }
}

class ProbeRunner(
    private val open: (String) -> ProbeLink,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val connectMs: Long = 12_000,
    private val replyMs: Long = 8_000,
    private val secondMs: Long = 1_000
) {
    suspend fun run(
        id: String,
        options: ProbeOptions = ProbeOptions(),
        onVersion: (Int) -> Unit = {},
        onSecond: (Int) -> Unit = {},
        onL1: ((L1Probe.Config) -> Unit)? = null,
        event: (Phase) -> Unit
    ): Int = withContext(io) {
        event(Phase.PREPARING)
        Channel(open(id)).use { channel ->
            event(Phase.OPENING)
            withTimeout(connectMs) { channel.blocking { connect() } }
            event(Phase.CONNECTED)
            val version = withTimeout(replyMs) {
                channel.blocking { exchange { event(Phase.SENT) } }
            }
            onVersion(version)

            // A successful diagnostic ends after a valid config, before authentication or app commands.
            if (onL1 != null) {
                event(Phase.NEGOTIATING)
                if (version !in 2..3) throw L1Probe.InvalidFrame()
                val config = withTimeout(replyMs) {
                    channel.blocking { (this as L1Link).negotiateL1() }
                }
                onL1(config)
                return@withContext version
            }

            // Keep this socket and its stream until the entire operation is finished.
            event(Phase.HOLDING)
            observe(channel, options, onSecond)
            version
        }
    }

    private suspend fun observe(channel: Channel, options: ProbeOptions, onSecond: (Int) -> Unit) =
        coroutineScope {
            val timer = launch {
                for (i in 1 until options.seconds) {
                    delay(secondMs)
                    onSecond(i)
                }
            }
            try {
                // Only our own observation deadline is normal. EOF, I/O errors, outer
                // cancellation and setup timeouts must never count as holding the channel.
                withTimeoutOrNull<Unit>(options.seconds * secondMs) {
                    channel.blocking { observe() }
                    throw java.io.EOFException()
                }
            } finally {
                timer.cancelAndJoin()
            }
            onSecond(options.seconds)
        }
}
