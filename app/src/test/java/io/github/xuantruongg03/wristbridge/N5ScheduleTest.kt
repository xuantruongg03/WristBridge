package io.github.xuantruongg03.wristbridge

import java.io.File
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class N5ScheduleTest {
    private val plan = N5Schedule(delivery = N5Delivery.ANDROID)
    private fun N5Schedule.at(h: Int, m: Int = 0) = due(LocalTime.of(h, m), 20_000_000L, 0)

    @Test fun intervalAndQuietHours() {
        assertFalse(plan.at(7, 59))
        assertTrue(plan.at(8))
        assertTrue(plan.at(20, 59))
        assertFalse(plan.at(21))
        assertEquals(3_600_000L, plan.intervalMs)
        for (n in listOf(30, 60, 90, 120)) assertTrue(plan.copy(minutes = n).valid)
        assertFalse(plan.copy(minutes = 5).valid)
        assertFalse(plan.copy(startHour = 21).valid)
        assertFalse(plan.copy(endHour = 24).valid)
        assertFalse(plan.copy(startHour = -1).valid)
    }

    @Test fun overnightSchedule() {
        val night = plan.copy(startHour = 22, endHour = 6)
        assertTrue(night.at(22))
        assertTrue(night.at(0))
        assertTrue(night.at(5, 59))
        assertFalse(night.at(6))
        assertFalse(night.at(21, 59))
    }

    @Test fun suppressAdjacentJobWindows() {
        val noon = LocalTime.NOON
        assertFalse(plan.due(noon, 2_000_000, 1_999_000))
        assertFalse(plan.due(noon, 2_000_000, 200_001))
        assertTrue(plan.due(noon, 2_000_000, 200_000))
        assertTrue(plan.due(noon, 2_000_000, 3_000_000))
    }

    @Test fun pinOneWatchEvenIfEnumerationChanges() {
        assertFalse(N5Schedule().valid)
        val token = n5Target("node-watch")
        assertTrue(token.matches(Regex("[0-9a-f]{64}")))
        assertTrue(N5Schedule(target = token).valid)
        assertEquals("node-watch", resolveWatch(token, listOf("node-2", "node-watch", "node-watch")))
        for (ids in listOf(emptyList(), listOf(""), listOf("node-2", "node-3"))) {
            assertThrows(ReminderProblem::class.java) { resolveWatch(token, ids) }
        }
    }

    @Test fun everyCardHasOneShortNoticeAndCyclesByDeck() {
        val book = StudyDeck.read { File("src/main/assets/n5/$it.txt").readLines() }
        for (deck in Deck.entries) {
            val cards = book.cards.filter { it.deck == deck }
            var cursor = 0
            for ((index, card) in cards.withIndex()) {
                val notice = n5Notice(cards, cursor, N5Delivery.ANDROID)
                assertEquals(index, cursor)
                assertEquals("N5 · " + card.front, notice.title)
                assertTrue(notice.message.endsWith(card.answer))
                assertTrue(notice.message.isNotBlank())
                if (card.reading.isNotBlank() && card.reading != card.front) {
                    assertTrue(notice.message.startsWith(card.reading + " · "))
                }
                cursor = notice.next
            }
            assertEquals(0, cursor)
            assertEquals(n5Notice(cards, cards.lastIndex, N5Delivery.ANDROID), n5Notice(cards, -1, N5Delivery.ANDROID))
        }
    }

    @Test fun xmsUsesWordsEvenForOldSchedules() {
        for (deck in Deck.entries) {
            assertEquals(Deck.WORD, N5Schedule(deck = deck).noticeDeck)
            assertEquals(deck, plan.copy(deck = deck).noticeDeck)
        }
    }

    @Test fun directNoticesStartWithTheWordAndKeepReadingAndMeaning() {
        val cards = StudyDeck.read { File("src/main/assets/n5/$it.txt").readLines() }
            .cards.filter { it.deck == Deck.WORD }
        cards.forEachIndexed { i, card ->
            val notice = n5Notice(cards, i, N5Delivery.XMS)
            assertEquals(card.front, notice.title)
            assertTrue(notice.message.contains(card.answer))
            assertEquals((i + 1) % cards.size, notice.next)
            when (card.front) {
                "猫" -> assertEquals("ねこ · mèo 🐱", notice.message)
                "こんにちは" -> assertEquals("xin chào (ban ngày)", notice.message)
            }
        }
    }
}
