package io.github.bigknoxy.dumbkaiju

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.bigknoxy.dumbkaiju.ui.LauncherScreen
import io.github.bigknoxy.dumbkaiju.ui.LauncherViewModel
import io.github.bigknoxy.dumbkaiju.ui.components.PauseCodeDialog
import io.github.bigknoxy.dumbkaiju.ui.screens.AppDrawerScreen
import io.github.bigknoxy.dumbkaiju.ui.screens.HomeScreen
import io.github.bigknoxy.dumbkaiju.ui.screens.InsightsScreen
import io.github.bigknoxy.dumbkaiju.ui.screens.IntelFeedScreen
import io.github.bigknoxy.dumbkaiju.ui.screens.PluginsHubScreen
import io.github.bigknoxy.dumbkaiju.ui.screens.SettingsScreen
import io.github.bigknoxy.dumbkaiju.ui.screens.openGoogleFeed
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuTheme
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.crtScanlines
import io.github.bigknoxy.dumbkaiju.ui.theme.heiseiGridOverlay

class MainActivity : ComponentActivity() {

    private var activeViewModel: LauncherViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val viewModel: LauncherViewModel = viewModel()
            activeViewModel = viewModel

            DumbKaijuApp(
                viewModel = viewModel,
                activityLifecycle = lifecycle,
                onOpenUsageAccessSettings = {
                    val launched = runCatching {
                        startActivity(viewModel.usageStatsHelper.createUsageAccessSettingsIntent())
                    }.isSuccess
                    if (!launched) {
                        runCatching {
                            startActivity(viewModel.usageStatsHelper.createUsageAccessSettingsFallbackIntent())
                        }
                    }
                },
                onOpenAppDetailsSettings = {
                    runCatching {
                        startActivity(viewModel.usageStatsHelper.createAppDetailsSettingsIntent())
                    }
                },
                onOpenDndPolicySettings = {
                    runCatching {
                        startActivity(viewModel.pagerModeController.createNotificationPolicySettingsIntent())
                    }
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        activeViewModel?.refreshWeatherIfStale()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            activeViewModel?.dismissRestrictedAppDialog()
            activeViewModel?.navigateTo(LauncherScreen.HOME)
        }
    }
}

