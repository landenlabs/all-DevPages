package com.landenlabs.all_devpages.pages

import com.landenlabs.all_devpages.ui.theme.cardColor
import android.annotation.SuppressLint
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.landenlabs.all_devpages.data.batteryFlow
import com.landenlabs.all_devpages.data.bytes
import com.landenlabs.all_devpages.data.duration
import com.landenlabs.all_devpages.data.f1
import com.landenlabs.all_devpages.data.f2
import com.landenlabs.all_devpages.data.f3
import com.landenlabs.all_devpages.data.memoryFlow
import com.landenlabs.all_devpages.data.rate
import com.landenlabs.all_devpages.data.sensorFlow
import com.landenlabs.all_devpages.data.sensorTypeName
import com.landenlabs.all_devpages.data.trafficFlow
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.ui.components.DevScaffold
import com.landenlabs.all_devpages.ui.components.LineChart
import com.landenlabs.all_devpages.ui.components.LivePill
import com.landenlabs.all_devpages.ui.components.PauseButton
import com.landenlabs.all_devpages.ui.components.PermissionGate
import com.landenlabs.all_devpages.ui.components.StatRow
import com.landenlabs.all_devpages.ui.components.TitledCard
import com.landenlabs.all_devpages.ui.components.ValueLine
import com.landenlabs.all_devpages.ui.components.rememberHistory
import com.landenlabs.all_devpages.ui.theme.LocalDevColors
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Two-column on wide windows, one column on phones. */
@Composable
private fun Adaptive2(first: @Composable () -> Unit, second: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth > 700.dp) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f)) { first() }; Box(Modifier.weight(1f)) { second() }
        } else Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { first(); second() }
    }
}

// ---- Touch -----------------------------------------------------------------------------------

private class TouchStroke(val id: Long, val colorIndex: Int) { val points = mutableStateListOf<Offset>() }
private data class PointerInfo(val pos: Offset, val pressure: Float, val velocity: Float, val index: Int)

