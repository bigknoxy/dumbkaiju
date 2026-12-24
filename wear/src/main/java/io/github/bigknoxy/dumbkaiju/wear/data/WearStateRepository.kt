package io.github.bigknoxy.dumbkaiju.wear.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.android.gms.wearable.DataMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.wearDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dumbkaiju_wear_state"
)

/**
 * Shared Wear OS Data Layer paths and DataMap keys exchanged with the mobile `:app`.
 */
object WearDataLayerContract {
    const val PATH_STATE = "/dumbkaiju/state"
    const val PATH_TOGGLE_PAGER = "/dumbkaiju/toggle_pager"

    const val KEY_PAGER_MODE_ACTIVE = "pager_mode_active"
    const val KEY_ACTIVE_THEME = "active_theme"
    const val KEY_DAILY_SCREEN_TIME_MINUTES = "daily_screen_time_minutes"

    // Fallback camelCase keys in case the phone sender serializes Kotlin property names directly.
    const val KEY_PAGER_MODE_CAMEL = "pagerModeActive"
    const val KEY_ACTIVE_THEME_CAMEL = "activeTheme"
    const val KEY_DAILY_SCREEN_TIME_CAMEL = "dailyScreenTimeMinutes"
}

/**
 * Supported retro Kaiju themes synced from the phone app.
 */
enum class KaijuTheme(
    val key: String,
    val displayName: String,
    val shortLabel: String
) {
    SHOWA_CRT(
        key = "SHOWA_CRT",
        displayName = "Showa CRT",
        shortLabel = "CRT"
    ),
    HEISEI_SHIN(
        key = "HEISEI_SHIN",
        displayName = "Heisei Shin",
        shortLabel = "SHIN"
    ),
    PIXEL_8BIT(
        key = "PIXEL_8BIT",
        displayName = "8-bit Pixel",
        shortLabel = "8BIT"
    ),
    AMBER_RADAR(
        key = "AMBER_RADAR",
        displayName = "Amber Radar",
        shortLabel = "AMBER"
    ),
    PACIFIC_BACKLIGHT(
        key = "PACIFIC_BACKLIGHT",
        displayName = "Pacific Backlight",
        shortLabel = "PACIF"
    ),
    GLACIER_ICE(
        key = "GLACIER_ICE",
        displayName = "Glacier Ice",
        shortLabel = "GLAC"
    ),
    EINK_PAPER(
        key = "EINK_PAPER",
        displayName = "E-Ink Paper",
        shortLabel = "EINK"
    ),
    BSOD_CRASH(
        key = "BSOD_CRASH",
        displayName = "BSOD Crash",
        shortLabel = "BSOD"
    ),
    PRISM_SHRIEK(
        key = "PRISM_SHRIEK",
        displayName = "Prism Shriek",
        shortLabel = "PRSM"
    );

    companion object {
        fun fromKey(value: String?): KaijuTheme {
            return entries.firstOrNull { it.key.equals(value, ignoreCase = true) } ?: SHOWA_CRT
        }
    }
}

/**
 * Cached watch state synchronized from the phone companion app.
 */
data class WearSyncedState(
    val pagerModeActive: Boolean = false,
    val activeTheme: String = KaijuTheme.SHOWA_CRT.key,
    val dailyScreenTimeMinutes: Int = 0
)

/**
 * Formats daily screen time into a compact retro watch string (e.g. `42m` or `1h12m`).
 */
fun formatScreenTime(minutes: Int): String {
    val safeMinutes = minutes.coerceAtLeast(0)
    val hours = safeMinutes / 60
    val remainingMinutes = safeMinutes % 60
    return if (hours > 0) "${hours}h${remainingMinutes}m" else "${remainingMinutes}m"
}

/**
 * Persists and exposes the synced DumbKaiju watch state via Jetpack DataStore.
 */
class WearStateRepository(context: Context) {

    private val appContext = context.applicationContext

    val stateFlow: Flow<WearSyncedState> = appContext.wearDataStore.data.map { prefs ->
        WearSyncedState(
            pagerModeActive = prefs[PAGER_MODE_ACTIVE] ?: false,
            activeTheme = KaijuTheme.fromKey(prefs[ACTIVE_THEME]).key,
            dailyScreenTimeMinutes = (prefs[DAILY_SCREEN_TIME_MINUTES] ?: 0).coerceAtLeast(0)
        )
    }

    suspend fun getCurrentState(): WearSyncedState = stateFlow.first()

    suspend fun updateState(
        pagerModeActive: Boolean,
        activeTheme: String,
        dailyScreenTimeMinutes: Int
    ) {
        val normalizedTheme = KaijuTheme.fromKey(activeTheme).key
        val safeMinutes = dailyScreenTimeMinutes.coerceAtLeast(0)
        appContext.wearDataStore.edit { prefs ->
            prefs[PAGER_MODE_ACTIVE] = pagerModeActive
            prefs[ACTIVE_THEME] = normalizedTheme
            prefs[DAILY_SCREEN_TIME_MINUTES] = safeMinutes
        }
    }

    suspend fun setPagerModeActive(active: Boolean) {
        appContext.wearDataStore.edit { prefs ->
            prefs[PAGER_MODE_ACTIVE] = active
        }
    }

    /**
     * Extracts synced state fields from a Wearable [DataMap] synchronously into a [WearSyncedState]
     * using [fallback] for any omitted keys.
     */
    fun parseDataMap(dataMap: DataMap, fallback: WearSyncedState): WearSyncedState {
        val pagerMode = when {
            dataMap.containsKey(WearDataLayerContract.KEY_PAGER_MODE_ACTIVE) ->
                dataMap.getBoolean(WearDataLayerContract.KEY_PAGER_MODE_ACTIVE)
            dataMap.containsKey(WearDataLayerContract.KEY_PAGER_MODE_CAMEL) ->
                dataMap.getBoolean(WearDataLayerContract.KEY_PAGER_MODE_CAMEL)
            else -> fallback.pagerModeActive
        }

        val rawTheme = when {
            dataMap.containsKey(WearDataLayerContract.KEY_ACTIVE_THEME) ->
                dataMap.getString(WearDataLayerContract.KEY_ACTIVE_THEME)
            dataMap.containsKey(WearDataLayerContract.KEY_ACTIVE_THEME_CAMEL) ->
                dataMap.getString(WearDataLayerContract.KEY_ACTIVE_THEME_CAMEL)
            else -> fallback.activeTheme
        }

        val screenTimeMinutes = when {
            dataMap.containsKey(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_MINUTES) ->
                dataMap.getInt(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_MINUTES)
            dataMap.containsKey(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_CAMEL) ->
                dataMap.getInt(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_CAMEL)
            else -> fallback.dailyScreenTimeMinutes
        }

        return WearSyncedState(
            pagerModeActive = pagerMode,
            activeTheme = KaijuTheme.fromKey(rawTheme).key,
            dailyScreenTimeMinutes = screenTimeMinutes.coerceAtLeast(0)
        )
    }

    private companion object {
        val PAGER_MODE_ACTIVE = booleanPreferencesKey("pager_mode_active")
        val ACTIVE_THEME = stringPreferencesKey("active_theme")
        val DAILY_SCREEN_TIME_MINUTES = intPreferencesKey("daily_screen_time_minutes")
    }
}
