package io.github.bigknoxy.dumbkaiju.ui.screens

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.ui.LauncherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuCrestEmblem
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.formatDuration
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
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
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current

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
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        text = palette.headerBadge,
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

        // Quick-access Status & Navigation Row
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
                label = "[APP DRAWER]",
                onClick = onOpenDrawer,
                accent = true,
                modifier = Modifier.weight(1.3f)
            )
            KaijuButton(
                label = "[SETTINGS]",
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        }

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

        // User-curated Essential Apps List (4-8 slots)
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

                if (uiState.essentialApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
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
                                text = "OPEN [APP DRAWER] AND LONG-PRESS AN APP TO PIN UP TO ${LauncherSettings.MAX_ESSENTIAL_SLOTS} SLOTS.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(
                            items = uiState.essentialApps,
                            key = { _, app -> app.packageName }
                        ) { index, app ->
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

        // Compact Retro Media Control Bar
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
    }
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
