package io.github.xuantruongg03.wristbridge.protocol

import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A paired test peer. No credential or capture from a real device is used. */
class SimulatedWatch : OutputStream() {
    val input = PipedInputStream(131072)
    private val out = PipedOutputStream(input)
    private var remoteSeq = 0
    private val random = ByteArray(16) { (it + 32).toByte() }
    private lateinit var readKey: ByteArray
    private lateinit var writeKey: ByteArray
    var allow = true
    internal val notices = mutableListOf<Fields>()
    var badProof = false
    var massIdMismatch = false
    var face = false
    var expectedFace = "562081726"
    var previousFace: String? = null
    var faceAlreadyInstalled = false
    var faceWrongId = false
    var faceOldStatus = false
    var systemApps = false
    var nackOnce = false
    var reject = 0
    var resultCode = 0
    var resultPackage = "org.example.wrist"
    var offset = 0
    var packetSize = 2048
    var sliceBytes = 128
    var dropBeforeAck = false
    var failWriteAt = 0
    var largestWrite = 0
    val attempts = mutableListOf<Int>()
    private val assembled = ByteArrayOutputStream()
    var earlyResult = false
    var bareResult = false
    var listedVersion = 9L
    var lostResult = false
    var failVerdictAck = false
    private var sentVerdict = false
    var installCount = 0
    var partCount = 0
    var verified = false
    var expectVersion = 9L
    val payload = ByteArrayOutputStream()
    val commands = mutableListOf<Pair<Int, Int>>()

    override fun write(b: Int) = error("Expected byte array writes")

    private fun frame(type: Int, seq: Int, raw: ByteArray = byteArrayOf()) {
        out.write(L1Probe.frame(type, seq, raw))
        out.flush()
    }

    private fun respond(packet: ByteArray, encrypted: Boolean) {
        val data = if (encrypted) byteArrayOf(1, 2) + ctr(writeKey, packet) else byteArrayOf(1, 1) + packet
        frame(3, remoteSeq++ and 255, data)
    }

    override fun write(bytes: ByteArray, off: Int, len: Int) {
        largestWrite = maxOf(largestWrite, len)
        if (failWriteAt > 0 && assembled.size() >= failWriteAt) throw java.io.IOException("broken pipe")
        assembled.write(bytes, off, len)
    }

