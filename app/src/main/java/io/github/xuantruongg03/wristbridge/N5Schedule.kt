package io.github.xuantruongg03.wristbridge

import java.security.MessageDigest
import java.time.LocalTime

internal enum class N5Delivery { XMS, ANDROID }

internal data class N5Schedule(
    val minutes: Int = 60,
    val startHour: Int = 8,
    val endHour: Int = 21,
    val deck: Deck = Deck.WORD,
    val delivery: N5Delivery = N5Delivery.XMS,
    val target: String = ""
) {
    val intervalMs get() = minutes * 60_000L
    val valid get() = minutes in intervals && startHour in 0..23 && endHour in 0..23 && startHour != endHour &&
        (delivery == N5Delivery.ANDROID || target.isNotBlank())

    fun due(local: LocalTime, now: Long, last: Long): Boolean {
        val inHours = if (startHour < endHour) local.hour in startHour until endHour else local.hour >= startHour || local.hour < endHour
        // Periodic jobs can run at the boundary of adjacent flex windows. Avoid
        // two back-to-back notices, and tolerate a wall clock correction.
        return valid && inHours && (last <= 0 || now < last || now - last >= intervalMs / 2)
    }

    companion object {
        val intervals = listOf(30, 60, 90, 120)
    }
}

internal data class N5Notice(val title: String, val message: String, val next: Int)

internal fun n5Notice(cards: List<Card>, cursor: Int): N5Notice {
    require(cards.isNotEmpty())
    val index = Math.floorMod(cursor, cards.size)
    val card = cards[index]
    val reading = card.reading.takeIf { it.isNotBlank() && it != card.front }
    val body = listOfNotNull(reading, card.answer).joinToString(" · ")
    return N5Notice("N5 · ${card.front}", body, (index + 1) % cards.size)
}

internal fun n5Target(id: String) = MessageDigest.getInstance("SHA-256")
    .digest(id.toByteArray()).joinToString("") { "%02x".format(it) }

internal data class N5Watch(val token: String, val label: String)
internal class ReminderProblem(val reason: String) : Exception(reason)

// Never silently move a reminder to another connected device.
internal fun resolveWatch(token: String, ids: List<String>): String =
    ids.filter { it.isNotBlank() }.distinct().singleOrNull { n5Target(it) == token }
        ?: throw ReminderProblem("Chưa thấy đồng hồ đã chọn. Kết nối S5 với Mi Fitness rồi tìm lại.")
