package com.landenlabs.all_devpages.data

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.net.wifi.WifiInfo
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flow

fun ticker(periodMs: Long): Flow<Long> = flow {
    while (true) { emit(SystemClock.elapsedRealtime()); delay(periodMs) }
}

// ---- Battery ---------------------------------------------------------------------------------

data class BatterySnapshot(
    val level: Float, val tempC: Float, val voltageMv: Int, val status: Int, val plugged: Int,
    val health: Int, val technology: String?, val currentUa: Long, val chargeCounterUah: Long,
    val cycleCount: Int?,
)

fun batteryFlow(context: Context): Flow<BatterySnapshot> = callbackFlow {
    val bm = context.getSystemService(BatteryManager::class.java)
    fun snap(i: Intent): BatterySnapshot {
        val lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return BatterySnapshot(
            level = if (lvl >= 0) lvl / scale.toFloat() else Float.NaN,
            tempC = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f,
            voltageMv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
            status = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0),
            plugged = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0),
            technology = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
            currentUa = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
            chargeCounterUah = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER),
            cycleCount = if (Build.VERSION.SDK_INT >= 34) i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1).takeIf { it >= 0 } else null,
        )
    }
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { trySend(snap(i)) }
    }
    context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { trySend(snap(it)) }
    // The broadcast is infrequent; poll current draw every 2 s as well.
    val poll = launchPoll(2000) {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { trySend(snap(it)) }
    }
    awaitClose { context.unregisterReceiver(receiver); poll.cancel() }
}.conflate()

private fun CoroutineScope.launchPoll(periodMs: Long, block: () -> Unit) =
    launch { while (true) { delay(periodMs); block() } }

// ---- Memory ----------------------------------------------------------------------------------

data class MemSnapshot(val total: Long, val avail: Long, val threshold: Long, val low: Boolean, val appHeap: Long, val appMax: Long) {
    val used get() = total - avail
}

fun memorySnapshot(context: Context): MemSnapshot {
    val am = context.getSystemService(ActivityManager::class.java)
    val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
    val rt = Runtime.getRuntime()
    return MemSnapshot(mi.totalMem, mi.availMem, mi.threshold, mi.lowMemory, rt.totalMemory() - rt.freeMemory(), rt.maxMemory())
}

fun memoryFlow(context: Context, periodMs: Long = 1000): Flow<MemSnapshot> = flow {
    while (true) { emit(memorySnapshot(context)); delay(periodMs) }
}

// ---- Network ---------------------------------------------------------------------------------

data class NetSnapshot(
    val connected: Boolean, val transport: String, val downKbps: Int, val upKbps: Int,
    val validated: Boolean, val metered: Boolean, val rssi: Int?, val linkMbps: Int?, val freqMhz: Int?,
)

fun transportName(caps: NetworkCapabilities): String = when {
    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
    caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "Bluetooth"
    else -> "Other"
}

fun netSnapshot(caps: NetworkCapabilities?): NetSnapshot {
    if (caps == null) return NetSnapshot(false, "Offline", 0, 0, false, false, null, null, null)
    val wifi = if (Build.VERSION.SDK_INT >= 29) caps.transportInfo as? WifiInfo else null
    return NetSnapshot(
        connected = true, transport = transportName(caps),
        downKbps = caps.linkDownstreamBandwidthKbps, upKbps = caps.linkUpstreamBandwidthKbps,
        validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
        metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        rssi = wifi?.rssi?.takeIf { it > -127 } ?: if (Build.VERSION.SDK_INT >= 29) caps.signalStrength.takeIf { it != Int.MIN_VALUE } else null,
        linkMbps = wifi?.linkSpeed?.takeIf { it > 0 }, freqMhz = wifi?.frequency?.takeIf { it > 0 },
    )
}

fun networkFlow(context: Context): Flow<NetSnapshot> = callbackFlow {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    trySend(netSnapshot(cm.getNetworkCapabilities(cm.activeNetwork)))
    val cb = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(netSnapshot(caps)) }
        override fun onLost(network: Network) { trySend(netSnapshot(null)) }
    }
    cm.registerDefaultNetworkCallback(cb)
    awaitClose { cm.unregisterNetworkCallback(cb) }
}.conflate()

// ---- Traffic ---------------------------------------------------------------------------------

data class TrafficSnapshot(val rxBytes: Long, val txBytes: Long, val rxRate: Double, val txRate: Double, val appRx: Long, val appTx: Long, val mobileRx: Long, val mobileTx: Long)

fun trafficFlow(periodMs: Long = 1000): Flow<TrafficSnapshot> = flow {
    val uid = android.os.Process.myUid()
    var lastRx = TrafficStats.getTotalRxBytes(); var lastTx = TrafficStats.getTotalTxBytes()
    var lastT = SystemClock.elapsedRealtime()
    while (true) {
        delay(periodMs)
        val rx = TrafficStats.getTotalRxBytes(); val tx = TrafficStats.getTotalTxBytes()
        val t = SystemClock.elapsedRealtime(); val dt = ((t - lastT).coerceAtLeast(1)) / 1000.0
        emit(TrafficSnapshot(rx, tx, (rx - lastRx) / dt, (tx - lastTx) / dt,
            TrafficStats.getUidRxBytes(uid), TrafficStats.getUidTxBytes(uid),
            TrafficStats.getMobileRxBytes(), TrafficStats.getMobileTxBytes()))
        lastRx = rx; lastTx = tx; lastT = t
    }
}

// ---- Sensors ---------------------------------------------------------------------------------

class SensorSample(val values: FloatArray, val timestampNs: Long, val accuracy: Int)

fun sensorFlow(sm: SensorManager, sensor: Sensor, delayUs: Int = SensorManager.SENSOR_DELAY_UI): Flow<SensorSample> = callbackFlow {
    var acc = 0
    val l = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) { trySend(SensorSample(e.values.copyOf(), e.timestamp, acc)) }
        override fun onAccuracyChanged(s: Sensor, a: Int) { acc = a }
    }
    sm.registerListener(l, sensor, delayUs)
    awaitClose { sm.unregisterListener(l) }
}.conflate()
