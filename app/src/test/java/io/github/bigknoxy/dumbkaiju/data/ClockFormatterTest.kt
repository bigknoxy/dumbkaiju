package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ClockFormatterTest {

    @Test
    fun format_midnight_24hAnd12h() {
        val result24 = ClockFormatter.format(
            hourOfDay = 0,
            minute = 5,
            second = 9,
            use24Hour = true
        )
        assertEquals("00:05:09", result24.timeText)
        assertEquals("09", result24.secondsText)
        assertNull(result24.amPm)

        val result12 = ClockFormatter.format(
            hourOfDay = 0,
            minute = 5,
            second = 9,
            use24Hour = false
        )
        assertEquals("12:05:09", result12.timeText)
        assertEquals("09", result12.secondsText)
        assertEquals("AM", result12.amPm)
    }

    @Test
    fun format_noon_24hAnd12h() {
        val result24 = ClockFormatter.format(
            hourOfDay = 12,
            minute = 0,
            second = 0,
            use24Hour = true
        )
        assertEquals("12:00:00", result24.timeText)
        assertEquals("00", result24.secondsText)
        assertNull(result24.amPm)

        val result12 = ClockFormatter.format(
            hourOfDay = 12,
            minute = 0,
            second = 0,
            use24Hour = false
        )
        assertEquals("12:00:00", result12.timeText)
        assertEquals("00", result12.secondsText)
        assertEquals("PM", result12.amPm)
    }

    @Test
    fun format_morning_24hAnd12h() {
        val result24 = ClockFormatter.format(
            hourOfDay = 9,
            minute = 30,
            second = 45,
            use24Hour = true
        )
        assertEquals("09:30:45", result24.timeText)
        assertEquals("45", result24.secondsText)
        assertNull(result24.amPm)

        val result12 = ClockFormatter.format(
            hourOfDay = 9,
            minute = 30,
            second = 45,
            use24Hour = false
        )
        assertEquals("9:30:45", result12.timeText)
        assertEquals("45", result12.secondsText)
        assertEquals("AM", result12.amPm)
    }

    @Test
    fun format_evening_24hAnd12h() {
        val result24 = ClockFormatter.format(
            hourOfDay = 18,
            minute = 48,
            second = 47,
            use24Hour = true
        )
        assertEquals("18:48:47", result24.timeText)
        assertEquals("47", result24.secondsText)
        assertNull(result24.amPm)

        val result12 = ClockFormatter.format(
            hourOfDay = 18,
            minute = 48,
            second = 47,
            use24Hour = false
        )
        assertEquals("6:48:47", result12.timeText)
        assertEquals("47", result12.secondsText)
        assertEquals("PM", result12.amPm)
    }

    @Test
    fun format_lockScreenWithoutSeconds_24hAnd12h() {
        val result24 = ClockFormatter.format(
            hourOfDay = 18,
            minute = 48,
            second = 47,
            use24Hour = true,
            includeSeconds = false
        )
        assertEquals("18:48", result24.timeText)
        assertEquals("47", result24.secondsText)
        assertNull(result24.amPm)

        val result12 = ClockFormatter.format(
            hourOfDay = 18,
            minute = 48,
            second = 47,
            use24Hour = false,
            includeSeconds = false
        )
        assertEquals("6:48", result12.timeText)
        assertEquals("47", result12.secondsText)
        assertEquals("PM", result12.amPm)
    }

    @Test
    fun format_calendarAndEpochMillisOverloads_respectTimeZone() {
        val utc = TimeZone.getTimeZone("UTC")
        val calendar = Calendar.getInstance(utc, Locale.US).apply {
            clear()
            set(2026, Calendar.DECEMBER, 20, 13, 4, 5)
        }
        val fromCalendar = ClockFormatter.format(
            calendar = calendar,
            use24Hour = false,
            includeSeconds = true
        )
        assertEquals("1:04:05", fromCalendar.timeText)
        assertEquals("05", fromCalendar.secondsText)
        assertEquals("PM", fromCalendar.amPm)

        val fromEpoch = ClockFormatter.format(
            epochMillis = calendar.timeInMillis,
            use24Hour = true,
            includeSeconds = false,
            timeZone = utc
        )
        assertEquals("13:04", fromEpoch.timeText)
        assertEquals("05", fromEpoch.secondsText)
        assertNull(fromEpoch.amPm)
    }
}
