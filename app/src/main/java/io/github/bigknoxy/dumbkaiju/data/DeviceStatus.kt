package io.github.bigknoxy.dumbkaiju.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager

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
