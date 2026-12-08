package com.gauthierhien.countdowns

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CountdownTest {
    private val now = LocalDateTime.of(2026, 12, 8, 10, 30)

    private fun at(y: Int, m: Int, d: Int, h: Int = 0, min: Int = 0, allDay: Boolean = false, title: String = "t$y$m$d$h") =
        Countdown.of(title, LocalDateTime.of(y, m, d, h, min), allDay)

    @Test
    fun nextIsTheSoonestUpcoming() {
        val past = at(2026, 1, 1)
        val soon = at(2026, 12, 25)
        val later = at(2027, 6, 1)
        assertEquals(soon, CountdownOrdering.next(listOf(later, past, soon), now))
    }

    @Test
    fun nextFallsBackToMostRecentPast() {
        val old = at(2025, 1, 1)
        val recent = at(2026, 11, 1)
        assertEquals(recent, CountdownOrdering.next(listOf(recent, old), now))
        assertNull(CountdownOrdering.next(emptyList(), now))
    }

    @Test
    fun allDayTodayIsNotPast() {
        val today = at(2026, 12, 8, allDay = true)
        assertEquals(false, CountdownOrdering.isPast(today, now))
        assertEquals(Remaining("Today", "", null), RemainingFormatter.remaining(today, now))
    }

    @Test
    fun listSplitsUpcomingAndPast() {
        val a = at(2026, 1, 1)
        val b = at(2026, 6, 1)
        val c = at(2027, 1, 1)
        assertEquals(listOf(c), CountdownOrdering.upcoming(listOf(a, b, c), now))
        assertEquals(listOf(b, a), CountdownOrdering.past(listOf(a, b, c), now))
    }

    @Test
    fun remainingInDaysHoursMinutes() {
        val target = at(2026, 12, 10, 14, 45)
        assertEquals(Remaining("2", "days", "4 h 15 min"), RemainingFormatter.remaining(target, now))
    }

    @Test
    fun remainingUnderADay() {
        assertEquals(Remaining("1", "hour", "5 min"), RemainingFormatter.remaining(at(2026, 12, 8, 11, 35), now))
        assertEquals(Remaining("20", "minutes", null), RemainingFormatter.remaining(at(2026, 12, 8, 10, 50), now))
    }

    @Test
    fun pastIsSaidAgo() {
        assertEquals(Remaining("3", "days ago", null), RemainingFormatter.remaining(at(2026, 12, 5, allDay = true), now))
    }
}
