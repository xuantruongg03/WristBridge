package io.github.xuantruongg03.wristbridge

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class StudyDeckTest {
    private val book = StudyDeck.read { File("src/main/assets/n5/$it.txt").readLines() }

    @Test fun allCardsAreUniqueSearchableAndComplete() {
        assertEquals(listOf(650, 60, 60, 142), Deck.entries.map { type -> book.cards.count { it.deck == type } })
        assertEquals(22, book.cards.filter { it.deck == Deck.WORD }.map { it.topic }.distinct().size)
        assertEquals(912, book.index.size)
        for (card in book.cards) {
            assertTrue(card.answer.isNotBlank() && card.front.isNotBlank() && card.topic.isNotBlank())
            if (card.deck == Deck.RULE) {
                val sentence = book.index.getValue("EXAMPLE/" + card.example)
                assertEquals(sentence.answer, card.translation)
                assertEquals(sentence.reading, card.kana)
                assertTrue(card.kana.isNotBlank() && card.note.isNotBlank())
            }
            val answers = book.choices(card)
            assertEquals(4, answers.distinct().size)
            assertEquals(1, answers.count { it == card.answer })
            assertEquals(answers, book.choices(card))
        }
        val library = book.index.getValue("WORD/図書館")
        assertTrue("thu vien" in library.search && "としょかん" in library.search)
        assertEquals("dong ho", searchable("Đồng hồ"))
    }

    @Test fun dailyPrefersOverdueThenAddsMixedNewCards() {
        val data = book.cards.take(11).mapIndexed { i, card -> card.id to Review(due = (11 - i).toLong()) }.toMap()
        assertEquals(book.cards.take(11).reversed().take(10), book.daily(data, 11))
        assertTrue(book.daily(book.cards.associate { it.id to Review(due = 2000) }, 500).isEmpty())
        val batch = book.daily(data, 1)
        assertEquals(10, batch.size)
        assertEquals(book.cards[10], batch.first())
        assertEquals(Deck.entries.toSet(), batch.map { it.deck }.toSet())
        assertTrue(batch.drop(1).none { it.id in data })
        assertEquals(10, book.daily(emptyMap(), 1).distinct().size)
    }

    @Test fun forgettingReturnsInTenMinutesAndEarlyPracticeDoesNotSkipLevels() {
        var r = Review(star = true).grade(false, 123L, 1)
        assertEquals(600123L, r.due)
        for (days in listOf(1, 3, 7, 14, 30, 30)) {
            val before = r.due
            r = r.grade(true, before, 2)
            assertEquals(before + days * 86400000L, r.due)
            assertEquals(r, r.grade(true, before + 10, 2))
            assertEquals(r, Review.decode(r.encode()))
            assertTrue(r.star)
        }
        assertEquals(0, r.grade(false, 12, 3).step)
        assertEquals(Review(), Review.decode("invalid"))
    }
}
