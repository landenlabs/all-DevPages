package com.landenlabs.all_devpages.app

import com.landenlabs.all_devpages.ui.theme.cardColor
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.landenlabs.all_devpages.data.batteryFlow
import com.landenlabs.all_devpages.data.bytes
import com.landenlabs.all_devpages.data.duration
import com.landenlabs.all_devpages.data.f1
import com.landenlabs.all_devpages.data.memoryFlow
import com.landenlabs.all_devpages.data.networkFlow
import com.landenlabs.all_devpages.data.ticker
import com.landenlabs.all_devpages.model.PageSpec
import com.landenlabs.all_devpages.model.Section
import com.landenlabs.all_devpages.pages.Pages
import com.landenlabs.all_devpages.ui.components.IconBubble
import com.landenlabs.all_devpages.ui.components.LiveTile
import com.landenlabs.all_devpages.ui.components.MeterBar
import com.landenlabs.all_devpages.ui.components.rememberHistory
import com.landenlabs.all_devpages.ui.theme.LocalDevColors

/** Dashboard: device chip, search entry, live tiles, sections and pinned pages. */
@Composable
fun HomeScreen(app: AppState, onOpenPage: (PageSpec) -> Unit, onOpenSection: (Section) -> Unit, onSearch: () -> Unit, onAppearance: () -> Unit, onAbout: () -> Unit) {
    val context = LocalContext.current
    val dev = LocalDevColors.current
    val battery by remember { batteryFlow(context) }.collectAsStateWithLifecycle(null)
    val mem by remember { memoryFlow(context, 2000) }.collectAsStateWithLifecycle(null)
    val net by remember { networkFlow(context) }.collectAsStateWithLifecycle(null)
    val now by remember { ticker(1000) }.collectAsStateWithLifecycle(SystemClock.elapsedRealtime())
    val memHist = rememberHistory(mem?.let { it.used / it.total.toFloat() }, 30, mem)
    val batHist = rememberHistory(battery?.tempC, 30, battery)
    val rssiHist = rememberHistory(net?.rssi?.toFloat(), 30, net)
    val storage = remember { runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull() }
    val sensorCount = remember { context.getSystemService(SensorManager::class.java).getSensorList(Sensor.TYPE_ALL).size }
    val pinned = app.pins.mapNotNull { Pages.byId(it) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(168.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
    ) {
        fullLine("title") {
            Column(Modifier.padding(top = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("DevPages", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    androidx.compose.material3.IconButton(onClick = onAppearance) { Icon(Icons.Rounded.Contrast, "Appearance and contrast") }
                    androidx.compose.material3.IconButton(onClick = onAbout) { Icon(Icons.Outlined.Info, "About DevPages") }
                }
                Spacer(Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PhoneAndroid, null, Modifier.height(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} · API ${Build.VERSION.SDK_INT}",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Surface(onClick = onSearch, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(12.dp))
                        Text("Search every page and value", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        val tint = dev.tileTints
        item("battery") {
            val b = battery
            LiveTile(Icons.Rounded.BatteryStd, b?.let { "${(it.level * 100).toInt()}%" } ?: "—",
                b?.let { "Battery · ${f1(it.tempC)} °C" } ?: "Battery", tint[0], history = batHist, lineColor = dev.series[1]) { open("battery", onOpenPage) }
        }
        item("memory") {
            val m = mem
            LiveTile(Icons.Rounded.Memory, m?.let { bytes(it.used) } ?: "—",
                m?.let { "of ${bytes(it.total)} RAM used" } ?: "RAM", tint[1], history = memHist, lineColor = dev.series[2]) { open("monitor", onOpenPage) }
        }
        item("network") {
            val n = net
            LiveTile(Icons.Rounded.Wifi, n?.rssi?.let { "$it dBm" } ?: n?.transport ?: "—",
                n?.let { if (!it.connected) "Offline" else listOfNotNull(it.transport, it.freqMhz?.let { f -> if (f > 5900) "6 GHz" else if (f > 4900) "5 GHz" else "2.4 GHz" }, it.linkMbps?.let { s -> "$s Mbps" }).joinToString(" · ") } ?: "Network",
                tint[2], history = rssiHist, lineColor = dev.series[4]) { open("connectivity", onOpenPage) }
        }
        item("storage") {
            Surface(onClick = { open("storage", onOpenPage) }, color = tint[3], shape = RoundedCornerShape(24.dp), modifier = Modifier.height(116.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Icon(Icons.Rounded.Storage, null, tint = dev.series[3])
                    val total = storage?.totalBytes ?: 0L; val free = storage?.availableBytes ?: 0L
                    Column {
                        Text(bytes(total - free), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
                        Text("of ${bytes(total)} storage", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        MeterBar(if (total > 0) (total - free) / total.toFloat() else 0f, height = 6.dp)
                    }
                }
            }
        }
        item("sensors") { LiveTile(Icons.Rounded.Sensors, "$sensorCount", "sensors on board", tint[4], lineColor = dev.series[2]) { open("sensors", onOpenPage) } }
        item("uptime") { LiveTile(Icons.Rounded.Timer, duration(now), "uptime", tint[5], lineColor = dev.series[4]) { open("timers", onOpenPage) } }

        if (pinned.isNotEmpty()) {
            fullLine("pinnedTitle") { SectionTitle("PINNED") }
            items(pinned, key = { "pin-" + it.id }, span = { GridItemSpan(if (maxLineSpan >= 4) maxLineSpan / 2 else maxLineSpan) }) { p ->
                HomeRow(p.icon, p.title, p.subtitle, Icons.Rounded.PushPin) { onOpenPage(p) }
            }
        }
        fullLine("exploreTitle") { SectionTitle("EXPLORE") }
        items(Section.entries, key = { it.name }, span = { GridItemSpan(if (maxLineSpan >= 4) maxLineSpan / 2 else maxLineSpan) }) { s ->
            HomeRow(s.icon, s.title, Pages.inSection(s).joinToString(" · ") { it.title }) { onOpenSection(s) }
        }
    }
}

private fun open(id: String, onOpenPage: (PageSpec) -> Unit) { Pages.byId(id)?.let(onOpenPage) }

private fun androidx.compose.foundation.lazy.grid.LazyGridScope.fullLine(key: String, content: @Composable () -> Unit) =
    item(key, span = { GridItemSpan(maxLineSpan) }) { content() }

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp, top = 12.dp))
}

@Composable
private fun HomeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, badge: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = cardColor(), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            if (badge != null) Icon(badge, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 4.dp).height(16.dp))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
