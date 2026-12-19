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
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "dumbkaiju_prefs")

enum class EssentialAppsViewMode {
    LIST,
    ICONS
}

data class AppFolder(
    val id: String,
    val name: String,
    val packageNames: List<String> = emptyList()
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
    val defaultMusicPackage: String = "",
    val showWeatherCard: Boolean = true,
    val showCalendarCard: Boolean = true,
    val essentialAppsViewMode: EssentialAppsViewMode = EssentialAppsViewMode.LIST,
    val gestureSwipeDownNotifications: Boolean = true,
    val gestureSwipeUpApps: Boolean = true,
    val gestureSwipeLeftFeed: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val latestAvailableVersion: String = "",
    val latestApkUrl: String = ""
) {
    companion object {
        const val DEFAULT_PAUSE_CODE = "1954"
        const val MAX_ESSENTIAL_SLOTS = 12
        val VALID_CODE_LENGTHS = listOf(4, 6, 8)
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
        val DEFAULT_MUSIC_PACKAGE = stringPreferencesKey("default_music_package")
        val SHOW_WEATHER_CARD = booleanPreferencesKey("show_weather_card")
        val SHOW_CALENDAR_CARD = booleanPreferencesKey("show_calendar_card")
        val ESSENTIAL_APPS_VIEW_MODE = stringPreferencesKey("essential_apps_view_mode")
        val GESTURE_SWIPE_DOWN_NOTIFICATIONS = booleanPreferencesKey("gesture_swipe_down_notifications")
        val GESTURE_SWIPE_UP_APPS = booleanPreferencesKey("gesture_swipe_up_apps")
        val GESTURE_SWIPE_LEFT_FEED = booleanPreferencesKey("gesture_swipe_left_feed")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val LATEST_AVAILABLE_VERSION = stringPreferencesKey("latest_available_version")
        val LATEST_APK_URL = stringPreferencesKey("latest_apk_url")
    }

    val settingsFlow: Flow<LauncherSettings> = context.dataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val themeMode = KaijuThemeMode.entries.firstOrNull { it.name == rawTheme }
            ?: KaijuThemeMode.SHOWA_CRT
        val rawEmblem = prefs[Keys.KAIJU_EMBLEM]
        val kaijuEmblem = KaijuEmblem.entries.firstOrNull { it.name == rawEmblem }
            ?: KaijuEmblem.ALPHA_TITAN
        val rawLength = prefs[Keys.PAUSE_CODE_LENGTH] ?: 4
        val codeLength = if (rawLength in LauncherSettings.VALID_CODE_LENGTHS) rawLength else 4
        val rawCode = prefs[Keys.PAUSE_CODE] ?: LauncherSettings.DEFAULT_PAUSE_CODE
        val rawViewMode = prefs[Keys.ESSENTIAL_APPS_VIEW_MODE]
        val essentialAppsViewMode = EssentialAppsViewMode.entries.firstOrNull { it.name == rawViewMode }
            ?: EssentialAppsViewMode.LIST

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
            defaultMusicPackage = prefs[Keys.DEFAULT_MUSIC_PACKAGE] ?: "",
            showWeatherCard = prefs[Keys.SHOW_WEATHER_CARD] ?: true,
            showCalendarCard = prefs[Keys.SHOW_CALENDAR_CARD] ?: true,
            essentialAppsViewMode = essentialAppsViewMode,
            gestureSwipeDownNotifications = prefs[Keys.GESTURE_SWIPE_DOWN_NOTIFICATIONS] ?: true,
            gestureSwipeUpApps = prefs[Keys.GESTURE_SWIPE_UP_APPS] ?: true,
            gestureSwipeLeftFeed = prefs[Keys.GESTURE_SWIPE_LEFT_FEED] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            latestAvailableVersion = prefs[Keys.LATEST_AVAILABLE_VERSION] ?: "",
            latestApkUrl = prefs[Keys.LATEST_APK_URL] ?: ""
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
