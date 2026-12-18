package io.github.bigknoxy.dumbkaiju.ui

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.data.AppRepository
import io.github.bigknoxy.dumbkaiju.data.DailyUsageReport
import io.github.bigknoxy.dumbkaiju.data.LauncherPreferences
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.PagerModeController
import io.github.bigknoxy.dumbkaiju.data.UsageStatsHelper
import io.github.bigknoxy.dumbkaiju.data.WearSyncManager
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuEmblem
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class LauncherScreen {
    HOME,
    DRAWER,
    INSIGHTS,
    SETTINGS
}

data class LauncherUiState(
    val currentScreen: LauncherScreen = LauncherScreen.HOME,
    val settings: LauncherSettings = LauncherSettings(),
    val installedApps: List<AppInfo> = emptyList(),
    val essentialApps: List<AppInfo> = emptyList(),
    val musicApps: List<AppInfo> = emptyList(),
    val usageReport: DailyUsageReport = DailyUsageReport(
        hasAccess = false,
        totalScreenTimeMillis = 0L,
        topApps = emptyList()
    ),
    val hasNotificationPolicyAccess: Boolean = false,
    val isMusicActive: Boolean = false,
    val pendingRestrictedApp: AppInfo? = null,
    val statusMessage: String? = null
) {
    /** Resolves the configured audio app, or auto-detects from [musicApps] (preferring Spotify). */
    fun resolveDefaultMusicApp(): AppInfo? {
        val configured = settings.defaultMusicPackage
        if (configured.isNotBlank()) {
            return musicApps.firstOrNull { it.packageName == configured }
                ?: installedApps.firstOrNull { it.packageName == configured }
        }
        return musicApps.firstOrNull { it.packageName == AppRepository.SPOTIFY_PACKAGE }
            ?: musicApps.firstOrNull()
    }
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = LauncherPreferences(application)
    private val appRepository = AppRepository(application)
    val usageStatsHelper = UsageStatsHelper(application)
    val pagerModeController = PagerModeController(application)
    private val wearSyncManager = WearSyncManager(application)
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _uiState = MutableStateFlow(LauncherUiState())
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    init {
        observeSettings()
        refreshAll()
    }

    private fun observeSettings() {
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                _uiState.update { state ->
                    val essential = computeEssentialApps(state.installedApps, settings.essentialPackages)
                    state.copy(
                        settings = settings,
                        essentialApps = essential
                    )
                }
                syncStateToWear(
                    pagerModeActive = settings.pagerModeActive,
                    themeMode = settings.themeMode,
                    screenTimeMinutes = _uiState.value.usageReport.totalScreenTimeMinutes
                )
            }
        }
    }

    fun refreshAll() {
        refreshPermissionsAndMedia()
        viewModelScope.launch {
            val apps = appRepository.loadLaunchableApps()
            val detectedMusicApps = appRepository.detectMusicApps(apps)
            val defaults = appRepository.suggestDefaultEssentialPackages(apps)
            preferences.seedDefaultEssentialsIfNeeded(defaults)

            val labelMap = apps.associate { it.packageName to it.label }
            val report = usageStatsHelper.getTodayUsageReport(labelMap)

            _uiState.update { state ->
                val essential = computeEssentialApps(apps, state.settings.essentialPackages)
                state.copy(
                    installedApps = apps,
                    essentialApps = essential,
                    musicApps = detectedMusicApps,
                    usageReport = report
                )
            }

            val currentSettings = _uiState.value.settings
            syncStateToWear(
                pagerModeActive = currentSettings.pagerModeActive,
                themeMode = currentSettings.themeMode,
                screenTimeMinutes = report.totalScreenTimeMinutes
            )
        }
    }

    fun refreshPermissionsAndMedia() {
        _uiState.update {
            it.copy(
                hasNotificationPolicyAccess = pagerModeController.isNotificationPolicyAccessGranted(),
                isMusicActive = audioManager?.isMusicActive == true
            )
        }
    }

    fun refreshUsageStats() {
        viewModelScope.launch {
            val labelMap = _uiState.value.installedApps.associate { it.packageName to it.label }
            val report = usageStatsHelper.getTodayUsageReport(labelMap)
            _uiState.update { it.copy(usageReport = report) }

            val currentSettings = _uiState.value.settings
            syncStateToWear(
                pagerModeActive = currentSettings.pagerModeActive,
                themeMode = currentSettings.themeMode,
                screenTimeMinutes = report.totalScreenTimeMinutes
            )
        }
    }

    fun navigateTo(screen: LauncherScreen) {
        _uiState.update { it.copy(currentScreen = screen, statusMessage = null) }
        if (screen == LauncherScreen.INSIGHTS) {
            refreshUsageStats()
        }
    }

    fun onAppClicked(app: AppInfo) {
        val settings = _uiState.value.settings
        val isRestricted = app.packageName in settings.restrictedPackages
        if (isRestricted && settings.pauseCodeEnabled) {
            _uiState.update { it.copy(pendingRestrictedApp = app) }
        } else {
            launchAppNow(app)
        }
    }

    fun confirmRestrictedAppLaunch() {
        val pending = _uiState.value.pendingRestrictedApp ?: return
        _uiState.update { it.copy(pendingRestrictedApp = null) }
        launchAppNow(pending)
    }

    fun dismissRestrictedAppDialog() {
        _uiState.update { it.copy(pendingRestrictedApp = null) }
    }

    private fun launchAppNow(app: AppInfo) {
        val launched = appRepository.launchApp(app.packageName)
        if (!launched) {
            _uiState.update { it.copy(statusMessage = "UNABLE TO LAUNCH: ${app.label}") }
        }
    }

    fun togglePagerMode() {
        viewModelScope.launch {
            val newState = preferences.togglePagerMode()
            val dndApplied = pagerModeController.applyPagerMode(newState)
            val status = when {
                !dndApplied && newState -> "PAGER ON // GRANT DND ACCESS FOR SILENCING"
                !dndApplied && !newState -> "PAGER OFF"
                newState -> "PAGER MODE ENGAGED // PRIORITY DND"
                else -> "PAGER MODE DISENGAGED"
            }
            _uiState.update {
                it.copy(
                    hasNotificationPolicyAccess = pagerModeController.isNotificationPolicyAccessGranted(),
                    statusMessage = status
                )
            }
        }
    }

    fun toggleEssential(packageName: String) {
        viewModelScope.launch {
            val current = _uiState.value.settings.essentialPackages
            if (packageName !in current && current.size >= LauncherSettings.MAX_ESSENTIAL_SLOTS) {
                _uiState.update {
                    it.copy(statusMessage = "ESSENTIAL SLOTS FULL (MAX ${LauncherSettings.MAX_ESSENTIAL_SLOTS})")
                }
                return@launch
            }
            preferences.toggleEssentialPackage(packageName)
        }
    }

    fun unpinEssential(packageName: String) {
        viewModelScope.launch {
            preferences.setEssentialPackage(packageName, essential = false)
            _uiState.update { it.copy(statusMessage = "UNPINNED FROM ESSENTIAL SLOTS") }
        }
    }

    fun toggleRestricted(packageName: String) {
        viewModelScope.launch {
            preferences.toggleRestrictedPackage(packageName)
        }
    }

    fun setThemeMode(mode: KaijuThemeMode) {
        viewModelScope.launch {
            preferences.setThemeMode(mode)
        }
    }

    fun setScanlinesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setScanlinesEnabled(enabled)
        }
    }

    fun setKaijuEmblem(emblem: KaijuEmblem) {
        viewModelScope.launch {
            preferences.setKaijuEmblem(emblem)
        }
    }

    fun setRoarSoundEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setRoarSoundEnabled(enabled)
        }
    }

    fun setHideStatusBar(hidden: Boolean) {
        viewModelScope.launch {
            preferences.setHideStatusBar(hidden)
        }
    }

    fun setDefaultMusicPackage(packageName: String) {
        viewModelScope.launch {
            preferences.setDefaultMusicPackage(packageName)
        }
    }

    fun openDefaultMusicApp() {
        val state = _uiState.value
        val configuredPackage = state.settings.defaultMusicPackage.takeIf { it.isNotBlank() }
        val targetApp = state.resolveDefaultMusicApp()
        val targetPackage = targetApp?.packageName ?: configuredPackage
        if (targetPackage == null) {
            _uiState.update { it.copy(statusMessage = "NO AUDIO APP INSTALLED") }
            return
        }
        val launched = appRepository.launchApp(targetPackage)
        if (!launched) {
            val label = targetApp?.label?.uppercase(Locale.US) ?: targetPackage
            _uiState.update { it.copy(statusMessage = "UNABLE TO LAUNCH: $label") }
        }
    }

    fun setPauseCodeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPauseCodeEnabled(enabled)
        }
    }

    fun setPauseCodeLength(length: Int) {
        viewModelScope.launch {
            preferences.setPauseCodeLength(length)
        }
    }

    fun setPauseCode(code: String) {
        viewModelScope.launch {
            preferences.setPauseCode(code)
            _uiState.update { it.copy(statusMessage = "AUTHORIZATION CODE UPDATED") }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun dispatchMediaPlayPause() = sendMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)

    fun dispatchMediaPrevious() = sendMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    fun dispatchMediaNext() = sendMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)

    private fun sendMediaKey(keyCode: Int) {
        val manager = audioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        manager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        manager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
        _uiState.update { it.copy(isMusicActive = manager.isMusicActive) }
    }

    private fun computeEssentialApps(
        installedApps: List<AppInfo>,
        essentialPackages: Set<String>
    ): List<AppInfo> {
        return installedApps
            .filter { it.packageName in essentialPackages }
            .take(LauncherSettings.MAX_ESSENTIAL_SLOTS)
    }

    private fun syncStateToWear(
        pagerModeActive: Boolean,
        themeMode: KaijuThemeMode,
        screenTimeMinutes: Int
    ) {
        viewModelScope.launch {
            wearSyncManager.syncState(
                pagerModeActive = pagerModeActive,
                activeTheme = themeMode,
                dailyScreenTimeMinutes = screenTimeMinutes
            )
        }
    }
}
