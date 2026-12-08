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

class RepeatTest {
    private fun at(s: String) = java.time.LocalDateTime.parse(s)

    @org.junit.Test
    fun `weekly repeat moves to the next occurrence`() {
        val c = Countdown(title = "Yoga", dateTime = "2026-12-01T18:00", repeat = Repeat.WEEKLY)
        org.junit.Assert.assertEquals(at("2026-12-15T18:00"), c.nextOccurrence(at("2026-12-08T18:01")))
        org.junit.Assert.assertEquals(at("2026-12-08T18:00"), c.nextOccurrence(at("2026-12-08T17:00")))
    }

    @org.junit.Test
    fun `monthly repeat on the 31st comes back to the 31st`() {
        val c = Countdown(title = "Rent", dateTime = "2026-01-31T09:00", repeat = Repeat.MONTHLY)
        org.junit.Assert.assertEquals(at("2026-02-28T09:00"), c.nextOccurrence(at("2026-02-10T00:00")))
        org.junit.Assert.assertEquals(at("2026-03-31T09:00"), c.nextOccurrence(at("2026-03-01T00:00")))
    }

    @org.junit.Test
    fun `all-day repeat counts today`() {
        val c = Countdown(title = "Bin day", dateTime = "2026-12-01T00:00", allDay = true, repeat = Repeat.DAILY)
        org.junit.Assert.assertEquals(at("2026-12-08T00:00"), c.nextOccurrence(at("2026-12-08T20:00")))
    }

    @org.junit.Test
    fun `deletion waits a day and never applies to repeats`() {
        val c = Countdown(title = "Dinner", dateTime = "2026-12-08T20:00", deleteWhenPast = true)
        org.junit.Assert.assertFalse(c.isReadyForDeletion(at("2026-12-09T19:59")))
        org.junit.Assert.assertTrue(c.isReadyForDeletion(at("2026-12-09T20:00")))
        org.junit.Assert.assertFalse(c.copy(repeat = Repeat.DAILY).isReadyForDeletion(at("2027-01-01T00:00")))
        org.junit.Assert.assertFalse(c.copy(deleteWhenPast = false).isReadyForDeletion(at("2027-01-01T00:00")))
    }

    @org.junit.Test
    fun `older files read without the new fields`() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
        val c = json.decodeFromString<Countdown>("""{"id":"a","title":"Old","dateTime":"2026-12-25T00:00","allDay":true}""")
        org.junit.Assert.assertEquals(Repeat.NEVER, c.repeat)
        org.junit.Assert.assertFalse(c.deleteWhenPast)
    }
}
