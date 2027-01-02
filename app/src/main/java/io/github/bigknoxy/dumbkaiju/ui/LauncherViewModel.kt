package io.github.bigknoxy.dumbkaiju.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bigknoxy.dumbkaiju.audio.KaijuRoarSynthesizer
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.data.AppRepository
import io.github.bigknoxy.dumbkaiju.data.AppUpdateInfo
import io.github.bigknoxy.dumbkaiju.data.AppUpdater
import io.github.bigknoxy.dumbkaiju.data.CalendarRepository
import io.github.bigknoxy.dumbkaiju.data.CalendarUiState
import io.github.bigknoxy.dumbkaiju.data.DailyUsageReport
import io.github.bigknoxy.dumbkaiju.data.DownloadInstallResult
import io.github.bigknoxy.dumbkaiju.data.EssentialAppsViewMode
import io.github.bigknoxy.dumbkaiju.data.HerdrAuthMode
import io.github.bigknoxy.dumbkaiju.data.IntelFeedCache
import io.github.bigknoxy.dumbkaiju.data.IntelFeedRepository
import io.github.bigknoxy.dumbkaiju.data.IntelFeedUiState
import io.github.bigknoxy.dumbkaiju.data.LauncherPreferences
import io.github.bigknoxy.dumbkaiju.data.KaijuBackdropStyle
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.PagerModeController
import io.github.bigknoxy.dumbkaiju.data.SwipeRightFeedMode
import io.github.bigknoxy.dumbkaiju.data.UpdateCheckResult
import io.github.bigknoxy.dumbkaiju.data.UpdateDownloadStatus
import io.github.bigknoxy.dumbkaiju.data.UsageStatsHelper
import io.github.bigknoxy.dumbkaiju.data.WearSyncManager
import io.github.bigknoxy.dumbkaiju.data.WeatherRepository
import io.github.bigknoxy.dumbkaiju.data.WeatherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuEmblem
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.terminal.HerdrConnectionState
import io.github.bigknoxy.dumbkaiju.terminal.HerdrKeyGenerator
import io.github.bigknoxy.dumbkaiju.terminal.HerdrSecretStore
import io.github.bigknoxy.dumbkaiju.terminal.HerdrSshClient
import io.github.bigknoxy.dumbkaiju.terminal.TerminalKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.Locale

enum class LauncherScreen {
    HOME,
    DRAWER,
    INSIGHTS,
    SETTINGS,
    INTEL_FEED,
    PLUGINS_HUB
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
    val intelFeedState: IntelFeedUiState = IntelFeedUiState.Loading,
    val timerDurationMinutes: Int = 5,
    val timerRemainingSeconds: Int = 5 * 60,
    val timerRunning: Boolean = false,
    val timerCompletedAlert: Boolean = false,
    val herdrHasPrivateKey: Boolean = false,
    val herdrHasPassword: Boolean = false,
    val herdrPublicKey: String = ""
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
    private val intelFeedCacheFile = File(application.cacheDir, INTEL_FEED_CACHE_FILE_NAME)
    private val herdrSecretStore = HerdrSecretStore(application)
    private val herdrSshClient = HerdrSshClient()
    private val audioManager = application.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val installedVersion = AppUpdater.getInstalledVersionName(application)
    private var lastSilentCheckAttemptMs = 0L
    private var lastUsageRefreshElapsedMs = 0L
    private var lastCalendarRefreshElapsedMs = 0L
    private var appsLoaded = false
    private var packageReceiverRegistered = false
    private var downloadPollJob: Job? = null
    private var timerJob: Job? = null
    private var appLoadJob: Job? = null
    private var packageReloadJob: Job? = null
    private var pendingHerdrCommand: String? = null