    override fun flush() {
        val bytes = assembled.toByteArray()
        assembled.reset()
        if (bytes.isEmpty()) return
        if (bytes[0] == 0xba.toByte()) {
            out.write(byteArrayOf(0xba.toByte(), 0xdc.toByte(), 0xfe.toByte(), 0, 0x80.toByte(), 4, 0, 1, 1, 0, 3, 0xef.toByte()))
            out.flush()
            return
        }
        val stream = DataInputStream(bytes.inputStream())
        val f = L1Probe.read(stream)
        check(stream.available() == 0)
        if (f.type == 1) {
            if (sentVerdict && failVerdictAck) throw java.io.IOException("closed")
            return
        }
        if (f.type == 2) {
            check(f.data[0].toInt() == 1)
            frame(2, 0, byteArrayOf(2, 2, 2, 0, packetSize.toByte(), (packetSize ushr 8).toByte(),
                3, 2, 0, 3, 0, 4, 2, 0, -48, 7))
            return
        }
        check(f.type == 3)
        val raw = f.data
        if (raw[0].toInt() == 2) {
            check(verified && installCount > 0 && raw[1].toInt() == 1 && raw.size <= minOf(packetSize, sliceBytes))
            val b = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val count = b.getShort(2).toInt() and 65535
            val index = b.getShort(4).toInt() and 65535
            attempts += index
            if (index == 2 && nackOnce) {
                nackOnce = false
                frame(0, f.seq)
                return
            }
            if (index != partCount + 1) return
            partCount++
            payload.write(raw, 6, raw.size - 6)
            if (index == 3 && dropBeforeAck) {
                out.close()
                return
            }
            if (index == count && lostResult) {
                frame(1, f.seq)
                out.close()
                return
            }
            if (if (index == count) !earlyResult else index % 3 == 0) frame(1, f.seq)
            sentVerdict = index == count
            if (sentVerdict && face) respond(command(4, 5) {
                nested(7) {
                    text(1, if (faceWrongId) previousFace ?: "different" else expectedFace)
                    number(2, resultCode.toLong())
                }
            }, true) else if (sentVerdict) respond(command(20, 2) {
                nested(4) {
                    number(1, resultCode.toLong())
                    if (!bareResult) text(2, resultPackage)
                }
            }, true)
            return
        }
        check(raw[0].toInt() == 1)
        val enc = raw[1].toInt() == 2
        val body = raw.copyOfRange(2, raw.size)
        val p = Fields(if (enc) ctr(readKey, body) else body)
        val type = p.int(1)
        val id = p.int(2)
        check(type == 1 && !enc || type != 1 && enc && verified)
        commands.add(type to id)
        frame(1, f.seq)
        when (type to id) {
            7 to 0 -> notices.add(p.nested(9).nested(1))
            1 to 26 -> {
                val phone = p.nested(3).nested(30).bytes(1)
                val seed = hmac(phone + random, ByteArray(16) { it.toByte() })
                val first = hmac(seed, "miwear-auth".toByteArray(), byteArrayOf(1))
                writeKey = first.copyOfRange(0, 16)
                readKey = first.copyOfRange(16, 32)
                val proof = hmac(writeKey, random, phone)
                if (badProof) proof[0]++
                respond(command(1, 26) { nested(31) { bytes(1, random); bytes(2, proof) } }, false)
            }
            1 to 27 -> {
                val confirm = p.nested(3).nested(32)
                check(confirm.bytes(1).size == 32 && confirm.bytes(2).size > 8)
                verified = allow
                respond(command(1, 27) { nested(33) { number(1, if (allow) 1 else 0) } }, false)
            }
            20 to 0 -> {
                if (systemApps) {
                    respond(encode { number(1, 20); number(2, 0); number(100, 1) }, true)
                } else respond(command(20, 0) {
                    nested(1) {
                        nested(1) { text(1, "org.test.clock"); number(3, 5); text(5, "Clock") }
                        if (partCount > 0) nested(1) {
                            text(1, resultPackage); number(3, listedVersion); text(5, "Wrist Test")
                        }
                    }
                }, true)
            }
            2 to 29 -> respond(command(2, 29) {
                nested(10) { nested(1) { text(1, "org.test.clock"); text(2, "Clock"); number(3, 1) } }
            }, true)
            4 to 0 -> respond(command(4, 0) {
                nested(1) {
                    nested(1) { text(1, "factory"); number(3, 1) }
                    previousFace?.let { previous -> nested(1) { text(1, previous) } }
                    if (faceAlreadyInstalled) nested(1) { text(1, expectedFace) }
                }
            }, true)
            4 to 4 -> {
                val info = p.nested(6).nested(6)
                check(face && info.text(1) == expectedFace && info.int(2) > 0 && info.int(3) == 65536)
                installCount++
                respond(command(4, 4) {
                    if (faceOldStatus) number(5, reject.toLong())
                    else nested(9) { text(1, info.text(1)); number(2, reject.toLong()); number(4, 256) }
                }, true)
            }
            20 to 1 -> {
                val app = p.nested(22).nested(2)
                check(app.text(1) == "org.example.wrist" && app.number(2) == expectVersion && app.int(3) > 0)
                installCount++
                respond(command(20, 1) { nested(3) { number(1, reject.toLong()) } }, true)
            }
            22 to 0 -> {
                val req = p.nested(24).nested(1)
                check(req.int(1) == if (face) 16 else 64)
                val hash = req.bytes(2)
                if (massIdMismatch) hash[0]++
                respond(command(22, 0) {
                    nested(2) { bytes(1, hash); number(2, 0); number(4, offset.toLong()); number(5, sliceBytes.toLong()) }
                }, true)
            }
            else -> error("Unexpected command")
        }
    }

    override fun close() {
        input.close()
        out.close()
    }
}
