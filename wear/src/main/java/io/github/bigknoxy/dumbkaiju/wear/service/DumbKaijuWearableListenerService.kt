package io.github.bigknoxy.dumbkaiju.wear.service

import android.content.ComponentName
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMap
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.WearableListenerService
import io.github.bigknoxy.dumbkaiju.wear.complication.DumbKaijuComplicationService
import io.github.bigknoxy.dumbkaiju.wear.data.KaijuTheme
import io.github.bigknoxy.dumbkaiju.wear.data.WearDataLayerContract
import io.github.bigknoxy.dumbkaiju.wear.data.WearStateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Listens for DumbKaiju state updates on `/dumbkaiju/state`, caches them in [WearStateRepository],
 * and notifies active watch face complications to refresh.
 */
class DumbKaijuWearableListenerService : WearableListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        // Extract DataMap values synchronously before Play Services releases the DataEventBuffer.
        val updates = buildList {
            for (event in dataEvents) {
                if (event.type == DataEvent.TYPE_CHANGED &&
                    event.dataItem.uri.path == WearDataLayerContract.PATH_STATE
                ) {
                    val dataMap = DataMapItem.fromDataItem(event.dataItem).dataMap
                    add(extractSnapshot(dataMap))
                }
            }
        }

        if (updates.isEmpty()) return

        val latest = updates.last()
        val repository = WearStateRepository(applicationContext)

        serviceScope.launch {
            val current = repository.getCurrentState()
            repository.updateState(
                pagerModeActive = latest.pagerModeActive ?: current.pagerModeActive,
                activeTheme = latest.activeTheme ?: current.activeTheme,
                dailyScreenTimeMinutes = latest.dailyScreenTimeMinutes ?: current.dailyScreenTimeMinutes
            )

            ComplicationDataSourceUpdateRequester.create(
                applicationContext,
                ComponentName(applicationContext, DumbKaijuComplicationService::class.java)
            ).requestUpdateAll()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun extractSnapshot(dataMap: DataMap): StateSnapshot {
        val pagerMode = when {
            dataMap.containsKey(WearDataLayerContract.KEY_PAGER_MODE_ACTIVE) ->
                dataMap.getBoolean(WearDataLayerContract.KEY_PAGER_MODE_ACTIVE)
            dataMap.containsKey(WearDataLayerContract.KEY_PAGER_MODE_CAMEL) ->
                dataMap.getBoolean(WearDataLayerContract.KEY_PAGER_MODE_CAMEL)
            else -> null
        }

        val theme = when {
            dataMap.containsKey(WearDataLayerContract.KEY_ACTIVE_THEME) ->
                KaijuTheme.fromKey(dataMap.getString(WearDataLayerContract.KEY_ACTIVE_THEME)).key
            dataMap.containsKey(WearDataLayerContract.KEY_ACTIVE_THEME_CAMEL) ->
                KaijuTheme.fromKey(dataMap.getString(WearDataLayerContract.KEY_ACTIVE_THEME_CAMEL)).key
            else -> null
        }

        val screenTime = when {
            dataMap.containsKey(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_MINUTES) ->
                dataMap.getInt(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_MINUTES)
            dataMap.containsKey(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_CAMEL) ->
                dataMap.getInt(WearDataLayerContract.KEY_DAILY_SCREEN_TIME_CAMEL)
            else -> null
        }

        return StateSnapshot(
            pagerModeActive = pagerMode,
            activeTheme = theme,
            dailyScreenTimeMinutes = screenTime
        )
    }

    private data class StateSnapshot(
        val pagerModeActive: Boolean?,
        val activeTheme: String?,
        val dailyScreenTimeMinutes: Int?
    )
}
