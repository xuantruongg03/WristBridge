package io.github.xuantruongg03.wristbridge

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.KeyStore
import java.security.MessageDigest
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal object AuthKeyInput {
    private fun digit(c: Char) = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }

    // Do not make another immutable String containing the key.
    private fun digits(text: CharSequence): IntRange {
        var start = 0
        var end = text.length
        while (start < end && text[start].isWhitespace()) start++
        while (end > start && text[end - 1].isWhitespace()) end--
        if (end - start >= 2 && text[start] == '0' &&
            (text[start + 1] == 'x' || text[start + 1] == 'X')
        ) start += 2
        return start until end
    }

    fun count(text: CharSequence): Int {
        val range = digits(text)
        if (range.any { digit(text[it]) < 0 }) return -1
        return range.last - range.first + 1
    }

    fun decode(text: CharSequence): ByteArray? {
        if (count(text) != 32) return null
        val start = digits(text).first
        return ByteArray(16) { i ->
            val pos = start + i * 2
            (digit(text[pos]) * 16 + digit(text[pos + 1])).toByte()
        }
    }
}

enum class KeyStatus { CHECKING, EMPTY, READY, UNREADABLE }

internal interface WrappingKeys {
    fun find(alias: String): SecretKey?
    fun create(alias: String): SecretKey
    fun delete(alias: String)
}

internal class AndroidWrappingKeys : WrappingKeys {
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    override fun find(alias: String) = store().getKey(alias, null) as? SecretKey

    override fun create(alias: String): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(spec) }.generateKey()
    }

    override fun delete(alias: String) = store().deleteEntry(alias)
}

/** Version 1 record: version byte, 12-byte random IV, 16 encrypted bytes, 16-byte GCM tag. */
internal class AuthKeyVault(private val directory: File, private val keys: WrappingKeys) {
    private fun alias(id: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(id.uppercase(Locale.ROOT).toByteArray())
        return "wb.v1." + hash.joinToString("") { "%02x".format(it) }
    }

    private fun decrypt(alias: String, key: SecretKey, record: ByteArray): ByteArray {
        require(record.size == 45 && record[0] == 1.toByte())
        return Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, record, 1, 12))
            updateAAD(alias.toByteArray())
            doFinal(record, 13, 32)
        }
    }

    // The connection borrows a temporary plaintext buffer only for the challenge.
    fun <T> withKey(id: String, use: (ByteArray) -> T): T {
        val name = alias(id)
        val file = File(directory, name)
        require(file.length() == 45L)
        val clear = decrypt(name, checkNotNull(keys.find(name)), file.readBytes())
        return try {
            check(clear.size == 16)
            use(clear)
        } finally {
            clear.fill(0)
        }
    }

    // A file alone is insufficient evidence of a usable key. Never regenerate on read.
    fun status(id: String): KeyStatus {
        return try {
            if (!File(directory, alias(id)).exists()) return KeyStatus.EMPTY
            withKey(id) { KeyStatus.READY }
        } catch (_: Exception) {
            KeyStatus.UNREADABLE
        }
    }

    /** Takes ownership of the input, including on failure. Only ciphertext goes to disk. */
    fun save(id: String, input: ByteArray) {
        try {
            require(input.size == 16)
            val name = alias(id)
            val key = keys.find(name) ?: keys.create(name)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            cipher.updateAAD(name.toByteArray())
            val encrypted = cipher.doFinal(input)
            check(cipher.iv.size == 12)
            val record = byteArrayOf(1) + cipher.iv + encrypted
            val clear = decrypt(name, key, record)
            try {
                check(MessageDigest.isEqual(input, clear))
            } finally {
                clear.fill(0)
            }
            val temp = File.createTempFile("wb-", ".tmp", directory)
            try {
                FileOutputStream(temp).use { it.write(record); it.fd.sync() }
                Files.move(temp.toPath(), File(directory, name).toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } finally {
                temp.delete()
            }
        } finally {
            input.fill(0)
        }
    }

    fun delete(id: String) {
        val name = alias(id)
        keys.delete(name)
        Files.deleteIfExists(File(directory, name).toPath())
    }
}
