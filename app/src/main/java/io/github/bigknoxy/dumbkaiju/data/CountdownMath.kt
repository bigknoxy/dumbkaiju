package io.github.bigknoxy.dumbkaiju.data

import java.time.LocalDate

object CountdownMath {

    /** Converts a DatePickerDialog selection (zero-based month) to a LocalDate epoch day. */
    fun epochDayFromDate(year: Int, zeroBasedMonth: Int, dayOfMonth: Int): Long =
        LocalDate.of(year, zeroBasedMonth + 1, dayOfMonth).toEpochDay()

    /** Formats an epoch day as an ISO target date, e.g. 2027-01-15. */
    fun formatTargetDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).toString()

    /** Signed number of days from [todayEpochDay] to [targetEpochDay] (negative when past). */
    fun daysRemaining(targetEpochDay: Long, todayEpochDay: Long): Long =
        targetEpochDay - todayEpochDay
}
