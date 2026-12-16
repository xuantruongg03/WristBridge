package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test

class DeviceShareTest {
    private val selected = "12:34:56:78:AB:01"
    private val origin = "https://oronbox.zxor.org/open?"
    private val data = "source=deviceQr&name=Xiaomi+Watch+S5+%2846mm%29&mac=12345678ab01"
    private val hex = "00112233445566778899aabbccddeeff"
    private val query = "$data&authkey=$hex"
    private val link = origin + query

    @Test fun exportedFormatsAreSingleUseAndRedacted() {
        for (prefix in listOf(origin, "oronbox://open?", "https://astrobox.online/open?")) {
            val parsed = DeviceShare.read(StringBuilder(prefix + query), selected) as DeviceShare.Result.Match
            assertFalse(parsed.toString().contains(hex))
            assertFalse(parsed.toString().contains("12345678"))
            val key = parsed.take()
            assertArrayEquals(ByteArray(16) { (it * 17).toByte() }, key)
            assertNull(parsed.take())
            parsed.clear()
            assertEquals(17, key!![1].toInt()) // Ownership transferred to the vault.
            key.fill(0)
        }
    }

    @Test fun cancelDiscardsUnconfirmedKey() {
        val parsed = DeviceShare.read(origin + "authkey=$hex&$data", selected) as DeviceShare.Result.Match
        parsed.clear()
        assertNull(parsed.take())
    }

    @Test fun fullBluetoothAddressIsRequiredEvenWithSameNameAndSuffix() {
        assertSame(DeviceShare.Result.DifferentDevice, DeviceShare.read(link, "12:34:00:78:AB:01"))
        assertSame(DeviceShare.Result.Invalid, DeviceShare.read(link, "XX:XX:XX:XX:AB:01"))
        assertSame(DeviceShare.Result.Invalid, DeviceShare.read(link.replace("12345678", ""), selected))
        assertSame(DeviceShare.Result.Invalid, DeviceShare.read(link.replace("12345678", "1234567Ｋ"), selected))
    }

    @Test fun exportMayOmitTheKey() {
        assertSame(DeviceShare.Result.MissingKey, DeviceShare.read(origin + data, selected))
        assertSame(DeviceShare.Result.MissingKey, DeviceShare.read("$origin$data&authkey=", selected))
    }

    @Test fun rejectsUnknownSourcesAmbiguousFieldsAndMalformedLinks() {
        val invalid = listOf(
            null, "", query, hex, "https://evil.invalid/open?$query",
            link.replace("org/", "org@evil.invalid/"), link.replace("https:", "http:"),
            link.replace("open?", "open/../open?"), link.replace("deviceQr", "login"),
            link.replace("source=deviceQr&", ""), link.replace("name=", "n%61me="),
            link.replace("%28", "%2Z"), link.replace("Xiaomi", "<script>"),
            "$link&source=deviceQr", "$link&name=a", "$link&mac=12345678ab01",
            "$link&addr=12345678ab01", "$link&authkey=$hex", "$link&", "$link#hidden", "$link\n",
            link.dropLast(1), link + "0", link.replace(hex, "0x$hex"),
            link.replace(hex, "Ｇ" + hex.drop(1)), link.replace(hex, " " + hex.drop(1)),
            link.replace("Xiaomi", "A".repeat(2049))
        )
        invalid.forEachIndexed { i, input ->
            assertSame("case $i", DeviceShare.Result.Invalid, DeviceShare.read(input, selected))
        }
    }
}
