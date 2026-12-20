package io.github.bigknoxy.dumbkaiju.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.provider.CalendarContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.AppFolder
import io.github.bigknoxy.dumbkaiju.data.AppIconCache
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.data.ClockFormatter
import io.github.bigknoxy.dumbkaiju.data.EssentialAppsViewMode
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.SwipeRightFeedMode
import io.github.bigknoxy.dumbkaiju.data.readBatteryPercent
import io.github.bigknoxy.dumbkaiju.data.readNetworkLabel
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
import kotlin.math.abs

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
    onOpenIntelFeed: () -> Unit,
    onOpenGoogleFeed: () -> Unit,
    onOpenPluginsHub: () -> Unit,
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

    val formattedClock = remember(nowMillis, uiState.settings.use24HourClock) {
        ClockFormatter.format(
            epochMillis = nowMillis,
            use24Hour = uiState.settings.use24HourClock,
            includeSeconds = true
        )
    }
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

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    val installedByPkg = remember(uiState.installedApps) {
        uiState.installedApps.associateBy { it.packageName }
    }
    val channelItems = remember(uiState.settings.appFolders, uiState.essentialApps, installedByPkg) {
        buildList {
            uiState.settings.appFolders.forEach { folder ->
                val resolvedApps = folder.packageNames.mapNotNull { installedByPkg[it] }
                add(EssentialChannelItem.Folder(folder = folder, apps = resolvedApps))
            }
            uiState.essentialApps.forEach { app ->
                add(EssentialChannelItem.App(app = app))
            }
        }
    }

    val currentSwipeDownEnabled by rememberUpdatedState(uiState.settings.gestureSwipeDownNotifications)
    val currentSwipeUpEnabled by rememberUpdatedState(uiState.settings.gestureSwipeUpApps)
    val currentSwipeRightEnabled by rememberUpdatedState(uiState.settings.gestureSwipeLeftFeed)
    val currentSwipeRightMode by rememberUpdatedState(uiState.settings.swipeRightFeedMode)
    val currentOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val currentOnOpenIntelFeed by rememberUpdatedState(onOpenIntelFeed)
    val currentOnOpenGoogleFeed by rememberUpdatedState(onOpenGoogleFeed)

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val thresholdPx = 80.dp.toPx()
                var totalDragX = 0f
                var totalDragY = 0f

                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDragCancel = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDragEnd = {
                        val absX = abs(totalDragX)
                        val absY = abs(totalDragY)
                        if (absY > absX && absY >= thresholdPx) {
                            if (totalDragY > 0f && currentSwipeDownEnabled) {
                                expandNotificationShade(context)
                            } else if (totalDragY < 0f && currentSwipeUpEnabled) {
                                currentOnOpenDrawer()
                            }
                        } else if (absX > absY && absX >= thresholdPx) {
                            if (totalDragX > 0f && currentSwipeRightEnabled) {
                                when (currentSwipeRightMode) {
                                    SwipeRightFeedMode.KAIJU_INTEL -> currentOnOpenIntelFeed()
                                    SwipeRightFeedMode.GOOGLE_APP -> currentOnOpenGoogleFeed()
                                }
                            }
                        }
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDrag = { _, dragAmount ->
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                    }
                )
            }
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
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = formattedClock.timeText,
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.primary,
                            maxLines = 1
                        )
                        if (formattedClock.amPm != null) {
                            Text(
                                text = formattedClock.amPm,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 14.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = palette.primary.copy(alpha = 0.65f),
                                modifier = Modifier.padding(bottom = 7.dp),
                                maxLines = 1
                            )
                        }
                    }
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
                },
                onOpenWeatherApp = { openWeatherApp(context) }
            )
        }

        if (uiState.settings.showCalendarCard) {
            CalendarTelemetryCard(
                calendarState = uiState.calendarState,
                onRequestCalendarPermission = {
                    calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
                },
                onRefreshCalendar = onRefreshCalendar,
                onOpenCalendarApp = { openCalendarApp(context) }
            )
        }

        // User-curated Essential Apps & Folders (List or Themed 4-Column Icon Grid)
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
                        text = "ESSENTIAL CHANNELS [${channelItems.size}/${LauncherSettings.MAX_ESSENTIAL_SLOTS}]",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "HOLD TO UNPIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (channelItems.isEmpty()) {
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
                                    text = "OPEN [APPS] AND LONG-PRESS AN APP TO PIN UP TO ${LauncherSettings.MAX_ESSENTIAL_SLOTS} SLOTS.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.muted
                                )
                            }
                        }
                    } else if (uiState.settings.essentialAppsViewMode == EssentialAppsViewMode.ICONS) {
                        val iconColorFilter = remember(palette) { buildThemeIconColorFilter(palette) }
                        val rows = remember(channelItems) { channelItems.chunked(4) }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowItems.forEach { item ->
                                        when (item) {
                                            is EssentialChannelItem.Folder -> {
                                                EssentialFolderTile(
                                                    folder = item.folder,
                                                    appCount = item.apps.size,
                                                    onClick = { activeFolderId = item.folder.id },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }

                                            is EssentialChannelItem.App -> {
                                                val isRestricted =
                                                    item.app.packageName in uiState.settings.restrictedPackages
                                                EssentialIconTile(
                                                    app = item.app,
                                                    isRestricted = isRestricted,
                                                    iconColorFilter = iconColorFilter,
                                                    onClick = { onAppClick(item.app) },
                                                    onLongClick = { onUnpinEssential(item.app.packageName) },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    }
                                    repeat(4 - rowItems.size) {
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
                            channelItems.forEachIndexed { index, item ->
                                when (item) {
                                    is EssentialChannelItem.Folder -> {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(palette.surfaceElevated)
                                                .border(
                                                    width = palette.borderWidthDp.dp,
                                                    color = palette.accent
                                                )
                                                .clickable { activeFolderId = item.folder.id }
                                                .padding(horizontal = 12.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "[DIR] ${item.folder.name.uppercase(Locale.US)} (${item.apps.size})",
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = ">",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.accent,
                                                modifier = Modifier.padding(start = 8.dp)
                                            )
                                        }
                                    }

                                    is EssentialChannelItem.App -> {
                                        val isRestricted =
                                            item.app.packageName in uiState.settings.restrictedPackages
                                        EssentialAppListRow(
                                            slotNumber = (index + 1).toString().padStart(2, '0'),
                                            app = item.app,
                                            isRestricted = isRestricted,
                                            onClick = { onAppClick(item.app) },
                                            onLongClick = { onUnpinEssential(item.app.packageName) }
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
                    horizontalArrangement = Arrangement.spacedBy(if (uiState.settings.hasAnyPluginEnabled) 6.dp else 8.dp)
                ) {
                    if (uiState.settings.hasAnyPluginEnabled) {
                        KaijuButton(
                            label = "[SETTINGS]",
                            onClick = onOpenSettings,
                            horizontalPadding = 6.dp,
                            modifier = Modifier.weight(1f)
                        )
                        KaijuButton(
                            label = "[PLUGINS]",
                            onClick = onOpenPluginsHub,
                            horizontalPadding = 6.dp,
                            modifier = Modifier.weight(1f)
                        )
                        KaijuButton(
                            label = "[APPS]",
                            onClick = onOpenDrawer,
                            accent = true,
                            horizontalPadding = 6.dp,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        KaijuButton(
                            label = "[SETTINGS]",
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f)
                        )
                        KaijuButton(
                            label = "[APPS]",
                            onClick = onOpenDrawer,
                            accent = true,
                            modifier = Modifier.weight(1.25f)
                        )
                    }
                }
            }
        }
    }

    val activeFolder = activeFolderId?.let { id ->
        uiState.settings.appFolders.firstOrNull { it.id == id }
    }
    if (activeFolder != null) {
        val folderApps = remember(activeFolder, installedByPkg) {
            activeFolder.packageNames.mapNotNull { installedByPkg[it] }
        }
        FolderContentsDialog(
            folder = activeFolder,
            apps = folderApps,
            viewMode = uiState.settings.essentialAppsViewMode,
            restrictedPackages = uiState.settings.restrictedPackages,
            onAppClick = { app ->
                activeFolderId = null
                onAppClick(app)
            },
            onDismiss = { activeFolderId = null }
        )
    }
}

private sealed interface EssentialChannelItem {
    data class Folder(val folder: AppFolder, val apps: List<AppInfo>) : EssentialChannelItem
    data class App(val app: AppInfo) : EssentialChannelItem
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ThemedChannelTileFrame(
    label: String,
    isAccentHighlight: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    iconContent: @Composable BoxScope.(KaijuThemeMode) -> Unit
) {
    val palette = LocalKaijuPalette.current
    val themeMode = LocalKaijuThemeMode.current

    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }

    val tileModifier = when (themeMode) {
        KaijuThemeMode.SHOWA_CRT -> {
            val reticleColor = if (isAccentHighlight) palette.accent else palette.primary
            val borderColor = if (isAccentHighlight) palette.accent else Color(0xFF1F6B1F)
            modifier
                .background(Color(0xFF041204))
                .border(width = 1.dp, color = borderColor)
                .drawBehind {
                    val len = 5.5.dp.toPx()
                    val stroke = 1.5.dp.toPx()
                    val inset = stroke / 2f
                    val w = size.width
                    val h = size.height
                    drawLine(reticleColor, Offset(inset, inset), Offset(len, inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(inset, inset), Offset(inset, len), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(w - len, inset), Offset(w - inset, inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(w - inset, inset), Offset(w - inset, len), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(inset, h - inset), Offset(len, h - inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(inset, h - len), Offset(inset, h - inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(w - len, h - inset), Offset(w - inset, h - inset), strokeWidth = stroke)
                    drawLine(reticleColor, Offset(w - inset, h - len), Offset(w - inset, h - inset), strokeWidth = stroke)
                }
                .then(clickModifier)
                .padding(horizontal = 4.dp, vertical = 6.dp)
        }

        KaijuThemeMode.HEISEI_SHIN -> {
            val warningRed = Color(0xFFE60012)
            val borderColor = if (isAccentHighlight) warningRed else palette.border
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
                    if (isAccentHighlight) {
                        val bottomRightNotch = Path().apply {
                            moveTo(size.width, size.height)
                            lineTo(size.width - notch, size.height)
                            lineTo(size.width, size.height - notch)
                            close()
                        }
                        drawPath(bottomRightNotch, color = warningRed)
                    }
                }
                .then(clickModifier)
                .padding(horizontal = 4.dp, vertical = 6.dp)
        }

        KaijuThemeMode.PIXEL_8BIT -> {
            val outerBezelColor = Color(0xFF0F380F)
            val innerBezelColor = if (isAccentHighlight) Color(0xFF0F380F) else Color(0xFF306230)
            modifier
                .background(Color(0xFF9BBC0F))
                .border(width = 2.dp, color = outerBezelColor)
                .padding(2.dp)
                .background(Color(0xFF8BAC0F))
                .border(width = if (isAccentHighlight) 1.5.dp else 1.dp, color = innerBezelColor)
                .then(clickModifier)
                .padding(horizontal = 3.dp, vertical = 4.dp)
        }
    }

    val labelColor = when (themeMode) {
        KaijuThemeMode.PIXEL_8BIT -> Color(0xFF0F380F)
        KaijuThemeMode.HEISEI_SHIN -> if (isAccentHighlight) Color(0xFFE60012) else Color(0xFFFFFFFF)
        KaijuThemeMode.SHOWA_CRT -> if (isAccentHighlight) palette.accent else palette.primary
    }

    Column(
        modifier = tileModifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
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
            iconContent(themeMode)
        }
        Text(
            text = label.uppercase(Locale.US),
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

@Composable
private fun EssentialFolderTile(
    folder: AppFolder,
    appCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current

    ThemedChannelTileFrame(
        label = folder.name,
        isAccentHighlight = true,
        onClick = onClick,
        modifier = modifier
    ) { themeMode ->
        val outlineColor = when (themeMode) {
            KaijuThemeMode.PIXEL_8BIT -> Color(0xFF0F380F)
            KaijuThemeMode.HEISEI_SHIN -> Color(0xFFFFFFFF)
            KaijuThemeMode.SHOWA_CRT -> palette.primary
        }
        val accentColor = when (themeMode) {
            KaijuThemeMode.PIXEL_8BIT -> Color(0xFF306230)
            KaijuThemeMode.HEISEI_SHIN -> Color(0xFFE60012)
            KaijuThemeMode.SHOWA_CRT -> palette.accent
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stroke = 1.6.dp.toPx()

            val folderPath = Path().apply {
                moveTo(w * 0.08f, h * 0.16f)
                lineTo(w * 0.42f, h * 0.16f)
                lineTo(w * 0.50f, h * 0.28f)
                lineTo(w * 0.92f, h * 0.28f)
                lineTo(w * 0.92f, h * 0.86f)
                lineTo(w * 0.08f, h * 0.86f)
                close()
            }
            drawPath(
                path = folderPath,
                color = outlineColor.copy(alpha = 0.14f)
            )
            drawPath(
                path = folderPath,
                color = outlineColor,
                style = Stroke(width = stroke)
            )
            drawLine(
                color = accentColor,
                start = Offset(w * 0.12f, h * 0.34f),
                end = Offset(w * 0.88f, h * 0.34f),
                strokeWidth = stroke
            )
        }

        Text(
            text = "[$appCount]",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                lineHeight = 10.sp
            ),
            fontWeight = FontWeight.Bold,
            color = accentColor,
            maxLines = 1,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun EssentialIconTile(
    app: AppInfo,
    isRestricted: Boolean,
    iconColorFilter: ColorFilter,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current
    val iconBitmap by produceState<ImageBitmap?>(
        initialValue = AppIconCache.getCached(app.packageName),
        key1 = app.packageName
    ) {
        if (value == null) {
            value = AppIconCache.loadIcon(context, app.packageName)
        }
    }

    ThemedChannelTileFrame(
        label = app.label,
        isAccentHighlight = isRestricted,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier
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
}

@Composable
private fun FolderContentsDialog(
    folder: AppFolder,
    apps: List<AppInfo>,
    viewMode: EssentialAppsViewMode,
    restrictedPackages: Set<String>,
    onAppClick: (AppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKaijuPalette.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .background(palette.background)
                .border(width = (palette.borderWidthDp + 1f).dp, color = palette.accent)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "[DIR] ${folder.name.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Text(
                    text = "[${apps.size}]",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.muted
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (apps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = palette.borderWidthDp.dp, color = palette.border)
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "FOLDER EMPTY // ASSIGN APPS IN [SETTINGS]",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                } else if (viewMode == EssentialAppsViewMode.ICONS) {
                    val iconColorFilter = remember(palette) { buildThemeIconColorFilter(palette) }
                    val rows = remember(apps) { apps.chunked(4) }
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rows.forEach { rowApps ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                rowApps.forEach { app ->
                                    EssentialIconTile(
                                        app = app,
                                        isRestricted = app.packageName in restrictedPackages,
                                        iconColorFilter = iconColorFilter,
                                        onClick = { onAppClick(app) },
                                        onLongClick = null,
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
                        apps.forEachIndexed { index, app ->
                            EssentialAppListRow(
                                slotNumber = (index + 1).toString().padStart(2, '0'),
                                app = app,
                                isRestricted = app.packageName in restrictedPackages,
                                onClick = { onAppClick(app) }
                            )
                        }
                    }
                }
            }

            KaijuButton(
                label = "[CLOSE]",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EssentialAppListRow(
    slotNumber: String,
    app: AppInfo,
    isRestricted: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    val palette = LocalKaijuPalette.current
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surfaceElevated)
            .border(
                width = palette.borderWidthDp.dp,
                color = if (isRestricted) palette.accent else palette.border
            )
            .then(clickModifier)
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

@SuppressLint("WrongConstant", "PrivateApi")
private fun expandNotificationShade(context: Context) {
    runCatching {
        val statusBarService = context.getSystemService("statusbar") ?: return@runCatching
        val statusBarManager = Class.forName("android.app.StatusBarManager")
        val expandMethod = statusBarManager.getMethod("expandNotificationsPanel")
        expandMethod.invoke(statusBarService)
    }
}

private fun tryStartActivity(context: Context, intent: Intent): Boolean {
    return runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.isSuccess
}

private fun openWeatherApp(context: Context) {
    val packageManager = context.packageManager
    val directPackages = listOf(
        "com.google.android.apps.weather",
        "com.sec.android.daemonapp"
    )
    for (pkg in directPackages) {
        val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
        if (launchIntent != null && tryStartActivity(context, launchIntent)) {
            return
        }
    }
    val googleWeatherIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("dynact://velour/weather/ProxyActivity")
    ).setPackage("com.google.android.googlequicksearchbox")
    if (tryStartActivity(context, googleWeatherIntent)) {
        return
    }
    val webFallbackIntent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("https://www.google.com/search?q=weather")
    )
    tryStartActivity(context, webFallbackIntent)
}

private fun openCalendarApp(context: Context) {
    val categoryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
    if (tryStartActivity(context, categoryIntent)) {
        return
    }
    val timeUri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
    val viewFallbackIntent = Intent(Intent.ACTION_VIEW, timeUri)
    tryStartActivity(context, viewFallbackIntent)
}
