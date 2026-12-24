package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CountdownDateTest {

    @Test
    fun epochDayFromDate_convertsZeroBasedMonth() {
        assertEquals(20833L, CountdownMath.epochDayFromDate(2027, 0, 15))
        assertEquals(19782L, CountdownMath.epochDayFromDate(2024, 1, 29))
        assertEquals(
            LocalDate.of(2026, 12, 31).toEpochDay(),
            CountdownMath.epochDayFromDate(2026, 11, 31)
        )
    }

    @Test
    fun formatTargetDate_formatsIsoDate() {
        assertEquals("2027-01-15", CountdownMath.formatTargetDate(20833L))
        assertEquals("2024-02-29", CountdownMath.formatTargetDate(19782L))
        assertEquals("1970-01-01", CountdownMath.formatTargetDate(0L))
    }

    @Test
    fun daysRemaining_futureTodayAndPast() {
        val today = LocalDate.of(2027, 1, 10).toEpochDay()

        assertEquals(5L, CountdownMath.daysRemaining(20833L, today))
        assertEquals(0L, CountdownMath.daysRemaining(today, today))
        assertEquals(
            -5L,
            CountdownMath.daysRemaining(LocalDate.of(2027, 1, 5).toEpochDay(), today)
        )
    }
}
