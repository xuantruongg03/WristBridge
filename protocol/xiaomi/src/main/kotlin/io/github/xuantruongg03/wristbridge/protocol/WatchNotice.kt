package io.github.xuantruongg03.wristbridge.protocol

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A one-way ADD_NOTIFY message. No reply actions, phone numbers or Android notification keys. */
class WatchNotice(
    val uid: Int, val pkg: String, val label: String,
    val title: String, val body: String, val posted: Long
) {
    internal fun encodePacket(): ByteArray {
        require(uid > 0 && pkg.length in 1..255 && label.length <= 64 && title.length <= 96 && body.length <= 280)
        val stamp = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT)
            .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(posted))
        return command(7, 0) {
            nested(1) {
                text(1, pkg)
                text(2, label)
                text(3, title)
                text(4, "")
                text(5, body)
                text(6, stamp)
                number(7, uid.toLong())
                text(9, pkg)
                text(10, "")
                number(11, 0)
                text(12, "wb-$uid")
                number(13, 0)
            }
        }
    }
}
