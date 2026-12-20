package io.github.bigknoxy.dumbkaiju.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DeviceStatus(
    val batteryPercent: Int = 100,
    val networkLabel: String = "OFFLINE"
)

fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    return if (pct in 0..100) pct else 100
}

fun readNetworkLabel(context: Context): String = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return@runCatching "OFFLINE"
    val activeNetwork = cm.activeNetwork ?: return@runCatching "OFFLINE"
    val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching "OFFLINE"
    when {
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WIFI"
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "CELL"
        else -> "OFFLINE"
    }
}.getOrDefault("OFFLINE")

/**
 * Shared, thread-safe battery + connectivity monitor.
 *
 * Both sources are exposed through [callbackFlow] and merged into a single
 * [StateFlow]. Updates are delivered via coroutine channels, so no Compose
 * state is ever mutated from Binder / ConnectivityManager threads.
 */
class DeviceStatusMonitor private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val batteryPercentFlow: Flow<Int> = callbackFlow {
        trySend(readBatteryPercent(appContext))

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                if (level >= 0 && scale > 0) {
                    trySend((level * 100) / scale)
                } else {
                    trySend(readBatteryPercent(appContext))
                }
            }
        }

        val stickyIntent = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                receiver,
                IntentFilter(Intent.ACTION_BATTERY_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.getOrNull()

        if (stickyIntent != null) {
            val level = stickyIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = stickyIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) {
                trySend((level * 100) / scale)
            }
        }

        awaitClose {
            runCatching { appContext.unregisterReceiver(receiver) }
        }
    }

    private val networkLabelFlow: Flow<String> = callbackFlow {
        trySend(readNetworkLabel(appContext))

        val connectivityManager =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(readNetworkLabel(appContext))
            }

            override fun onLost(network: Network) {
                trySend(readNetworkLabel(appContext))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(readNetworkLabel(appContext))
            }
        }

        val registered = runCatching {
            connectivityManager?.registerDefaultNetworkCallback(callback)
        }.isSuccess

        awaitClose {
            if (registered) {
                runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
            }
        }
    }

    val status: StateFlow<DeviceStatus> = combine(
        batteryPercentFlow,
        networkLabelFlow
    ) { batteryPercent, networkLabel ->
        DeviceStatus(
            batteryPercent = batteryPercent.coerceIn(0, 100),
            networkLabel = networkLabel
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DeviceStatus(
            batteryPercent = readBatteryPercent(appContext),
            networkLabel = readNetworkLabel(appContext)
        )
    )

    companion object {
        @Volatile
        private var instance: DeviceStatusMonitor? = null

        fun getInstance(context: Context): DeviceStatusMonitor {
            return instance ?: synchronized(this) {
                instance ?: DeviceStatusMonitor(context.applicationContext).also { instance = it }
            }
        }
    }
}
