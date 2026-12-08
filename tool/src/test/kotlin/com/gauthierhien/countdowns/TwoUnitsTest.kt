package com.gauthierhien.countdowns

class ShortUnitTest {
    @org.junit.Test
    fun `short names follow watchOS`() {
        org.junit.Assert.assertEquals("hrs", RemainingFormatter.shortUnit("hours"))
        org.junit.Assert.assertEquals("min", RemainingFormatter.shortUnit("minutes"))
        org.junit.Assert.assertEquals("mo", RemainingFormatter.shortUnit("month"))
        org.junit.Assert.assertEquals("days", RemainingFormatter.shortUnit("days"))
    }
}
