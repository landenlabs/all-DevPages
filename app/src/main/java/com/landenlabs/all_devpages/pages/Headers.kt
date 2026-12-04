package com.landenlabs.all_devpages.pages

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.landenlabs.all_devpages.data.SysActions
import com.landenlabs.all_devpages.data.batteryFlow
import com.landenlabs.all_devpages.data.bytes
import com.landenlabs.all_devpages.data.f1
import com.landenlabs.all_devpages.data.pct
import com.landenlabs.all_devpages.data.rate
import com.landenlabs.all_devpages.data.trafficFlow
import com.landenlabs.all_devpages.ui.components.DevCard
import com.landenlabs.all_devpages.ui.components.LineChart
import com.landenlabs.all_devpages.ui.components.MeterBar
import com.landenlabs.all_devpages.ui.components.StatRow
import com.landenlabs.all_devpages.ui.components.rememberHistory
import com.landenlabs.all_devpages.ui.components.runNodeAction
import com.landenlabs.all_devpages.ui.theme.LocalDevColors
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle

@Composable
fun BatteryHeader() {
    val context = LocalContext.current
    val b by remember { batteryFlow(context) }.collectAsStateWithLifecycle(null)
    val hist = rememberHistory(b?.let { it.currentUa / 1000f }, 60, b)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DevCard {
            Column(Modifier.padding(16.dp)) {
                Text(b?.let { pct(it.level) } ?: "—", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(8.dp))
                MeterBar(b?.level ?: 0f, height = 12.dp)
                Spacer(Modifier.height(12.dp))
                Text("Current draw (mA)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LineChart(listOf(hist.toList()), Modifier.fillMaxWidth().height(80.dp), colors = listOf(LocalDevColors.current.series[4]), capacity = 60)
            }
        }
        StatRow(listOf(
            "Temp" to (b?.let { "${f1(it.tempC)}°" } ?: "—"),
            "Voltage" to (b?.let { "${f1(it.voltageMv / 1000f)} V" } ?: "—"),
            "Current" to (b?.let { "${it.currentUa / 1000} mA" } ?: "—"),
        ))
    }
}

/** Flashlight switch on the Camera page (torch needs no permission). */
@Composable
fun TorchHeader() {
    val context = LocalContext.current
    val cm = remember { context.getSystemService(CameraManager::class.java) }
    val torchId = remember { cm.cameraIdList.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } }
    var on by remember { mutableStateOf(false) }
    DisposableEffect(torchId) {
        val cb = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == torchId) on = enabled }
        }
        cm.registerTorchCallback(cb, Handler(Looper.getMainLooper()))
        onDispose { cm.unregisterTorchCallback(cb); if (on && torchId != null) runCatching { cm.setTorchMode(torchId, false) } }
    }
    DevCard {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Flashlight", style = MaterialTheme.typography.titleMedium)
                Text(torchId?.let { "Camera $it torch" } ?: "No camera with flash", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(on, { v -> torchId?.let { runCatching { cm.setTorchMode(it, v) } } }, enabled = torchId != null)
        }
    }
}

@Composable
fun StorageHeader() {
    val context = LocalContext.current
    val s = remember { runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull() }
    val total = s?.totalBytes ?: 0; val free = s?.availableBytes ?: 0
    // Tap opens the device's cleaner (Files by Google, Device care, ...), else Storage settings.
    val open = remember { (SysActions.freeUpSpace(context) + SysActions.storage(context)).firstOrNull() }
    DevCard(onClick = open?.let { a -> { context.runNodeAction(a); Unit } }) {
        Column(Modifier.padding(16.dp)) {
            Text("${bytes(total - free)} used of ${bytes(total)}", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            MeterBar(if (total > 0) (total - free) / total.toFloat() else 0f, height = 12.dp)
            Spacer(Modifier.height(4.dp))
            Text("${bytes(free)} free" + (open?.let { " · tap for ${it.label.lowercase()}" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun TrafficHeader() {
    val t by remember { trafficFlow(1000) }.collectAsStateWithLifecycle(null)
    val rx = rememberHistory(t?.let { (it.rxRate / 1024).toFloat() }, 60, t)
    val tx = rememberHistory(t?.let { (it.txRate / 1024).toFloat() }, 60, t)
    val dev = LocalDevColors.current
    DevCard {
        Column(Modifier.padding(16.dp)) {
            Row {
                Text("↓ ${t?.let { rate(it.rxRate) } ?: "—"}", style = ValueTextStyle, color = dev.series[1], modifier = Modifier.weight(1f))
                Text("↑ ${t?.let { rate(it.txRate) } ?: "—"}", style = ValueTextStyle, color = dev.series[0])
            }
            LineChart(listOf(rx.toList(), tx.toList()), Modifier.fillMaxWidth().height(100.dp).padding(top = 8.dp), colors = listOf(dev.series[1], dev.series[0]), min = 0f, capacity = 60)
        }
    }
}
