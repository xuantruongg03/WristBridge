package io.github.xuantruongg03.wristbridge.protocol

import org.bouncycastle.crypto.engines.AESEngine
import org.bouncycastle.crypto.modes.CCMBlockCipher
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.KeyParameter
import java.io.Closeable
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

internal fun hmac(key: ByteArray, vararg parts: ByteArray): ByteArray =
    Mac.getInstance("HmacSHA256").run {
        init(SecretKeySpec(key, "HmacSHA256"))
        parts.forEach { update(it) }
        doFinal()
    }

// Xiaomi SPP v2/v3 specifies this IV and cipher per command. This is not
// generic transport security: use only for Xiaomi's paired-device protocol.
internal fun ctr(key: ByteArray, input: ByteArray): ByteArray =
    Cipher.getInstance("AES/CTR/NoPadding").run {
        init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(key))
        doFinal(input)
    }

internal class SessionKeys private constructor(
    private val rx: ByteArray,
    private val tx: ByteArray,
    private val nonce: ByteArray
) : Closeable {
    fun receive(input: ByteArray) = ctr(rx, input)
    fun send(input: ByteArray) = ctr(tx, input)

    fun confirmation(phone: ByteArray, watch: ByteArray): ByteArray {
        val identity = encode {
            number(1, 0) // Android
            text(3, "WristBridge")
            number(4, 224)
        }
        val ccm = CCMBlockCipher.newInstance(AESEngine.newInstance())
        ccm.init(true, AEADParameters(KeyParameter(tx), 32, nonce))
        val wrapped = ByteArray(ccm.getOutputSize(identity.size))
        val count = ccm.processBytes(identity, 0, identity.size, wrapped, 0)
        ccm.doFinal(wrapped, count)
        return command(1, 27) {
            nested(32) {
                bytes(1, hmac(tx, phone, watch))
                bytes(2, wrapped)
            }
        }
    }

    override fun close() {
        rx.fill(0)
        tx.fill(0)
        nonce.fill(0)
    }

    companion object {
        fun derive(secret: ByteArray, phone: ByteArray, watch: ByteArray, proof: ByteArray): SessionKeys {
            verify(secret.size == 16 && phone.size == 16 && watch.size == 16 && proof.size == 32)
            val info = "miwear-auth".toByteArray()
            val prk = hmac(phone + watch, secret)
            val first = hmac(prk, info, byteArrayOf(1))
            val second = hmac(prk, first, info, byteArrayOf(2))
            val rx = first.copyOfRange(0, 16)
            val expected = hmac(rx, watch, phone)
            try {
                if (!MessageDigest.isEqual(proof, expected)) {
                    rx.fill(0)
                    throw WatchFailure("Xác minh đồng hồ thất bại. Kiểm tra AuthKey của đúng thiết bị.")
                }
                return SessionKeys(rx, first.copyOfRange(16, 32), second.copyOfRange(4, 8).copyOf(12))
            } finally {
                listOf(prk, first, second, expected).forEach { it.fill(0) }
            }
        }
    }
}