@Composable
fun TouchPage(host: PageHost) {
    val dev = LocalDevColors.current
    val strokes = remember { mutableStateListOf<TouchStroke>() }
    val active = remember { mutableStateMapOf<Long, PointerInfo>() }
    var maxPointers by remember { mutableIntStateOf(0) }
    var grid by remember { mutableStateOf(true) }
    var nextColor by remember { mutableIntStateOf(0) }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurface

    DevScaffold(
        title = host.spec.title, onBack = host.onBack, subtitle = "Multi-touch traces · max ${maxPointers} pointers",
        actions = {
            IconButton(onClick = { grid = !grid }) { Icon(Icons.Rounded.GridOn, "Grid") }
            IconButton(onClick = { strokes.clear(); maxPointers = 0 }) { Icon(Icons.Rounded.Delete, "Clear") }
        },
    ) {
        Box(Modifier.fillMaxSize().padding(12.dp).clip(RoundedCornerShape(20.dp)).background(cardColor())) {
            Canvas(
                Modifier.fillMaxSize().pointerInput(Unit) {
                    val last = HashMap<Long, Pair<Offset, Long>>()
                    awaitPointerEventScope {
                        while (true) {
                            val ev = awaitPointerEvent()
                            ev.changes.forEach { c ->
                                val id = c.id.value
                                if (c.pressed) {
                                    if (!c.previousPressed) {
                                        strokes += TouchStroke(id, nextColor++)
                                        if (strokes.size > 40) strokes.removeAt(0)
                                    }
                                    strokes.lastOrNull { it.id == id }?.points?.add(c.position)
                                    val prev = last[id]
                                    val v = if (prev != null && c.uptimeMillis > prev.second)
                                        (c.position - prev.first).getDistance() / ((c.uptimeMillis - prev.second) / 1000f) else 0f
                                    last[id] = c.position to c.uptimeMillis
                                    val idx = strokes.lastOrNull { it.id == id }?.colorIndex ?: 0
                                    active[id] = PointerInfo(c.position, c.pressure, v, idx)
                                } else { active.remove(id); last.remove(id) }
                                c.consume()
                            }
                            maxPointers = maxOf(maxPointers, active.size)
                        }
                    }
                },
            ) {
                if (grid) {
                    val step = 48.dp.toPx()
                    var x = step; while (x < size.width) { drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                    var y = step; while (y < size.height) { drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f); y += step }
                }
                strokes.forEach { s ->
                    if (s.points.size > 1) {
                        val p = Path().apply { moveTo(s.points[0].x, s.points[0].y); s.points.drop(1).forEach { lineTo(it.x, it.y) } }
                        drawPath(p, dev.series[s.colorIndex % dev.series.size].copy(alpha = .8f), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
                    }
                }
                active.forEach { (id, p) ->
                    val c = dev.series[p.index % dev.series.size]
                    val r = (24 + 30 * p.pressure.coerceIn(0f, 1f)).dp.toPx()
                    drawLine(c.copy(alpha = .35f), Offset(p.pos.x, 0f), Offset(p.pos.x, size.height), 2f)
                    drawLine(c.copy(alpha = .35f), Offset(0f, p.pos.y), Offset(size.width, p.pos.y), 2f)
                    drawCircle(c, r, p.pos, style = Stroke(3.dp.toPx()))
                    drawText(measurer, "#$id", p.pos + Offset(r + 6f, -r), TextStyle(color = labelColor, fontSize = 13.sp))
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .9f), shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(10.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Text("pointers ${active.size} · max $maxPointers", style = ValueTextStyle)
                    active.entries.sortedBy { it.key }.forEach { (id, p) ->
                        Text("#$id  ${p.pos.x.toInt()},${p.pos.y.toInt()}  p=${f2(p.pressure)}  v=${(p.velocity / 1000).let { f1(it) }}k px/s",
                            style = ValueTextStyle, color = dev.series[p.index % dev.series.size])
                    }
                    if (active.isEmpty()) Text("Touch with one or more fingers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

// ---- Timers ----------------------------------------------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimersPage(host: PageHost) {
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(50) } }
    // Stopwatch
    var running by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(0L) }
    var accumulated by remember { mutableLongStateOf(0L) }
    val laps = remember { mutableStateListOf<Long>() }
    val elapsed = accumulated + if (running) SystemClock.elapsedRealtime() - startedAt else 0
    // Countdown
    var cdTotal by remember { mutableLongStateOf(0L) }
    var cdEnd by remember { mutableLongStateOf(0L) }
    var cdDone by remember { mutableStateOf(false) }
    val cdLeft = (cdEnd - SystemClock.elapsedRealtime()).coerceAtLeast(0)
    LaunchedEffect(cdEnd) {
        if (cdEnd == 0L) return@LaunchedEffect
        delay(cdEnd - SystemClock.elapsedRealtime())
        cdDone = true; cdEnd = 0
        vibrator(context)?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300, 150, 600), -1))
    }
    fun fmt(ms: Long) = String.format(Locale.US, "%02d:%02d.%02d", ms / 60000, (ms / 1000) % 60, (ms / 10) % 100)
    val local = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    val utc = SimpleDateFormat("HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    val date = SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault())

    DevScaffold(title = host.spec.title, onBack = host.onBack, subtitle = "Clock · stopwatch · countdown") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TitledCard("Clock", trailing = { LivePill(true) }) {
                Text(local.format(Date(now)), style = MaterialTheme.typography.displayMedium.copy(fontFamily = ValueTextStyle.fontFamily))
                Text(date.format(Date(now)), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                ValueLine("UTC", utc.format(Date(now)))
                ValueLine("Time zone", "${TimeZone.getDefault().id} (${TimeZone.getDefault().getDisplayName(TimeZone.getDefault().inDaylightTime(Date(now)), TimeZone.SHORT)})")
                ValueLine("Epoch ms", now.toString())
                ValueLine("elapsedRealtime", duration(SystemClock.elapsedRealtime()))
                ValueLine("uptimeMillis", duration(SystemClock.uptimeMillis()))
            }
            Adaptive2(
                first = {
                    TitledCard("Stopwatch") {
                        Text(fmt(elapsed), style = MaterialTheme.typography.displaySmall.copy(fontFamily = ValueTextStyle.fontFamily))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            Button(onClick = {
                                if (running) { accumulated += SystemClock.elapsedRealtime() - startedAt; running = false }
                                else { startedAt = SystemClock.elapsedRealtime(); running = true }
                            }) { Text(if (running) "Stop" else "Start") }
                            FilledTonalButton(enabled = running, onClick = { laps.add(0, elapsed) }) { Text("Lap") }
                            OutlinedButton(onClick = { running = false; accumulated = 0; laps.clear() }) { Text("Reset") }
                        }
                        laps.forEachIndexed { i, t ->
                            val split = t - (laps.getOrNull(i + 1) ?: 0)
                            ValueLine("Lap ${laps.size - i}", "${fmt(t)}   +${fmt(split)}")
                        }
                    }
                },
                second = {
                    TitledCard("Countdown") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(120.dp)) {
                                CircularProgressIndicator(
                                    progress = { if (cdTotal > 0 && cdEnd > 0) cdLeft / cdTotal.toFloat() else 0f },
                                    strokeWidth = 8.dp, modifier = Modifier.fillMaxSize(),
                                )
                                Text(if (cdEnd > 0) fmt(cdLeft).dropLast(3) else if (cdDone) "Done" else "--:--", style = MaterialTheme.typography.titleLarge.copy(fontFamily = ValueTextStyle.fontFamily))
                            }
                            Spacer(Modifier.width(16.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("10 s" to 10_000L, "30 s" to 30_000L, "1 min" to 60_000L, "5 min" to 300_000L).forEach { (l, ms) ->
                                    FilledTonalButton(onClick = { cdTotal = ms; cdDone = false; cdEnd = SystemClock.elapsedRealtime() + ms }) { Text(l) }
                                }
                                if (cdEnd > 0) OutlinedButton(onClick = { cdEnd = 0 }) { Text("Cancel") }
                            }
                        }
                        Text("Vibrates when finished (in-app timer).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
            )
        }
    }
}

