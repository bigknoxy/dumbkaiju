package io.github.bigknoxy.dumbkaiju

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.CalendarFormatter
import io.github.bigknoxy.dumbkaiju.data.CalendarRepository
import io.github.bigknoxy.dumbkaiju.data.CalendarUiState
import io.github.bigknoxy.dumbkaiju.data.ClockFormatter
import io.github.bigknoxy.dumbkaiju.data.DeviceStatusMonitor
import io.github.bigknoxy.dumbkaiju.data.LauncherPreferences
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.WeatherRepository
import io.github.bigknoxy.dumbkaiju.data.WeatherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuCrestEmblem
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.LiveClockTicker
import io.github.bigknoxy.dumbkaiju.ui.components.rememberAnimationsEnabled
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuPalette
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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

class KaijuLockActivity : ComponentActivity() {

    private val userPresentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_USER_PRESENT && !isFinishing) {
                finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        ContextCompat.registerReceiver(
            this,
            userPresentReceiver,
            IntentFilter(Intent.ACTION_USER_PRESENT),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val preferences = LauncherPreferences(applicationContext)
        val weatherRepository = WeatherRepository(applicationContext)
        val calendarRepository = CalendarRepository(applicationContext)

        setContent {
            val settings by preferences.settingsFlow.collectAsState(initial = LauncherSettings())
            KaijuLockScreen(
                settings = settings,
                weatherRepository = weatherRepository,
                calendarRepository = calendarRepository,
                onUnlock = ::requestUnlock
            )
        }
    }

    private fun requestUnlock() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (km != null && km.isKeyguardLocked) {
            km.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        finish()
                    }

                    override fun onDismissCancelled() {
                        // Stay on Kaiju lock screen
                    }

                    override fun onDismissError() {
                        finish()
                    }
                }
            )
        } else {
            finish()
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
        runCatching { unregisterReceiver(userPresentReceiver) }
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

    val deviceStatus by DeviceStatusMonitor.getInstance(context).status.collectAsStateWithLifecycle()
    val animationsEnabled = rememberAnimationsEnabled()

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
                                    // Reset offset in case Keyguard dismiss is cancelled by the user.
                                    delay(260L)
                                    dragOffsetY.snapTo(0f)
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
            // 1. Full-Screen Kaiju Radar Backdrop (100% Compose Canvas)
            KaijuRadarBackdrop(palette = palette, animationsEnabled = animationsEnabled)

            // Corner Containment Brackets inside safe system bar insets
            ContainmentCornerBrackets(
                palette = palette,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(6.dp)
            )

            // Foreground Tactical Stack
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, dragOffsetY.value.roundToInt()) }
                    .graphicsLayer { alpha = swipeAlpha }
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 2. Top Containment Header
                ContainmentHeader(
                    palette = palette,
                    guardianCode = settings.kaijuEmblem.code,
                    showStatusTelemetry = settings.lockPluginStatus,
                    pagerModeActive = settings.pagerModeActive,
                    networkLabel = deviceStatus.networkLabel,
                    batteryPercent = deviceStatus.batteryPercent
                )

                // 3. Hero Centerpiece (Oversized Clock + Glowing Divider + Hero Emblem)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LockClockReadout(use24HourClock = settings.use24HourClock)

                    GlowingThemeDivider(
                        palette = palette,
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .padding(vertical = 2.dp)
                    )

                    if (settings.lockPluginGuardian) {
                        HeroGuardianBeacon(
                            palette = palette,
                            settings = settings,
                            isRoaring = isRoaring,
                            onEmblemClick = {
                                roarCount++
                                if (settings.roarSoundEnabled) {
                                    KaijuRoarSynthesizer.playRoar()
                                }
                            }
                        )
                    }
                }

                // 4. Enabled Plugin Telemetry Stack
                if (settings.lockPluginWeather) {
                    LockWeatherCard(
                        palette = palette,
                        weatherState = weatherState
                    )
                }

                if (settings.lockPluginCalendar) {
                    LockCalendarCard(
                        palette = palette,
                        calendarState = calendarState,
                        use24HourClock = settings.use24HourClock
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                // 5. Bottom Authorization Rail
                AuthorizationRail(
                    palette = palette,
                    onUnlock = onUnlock,
                    animationsEnabled = animationsEnabled
                )
            }
        }
    }
}

