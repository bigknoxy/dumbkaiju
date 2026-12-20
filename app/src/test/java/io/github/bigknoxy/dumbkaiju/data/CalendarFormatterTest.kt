package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class CalendarFormatterTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun epochMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Long {
        return Calendar.getInstance(utc, Locale.US).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis
    }

    @Test
    fun formatEventTime_today_respects24HourAnd12HourSettings() {
        val now = epochMillis(2026, Calendar.DECEMBER, 20, 8, 0)
        val event = CalendarEvent(
            title = "Standup",
            startMillis = epochMillis(2026, Calendar.DECEMBER, 20, 18, 48),
            endMillis = epochMillis(2026, Calendar.DECEMBER, 20, 19, 30),
            allDay = false
        )

        assertEquals(
            "18:48",
            CalendarFormatter.formatEventTime(
                event = event,
                use24Hour = true,
                nowMillis = now,
                timeZone = utc
            )
        )
        assertEquals(
            "6:48 PM",
            CalendarFormatter.formatEventTime(
                event = event,
                use24Hour = false,
                nowMillis = now,
                timeZone = utc
            )
        )
    }

    @Test
    fun formatEventTime_morningAndTomorrow_respects24HourAnd12HourSettings() {
        val now = epochMillis(2026, Calendar.DECEMBER, 20, 7, 0)
        val morningToday = CalendarEvent(
            title = "Briefing",
            startMillis = epochMillis(2026, Calendar.DECEMBER, 20, 9, 5),
            endMillis = epochMillis(2026, Calendar.DECEMBER, 20, 9, 30),
            allDay = false
        )
        val morningTomorrow = CalendarEvent(
            title = "Deploy",
            startMillis = epochMillis(2026, Calendar.DECEMBER, 21, 9, 5),
            endMillis = epochMillis(2026, Calendar.DECEMBER, 21, 9, 30),
            allDay = false
        )

        assertEquals(
            "09:05",
            CalendarFormatter.formatEventTime(morningToday, use24Hour = true, nowMillis = now, timeZone = utc)
        )
        assertEquals(
            "9:05 AM",
            CalendarFormatter.formatEventTime(morningToday, use24Hour = false, nowMillis = now, timeZone = utc)
        )
        assertEquals(
            "TOM 09:05",
            CalendarFormatter.formatEventTime(morningTomorrow, use24Hour = true, nowMillis = now, timeZone = utc)
        )
        assertEquals(
            "TOM 9:05 AM",
            CalendarFormatter.formatEventTime(morningTomorrow, use24Hour = false, nowMillis = now, timeZone = utc)
        )
    }

    @Test
    fun formatEventTime_futureDayPrefixesWeekdayInBothFormats() {
        val now = epochMillis(2026, Calendar.DECEMBER, 20, 8, 0)
        val event = CalendarEvent(
            title = "Launch",
            startMillis = epochMillis(2026, Calendar.DECEMBER, 23, 14, 30),
            endMillis = epochMillis(2026, Calendar.DECEMBER, 23, 15, 30),
            allDay = false
        )

        assertEquals(
            "WED 14:30",
            CalendarFormatter.formatEventTime(event, use24Hour = true, nowMillis = now, timeZone = utc)
        )
        assertEquals(
            "WED 2:30 PM",
            CalendarFormatter.formatEventTime(event, use24Hour = false, nowMillis = now, timeZone = utc)
        )
    }

    @Test
    fun formatEventTime_allDay_isIndependentOfClockFormat() {
        val now = epochMillis(2026, Calendar.DECEMBER, 20, 8, 0)
        val todayAllDay = CalendarEvent(
            title = "Holiday",
            startMillis = epochMillis(2026, Calendar.DECEMBER, 20, 0, 0),
            endMillis = epochMillis(2026, Calendar.DECEMBER, 21, 0, 0),
            allDay = true
        )

        assertEquals(
            "TODAY",
            CalendarFormatter.formatEventTime(todayAllDay, use24Hour = true, nowMillis = now, timeZone = utc)
        )
        assertEquals(
            "TODAY",
            CalendarFormatter.formatEventTime(todayAllDay, use24Hour = false, nowMillis = now, timeZone = utc)
        )
    }
}
