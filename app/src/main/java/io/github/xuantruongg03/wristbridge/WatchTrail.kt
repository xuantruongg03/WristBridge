package io.github.xuantruongg03.wristbridge

import org.json.JSONObject

/** WristKit sends integer microdegrees in bounded chunks. No coordinates go in a receipt or log. */
internal class WatchTrail private constructor(
    private val id: String, private val session: Long, private val part: Int, val points: List<Fix>
) {
    fun receipt(saved: Boolean) = JSONObject().put("v", 1).put("type","wristkit.trail.ack")
        .put("id", id).put("session", session).put("part", part).put("ok", saved).toString().toByteArray()

    companion object {
        private val serial = Regex("[0-9]{13}-[0-9]{1,10}")
        private fun integer(value: Any): Long = when (value) {
            is Long -> value
            is Int -> value.toLong()
            else -> error("Expected integer")
        }

        fun parse(bytes: ByteArray, now: Long): WatchTrail? = runCatching {
            require(bytes.size in 1..1024)
            val json = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
            require(json.get("v") == 1 && json.get("type") == "wristkit.trail.put")
            val id = json.get("id") as String
            require(serial.matches(id))
            val session = integer(json.get("session"))
            val part = integer(json.get("part"))
            require(session in 1577836800000L..now + 300_000L && part in 0L..299L)
            val rows = json.getJSONArray("points")
            require(rows.length() in 1..12)
            var previous = session - 1
            val fixes = List(rows.length()) { index ->
                val row = rows.getJSONArray(index)
                require(row.length() == 4)
                val at = integer(row.get(0))
                require(at > previous && at <= now + 300_000L)
                previous = at
                val point = Position(integer(row.get(1)) / 1e6, integer(row.get(2)) / 1e6)
                Fix(at, point, integer(row.get(3)).toFloat(), session, FixSource.WATCH).also { require(it.valid) }
            }
            WatchTrail(id, session, part.toInt(), fixes)
        }.getOrNull()
    }
}
