package io.github.xuantruongg03.wristbridge

import java.text.Normalizer
import java.time.LocalDate
import java.util.Locale
import kotlin.random.Random

internal enum class Deck(val title: String) {
    WORD("Từ vựng"), EXAMPLE("Câu mẫu"), RULE("Ngữ pháp"), KANA("Bảng chữ")
}

internal fun searchable(value: String) = Normalizer.normalize(
    value.trim().lowercase(Locale.ROOT).replace('đ', 'd'), Normalizer.Form.NFD
).filterNot { it in '\u0300'..'\u036f' }

internal data class Card(
    val deck: Deck, val topic: String, val front: String, val reading: String,
    val answer: String, val note: String = "", val example: String = "",
    val kana: String = "", val translation: String = ""
) {
    // Stable across reordering, including the two meanings of いる (いる and 要る).
    val id = "${deck.name}/$front"
    val search = searchable(listOf(topic, front, reading, answer, example, kana, translation).joinToString(" "))
}

internal data class Review(val step: Int = 0, val due: Long = 0, val day: Long = -1, val star: Boolean = false) {
    fun grade(correct: Boolean, now: Long, today: Long = LocalDate.now().toEpochDay()): Review {
        // Early practice must not repeatedly advance the same card in one session.
        if (correct && step > 0 && now < due) return copy(day = today)
        val next = if (correct) (step + 1).coerceAtMost(5) else 0
        val wait = if (next == 0) 600_000L else longArrayOf(0, 1, 3, 7, 14, 30)[next] * 86400000L
        return Review(next, now + wait, today, star)
    }
    fun encode() = "$step,$due,$day,$star"
    companion object {
        fun decode(text: String): Review = runCatching {
            val v = text.split(',')
            Review(v[0].toInt().coerceIn(0, 5), v[1].toLong(), v[2].toLong(), v[3].toBoolean())
        }.getOrDefault(Review())
    }
}

internal class StudyDeck(val cards: List<Card>) {
    val index = cards.associateBy { it.id }
    private val groups = cards.groupBy { it.deck }
    init { require(index.size == cards.size) }

    fun daily(progress: Map<String, Review>, now: Long): List<Card> {
        val due = cards.filter { (progress[it.id]?.due ?: 0) in 1..now }.sortedBy { progress[it.id]?.due }
        if (due.size >= 10) return due.take(10)
        val fresh = groups.mapValues { (_, deck) -> deck.filter { (progress[it.id]?.due ?: 0) == 0L }.iterator() }
        val result = due.toMutableList()
        val order = listOf(Deck.WORD, Deck.WORD, Deck.KANA, Deck.RULE, Deck.WORD, Deck.WORD,
            Deck.KANA, Deck.EXAMPLE, Deck.WORD, Deck.WORD)
        while (result.size < 10) {
            val before = result.size
            for (type in order) {
                val group = fresh[type] ?: continue
                if (group.hasNext()) result.add(group.next())
                if (result.size == 10) break
            }
            if (before == result.size) break
        }
        return result
    }

    fun choices(card: Card): List<String> {
        val random = Random(card.id.hashCode())
        val others = groups.getValue(card.deck).map { it.answer }.distinct().filterNot { it == card.answer }
        return (others.shuffled(random).take(3) + card.answer).shuffled(random)
    }

    companion object {
        fun read(lines: (String) -> List<String>): StudyDeck {
            val out = mutableListOf<Card>()
            fun parse(file: String, size: Int, block: (String, List<String>) -> Unit) {
                var topic = ""
                for (line in lines(file)) {
                    if (line.startsWith('#')) topic = line.drop(1)
                    else if (line.isNotBlank()) {
                        val v = line.split('|')
                        require(v.size == size)
                        block(topic, v)
                    }
                }
            }
            parse("words", 3) { topic, v -> out.add(Card(Deck.WORD, topic, v[0], v[1], v[2])) }
            parse("grammar", 6) { topic, v ->
                out.add(Card(Deck.RULE, topic, v[0], "", v[1], v[2], v[3], v[4], v[5]))
                out.add(Card(Deck.EXAMPLE, topic, v[3], v[4], v[5], v[0] + " · " + v[2]))
            }
            for (i in 0..1) parse("kana", 3) { _, v ->
                val sound = when (v[i]) {
                    "を", "ヲ" -> "wo (thường đọc o)"
                    else -> v[2]
                }
                out.add(Card(Deck.KANA, if (i == 0) "Hiragana" else "Katakana", v[i], "", sound,
                    "Hiragana  ${v[0]}     Katakana  ${v[1]}"))
            }
            return StudyDeck(out)
        }
    }
}
