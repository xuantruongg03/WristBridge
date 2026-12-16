package io.github.xuantruongg03.wristbridge.protocol

/** Bluetooth names are hints only. The user chooses the actual bonded device. */
object WatchProfile {
    private val s5 = Regex("""^(?:xiaomi\s+)?watch\s+s5(?:\s+46\s*mm)?(?:\s+[a-f0-9]{4})?$""", RegexOption.IGNORE_CASE)

    fun isS5(name: String): Boolean = s5.matches(name.trim())
}