// ---- Sensor scope ----------------------------------------------------------------------------

@Composable
fun SensorScopePage(host: PageHost) {
    val context = LocalContext.current
    val sm = remember { context.getSystemService(SensorManager::class.java) }
    val sensors = remember {
        sm.getSensorList(Sensor.TYPE_ALL).filter { it.reportingMode != Sensor.REPORTING_MODE_ONE_SHOT && !it.isWakeUpSensor }
            .distinctBy { it.type }.sortedBy { it.type }
    }
    var selected by remember { mutableStateOf(sensors.firstOrNull { it.type == Sensor.TYPE_ACCELEROMETER } ?: sensors.firstOrNull()) }
    var delayMode by remember { mutableIntStateOf(SensorManager.SENSOR_DELAY_GAME) }
    var paused by remember { mutableStateOf(false) }
    val capacity = 150
    val axes = remember(selected) { List(3) { mutableStateListOf<Float>() } }
    val now = remember(selected) { FloatArray(3) }
    val mins = remember(selected) { FloatArray(3) { Float.MAX_VALUE } }
    val maxs = remember(selected) { FloatArray(3) { -Float.MAX_VALUE } }
    var axisCount by remember(selected) { mutableIntStateOf(1) }
    var hz by remember(selected) { mutableFloatStateOf(0f) }
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(selected, delayMode, paused) {
        val s = selected ?: return@LaunchedEffect
        if (paused) return@LaunchedEffect
        var count = 0; var windowStart = SystemClock.elapsedRealtime()
        sensorFlow(sm, s, delayMode).collect { e ->
            val n = e.values.size.coerceIn(1, 3); axisCount = n
            for (i in 0 until n) {
                val v = e.values[i]; now[i] = v
                if (v < mins[i]) mins[i] = v; if (v > maxs[i]) maxs[i] = v
                axes[i].add(v); if (axes[i].size > capacity) axes[i].removeAt(0)
            }
            count++
            val t = SystemClock.elapsedRealtime()
            if (t - windowStart >= 1000) { hz = count * 1000f / (t - windowStart); count = 0; windowStart = t }
            tick++
        }
    }
    val dev = LocalDevColors.current
    DevScaffold(
        title = host.spec.title, onBack = host.onBack, subtitle = selected?.let { "${sensorTypeName(it)} · ${f1(hz)} Hz" } ?: "No sensors",
        actions = { LivePill(!paused); PauseButton(paused) { paused = !paused } },
    ) {
        if (selected == null) return@DevScaffold
        val s = selected!!
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sensors, key = { it.type }) { x -> FilterChip(x == s, { selected = x }, label = { Text(sensorTypeName(x)) }) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("UI" to SensorManager.SENSOR_DELAY_UI, "Game" to SensorManager.SENSOR_DELAY_GAME, "Fastest" to SensorManager.SENSOR_DELAY_FASTEST).forEach { (l, d) ->
                        FilterChip(delayMode == d, { delayMode = d }, label = { Text(l) })
                    }
                }
            }
            item {
                TitledCard(s.name) {
                    @Suppress("UNUSED_EXPRESSION") tick
                    LineChart(axes.take(axisCount).map { it.toList() }, Modifier.fillMaxWidth().height(220.dp), capacity = capacity)
                    Spacer(Modifier.height(8.dp))
                    val names = listOf("x", "y", "z")
                    Row(Modifier.fillMaxWidth()) {
                        Text("", Modifier.width(28.dp)); listOf("now", "min", "max").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    for (i in 0 until axisCount) Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(if (axisCount == 1) "v" else names[i], Modifier.width(28.dp), color = dev.series[i])
                        listOf(now[i], mins[i], maxs[i]).forEach { Text(f3(it), Modifier.weight(1f), style = ValueTextStyle) }
                    }
                }
            }
            item {
                TitledCard("Sensor") {
                    ValueLine("Vendor", s.vendor)
                    ValueLine("Type", s.stringType)
                    ValueLine("Resolution", s.resolution.toString())
                    ValueLine("Max range", s.maximumRange.toString())
                    ValueLine("Min delay", "${s.minDelay} µs")
                    ValueLine("Power", "${s.power} mA")
                }
            }
        }
    }
}

