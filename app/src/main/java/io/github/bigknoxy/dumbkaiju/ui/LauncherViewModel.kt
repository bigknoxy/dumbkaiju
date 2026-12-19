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
import io.github.bigknoxy.dumbkaiju.data.AppUpdateInfo
import io.github.bigknoxy.dumbkaiju.data.AppUpdater
import io.github.bigknoxy.dumbkaiju.data.CalendarRepository
import io.github.bigknoxy.dumbkaiju.data.CalendarUiState
import io.github.bigknoxy.dumbkaiju.data.DailyUsageReport
import io.github.bigknoxy.dumbkaiju.data.DownloadInstallResult
import io.github.bigknoxy.dumbkaiju.data.EssentialAppsViewMode
import io.github.bigknoxy.dumbkaiju.data.IntelFeedRepository
import io.github.bigknoxy.dumbkaiju.data.IntelFeedUiState
import io.github.bigknoxy.dumbkaiju.data.LauncherPreferences
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.PagerModeController
import io.github.bigknoxy.dumbkaiju.data.UpdateCheckResult
import io.github.bigknoxy.dumbkaiju.data.UsageStatsHelper
import io.github.bigknoxy.dumbkaiju.data.WearSyncManager
import io.github.bigknoxy.dumbkaiju.data.WeatherRepository
import io.github.bigknoxy.dumbkaiju.data.WeatherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuEmblem
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class LauncherScreen {
    HOME,
    DRAWER,
    INSIGHTS,
    SETTINGS,
    INTEL_FEED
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
    val statusMessage: String? = null,
    val installedVersion: String = "0.0.0",
    val availableUpdate: AppUpdateInfo? = null,
    val isCheckingForUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val downloadProgress: Int? = null,
    val updateStatusText: String? = null,
    val weatherState: WeatherUiState = WeatherUiState.Loading,
    val calendarState: CalendarUiState = CalendarUiState(),
    val intelFeedState: IntelFeedUiState = IntelFeedUiState.Loading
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
    private val weatherRepository = WeatherRepository(application)
    private val calendarRepository = CalendarRepository(application)
    private val intelFeedRepository = IntelFeedRepository()
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val installedVersion = AppUpdater.getInstalledVersionName(application)
    private var lastSilentCheckAttemptMs = 0L

    private val _uiState = MutableStateFlow(LauncherUiState(installedVersion = installedVersion))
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
                    val persistedUpdate = resolvePersistedUpdate(settings, state.availableUpdate)
                    state.copy(
                        settings = settings,
                        essentialApps = essential,
                        availableUpdate = persistedUpdate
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
        refreshTelemetry()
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

    fun refreshTelemetry(forceWeather: Boolean = false) {
        refreshWeather(forceRefresh = forceWeather)
        refreshCalendar()
    }

    fun refreshWeather(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val result = weatherRepository.getWeather(forceRefresh = forceRefresh)
            _uiState.update { it.copy(weatherState = result) }
        }
    }

    fun refreshCalendar() {
        viewModelScope.launch {
            val result = calendarRepository.loadUpcomingEvents()
            _uiState.update { it.copy(calendarState = result) }
        }
    }

    fun refreshIntelFeed(forceRefresh: Boolean = false) {
        if (forceRefresh || _uiState.value.intelFeedState !is IntelFeedUiState.Ready) {
            _uiState.update { it.copy(intelFeedState = IntelFeedUiState.Loading) }
        }
        viewModelScope.launch {
            val result = intelFeedRepository.getFeed(forceRefresh = forceRefresh)
            _uiState.update { it.copy(intelFeedState = result) }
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
        when (screen) {
            LauncherScreen.INSIGHTS -> refreshUsageStats()
            LauncherScreen.INTEL_FEED -> refreshIntelFeed()
            else -> Unit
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

    fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            preferences.createFolder(trimmed)
            _uiState.update { it.copy(statusMessage = "FOLDER CREATED: ${trimmed.uppercase(Locale.US)}") }
        }
    }

    fun deleteFolder(folderId: String) {
        viewModelScope.launch {
            preferences.deleteFolder(folderId)
            _uiState.update { it.copy(statusMessage = "FOLDER DELETED") }
        }
    }

    fun toggleAppInFolder(folderId: String, packageName: String) {
        viewModelScope.launch {
            preferences.toggleAppInFolder(folderId, packageName)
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

    fun setShowWeatherCard(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowWeatherCard(enabled)
            if (enabled) {
                refreshWeather()
            }
        }
    }

    fun setShowCalendarCard(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setShowCalendarCard(enabled)
            if (enabled) {
                refreshCalendar()
            }
        }
    }

    fun setEssentialAppsViewMode(mode: EssentialAppsViewMode) {
        viewModelScope.launch {
            preferences.setEssentialAppsViewMode(mode)
        }
    }

    fun setGestureSwipeDownNotifications(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setGestureSwipeDownNotifications(enabled)
        }
    }

    fun setGestureSwipeUpApps(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setGestureSwipeUpApps(enabled)
        }
    }

    fun setGestureSwipeLeftFeed(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setGestureSwipeLeftFeed(enabled)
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

    fun checkForUpdatesIfDue() {
        val currentState = _uiState.value
        if (currentState.isCheckingForUpdate || currentState.isDownloadingUpdate) return

        val now = System.currentTimeMillis()
        if (now - lastSilentCheckAttemptMs < AppUpdater.CHECK_THROTTLE_MILLIS) return

        viewModelScope.launch {
            val persisted = preferences.settingsFlow.first()
            if (now - persisted.lastUpdateCheckMs < AppUpdater.CHECK_THROTTLE_MILLIS) {
                lastSilentCheckAttemptMs = persisted.lastUpdateCheckMs
                return@launch
            }
            lastSilentCheckAttemptMs = now
            performUpdateCheck(manual = false)
        }
    }

    fun checkForUpdatesManual() {
        if (_uiState.value.isCheckingForUpdate || _uiState.value.isDownloadingUpdate) return
        viewModelScope.launch {
            performUpdateCheck(manual = true)
        }
    }

    private suspend fun performUpdateCheck(manual: Boolean) {
        if (manual) {
            _uiState.update {
                it.copy(
                    isCheckingForUpdate = true,
                    updateStatusText = "CHECKING..."
                )
            }
        }
        when (val result = AppUpdater.checkForUpdate(getApplication())) {
            is UpdateCheckResult.UpdateAvailable -> {
                val now = System.currentTimeMillis()
                lastSilentCheckAttemptMs = now
                preferences.saveUpdateCheckResult(
                    checkedAtMs = now,
                    availableVersion = result.update.version,
                    apkUrl = result.update.apkUrl
                )
                _uiState.update {
                    it.copy(
                        isCheckingForUpdate = false,
                        availableUpdate = result.update,
                        updateStatusText = "v${result.update.version} AVAILABLE"
                    )
                }
            }

            is UpdateCheckResult.UpToDate -> {
                val now = System.currentTimeMillis()
                lastSilentCheckAttemptMs = now
                preferences.saveUpdateCheckResult(
                    checkedAtMs = now,
                    availableVersion = "",
                    apkUrl = ""
                )
                _uiState.update {
                    it.copy(
                        isCheckingForUpdate = false,
                        availableUpdate = null,
                        updateStatusText = "UP TO DATE"
                    )
                }
            }

            is UpdateCheckResult.Error -> {
                _uiState.update {
                    it.copy(
                        isCheckingForUpdate = false,
                        updateStatusText = if (manual) "CHECK FAILED: ${result.message}" else it.updateStatusText
                    )
                }
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val state = _uiState.value
        if (state.isDownloadingUpdate) return
        val update = state.availableUpdate ?: return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    downloadProgress = 0,
                    statusMessage = null
                )
            }

            val result = AppUpdater.downloadAndInstallUpdate(
                context = getApplication(),
                apkUrl = update.apkUrl,
                onProgress = { progress ->
                    _uiState.update { it.copy(downloadProgress = progress) }
                }
            )

            when (result) {
                DownloadInstallResult.InstallerLaunched -> {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            downloadProgress = null,
                            statusMessage = "INSTALLER LAUNCHED FOR v${update.version}"
                        )
                    }
                }

                DownloadInstallResult.PermissionRequired -> {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            downloadProgress = null,
                            statusMessage = "ALLOW INSTALL UNKNOWN APPS & TAP UPDATE AGAIN"
                        )
                    }
                }

                is DownloadInstallResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = false,
                            downloadProgress = null,
                            statusMessage = "UPDATE FAILED: ${result.message}"
                        )
                    }
                }
            }
        }
    }

    private fun resolvePersistedUpdate(
        settings: LauncherSettings,
        currentInMemory: AppUpdateInfo?
    ): AppUpdateInfo? {
        if (settings.latestAvailableVersion.isBlank() || settings.latestApkUrl.isBlank()) {
            return null
        }
        if (!AppUpdater.isNewerVersion(settings.latestAvailableVersion, installedVersion)) {
            return null
        }
        if (currentInMemory != null && currentInMemory.version == settings.latestAvailableVersion) {
            return currentInMemory
        }
        return AppUpdateInfo(
            version = settings.latestAvailableVersion,
            releaseName = "v${settings.latestAvailableVersion}",
            releaseNotes = "",
            apkUrl = settings.latestApkUrl
        )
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
