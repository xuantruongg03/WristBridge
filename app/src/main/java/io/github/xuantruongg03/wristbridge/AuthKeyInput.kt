package io.github.xuantruongg03.wristbridge

/** Only a key explicitly typed/pasted into the secure field. Never scans arbitrary text. */
internal object AuthKeyInput {
    private fun nibble(c: Char): Int = when (c) {
        in '0'..'9' -> c - '0'
        in 'a'..'f' -> c - 'a' + 10
        in 'A'..'F' -> c - 'A' + 10
        else -> -1
    }

    // Scan without allocating a plaintext byte array until the user confirms.
    fun length(text: String): Int {
        val value = text.trim()
        var count = 0
        var separator = false
        val start = if (value.startsWith("0x", ignoreCase = true)) 2 else 0
        for (i in start until value.length) {
            val c = value[i]
            if (c == ' ' || c == ':' || c == '-') {
                if (separator || count == 0 || count % 2 != 0) return -1
                separator = true
            } else {
                if (nibble(c) < 0) return -1
                separator = false
                count++
            }
        }
        return if (separator) -1 else count
    }

    /** Caller takes ownership and must wipe after use, even on cancellation. */
    fun decode(text: String): ByteArray? {
        if (length(text) != 32) return null
        val value = text.trim()
        val start = if (value.startsWith("0x", ignoreCase = true)) 2 else 0
        val result = ByteArray(16)
        var pos = 0
        var high = -1
        for (i in start until value.length) {
            val n = nibble(value[i])
            if (n < 0) continue
            if (high < 0) high = n else {
                result[pos++] = (high * 16 + n).toByte()
                high = -1
            }
        }
        return result
    }
}

internal fun ProbeState.canEditKey(id: String): Boolean =
    !locked && devices?.access == Access.READY && selected?.id == id && keyStatus != KeyStatus.CHECKING

// A replacement is not proof of authentication. Drop only the previous authentication
// failure. Preserve an interrupted transfer's warning and the file the user selected.
internal fun ProbeState.afterKeyChange(id: String, status: KeyStatus, problem: String?): ProbeState {
    if (selection != id) return this
    val clearProbe = problem == null && (session == null && failedStage !in PairedConnection.installing)
    val next = if (clearProbe) withFitness(fitness).copy(apps = emptyList()) else this
    return next.copy(keyBusy = false, keyStatus = status, keyError = problem)
}