// ---- GPS -------------------------------------------------------------------------------------

private data class Sat(val constellation: Int, val svid: Int, val cn0: Float, val elevation: Float, val azimuth: Float, val used: Boolean)

private val constellationNames = mapOf(1 to "GPS", 2 to "SBAS", 3 to "GLONASS", 4 to "QZSS", 5 to "BeiDou", 6 to "Galileo", 7 to "IRNSS")
private val constellationColors = mapOf(1 to Color(0xFF2E7D32), 2 to Color(0xFF6D4C41), 3 to Color(0xFFC62828), 4 to Color(0xFFAD1457), 5 to Color(0xFFF9A825), 6 to Color(0xFF1565C0), 7 to Color(0xFF00838F))

@Composable
fun GpsPage(host: PageHost) {
    var paused by remember { mutableStateOf(false) }
    DevScaffold(
        title = host.spec.title, onBack = host.onBack, subtitle = "GNSS fix and satellites",
        actions = { LivePill(!paused); PauseButton(paused) { paused = !paused } },
    ) {
        PermissionGate(
            listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION),
            title = "Location permission needed",
            rationale = "The GPS tracker reads your position and the satellites in view. Nothing leaves the device.",
        ) { GpsContent(paused) }
    }
}

@SuppressLint("MissingPermission")
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GpsContent(paused: Boolean) {
    val context = LocalContext.current
    val lm = remember { context.getSystemService(LocationManager::class.java) }
    var location by remember { mutableStateOf<Location?>(null) }
    val sats = remember { mutableStateListOf<Sat>() }
    var firstFixMs by remember { mutableStateOf<Int?>(null) }
    val gpsEnabled = remember { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }

    DisposableEffect(paused) {
        if (paused) return@DisposableEffect onDispose { }
        location = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: location
        val listener = LocationListener { location = it }
        val cb = object : GnssStatus.Callback() {
            override fun onSatelliteStatusChanged(status: GnssStatus) {
                sats.clear()
                for (i in 0 until status.satelliteCount) sats += Sat(status.getConstellationType(i), status.getSvid(i), status.getCn0DbHz(i), status.getElevationDegrees(i), status.getAzimuthDegrees(i), status.usedInFix(i))
            }
            override fun onFirstFix(ttffMillis: Int) { firstFixMs = ttffMillis }
        }
        val main = Handler(Looper.getMainLooper())
        runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper()) }
        runCatching { lm.registerGnssStatusCallback(cb, main) }
        onDispose { lm.removeUpdates(listener); lm.unregisterGnssStatusCallback(cb) }
    }
    val loc = location
    val used = sats.count { it.used }
    LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!gpsEnabled) item { Text("GPS provider is disabled. Turn on Location in system settings.", color = MaterialTheme.colorScheme.error) }
        item {
            Adaptive2(
                first = {
                    TitledCard("Sky plot") {
                        SkyPlot(sats, Modifier.fillMaxWidth().widthIn(max = 420.dp).aspectRatio(1f))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            sats.map { it.constellation }.distinct().sorted().forEach { c ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(constellationColors[c] ?: Color.Gray))
                                    Text(" ${constellationNames[c] ?: "?"}", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            Text("○ = not used in fix", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                },
                second = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatRow(listOf(
                            "Accuracy" to (loc?.let { "± ${it.accuracy.toInt()} m" } ?: "—"),
                            "Used / seen" to "$used / ${sats.size}",
                            "Speed" to (loc?.let { "${f1(it.speed)} m/s" } ?: "—"),
                        ))
                        TitledCard("Position") {
                            ValueLine("Latitude", loc?.let { String.format(Locale.US, "%.6f", it.latitude) } ?: "waiting for fix…")
                            ValueLine("Longitude", loc?.let { String.format(Locale.US, "%.6f", it.longitude) } ?: "—")
                            ValueLine("Altitude", loc?.takeIf { it.hasAltitude() }?.let { "${f1(it.altitude.toFloat())} m" } ?: "—")
                            ValueLine("Bearing", loc?.takeIf { it.hasBearing() }?.let { "${it.bearing.toInt()}°" } ?: "—")
                            ValueLine("Fix age", loc?.let { "${(SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos) / 1_000_000_000} s" } ?: "—")
                            ValueLine("Time to first fix", firstFixMs?.let { "${f1(it / 1000f)} s" } ?: "—")
                            ValueLine("Provider", loc?.provider ?: "gps")
                        }
                    }
                },
            )
        }
        item {
            TitledCard("Satellites (${sats.size})") {
                Row { listOf("system", "svid", "C/N0", "elev", "azim", "used").forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                sats.sortedWith(compareBy({ !it.used }, { -it.cn0 })).forEach { s ->
                    Row(Modifier.padding(vertical = 2.dp)) {
                        Text(constellationNames[s.constellation] ?: "?", Modifier.weight(1f), style = ValueTextStyle, color = constellationColors[s.constellation] ?: Color.Gray)
                        listOf("${s.svid}", f1(s.cn0), "${s.elevation.toInt()}°", "${s.azimuth.toInt()}°", if (s.used) "✓" else "").forEach { Text(it, Modifier.weight(1f), style = ValueTextStyle) }
                    }
                }
                if (sats.isEmpty()) Text("Waiting for satellites… (go near a window or outside)", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SkyPlot(sats: List<Sat>, modifier: Modifier) {
    val ring = MaterialTheme.colorScheme.outlineVariant
    val label = MaterialTheme.colorScheme.onSurfaceVariant
    val measurer: TextMeasurer = rememberTextMeasurer()
    val d = LocalDensity.current
    Canvas(modifier.padding(8.dp)) {
        val c = center; val r = size.minDimension / 2 - with(d) { 12.dp.toPx() }
        listOf(1f, 2 / 3f, 1 / 3f).forEach { drawCircle(ring, r * it, c, style = Stroke(1.5f)) }
        drawLine(ring, Offset(c.x - r, c.y), Offset(c.x + r, c.y)); drawLine(ring, Offset(c.x, c.y - r), Offset(c.x, c.y + r))
        drawText(measurer, "N", Offset(c.x - 5f, c.y - r - 34f), TextStyle(color = label, fontSize = 12.sp))
        drawText(measurer, "E", Offset(c.x + r + 4f, c.y - 18f), TextStyle(color = label, fontSize = 12.sp))
        sats.forEach { s ->
            val dist = r * (90 - s.elevation.coerceIn(0f, 90f)) / 90f
            val a = Math.toRadians(s.azimuth.toDouble())
            val p = Offset(c.x + (dist * sin(a)).toFloat(), c.y - (dist * cos(a)).toFloat())
            val col = constellationColors[s.constellation] ?: Color.Gray
            val rad = with(d) { (6 + (s.cn0 / 50f).coerceIn(0f, 1f) * 6).dp.toPx() }
            if (s.used) drawCircle(col, rad, p) else drawCircle(col, rad, p, style = Stroke(2.5f))
            drawText(measurer, "${s.svid}", p + Offset(rad + 2f, -rad), TextStyle(color = label, fontSize = 9.sp))
        }
    }
}

// ---- Vibration -------------------------------------------------------------------------------

fun vibrator(context: android.content.Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VibrationPage(host: PageHost) {
    val context = LocalContext.current
    val vib = remember { vibrator(context) }
    var duration by remember { mutableFloatStateOf(120f) }
    var amplitude by remember { mutableFloatStateOf(180f) }
    DevScaffold(title = host.spec.title, onBack = host.onBack, subtitle = "Haptics and VibrationEffect") {
        if (vib == null || !vib.hasVibrator()) { Text("This device has no vibrator.", Modifier.padding(24.dp)); return@DevScaffold }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TitledCard("Vibrator") {
                ValueLine("Amplitude control", vib.hasAmplitudeControl().toString())
                if (Build.VERSION.SDK_INT >= 31) {
                    ValueLine("Resonant frequency", vib.resonantFrequency.takeIf { !it.isNaN() }?.let { "${f1(it)} Hz" } ?: "unknown")
                    ValueLine("Q factor", vib.qFactor.takeIf { !it.isNaN() }?.let { f2(it) } ?: "unknown")
                    ValueLine("Vibrators", context.getSystemService(VibratorManager::class.java).vibratorIds.size.toString())
                }
            }
            Adaptive2(
                first = {
                    TitledCard("One shot") {
                        ValueLine("Duration", "${duration.toInt()} ms")
                        Slider(duration, { duration = it }, valueRange = 10f..1000f)
                        ValueLine("Amplitude", if (vib.hasAmplitudeControl()) "${amplitude.toInt()} / 255" else "default (no control)")
                        Slider(amplitude, { amplitude = it }, valueRange = 1f..255f, enabled = vib.hasAmplitudeControl())
                        Button(onClick = { vib.vibrate(VibrationEffect.createOneShot(duration.toLong(), if (vib.hasAmplitudeControl()) amplitude.toInt() else VibrationEffect.DEFAULT_AMPLITUDE)) }) { Text("Vibrate") }
                    }
                },
                second = {
                    TitledCard("Patterns") {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(onClick = { vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 80, 120, 80, 600, 80, 120, 80), -1)) }) { Text("Heartbeat") }
                            FilledTonalButton(onClick = { vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 100, 100, 100, 100, 100, 300, 300, 100, 300, 100, 300, 300, 100, 100, 100, 100, 100), -1)) }) { Text("SOS") }
                            if (Build.VERSION.SDK_INT >= 29) listOf("Click" to VibrationEffect.EFFECT_CLICK, "Double" to VibrationEffect.EFFECT_DOUBLE_CLICK, "Tick" to VibrationEffect.EFFECT_TICK, "Heavy" to VibrationEffect.EFFECT_HEAVY_CLICK).forEach { (l, e) ->
                                OutlinedButton(onClick = { vib.vibrate(VibrationEffect.createPredefined(e)) }) { Text(l) }
                            }
                        }
                    }
                },
            )
            if (Build.VERSION.SDK_INT >= 30) TitledCard("Composition primitives") {
                val prims = buildList {
                    add("Click" to VibrationEffect.Composition.PRIMITIVE_CLICK); add("Thud" to VibrationEffect.Composition.PRIMITIVE_THUD)
                    add("Spin" to VibrationEffect.Composition.PRIMITIVE_SPIN); add("Quick rise" to VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)
                    add("Slow rise" to VibrationEffect.Composition.PRIMITIVE_SLOW_RISE); add("Quick fall" to VibrationEffect.Composition.PRIMITIVE_QUICK_FALL)
                    add("Tick" to VibrationEffect.Composition.PRIMITIVE_TICK)
                    if (Build.VERSION.SDK_INT >= 31) add("Low tick" to VibrationEffect.Composition.PRIMITIVE_LOW_TICK)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    prims.forEach { (l, p) ->
                        val ok = vib.areAllPrimitivesSupported(p)
                        OutlinedButton(enabled = ok, onClick = { vib.vibrate(VibrationEffect.startComposition().addPrimitive(p).compose()) }) { Text(if (ok) l else "$l ✕") }
                    }
                }
                Text("✕ = not supported by this vibrator", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// ---- Monitor ---------------------------------------------------------------------------------

@Composable
fun MonitorPage(host: PageHost) {
    val context = LocalContext.current
    val dev = LocalDevColors.current
    var paused by remember { mutableStateOf(false) }
    val mem by remember { memoryFlow(context, 1000) }.collectAsStateWithLifecycle(null)
    val traffic by remember { trafficFlow(1000) }.collectAsStateWithLifecycle(null)
    val battery by remember { batteryFlow(context) }.collectAsStateWithLifecycle(null)
    val cap = 90
    val memHist = rememberHistory(if (paused) null else mem?.let { it.used / 1e9f }, cap, mem)
    val heapHist = rememberHistory(if (paused) null else mem?.let { it.appHeap / 1e6f }, cap, mem)
    val rxHist = rememberHistory(if (paused) null else traffic?.let { (it.rxRate / 1024).toFloat() }, cap, traffic)
    val txHist = rememberHistory(if (paused) null else traffic?.let { (it.txRate / 1024).toFloat() }, cap, traffic)
    val curHist = rememberHistory(if (paused) null else battery?.let { it.currentUa / 1000f }, cap, battery)
    DevScaffold(title = host.spec.title, onBack = host.onBack, subtitle = "1 s samples · last ${cap}s",
        actions = { LivePill(!paused); PauseButton(paused) { paused = !paused } }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Adaptive2(
                first = {
                    TitledCard("System RAM used", trailing = { Text(mem?.let { "${bytes(it.used)} / ${bytes(it.total)}" } ?: "—", style = ValueTextStyle) }) {
                        LineChart(listOf(memHist.toList()), Modifier.fillMaxWidth().height(120.dp), colors = listOf(dev.series[2]), min = 0f, max = mem?.let { it.total / 1e9f }, capacity = cap)
                    }
                },
                second = {
                    TitledCard("This app heap", trailing = { Text(mem?.let { "${bytes(it.appHeap)} / ${bytes(it.appMax)}" } ?: "—", style = ValueTextStyle) }) {
                        LineChart(listOf(heapHist.toList()), Modifier.fillMaxWidth().height(120.dp), colors = listOf(dev.series[3]), min = 0f, capacity = cap)
                    }
                },
            )
            Adaptive2(
                first = {
                    TitledCard("Network rx / tx", trailing = { Text(traffic?.let { "↓ ${rate(it.rxRate)}  ↑ ${rate(it.txRate)}" } ?: "—", style = ValueTextStyle) }) {
                        LineChart(listOf(rxHist.toList(), txHist.toList()), Modifier.fillMaxWidth().height(120.dp), colors = listOf(dev.series[1], dev.series[0]), min = 0f, capacity = cap)
                    }
                },
                second = {
                    TitledCard("Battery current", trailing = { Text(battery?.let { "${it.currentUa / 1000} mA" } ?: "—", style = ValueTextStyle) }) {
                        LineChart(listOf(curHist.toList()), Modifier.fillMaxWidth().height(120.dp), colors = listOf(dev.series[4]), capacity = cap)
                    }
                },
            )
            Text("Per-app CPU of other processes is not readable on Android 8+, so CPU is not charted.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

