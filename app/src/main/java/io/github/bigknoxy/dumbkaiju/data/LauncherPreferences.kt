package io.github.bigknoxy.dumbkaiju.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuEmblem
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dumbkaiju_prefs")

enum class EssentialAppsViewMode {
    LIST,
    ICONS
}

enum class SwipeRightFeedMode {
    KAIJU_INTEL,
    GOOGLE_APP
}

enum class HerdrAuthMode {
    PRIVATE_KEY,
    PASSWORD;

    companion object {
        fun fromName(raw: String?): HerdrAuthMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PRIVATE_KEY
    }
}

enum class KaijuBackdropStyle {
    RADAR,
    HORIZON_GRID,
    TOKYO_SKYLINE,
    DITHER_MOON,
    CRT_MONITOR,
    WIREFRAME_GLOBE;

    companion object {
        fun fromName(raw: String?): KaijuBackdropStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: RADAR
    }
}

data class AppFolder(
    val id: String,
    val name: String,
    val packageNames: List<String> = emptyList()
)

data class ChecklistItem(
    val id: String,
    val text: String,
    val done: Boolean = false
)

data class LauncherSettings(
    val themeMode: KaijuThemeMode = KaijuThemeMode.SHOWA_CRT,
    val scanlinesEnabled: Boolean = true,
    val kaijuEmblem: KaijuEmblem = KaijuEmblem.ALPHA_TITAN,
    val roarSoundEnabled: Boolean = true,
    val pagerModeActive: Boolean = false,
    val essentialPackages: Set<String> = emptySet(),
    val appFolders: List<AppFolder> = emptyList(),
    val restrictedPackages: Set<String> = emptySet(),
    val pauseCodeEnabled: Boolean = true,
    val pauseCodeLength: Int = 4,
    val pauseCode: String = DEFAULT_PAUSE_CODE,
    val essentialsSeeded: Boolean = false,
    val hideStatusBar: Boolean = false,
    val use24HourClock: Boolean = true,
    val defaultMusicPackage: String = "",
    val showWeatherCard: Boolean = true,
    val showCalendarCard: Boolean = true,
    val essentialAppsViewMode: EssentialAppsViewMode = EssentialAppsViewMode.LIST,
    val gestureSwipeDownNotifications: Boolean = true,
    val gestureSwipeUpApps: Boolean = true,
    val gestureSwipeLeftFeed: Boolean = true,
    val swipeRightFeedMode: SwipeRightFeedMode = SwipeRightFeedMode.KAIJU_INTEL,
    val intelFeedTopics: Set<String> = DEFAULT_INTEL_TOPICS,
    val intelFeedKeywords: List<String> = emptyList(),
    val intelFeedCustomUrls: List<String> = emptyList(),
    val intelFeedGroupByCategory: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val latestAvailableVersion: String = "",
    val latestApkUrl: String = "",
    val lockScreenEnabled: Boolean = false,
    val lockBackdropStyle: KaijuBackdropStyle = KaijuBackdropStyle.RADAR,
    val lockPluginGuardian: Boolean = true,
    val lockPluginWeather: Boolean = true,
    val lockPluginCalendar: Boolean = true,
    val lockPluginStatus: Boolean = true,
    val pluginChecklistEnabled: Boolean = true,
    val pluginCountdownEnabled: Boolean = true,
    val pluginTimerEnabled: Boolean = true,
    val pluginArcadeEnabled: Boolean = true,
    val checklistItemsJson: String = "[]",
    val countdownLabel: String = DEFAULT_COUNTDOWN_LABEL,
    val countdownTargetEpochDay: Long = defaultCountdownTargetEpochDay(),
    val arcadeHighScore: Int = 0,
    val pluginHerdrTerminalEnabled: Boolean = true,
    val pluginAsciiShrineEnabled: Boolean = true,
    val herdrHost: String = "",
    val herdrPort: Int = 22,
    val herdrUsername: String = "root",
    val herdrAuthMode: HerdrAuthMode = HerdrAuthMode.PRIVATE_KEY,
    val herdrStartupCommand: String = ""
) {
    val checklistItems: List<ChecklistItem>
        get() = parseChecklistItemsJson(checklistItemsJson)

    val hasAnyPluginEnabled: Boolean
        get() = pluginChecklistEnabled || pluginCountdownEnabled || pluginTimerEnabled || pluginArcadeEnabled

    companion object {
        const val DEFAULT_PAUSE_CODE = "1954"
        const val DEFAULT_COUNTDOWN_LABEL = "NEXT MISSION"
        const val MAX_ESSENTIAL_SLOTS = 12
        val VALID_CODE_LENGTHS = listOf(4, 6, 8)
        val AVAILABLE_INTEL_TOPICS = listOf(
            "TECH",
            "SCIENCE",
            "BUSINESS",
            "SPORTS",
            "GAMING",
            "ENTERTAINMENT",
            "WORLD"
        )
        val DEFAULT_INTEL_TOPICS = setOf("TECH", "SCIENCE")

        fun defaultCountdownTargetEpochDay(): Long = LocalDate.now().toEpochDay() + 7L
    }
}

class LauncherPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SCANLINES_ENABLED = booleanPreferencesKey("scanlines_enabled")
        val KAIJU_EMBLEM = stringPreferencesKey("kaiju_emblem")
        val ROAR_SOUND_ENABLED = booleanPreferencesKey("roar_sound_enabled")
        val PAGER_MODE_ACTIVE = booleanPreferencesKey("pager_mode_active")
        val ESSENTIAL_PACKAGES = stringSetPreferencesKey("essential_packages")
        val APP_FOLDERS = stringPreferencesKey("app_folders")
        val RESTRICTED_PACKAGES = stringSetPreferencesKey("restricted_packages")
        val PAUSE_CODE_ENABLED = booleanPreferencesKey("pause_code_enabled")
        val PAUSE_CODE_LENGTH = intPreferencesKey("pause_code_length")
        val PAUSE_CODE = stringPreferencesKey("pause_code")
        val ESSENTIALS_SEEDED = booleanPreferencesKey("essentials_seeded")
        val HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        val USE_24_HOUR_CLOCK = booleanPreferencesKey("use_24_hour_clock")
        val DEFAULT_MUSIC_PACKAGE = stringPreferencesKey("default_music_package")
        val SHOW_WEATHER_CARD = booleanPreferencesKey("show_weather_card")
        val SHOW_CALENDAR_CARD = booleanPreferencesKey("show_calendar_card")
        val ESSENTIAL_APPS_VIEW_MODE = stringPreferencesKey("essential_apps_view_mode")
        val GESTURE_SWIPE_DOWN_NOTIFICATIONS = booleanPreferencesKey("gesture_swipe_down_notifications")
        val GESTURE_SWIPE_UP_APPS = booleanPreferencesKey("gesture_swipe_up_apps")
        val GESTURE_SWIPE_LEFT_FEED = booleanPreferencesKey("gesture_swipe_left_feed")
        val SWIPE_RIGHT_FEED_MODE = stringPreferencesKey("swipe_right_feed_mode")
        val INTEL_FEED_TOPICS = stringSetPreferencesKey("intel_feed_topics")
        val INTEL_FEED_KEYWORDS = stringPreferencesKey("intel_feed_keywords")
        val INTEL_FEED_CUSTOM_URLS = stringPreferencesKey("intel_feed_custom_urls")
        val INTEL_FEED_GROUP_BY_CATEGORY = booleanPreferencesKey("intel_feed_group_by_category")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val LATEST_AVAILABLE_VERSION = stringPreferencesKey("latest_available_version")
        val LATEST_APK_URL = stringPreferencesKey("latest_apk_url")
        val LOCK_SCREEN_ENABLED = booleanPreferencesKey("lock_screen_enabled")
        val LOCK_BACKDROP_STYLE = stringPreferencesKey("lock_backdrop_style")
        val LOCK_PLUGIN_GUARDIAN = booleanPreferencesKey("lock_plugin_guardian")
        val LOCK_PLUGIN_WEATHER = booleanPreferencesKey("lock_plugin_weather")
        val LOCK_PLUGIN_CALENDAR = booleanPreferencesKey("lock_plugin_calendar")
        val LOCK_PLUGIN_STATUS = booleanPreferencesKey("lock_plugin_status")
        val PLUGIN_CHECKLIST_ENABLED = booleanPreferencesKey("plugin_checklist_enabled")
        val PLUGIN_COUNTDOWN_ENABLED = booleanPreferencesKey("plugin_countdown_enabled")
        val PLUGIN_TIMER_ENABLED = booleanPreferencesKey("plugin_timer_enabled")
        val PLUGIN_ARCADE_ENABLED = booleanPreferencesKey("plugin_arcade_enabled")
        val CHECKLIST_ITEMS_JSON = stringPreferencesKey("checklist_items_json")
        val COUNTDOWN_LABEL = stringPreferencesKey("countdown_label")
        val COUNTDOWN_TARGET_EPOCH_DAY = longPreferencesKey("countdown_target_epoch_day")
        val ARCADE_HIGH_SCORE = intPreferencesKey("arcade_high_score")
        val PLUGIN_HERDR_TERMINAL_ENABLED = booleanPreferencesKey("plugin_herdr_terminal_enabled")
        val PLUGIN_ASCII_SHRINE_ENABLED = booleanPreferencesKey("plugin_ascii_shrine_enabled")
        val HERDR_HOST = stringPreferencesKey("herdr_host")
        val HERDR_PORT = intPreferencesKey("herdr_port")
        val HERDR_USERNAME = stringPreferencesKey("herdr_username")
        val HERDR_AUTH_MODE = stringPreferencesKey("herdr_auth_mode")
        val HERDR_STARTUP_COMMAND = stringPreferencesKey("herdr_startup_command")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val themeMode = KaijuThemeMode.fromName(prefs[Keys.THEME_MODE])
        val lockBackdropStyle = KaijuBackdropStyle.fromName(prefs[Keys.LOCK_BACKDROP_STYLE])
        val rawEmblem = prefs[Keys.KAIJU_EMBLEM]
        val kaijuEmblem = KaijuEmblem.entries.firstOrNull { it.name == rawEmblem }
            ?: KaijuEmblem.ALPHA_TITAN
        val rawLength = prefs[Keys.PAUSE_CODE_LENGTH] ?: 4
        val codeLength = if (rawLength in LauncherSettings.VALID_CODE_LENGTHS) rawLength else 4
        val rawCode = prefs[Keys.PAUSE_CODE] ?: LauncherSettings.DEFAULT_PAUSE_CODE
        val rawViewMode = prefs[Keys.ESSENTIAL_APPS_VIEW_MODE]
        val essentialAppsViewMode = EssentialAppsViewMode.entries.firstOrNull { it.name == rawViewMode }
            ?: EssentialAppsViewMode.LIST
        val rawSwipeRightMode = prefs[Keys.SWIPE_RIGHT_FEED_MODE]
        val swipeRightFeedMode = SwipeRightFeedMode.entries.firstOrNull { it.name == rawSwipeRightMode }
            ?: SwipeRightFeedMode.KAIJU_INTEL
        val herdrAuthMode = HerdrAuthMode.fromName(prefs[Keys.HERDR_AUTH_MODE])

        LauncherSettings(
            themeMode = themeMode,
            scanlinesEnabled = prefs[Keys.SCANLINES_ENABLED] ?: true,
            kaijuEmblem = kaijuEmblem,
            roarSoundEnabled = prefs[Keys.ROAR_SOUND_ENABLED] ?: true,
            pagerModeActive = prefs[Keys.PAGER_MODE_ACTIVE] ?: false,
            essentialPackages = prefs[Keys.ESSENTIAL_PACKAGES] ?: emptySet(),
            appFolders = parseFoldersJson(prefs[Keys.APP_FOLDERS]),
            restrictedPackages = prefs[Keys.RESTRICTED_PACKAGES] ?: emptySet(),
            pauseCodeEnabled = prefs[Keys.PAUSE_CODE_ENABLED] ?: true,
            pauseCodeLength = codeLength,
            pauseCode = normalizeCode(rawCode, codeLength),
            essentialsSeeded = prefs[Keys.ESSENTIALS_SEEDED] ?: false,
            hideStatusBar = prefs[Keys.HIDE_STATUS_BAR] ?: false,
            use24HourClock = prefs[Keys.USE_24_HOUR_CLOCK] ?: true,
            defaultMusicPackage = prefs[Keys.DEFAULT_MUSIC_PACKAGE] ?: "",
            showWeatherCard = prefs[Keys.SHOW_WEATHER_CARD] ?: true,
            showCalendarCard = prefs[Keys.SHOW_CALENDAR_CARD] ?: true,
            essentialAppsViewMode = essentialAppsViewMode,
            gestureSwipeDownNotifications = prefs[Keys.GESTURE_SWIPE_DOWN_NOTIFICATIONS] ?: true,
            gestureSwipeUpApps = prefs[Keys.GESTURE_SWIPE_UP_APPS] ?: true,
            gestureSwipeLeftFeed = prefs[Keys.GESTURE_SWIPE_LEFT_FEED] ?: true,
            swipeRightFeedMode = swipeRightFeedMode,
            intelFeedTopics = prefs[Keys.INTEL_FEED_TOPICS] ?: LauncherSettings.DEFAULT_INTEL_TOPICS,
            intelFeedKeywords = parseStringListJson(prefs[Keys.INTEL_FEED_KEYWORDS]),
            intelFeedCustomUrls = parseStringListJson(prefs[Keys.INTEL_FEED_CUSTOM_URLS]),
            intelFeedGroupByCategory = prefs[Keys.INTEL_FEED_GROUP_BY_CATEGORY] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            latestAvailableVersion = prefs[Keys.LATEST_AVAILABLE_VERSION] ?: "",
            latestApkUrl = prefs[Keys.LATEST_APK_URL] ?: "",
            lockScreenEnabled = prefs[Keys.LOCK_SCREEN_ENABLED] ?: false,
            lockBackdropStyle = lockBackdropStyle,
            lockPluginGuardian = prefs[Keys.LOCK_PLUGIN_GUARDIAN] ?: true,
            lockPluginWeather = prefs[Keys.LOCK_PLUGIN_WEATHER] ?: true,
            lockPluginCalendar = prefs[Keys.LOCK_PLUGIN_CALENDAR] ?: true,
            lockPluginStatus = prefs[Keys.LOCK_PLUGIN_STATUS] ?: true,
            pluginChecklistEnabled = prefs[Keys.PLUGIN_CHECKLIST_ENABLED] ?: true,
            pluginCountdownEnabled = prefs[Keys.PLUGIN_COUNTDOWN_ENABLED] ?: true,
            pluginTimerEnabled = prefs[Keys.PLUGIN_TIMER_ENABLED] ?: true,
            pluginArcadeEnabled = prefs[Keys.PLUGIN_ARCADE_ENABLED] ?: true,
            checklistItemsJson = prefs[Keys.CHECKLIST_ITEMS_JSON] ?: "[]",
            countdownLabel = prefs[Keys.COUNTDOWN_LABEL] ?: LauncherSettings.DEFAULT_COUNTDOWN_LABEL,
            countdownTargetEpochDay = prefs[Keys.COUNTDOWN_TARGET_EPOCH_DAY]
                ?: LauncherSettings.defaultCountdownTargetEpochDay(),
            arcadeHighScore = prefs[Keys.ARCADE_HIGH_SCORE] ?: 0,
            pluginHerdrTerminalEnabled = prefs[Keys.PLUGIN_HERDR_TERMINAL_ENABLED] ?: true,
            pluginAsciiShrineEnabled = prefs[Keys.PLUGIN_ASCII_SHRINE_ENABLED] ?: true,
            herdrHost = prefs[Keys.HERDR_HOST] ?: "",
            herdrPort = (prefs[Keys.HERDR_PORT] ?: 22).coerceIn(1, 65535),
            herdrUsername = prefs[Keys.HERDR_USERNAME] ?: "root",
            herdrAuthMode = herdrAuthMode,
            herdrStartupCommand = prefs[Keys.HERDR_STARTUP_COMMAND] ?: ""
        )
    }

    suspend fun setThemeMode(mode: KaijuThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setScanlinesEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SCANLINES_ENABLED] = enabled
        }
    }

    suspend fun setKaijuEmblem(emblem: KaijuEmblem) {
        context.dataStore.edit { prefs ->
            prefs[Keys.KAIJU_EMBLEM] = emblem.name
        }
    }

    suspend fun setRoarSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ROAR_SOUND_ENABLED] = enabled
        }
    }

    suspend fun setPagerModeActive(active: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PAGER_MODE_ACTIVE] = active
        }
    }

    suspend fun togglePagerMode(): Boolean {
        var newState = false
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PAGER_MODE_ACTIVE] ?: false
            newState = !current
            prefs[Keys.PAGER_MODE_ACTIVE] = newState
        }
        return newState
    }

    suspend fun seedDefaultEssentialsIfNeeded(candidatePackages: Set<String>) {
        context.dataStore.edit { prefs ->
            val alreadySeeded = prefs[Keys.ESSENTIALS_SEEDED] ?: false
            if (!alreadySeeded) {
                val existing = prefs[Keys.ESSENTIAL_PACKAGES] ?: emptySet()
                if (existing.isEmpty() && candidatePackages.isNotEmpty()) {
                    prefs[Keys.ESSENTIAL_PACKAGES] = candidatePackages
                        .take(LauncherSettings.MAX_ESSENTIAL_SLOTS)
                        .toSet()
                }
                prefs[Keys.ESSENTIALS_SEEDED] = true
            }
        }
    }

    suspend fun setEssentialPackage(packageName: String, essential: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ESSENTIAL_PACKAGES] ?: emptySet()).toMutableSet()
            if (essential) {
                if (current.size < LauncherSettings.MAX_ESSENTIAL_SLOTS) {
                    current.add(packageName)
                }
            } else {
                current.remove(packageName)
            }
            prefs[Keys.ESSENTIAL_PACKAGES] = current
            prefs[Keys.ESSENTIALS_SEEDED] = true
        }
    }

    suspend fun toggleEssentialPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.ESSENTIAL_PACKAGES] ?: emptySet()).toMutableSet()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else if (current.size < LauncherSettings.MAX_ESSENTIAL_SLOTS) {
                current.add(packageName)
            }
            prefs[Keys.ESSENTIAL_PACKAGES] = current
            prefs[Keys.ESSENTIALS_SEEDED] = true
        }
    }

    suspend fun toggleRestrictedPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.RESTRICTED_PACKAGES] ?: emptySet()).toMutableSet()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.RESTRICTED_PACKAGES] = current
        }
    }

    suspend fun createFolder(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = parseFoldersJson(prefs[Keys.APP_FOLDERS]).toMutableList()
            current.add(
                AppFolder(
                    id = UUID.randomUUID().toString(),
                    name = trimmed,
                    packageNames = emptyList()
                )
            )
            prefs[Keys.APP_FOLDERS] = serializeFoldersJson(current)
        }
    }

    suspend fun deleteFolder(folderId: String) {
        context.dataStore.edit { prefs ->
            val updated = parseFoldersJson(prefs[Keys.APP_FOLDERS])
                .filterNot { it.id == folderId }
            prefs[Keys.APP_FOLDERS] = serializeFoldersJson(updated)
        }
    }

    suspend fun toggleAppInFolder(folderId: String, packageName: String) {
        context.dataStore.edit { prefs ->
            val updated = parseFoldersJson(prefs[Keys.APP_FOLDERS]).map { folder ->
                if (folder.id != folderId) {
                    folder
                } else {
                    val nextPackages = if (packageName in folder.packageNames) {
                        folder.packageNames - packageName
                    } else {
                        folder.packageNames + packageName
                    }
                    folder.copy(packageNames = nextPackages)
                }
            }
            prefs[Keys.APP_FOLDERS] = serializeFoldersJson(updated)
        }
    }

    suspend fun setPauseCodeEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PAUSE_CODE_ENABLED] = enabled
        }
    }

    suspend fun setPauseCodeLength(length: Int) {
        if (length !in LauncherSettings.VALID_CODE_LENGTHS) return
        context.dataStore.edit { prefs ->
            prefs[Keys.PAUSE_CODE_LENGTH] = length
            val currentCode = prefs[Keys.PAUSE_CODE] ?: LauncherSettings.DEFAULT_PAUSE_CODE
            prefs[Keys.PAUSE_CODE] = normalizeCode(currentCode, length)
        }
    }

    suspend fun setPauseCode(code: String) {
        val digitsOnly = code.filter { it.isDigit() }
        if (digitsOnly.isEmpty()) return
        context.dataStore.edit { prefs ->
            val length = prefs[Keys.PAUSE_CODE_LENGTH] ?: 4
            prefs[Keys.PAUSE_CODE] = normalizeCode(digitsOnly, length)
        }
    }

    suspend fun setHideStatusBar(hidden: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HIDE_STATUS_BAR] = hidden
        }
    }

    suspend fun setUse24HourClock(use24Hour: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_24_HOUR_CLOCK] = use24Hour
        }
    }

    suspend fun setDefaultMusicPackage(packageName: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_MUSIC_PACKAGE] = packageName
        }
    }

    suspend fun setShowWeatherCard(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_WEATHER_CARD] = enabled
        }
    }

    suspend fun setShowCalendarCard(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOW_CALENDAR_CARD] = enabled
        }
    }

    suspend fun setEssentialAppsViewMode(mode: EssentialAppsViewMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ESSENTIAL_APPS_VIEW_MODE] = mode.name
        }
    }

    suspend fun setGestureSwipeDownNotifications(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GESTURE_SWIPE_DOWN_NOTIFICATIONS] = enabled
        }
    }

    suspend fun setGestureSwipeUpApps(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GESTURE_SWIPE_UP_APPS] = enabled
        }
    }

    suspend fun setGestureSwipeLeftFeed(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GESTURE_SWIPE_LEFT_FEED] = enabled
        }
    }

    suspend fun setSwipeRightFeedMode(mode: SwipeRightFeedMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SWIPE_RIGHT_FEED_MODE] = mode.name
        }
    }

    suspend fun toggleIntelFeedTopic(topic: String) {
        val normalized = topic.trim().uppercase(Locale.US)
        if (normalized !in LauncherSettings.AVAILABLE_INTEL_TOPICS) return
        context.dataStore.edit { prefs ->
            val current = (prefs[Keys.INTEL_FEED_TOPICS] ?: LauncherSettings.DEFAULT_INTEL_TOPICS).toMutableSet()
            if (!current.add(normalized)) {
                current.remove(normalized)
            }
            prefs[Keys.INTEL_FEED_TOPICS] = current
        }
    }

    suspend fun addIntelFeedKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = parseStringListJson(prefs[Keys.INTEL_FEED_KEYWORDS])
            if (current.none { it.equals(trimmed, ignoreCase = true) }) {
                prefs[Keys.INTEL_FEED_KEYWORDS] = serializeStringListJson(current + trimmed)
            }
        }
    }

    suspend fun removeIntelFeedKeyword(keyword: String) {
        val trimmed = keyword.trim()
        context.dataStore.edit { prefs ->
            val updated = parseStringListJson(prefs[Keys.INTEL_FEED_KEYWORDS])
                .filterNot { it.equals(trimmed, ignoreCase = true) }
            prefs[Keys.INTEL_FEED_KEYWORDS] = serializeStringListJson(updated)
        }
    }

    suspend fun addIntelFeedCustomUrl(url: String) {
        val cleaned = sanitizeCustomFeedUrl(url) ?: return
        context.dataStore.edit { prefs ->
            val current = parseStringListJson(prefs[Keys.INTEL_FEED_CUSTOM_URLS])
            if (current.none { it == cleaned }) {
                prefs[Keys.INTEL_FEED_CUSTOM_URLS] = serializeStringListJson(current + cleaned)
            }
        }
    }

    suspend fun removeIntelFeedCustomUrl(url: String) {
        val trimmed = url.trim()
        context.dataStore.edit { prefs ->
            val updated = parseStringListJson(prefs[Keys.INTEL_FEED_CUSTOM_URLS])
                .filterNot { it == trimmed }
            prefs[Keys.INTEL_FEED_CUSTOM_URLS] = serializeStringListJson(updated)
        }
    }

    suspend fun setIntelFeedGroupByCategory(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INTEL_FEED_GROUP_BY_CATEGORY] = enabled
        }
    }

    suspend fun saveUpdateCheckResult(
        checkedAtMs: Long,
        availableVersion: String,
        apkUrl: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_UPDATE_CHECK_MS] = checkedAtMs
            prefs[Keys.LATEST_AVAILABLE_VERSION] = availableVersion
            prefs[Keys.LATEST_APK_URL] = apkUrl
        }
    }

    suspend fun setLockScreenEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_SCREEN_ENABLED] = enabled }
    }

    suspend fun setLockBackdropStyle(style: KaijuBackdropStyle) {
        context.dataStore.edit { it[Keys.LOCK_BACKDROP_STYLE] = style.name }
    }

    suspend fun setLockPluginGuardian(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_PLUGIN_GUARDIAN] = enabled }
    }

    suspend fun setLockPluginWeather(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_PLUGIN_WEATHER] = enabled }
    }

    suspend fun setLockPluginCalendar(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_PLUGIN_CALENDAR] = enabled }
    }

    suspend fun setLockPluginStatus(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCK_PLUGIN_STATUS] = enabled }
    }

    suspend fun setPluginChecklistEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLUGIN_CHECKLIST_ENABLED] = enabled }
    }

    suspend fun setPluginCountdownEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLUGIN_COUNTDOWN_ENABLED] = enabled }
    }

    suspend fun setPluginTimerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLUGIN_TIMER_ENABLED] = enabled }
    }

    suspend fun setPluginArcadeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLUGIN_ARCADE_ENABLED] = enabled }
    }

    suspend fun setPluginHerdrTerminalEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLUGIN_HERDR_TERMINAL_ENABLED] = enabled }
    }

    suspend fun setPluginAsciiShrineEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PLUGIN_ASCII_SHRINE_ENABLED] = enabled }
    }

    suspend fun setHerdrHost(host: String) {
        context.dataStore.edit { it[Keys.HERDR_HOST] = host.trim() }
    }

    suspend fun setHerdrPort(port: Int) {
        if (port !in 1..65535) return
        context.dataStore.edit { it[Keys.HERDR_PORT] = port }
    }

    suspend fun setHerdrUsername(username: String) {
        val clean = username.trim().ifEmpty { "root" }
        context.dataStore.edit { it[Keys.HERDR_USERNAME] = clean }
    }

    suspend fun setHerdrAuthMode(mode: HerdrAuthMode) {
        context.dataStore.edit { it[Keys.HERDR_AUTH_MODE] = mode.name }
    }

    suspend fun setHerdrStartupCommand(command: String) {
        context.dataStore.edit { it[Keys.HERDR_STARTUP_COMMAND] = command.trim() }
    }

    suspend fun addChecklistItem(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = parseChecklistItemsJson(prefs[Keys.CHECKLIST_ITEMS_JSON]).toMutableList()
            current.add(
                ChecklistItem(
                    id = UUID.randomUUID().toString(),
                    text = trimmed,
                    done = false
                )
            )
            prefs[Keys.CHECKLIST_ITEMS_JSON] = serializeChecklistItemsJson(current)
        }
    }

    suspend fun toggleChecklistItem(id: String) {
        context.dataStore.edit { prefs ->
            val updated = parseChecklistItemsJson(prefs[Keys.CHECKLIST_ITEMS_JSON]).map { item ->
                if (item.id == id) item.copy(done = !item.done) else item
            }
            prefs[Keys.CHECKLIST_ITEMS_JSON] = serializeChecklistItemsJson(updated)
        }
    }

    suspend fun deleteChecklistItem(id: String) {
        context.dataStore.edit { prefs ->
            val updated = parseChecklistItemsJson(prefs[Keys.CHECKLIST_ITEMS_JSON])
                .filterNot { it.id == id }
            prefs[Keys.CHECKLIST_ITEMS_JSON] = serializeChecklistItemsJson(updated)
        }
    }

    suspend fun setChecklistItems(items: List<ChecklistItem>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHECKLIST_ITEMS_JSON] = serializeChecklistItemsJson(items)
        }
    }

    suspend fun setCountdownLabel(label: String) {
        val clean = label.trim().ifEmpty { LauncherSettings.DEFAULT_COUNTDOWN_LABEL }
        context.dataStore.edit { prefs ->
            prefs[Keys.COUNTDOWN_LABEL] = clean
        }
    }

    suspend fun shiftCountdownTargetDays(deltaDays: Long) {
        context.dataStore.edit { prefs ->
            val base = prefs[Keys.COUNTDOWN_TARGET_EPOCH_DAY]
                ?: LauncherSettings.defaultCountdownTargetEpochDay()
            prefs[Keys.COUNTDOWN_TARGET_EPOCH_DAY] = base + deltaDays
        }
    }

    suspend fun setCountdownTargetEpochDay(epochDay: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COUNTDOWN_TARGET_EPOCH_DAY] = epochDay
        }
    }

    suspend fun updateArcadeHighScore(score: Int) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ARCADE_HIGH_SCORE] ?: 0
            if (score > current) {
                prefs[Keys.ARCADE_HIGH_SCORE] = score
            }
        }
    }

    private fun normalizeCode(code: String, targetLength: Int): String {
        val digits = code.filter { it.isDigit() }.ifEmpty { LauncherSettings.DEFAULT_PAUSE_CODE }
        return when {
            digits.length == targetLength -> digits
            digits.length > targetLength -> digits.take(targetLength)
            else -> buildString {
                while (length < targetLength) {
                    append(digits)
                }
            }.take(targetLength)
        }
    }

    private fun parseFoldersJson(raw: String?): List<AppFolder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    if (id.isEmpty() || name.isEmpty()) continue
                    val pkgsJson = obj.optJSONArray("packageNames")
                    val pkgs = buildList {
                        if (pkgsJson != null) {
                            val seen = HashSet<String>()
                            for (j in 0 until pkgsJson.length()) {
                                val pkg = pkgsJson.optString(j).trim()
                                if (pkg.isNotEmpty() && seen.add(pkg)) {
                                    add(pkg)
                                }
                            }
                        }
                    }
                    add(AppFolder(id = id, name = name, packageNames = pkgs))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeFoldersJson(folders: List<AppFolder>): String {
        val array = JSONArray()
        folders.forEach { folder ->
            val obj = JSONObject().apply {
                put("id", folder.id)
                put("name", folder.name)
                put("packageNames", JSONArray(folder.packageNames))
            }
            array.put(obj)
        }
        return array.toString()
    }
}

