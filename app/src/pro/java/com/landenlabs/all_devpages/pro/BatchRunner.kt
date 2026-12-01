package com.landenlabs.all_devpages.pro

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.landenlabs.all_devpages.ui.components.AppIcon
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

private enum class Phase { CONFIRM, RUNNING, DONE }

/** What the user picked on the between-apps status view (manual mode only). */
private enum class Choice { NEXT, SKIP, CANCEL }

private fun Context.isInstalled(pkg: String) = runCatching { packageManager.getPackageInfo(pkg, 0) }.isSuccess

/** True once Android has the app in the stopped state (after Force stop, or never launched). */
private fun Context.isStopped(pkg: String) =
    runCatching { packageManager.getApplicationInfo(pkg, 0).flags and ApplicationInfo.FLAG_STOPPED != 0 }.getOrDefault(true)

/** The batch's goal is reached for [pkg]: uninstalled, or force stopped (or gone). */
private fun Context.isDone(op: BatchOp, pkg: String) = when (op) {
    BatchOp.UNINSTALL -> !isInstalled(pkg)
    BatchOp.FORCE_STOP -> !isInstalled(pkg) || isStopped(pkg)
}

private fun batchIntent(op: BatchOp, pkg: String, viaAppInfo: Boolean): Intent = if (op == BatchOp.FORCE_STOP || viaAppInfo)
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null))
else
    // System "Uninstall this app?" dialog; needs REQUEST_DELETE_PACKAGES (pro manifest only).
    Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null)).putExtra(Intent.EXTRA_RETURN_RESULT, true)

/**
 * Batch uninstall / force stop panel shown over the Packages page. Opens each app's uninstall
 * dialog or App info page in turn; when that screen closes it checks whether the app is gone
 * (or stopped) and moves to the next one. Android always asks the user to confirm each
 * uninstall / force stop; with the accessibility helper on, DevPages presses those buttons
 * (and Back, for force stop) for the apps the user picked.
 */
