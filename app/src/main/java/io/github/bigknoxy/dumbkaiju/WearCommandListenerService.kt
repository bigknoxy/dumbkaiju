package io.github.bigknoxy.dumbkaiju

import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import io.github.bigknoxy.dumbkaiju.data.LauncherPreferences
import io.github.bigknoxy.dumbkaiju.data.PagerModeController
import io.github.bigknoxy.dumbkaiju.data.UsageStatsHelper
import io.github.bigknoxy.dumbkaiju.data.WearSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class WearCommandListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        if (messageEvent.path != WearSyncManager.TOGGLE_PAGER_PATH) return

        serviceScope.launch {
            val prefs = LauncherPreferences(applicationContext)
            val pagerController = PagerModeController(applicationContext)
            val usageHelper = UsageStatsHelper(applicationContext)
            val wearSync = WearSyncManager(applicationContext)

            val newPagerState = prefs.togglePagerMode()
            pagerController.applyPagerMode(newPagerState)

            val settings = prefs.settingsFlow.first()
            val usage = usageHelper.getTodayUsageReport()

            wearSync.syncState(
                pagerModeActive = settings.pagerModeActive,
                activeTheme = settings.themeMode,
                dailyScreenTimeMinutes = usage.totalScreenTimeMinutes
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