    private val packageChangesReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_REPLACED,
                Intent.ACTION_PACKAGE_CHANGED -> schedulePackageReload()
            }
        }
    }

    private val _uiState = MutableStateFlow(LauncherUiState(installedVersion = installedVersion))
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    val herdrConnectionState: StateFlow<HerdrConnectionState> = herdrSshClient.connectionState
    val herdrTerminalLines: StateFlow<List<String>> = herdrSshClient.terminalLines
    val herdrLastRxEpochMs: StateFlow<Long> = herdrSshClient.lastRxEpochMs

    init {
        observeSettings()
        registerPackageChangesReceiver()
        refreshHerdrSecretFlags()
        observeHerdrConnection()
        refreshAll()
        viewModelScope.launch {
            while (true) {
                delay(WEATHER_PERIODIC_REFRESH_MS)
                refreshWeatherIfStale()
            }
        }
    }

    private fun observeHerdrConnection() {
        viewModelScope.launch {
            herdrConnectionState.collect { state ->
                when (state) {
                    is HerdrConnectionState.Connected -> {
                        val pending = pendingHerdrCommand
                        pendingHerdrCommand = null
                        if (pending != null) {
                            herdrSshClient.sendCommand(pending)
                        }
                    }

                    is HerdrConnectionState.Error,
                    is HerdrConnectionState.Disconnected -> pendingHerdrCommand = null
                    is HerdrConnectionState.Connecting -> Unit
                }
            }
        }
    }

    private fun refreshHerdrSecretFlags() {
        _uiState.update {
            it.copy(
                herdrHasPrivateKey = herdrSecretStore.hasPrivateKey(),
                herdrHasPassword = herdrSecretStore.hasPassword(),
                herdrPublicKey = herdrSecretStore.getPublicKey().orEmpty()
            )
        }
    }

    private fun registerPackageChangesReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        runCatching {
            ContextCompat.registerReceiver(
                getApplication<Application>(),
                packageChangesReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            packageReceiverRegistered = true
        }
    }

    private fun schedulePackageReload() {
        packageReloadJob?.cancel()
        packageReloadJob = viewModelScope.launch {
            delay(PACKAGE_RELOAD_DEBOUNCE_MS)
            reloadInstalledApps()
        }
    }

    private suspend fun reloadInstalledApps() {
        val apps = appRepository.loadLaunchableApps()
        val detectedMusicApps = appRepository.detectMusicApps(apps)
        val defaults = appRepository.suggestDefaultEssentialPackages(apps)
        preferences.seedDefaultEssentialsIfNeeded(defaults)
        appsLoaded = true
        _uiState.update { state ->
            val essential = computeEssentialApps(apps, state.settings.essentialPackages)
            state.copy(
                installedApps = apps,
                essentialApps = essential,
                musicApps = detectedMusicApps
            )
        }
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
        resumeOrSyncActiveDownload()
        loadInstalledAppsAndUsage()
    }

    fun refreshOnResume() {
        refreshPermissionsAndMedia()
        resumeOrSyncActiveDownload()
        if (!appsLoaded) {
            loadInstalledAppsAndUsage()
        }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (nowElapsed - lastUsageRefreshElapsedMs >= TELEMETRY_REFRESH_INTERVAL_MS) {
            refreshUsageStats()
        }
        if (nowElapsed - lastCalendarRefreshElapsedMs >= TELEMETRY_REFRESH_INTERVAL_MS) {
            refreshCalendar()
        }
    }

    private fun loadInstalledAppsAndUsage() {
        if (appLoadJob?.isActive == true) return
        appLoadJob = viewModelScope.launch {
            val apps = appRepository.loadLaunchableApps()
            val detectedMusicApps = appRepository.detectMusicApps(apps)
            val defaults = appRepository.suggestDefaultEssentialPackages(apps)
            preferences.seedDefaultEssentialsIfNeeded(defaults)

            val labelMap = apps.associate { it.packageName to it.label }
            val report = usageStatsHelper.getTodayUsageReport(labelMap)
            lastUsageRefreshElapsedMs = SystemClock.elapsedRealtime()
            appsLoaded = true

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

    fun refreshWeatherIfStale() {
        refreshWeather(forceRefresh = false)
    }

    fun refreshCalendar() {
        lastCalendarRefreshElapsedMs = SystemClock.elapsedRealtime()
        viewModelScope.launch {
            val result = calendarRepository.loadUpcomingEvents()
            _uiState.update { it.copy(calendarState = result) }
        }
    }

    fun refreshIntelFeed(forceRefresh: Boolean = false) {
        if (forceRefresh || _uiState.value.intelFeedState !is IntelFeedUiState.Ready) {
            _uiState.update { it.copy(intelFeedState = IntelFeedUiState.Loading) }
        }

        val cachedPayload = runCatching {
            IntelFeedCache.loadFromFile(intelFeedCacheFile)
        }.getOrNull()
        val cachedItems = cachedPayload?.items.orEmpty()
        if (cachedItems.isNotEmpty() && _uiState.value.intelFeedState !is IntelFeedUiState.Ready) {
            _uiState.update { it.copy(intelFeedState = IntelFeedUiState.Ready(cachedItems)) }
        }

        viewModelScope.launch {
            val settings = preferences.settingsFlow.first()
            val result = intelFeedRepository.getFeed(
                topics = settings.intelFeedTopics,
                keywords = settings.intelFeedKeywords,
                customUrls = settings.intelFeedCustomUrls,
                forceRefresh = forceRefresh
            )
            when (result) {
                is IntelFeedUiState.Ready -> {
                    if (result.items.isNotEmpty()) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                IntelFeedCache.saveToFile(
                                    intelFeedCacheFile,
                                    result.items,
                                    System.currentTimeMillis()
                                )
                            }
                        }
                    }
                    _uiState.update { state ->
                        state.copy(
                            intelFeedState = result,
                            statusMessage = if (state.statusMessage == FEED_TIMEOUT_STATUS) {
                                null
                            } else {
                                state.statusMessage
                            }
                        )
                    }
                }

                is IntelFeedUiState.Error -> {
                    if (cachedItems.isNotEmpty()) {
                        _uiState.update { state ->
                            state.copy(
                                intelFeedState = IntelFeedUiState.Ready(cachedItems),
                                statusMessage = FEED_TIMEOUT_STATUS
                            )
                        }
                    } else {
                        _uiState.update { it.copy(intelFeedState = result) }
                    }
                }

                IntelFeedUiState.Loading -> {
                    _uiState.update { it.copy(intelFeedState = result) }
                }
            }
        }
    }

    fun refreshUsageStats() {
        lastUsageRefreshElapsedMs = SystemClock.elapsedRealtime()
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

    fun setUse24HourClock(use24Hour: Boolean) {
        viewModelScope.launch {
            preferences.setUse24HourClock(use24Hour)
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

    fun setSwipeRightFeedMode(mode: SwipeRightFeedMode) {
        viewModelScope.launch {
            preferences.setSwipeRightFeedMode(mode)
        }
    }

    fun toggleIntelFeedTopic(topic: String) {
        updateIntelFeedConfig {
            preferences.toggleIntelFeedTopic(topic)
        }
    }

    fun addIntelFeedKeyword(keyword: String) {
        if (keyword.isBlank()) return
        updateIntelFeedConfig {
            preferences.addIntelFeedKeyword(keyword)
        }
    }

    fun removeIntelFeedKeyword(keyword: String) {
        updateIntelFeedConfig {
            preferences.removeIntelFeedKeyword(keyword)
        }
    }

    fun addIntelFeedCustomUrl(url: String) {
        updateIntelFeedConfig {
            preferences.addIntelFeedCustomUrl(url)
        }
    }

    fun removeIntelFeedCustomUrl(url: String) {
        updateIntelFeedConfig {
            preferences.removeIntelFeedCustomUrl(url)
        }
    }

    fun setIntelFeedGroupByCategory(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setIntelFeedGroupByCategory(enabled)
        }
    }

    private fun updateIntelFeedConfig(mutation: suspend () -> Unit) {
        viewModelScope.launch {
            mutation()
            intelFeedRepository.invalidateCache()
            if (_uiState.value.currentScreen == LauncherScreen.INTEL_FEED) {
                refreshIntelFeed(forceRefresh = true)
            }
        }
    }

    fun setLockScreenEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLockScreenEnabled(enabled)
        }
    }

    fun setLockBackdropStyle(style: KaijuBackdropStyle) {
        viewModelScope.launch {
            preferences.setLockBackdropStyle(style)
        }
    }

    fun setLockPluginGuardian(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLockPluginGuardian(enabled)
        }
    }

    fun setLockPluginWeather(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLockPluginWeather(enabled)
        }
    }

    fun setLockPluginCalendar(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLockPluginCalendar(enabled)
        }
    }

    fun setLockPluginStatus(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setLockPluginStatus(enabled)
        }
    }

    fun setPluginChecklistEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPluginChecklistEnabled(enabled)
        }
    }

    fun setPluginCountdownEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPluginCountdownEnabled(enabled)
        }
    }

    fun setPluginTimerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPluginTimerEnabled(enabled)
        }
    }

    fun setPluginArcadeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPluginArcadeEnabled(enabled)
        }
    }

    fun setPluginHerdrTerminalEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPluginHerdrTerminalEnabled(enabled)
        }
    }

    fun setPluginAsciiShrineEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPluginAsciiShrineEnabled(enabled)
        }
    }

    fun setHerdrHost(host: String) {
        viewModelScope.launch {
            preferences.setHerdrHost(host)
        }
    }

    fun setHerdrPort(port: Int) {
        viewModelScope.launch {
            preferences.setHerdrPort(port)
        }
    }

    fun setHerdrUsername(username: String) {
        viewModelScope.launch {
            preferences.setHerdrUsername(username)
        }
    }

    fun setHerdrAuthMode(mode: HerdrAuthMode) {
        viewModelScope.launch {
            preferences.setHerdrAuthMode(mode)
        }
    }

    fun setHerdrStartupCommand(command: String) {
        viewModelScope.launch {
            preferences.setHerdrStartupCommand(command)
        }
    }

    fun saveHerdrConfig(
        host: String,
        port: Int,
        username: String,
        authMode: HerdrAuthMode,
        startupCommand: String
    ) {
        viewModelScope.launch {
            preferences.setHerdrHost(host)
            preferences.setHerdrPort(port)
            preferences.setHerdrUsername(username)
            preferences.setHerdrAuthMode(authMode)
            preferences.setHerdrStartupCommand(startupCommand)
        }
    }

    fun saveHerdrSecrets(privateKey: String?, passphrase: String?, password: String?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                if (privateKey != null) herdrSecretStore.savePrivateKey(privateKey)
                if (passphrase != null) herdrSecretStore.savePassphrase(passphrase)
                if (password != null) herdrSecretStore.savePassword(password)
            }
            refreshHerdrSecretFlags()
        }
    }

    fun generateHerdrSshKeyPair() {
        viewModelScope.launch {
            _uiState.update { it.copy(statusMessage = "GENERATING SSH KEYPAIR...") }
            val generated = withContext(Dispatchers.Default) {
                runCatching { HerdrKeyGenerator.generateRsaKeyPair() }.getOrNull()
            }
            if (generated == null) {
                _uiState.update { it.copy(statusMessage = "SSH KEYPAIR GENERATION FAILED") }
                return@launch
            }
            withContext(Dispatchers.IO) {
                herdrSecretStore.savePrivateKey(generated.privateKeyPem)
                herdrSecretStore.savePublicKey(generated.publicKeyAuthorizedLine)
            }
            preferences.setHerdrAuthMode(HerdrAuthMode.PRIVATE_KEY)
            _uiState.update {
                it.copy(
                    herdrHasPrivateKey = herdrSecretStore.hasPrivateKey(),
                    herdrPublicKey = generated.publicKeyAuthorizedLine,
                    statusMessage = "SSH KEYPAIR GENERATED — COPY & RUN INSTALL CMD ON DEVBOX"
                )
            }
        }
    }

    fun connectHerdr() {
        val currentState = herdrConnectionState.value
        if (currentState is HerdrConnectionState.Connected ||
            currentState is HerdrConnectionState.Connecting
        ) {
            return
        }
        viewModelScope.launch {
            val settings = preferences.settingsFlow.first()
            val host = settings.herdrHost.trim()
            if (host.isBlank()) return@launch
            val secrets = withContext(Dispatchers.IO) {
                Triple(
                    herdrSecretStore.getPrivateKey().orEmpty(),
                    herdrSecretStore.getPassphrase().orEmpty(),
                    herdrSecretStore.getPassword().orEmpty()
                )
            }
            herdrSshClient.connect(
                host = host,
                port = settings.herdrPort.coerceIn(1, 65535),
                username = settings.herdrUsername.trim().ifBlank { "root" },
                authMode = settings.herdrAuthMode,
                privateKeyPem = secrets.first,
                passphrase = secrets.second,
                password = secrets.third,
                startupCommand = settings.herdrStartupCommand
            )
        }
    }

    fun disconnectHerdr() {
        pendingHerdrCommand = null
        herdrSshClient.disconnect()
    }

    fun sendHerdrCommand(cmd: String) {
        if (herdrConnectionState.value is HerdrConnectionState.Connected) {
            herdrSshClient.sendCommand(cmd)
            return
        }
        if (_uiState.value.settings.herdrHost.isBlank()) return
        pendingHerdrCommand = cmd
        if (herdrConnectionState.value !is HerdrConnectionState.Connecting) {
            connectHerdr()
        }
    }

    fun sendHerdrKey(key: TerminalKey) {
        herdrSshClient.sendKey(key)
    }

    fun resizeHerdrTerminal(cols: Int, rows: Int) {
        herdrSshClient.resize(cols, rows)
    }

    fun clearHerdrTerminal() {
        herdrSshClient.clearBuffer()
    }

    fun addChecklistItem(text: String) {
        viewModelScope.launch {
            preferences.addChecklistItem(text)
        }
    }

    fun toggleChecklistItem(id: String) {
        viewModelScope.launch {
            preferences.toggleChecklistItem(id)
        }
    }

    fun deleteChecklistItem(id: String) {
        viewModelScope.launch {
            preferences.deleteChecklistItem(id)
        }
    }

    fun archiveCompletedChecklistItems() {
        viewModelScope.launch {
            val current = _uiState.value.settings.checklistItems
            val archivedCount = current.count { it.done }
            if (archivedCount == 0) return@launch
            val remaining = current.filterNot { it.done }
            preferences.setChecklistItems(remaining)
            _uiState.update {
                it.copy(statusMessage = "ARCHIVED $archivedCount COMPLETED TASK(S)")
            }
        }
    }

    fun setCountdownLabel(label: String) {
        viewModelScope.launch {
            preferences.setCountdownLabel(label)
        }
    }

    fun updateCountdown(label: String, targetEpochDay: Long) {
        viewModelScope.launch {
            preferences.setCountdownLabel(label)
            preferences.setCountdownTargetEpochDay(targetEpochDay)
        }
    }

    fun shiftCountdownTargetDays(deltaDays: Long) {
        viewModelScope.launch {
            preferences.shiftCountdownTargetDays(deltaDays)
        }
    }

    fun resetCountdownToday() {
        viewModelScope.launch {
            preferences.setCountdownTargetEpochDay(LocalDate.now().toEpochDay())
        }
    }

    fun updateArcadeHighScore(score: Int) {
        if (score <= _uiState.value.settings.arcadeHighScore) return
        viewModelScope.launch {
            preferences.updateArcadeHighScore(score)
        }
    }

    fun selectTimerPreset(minutes: Int) {
        timerJob?.cancel()
        _uiState.update {
            it.copy(
                timerDurationMinutes = minutes,
                timerRemainingSeconds = minutes * 60,
                timerRunning = false,
                timerCompletedAlert = false
            )
        }
    }

    fun toggleTimerRunning() {
        val current = _uiState.value
        if (current.timerRunning) {
            timerJob?.cancel()
            _uiState.update { it.copy(timerRunning = false) }
            return
        }
        val startSeconds = if (current.timerRemainingSeconds <= 0) {
            current.timerDurationMinutes * 60
        } else {
            current.timerRemainingSeconds
        }
        _uiState.update {
            it.copy(
                timerRemainingSeconds = startSeconds,
                timerRunning = true,
                timerCompletedAlert = false
            )
        }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val next = (_uiState.value.timerRemainingSeconds - 1).coerceAtLeast(0)
                if (next == 0) {
                    _uiState.update {
                        it.copy(
                            timerRemainingSeconds = 0,
                            timerRunning = false,
                            timerCompletedAlert = true
                        )
                    }
                    if (_uiState.value.settings.roarSoundEnabled) {
                        KaijuRoarSynthesizer.playRoar(_uiState.value.settings.kaijuEmblem)
                    }
                    break
                } else {
                    _uiState.update { it.copy(timerRemainingSeconds = next) }
                }
            }
        }
    }

    fun resetTimer() {
        timerJob?.cancel()
        _uiState.update {
            it.copy(
                timerRemainingSeconds = it.timerDurationMinutes * 60,
                timerRunning = false,
                timerCompletedAlert = false
            )
        }
    }

    fun dismissTimerAlert() {
        _uiState.update { it.copy(timerCompletedAlert = false) }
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

            val downloadId = withContext(Dispatchers.IO) {
                runCatching {
                    AppUpdater.enqueueUpdateDownload(getApplication(), update.apkUrl)
                }.getOrNull()
            }

            if (downloadId == null || downloadId <= 0L) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgress = null,
                        statusMessage = "UPDATE FAILED: UNABLE TO START DOWNLOAD",
                        updateStatusText = "UPDATE FAILED: UNABLE TO START DOWNLOAD"
                    )
                }
                return@launch
            }

            startDownloadPolling(downloadId = downloadId, targetVersion = update.version)
        }
    }

    private fun resumeOrSyncActiveDownload() {
        if (downloadPollJob?.isActive == true) return
        viewModelScope.launch {
            val context = getApplication<Application>()
            val activeDownloadId = AppUpdater.getActiveDownloadId(context)
            if (activeDownloadId <= 0L) {
                if (_uiState.value.isDownloadingUpdate) {
                    _uiState.update {
                        it.copy(isDownloadingUpdate = false, downloadProgress = null)
                    }
                }
                return@launch
            }

            val targetVersion = _uiState.value.availableUpdate?.version
            val downloadState = withContext(Dispatchers.IO) {
                AppUpdater.queryDownloadStatus(context, activeDownloadId)
            }
            when (downloadState.status) {
                UpdateDownloadStatus.PENDING,
                UpdateDownloadStatus.RUNNING -> {
                    _uiState.update {
                        it.copy(
                            isDownloadingUpdate = true,
                            downloadProgress = downloadState.progressPercent
                        )
                    }
                    startDownloadPolling(downloadId = activeDownloadId, targetVersion = targetVersion)
                }

                UpdateDownloadStatus.SUCCESSFUL -> {
                    handleDownloadSuccess(context, activeDownloadId, targetVersion)
                }

                UpdateDownloadStatus.FAILED -> {
                    handleDownloadFailure(context, activeDownloadId, downloadState.errorMessage)
                }
            }
        }
    }

    private fun startDownloadPolling(downloadId: Long, targetVersion: String?) {
        downloadPollJob?.cancel()
        downloadPollJob = viewModelScope.launch {
            val context = getApplication<Application>()
            while (isActive) {
                val downloadState = withContext(Dispatchers.IO) {
                    AppUpdater.queryDownloadStatus(context, downloadId)
                }
                when (downloadState.status) {
                    UpdateDownloadStatus.PENDING,
                    UpdateDownloadStatus.RUNNING -> {
                        _uiState.update {
                            it.copy(
                                isDownloadingUpdate = true,
                                downloadProgress = downloadState.progressPercent
                            )
                        }
                    }

                    UpdateDownloadStatus.SUCCESSFUL -> {
                        handleDownloadSuccess(context, downloadId, targetVersion)
                        break
                    }

                    UpdateDownloadStatus.FAILED -> {
                        handleDownloadFailure(context, downloadId, downloadState.errorMessage)
                        break
                    }
                }
                delay(400L)
            }
        }
    }

    private suspend fun handleDownloadSuccess(
        context: Context,
        downloadId: Long,
        targetVersion: String?
    ) {
        val versionSuffix = targetVersion?.let { " FOR v$it" }.orEmpty()
        val claimedByViewModel = AppUpdater.consumeActiveDownloadIdIfMatches(context, downloadId)
        val installResult = if (claimedByViewModel) {
            val apkFile = withContext(Dispatchers.IO) {
                AppUpdater.getUpdateApkFile(context)
            }
            if (apkFile != null) {
                AppUpdater.launchApkInstaller(context, apkFile)
            } else {
                DownloadInstallResult.Error("APK FILE MISSING")
            }
        } else {
            if (!context.packageManager.canRequestPackageInstalls()) {
                DownloadInstallResult.PermissionRequired
            } else {
                DownloadInstallResult.InstallerLaunched
            }
        }

        val statusMessage = when (installResult) {
            DownloadInstallResult.InstallerLaunched ->
                "INSTALLER LAUNCHED$versionSuffix"

            DownloadInstallResult.PermissionRequired ->
                "ALLOW INSTALL UNKNOWN APPS & TAP UPDATE AGAIN"

            is DownloadInstallResult.Error ->
                "UPDATE FAILED: ${installResult.message}"
        }

        _uiState.update {
            it.copy(
                isDownloadingUpdate = false,
                downloadProgress = null,
                statusMessage = statusMessage
            )
        }
    }

    private fun handleDownloadFailure(
        context: Context,
        downloadId: Long,
        errorMessage: String?
    ) {
        AppUpdater.consumeActiveDownloadIdIfMatches(context, downloadId)
        val errorDetail = errorMessage ?: "DOWNLOAD FAILED"
        _uiState.update {
            it.copy(
                isDownloadingUpdate = false,
                downloadProgress = null,
                statusMessage = "UPDATE FAILED: $errorDetail",
                updateStatusText = "UPDATE FAILED: $errorDetail"
            )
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

    override fun onCleared() {
        if (packageReceiverRegistered) {
            runCatching {
                getApplication<Application>().unregisterReceiver(packageChangesReceiver)
            }
        }
        packageReloadJob?.cancel()
        appLoadJob?.cancel()
        herdrSshClient.disconnect()
        super.onCleared()
    }

    companion object {
        private const val TELEMETRY_REFRESH_INTERVAL_MS = 60_000L
        private const val PACKAGE_RELOAD_DEBOUNCE_MS = 300L
        private const val WEATHER_PERIODIC_REFRESH_MS = 30 * 60_000L
        private const val INTEL_FEED_CACHE_FILE_NAME = "intel_feed_cache.json"
        private const val FEED_TIMEOUT_STATUS = "FEED TIMEOUT \u2014 SHOWING CACHED DISPATCHES"
    }
}
