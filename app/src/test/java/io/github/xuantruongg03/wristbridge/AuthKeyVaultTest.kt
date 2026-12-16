package io.github.xuantruongg03.wristbridge

import java.io.IOException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AuthKeyVaultTest {
    @get:Rule val folder = TemporaryFolder()
    private val device = "AA:10:20:30:40:50"
    private val other = "AA:10:20:30:40:51"
    private val testBytes = ByteArray(16) { (it * 17).toByte() }

    // Tests use a real AES-GCM cipher. Only the Android key provider is replaced.
    private class TestKeys : WrappingKeys {
        val keys = mutableMapOf<String, SecretKey>()
        var unavailable = false
        override fun find(alias: String): SecretKey? {
            if (unavailable) throw IOException()
            return keys[alias]
        }

        override fun create(alias: String): SecretKey =
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey().also { keys[alias] = it }

        override fun delete(alias: String) { keys.remove(alias) }
    }

    private val provider = TestKeys()
    private fun vault() = AuthKeyVault(folder.root, provider)
    private fun file() = folder.root.listFiles()!!.single()

    @Test fun acceptsOnlyAnExactHexKeyWithOptionalPrefix() {
        val hex = "00112233445566778899aAbBcCdDeEfF"
        for (value in listOf(hex, "0x$hex", "  0X$hex\n")) {
            assertEquals(32, AuthKeyInput.count(value))
            assertArrayEquals(testBytes, AuthKeyInput.decode(value))
        }
        for (value in listOf("", "0x", hex.drop(1), hex + "0", "0x0x$hex",
            hex.replace('0', '０'), hex.replace('1', ' '), hex.replace('2', 'g'))) {
            assertNull(AuthKeyInput.decode(value))
        }
    }

    @Test fun challengeUsesOnlyTheSelectedDeviceAndAlwaysClearsTheBuffer() {
        vault().save(device, testBytes.copyOf())
        var borrowed: ByteArray? = null
        assertThrows(IOException::class.java) {
            vault().withKey(device) {
                borrowed = it
                assertArrayEquals(testBytes, it)
                throw IOException("connection lost")
            }
        }
        assertArrayEquals(ByteArray(16), borrowed)
        assertThrows(IllegalArgumentException::class.java) { vault().withKey(other) { fail() } }
        assertEquals(KeyStatus.READY, vault().status(device))
    }

    @Test fun survivesReopenWithFreshIvAndNoPlaintext() {
        assertEquals(KeyStatus.EMPTY, vault().status(device))
        val input = testBytes.copyOf()
        vault().save(device, input)
        assertArrayEquals(ByteArray(16), input)
        assertEquals(KeyStatus.READY, vault().status(device.lowercase()))
        assertFalse(file().name.contains(device))
        val first = file().readBytes()
        assertEquals(45, first.size)
        assertFalse(first.toList().windowed(16).contains(testBytes.toList()))
        vault().save(device, testBytes.copyOf())
        assertEquals(1, provider.keys.size)
        assertFalse(first.copyOfRange(1, 13).contentEquals(file().readBytes().copyOfRange(1, 13)))
        assertEquals(KeyStatus.READY, vault().status(device))
    }

    @Test fun corruptionAndLostKeyDoNotSilentlyResetStorage() {
        vault().save(device, testBytes.copyOf())
        val original = file().readBytes()
        for (index in listOf(0, 2, 14, 44)) {
            val damaged = original.copyOf()
            damaged[index] = (damaged[index].toInt() xor 1).toByte()
            file().writeBytes(damaged)
            assertEquals(KeyStatus.UNREADABLE, vault().status(device))
        }
        file().writeBytes(original.take(40).toByteArray())
        assertEquals(KeyStatus.UNREADABLE, vault().status(device))
        file().writeBytes(original)
        provider.keys.clear()
        assertEquals(KeyStatus.UNREADABLE, vault().status(device))
        assertTrue(provider.keys.isEmpty())
        assertArrayEquals(original, file().readBytes())
        vault().delete(device)
        assertEquals(KeyStatus.EMPTY, vault().status(device))
    }

    @Test fun ciphertextIsBoundToTheSelectedDeviceEvenWithTheSameWrappingKey() {
        vault().save(device, testBytes.copyOf())
        val first = file()
        assertEquals(KeyStatus.EMPTY, vault().status(other))
        vault().save(other, ByteArray(16))
        val second = folder.root.listFiles()!!.first { it != first }
        assertEquals(2, provider.keys.size)
        provider.keys[second.name] = provider.keys.getValue(first.name)
        second.writeBytes(first.readBytes())
        assertEquals(KeyStatus.UNREADABLE, vault().status(other))
        assertEquals(KeyStatus.READY, vault().status(device))
        vault().delete(other)
        assertEquals(KeyStatus.READY, vault().status(device))
        assertEquals(KeyStatus.EMPTY, vault().status(other))
        assertEquals(1, provider.keys.size)
        vault().delete(device)
        assertTrue(provider.keys.isEmpty())
        assertTrue(folder.root.listFiles()!!.isEmpty())
    }

    @Test fun failedReplacementPreservesRecordAndClearsInput() {
        vault().save(device, testBytes.copyOf())
        val original = file().readBytes()
        val invalid = ByteArray(17) { 7 }
        assertThrows(IllegalArgumentException::class.java) { vault().save(device, invalid) }
        assertArrayEquals(ByteArray(17), invalid)
        provider.unavailable = true
        val input = ByteArray(16) { 7 }
        assertThrows(IOException::class.java) { vault().save(device, input) }
        assertArrayEquals(ByteArray(16), input)
        provider.unavailable = false
        assertArrayEquals(original, file().readBytes())
        assertEquals(KeyStatus.READY, vault().status(device))
    }
}