@Composable
private fun LockClockReadout(
    use24HourClock: Boolean,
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
    val dateFormat = remember { SimpleDateFormat("EEE // yyyy-MM-dd", Locale.US) }
    val currentDate = remember(nowMillis) { Date(nowMillis) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = formattedClock.timeText,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 56.sp,
                lineHeight = 58.sp,
                letterSpacing = 3.sp,
                color = palette.primary
            )
            Column(
                modifier = Modifier.padding(start = 4.dp, bottom = 7.dp),
                horizontalAlignment = Alignment.Start
            ) {
                if (formattedClock.amPm != null) {
                    Text(
                        text = formattedClock.amPm,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.sp,
                            letterSpacing = 1.sp
                        ),
                        color = palette.primary.copy(alpha = 0.65f),
                        maxLines = 1
                    )
                }
                Text(
                    text = ":${formattedClock.secondsText}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    lineHeight = 26.sp,
                    color = palette.accent
                )
            }
        }

        Text(
            text = dateFormat.format(currentDate).uppercase(Locale.US),
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.6.sp,
            color = palette.muted
        )
    }
}

@Composable
private fun KaijuRadarBackdrop(
    palette: KaijuPalette,
    animationsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val sweepAngle = if (animationsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "kaijuRadar")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "radarSweep"
        )
        angle
    } else {
        0f
    }

    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 12f), 0f) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.5f, h * 0.43f)
        val minDim = min(w, h)
        val maxRadarR = minDim * 0.68f

        // Subtle radial ambient sonar glow
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to palette.accent.copy(alpha = 0.08f),
                    0.45f to palette.primary.copy(alpha = 0.04f),
                    1.0f to Color.Transparent
                ),
                center = center,
                radius = maxRadarR
            ),
            radius = maxRadarR,
            center = center
        )

        // Concentric sonar/radar rings
        val ringFractions = floatArrayOf(0.18f, 0.30f, 0.43f, 0.56f, 0.69f)
        ringFractions.forEachIndexed { index, frac ->
            val r = minDim * frac
            val isAccentRing = index == 2
            drawCircle(
                color = if (isAccentRing) {
                    palette.accent.copy(alpha = 0.16f)
                } else {
                    palette.primary.copy(alpha = 0.09f)
                },
                radius = r,
                center = center,
                style = Stroke(
                    width = if (isAccentRing) 1.3.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (index == 1 || index == 3) dashEffect else null
                )
            )
        }

        // Cardinal & diagonal tactical crosshairs
        val axisColor = palette.primary.copy(alpha = 0.07f)
        val diagColor = palette.primary.copy(alpha = 0.055f)
        val axisStroke = 1.dp.toPx()

        drawLine(axisColor, Offset(center.x, 0f), Offset(center.x, h), strokeWidth = axisStroke)
        drawLine(axisColor, Offset(0f, center.y), Offset(w, center.y), strokeWidth = axisStroke)

        val diagExtent = maxOf(w, h)
        drawLine(
            color = diagColor,
            start = Offset(center.x - diagExtent, center.y - diagExtent),
            end = Offset(center.x + diagExtent, center.y + diagExtent),
            strokeWidth = axisStroke
        )
        drawLine(
            color = diagColor,
            start = Offset(center.x + diagExtent, center.y - diagExtent),
            end = Offset(center.x - diagExtent, center.y + diagExtent),
            strokeWidth = axisStroke
        )

        // Degree ticks around the accent radar ring
        val tickRingR = minDim * 0.43f
        val tickLen = 6.dp.toPx()
        for (deg in 0 until 360 step 30) {
            val rad = deg * PI / 180.0
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            drawLine(
                color = palette.accent.copy(alpha = 0.22f),
                start = Offset(center.x + cosA * (tickRingR - tickLen * 0.5f), center.y + sinA * (tickRingR - tickLen * 0.5f)),
                end = Offset(center.x + cosA * (tickRingR + tickLen * 0.5f), center.y + sinA * (tickRingR + tickLen * 0.5f)),
                strokeWidth = 1.2.dp.toPx()
            )
        }

        // Lightweight animated 6s radar sweep beam + subtle trailing wedge
        if (animationsEnabled) {
            val sweepRadius = minDim * 0.62f
            rotate(degrees = sweepAngle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.85f to Color.Transparent,
                            0.96f to palette.accent.copy(alpha = 0.06f),
                            1.0f to palette.primary.copy(alpha = 0.14f)
                        ),
                        center = center
                    ),
                    radius = sweepRadius,
                    center = center
                )
                drawLine(
                    color = palette.accent.copy(alpha = 0.26f),
                    start = center,
                    end = Offset(center.x + sweepRadius, center.y),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun ContainmentCornerBrackets(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val arm = 18.dp.toPx()
        val stroke = 1.8.dp.toPx()
        val color = palette.accent.copy(alpha = 0.55f)
        val pipColor = palette.primary.copy(alpha = 0.45f)
        val pipInset = 6.dp.toPx()
        val pipRadius = 1.8.dp.toPx()

        // Top-Left ┌
        drawLine(color, Offset(0f, 0f), Offset(arm, 0f), strokeWidth = stroke)
        drawLine(color, Offset(0f, 0f), Offset(0f, arm), strokeWidth = stroke)
        drawCircle(pipColor, radius = pipRadius, center = Offset(pipInset, pipInset))

        // Top-Right ┐
        drawLine(color, Offset(w, 0f), Offset(w - arm, 0f), strokeWidth = stroke)
        drawLine(color, Offset(w, 0f), Offset(w, arm), strokeWidth = stroke)
        drawCircle(pipColor, radius = pipRadius, center = Offset(w - pipInset, pipInset))

        // Bottom-Left └
        drawLine(color, Offset(0f, h), Offset(arm, h), strokeWidth = stroke)
        drawLine(color, Offset(0f, h), Offset(0f, h - arm), strokeWidth = stroke)
        drawCircle(pipColor, radius = pipRadius, center = Offset(pipInset, h - pipInset))

        // Bottom-Right ┘
        drawLine(color, Offset(w, h), Offset(w - arm, h), strokeWidth = stroke)
        drawLine(color, Offset(w, h), Offset(w, h - arm), strokeWidth = stroke)
        drawCircle(pipColor, radius = pipRadius, center = Offset(w - pipInset, h - pipInset))
    }
}