@Composable
private fun DumbKaijuApp(
    viewModel: LauncherViewModel,
    activityLifecycle: Lifecycle,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onOpenDndPolicySettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val herdrConnectionState by viewModel.herdrConnectionState.collectAsState()
    val herdrTerminalLines by viewModel.herdrTerminalLines.collectAsState()
    val herdrLastRxEpochMs by viewModel.herdrLastRxEpochMs.collectAsState()
    val settings = uiState.settings
    val context = LocalContext.current

    DisposableEffect(context, settings.lockScreenEnabled) {
        if (!settings.lockScreenEnabled) {
            onDispose { }
        } else {
            val keyguardManager =
                context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val audioManager =
                context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val screenOnReceiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    if (intent?.action != Intent.ACTION_SCREEN_ON) return
                    if (KaijuLockActivity.isShowing) return
                    if (keyguardManager?.isKeyguardLocked != true) return
                    val audioMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
                    if (audioMode == AudioManager.MODE_RINGTONE ||
                        audioMode == AudioManager.MODE_IN_CALL ||
                        audioMode == AudioManager.MODE_IN_COMMUNICATION
                    ) {
                        return
                    }
                    runCatching {
                        context.startActivity(KaijuLockActivity.createLaunchIntent(context))
                    }
                }
            }
            val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
            ContextCompat.registerReceiver(
                context,
                screenOnReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            onDispose {
                runCatching { context.unregisterReceiver(screenOnReceiver) }
            }
        }
    }

    DisposableEffect(activityLifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshOnResume()
            }
        }
        activityLifecycle.addObserver(observer)
        onDispose {
            activityLifecycle.removeObserver(observer)
        }
    }

    // Intercept Back on Home so DumbKaiju behaves as a true launcher and never exits to another home app.
    BackHandler(enabled = true) {
        if (uiState.currentScreen != LauncherScreen.HOME) {
            viewModel.navigateTo(LauncherScreen.HOME)
        }
    }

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
                controller.isAppearanceLightStatusBars = palette.isLight
                controller.isAppearanceLightNavigationBars = palette.isLight
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }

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
                .systemBarsPadding()
        ) {
            when (uiState.currentScreen) {
                LauncherScreen.HOME -> {
                    HomeScreen(
                        uiState = uiState,
                        onAppClick = viewModel::onAppClicked,
                        onUnpinEssential = viewModel::unpinEssential,
                        onTogglePagerMode = viewModel::togglePagerMode,
                        onOpenDrawer = { viewModel.navigateTo(LauncherScreen.DRAWER) },
                        onOpenInsights = { viewModel.navigateTo(LauncherScreen.INSIGHTS) },
                        onOpenSettings = { viewModel.navigateTo(LauncherScreen.SETTINGS) },
                        onOpenIntelFeed = { viewModel.navigateTo(LauncherScreen.INTEL_FEED) },
                        onOpenGoogleFeed = { openGoogleFeed(context) },
                        onOpenPluginsHub = { viewModel.navigateTo(LauncherScreen.PLUGINS_HUB) },
                        onMediaPrevious = viewModel::dispatchMediaPrevious,
                        onMediaPlayPause = viewModel::dispatchMediaPlayPause,
                        onMediaNext = viewModel::dispatchMediaNext,
                        onOpenDefaultMusicApp = viewModel::openDefaultMusicApp,
                        onDismissStatus = viewModel::clearStatusMessage,
                        onCheckForUpdates = viewModel::checkForUpdatesIfDue,
                        onInstallUpdate = viewModel::downloadAndInstallUpdate,
                        onRefreshWeather = { viewModel.refreshWeather(forceRefresh = true) },
                        onRefreshCalendar = viewModel::refreshCalendar,
                        onAddChecklistItem = viewModel::addChecklistItem,
                        onToggleChecklistItem = viewModel::toggleChecklistItem,
                        onDeleteChecklistItem = viewModel::deleteChecklistItem,
                        onArchiveCompletedChecklistItems = viewModel::archiveCompletedChecklistItems,
                        herdrConnectionState = herdrConnectionState,
                        herdrTerminalLines = herdrTerminalLines,
                        herdrLastRxEpochMs = herdrLastRxEpochMs,
                        onHerdrConnect = viewModel::connectHerdr,
                        onHerdrDisconnect = viewModel::disconnectHerdr,
                        onHerdrSendCommand = viewModel::sendHerdrCommand,
                        onHerdrSendKey = viewModel::sendHerdrKey,
                        onHerdrClearTerminal = viewModel::clearHerdrTerminal,
                        onHerdrResize = viewModel::resizeHerdrTerminal
                    )
                }

                LauncherScreen.DRAWER -> {
                    AppDrawerScreen(
                        uiState = uiState,
                        onNavigateHome = { viewModel.navigateTo(LauncherScreen.HOME) },
                        onAppClick = viewModel::onAppClicked,
                        onToggleEssential = viewModel::toggleEssential,
                        onToggleRestricted = viewModel::toggleRestricted
                    )
                }

                LauncherScreen.INSIGHTS -> {
                    InsightsScreen(
                        usageReport = uiState.usageReport,
                        onNavigateHome = { viewModel.navigateTo(LauncherScreen.HOME) },
                        onGrantUsageAccess = onOpenUsageAccessSettings,
                        onOpenAppDetails = onOpenAppDetailsSettings,
                        onRefreshUsage = viewModel::refreshUsageStats
                    )
                }

                LauncherScreen.SETTINGS -> {
                    SettingsScreen(
                        uiState = uiState,
                        onNavigateHome = { viewModel.navigateTo(LauncherScreen.HOME) },
                        onSelectTheme = viewModel::setThemeMode,
                        onSelectLockBackdrop = viewModel::setLockBackdropStyle,
                        onToggleScanlines = viewModel::setScanlinesEnabled,
                        onToggleHideStatusBar = viewModel::setHideStatusBar,
                        onSelectUse24HourClock = viewModel::setUse24HourClock,
                        onSelectEmblem = viewModel::setKaijuEmblem,
                        onToggleRoarSound = viewModel::setRoarSoundEnabled,
                        onToggleWeatherCard = viewModel::setShowWeatherCard,
                        onToggleCalendarCard = viewModel::setShowCalendarCard,
                        onToggleGestureSwipeDownNotifications = viewModel::setGestureSwipeDownNotifications,
                        onToggleGestureSwipeUpApps = viewModel::setGestureSwipeUpApps,
                        onToggleGestureSwipeLeftFeed = viewModel::setGestureSwipeLeftFeed,
                        onSelectSwipeRightFeedMode = viewModel::setSwipeRightFeedMode,
                        onSelectEssentialAppsViewMode = viewModel::setEssentialAppsViewMode,
                        onSelectDefaultMusicApp = viewModel::setDefaultMusicPackage,
                        onOpenDndPolicySettings = onOpenDndPolicySettings,
                        onTogglePauseCodeEnabled = viewModel::setPauseCodeEnabled,
                        onSelectPauseCodeLength = viewModel::setPauseCodeLength,
                        onSavePauseCode = viewModel::setPauseCode,
                        onToggleEssential = viewModel::toggleEssential,
                        onToggleRestricted = viewModel::toggleRestricted,
                        onCreateFolder = viewModel::createFolder,
                        onDeleteFolder = viewModel::deleteFolder,
                        onToggleAppInFolder = viewModel::toggleAppInFolder,
                        onCheckForUpdates = viewModel::checkForUpdatesManual,
                        onDownloadAndInstallUpdate = viewModel::downloadAndInstallUpdate,
                        onToggleLockScreen = viewModel::setLockScreenEnabled,
                        onToggleLockPluginGuardian = viewModel::setLockPluginGuardian,
                        onToggleLockPluginWeather = viewModel::setLockPluginWeather,
                        onToggleLockPluginCalendar = viewModel::setLockPluginCalendar,
                        onToggleLockPluginStatus = viewModel::setLockPluginStatus,
                        onPreviewLockScreen = {
                            runCatching {
                                context.startActivity(KaijuLockActivity.createLaunchIntent(context))
                            }
                        },
                        onTogglePluginChecklist = viewModel::setPluginChecklistEnabled,
                        onTogglePluginCountdown = viewModel::setPluginCountdownEnabled,
                        onTogglePluginTimer = viewModel::setPluginTimerEnabled,
                        onTogglePluginArcade = viewModel::setPluginArcadeEnabled,
                        onToggleIntelFeedTopic = viewModel::toggleIntelFeedTopic,
                        onAddIntelFeedKeyword = viewModel::addIntelFeedKeyword,
                        onRemoveIntelFeedKeyword = viewModel::removeIntelFeedKeyword,
                        onAddIntelFeedCustomUrl = viewModel::addIntelFeedCustomUrl,
                        onRemoveIntelFeedCustomUrl = viewModel::removeIntelFeedCustomUrl,
                        onOpenPluginsHub = { viewModel.navigateTo(LauncherScreen.PLUGINS_HUB) },
                        onTogglePluginHerdr = viewModel::setPluginHerdrTerminalEnabled,
                        onTogglePluginAsciiShrine = viewModel::setPluginAsciiShrineEnabled,
                        onSaveHerdrConfig = viewModel::saveHerdrConfig,
                        onSaveHerdrSecrets = viewModel::saveHerdrSecrets,
                        onGenerateHerdrSshKeyPair = viewModel::generateHerdrSshKeyPair
                    )
                }

                LauncherScreen.INTEL_FEED -> {
                    IntelFeedScreen(
                        intelFeedState = uiState.intelFeedState,
                        selectedTopics = settings.intelFeedTopics,
                        keywords = settings.intelFeedKeywords,
                        customUrls = settings.intelFeedCustomUrls,
                        groupByCategory = settings.intelFeedGroupByCategory,
                        onToggleTopic = viewModel::toggleIntelFeedTopic,
                        onToggleGroupByCategory = viewModel::setIntelFeedGroupByCategory,
                        onAddKeyword = viewModel::addIntelFeedKeyword,
                        onRemoveKeyword = viewModel::removeIntelFeedKeyword,
                        onAddCustomUrl = viewModel::addIntelFeedCustomUrl,
                        onRemoveCustomUrl = viewModel::removeIntelFeedCustomUrl,
                        onNavigateHome = { viewModel.navigateTo(LauncherScreen.HOME) },
                        onRefresh = { viewModel.refreshIntelFeed(forceRefresh = true) },
                        statusMessage = uiState.statusMessage
                    )
                }

                LauncherScreen.PLUGINS_HUB -> {
                    PluginsHubScreen(
                        uiState = uiState,
                        onNavigateHome = { viewModel.navigateTo(LauncherScreen.HOME) },
                        onOpenSettings = { viewModel.navigateTo(LauncherScreen.SETTINGS) },
                        onAddChecklistItem = viewModel::addChecklistItem,
                        onToggleChecklistItem = viewModel::toggleChecklistItem,
                        onDeleteChecklistItem = viewModel::deleteChecklistItem,
                        onArchiveCompletedChecklistItems = viewModel::archiveCompletedChecklistItems,
                        onSaveCountdownLabel = viewModel::setCountdownLabel,
                        onUpdateCountdown = viewModel::updateCountdown,
                        onShiftCountdownDays = viewModel::shiftCountdownTargetDays,
                        onResetCountdownToday = viewModel::resetCountdownToday,
                        onSelectTimerPreset = viewModel::selectTimerPreset,
                        onToggleTimerRunning = viewModel::toggleTimerRunning,
                        onResetTimer = viewModel::resetTimer,
                        onDismissTimerAlert = viewModel::dismissTimerAlert,
                        onUpdateArcadeHighScore = viewModel::updateArcadeHighScore
                    )
                }
            }

            uiState.pendingRestrictedApp?.let { targetApp ->
                PauseCodeDialog(
                    targetApp = targetApp,
                    expectedLength = settings.pauseCodeLength,
                    expectedCode = settings.pauseCode,
                    onAuthorized = viewModel::confirmRestrictedAppLaunch,
                    onDismiss = viewModel::dismissRestrictedAppDialog
                )
            }
        }
    }
}
