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
    // Existing XMS schedules may have stored another deck before 0.6.1.
    val noticeDeck get() = if (delivery == N5Delivery.XMS) Deck.WORD else deck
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

// XMS 1.4 accepts two strings only. Keep the complete meaning before any optional glyph.
private val wordIcons = mapOf(
    "おはようございます" to "☀", "おやすみなさい" to "🌙", "さようなら" to "👋",
    "学校" to "🏫", "本" to "📖", "新聞" to "📰", "鉛筆" to "✏", "手紙" to "✉",
    "家" to "🏠", "電話" to "☎", "鍵" to "🔑", "テレビ" to "📺", "ラジオ" to "📻",
    "パン" to "🍞", "ご飯" to "🍚", "魚" to "🐟", "りんご" to "🍎", "みかん" to "🍊",
    "バナナ" to "🍌", "カレー" to "🍛", "お弁当" to "🍱", "お茶" to "🍵", "コーヒー" to "☕",
    "車" to "🚗", "電車" to "🚃", "新幹線" to "🚄", "バス" to "🚌", "タクシー" to "🚕",
    "自転車" to "🚲", "飛行機" to "✈", "船" to "🚢", "病院" to "🏥", "銀行" to "🏦",
    "晴れ" to "☀", "曇り" to "☁", "雨" to "☔", "雪" to "❄", "桜" to "🌸",
    "犬" to "🐶", "猫" to "🐱", "鳥" to "🐦", "星" to "⭐", "目" to "👀", "耳" to "👂",
    "鼻" to "👃", "薬" to "💊", "眼鏡" to "👓", "音楽" to "🎵", "カメラ" to "📷",
    "ピアノ" to "🎹", "ギター" to "🎸", "サッカー" to "⚽", "野球" to "⚾", "プレゼント" to "🎁"
)

internal fun n5Notice(cards: List<Card>, cursor: Int, delivery: N5Delivery): N5Notice {
    require(cards.isNotEmpty())
    val index = Math.floorMod(cursor, cards.size)
    val card = cards[index]
    val reading = card.reading.takeIf { it.isNotBlank() && it != card.front }
    val body = listOfNotNull(reading, card.answer).joinToString(" · ")
    val next = (index + 1) % cards.size
    if (delivery == N5Delivery.ANDROID) return N5Notice("N5 · ${card.front}", body, next)
    require(card.deck == Deck.WORD)
    val icon = wordIcons[card.front]?.let { " $it" }.orEmpty()
    return N5Notice(card.front, body + icon, next)
}

internal fun n5Target(id: String) = MessageDigest.getInstance("SHA-256")
    .digest(id.toByteArray()).joinToString("") { "%02x".format(it) }

internal data class N5Watch(val token: String, val label: String)
internal class ReminderProblem(val reason: String) : Exception(reason)

// Never silently move a reminder to another connected device.
internal fun resolveWatch(token: String, ids: List<String>): String =
    ids.filter { it.isNotBlank() }.distinct().singleOrNull { n5Target(it) == token }
        ?: throw ReminderProblem("Chưa thấy đồng hồ đã chọn. Kết nối S5 với Mi Fitness rồi tìm lại.")