@Composable
private fun ContainmentHeader(
    palette: KaijuPalette,
    guardianCode: String,
    showStatusTelemetry: Boolean,
    pagerModeActive: Boolean,
    networkLabel: String,
    batteryPercent: Int
) {
    KaijuPanel(
        modifier = Modifier.fillMaxWidth(),
        accentBorder = true,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(palette.accent)
                    )
                    Text(
                        text = "CONTAINMENT ACTIVE // $guardianCode",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = palette.headerBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    maxLines = 1
                )
            }

            if (showStatusTelemetry) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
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
                    Text(
                        text = "PGR: ${if (pagerModeActive) "ON" else "OFF"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pagerModeActive) palette.accent else palette.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun GlowingThemeDivider(
    palette: KaijuPalette,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.height(12.dp)
    ) {
        val w = size.width
        val cy = size.height * 0.5f

        val glowBrush = Brush.horizontalGradient(
            colorStops = arrayOf(
                0.0f to Color.Transparent,
                0.22f to palette.accent.copy(alpha = 0.40f),
                0.50f to palette.primary.copy(alpha = 0.85f),
                0.78f to palette.accent.copy(alpha = 0.40f),
                1.0f to Color.Transparent
            )
        )

        drawLine(
            brush = glowBrush,
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 3.dp.toPx()
        )
        drawLine(
            brush = glowBrush,
            start = Offset(0f, cy),
            end = Offset(w, cy),
            strokeWidth = 1.dp.toPx()
        )

        // Center tactical diamond node
        val r = 4.dp.toPx()
        val diamond = Path().apply {
            moveTo(w * 0.5f, cy - r)
            lineTo(w * 0.5f + r, cy)
            lineTo(w * 0.5f, cy + r)
            lineTo(w * 0.5f - r, cy)
            close()
        }
        drawPath(path = diamond, color = palette.accent)
        drawCircle(color = palette.primary, radius = 1.4.dp.toPx(), center = Offset(w * 0.5f, cy))
    }
}

