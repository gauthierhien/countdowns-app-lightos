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
    fun `keypad builds a time and ignores impossible digits`() {
        var e = TimeEntry()
        listOf(9, 2, 4, 3, 7, 0, 0).forEach { e = e.type(it) } // 9 ignored, 4 after 2 ignored, 7 as minutes tens ignored
        assertEquals(LocalTime.of(23, 0), e.time)
        assertEquals("23" to "00", e.slots())
    }

    @Test
    fun `erase and incomplete entry`() {
        val e = TimeEntry().type(0).type(9).type(3)
        assertNull(e.time)
        assertEquals("09" to "3 ", e.slots())
        assertEquals("09", e.erase().digits)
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
