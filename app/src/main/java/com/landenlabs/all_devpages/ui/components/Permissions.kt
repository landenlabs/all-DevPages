package com.landenlabs.all_devpages.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

fun Context.findActivity(): Activity? {
    var c = this
    while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
    return null
}

fun Context.hasPermission(p: String) = ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

/**
 * Shows [content] once any of [permissions] is granted. Otherwise explains why, offers Grant, and
 * after a permanent denial links to the app's system settings. Nothing is requested at launch.
 */
@Composable
fun PermissionGate(
    permissions: List<String>,
    title: String,
    rationale: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var recheck by remember { mutableIntStateOf(0) }
    var asked by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { recheck++ }
    val granted = remember(recheck) { permissions.any { context.hasPermission(it) } }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { asked = true; recheck++ }

    if (granted) { content(); return }
    val activity = context.findActivity()
    val permanentlyDenied = asked && activity != null && permissions.none { activity.shouldShowRequestPermissionRationale(it) }
    MessageState(
        title = title,
        message = if (permanentlyDenied) "$rationale\n\nPermission was denied. Enable it in system settings." else rationale,
        icon = Icons.Rounded.Lock,
        modifier = modifier,
    ) {
        Row {
            if (permanentlyDenied) {
                OutlinedButton(onClick = {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                }) { Text("Open settings") }
                Spacer(Modifier.width(8.dp))
            }
            Button(onClick = { launcher.launch(permissions.toTypedArray()) }) { Text("Grant") }
        }
    }
}
