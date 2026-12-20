package io.github.bigknoxy.dumbkaiju.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class FormattedClock(
    val timeText: String,
    val secondsText: String,
    val amPm: String?
)

object ClockFormatter {

    fun format(
        hourOfDay: Int,
        minute: Int,
        second: Int,
        use24Hour: Boolean,
        includeSeconds: Boolean = true
    ): FormattedClock {
        val normalizedHour = ((hourOfDay % 24) + 24) % 24
        val normalizedMinute = minute.coerceIn(0, 59)
        val normalizedSecond = second.coerceIn(0, 59)
        val secondsText = String.format(Locale.US, "%02d", normalizedSecond)

        if (use24Hour) {
            val timeText = if (includeSeconds) {
                String.format(Locale.US, "%02d:%02d:%02d", normalizedHour, normalizedMinute, normalizedSecond)
            } else {
                String.format(Locale.US, "%02d:%02d", normalizedHour, normalizedMinute)
            }
            return FormattedClock(
                timeText = timeText,
                secondsText = secondsText,
                amPm = null
            )
        }

        val displayHour = when {
            normalizedHour == 0 -> 12
            normalizedHour > 12 -> normalizedHour - 12
            else -> normalizedHour
        }
        val amPm = if (normalizedHour < 12) "AM" else "PM"
        val timeText = if (includeSeconds) {
            String.format(Locale.US, "%d:%02d:%02d", displayHour, normalizedMinute, normalizedSecond)
        } else {
            String.format(Locale.US, "%d:%02d", displayHour, normalizedMinute)
        }
        return FormattedClock(
            timeText = timeText,
            secondsText = secondsText,
            amPm = amPm
        )
    }

    fun format(
        calendar: Calendar,
        use24Hour: Boolean,
        includeSeconds: Boolean = true
    ): FormattedClock {
        return format(
            hourOfDay = calendar.get(Calendar.HOUR_OF_DAY),
            minute = calendar.get(Calendar.MINUTE),
            second = calendar.get(Calendar.SECOND),
            use24Hour = use24Hour,
            includeSeconds = includeSeconds
        )
    }

    fun format(
        epochMillis: Long,
        use24Hour: Boolean,
        includeSeconds: Boolean = true,
        timeZone: TimeZone = TimeZone.getDefault()
    ): FormattedClock {
        val calendar = Calendar.getInstance(timeZone, Locale.US).apply {
            timeInMillis = epochMillis
        }
        return format(
            calendar = calendar,
            use24Hour = use24Hour,
            includeSeconds = includeSeconds
        )
    }
}