@Composable
fun BatchRunner(op: BatchOp, pkgs: List<String>, onFinished: (changed: Boolean) -> Unit) {
    val stop = op == BatchOp.FORCE_STOP
    val prefKey = if (stop) "stop" else "uninstall"
    val doneWord = op.doneWord.lowercase()
    val keptWord = if (stop) "still running" else "still installed"
    val context = LocalContext.current
    val pm = context.packageManager
    val prefs = remember { context.getSharedPreferences("devpages", Context.MODE_PRIVATE) }
    val labels = remember(pkgs) {
        pkgs.associateWith { p -> runCatching { pm.getApplicationInfo(p, 0).loadLabel(pm).toString() }.getOrDefault(p) }
    }
    var phase by remember { mutableStateOf(Phase.CONFIRM) }
    var viaAppInfo by remember { mutableStateOf(prefs.getBoolean("uninstall.viaAppInfo", false) || stop) }
    var auto by remember { mutableStateOf(prefs.getBoolean("$prefKey.auto", true)) }
    val serviceOn by BatchAutomation.connected.collectAsState()
    val stopping by BatchAutomation.stopRequested.collectAsState()
    var position by remember { mutableIntStateOf(0) }
    /** Uninstalled / force stopped (including ones already in that state). */
    val removed = remember { mutableStateListOf<String>() }
    /** Opened but still installed / running (user backed out or cancelled the dialog). */
    val kept = remember { mutableStateListOf<String>() }
    /** Skipped with the Skip button, never opened. */
    val skipped = remember { mutableStateListOf<String>() }
    var visited by remember { mutableIntStateOf(0) }
    var cancelled by remember { mutableStateOf(false) }
    /** Manual mode: index of the app the status view offers next; -1 = not paused. */
    var nextIdx by remember { mutableIntStateOf(-1) }
    val choice = remember { arrayOfNulls<CompletableDeferred<Choice>>(1) }

    // Completes when the screen we opened closes (back, cancel, app removed or stopped + Back).
    val pending = remember { arrayOfNulls<CompletableDeferred<Unit>>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { pending[0]?.complete(Unit) }

    fun publish(current: String) {
        BatchAutomation.status.value = BatchAutomation.Status(op, position, pkgs.size, removed.size, kept.size + skipped.size, current, BatchAutomation.stopRequested.value)
    }

    LaunchedEffect(phase) {
        if (phase != Phase.RUNNING) return@LaunchedEffect
        BatchAutomation.stopRequested.value = false
        try {
            var i = 0
            while (i < pkgs.size) {
                if (BatchAutomation.stopRequested.value) break
                val pkg = pkgs[i]
                position = i + 1
                val label = labels.getValue(pkg)
                publish(label)
                i++
                if (context.isDone(op, pkg)) { removed += pkg; continue }   // already gone / stopped
                val automated = auto && serviceOn
                BatchAutomation.target = if (automated) BatchAutomation.Target(pkg, label, op, viaAppInfo) else null
                val closed = CompletableDeferred<Unit>().also { pending[0] = it }
                val opened = runCatching { launcher.launch(batchIntent(op, pkg, viaAppInfo)) }.isSuccess
                if (opened) { visited++; closed.await() }
                BatchAutomation.target = null
                // Removal / stop can finish a moment after the screen closes.
                var gone = false
                for (attempt in 0 until 10) { if (context.isDone(op, pkg)) { gone = true; break }; delay(200) }
                if (gone) removed += pkg else kept += pkg
                publish(label)
                if (automated) { delay(700); continue }   // short gap so the floating Stop can be pressed
                // Manual: wait on the status view. Skip passes over the offered app and offers the
                // one after it; Next opens it; Cancel ends the batch.
                var proceed = false
                while (i < pkgs.size && !proceed) {
                    nextIdx = i
                    val c = CompletableDeferred<Choice>().also { choice[0] = it }
                    when (c.await()) {
                        Choice.NEXT -> proceed = true
                        Choice.SKIP -> { skipped += pkgs[i]; i++ }
                        Choice.CANCEL -> { cancelled = true; break }
                    }
                }
                nextIdx = -1
                if (cancelled) break
            }
        } finally {
            BatchAutomation.target = null
            BatchAutomation.status.value = null
            phase = Phase.DONE
        }
    }
    LaunchedEffect(stopping) { if (phase == Phase.RUNNING) publish(BatchAutomation.status.value?.current ?: "") }
    DisposableEffect(Unit) { onDispose { choice[0]?.complete(Choice.CANCEL); BatchAutomation.target = null; BatchAutomation.status.value = null } }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(24.dp), shadowElevation = 8.dp,
        modifier = Modifier.padding(12.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (phase) {
                Phase.CONFIRM -> {
                    Text("${if (stop) "Force stop" else "Uninstall"} ${pkgs.size} ${if (pkgs.size == 1) "app" else "apps"}", style = MaterialTheme.typography.titleMedium)
                    LazyColumn(Modifier.heightIn(max = 180.dp)) {
                        items(pkgs) { p ->
                            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(p, size = 24.dp); Spacer(Modifier.width(10.dp))
                                Text(labels.getValue(p), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    if (stop) Text(
                        "Opens Settings > App info for each app; press Force stop, then OK, then Back. Apps already stopped are passed over.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) else {
                    Text("Open for each app", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // Segmented button: the selected option gets a checkmark (filter chips read backwards).
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(false to "Uninstall dialog", true to "App info page").forEachIndexed { i, (appInfo, text) ->
                            SegmentedButton(
                                selected = viaAppInfo == appInfo, onClick = { viaAppInfo = appInfo },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                            ) { Text(text) }
                        }
                    }
                    Text(
                        if (viaAppInfo) "Opens Settings > App info; press Uninstall there, then OK."
                        else "Opens Android's \"Uninstall this app?\" dialog; press OK.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (stop) "Press Force stop / OK / Back for me" else "Press Uninstall / OK for me", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (serviceOn) "Uses the DevPages Pro accessibility helper, only for these apps."
                                else "Turn on \"DevPages Pro batch uninstall / stop\" in Accessibility settings.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (serviceOn) Switch(auto, onCheckedChange = { auto = it })
                        else TextButton(onClick = {
                            runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }) { Text("Enable") }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { onFinished(false) }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            prefs.edit().apply { if (!stop) putBoolean("uninstall.viaAppInfo", viaAppInfo) }.putBoolean("$prefKey.auto", auto).apply()
                            phase = Phase.RUNNING
                        }) { Text("Start") }
                    }
                }
                Phase.RUNNING -> if (nextIdx >= 0) {
                    // Manual mode, between apps: progress, the app offered next, and the choices.
                    val last = pkgs.getOrNull(position - 1)
                    val next = pkgs[nextIdx]
                    Text("Visited $visited of ${pkgs.size}", style = MaterialTheme.typography.titleMedium)
                    LinearProgressIndicator(
                        progress = { (removed.size + kept.size + skipped.size).toFloat() / pkgs.size.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (last != null) Text(
                        "${labels.getValue(last)}: " + if (last in removed) doneWord else keptWord,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("${op.doneWord} ${removed.size} · ${keptWord.replaceFirstChar { it.uppercase() }} ${kept.size} · Skipped ${skipped.size}", style = MaterialTheme.typography.bodySmall)
                    Text("Next", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(next, size = 32.dp); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(labels.getValue(next), style = MaterialTheme.typography.titleSmall)
                            Text("${nextIdx + 1} of ${pkgs.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { choice[0]?.complete(Choice.CANCEL) }) { Text(if (stop) "Abort" else "Cancel") }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { choice[0]?.complete(Choice.SKIP) }) { Text("Skip") }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { choice[0]?.complete(Choice.NEXT) }) { Text("Next") }
                    }
                } else {
                    val label = pkgs.getOrNull(position - 1)?.let { labels[it] } ?: ""
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        pkgs.getOrNull(position - 1)?.let { AppIcon(it, size = 28.dp); Spacer(Modifier.width(10.dp)) }
                        Column(Modifier.weight(1f)) {
                            Text("${op.verbing} $position of ${pkgs.size}", style = MaterialTheme.typography.titleSmall)
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        OutlinedButton(onClick = { BatchAutomation.stopRequested.value = true }, enabled = !stopping) {
                            Text(if (stop) (if (stopping) "Aborting…" else "Abort") else if (stopping) "Stopping…" else "Stop")
                        }
                    }
                    LinearProgressIndicator(
                        progress = { (removed.size + kept.size + skipped.size).toFloat() / pkgs.size.coerceAtLeast(1) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("${op.doneWord} ${removed.size} · ${keptWord.replaceFirstChar { it.uppercase() }} ${kept.size}", style = MaterialTheme.typography.bodySmall)
                }
                Phase.DONE -> {
                    val notRun = pkgs.size - removed.size - kept.size - skipped.size
                    Text("${op.doneWord} ${removed.size} of ${pkgs.size}", style = MaterialTheme.typography.titleMedium)
                    Text("Visited $visited of ${pkgs.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (kept.isNotEmpty()) Text("${keptWord.replaceFirstChar { it.uppercase() }}: " + kept.joinToString { labels.getValue(it) }, style = MaterialTheme.typography.bodySmall)
                    if (skipped.isNotEmpty()) Text("Skipped: " + skipped.joinToString { labels.getValue(it) }, style = MaterialTheme.typography.bodySmall)
                    if (notRun > 0) Text("${if (cancelled || stop) "Aborted" else "Stopped"} before $notRun more.", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(onClick = { onFinished(removed.isNotEmpty()) }) { Text("Close") }
                    }
                }
            }
        }
    }
}
