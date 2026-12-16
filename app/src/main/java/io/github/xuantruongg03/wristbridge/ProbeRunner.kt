package io.github.xuantruongg03.wristbridge

import io.github.xuantruongg03.wristbridge.protocol.L1Probe
import java.io.Closeable
import java.io.IOException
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

data class ProbeOptions(
    val mode: ProbeMode = ProbeMode.COMPATIBILITY,
    val seconds: Int = 30,
    val l1: Boolean = false
) {
    init { require(seconds == 30 || seconds == 60) }
}

class UnsupportedVersion : IOException()

// Timeout, cancellation and normal completion can race to close the same socket.
private class Channel(private val link: ProbeLink) : Closeable {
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
    private val open: (String, ProbeMode) -> ProbeLink,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val connectMs: Long = 12_000,
    private val replyMs: Long = 8_000,
    private val secondMs: Long = 1_000
) {
    suspend fun run(
        id: String,
        options: ProbeOptions = ProbeOptions(),
        onVersion: (Int) -> Unit = {},
        onConfig: (L1Probe.Config) -> Unit = {},
        onSecond: (Int) -> Unit = {},
        event: (Phase) -> Unit
    ): Int = withContext(io) {
        event(Phase.PREPARING)
        Channel(open(id, options.mode)).use { channel ->
            event(Phase.OPENING)
            withTimeout(connectMs) { channel.blocking { connect() } }
            event(Phase.CONNECTED)
            val version = withTimeout(replyMs) {
                channel.blocking { exchange { event(Phase.SENT) } }
            }
            onVersion(version)
            if (options.l1) {
                if (version !in 2..3) throw UnsupportedVersion()
                event(Phase.NEGOTIATING)
                onConfig(withTimeout(replyMs) { channel.blocking { negotiate() } })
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
                    channel.blocking { observe(options.l1) }
                    throw java.io.EOFException()
                }
            } finally {
                timer.cancelAndJoin()
            }
            onSecond(options.seconds)
        }
}
