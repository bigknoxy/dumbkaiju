package io.github.bigknoxy.dumbkaiju.ui.screens

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.AppIconCache
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.data.EssentialAppsViewMode
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.ui.LauncherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.CalendarTelemetryCard
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuCrestEmblem
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.WeatherTelemetryCard
import io.github.bigknoxy.dumbkaiju.ui.components.formatDuration
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.versionedHeaderBadge
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    onAppClick: (AppInfo) -> Unit,
    onUnpinEssential: (String) -> Unit,
    onTogglePagerMode: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenInsights: () -> Unit,
    onOpenSettings: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onOpenDefaultMusicApp: () -> Unit,
    onDismissStatus: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onRefreshWeather: () -> Unit,
    onRefreshCalendar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current

    val calendarPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onRefreshCalendar()
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onRefreshWeather()
        }
    }

    LaunchedEffect(Unit) {
        onCheckForUpdates()
    }

    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var batteryPercent by remember { mutableIntStateOf(readBatteryPercent(context)) }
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
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        context.registerReceiver(receiver, filter)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    var networkLabel by remember { mutableStateOf(readNetworkLabel(context)) }
    DisposableEffect(context) {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                networkLabel = readNetworkLabel(context)
            }

            override fun onLost(network: Network) {
                networkLabel = readNetworkLabel(context)
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                networkLabel = readNetworkLabel(context)
            }
        }
        runCatching { connectivityManager?.registerDefaultNetworkCallback(callback) }
        onDispose {
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
        }
    }

    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
    val dateFormat = remember { SimpleDateFormat("EEE // yyyy-MM-dd", Locale.US) }
    val currentDate = remember(nowMillis) { Date(nowMillis) }

    var isRoaring by remember { mutableStateOf(false) }
    var roarTriggerCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(roarTriggerCount) {
        if (roarTriggerCount > 0) {
            isRoaring = false
            delay(16L)
            isRoaring = true
            delay(1050L)
            isRoaring = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Telemetry / Theme Header
        KaijuPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = versionedHeaderBadge(
                            mode = uiState.settings.themeMode,
                            version = uiState.installedVersion
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "NET: $networkLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (networkLabel == "OFFLINE") palette.muted else palette.primary,
                            maxLines = 1
                        )
                        Text(
                            text = "BAT: ${batteryPercent.coerceIn(0, 100)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (batteryPercent <= 15) palette.danger else palette.primary,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = timeFormat.format(currentDate),
                        style = MaterialTheme.typography.displayLarge,
                        color = palette.primary
                    )
                    KaijuCrestEmblem(
                        themeMode = uiState.settings.themeMode,
                        emblem = uiState.settings.kaijuEmblem,
                        isRoaring = isRoaring,
                        onClick = {
                            roarTriggerCount++
                            if (uiState.settings.roarSoundEnabled) {
                                KaijuRoarSynthesizer.playRoar()
                            }
                        },
                        size = 56.dp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateFormat.format(currentDate).uppercase(Locale.US),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted
                    )
                    Text(
                        text = palette.statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "MODE: ${palette.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                    val screenTimeText = if (uiState.usageReport.hasAccess) {
                        "TODAY: ${formatDuration(uiState.usageReport.totalScreenTimeMillis)}"
                    } else {
                        "TODAY: --"
                    }
                    Text(
                        text = screenTimeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }

                AnimatedVisibility(
                    visible = isRoaring,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.accent)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "<<< TITAN ROAR DETECTED >>>",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = palette.onPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Optional Update / Status Banners & Telemetry Cards
        if (uiState.availableUpdate != null) {
            val updateLabel = if (uiState.isDownloadingUpdate) {
                "[DOWNLOADING ${uiState.downloadProgress ?: 0}%]"
            } else {
                "[UPDATE v${uiState.availableUpdate.version} READY — TAP TO INSTALL]"
            }
            KaijuPanel(
                accentBorder = true,
                backgroundColor = palette.surfaceElevated,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !uiState.isDownloadingUpdate, onClick = onInstallUpdate)
            ) {
                Text(
                    text = updateLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (uiState.statusMessage != null) {
            KaijuPanel(
                accentBorder = true,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(onClick = onDismissStatus)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "> ${uiState.statusMessage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "[X]",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
            }
        }

        if (uiState.settings.showWeatherCard) {
            WeatherTelemetryCard(
                weatherState = uiState.weatherState,
                onRefreshWeather = onRefreshWeather,
                onRequestLocationPermission = {
                    locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            )
        }

        if (uiState.settings.showCalendarCard) {
            CalendarTelemetryCard(
                calendarState = uiState.calendarState,
                onRequestCalendarPermission = {
                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                },
                onRefreshCalendar = onRefreshCalendar
            )
        }

        // User-curated Essential Apps (List or Themed 4-Column Icon Grid)
        KaijuPanel(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(10.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ESSENTIAL CHANNELS [${uiState.essentialApps.size}/${LauncherSettings.MAX_ESSENTIAL_SLOTS}]",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "HOLD TO UNPIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (uiState.essentialApps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(width = palette.borderWidthDp.dp, color = palette.border)
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "NO ESSENTIAL APPS PINNED",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.primary
                                )
                                Text(
                                    text = "OPEN [DRAWER] AND LONG-PRESS AN APP TO PIN UP TO ${LauncherSettings.MAX_ESSENTIAL_SLOTS} SLOTS.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted
                                )
                            }
                        }
                    } else if (uiState.settings.essentialAppsViewMode == EssentialAppsViewMode.ICONS) {
                        val iconColorFilter = remember(palette) { buildThemeIconColorFilter(palette) }
                        val rows = remember(uiState.essentialApps) { uiState.essentialApps.chunked(4) }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rows.forEach { rowApps ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowApps.forEach { app ->
                                        val isRestricted = app.packageName in uiState.settings.restrictedPackages
                                        EssentialIconTile(
                                            app = app,
                                            isRestricted = isRestricted,
                                            iconColorFilter = iconColorFilter,
                                            onClick = { onAppClick(app) },
                                            onLongClick = { onUnpinEssential(app.packageName) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    repeat(4 - rowApps.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.essentialApps.forEachIndexed { index, app ->
                                val isRestricted = app.packageName in uiState.settings.restrictedPackages
                                val slotNumber = (index + 1).toString().padStart(2, '0')
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.surfaceElevated)
                                        .border(
                                            width = palette.borderWidthDp.dp,
                                            color = if (isRestricted) palette.accent else palette.border
                                        )
                                        .combinedClickable(
                                            onClick = { onAppClick(app) },
                                            onLongClick = { onUnpinEssential(app.packageName) }
                                        )
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "$slotNumber. ${app.label.uppercase(Locale.US)}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = palette.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isRestricted) {
                                        Text(
                                            text = "[RST]",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.accent,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Retro Media Control Bar (pinned directly above Bottom Thumb-Access Dock)
        val resolvedMusicApp = uiState.resolveDefaultMusicApp()
        val mediaAppLabel = resolvedMusicApp?.label?.uppercase(Locale.US)
            ?: uiState.settings.defaultMusicPackage
                .takeIf { it.isNotBlank() }
                ?.uppercase(Locale.US)
            ?: "NO AUDIO APP"

        KaijuPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenDefaultMusicApp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "MEDIA // $mediaAppLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    KaijuButton(
                        label = "[OPEN]",
                        onClick = onOpenDefaultMusicApp,
                        accent = true
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (uiState.isMusicActive) "STREAM: ACTIVE" else "STREAM: STANDBY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.isMusicActive) palette.accent else palette.muted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KaijuButton(
                            label = "[<<]",
                            onClick = onMediaPrevious
                        )
                        KaijuButton(
                            label = "[>/||]",
                            onClick = onMediaPlayPause,
                            accent = uiState.isMusicActive
                        )
                        KaijuButton(
                            label = "[>>]",
                            onClick = onMediaNext
                        )
                    }
                }
            }
        }

        // Fixed Bottom Thumb-Access Dock
        KaijuPanel(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KaijuButton(
                        label = if (uiState.settings.pagerModeActive) "[PAGER: ON]" else "[PAGER: OFF]",
                        onClick = onTogglePagerMode,
                        filled = uiState.settings.pagerModeActive,
                        accent = uiState.settings.pagerModeActive,
                        modifier = Modifier.weight(1.25f)
                    )
                    KaijuButton(
                        label = "[INSIGHTS]",
                        onClick = onOpenInsights,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KaijuButton(
                        label = "[DRAWER]",
                        onClick = onOpenDrawer,
                        accent = true,
                        modifier = Modifier.weight(1.25f)
                    )
                    KaijuButton(
                        label = "[SETTINGS]",
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EssentialIconTile(
    app: AppInfo,
    isRestricted: Boolean,
    iconColorFilter: ColorFilter,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val themeMode = LocalKaijuThemeMode.current
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    val tileModifier = when (themeMode) {
        KaijuThemeMode.SHOWA_CRT -> {
            val reticleColor = if (isRestricted) palette.accent else palette.primary
            val borderColor = if (isRestricted) palette.accent else Color(0xFF1F6B1F)
            modifier
                .background(Color(0xFF041204))
                .border(width = 1.dp, color = borderColor)
                .drawBehind {
                    val len = 5.5.dp.toPx()
                    val stroke = 1.5.dp.toPx()
                    val inset = stroke / 2f
                    val w = size.width
                    val h = size.height
                    // ┌ top-left reticle tick
                    drawLine(reticleColor, Offset(inset, inset), Offset(len, inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(inset, inset), Offset(inset, len), strokeWidth = stroke)
                    // ┐ top-right reticle tick
                    drawLine(reticleColor, Offset(w - len, inset), Offset(w - inset, inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(w - inset, inset), Offset(w - inset, len), strokeWidth = stroke)
                    // └ bottom-left reticle tick
                    drawLine(reticleColor, Offset(inset, h - inset), Offset(len, h - inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(inset, h - len), Offset(inset, h - inset), strokeWidth = stroke)
                    // ┘ bottom-right reticle tick
                    drawLine(reticleColor, Offset(w - len, h - inset), Offset(w - inset, h - inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(w - inset, h - len), Offset(w - inset, h - inset), strokeWidth = stroke)
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 4.dp, vertical = 8.dp)
        }

        KaijuThemeMode.HEISEI_SHIN -> {
            val warningRed = Color(0xFFE60012)
            val borderColor = if (isRestricted) warningRed else palette.border
            modifier
                .background(Color(0xFF0D0D0D))
                .border(width = 1.dp, color = borderColor)
                .drawBehind {
                    val notch = 7.dp.toPx()
                    val topLeftNotch = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(notch, 0f)
                        lineTo(0f, notch)
                        close()
                    }
                    drawPath(topLeftNotch, color = warningRed)
                    if (isRestricted) {
                        val bottomRightNotch = Path().apply {
                            moveTo(size.width, size.height)
                            lineTo(size.width - notch, size.height)
                            lineTo(size.width, size.height - notch)
                            close()
                        }
                        drawPath(bottomRightNotch, color = warningRed)
                    }
                }
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 4.dp, vertical = 8.dp)
        }

        KaijuThemeMode.PIXEL_8BIT -> {
            val outerBezelColor = Color(0xFF0F380F)
            val innerBezelColor = if (isRestricted) Color(0xFF0F380F) else Color(0xFF306230)
            modifier
                .background(Color(0xFF9BBC0F))
                .border(width = 2.dp, color = outerBezelColor)
                .padding(2.dp)
                .background(Color(0xFF8BAC0F))
                .border(width = if (isRestricted) 1.5.dp else 1.dp, color = innerBezelColor)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .padding(horizontal = 3.dp, vertical = 6.dp)
        }
    }

    val labelColor = when (themeMode) {
        KaijuThemeMode.PIXEL_8BIT -> Color(0xFF0F380F)
        KaijuThemeMode.HEISEI_SHIN -> if (isRestricted) Color(0xFFE60012) else Color(0xFFFFFFFF)
        KaijuThemeMode.SHOWA_CRT -> if (isRestricted) palette.accent else palette.primary
    }

    Column(
        modifier = tileModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .then(
                    if (themeMode == KaijuThemeMode.SHOWA_CRT) {
                        Modifier.drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0x4D33FF33),
                                        Color(0x1833FF33),
                                        Color.Transparent
                                    ),
                                    center = center,
                                    radius = size.minDimension * 0.72f
                                ),
                                radius = size.minDimension * 0.72f
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap!!,
                    contentDescription = app.label,
                    colorFilter = iconColorFilter,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, palette.muted),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = app.label.take(2).uppercase(Locale.US),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.primary
                    )
                }
            }
        }
        Text(
            text = app.label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (themeMode == KaijuThemeMode.PIXEL_8BIT) FontWeight.Bold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private fun buildThemeIconColorFilter(palette: KaijuPalette): ColorFilter {
    val lowLumColor = if (palette.isLightBackground) palette.background else palette.surface
    val highLumColor = palette.primary
    val lr = 0.2126f
    val lg = 0.7152f
    val lb = 0.0722f
    val dr = highLumColor.red - lowLumColor.red
    val dg = highLumColor.green - lowLumColor.green
    val db = highLumColor.blue - lowLumColor.blue
    val matrix = ColorMatrix(
        floatArrayOf(
            lr * dr, lg * dr, lb * dr, 0f, lowLumColor.red * 255f,
            lr * dg, lg * dg, lb * dg, 0f, lowLumColor.green * 255f,
            lr * db, lg * db, lb * db, 0f, lowLumColor.blue * 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorFilter.colorMatrix(matrix)
}

private fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    return if (pct in 0..100) pct else 100
}

private fun readNetworkLabel(context: Context): String = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return@runCatching "OFFLINE"
    val activeNetwork = cm.activeNetwork ?: return@runCatching "OFFLINE"
    val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching "OFFLINE"
    when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELL"
        else -> "OFFLINE"
    }
}.getOrDefault("OFFLINE")
