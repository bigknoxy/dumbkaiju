package io.github.bigknoxy.dumbkaiju.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

data class CalendarEvent(
    val title: String,
    val startMillis: Long,
    val endMillis: Long,
    val allDay: Boolean
)

data class CalendarUiState(
    val permissionRequired: Boolean = false,
    val events: List<CalendarEvent> = emptyList()
)

class CalendarRepository(private val context: Context) {

    fun hasCalendarPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun loadUpcomingEvents(): CalendarUiState = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) {
            return@withContext CalendarUiState(permissionRequired = true, events = emptyList())
        }

        val nowMillis = System.currentTimeMillis()
        val endWindowMillis = nowMillis + SEVEN_DAYS_MILLIS

        val localNow = Calendar.getInstance()
        val utcTodayStart = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                localNow.get(Calendar.YEAR),
                localNow.get(Calendar.MONTH),
                localNow.get(Calendar.DAY_OF_MONTH),
                0,
                0,
                0
            )
        }.timeInMillis

        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, nowMillis)
        ContentUris.appendId(builder, endWindowMillis)

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        val selection = "${CalendarContract.Instances.VISIBLE} = 1"
        val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"

        val events = ArrayList<CalendarEvent>(MAX_EVENTS)

        runCatching {
            context.contentResolver.query(
                builder.build(),
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val endIdx = cursor.getColumnIndex(CalendarContract.Instances.END)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext() && events.size < MAX_EVENTS) {
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                        .ifEmpty { "UNTITLED EVENT" }
                    val begin = cursor.getLong(beginIdx)
                    val end = cursor.getLong(endIdx)
                    val allDay = cursor.getInt(allDayIdx) != 0

                    val isStillRelevant = if (allDay) {
                        end > utcTodayStart
                    } else {
                        end > nowMillis
                    }
                    if (!isStillRelevant) continue

                    events.add(
                        CalendarEvent(
                            title = title,
                            startMillis = begin,
                            endMillis = end,
                            allDay = allDay
                        )
                    )
                }
            }
        }

        CalendarUiState(permissionRequired = false, events = events)
    }

    companion object {
        private const val SEVEN_DAYS_MILLIS = 7L * 24L * 60L * 60L * 1000L
        private const val MAX_EVENTS = 5
    }
}
