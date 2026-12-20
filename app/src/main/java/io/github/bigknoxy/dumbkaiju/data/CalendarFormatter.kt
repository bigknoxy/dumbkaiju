package io.github.bigknoxy.dumbkaiju.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CalendarFormatter {

    fun formatEventCountdownBadge(
        event: CalendarEvent,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val localToday = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val localTomorrow = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }

        if (event.allDay) {
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = event.startMillis
            }
            val sameToday = utcCal.get(Calendar.YEAR) == localToday.get(Calendar.YEAR) &&
                utcCal.get(Calendar.DAY_OF_YEAR) == localToday.get(Calendar.DAY_OF_YEAR)
            val sameTomorrow = utcCal.get(Calendar.YEAR) == localTomorrow.get(Calendar.YEAR) &&
                utcCal.get(Calendar.DAY_OF_YEAR) == localTomorrow.get(Calendar.DAY_OF_YEAR)
            return when {
                sameToday -> "NOW"
                sameTomorrow -> "TOM"
                else -> {
                    val dayFmt = SimpleDateFormat("EEE", Locale.US).apply {
                        this.timeZone = TimeZone.getTimeZone("UTC")
                    }
                    dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)
                }
            }
        }

        if (event.startMillis <= nowMillis && event.endMillis > nowMillis) {
            return "NOW"
        }

        val diffMillis = (event.startMillis - nowMillis).coerceAtLeast(0L)
        val diffMins = diffMillis / 60_000L
        val diffHours = diffMillis / 3_600_000L
        val eventCal = Calendar.getInstance(timeZone).apply { timeInMillis = event.startMillis }
        val sameToday = eventCal.get(Calendar.YEAR) == localToday.get(Calendar.YEAR) &&
            eventCal.get(Calendar.DAY_OF_YEAR) == localToday.get(Calendar.DAY_OF_YEAR)
        val sameTomorrow = eventCal.get(Calendar.YEAR) == localTomorrow.get(Calendar.YEAR) &&
            eventCal.get(Calendar.DAY_OF_YEAR) == localTomorrow.get(Calendar.DAY_OF_YEAR)

        return when {
            diffMins < 60L -> "IN ${diffMins.coerceAtLeast(1L)}M"
            sameToday -> "IN ${diffHours}H"
            sameTomorrow -> "TOM"
            else -> {
                val dayFmt = SimpleDateFormat("EEE", Locale.US).apply {
                    this.timeZone = timeZone
                }
                dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)
            }
        }
    }

    fun formatEventTime(
        event: CalendarEvent,
        use24Hour: Boolean = true,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val localToday = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val localTomorrow = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
        }

        if (event.allDay) {
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                timeInMillis = event.startMillis
            }
            val sameToday = utcCal.get(Calendar.YEAR) == localToday.get(Calendar.YEAR) &&
                utcCal.get(Calendar.DAY_OF_YEAR) == localToday.get(Calendar.DAY_OF_YEAR)
            val sameTomorrow = utcCal.get(Calendar.YEAR) == localTomorrow.get(Calendar.YEAR) &&
                utcCal.get(Calendar.DAY_OF_YEAR) == localTomorrow.get(Calendar.DAY_OF_YEAR)
            return when {
                sameToday -> "TODAY"
                sameTomorrow -> "TOM"
                else -> {
                    val dayFmt = SimpleDateFormat("EEE", Locale.US).apply {
                        this.timeZone = TimeZone.getTimeZone("UTC")
                    }
                    dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)
                }
            }
        }

        val eventCal = Calendar.getInstance(timeZone).apply { timeInMillis = event.startMillis }
        val sameToday = eventCal.get(Calendar.YEAR) == localToday.get(Calendar.YEAR) &&
            eventCal.get(Calendar.DAY_OF_YEAR) == localToday.get(Calendar.DAY_OF_YEAR)
        val sameTomorrow = eventCal.get(Calendar.YEAR) == localTomorrow.get(Calendar.YEAR) &&
            eventCal.get(Calendar.DAY_OF_YEAR) == localTomorrow.get(Calendar.DAY_OF_YEAR)

        val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
        val timeFmt = SimpleDateFormat(timePattern, Locale.US).apply {
            this.timeZone = timeZone
        }
        val timeStr = timeFmt.format(Date(event.startMillis)).uppercase(Locale.US)

        return when {
            sameToday -> timeStr
            sameTomorrow -> "TOM $timeStr"
            else -> {
                val dayFmt = SimpleDateFormat("EEE", Locale.US).apply {
                    this.timeZone = timeZone
                }
                "${dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)} $timeStr"
            }
        }
    }
}