@Composable
private fun HeroGuardianBeacon(
    palette: KaijuPalette,
    settings: LauncherSettings,
    isRoaring: Boolean,
    onEmblemClick: () -> Unit
) {
    val dashRing = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier.size(144.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                val outerR = size.minDimension * 0.48f
                val innerR = size.minDimension * 0.425f

                // Glowing radar aura around emblem
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to palette.accent.copy(alpha = if (isRoaring) 0.34f else 0.16f),
                            0.62f to palette.primary.copy(alpha = if (isRoaring) 0.18f else 0.08f),
                            1.0f to Color.Transparent
                        ),
                        center = c,
                        radius = outerR
                    ),
                    radius = outerR,
                    center = c
                )

                drawCircle(
                    color = palette.accent.copy(alpha = if (isRoaring) 0.90f else 0.46f),
                    radius = outerR,
                    center = c,
                    style = Stroke(width = if (isRoaring) 2.dp.toPx() else 1.4.dp.toPx())
                )
                drawCircle(
                    color = palette.primary.copy(alpha = 0.35f),
                    radius = innerR,
                    center = c,
                    style = Stroke(width = 1.dp.toPx(), pathEffect = dashRing)
                )
            }

            KaijuCrestEmblem(
                themeMode = settings.themeMode,
                emblem = settings.kaijuEmblem,
                isRoaring = isRoaring,
                onClick = onEmblemClick,
                size = 116.dp
            )
        }

        Text(
            text = "${settings.kaijuEmblem.code} // ${settings.kaijuEmblem.displayName}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (isRoaring) "<<< TITAN ROAR DETECTED >>>" else "TAP EMBLEM TO ROAR",
            style = MaterialTheme.typography.labelSmall,
            color = if (isRoaring) palette.accent else palette.muted
        )
    }
}

@Composable
private fun LockWeatherCard(
    palette: KaijuPalette,
    weatherState: WeatherUiState
) {
    KaijuPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "WEATHER TELEMETRY",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent
            )
            when (weatherState) {
                WeatherUiState.Loading -> {
                    Text(
                        text = "SYNCING ATMOSPHERIC DATA...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted
                    )
                }

                is WeatherUiState.Error -> {
                    Text(
                        text = "WEATHER OFFLINE // ${weatherState.message}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted
                    )
                }

                is WeatherUiState.Ready -> {
                    val data = weatherState.data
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

@Composable
private fun LockCalendarCard(
    palette: KaijuPalette,
    calendarState: CalendarUiState,
    use24HourClock: Boolean
) {
    KaijuPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    val badge = CalendarFormatter.formatEventCountdownBadge(next)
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
                                text = CalendarFormatter.formatEventTime(next, use24HourClock),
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

@Composable
private fun AuthorizationRail(
    palette: KaijuPalette,
    onUnlock: () -> Unit,
    animationsEnabled: Boolean
) {
    val pulseAlphaValue: Float
    val chevronOffsetValue: Float
    if (animationsEnabled) {
        val pulseTransition = rememberInfiniteTransition(label = "authChevron")
        val alpha by pulseTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "chevronAlpha"
        )
        val offsetY by pulseTransition.animateFloat(
            initialValue = 1f,
            targetValue = -3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "chevronOffset"
        )
        pulseAlphaValue = alpha
        chevronOffsetValue = offsetY
    } else {
        pulseAlphaValue = 0.85f
        chevronOffsetValue = 0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "\u25B2",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent.copy(alpha = pulseAlphaValue),
                modifier = Modifier.graphicsLayer { translationY = chevronOffsetValue.dp.toPx() }
            )
            Text(
                text = "SWIPE UP TO AUTHORIZE",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = palette.accent.copy(alpha = pulseAlphaValue)
            )
            Text(
                text = "\u25B2",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent.copy(alpha = pulseAlphaValue),
                modifier = Modifier.graphicsLayer { translationY = chevronOffsetValue.dp.toPx() }
            )
        }
        KaijuButton(
            label = "[UNLOCK]",
            onClick = onUnlock,
            filled = true,
            accent = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
