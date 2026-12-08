package com.jarvis.assistant.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class BatteryInfo(val percent: Int?, val charging: Boolean)

private fun Intent.toBatteryInfo(): BatteryInfo {
    val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val status = getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val pct = if (level >= 0 && scale > 0) level * 100 / scale else null
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    return BatteryInfo(pct, charging)
}

/** Live battery data straight from the system; null percent means unavailable. */
fun Context.batteryFlow(): Flow<BatteryInfo> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) { i?.let { trySend(it.toBatteryInfo()) } }
    }
    val sticky = ContextCompat.registerReceiver(
        this@batteryFlow, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
    )
    sticky?.let { trySend(it.toBatteryInfo()) }
    awaitClose { unregisterReceiver(receiver) }
}

fun Context.batterySnapshot(): BatteryInfo =
    registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.toBatteryInfo() ?: BatteryInfo(null, false)

fun Context.networkLabel(): String {
    val cm = getSystemService(android.net.ConnectivityManager::class.java) ?: return "unknown"
    val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return "offline"
    return when {
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile data"
        caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) -> "ethernet"
        else -> "connected"
    }
}

/** Real device facts handed to the AI so it can answer battery/network/device questions truthfully. */
fun Context.deviceContext(): String {
    val b = batterySnapshot()
    val bat = (b.percent?.let { "$it%" } ?: "unknown") + if (b.charging) ", charging" else ", not charging"
    return "Battery: $bat. Network: ${networkLabel()}. Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}, Android ${android.os.Build.VERSION.RELEASE}."
}
