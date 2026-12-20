package io.github.bigknoxy.dumbkaiju.data

import android.content.Context
import android.util.Log
import com.google.android.gms.wearable.PutDataMapRequest
import com.google.android.gms.wearable.Wearable
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class WearSyncManager(private val context: Context) {

    private val syncLock = Any()
    private var lastSyncedSignature: String? = null

    suspend fun syncState(
        pagerModeActive: Boolean,
        activeTheme: KaijuThemeMode,
        dailyScreenTimeMinutes: Int
    ) {
        val signature = "$pagerModeActive|${activeTheme.name}|$dailyScreenTimeMinutes"
        synchronized(syncLock) {
            if (lastSyncedSignature == signature) return
        }
        try {
            val request = PutDataMapRequest.create(STATE_PATH).apply {
                dataMap.putBoolean(KEY_PAGER_MODE_ACTIVE, pagerModeActive)
                dataMap.putString(KEY_ACTIVE_THEME, activeTheme.name)
                dataMap.putInt(KEY_DAILY_SCREEN_TIME_MINUTES, dailyScreenTimeMinutes)
                dataMap.putLong(KEY_TIMESTAMP, System.currentTimeMillis())
            }.asPutDataRequest().setUrgent()

            Wearable.getDataClient(context).putDataItem(request).await()
            synchronized(syncLock) {
                lastSyncedSignature = signature
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Wear OS sync skipped/unavailable: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "WearSyncManager"
        const val STATE_PATH = "/dumbkaiju/state"
        const val TOGGLE_PAGER_PATH = "/dumbkaiju/toggle_pager"

        const val KEY_PAGER_MODE_ACTIVE = "pagerModeActive"
        const val KEY_ACTIVE_THEME = "activeTheme"
        const val KEY_DAILY_SCREEN_TIME_MINUTES = "dailyScreenTimeMinutes"
        const val KEY_TIMESTAMP = "timestamp"
    }
}
