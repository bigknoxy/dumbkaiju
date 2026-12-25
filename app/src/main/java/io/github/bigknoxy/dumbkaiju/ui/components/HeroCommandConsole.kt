package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bigknoxy.dumbkaiju.data.CalendarFormatter
import io.github.bigknoxy.dumbkaiju.data.CalendarUiState
import io.github.bigknoxy.dumbkaiju.data.ClockFormatter
import io.github.bigknoxy.dumbkaiju.data.DailyUsageReport
import io.github.bigknoxy.dumbkaiju.data.DeviceStatus
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.NetworkType
import io.github.bigknoxy.dumbkaiju.data.WeatherUiState
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.versionedHeaderBadge
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private sealed interface HeroConsolePage {
    data object NextEvent : HeroConsolePage
    data object UpcomingAgenda : HeroConsolePage
    data object WeatherExtended : HeroConsolePage
}

@Composable
fun HeroCommandConsole(
    settings: LauncherSettings,
    installedVersion: String,
    usageReport: DailyUsageReport,
    weatherState: WeatherUiState,
    calendarState: CalendarUiState,
    deviceStatus: DeviceStatus,
    onOpenClock: () -> Unit,
    onOpenWeatherApp: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenCalendarApp: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshWeather: () -> Unit,
    onRefreshCalendar: () -> Unit,
    onRoar: () -> Unit,
    onOpenNetworkSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val themeMode = LocalKaijuThemeMode.current
    val animationsEnabled = rememberAnimationsEnabled()

    var isRoaring by remember { mutableStateOf(false) }
    var roarTriggerCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(roarTriggerCount) {
        if (roarTriggerCount > 0) {
            isRoaring = false
            delay(16L)
            isRoaring = true
            delay(1_050L)
            isRoaring = false
        }
    }

    val pages = remember(settings.showCalendarCard, settings.showWeatherCard) {
        buildList {
            if (settings.showCalendarCard) {
                add(HeroConsolePage.NextEvent)
                add(HeroConsolePage.UpcomingAgenda)
            }
            if (settings.showWeatherCard) {
                add(HeroConsolePage.WeatherExtended)
            }
        }
    }
    val hasZoneC = pages.isNotEmpty()
    val pagerState = rememberPagerState(pageCount = { pages.size })
    LaunchedEffect(pages.size) {
        if (pages.isNotEmpty() && pagerState.currentPage >= pages.size) {
            pagerState.scrollToPage(0)
        }
    }

    val frameModifier = when (themeMode) {
        KaijuThemeMode.SHOWA_CRT -> Modifier
            .background(palette.surface)
            .border(1.dp, palette.border)

        KaijuThemeMode.HEISEI_SHIN -> Modifier
            .background(palette.background)
            .border(1.dp, palette.border)

        KaijuThemeMode.PIXEL_8BIT -> Modifier
            .background(palette.background)
            .border(2.dp, palette.primary)
            .padding(2.dp)
            .background(palette.surface)
            .border(1.dp, palette.muted)
            .drawBehind {
                val step = 2.dp.toPx()
                val shadow = palette.primary.copy(alpha = 0.22f)
                drawRect(
                    color = shadow,
                    topLeft = Offset(step, size.height - step),
                    size = Size(size.width - step, step)
                )
                drawRect(
                    color = shadow,
                    topLeft = Offset(size.width - step, step),
                    size = Size(step, size.height - step)
                )
            }

        KaijuThemeMode.BSOD_CRASH -> Modifier
            .background(palette.background)
            .border(1.dp, palette.border)

        KaijuThemeMode.AMBER_RADAR,
        KaijuThemeMode.PACIFIC_BACKLIGHT,
        KaijuThemeMode.GLACIER_ICE,
        KaijuThemeMode.EINK_PAPER,
        KaijuThemeMode.PRISM_SHRIEK -> Modifier
            .background(palette.surface)
            .border(1.dp, palette.border)
    }

    val contentPadding = when (themeMode) {
        KaijuThemeMode.PIXEL_8BIT -> PaddingValues(horizontal = 8.dp, vertical = 5.dp)
        else -> PaddingValues(horizontal = 10.dp, vertical = 6.dp)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (hasZoneC) 176.dp else 116.dp)
            .then(frameModifier)
    ) {
        when (themeMode) {
            KaijuThemeMode.SHOWA_CRT,
            KaijuThemeMode.AMBER_RADAR -> HeroShowaBackdrop(
                animationsEnabled = animationsEnabled,
                modifier = Modifier.matchParentSize()
            )

            KaijuThemeMode.HEISEI_SHIN,
            KaijuThemeMode.BSOD_CRASH -> HeroHeiseiBackdrop(modifier = Modifier.matchParentSize())

            else -> Unit
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Zone A — Micro Telemetry Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = versionedHeaderBadge(
                        mode = themeMode,
                        version = installedVersion
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 13.sp
                    ),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NetworkSignalIndicator(
                        networkType = deviceStatus.networkType,
                        signalLevel = deviceStatus.signalLevel,
                        palette = palette,
                        onClick = onOpenNetworkSettings
                    )
                    Text(
                        text = "BAT ${deviceStatus.batteryPercent.coerceIn(0, 100)}%",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        ),
                        color = if (deviceStatus.batteryPercent <= 15) {
                            palette.danger
                        } else {
                            palette.primary
                        },
                        maxLines = 1
                    )
                    Text(
                        text = if (usageReport.hasAccess) {
                            "TODAY: ${formatDuration(usageReport.totalScreenTimeMillis)}"
                        } else {
                            "TODAY: --"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 13.sp
                        ),
                        color = palette.muted,
                        maxLines = 1
                    )
                }
            }

            // Zone B — Hero Centerpiece
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        HeroClockReadout(
                            use24HourClock = settings.use24HourClock,
                            onOpenClock = onOpenClock
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeroDateReadout()
                            if (settings.showWeatherCard) {
                                HeroWeatherPill(
                                    weatherState = weatherState,
                                    onOpenWeatherApp = onOpenWeatherApp,
                                    onRequestLocationPermission = onRequestLocationPermission,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    GuardianEmblemHousing(
                        themeMode = themeMode,
                        settings = settings,
                        isRoaring = isRoaring,
                        onClick = {
                            roarTriggerCount++
                            onRoar()
                        }
                    )
                }

                if (isRoaring) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .background(palette.accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "<<< TITAN ROAR DETECTED >>>",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                lineHeight = 12.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = if (themeMode == KaijuThemeMode.HEISEI_SHIN) {
                                palette.primary
                            } else {
                                palette.onPrimary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Zone C — Swipeable Tactical Sub-Strip
            if (hasZoneC) {
                HeroZoneDivider(themeMode = themeMode, palette = palette)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var totalX = 0f
                                var totalY = 0f
                                var lockedHorizontal = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    if (change.isConsumed) continue
                                    val delta = change.positionChange()
                                    totalX += delta.x
                                    totalY += delta.y
                                    if (!lockedHorizontal &&
                                        abs(totalX) > viewConfiguration.touchSlop &&
                                        abs(totalX) > abs(totalY)
                                    ) {
                                        lockedHorizontal = true
                                    }
                                    if (lockedHorizontal) {
                                        change.consume()
                                    }
                                }
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (themeMode == KaijuThemeMode.HEISEI_SHIN) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(42.dp)
                                .background(palette.accent)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        userScrollEnabled = pages.size > 1
                    ) { pageIndex ->
                        when (pages[pageIndex]) {
                            HeroConsolePage.NextEvent -> HeroNextEventPage(
                                calendarState = calendarState,
                                use24HourClock = settings.use24HourClock,
                                themeMode = themeMode,
                                onOpenCalendarApp = onOpenCalendarApp,
                                onRequestCalendarPermission = onRequestCalendarPermission
                            )

                            HeroConsolePage.UpcomingAgenda -> HeroUpcomingAgendaPage(
                                calendarState = calendarState,
                                use24HourClock = settings.use24HourClock,
                                onOpenCalendarApp = onOpenCalendarApp,
                                onRequestCalendarPermission = onRequestCalendarPermission,
                                onRefreshCalendar = onRefreshCalendar
                            )

                            HeroConsolePage.WeatherExtended -> HeroWeatherExtendedPage(
                                weatherState = weatherState,
                                onOpenWeatherApp = onOpenWeatherApp,
                                onRequestLocationPermission = onRequestLocationPermission,
                                onRefreshWeather = onRefreshWeather
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetworkSignalIndicator(
    networkType: NetworkType,
    signalLevel: Int,
    palette: KaijuPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val level = signalLevel.coerceIn(0, 4)
    val inactiveColor = palette.muted.copy(alpha = 0.3f)

    Box(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 16.dp, height = 14.dp)) {
            val strokeWidth = 1.4.dp.toPx()
            when (networkType) {
                NetworkType.WIFI -> {
                    val activeColor = if (level == 4) palette.accent else palette.primary
                    val cx = size.width / 2f
                    val cy = size.height - 1.5.dp.toPx()
                    drawCircle(
                        color = if (level >= 1) activeColor else inactiveColor,
                        radius = 1.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                    val radii = listOf(3.dp.toPx(), 5.5.dp.toPx(), 8.dp.toPx())
                    radii.forEachIndexed { index, radius ->
                        val arcLevel = index + 2
                        drawArc(
                            color = if (level >= arcLevel) activeColor else inactiveColor,
                            startAngle = 225f,
                            sweepAngle = 90f,
                            useCenter = false,
                            topLeft = Offset(cx - radius, cy - radius),
                            size = Size(radius * 2f, radius * 2f),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                }

                NetworkType.CELLULAR -> {
                    drawCellBars(
                        level = level,
                        activeColor = palette.primary,
                        inactiveColor = inactiveColor
                    )
                }

                NetworkType.NONE -> {
                    drawCellBars(
                        level = 0,
                        activeColor = palette.muted,
                        inactiveColor = inactiveColor
                    )
                    drawLine(
                        color = palette.accent,
                        start = Offset(size.width * 0.12f, size.height * 0.1f),
                        end = Offset(size.width * 0.88f, size.height * 0.9f),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCellBars(
    level: Int,
    activeColor: Color,
    inactiveColor: Color
) {
    val gap = 2.dp.toPx()
    val barWidth = (size.width - gap * 3f) / 4f
    val minBarHeight = 3.5.dp.toPx()
    val heightStep = (size.height - minBarHeight) / 3f
    repeat(4) { index ->
        val barHeight = minBarHeight + heightStep * index
        drawRect(
            color = if (index < level) activeColor else inactiveColor,
            topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
            size = Size(barWidth, barHeight)
        )
    }
}

@Composable
private fun HeroClockReadout(
    use24HourClock: Boolean,
    onOpenClock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val nowMillis by LiveClockTicker(includeSeconds = true)
    val formattedClock = remember(nowMillis, use24HourClock) {
        ClockFormatter.format(
            epochMillis = nowMillis,
            use24Hour = use24HourClock,
            includeSeconds = false
        )
    }

    Row(
        modifier = modifier.clickable(onClick = onOpenClock),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.Start
    ) {
        Text(
            text = formattedClock.timeText,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 48.sp,
            lineHeight = 48.sp,
            letterSpacing = 1.sp,
            color = palette.primary,
            maxLines = 1
        )
        Column(
            modifier = Modifier.padding(start = 3.dp, bottom = 5.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = ":${formattedClock.secondsText}",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                lineHeight = 14.sp,
                color = palette.accent,
                maxLines = 1
            )
            if (formattedClock.amPm != null) {
                Text(
                    text = formattedClock.amPm,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.sp,
                        lineHeight = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = palette.primary.copy(alpha = 0.65f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HeroDateReadout(modifier: Modifier = Modifier) {
    val palette = LocalKaijuPalette.current
    val nowMillis by LiveClockTicker(includeSeconds = false)
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEE // MMM dd", Locale.US)
            .format(Date(nowMillis))
            .uppercase(Locale.US)
    }
    Text(
        text = dateText,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 13.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.4.sp,
            fontWeight = FontWeight.SemiBold
        ),
        color = palette.primary,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
private fun HeroWeatherPill(
    weatherState: WeatherUiState,
    onOpenWeatherApp: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val readyData = (weatherState as? WeatherUiState.Ready)?.data
    val conditionText = when (weatherState) {
        WeatherUiState.Loading -> "WX SYNC..."
        is WeatherUiState.Error -> "WX OFFLINE"
        is WeatherUiState.Ready -> buildString {
            append(weatherState.data.currentCondition)
            if (weatherState.data.usingDefaultLocation) {
                append(" [SET LOC]")
            }
        }.uppercase(Locale.US)
    }
    val onClick = {
        if (readyData != null && readyData.usingDefaultLocation) {
            onRequestLocationPermission()
        } else {
            onOpenWeatherApp()
        }
    }

    Row(
        modifier = modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Text(
            text = "\u00B7",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Bold
            ),
            color = palette.accent,
            maxLines = 1,
            softWrap = false
        )
        if (weatherState is WeatherUiState.Ready) {
            Text(
                text = "${weatherState.data.currentTempF}\u00B0F",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.accent,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        Text(
            text = conditionText,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (weatherState is WeatherUiState.Loading) {
                palette.accent
            } else {
                palette.primary
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}

@Composable
private fun GuardianEmblemHousing(
    themeMode: KaijuThemeMode,
    settings: LauncherSettings,
    isRoaring: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    Box(
        modifier = modifier.size(72.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            when (themeMode) {
                KaijuThemeMode.SHOWA_CRT -> {
                    drawCircle(
                        color = palette.accent.copy(alpha = if (isRoaring) 0.85f else 0.35f),
                        radius = size.minDimension * 0.47f,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        color = palette.primary.copy(alpha = 0.18f),
                        radius = size.minDimension * 0.40f,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                KaijuThemeMode.HEISEI_SHIN -> {
                    drawRect(
                        color = palette.accent.copy(alpha = 0.75f),
                        topLeft = Offset.Zero,
                        size = Size(size.width, 2.dp.toPx())
                    )
                    val arm = 7.dp.toPx()
                    val stroke = 1.dp.toPx()
                    val markColor = palette.primary.copy(alpha = 0.55f)
                    drawLine(markColor, Offset(0f, size.height), Offset(arm, size.height), stroke)
                    drawLine(markColor, Offset(0f, size.height), Offset(0f, size.height - arm), stroke)
                    drawLine(markColor, Offset(size.width, size.height), Offset(size.width - arm, size.height), stroke)
                    drawLine(markColor, Offset(size.width, size.height), Offset(size.width, size.height - arm), stroke)
                }

                KaijuThemeMode.PIXEL_8BIT -> {
                    drawRect(
                        color = palette.primary,
                        topLeft = Offset.Zero,
                        size = size,
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawRect(
                        color = palette.accent.copy(alpha = 0.65f),
                        topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                        size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                else -> {
                    drawCircle(
                        color = palette.accent.copy(alpha = if (isRoaring) 0.70f else 0.30f),
                        radius = size.minDimension * 0.46f,
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    drawCircle(
                        color = palette.primary.copy(alpha = 0.22f),
                        radius = size.minDimension * 0.38f,
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
        }
        KaijuCrestEmblem(
            themeMode = settings.themeMode,
            emblem = settings.kaijuEmblem,
            isRoaring = isRoaring,
            onClick = onClick,
            size = 64.dp
        )
    }
}

@Composable
private fun HeroZoneDivider(
    themeMode: KaijuThemeMode,
    palette: KaijuPalette
) {
    when (themeMode) {
        KaijuThemeMode.SHOWA_CRT -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(palette.accent)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(palette.primary.copy(alpha = 0.45f))
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(palette.accent)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(1.dp)
                        .background(palette.primary.copy(alpha = 0.45f))
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .background(palette.accent)
                )
            }
        }

        KaijuThemeMode.HEISEI_SHIN -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(palette.accent)
            )
        }

        KaijuThemeMode.PIXEL_8BIT -> {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            ) {
                val dash = PathEffect.dashPathEffect(
                    floatArrayOf(1.5.dp.toPx(), 4.dp.toPx()),
                    0f
                )
                drawLine(
                    color = palette.muted.copy(alpha = 0.75f),
                    start = Offset(0f, size.height / 2f),
                    end = Offset(size.width, size.height / 2f),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = dash
                )
            }
        }

        else -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(palette.accent.copy(alpha = 0.75f))
            )
        }
    }
}

@Composable
private fun HeroNextEventPage(
    calendarState: CalendarUiState,
    use24HourClock: Boolean,
    themeMode: KaijuThemeMode,
    onOpenCalendarApp: () -> Unit,
    onRequestCalendarPermission: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val nowMillis by LiveClockTicker(includeSeconds = false)
    val clickAction = if (calendarState.permissionRequired) {
        onRequestCalendarPermission
    } else {
        onOpenCalendarApp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = clickAction),
        contentAlignment = Alignment.CenterStart
    ) {
        when {
            calendarState.permissionRequired -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[GRANT CALENDAR ACCESS]",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        maxLines = 1
                    )
                    Text(
                        text = "\u25B8",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                }
            }

            calendarState.events.isEmpty() -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NO UPCOMING EVENTS",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 1
                    )
                    Text(
                        text = "\u25B8",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                }
            }

            else -> {
                val next = calendarState.events.first()
                val countdownBadge = CalendarFormatter.formatEventCountdownBadge(
                    event = next,
                    nowMillis = nowMillis
                )
                val count = calendarState.events.size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                if (themeMode == KaijuThemeMode.PIXEL_8BIT) {
                                    palette.primary
                                } else {
                                    palette.accent
                                }
                            )
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = countdownBadge,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            fontWeight = FontWeight.Bold,
                            color = when (themeMode) {
                                KaijuThemeMode.HEISEI_SHIN -> palette.primary
                                else -> palette.onPrimary
                            },
                            maxLines = 1
                        )
                    }
                    if (!next.allDay) {
                        Text(
                            text = CalendarFormatter.formatEventTime(
                                event = next,
                                use24Hour = use24HourClock,
                                nowMillis = nowMillis
                            ),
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
                    Text(
                        text = "$count ${if (count == 1) "EVENT" else "EVENTS"} \u25B8",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.muted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroUpcomingAgendaPage(
    calendarState: CalendarUiState,
    use24HourClock: Boolean,
    onOpenCalendarApp: () -> Unit,
    onRequestCalendarPermission: () -> Unit,
    onRefreshCalendar: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val nowMillis by LiveClockTicker(includeSeconds = false)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.CenterStart
    ) {
        when {
            calendarState.permissionRequired -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onRequestCalendarPermission),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[GRANT CALENDAR ACCESS]",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        maxLines = 1
                    )
                    Text(
                        text = "\u25B8",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                }
            }

            calendarState.events.isEmpty() -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NO UPCOMING EVENTS",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        maxLines = 1
                    )
                    Text(
                        text = "[SYNC]",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = palette.muted,
                        modifier = Modifier
                            .clickable(onClick = onRefreshCalendar)
                            .padding(start = 6.dp)
                    )
                }
            }

            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onOpenCalendarApp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        calendarState.events.take(3).forEach { event ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = CalendarFormatter.formatEventTime(
                                        event = event,
                                        use24Hour = use24HourClock,
                                        nowMillis = nowMillis
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp
                                    ),
                                    color = palette.accent,
                                    maxLines = 1,
                                    modifier = Modifier.widthIn(min = 42.dp)
                                )
                                Text(
                                    text = event.title.uppercase(Locale.US),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp
                                    ),
                                    fontWeight = FontWeight.Medium,
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Text(
                        text = "[SYNC]",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = palette.muted,
                        modifier = Modifier
                            .clickable(onClick = onRefreshCalendar)
                            .padding(start = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroWeatherExtendedPage(
    weatherState: WeatherUiState,
    onOpenWeatherApp: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onRefreshWeather: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val readyData = (weatherState as? WeatherUiState.Ready)?.data
    val weatherClick = {
        if (readyData != null && readyData.usingDefaultLocation) {
            onRequestLocationPermission()
        } else {
            onOpenWeatherApp()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val summary = when (weatherState) {
                WeatherUiState.Loading -> "SYNCING ATMOSPHERIC TELEMETRY..."
                is WeatherUiState.Error -> "OFFLINE // ${weatherState.message}"
                is WeatherUiState.Ready -> {
                    val data = weatherState.data
                    val feelsText = data.feelsLikeF?.let { "FEELS $it\u00B0" } ?: "FEELS --"
                    val windText = data.windSpeedMph?.let { "WIND $it MPH" } ?: "WIND --"
                    val precipText = data.precipProbPct?.let { "PRECIP $it%" } ?: "PRECIP --"
                    "$feelsText \u00B7 $windText \u00B7 $precipText"
                }
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                ),
                color = if (weatherState is WeatherUiState.Error) palette.muted else palette.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = weatherClick)
            )
            Text(
                text = "[SYNC]",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = palette.muted,
                modifier = Modifier
                    .clickable(onClick = onRefreshWeather)
                    .padding(start = 6.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = weatherClick),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (weatherState) {
                WeatherUiState.Loading -> {
                    Text(
                        text = "3-DAY FORECAST PENDING",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.muted,
                        maxLines = 1
                    )
                }

                is WeatherUiState.Error -> {
                    Text(
                        text = "FORECAST UNAVAILABLE",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = palette.muted,
                        maxLines = 1
                    )
                }

                is WeatherUiState.Ready -> {
                    val days = weatherState.data.extendedDays
                    if (days.isEmpty()) {
                        Text(
                            text = "NO EXTENDED FORECAST DATA",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = palette.muted,
                            maxLines = 1
                        )
                    } else {
                        days.take(3).forEach { day ->
                            Text(
                                text = "${day.dayLabel} ${day.highTempF}\u00B0/${day.lowTempF}\u00B0",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp
                                ),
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

@Composable
private fun HeroShowaBackdrop(
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val radarAngle = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "heroRadar")
        val angle by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "heroRadarAngle"
        )
        angle
    } else {
        0f
    }

    Canvas(modifier = modifier) {
        val bloomCenter = Offset(size.width * 0.22f, size.height * 0.42f)
        val bloomRadius = size.minDimension * 0.95f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.primary.copy(alpha = 0.12f),
                    palette.primary.copy(alpha = 0.03f),
                    Color.Transparent
                ),
                center = bloomCenter,
                radius = bloomRadius
            ),
            radius = bloomRadius,
            center = bloomCenter
        )

        val reticleColor = palette.primary.copy(alpha = 0.55f)
        val reticleArm = 6.dp.toPx()
        val reticleStroke = 1.2.dp.toPx()
        val inset = 4.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(reticleColor, Offset(inset, inset), Offset(inset + reticleArm, inset), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(inset, inset), Offset(inset, inset + reticleArm), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(w - inset, inset), Offset(w - inset - reticleArm, inset), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(w - inset, inset), Offset(w - inset, inset + reticleArm), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(inset, h - inset), Offset(inset + reticleArm, h - inset), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(inset, h - inset), Offset(inset, h - inset - reticleArm), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(w - inset, h - inset), Offset(w - inset - reticleArm, h - inset), strokeWidth = reticleStroke)
        drawLine(reticleColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - reticleArm), strokeWidth = reticleStroke)

        val radarCenter = Offset(w - 48.dp.toPx(), 58.dp.toPx())
        val radarRadius = 34.dp.toPx()
        val arcTopLeft = Offset(radarCenter.x - radarRadius, radarCenter.y - radarRadius)
        val arcSize = Size(radarRadius * 2f, radarRadius * 2f)
        drawArc(
            color = palette.primary.copy(alpha = 0.14f),
            startAngle = radarAngle,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.dp.toPx())
        )
        drawArc(
            color = palette.accent.copy(alpha = 0.28f),
            startAngle = radarAngle + 85f,
            sweepAngle = 26f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}

@Composable
private fun HeroHeiseiBackdrop(
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current

    Canvas(modifier = modifier) {
        drawRect(
            color = palette.accent,
            topLeft = Offset.Zero,
            size = Size(size.width, 2.dp.toPx())
        )

        val cropColor = palette.primary.copy(alpha = 0.55f)
        val cropArm = 8.dp.toPx()
        val cropStroke = 1.dp.toPx()
        val inset = 3.dp.toPx()
        val w = size.width
        val h = size.height
        drawLine(cropColor, Offset(inset, inset + 3.dp.toPx()), Offset(inset + cropArm, inset + 3.dp.toPx()), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(inset, inset + 3.dp.toPx()), Offset(inset, inset + 3.dp.toPx() + cropArm), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(w - inset, inset + 3.dp.toPx()), Offset(w - inset - cropArm, inset + 3.dp.toPx()), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(w - inset, inset + 3.dp.toPx()), Offset(w - inset, inset + 3.dp.toPx() + cropArm), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(inset, h - inset), Offset(inset + cropArm, h - inset), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(inset, h - inset), Offset(inset, h - inset - cropArm), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(w - inset, h - inset), Offset(w - inset - cropArm, h - inset), strokeWidth = cropStroke)
        drawLine(cropColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - cropArm), strokeWidth = cropStroke)
    }
}
