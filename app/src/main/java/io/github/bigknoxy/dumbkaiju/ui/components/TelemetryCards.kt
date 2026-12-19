package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.data.CalendarEvent
import io.github.bigknoxy.dumbkaiju.data.CalendarUiState
import io.github.bigknoxy.dumbkaiju.data.WeatherUiState
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun WeatherTelemetryCard(
    weatherState: WeatherUiState,
    onRefreshWeather: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val pagerState = rememberPagerState(pageCount = { 2 })

    KaijuPanel(
        modifier = modifier
            .fillMaxWidth()
            .height(108.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.Top
        ) { page ->
            when (page) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(onClick = onOpenWeatherApp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "WEATHER [1/2 \u25B8]",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            val readyData = (weatherState as? WeatherUiState.Ready)?.data
                            if (readyData != null) {
                                Text(
                                    text = if (readyData.usingDefaultLocation) "[SET LOC]" else "LOC: AUTO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (readyData.usingDefaultLocation) palette.accent else palette.muted,
                                    modifier = if (readyData.usingDefaultLocation) {
                                        Modifier.clickable(onClick = onRequestLocationPermission)
                                    } else {
                                        Modifier
                                    }
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            when (weatherState) {
                                WeatherUiState.Loading -> {
                                    Text(
                                        text = "SYNCING ATMOSPHERIC TELEMETRY...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                }

                                is WeatherUiState.Error -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "OFFLINE // ${weatherState.message}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        KaijuButton(
                                            label = "[RETRY]",
                                            onClick = onRefreshWeather
                                        )
                                    }
                                }

                                is WeatherUiState.Ready -> {
                                    val data = weatherState.data
                                    val feelsText = data.feelsLikeF?.let { "FEELS $it\u00B0" } ?: "FEELS --"
                                    val windText = data.windSpeedMph?.let { "WIND $it MPH" } ?: "WIND --"
                                    val precipText = data.precipProbPct?.let { "PRECIP $it%" } ?: "PRECIP --"
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "${data.currentTempF}\u00B0F",
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    color = palette.primary
                                                )
                                                Text(
                                                    text = data.currentCondition,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.accent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "HI ${data.todayHighF}\u00B0 / LO ${data.todayLowF}\u00B0",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.muted,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = "$feelsText \u00B7 $windText \u00B7 $precipText",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(onClick = onOpenWeatherApp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "FORECAST [\u25C2 2/2]",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            Text(
                                text = "[SYNC]",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted,
                                modifier = Modifier.clickable(onClick = onRefreshWeather)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            when (weatherState) {
                                WeatherUiState.Loading -> {
                                    Text(
                                        text = "LOADING 3-DAY EXTENDED FORECAST...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                }

                                is WeatherUiState.Error -> {
                                    Text(
                                        text = "FORECAST UNAVAILABLE // ${weatherState.message}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                is WeatherUiState.Ready -> {
                                    val days = weatherState.data.extendedDays
                                    if (days.isEmpty()) {
                                        Text(
                                            text = "NO EXTENDED FORECAST DATA",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.muted
                                        )
                                    } else {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            days.take(3).forEach { day ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Text(
                                                            text = day.dayLabel,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = palette.primary,
                                                            maxLines = 1,
                                                            modifier = Modifier.widthIn(min = 36.dp)
                                                        )
                                                        Text(
                                                            text = day.conditionLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = palette.muted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Text(
                                                        text = "${day.highTempF}\u00B0/${day.lowTempF}\u00B0",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = palette.primary,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarTelemetryCard(
    calendarState: CalendarUiState,
    onRequestCalendarPermission: () -> Unit,
    onRefreshCalendar: () -> Unit,
    onOpenCalendarApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val pagerState = rememberPagerState(pageCount = { 2 })

    KaijuPanel(
        modifier = modifier
            .fillMaxWidth()
            .height(118.dp),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.Top
        ) { page ->
            when (page) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(onClick = onOpenCalendarApp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "AGENDA [1/2 \u25B8]",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            if (!calendarState.permissionRequired && calendarState.events.isNotEmpty()) {
                                val count = calendarState.events.size
                                Text(
                                    text = if (count == 1) "1 EVENT" else "$count EVENTS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (calendarState.permissionRequired) {
                                KaijuButton(
                                    label = "[GRANT CALENDAR ACCESS]",
                                    onClick = onRequestCalendarPermission,
                                    accent = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (calendarState.events.isEmpty()) {
                                Text(
                                    text = "NO UPCOMING EVENTS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted
                                )
                            } else {
                                val next = calendarState.events.first()
                                val second = calendarState.events.getOrNull(1)
                                val countdownBadge = formatEventCountdownBadge(next)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(palette.accent)
                                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = countdownBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.onPrimary,
                                                maxLines = 1
                                            )
                                        }
                                        if (!next.allDay) {
                                            Text(
                                                text = formatEventTime(next),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.accent,
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = next.title.uppercase(Locale.US),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (second != null) {
                                        Text(
                                            text = "NEXT: ${formatEventTime(second)} // ${second.title.uppercase(Locale.US)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(onClick = onOpenCalendarApp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "UPCOMING [\u25C2 2/2]",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            if (!calendarState.permissionRequired) {
                                Text(
                                    text = "[SYNC]",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted,
                                    modifier = Modifier.clickable(onClick = onRefreshCalendar)
                                )
                            }
                        }

                        val hasEvents = !calendarState.permissionRequired && calendarState.events.isNotEmpty()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = if (hasEvents) Alignment.TopStart else Alignment.CenterStart
                        ) {
                            if (calendarState.permissionRequired) {
                                KaijuButton(
                                    label = "[GRANT CALENDAR ACCESS]",
                                    onClick = onRequestCalendarPermission,
                                    accent = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else if (calendarState.events.isEmpty()) {
                                Text(
                                    text = "NO UPCOMING EVENTS",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    calendarState.events.take(4).forEach { event ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = formatEventTime(event),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = palette.accent,
                                                maxLines = 1,
                                                modifier = Modifier.widthIn(min = 68.dp)
                                            )
                                            Text(
                                                text = event.title.uppercase(Locale.US),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun formatEventCountdownBadge(
    event: CalendarEvent,
    nowMillis: Long = System.currentTimeMillis()
): String {
    val localToday = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val localTomorrow = Calendar.getInstance().apply {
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
                    timeZone = TimeZone.getTimeZone("UTC")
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
    val eventCal = Calendar.getInstance().apply { timeInMillis = event.startMillis }
    val sameToday = eventCal.get(Calendar.YEAR) == localToday.get(Calendar.YEAR) &&
        eventCal.get(Calendar.DAY_OF_YEAR) == localToday.get(Calendar.DAY_OF_YEAR)
    val sameTomorrow = eventCal.get(Calendar.YEAR) == localTomorrow.get(Calendar.YEAR) &&
        eventCal.get(Calendar.DAY_OF_YEAR) == localTomorrow.get(Calendar.DAY_OF_YEAR)

    return when {
        diffMins < 60L -> "IN ${diffMins.coerceAtLeast(1L)}M"
        sameToday -> "IN ${diffHours}H"
        sameTomorrow -> "TOM"
        else -> {
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)
        }
    }
}

fun formatEventTime(event: CalendarEvent): String {
    val localToday = Calendar.getInstance()
    val localTomorrow = Calendar.getInstance().apply {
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
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)
            }
        }
    }

    val eventCal = Calendar.getInstance().apply { timeInMillis = event.startMillis }
    val sameToday = eventCal.get(Calendar.YEAR) == localToday.get(Calendar.YEAR) &&
        eventCal.get(Calendar.DAY_OF_YEAR) == localToday.get(Calendar.DAY_OF_YEAR)
    val sameTomorrow = eventCal.get(Calendar.YEAR) == localTomorrow.get(Calendar.YEAR) &&
        eventCal.get(Calendar.DAY_OF_YEAR) == localTomorrow.get(Calendar.DAY_OF_YEAR)

    val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
    val timeStr = timeFmt.format(Date(event.startMillis))

    return when {
        sameToday -> timeStr
        sameTomorrow -> "TOM $timeStr"
        else -> {
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            "${dayFmt.format(Date(event.startMillis)).uppercase(Locale.US)} $timeStr"
        }
    }
}