fun sortChecklistItems(items: List<ChecklistItem>): List<ChecklistItem> =
    items.filter { !it.done } + items.filter { it.done }

fun parseChecklistItemsJson(raw: String?): List<ChecklistItem> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val text = obj.optString("text").trim()
                if (id.isEmpty() || text.isEmpty()) continue
                add(ChecklistItem(id = id, text = text, done = obj.optBoolean("done", false)))
            }
        }
    }.getOrDefault(emptyList())
}

fun serializeChecklistItemsJson(items: List<ChecklistItem>): String {
    val array = JSONArray()
    items.forEach { item ->
        val obj = JSONObject().apply {
            put("id", item.id)
            put("text", item.text)
            put("done", item.done)
        }
        array.put(obj)
    }
    return array.toString()
}

fun parseStringListJson(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    val trimmed = raw.trim()
    if (!trimmed.startsWith("[")) {
        return trimmed.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    return runCatching {
        val array = JSONArray(trimmed)
        buildList {
            val seen = HashSet<String>()
            for (i in 0 until array.length()) {
                val entry = array.optString(i).trim()
                if (entry.isNotEmpty() && seen.add(entry)) {
                    add(entry)
                }
            }
        }
    }.getOrDefault(emptyList())
}

fun serializeStringListJson(items: List<String>): String {
    val array = JSONArray()
    items.forEach { item ->
        val trimmed = item.trim()
        if (trimmed.isNotEmpty()) {
            array.put(trimmed)
        }
    }
    return array.toString()
}
