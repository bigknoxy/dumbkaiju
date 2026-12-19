package io.github.bigknoxy.dumbkaiju

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.CalendarRepository
import io.github.bigknoxy.dumbkaiju.data.CalendarUiState
import io.github.bigknoxy.dumbkaiju.data.LauncherPreferences
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.WeatherRepository
import io.github.bigknoxy.dumbkaiju.data.WeatherUiState
import io.github.bigknoxy.dumbkaiju.data.readBatteryPercent
import io.github.bigknoxy.dumbkaiju.data.readNetworkLabel
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuCrestEmblem
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.formatEventCountdownBadge
import io.github.bigknoxy.dumbkaiju.ui.components.formatEventTime
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuTheme
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.crtScanlines
import io.github.bigknoxy.dumbkaiju.ui.theme.heiseiGridOverlay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class KaijuLockActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()

        val preferences = LauncherPreferences(applicationContext)
        val weatherRepository = WeatherRepository(applicationContext)
        val calendarRepository = CalendarRepository(applicationContext)

        setContent {
            val settings by preferences.settingsFlow.collectAsState(initial = LauncherSettings())
            KaijuLockScreen(
                settings = settings,
                weatherRepository = weatherRepository,
                calendarRepository = calendarRepository,
                onUnlock = { finish() }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        isShowing = true
    }

    override fun onPause() {
        isShowing = false
        super.onPause()
    }

    override fun onDestroy() {
        isShowing = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        var isShowing: Boolean = false
            private set

        fun createLaunchIntent(context: Context): Intent {
            return Intent(context, KaijuLockActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        }
    }
}

@Composable
private fun KaijuLockScreen(
    settings: LauncherSettings,
    weatherRepository: WeatherRepository,
    calendarRepository: CalendarRepository,
    onUnlock: () -> Unit
) {
    val context = LocalContext.current
    var weatherState by remember { mutableStateOf<WeatherUiState>(WeatherUiState.Loading) }
    var calendarState by remember { mutableStateOf(CalendarUiState()) }

    LaunchedEffect(settings.lockPluginWeather) {
        if (settings.lockPluginWeather) {
            weatherState = weatherRepository.getWeather(forceRefresh = false)
        }
    }

    LaunchedEffect(settings.lockPluginCalendar) {
        if (settings.lockPluginCalendar) {
            calendarState = calendarRepository.loadUpcomingEvents()
        }
    }

    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var batteryPercent by remember { mutableIntStateOf(readBatteryPercent(context)) }
    val networkLabel = remember(nowMillis / 10_000L) { readNetworkLabel(context) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    batteryPercent = (level * 100) / scale
                }
            }
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    var isRoaring by remember { mutableStateOf(false) }
    var roarCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(roarCount) {
        if (roarCount > 0) {
            isRoaring = false
            delay(16L)
            isRoaring = true
            delay(1000L)
            isRoaring = false
        }
    }

    val scope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }
    val unlockThresholdPx = with(LocalDensity.current) { 110.dp.toPx() }

    KaijuTheme(
        mode = settings.themeMode,
        scanlinesEnabled = settings.scanlinesEnabled
    ) {
        val palette = LocalKaijuPalette.current
        val view = LocalView.current

        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                @Suppress("DEPRECATION")
                window.statusBarColor = palette.background.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = palette.background.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = palette.isLightBackground
                controller.isAppearanceLightNavigationBars = palette.isLightBackground
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }

        val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.US) }
        val secondsFormat = remember { SimpleDateFormat(":ss", Locale.US) }
        val dateFormat = remember { SimpleDateFormat("EEE // yyyy-MM-dd", Locale.US) }
        val currentDate = remember(nowMillis) { Date(nowMillis) }

        val swipeAlpha = (1f + (dragOffsetY.value / (unlockThresholdPx * 2.2f))).coerceIn(0.25f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .heiseiGridOverlay(
                    enabled = settings.themeMode == KaijuThemeMode.HEISEI_SHIN,
                    gridColor = palette.gridLine
                )
                .crtScanlines(
                    enabled = settings.themeMode == KaijuThemeMode.SHOWA_CRT &&
                        settings.scanlinesEnabled
                )
                .pointerInput(unlockThresholdPx) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dragOffsetY.value <= -unlockThresholdPx) {
                                    dragOffsetY.animateTo(-unlockThresholdPx * 2.5f, tween(140))
                                    onUnlock()
                                } else {
                                    dragOffsetY.animateTo(0f, tween(180))
                                }
                            }
                        },
                        onDragCancel = {
                            scope.launch { dragOffsetY.animateTo(0f, tween(180)) }
                        },
                        onVerticalDrag = { _, dragAmount ->
                            scope.launch {
                                val next = (dragOffsetY.value + dragAmount).coerceAtMost(0f)
                                dragOffsetY.snapTo(next)
                            }
                        }
                    )
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                    .graphicsLayer { alpha = swipeAlpha }
                    .systemBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (settings.lockPluginStatus) {
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "PAGER: ${if (settings.pagerModeActive) "ON" else "OFF"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.pagerModeActive) palette.accent else palette.muted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "NET: $networkLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (networkLabel == "OFFLINE") palette.muted else palette.primary
                                )
                                Text(
                                    text = "BAT: ${batteryPercent.coerceIn(0, 100)}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (batteryPercent <= 15) palette.danger else palette.primary
                                )
                            }
                        }
                    }
                }

                // Large Clock & Date Block
                KaijuPanel(
                    modifier = Modifier.fillMaxWidth(),
                    accentBorder = true,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${palette.headerBadge} // LOCKED",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = timeFormat.format(currentDate),
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 56.sp,
                                lineHeight = 58.sp,
                                letterSpacing = 2.sp,
                                color = palette.primary
                            )
                            Text(
                                text = secondsFormat.format(currentDate),
                                style = MaterialTheme.typography.headlineMedium,
                                color = palette.accent,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Text(
                            text = dateFormat.format(currentDate).uppercase(Locale.US),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted
                        )
                    }
                }

                if (settings.lockPluginGuardian) {
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KaijuCrestEmblem(
                                themeMode = settings.themeMode,
                                emblem = settings.kaijuEmblem,
                                isRoaring = isRoaring,
                                onClick = {
                                    roarCount++
                                    if (settings.roarSoundEnabled) {
                                        KaijuRoarSynthesizer.playRoar()
                                    }
                                },
                                size = 54.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "GUARDIAN // ${settings.kaijuEmblem.code}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                                Text(
                                    text = settings.kaijuEmblem.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isRoaring) "<<< ROAR SIGNAL ACTIVE >>>" else "TAP EMBLEM TO ROAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isRoaring) palette.accent else palette.muted
                                )
                            }
                        }
                    }
                }

                if (settings.lockPluginWeather) {
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "WEATHER TELEMETRY",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            when (val state = weatherState) {
                                WeatherUiState.Loading -> {
                                    Text(
                                        text = "SYNCING ATMOSPHERIC DATA...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                }

                                is WeatherUiState.Error -> {
                                    Text(
                                        text = "WEATHER OFFLINE // ${state.message}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                }

                                is WeatherUiState.Ready -> {
                                    val data = state.data
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${data.currentTempF}\u00B0F ${data.currentCondition}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "HI ${data.todayHighF}\u00B0 / LO ${data.todayLowF}\u00B0",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.muted
                                        )
                                    }
                                    val feelsText = data.feelsLikeF?.let { "FEELS $it\u00B0" } ?: "FEELS --"
                                    val windText = data.windSpeedMph?.let { "WIND $it MPH" } ?: "WIND --"
                                    val precipText = data.precipProbPct?.let { "PRECIP $it%" } ?: "PRECIP --"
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

                if (settings.lockPluginCalendar) {
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                text = "NEXT AGENDA EVENT",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accent
                            )
                            when {
                                calendarState.permissionRequired -> {
                                    Text(
                                        text = "CALENDAR ACCESS REQUIRED",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                }

                                calendarState.events.isEmpty() -> {
                                    Text(
                                        text = "NO UPCOMING EVENTS",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.muted
                                    )
                                }

                                else -> {
                                    val next = calendarState.events.first()
                                    val badge = formatEventCountdownBadge(next)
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
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.onPrimary
                                            )
                                        }
                                        if (!next.allDay) {
                                            Text(
                                                text = formatEventTime(next),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = palette.accent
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
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Swipe Up Prompt & Unlock Button
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "\u25B2 SWIPE UP TO UNLOCK \u25B2",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    KaijuButton(
                        label = "[UNLOCK]",
                        onClick = onUnlock,
                        filled = true,
                        accent = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
