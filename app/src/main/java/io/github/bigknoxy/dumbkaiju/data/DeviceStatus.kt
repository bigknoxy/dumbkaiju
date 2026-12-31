package io.github.bigknoxy.dumbkaiju.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.telephony.TelephonyManager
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

enum class NetworkType { WIFI, CELLULAR, NONE }

data class DeviceStatus(
    val batteryPercent: Int = 100,
    val networkLabel: String = "OFFLINE",
    val networkType: NetworkType = NetworkType.NONE,
    val signalLevel: Int = 0
)

private data class NetworkSnapshot(
    val networkType: NetworkType,
    val signalLevel: Int
) {
    val label: String
        get() = when (networkType) {
            NetworkType.WIFI -> "WIFI"
            NetworkType.CELLULAR -> "CELL"
            NetworkType.NONE -> "OFFLINE"
        }
}

fun readBatteryPercent(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    return if (pct in 0..100) pct else 100
}

private fun readWifiManagerRssi(context: Context): Int {
    return runCatching {
        val wifiManager =
            context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return@runCatching SignalStrengthMapper.SIGNAL_STRENGTH_UNSPECIFIED
        @Suppress("DEPRECATION")
        val info = wifiManager.connectionInfo
        info?.rssi ?: SignalStrengthMapper.SIGNAL_STRENGTH_UNSPECIFIED
    }.getOrDefault(SignalStrengthMapper.SIGNAL_STRENGTH_UNSPECIFIED)
}

private fun readWifiSignalLevel(
    context: Context,
    capabilities: NetworkCapabilities
): Int {
    val capabilityRssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        capabilities.signalStrength
    } else {
        SignalStrengthMapper.SIGNAL_STRENGTH_UNSPECIFIED
    }
    val rssi = if (
        capabilityRssi == SignalStrengthMapper.SIGNAL_STRENGTH_UNSPECIFIED ||
        capabilityRssi == NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED ||
        capabilityRssi <= -127
    ) {
        readWifiManagerRssi(context)
    } else {
        capabilityRssi
    }
    return SignalStrengthMapper.wifiRssiToLevel(rssi)
}

private fun readCellularSignalLevel(context: Context): Int {
    return try {
        val telephonyManager =
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val level = telephonyManager?.signalStrength?.level ?: return 2
        SignalStrengthMapper.normalizeCellLevel(level)
    } catch (_: SecurityException) {
        2
    } catch (_: Exception) {
        2
    }
}

private fun readNetworkSnapshot(
    context: Context,
    providedCapabilities: NetworkCapabilities? = null
): NetworkSnapshot {
    return runCatching {
        val capabilities = providedCapabilities ?: run {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching NetworkSnapshot(NetworkType.NONE, 0)
            val activeNetwork = cm.activeNetwork
                ?: return@runCatching NetworkSnapshot(NetworkType.NONE, 0)
            cm.getNetworkCapabilities(activeNetwork)
                ?: return@runCatching NetworkSnapshot(NetworkType.NONE, 0)
        }
        when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                NetworkSnapshot(
                    networkType = NetworkType.WIFI,
                    signalLevel = readWifiSignalLevel(context, capabilities)
                )
            }

            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                NetworkSnapshot(
                    networkType = NetworkType.CELLULAR,
                    signalLevel = readCellularSignalLevel(context)
                )
            }

            else -> NetworkSnapshot(NetworkType.NONE, 0)
        }
    }.getOrDefault(NetworkSnapshot(NetworkType.NONE, 0))
}

fun readNetworkLabel(context: Context): String = readNetworkSnapshot(context).label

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

    private val networkSnapshotFlow: Flow<NetworkSnapshot> = callbackFlow {
        trySend(readNetworkSnapshot(appContext))

        val connectivityManager =
            appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(readNetworkSnapshot(appContext))
            }

            override fun onLost(network: Network) {
                trySend(readNetworkSnapshot(appContext))
            }

            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) {
                trySend(readNetworkSnapshot(appContext, networkCapabilities))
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
        networkSnapshotFlow
    ) { batteryPercent, snapshot ->
        DeviceStatus(
            batteryPercent = batteryPercent.coerceIn(0, 100),
            networkLabel = snapshot.label,
            networkType = snapshot.networkType,
            signalLevel = snapshot.signalLevel
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = readNetworkSnapshot(appContext).let { snapshot ->
            DeviceStatus(
                batteryPercent = readBatteryPercent(appContext),
                networkLabel = snapshot.label,
                networkType = snapshot.networkType,
                signalLevel = snapshot.signalLevel
            )
        }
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
