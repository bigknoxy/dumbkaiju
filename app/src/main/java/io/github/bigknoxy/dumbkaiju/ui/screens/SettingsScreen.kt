package io.github.bigknoxy.dumbkaiju.ui.screens

import android.app.role.RoleManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.EssentialAppsViewMode
import io.github.bigknoxy.dumbkaiju.data.HerdrAuthMode
import io.github.bigknoxy.dumbkaiju.data.KaijuBackdropStyle
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.SwipeRightFeedMode
import io.github.bigknoxy.dumbkaiju.media.isNotificationListenerEnabled
import io.github.bigknoxy.dumbkaiju.terminal.HerdrKeyGenerator
import io.github.bigknoxy.dumbkaiju.ui.LauncherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.IntelFeedConfigSection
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

private enum class SettingsTab(val label: String) {
    LOOK("LOOK"),
    HOME("HOME"),
    PLUGINS("PLUGINS"),
    SYSTEM("SYSTEM")
}

@Composable
fun SettingsScreen(
    uiState: LauncherUiState,
    onNavigateHome: () -> Unit,
    onSelectTheme: (KaijuThemeMode) -> Unit,
    onSelectLockBackdrop: (KaijuBackdropStyle) -> Unit,
    onToggleScanlines: (Boolean) -> Unit,
    onToggleHideStatusBar: (Boolean) -> Unit,
    onSelectUse24HourClock: (Boolean) -> Unit,
    onSelectEmblem: (KaijuEmblem) -> Unit,
    onToggleRoarSound: (Boolean) -> Unit,
    onToggleWeatherCard: (Boolean) -> Unit,
    onToggleCalendarCard: (Boolean) -> Unit,
    onToggleGestureSwipeDownNotifications: (Boolean) -> Unit,
    onToggleGestureSwipeUpApps: (Boolean) -> Unit,
    onToggleGestureSwipeLeftFeed: (Boolean) -> Unit,
    onSelectSwipeRightFeedMode: (SwipeRightFeedMode) -> Unit,
    onSelectEssentialAppsViewMode: (EssentialAppsViewMode) -> Unit,
    onSelectDefaultMusicApp: (String) -> Unit,
    onOpenDndPolicySettings: () -> Unit,
    onTogglePauseCodeEnabled: (Boolean) -> Unit,
    onSelectPauseCodeLength: (Int) -> Unit,
    onSavePauseCode: (String) -> Unit,
    onToggleEssential: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    onCreateFolder: (String) -> Unit,
    onDeleteFolder: (String) -> Unit,
    onToggleAppInFolder: (String, String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadAndInstallUpdate: () -> Unit,
    onToggleLockScreen: (Boolean) -> Unit,
    onToggleLockPluginGuardian: (Boolean) -> Unit,
    onToggleLockPluginWeather: (Boolean) -> Unit,
    onToggleLockPluginCalendar: (Boolean) -> Unit,
    onToggleLockPluginStatus: (Boolean) -> Unit,
    onPreviewLockScreen: () -> Unit,
    onTogglePluginChecklist: (Boolean) -> Unit,
    onTogglePluginCountdown: (Boolean) -> Unit,
    onTogglePluginTimer: (Boolean) -> Unit,
    onTogglePluginArcade: (Boolean) -> Unit,
    onToggleIntelFeedTopic: (String) -> Unit,
    onAddIntelFeedKeyword: (String) -> Unit,
    onRemoveIntelFeedKeyword: (String) -> Unit,
    onAddIntelFeedCustomUrl: (String) -> Unit,
    onRemoveIntelFeedCustomUrl: (String) -> Unit,
    onOpenPluginsHub: () -> Unit,
    onTogglePluginHerdr: (Boolean) -> Unit,
    onTogglePluginAsciiShrine: (Boolean) -> Unit,
    onSaveHerdrConfig: (String, Int, String, HerdrAuthMode, String) -> Unit,
    onSaveHerdrSecrets: (String?, String?, String?) -> Unit,
    onGenerateHerdrSshKeyPair: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current
    val settings = uiState.settings

    var activeTab by remember { mutableStateOf(SettingsTab.LOOK) }

    var codeDraft by remember(settings.pauseCode, settings.pauseCodeLength) {
        mutableStateOf(settings.pauseCode)
    }
    var codeError by remember { mutableStateOf<String?>(null) }
    var showAppListsDialog by remember { mutableStateOf(false) }
    var folderNameDraft by remember { mutableStateOf("") }
    var expandedFolderId by remember { mutableStateOf<String?>(null) }
    var folderAppQuery by remember { mutableStateOf("") }

    var herdrHostDraft by remember(settings.herdrHost) { mutableStateOf(settings.herdrHost) }
    var herdrPortDraft by remember(settings.herdrPort) { mutableStateOf(settings.herdrPort.toString()) }
    var herdrUsernameDraft by remember(settings.herdrUsername) { mutableStateOf(settings.herdrUsername) }
    var herdrStartupDraft by remember(settings.herdrStartupCommand) {
        mutableStateOf(settings.herdrStartupCommand)
    }
    var herdrAuthModeDraft by remember(settings.herdrAuthMode) {
        mutableStateOf(settings.herdrAuthMode)
    }
    var herdrPrivateKeyDraft by remember { mutableStateOf("") }
    var herdrPassphraseDraft by remember { mutableStateOf("") }
    var herdrPasswordDraft by remember { mutableStateOf("") }
    var herdrSaveStatus by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.herdrPublicKey) {
        if (uiState.herdrPublicKey.isNotBlank()) {
            herdrSaveStatus = "SSH KEYPAIR GENERATED — COPY & RUN INSTALL CMD ON DEVBOX"
        }
    }

    fun copyHerdrText(label: String, text: String, confirmation: String) {
        val copied = runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return@runCatching false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        }.getOrDefault(false)
        herdrSaveStatus = if (copied) confirmation else "CLIPBOARD COPY FAILED"
    }

    val herdrKeyImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val importedKey = runCatching {
                context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
            }.getOrNull()
            if (!importedKey.isNullOrBlank()) {
                herdrPrivateKeyDraft = importedKey
                onSaveHerdrSecrets(
                    importedKey,
                    herdrPassphraseDraft.takeIf { it.isNotBlank() },
                    null
                )
                herdrSaveStatus = "SSH KEY IMPORTED"
            } else {
                herdrSaveStatus = "KEY IMPORT FAILED"
            }
        }
    }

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

        // Compact Retro 4-Tab Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SettingsTab.entries.forEach { tab ->
                val selected = tab == activeTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (selected) palette.accent else palette.surface)
                        .border(
                            width = palette.borderWidthDp.dp,
                            color = if (selected) palette.accent else palette.border
                        )
                        .clickable { activeTab = tab }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "[${tab.label}]",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) palette.onPrimary else palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                SettingsTab.LOOK -> {
                    // Kaiju Theme Matrix + Scanline Overlay + Hide Top Bar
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

                            val themeRows = remember { KaijuThemeMode.entries.chunked(2) }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                themeRows.forEach { rowModes ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowModes.forEach { mode ->
                                            val selected = settings.themeMode == mode
                                            val modePalette = paletteForMode(mode)
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(if (selected) palette.surfaceElevated else palette.surface)
                                                    .border(
                                                        width = if (selected) 2.dp else palette.borderWidthDp.dp,
                                                        color = if (selected) palette.accent else palette.border
                                                    )
                                                    .clickable { onSelectTheme(mode) }
                                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(modePalette.background)
                                                        .border(1.dp, modePalette.border)
                                                        .padding(horizontal = 6.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(11.dp)
                                                            .background(modePalette.primary)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .background(modePalette.accent)
                                                    )
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .background(modePalette.muted)
                                                    )
                                                    Spacer(modifier = Modifier.weight(1f))
                                                    Text(
                                                        text = "Aa",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = modePalette.primary,
                                                        maxLines = 1
                                                    )
                                                }
                                                Text(
                                                    text = if (selected) {
                                                        "[*] ${modePalette.displayName}"
                                                    } else {
                                                        modePalette.displayName
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selected) palette.accent else palette.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = modePalette.headerBadge,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = palette.muted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (rowModes.size < 2) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            ToggleSettingRow(
                                title = "CRT SCANLINE OVERLAY",
                                subtitle = if (settings.themeMode == KaijuThemeMode.SHOWA_CRT) {
                                    "ACTIVE IN SHOWA CRT MODE"
                                } else {
                                    "APPLIES WHEN SHOWA CRT IS SELECTED"
                                },
                                enabled = settings.scanlinesEnabled,
                                onToggle = { onToggleScanlines(!settings.scanlinesEnabled) }
                            )

                            ToggleSettingRow(
                                title = "HIDE TOP BAR",
                                subtitle = "HIDE ANDROID SYSTEM STATUS BAR",
                                enabled = settings.hideStatusBar,
                                onToggle = { onToggleHideStatusBar(!settings.hideStatusBar) }
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "CLOCK FORMAT",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primary
                                )
                                Text(
                                    text = if (settings.use24HourClock) {
                                        "24-HOUR MILITARY TIME"
                                    } else {
                                        "12-HOUR CLOCK WITH AM/PM"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val is24h = settings.use24HourClock
                                    val is12h = !settings.use24HourClock
                                    KaijuButton(
                                        label = "[24H]",
                                        onClick = { onSelectUse24HourClock(true) },
                                        filled = is24h,
                                        accent = is24h,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KaijuButton(
                                        label = "[12H AM/PM]",
                                        onClick = { onSelectUse24HourClock(false) },
                                        filled = is12h,
                                        accent = is12h,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Lock Screen Backdrop Picker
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
                                    text = "LOCK SCREEN BACKDROP",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                                Text(
                                    text = settings.lockBackdropStyle.name.replace('_', ' '),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }
                            val backdropRows = remember { KaijuBackdropStyle.entries.chunked(3) }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                backdropRows.forEach { rowStyles ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        rowStyles.forEach { style ->
                                            val selected = settings.lockBackdropStyle == style
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .background(if (selected) palette.surfaceElevated else palette.surface)
                                                    .border(
                                                        width = if (selected) 2.dp else palette.borderWidthDp.dp,
                                                        color = if (selected) palette.accent else palette.border
                                                    )
                                                    .clickable { onSelectLockBackdrop(style) }
                                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = style.name.replace('_', ' '),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (selected) palette.accent else palette.primary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (rowStyles.size < 3) {
                                            repeat(3 - rowStyles.size) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "PURE-CANVAS LOCK SCREEN ARTWORK // TINTED TO ACTIVE THEME",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                    }

                    // Guardian Emblem Picker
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
                                    text = "GUARDIAN EMBLEM PICKER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                                Text(
                                    text = settings.kaijuEmblem.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.primary
                                )
                            }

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

                    // Audio // Kaiju Roar Sound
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
                            ToggleSettingRow(
                                title = "ROAR SOUND",
                                subtitle = "PLAY ON EMBLEM TAP & REACTOR TIMER",
                                enabled = settings.roarSoundEnabled,
                                onToggle = { onToggleRoarSound(!settings.roarSoundEnabled) }
                            )
                            KaijuButton(
                                label = "[TEST ROAR]",
                                onClick = {
                                    previewRoarCount++
                                    KaijuRoarSynthesizer.playRoar(settings.kaijuEmblem)
                                },
                                accent = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                SettingsTab.HOME -> {
                    // Essential Apps View & Lists
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ESSENTIAL APPS VIEW",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            Text(
                                text = "ESSENTIAL: ${settings.essentialPackages.size}/${LauncherSettings.MAX_ESSENTIAL_SLOTS}  //  RESTRICTED: ${settings.restrictedPackages.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.primary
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

                    // Home Folders Manager
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "HOME FOLDERS [${settings.appFolders.size}]",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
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
                                        .padding(horizontal = 10.dp, vertical = 9.dp)
                                ) {
                                    if (folderNameDraft.isEmpty()) {
                                        Text(
                                            text = "WORK, SOCIAL, TOOLS...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = folderNameDraft,
                                        onValueChange = { folderNameDraft = it.take(24) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.primary),
                                        cursorBrush = SolidColor(palette.primary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                KaijuButton(
                                    label = "[+ CREATE]",
                                    onClick = {
                                        val trimmed = folderNameDraft.trim()
                                        if (trimmed.isNotEmpty()) {
                                            onCreateFolder(trimmed)
                                            folderNameDraft = ""
                                        }
                                    },
                                    accent = true,
                                    enabled = folderNameDraft.trim().isNotEmpty()
                                )
                            }

                            if (settings.appFolders.isEmpty()) {
                                Text(
                                    text = "NO FOLDERS CREATED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                            } else {
                                settings.appFolders.forEach { folder ->
                                    val isExpanded = expandedFolderId == folder.id
                                    val folderPkgSet = remember(folder.packageNames) { folder.packageNames.toSet() }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.surface)
                                            .border(
                                                width = palette.borderWidthDp.dp,
                                                color = if (isExpanded) palette.accent else palette.border
                                            )
                                            .padding(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "[DIR] ${folder.name.uppercase(Locale.US)} (${folder.packageNames.size})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isExpanded) palette.accent else palette.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clickable {
                                                        expandedFolderId = if (isExpanded) null else folder.id
                                                        folderAppQuery = ""
                                                    }
                                            )
                                            KaijuButton(
                                                label = if (isExpanded) "[HIDE]" else "[APPS]",
                                                onClick = {
                                                    expandedFolderId = if (isExpanded) null else folder.id
                                                    folderAppQuery = ""
                                                },
                                                filled = isExpanded
                                            )
                                            KaijuButton(
                                                label = "[DEL]",
                                                onClick = {
                                                    if (isExpanded) expandedFolderId = null
                                                    onDeleteFolder(folder.id)
                                                },
                                                accent = true
                                            )
                                        }

                                        if (isExpanded) {
                                            val filteredApps = remember(uiState.installedApps, folderAppQuery) {
                                                val q = folderAppQuery.trim()
                                                if (q.isEmpty()) {
                                                    uiState.installedApps
                                                } else {
                                                    uiState.installedApps.filter {
                                                        it.label.contains(q, ignoreCase = true)
                                                    }
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(palette.surfaceElevated)
                                                    .border(width = palette.borderWidthDp.dp, color = palette.border)
                                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                                            ) {
                                                if (folderAppQuery.isEmpty()) {
                                                    Text(
                                                        text = "FILTER APPS...",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = palette.muted
                                                    )
                                                }
                                                BasicTextField(
                                                    value = folderAppQuery,
                                                    onValueChange = { folderAppQuery = it },
                                                    singleLine = true,
                                                    textStyle = MaterialTheme.typography.labelMedium.copy(color = palette.primary),
                                                    cursorBrush = SolidColor(palette.primary),
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                            LazyColumn(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(210.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                items(
                                                    items = filteredApps,
                                                    key = { "${folder.id}_${it.packageName}" }
                                                ) { app ->
                                                    val inFolder = app.packageName in folderPkgSet
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .background(
                                                                if (inFolder) palette.surfaceElevated else palette.background
                                                            )
                                                            .border(
                                                                width = palette.borderWidthDp.dp,
                                                                color = if (inFolder) palette.accent else palette.border
                                                            )
                                                            .clickable {
                                                                onToggleAppInFolder(folder.id, app.packageName)
                                                            }
                                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = app.label.uppercase(Locale.US),
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            color = if (inFolder) palette.accent else palette.primary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .padding(end = 8.dp)
                                                        )
                                                        Text(
                                                            text = if (inFolder) "[*]" else "[ ]",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (inFolder) palette.accent else palette.muted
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

                    // Default Audio App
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
                            if (!isNotificationListenerEnabled(context)) {
                                Text(
                                    text = "TRACK INFO ACCESS: NOT GRANTED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                                KaijuButton(
                                    label = "[GRANT TRACK INFO]",
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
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

                    // Gestures
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "GESTURES",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            ToggleSettingRow(
                                title = "SWIPE DOWN -> NOTIFICATIONS",
                                subtitle = "EXPAND SYSTEM NOTIFICATION SHADE",
                                enabled = settings.gestureSwipeDownNotifications,
                                onToggle = {
                                    onToggleGestureSwipeDownNotifications(!settings.gestureSwipeDownNotifications)
                                }
                            )
                            ToggleSettingRow(
                                title = "SWIPE UP -> ALL APPS",
                                subtitle = "OPEN COMPLETE APPLICATION DRAWER",
                                enabled = settings.gestureSwipeUpApps,
                                onToggle = {
                                    onToggleGestureSwipeUpApps(!settings.gestureSwipeUpApps)
                                }
                            )
                            ToggleSettingRow(
                                title = "SWIPE RIGHT -> INTEL FEED",
                                subtitle = "OPEN INTEL FEED OR GOOGLE APP ON SWIPE RIGHT",
                                enabled = settings.gestureSwipeLeftFeed,
                                onToggle = {
                                    onToggleGestureSwipeLeftFeed(!settings.gestureSwipeLeftFeed)
                                }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "SWIPE RIGHT MODE",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = palette.primary
                                )
                                Text(
                                    text = if (settings.swipeRightFeedMode == SwipeRightFeedMode.KAIJU_INTEL) {
                                        "OPEN KAIJU RETRO INTEL WIRE"
                                    } else {
                                        "LAUNCH GOOGLE APP FEED"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.muted
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val isKaiju = settings.swipeRightFeedMode == SwipeRightFeedMode.KAIJU_INTEL
                                    val isGoogle = settings.swipeRightFeedMode == SwipeRightFeedMode.GOOGLE_APP
                                    KaijuButton(
                                        label = "[KAIJU INTEL]",
                                        onClick = { onSelectSwipeRightFeedMode(SwipeRightFeedMode.KAIJU_INTEL) },
                                        filled = isKaiju,
                                        accent = isKaiju,
                                        modifier = Modifier.weight(1f)
                                    )
                                    KaijuButton(
                                        label = "[GOOGLE APP]",
                                        onClick = { onSelectSwipeRightFeedMode(SwipeRightFeedMode.GOOGLE_APP) },
                                        filled = isGoogle,
                                        accent = isGoogle,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                SettingsTab.PLUGINS -> {
                    // Home Telemetry Cards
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
                            ToggleSettingRow(
                                title = "WEATHER TELEMETRY",
                                subtitle = "CURRENT CONDITIONS + 3-DAY FORECAST",
                                enabled = settings.showWeatherCard,
                                onToggle = { onToggleWeatherCard(!settings.showWeatherCard) }
                            )
                            ToggleSettingRow(
                                title = "CALENDAR TELEMETRY",
                                subtitle = "NEXT EVENT + 7-DAY UPCOMING AGENDA",
                                enabled = settings.showCalendarCard,
                                onToggle = { onToggleCalendarCard(!settings.showCalendarCard) }
                            )
                        }
                    }

                    // Intel Feed Personalization
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "INTEL FEED // TOPICS & SOURCES",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            IntelFeedConfigSection(
                                selectedTopics = settings.intelFeedTopics,
                                keywords = settings.intelFeedKeywords,
                                customUrls = settings.intelFeedCustomUrls,
                                onToggleTopic = onToggleIntelFeedTopic,
                                onAddKeyword = onAddIntelFeedKeyword,
                                onRemoveKeyword = onRemoveIntelFeedKeyword,
                                onAddCustomUrl = onAddIntelFeedCustomUrl,
                                onRemoveCustomUrl = onRemoveIntelFeedCustomUrl
                            )
                        }
                    }

                    // Kaiju Lock Screen
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "KAIJU LOCK SCREEN",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            ToggleSettingRow(
                                title = "LOCK SCREEN OVERLAY",
                                subtitle = "SHOW RETRO LOCK SCREEN ON SCREEN WAKE",
                                enabled = settings.lockScreenEnabled,
                                onToggle = { onToggleLockScreen(!settings.lockScreenEnabled) }
                            )
                            KaijuButton(
                                label = "[PREVIEW LOCK SCREEN]",
                                onClick = onPreviewLockScreen,
                                accent = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "ANDROID 10+ LIMITS BACKGROUND OVERLAY LAUNCHES // OVERLAY APPEARS WHEN WAKING FROM LAUNCHER OR LOCK SCREEN AND SKIPS ACTIVE CALLS.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                            Text(
                                text = "LOCK SCREEN PLUGINS",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                            ToggleSettingRow(
                                title = "GUARDIAN",
                                subtitle = "ACTIVE KAIJU EMBLEM + TAP TO ROAR",
                                enabled = settings.lockPluginGuardian,
                                onToggle = { onToggleLockPluginGuardian(!settings.lockPluginGuardian) }
                            )
                            ToggleSettingRow(
                                title = "WEATHER",
                                subtitle = "CONDITIONS, FEELS LIKE & WIND",
                                enabled = settings.lockPluginWeather,
                                onToggle = { onToggleLockPluginWeather(!settings.lockPluginWeather) }
                            )
                            ToggleSettingRow(
                                title = "AGENDA",
                                subtitle = "NEXT UPCOMING CALENDAR EVENT",
                                enabled = settings.lockPluginCalendar,
                                onToggle = { onToggleLockPluginCalendar(!settings.lockPluginCalendar) }
                            )
                            ToggleSettingRow(
                                title = "STATUS",
                                subtitle = "BATTERY, NETWORK & PAGER STATUS",
                                enabled = settings.lockPluginStatus,
                                onToggle = { onToggleLockPluginStatus(!settings.lockPluginStatus) }
                            )
                        }
                    }

                    // Micro-Utilities & Arcade
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "MICRO-UTILITIES & ARCADE",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            ToggleSettingRow(
                                title = "CHECKLIST",
                                subtitle = "FIELD MISSION TASK TRACKER",
                                enabled = settings.pluginChecklistEnabled,
                                onToggle = { onTogglePluginChecklist(!settings.pluginChecklistEnabled) }
                            )
                            ToggleSettingRow(
                                title = "T-MINUS",
                                subtitle = "TARGET DAY COUNTDOWN TRACKER",
                                enabled = settings.pluginCountdownEnabled,
                                onToggle = { onTogglePluginCountdown(!settings.pluginCountdownEnabled) }
                            )
                            ToggleSettingRow(
                                title = "REACTOR TIMER",
                                subtitle = "5M / 15M / 25M FOCUS TIMER WITH ROAR",
                                enabled = settings.pluginTimerEnabled,
                                onToggle = { onTogglePluginTimer(!settings.pluginTimerEnabled) }
                            )
                            ToggleSettingRow(
                                title = "KAIJU ARCADE",
                                subtitle = "14X14 RETRO GRID MINI-GAME",
                                enabled = settings.pluginArcadeEnabled,
                                onToggle = { onTogglePluginArcade(!settings.pluginArcadeEnabled) }
                            )
                            KaijuButton(
                                label = "[OPEN PLUGINS HUB]",
                                onClick = onOpenPluginsHub,
                                filled = true,
                                accent = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Kaiju ASCII Art Shrine
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "KAIJU ASCII ART SHRINE",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            ToggleSettingRow(
                                title = "KAIJU ASCII SHRINE",
                                subtitle = "Swipe past Herdr Terminal for glowing ASCII Kaiju art",
                                enabled = settings.pluginAsciiShrineEnabled,
                                onToggle = { onTogglePluginAsciiShrine(!settings.pluginAsciiShrineEnabled) }
                            )
                        }
                    }

                    // Herdr Terminal (SSH + PTY)
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "HERDR TERMINAL (SSH)",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                            ToggleSettingRow(
                                title = "HERDR TERMINAL PAGE",
                                subtitle = "SSH + PTY PAGE ON HOME SCREEN",
                                enabled = settings.pluginHerdrTerminalEnabled,
                                onToggle = { onTogglePluginHerdr(!settings.pluginHerdrTerminalEnabled) }
                            )

                            HerdrInputField(
                                label = "HOST / IP",
                                value = herdrHostDraft,
                                onValueChange = { herdrHostDraft = it },
                                placeholder = "192.168.1.50"
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HerdrInputField(
                                    label = "PORT",
                                    value = herdrPortDraft,
                                    onValueChange = { value ->
                                        herdrPortDraft = value.filter { it.isDigit() }.take(5)
                                    },
                                    placeholder = "22",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(0.4f)
                                )
                                HerdrInputField(
                                    label = "USERNAME",
                                    value = herdrUsernameDraft,
                                    onValueChange = { herdrUsernameDraft = it },
                                    placeholder = "root",
                                    modifier = Modifier.weight(0.6f)
                                )
                            }

                            HerdrInputField(
                                label = "STARTUP CMD (OPTIONAL)",
                                value = herdrStartupDraft,
                                onValueChange = { herdrStartupDraft = it },
                                placeholder = "herdr"
                            )

                            Text(
                                text = "AUTH MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KaijuButton(
                                    label = "[SSH KEY]",
                                    onClick = { herdrAuthModeDraft = HerdrAuthMode.PRIVATE_KEY },
                                    filled = herdrAuthModeDraft == HerdrAuthMode.PRIVATE_KEY,
                                    accent = herdrAuthModeDraft == HerdrAuthMode.PRIVATE_KEY,
                                    modifier = Modifier.weight(1f)
                                )
                                KaijuButton(
                                    label = "[PASSWORD]",
                                    onClick = { herdrAuthModeDraft = HerdrAuthMode.PASSWORD },
                                    filled = herdrAuthModeDraft == HerdrAuthMode.PASSWORD,
                                    accent = herdrAuthModeDraft == HerdrAuthMode.PASSWORD,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (herdrAuthModeDraft == HerdrAuthMode.PRIVATE_KEY) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "PRIVATE KEY (PEM)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.muted
                                    )
                                    if (uiState.herdrHasPrivateKey) {
                                        Text(
                                            text = "[KEY SAVED]",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent
                                        )
                                    }
                                }
                                KaijuButton(
                                    label = "[GENERATE NEW SSH KEY]",
                                    onClick = {
                                        herdrSaveStatus = "GENERATING SSH KEYPAIR..."
                                        onGenerateHerdrSshKeyPair()
                                    },
                                    filled = true,
                                    accent = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (uiState.herdrPublicKey.isNotBlank()) {
                                    val publicKey = uiState.herdrPublicKey
                                    val preview = if (publicKey.length > 48) {
                                        "${publicKey.take(26)}…${publicKey.takeLast(18)}"
                                    } else {
                                        publicKey
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.surfaceElevated)
                                            .border(width = palette.borderWidthDp.dp, color = palette.accent)
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "SSH PUBLIC KEY READY",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = palette.primary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            KaijuButton(
                                                label = "[COPY PUBLIC KEY]",
                                                onClick = {
                                                    copyHerdrText(
                                                        label = "Herdr SSH public key",
                                                        text = publicKey,
                                                        confirmation = "PUBLIC KEY COPIED TO CLIPBOARD"
                                                    )
                                                },
                                                horizontalPadding = 4.dp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            KaijuButton(
                                                label = "[COPY 1-LINE INSTALL CMD]",
                                                onClick = {
                                                    copyHerdrText(
                                                        label = "Herdr SSH install command",
                                                        text = HerdrKeyGenerator.buildAuthorizedKeysCommand(
                                                            publicKey
                                                        ),
                                                        confirmation = "COPIED! PASTE ONCE IN TERMIUS OR DEVBOX SHELL"
                                                    )
                                                },
                                                horizontalPadding = 4.dp,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                KaijuButton(
                                    label = "[IMPORT KEY FILE]",
                                    onClick = { herdrKeyImportLauncher.launch(arrayOf("*/*")) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HerdrInputField(
                                    label = "PRIVATE KEY (PEM)",
                                    value = herdrPrivateKeyDraft,
                                    onValueChange = { herdrPrivateKeyDraft = it },
                                    placeholder = "-----BEGIN OPENSSH PRIVATE KEY-----",
                                    singleLine = false,
                                    monospace = true
                                )
                                HerdrInputField(
                                    label = "PASSPHRASE (OPTIONAL)",
                                    value = herdrPassphraseDraft,
                                    onValueChange = { herdrPassphraseDraft = it },
                                    placeholder = "KEY PASSPHRASE",
                                    masked = true
                                )
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "SSH PASSWORD",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.muted
                                    )
                                    if (uiState.herdrHasPassword) {
                                        Text(
                                            text = "[PASSWORD SAVED]",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.accent
                                        )
                                    }
                                }
                                HerdrInputField(
                                    label = "SSH PASSWORD",
                                    value = herdrPasswordDraft,
                                    onValueChange = { herdrPasswordDraft = it },
                                    placeholder = "********",
                                    masked = true
                                )
                            }

                            KaijuButton(
                                label = "[SAVE SSH CONFIG]",
                                onClick = {
                                    val host = herdrHostDraft.trim()
                                    if (host.isBlank()) {
                                        herdrSaveStatus = "HOST / IP REQUIRED"
                                    } else {
                                        val port = (herdrPortDraft.toIntOrNull() ?: 22)
                                            .coerceIn(1, 65535)
                                        onSaveHerdrConfig(
                                            host,
                                            port,
                                            herdrUsernameDraft.trim().ifBlank { "root" },
                                            herdrAuthModeDraft,
                                            herdrStartupDraft.trim()
                                        )
                                        if (herdrAuthModeDraft == HerdrAuthMode.PRIVATE_KEY) {
                                            val key = herdrPrivateKeyDraft.takeIf { it.isNotBlank() }
                                            val passphrase =
                                                herdrPassphraseDraft.takeIf { it.isNotBlank() }
                                            if (key != null || passphrase != null) {
                                                onSaveHerdrSecrets(key, passphrase, null)
                                            }
                                            herdrPrivateKeyDraft = ""
                                            herdrPassphraseDraft = ""
                                        } else {
                                            val password = herdrPasswordDraft.takeIf { it.isNotBlank() }
                                            if (password != null) {
                                                onSaveHerdrSecrets(null, null, password)
                                            }
                                            herdrPasswordDraft = ""
                                        }
                                        herdrSaveStatus = "SSH CONFIG SAVED"
                                    }
                                },
                                filled = true,
                                accent = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (herdrSaveStatus != null) {
                                val isError = herdrSaveStatus == "HOST / IP REQUIRED" ||
                                    herdrSaveStatus == "KEY IMPORT FAILED" ||
                                    herdrSaveStatus == "SSH KEYPAIR GENERATION FAILED" ||
                                    herdrSaveStatus == "CLIPBOARD COPY FAILED"
                                Text(
                                    text = herdrSaveStatus.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isError) palette.danger else palette.accent
                                )
                            }
                        }
                    }
                }

                SettingsTab.SYSTEM -> {
                    // Pause Code Config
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
                                    label = if (settings.pauseCodeEnabled) "[ON]" else "[OFF]",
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

                    // Pager Mode // DND Policy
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

                    // Default Home App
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

                    // System Update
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

@Composable
private fun HerdrInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "",
    singleLine: Boolean = true,
    masked: Boolean = false,
    monospace: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = palette.muted
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (singleLine) 0.dp else 64.dp)
                .background(palette.surfaceElevated)
                .border(width = palette.borderWidthDp.dp, color = palette.border)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        ) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    maxLines = if (singleLine) 1 else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 6,
                textStyle = MaterialTheme.typography.bodySmall.copy(
                    color = palette.primary,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
                ),
                cursorBrush = SolidColor(palette.primary),
                visualTransformation = if (masked) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
        }
        KaijuButton(
            label = if (enabled) "[ON]" else "[OFF]",
            onClick = onToggle,
            filled = enabled,
            accent = enabled
        )
    }
}
