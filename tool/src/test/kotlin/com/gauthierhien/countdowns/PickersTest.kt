package com.gauthierhien.countdowns

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PickersTest {
    @Test
    fun `December 2026 starts on Tuesday like Calendar`() {
        val weeks = MonthGrid.weeks(YearMonth.of(2026, 12))
        assertEquals(5, weeks.size)
        assertEquals(listOf(null, null), weeks[0].take(2))
        assertEquals(LocalDate.of(2026, 12, 1), weeks[0][2])
        assertEquals(LocalDate.of(2026, 12, 31), weeks[4][4])
        assertEquals(listOf(null, null), weeks[4].takeLast(2))
    }

    @Test
    fun `month starting on Sunday has no leading blank`() {
        assertEquals(LocalDate.of(2026, 11, 1), MonthGrid.weeks(YearMonth.of(2026, 11))[0][0])
    }

    @Test
    fun `keypad fills from the right like Calendar`() {
        var e = TimeEntry()
        assertEquals(":", e.display())
        e = e.type(1); assertEquals(":1", e.display()); assertNull(e.time)
        e = e.type(2); assertEquals(":12", e.display()); assertNull(e.time)
        e = e.type(5); assertEquals("1:25", e.display()); assertEquals(LocalTime.of(1, 25), e.time)
        e = e.type(6); assertEquals("12:56", e.display()); assertEquals(LocalTime.of(12, 56), e.time)
        assertEquals("1256", e.type(7).digits)
        assertEquals("1:25", e.erase().display())
    }

    @Test
    fun `invalid times cannot be saved`() {
        assertNull(TimeEntry("2500").time)
        assertNull(TimeEntry("975").time)
        assertEquals("", TimeEntry().type(0).digits)
    }
}

class TwoUnitsTest {
    private val now = java.time.LocalDateTime.of(2026, 12, 8, 10, 0)

    @Test
    fun `months and weeks like the iPhone list`() {
        val c = Countdown.of("Trip", java.time.LocalDateTime.of(2027, 5, 15, 0, 0), allDay = true)
        assertEquals(listOf("05" to "months", "01" to "week"), RemainingFormatter.twoUnits(c, now))
    }

    @Test
    fun `hours and minutes for a timed countdown`() {
        val c = Countdown.of("Dinner", java.time.LocalDateTime.of(2026, 12, 9, 1, 58), allDay = false)
        assertEquals(listOf("15" to "hours", "58" to "minutes"), RemainingFormatter.twoUnits(c, now))
    }

    @Test
    fun `today is empty`() {
        val c = Countdown.of("Today", now.toLocalDate().atStartOfDay(), allDay = true)
        assertEquals(emptyList<Pair<String, String>>(), RemainingFormatter.twoUnits(c, now))
    }
}


class NightstandSizeTest {
    @Test
    fun `figures fill the height for one unit and the width for two`() {
        val one = NightstandSize.figures(413f, 360f, characters = 2, columns = 1)
        val two = NightstandSize.figures(413f, 360f, characters = 4, columns = 2)
        assertEquals(360f * 0.72f / 1.1f, one, 0.1f)
        assert(two < one)
        assert(4 * 0.56f * two + 0.3f * two <= 413f)
    }
}
