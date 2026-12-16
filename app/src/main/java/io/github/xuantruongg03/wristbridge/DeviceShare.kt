package io.github.xuantruongg03.wristbridge

/** Only accept a device the user explicitly exported with Share QR → Copy.
 * No URL navigation, resolver, file I/O or clipboard access here. Never retain the link.
 */
internal object DeviceShare {
    private val prefixes = listOf(
        "https://oronbox.zxor.org/open?",
        "oronbox://open?",
        "https://astrobox.online/open?"
    )
    private val bondedAddress = Regex("(?:[0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}")
    private val exportAddress = Regex("[0-9A-Fa-f]{12}")
    private val encodedName = Regex("(?:[A-Za-z0-9._~!()*'+-]|%[a-fA-F0-9]{2})++")

    sealed interface Result {
        data object Invalid : Result
        data object DifferentDevice : Result
        data object MissingKey : Result
        class Match(private val bytes: ByteArray) : Result {
            private var consumed = false
            fun take(): ByteArray? {
                if (consumed) return null
                consumed = true
                return bytes
            }

            fun clear() { take()?.fill(0) }
            override fun toString() = "Match(redacted)"
        }
    }

    fun read(link: CharSequence?, selected: String): Result {
        if (link == null || link.length !in 1..2048 || !bondedAddress.matches(selected)) return Result.Invalid
        val prefix = prefixes.firstOrNull { link.startsWith(it) } ?: return Result.Invalid
        var start = prefix.length
        var source = false
        var name = false
        var address: String? = null
        var key: CharSequence? = null
        while (true) {
            val end = link.indexOf('&', start).takeIf { it >= 0 } ?: link.length
            val split = link.indexOf('=', start)
            if (split <= start || split >= end || split - start > 7) return Result.Invalid
            val value = link.subSequence(split + 1, end)
            when (link.subSequence(start, split).toString()) {
                "source" -> {
                    if (source || !value.contentEquals("deviceQr")) return Result.Invalid
                    source = true
                }
                "name" -> {
                    if (name || !encodedName.matches(value)) return Result.Invalid
                    name = true // Display only the local Bluetooth name.
                }
                "mac" -> {
                    if (address != null || !exportAddress.matches(value)) return Result.Invalid
                    address = value.toString()
                }
                "authkey" -> {
                    if (key != null) return Result.Invalid
                    key = value
                }
                else -> return Result.Invalid
            }
            if (end == link.length) break
            start = end + 1
        }
        if (!source || !name || address == null) return Result.Invalid
        if (!address.equals(selected.replace(":", ""), ignoreCase = true)) return Result.DifferentDevice
        val hex = key ?: return Result.MissingKey
        if (hex.isEmpty()) return Result.MissingKey
        if (hex.length != 32) return Result.Invalid
        return AuthKeyInput.decode(hex)?.let { Result.Match(it) } ?: Result.Invalid
    }
}
