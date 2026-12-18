package io.github.bigknoxy.dumbkaiju.ui.screens

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.EssentialAppsViewMode
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.ui.LauncherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuCrestEmblem
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuEmblem
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuScreenHeader
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.paletteForMode
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    onNavigateHome: () -> Unit,
    onSelectTheme: (KaijuThemeMode) -> Unit,
    onToggleScanlines: (Boolean) -> Unit,
    onToggleHideStatusBar: (Boolean) -> Unit,
    onSelectEmblem: (KaijuEmblem) -> Unit,
    onToggleRoarSound: (Boolean) -> Unit,
    onToggleWeatherCard: (Boolean) -> Unit,
    onToggleCalendarCard: (Boolean) -> Unit,
    onSelectEssentialAppsViewMode: (EssentialAppsViewMode) -> Unit,
    onSelectDefaultMusicApp: (String) -> Unit,
    onOpenDndPolicySettings: () -> Unit,
    onTogglePauseCodeEnabled: (Boolean) -> Unit,
    onSelectPauseCodeLength: (Int) -> Unit,
    onSavePauseCode: (String) -> Unit,
    onToggleEssential: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current
    val settings = uiState.settings

    var codeDraft by remember(settings.pauseCode, settings.pauseCodeLength) {
        mutableStateOf(settings.pauseCode)
    }
    var codeError by remember { mutableStateOf<String?>(null) }
    var showAppListsDialog by remember { mutableStateOf(false) }

    var isPreviewRoaring by remember { mutableStateOf(false) }
    var previewRoarCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(previewRoarCount) {
        if (previewRoarCount > 0) {
            isPreviewRoaring = false
            delay(16L)
            isPreviewRoaring = true
            delay(950L)
            isPreviewRoaring = false
        }
    }

    var isDefaultHome by remember {
        mutableStateOf(isHoldingHomeRole(context))
    }

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultHome = isHoldingHomeRole(context)
    }

    fun requestDefaultHomeApp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService(RoleManager::class.java)
            if (roleManager != null &&
                roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
                !roleManager.isRoleHeld(RoleManager.ROLE_HOME)
            ) {
                homeRoleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME))
                return
            }
        }
        val fallback = Intent(Settings.ACTION_HOME_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KaijuScreenHeader(
            title = "SYSTEM CONFIG // SETTINGS",
            onBack = onNavigateHome
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Theme Switcher & Scanlines
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "DISPLAY THEME MATRIX",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )

                    KaijuThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        val modePalette = paletteForMode(mode)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (selected) palette.surfaceElevated else palette.surface)
                                .border(
                                    width = palette.borderWidthDp.dp,
                                    color = if (selected) palette.accent else palette.border
                                )
                                .clickable { onSelectTheme(mode) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (selected) "[*] ${modePalette.displayName}" else "[ ] ${modePalette.displayName}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) palette.accent else palette.primary
                                )
                                Text(
                                    text = modePalette.headerBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .background(modePalette.background)
                                    .border(1.dp, modePalette.primary)
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "Aa",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = modePalette.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CRT SCANLINE OVERLAY",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primary
                            )
                            Text(
                                text = if (settings.themeMode == KaijuThemeMode.SHOWA_CRT) {
                                    "ACTIVE IN SHOWA CRT MODE"
                                } else {
                                    "APPLIES WHEN SHOWA CRT IS SELECTED"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        KaijuButton(
                            label = if (settings.scanlinesEnabled) "[ON]" else "[OFF]",
                            onClick = { onToggleScanlines(!settings.scanlinesEnabled) },
                            filled = settings.scanlinesEnabled,
                            accent = settings.scanlinesEnabled
                        )
                    }
                }
            }

            // System Status Bar Visibility
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "DISPLAY // SYSTEM STATUS BAR",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "SWIPE DOWN FROM TOP EDGE ANYTIME TO PEEK NOTIFICATIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    KaijuButton(
                        label = if (settings.hideStatusBar) "[HIDE TOP BAR: ON]" else "[HIDE TOP BAR: OFF]",
                        onClick = { onToggleHideStatusBar(!settings.hideStatusBar) },
                        filled = settings.hideStatusBar,
                        accent = settings.hideStatusBar,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Telemetry Cards (Weather & Calendar)
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "HOME TELEMETRY CARDS",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "WEATHER TELEMETRY",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primary
                            )
                            Text(
                                text = "CURRENT CONDITIONS + 3-DAY FORECAST",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        KaijuButton(
                            label = if (settings.showWeatherCard) "[ON]" else "[OFF]",
                            onClick = { onToggleWeatherCard(!settings.showWeatherCard) },
                            filled = settings.showWeatherCard,
                            accent = settings.showWeatherCard
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CALENDAR TELEMETRY",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primary
                            )
                            Text(
                                text = "NEXT EVENT + 7-DAY UPCOMING AGENDA",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                        KaijuButton(
                            label = if (settings.showCalendarCard) "[ON]" else "[OFF]",
                            onClick = { onToggleCalendarCard(!settings.showCalendarCard) },
                            filled = settings.showCalendarCard,
                            accent = settings.showCalendarCard
                        )
                    }
                }
            }

            // 2. Guardian Emblem Selector (8 Tactical Kaiju Guardians)
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GUARDIAN EMBLEM SELECTOR",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                        Text(
                            text = settings.kaijuEmblem.code,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.primary
                        )
                    }

                    Text(
                        text = "ACTIVE: ${settings.kaijuEmblem.code} // ${settings.kaijuEmblem.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )

                    val emblemRows = remember { KaijuEmblem.entries.chunked(2) }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        emblemRows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowItems.forEach { emblem ->
                                    val selected = settings.kaijuEmblem == emblem
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .background(if (selected) palette.surfaceElevated else palette.surface)
                                            .border(
                                                width = if (selected) (palette.borderWidthDp + 1f).dp else palette.borderWidthDp.dp,
                                                color = if (selected) palette.accent else palette.border
                                            )
                                            .clickable { onSelectEmblem(emblem) }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        KaijuCrestEmblem(
                                            themeMode = settings.themeMode,
                                            emblem = emblem,
                                            isRoaring = selected && isPreviewRoaring,
                                            size = 44.dp
                                        )
                                        Text(
                                            text = if (selected) "[*] ${emblem.code}" else emblem.code,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) palette.accent else palette.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = emblem.displayName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) palette.primary else palette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Audio // Kaiju Roar Sound
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "AUDIO // KAIJU ROAR SOUND",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "SYNTHESIZED RETRO ROAR ON EMBLEM TAP",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KaijuButton(
                            label = if (settings.roarSoundEnabled) "[SOUND: ON]" else "[SOUND: OFF]",
                            onClick = { onToggleRoarSound(!settings.roarSoundEnabled) },
                            filled = settings.roarSoundEnabled,
                            accent = settings.roarSoundEnabled,
                            modifier = Modifier.weight(1f)
                        )
                        KaijuButton(
                            label = "[TEST ROAR]",
                            onClick = {
                                previewRoarCount++
                                KaijuRoarSynthesizer.playRoar()
                            },
                            accent = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Media // Default Audio App
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                val resolvedMusicApp = uiState.resolveDefaultMusicApp()
                val autoSelected = settings.defaultMusicPackage.isEmpty()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "MEDIA // DEFAULT AUDIO APP",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = if (autoSelected) {
                            "ACTIVE: AUTO-DETECT (${resolvedMusicApp?.label?.uppercase(Locale.US) ?: "NONE FOUND"})"
                        } else {
                            "ACTIVE: ${resolvedMusicApp?.label?.uppercase(Locale.US) ?: settings.defaultMusicPackage}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    KaijuButton(
                        label = if (autoSelected) "[*] AUTO-DETECT" else "[AUTO-DETECT]",
                        onClick = { onSelectDefaultMusicApp("") },
                        filled = autoSelected,
                        accent = autoSelected,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (uiState.musicApps.isEmpty()) {
                        Text(
                            text = "NO AUDIO APPS DETECTED ON DEVICE",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                    } else {
                        uiState.musicApps.forEach { app ->
                            val selected = settings.defaultMusicPackage == app.packageName
                            KaijuButton(
                                label = if (selected) {
                                    "[*] ${app.label.uppercase(Locale.US)}"
                                } else {
                                    app.label.uppercase(Locale.US)
                                },
                                onClick = { onSelectDefaultMusicApp(app.packageName) },
                                filled = selected,
                                accent = selected,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // 4. Pause Code Configuration
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PAUSE CODE AUTHORIZATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                        KaijuButton(
                            label = if (settings.pauseCodeEnabled) "[ENABLED]" else "[DISABLED]",
                            onClick = { onTogglePauseCodeEnabled(!settings.pauseCodeEnabled) },
                            filled = settings.pauseCodeEnabled,
                            accent = settings.pauseCodeEnabled
                        )
                    }

                    Text(
                        text = "CODE LENGTH (DIGITS)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LauncherSettings.VALID_CODE_LENGTHS.forEach { length ->
                            val selected = settings.pauseCodeLength == length
                            KaijuButton(
                                label = "$length DIGITS",
                                onClick = {
                                    codeError = null
                                    onSelectPauseCodeLength(length)
                                },
                                filled = selected,
                                accent = selected,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Text(
                        text = "CUSTOM PAUSE CODE (${settings.pauseCodeLength} DIGITS)",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(palette.surfaceElevated)
                                .border(width = palette.borderWidthDp.dp, color = palette.border)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            BasicTextField(
                                value = codeDraft,
                                onValueChange = { input ->
                                    val digits = input.filter { it.isDigit() }
                                        .take(settings.pauseCodeLength)
                                    codeDraft = digits
                                    codeError = null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.primary),
                                cursorBrush = SolidColor(palette.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        KaijuButton(
                            label = "[APPLY]",
                            onClick = {
                                if (codeDraft.length != settings.pauseCodeLength) {
                                    codeError = "MUST BE EXACTLY ${settings.pauseCodeLength} DIGITS"
                                } else {
                                    codeError = null
                                    onSavePauseCode(codeDraft)
                                }
                            },
                            accent = true
                        )
                    }

                    if (codeError != null) {
                        Text(
                            text = codeError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.danger
                        )
                    }
                }
            }

            // 3. Manage Essential vs Restricted Apps
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "ESSENTIAL VS RESTRICTED APPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "ESSENTIAL: ${settings.essentialPackages.size}/${LauncherSettings.MAX_ESSENTIAL_SLOTS}  //  RESTRICTED: ${settings.restrictedPackages.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.primary
                    )
                    Text(
                        text = "ESSENTIAL APPS VIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isList = settings.essentialAppsViewMode == EssentialAppsViewMode.LIST
                        val isIcons = settings.essentialAppsViewMode == EssentialAppsViewMode.ICONS
                        KaijuButton(
                            label = if (isList) "[*] LIST" else "[LIST]",
                            onClick = { onSelectEssentialAppsViewMode(EssentialAppsViewMode.LIST) },
                            filled = isList,
                            accent = isList,
                            modifier = Modifier.weight(1f)
                        )
                        KaijuButton(
                            label = if (isIcons) "[*] ICONS" else "[ICONS]",
                            onClick = { onSelectEssentialAppsViewMode(EssentialAppsViewMode.ICONS) },
                            filled = isIcons,
                            accent = isIcons,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    KaijuButton(
                        label = "[MANAGE APP LISTS]",
                        onClick = { showAppListsDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 4. DND Policy Access for Pager Mode
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PAGER MODE // DO NOT DISTURB POLICY",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Text(
                        text = if (uiState.hasNotificationPolicyAccess) {
                            "POLICY ACCESS: GRANTED"
                        } else {
                            "POLICY ACCESS: REQUIRED FOR PRIORITY DND"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (uiState.hasNotificationPolicyAccess) palette.primary else palette.danger
                    )
                    KaijuButton(
                        label = "[DND ACCESS SETTINGS]",
                        onClick = onOpenDndPolicySettings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 5. Set as Default Home App
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "DEFAULT HOME LAUNCHER",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Text(
                            text = if (isDefaultHome) {
                                "STATUS: ACTIVE DEFAULT HOME"
                            } else {
                                "STATUS: NOT DEFAULT HOME"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primary
                        )
                    }
                    KaijuButton(
                        label = "[SET AS DEFAULT HOME APP]",
                        onClick = { requestDefaultHomeApp() },
                        filled = !isDefaultHome,
                        accent = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 6. System Update
            KaijuPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(12.dp)
            ) {
                val availableUpdate = uiState.availableUpdate
                val updateStatus = when {
                    uiState.isCheckingForUpdate -> "CHECKING..."
                    uiState.isDownloadingUpdate -> "DOWNLOADING ${uiState.downloadProgress ?: 0}%"
                    availableUpdate != null -> "v${availableUpdate.version} AVAILABLE"
                    uiState.updateStatusText != null -> uiState.updateStatusText
                    settings.lastUpdateCheckMs > 0L -> "UP TO DATE"
                    else -> "UP TO DATE"
                }
                val isErrorStatus = updateStatus.startsWith("CHECK FAILED") ||
                    updateStatus.startsWith("UPDATE FAILED")

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SYSTEM UPDATE",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.accent
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CURRENT: v${uiState.installedVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primary
                        )
                        Text(
                            text = updateStatus,
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                availableUpdate != null -> palette.accent
                                isErrorStatus -> palette.danger
                                else -> palette.muted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    KaijuButton(
                        label = if (uiState.isCheckingForUpdate) "[CHECKING...]" else "[CHECK FOR UPDATES]",
                        onClick = onCheckForUpdates,
                        enabled = !uiState.isCheckingForUpdate && !uiState.isDownloadingUpdate,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (availableUpdate != null) {
                        KaijuButton(
                            label = if (uiState.isDownloadingUpdate) {
                                "[DOWNLOADING ${uiState.downloadProgress ?: 0}%]"
                            } else {
                                "[DOWNLOAD & INSTALL]"
                            },
                            onClick = onDownloadAndInstallUpdate,
                            filled = true,
                            accent = true,
                            enabled = !uiState.isDownloadingUpdate,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showAppListsDialog) {
        ManageAppListsDialog(
            uiState = uiState,
            onToggleEssential = onToggleEssential,
            onToggleRestricted = onToggleRestricted,
            onDismiss = { showAppListsDialog = false }
        )
    }
}

@Composable
private fun ManageAppListsDialog(
    uiState: LauncherUiState,
    onToggleEssential: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val essentialSet = uiState.settings.essentialPackages
    val restrictedSet = uiState.settings.restrictedPackages

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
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
                    text = "APP LISTS [${essentialSet.size}/${LauncherSettings.MAX_ESSENTIAL_SLOTS} ESS]",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.accent
                )
                KaijuButton(
                    label = "[DONE]",
                    onClick = onDismiss
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(420.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = uiState.installedApps,
                    key = { it.packageName }
                ) { app ->
                    val isEss = app.packageName in essentialSet
                    val isRst = app.packageName in restrictedSet
                    val essDisabled = !isEss && essentialSet.size >= LauncherSettings.MAX_ESSENTIAL_SLOTS

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.surface)
                            .border(width = palette.borderWidthDp.dp, color = palette.border)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = app.label.uppercase(Locale.US),
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            KaijuButton(
                                label = "ESS",
                                onClick = { onToggleEssential(app.packageName) },
                                filled = isEss,
                                enabled = !essDisabled
                            )
                            KaijuButton(
                                label = "RST",
                                onClick = { onToggleRestricted(app.packageName) },
                                filled = isRst,
                                accent = isRst
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isHoldingHomeRole(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
    return roleManager.isRoleAvailable(RoleManager.ROLE_HOME) &&
        roleManager.isRoleHeld(RoleManager.ROLE_HOME)
}
