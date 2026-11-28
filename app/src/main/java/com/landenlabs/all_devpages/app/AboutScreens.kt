package com.landenlabs.all_devpages.app

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.ImageView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Switch
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toDrawable
import com.landenlabs.all_devpages.BuildConfig
import com.landenlabs.all_devpages.R
import com.landenlabs.all_devpages.ui.components.TitledCard
import com.landenlabs.all_devpages.ui.components.ValueLine
import com.landenlabs.all_devpages.ui.theme.LocalDevColors

const val GITHUB_URL = "https://github.com/landenlabs/all-DevPages"
const val WEBSITE_URL = "https://landenlabs.com"
const val PRIVACY_ASSET = "file:///android_asset/privacy.html"

private fun android.content.Context.openUrl(url: String) =
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

/** Full-window dialog with a back arrow, used by About and Privacy. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FullDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
                    windowInsets = WindowInsets(0),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                content()
            }
        }
    }
}

/** Animated LanDen Labs logo (res/raw/landenlabs_400.webp). Tap to replay. */
@Composable
fun AnimatedLogo(modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            ImageView(ctx).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = "LanDen Labs logo"
                val d = if (Build.VERSION.SDK_INT >= 28)
                    runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(ctx.resources, R.raw.landenlabs_400)) }.getOrNull()
                else null
                setImageDrawable(d ?: BitmapFactory.decodeResource(ctx.resources, R.raw.landenlabs_400)?.toDrawable(ctx.resources))
                // Respect "Remove animations" in accessibility settings.
                if (Build.VERSION.SDK_INT >= 28 && ValueAnimator.areAnimatorsEnabled()) (drawable as? AnimatedImageDrawable)?.start()
                setOnClickListener { if (Build.VERSION.SDK_INT >= 28) (drawable as? AnimatedImageDrawable)?.let { it.stop(); it.start() } }
            }
        },
    )
}

@Composable
fun AboutDialog(app: AppState, onDismiss: () -> Unit, onPrivacy: () -> Unit) {
    val context = LocalContext.current
    val pkg = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    LaunchedEffect(Unit) { Telemetry.screen("about", "about") }
    FullDialog("About", onDismiss) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnimatedLogo(Modifier.widthIn(max = 400.dp).fillMaxWidth().aspectRatio(400f / 210f))
            Text("DevPages", style = MaterialTheme.typography.headlineMedium)
            Text("Explore Android OS technical data and try the hardware: touch, sensors, GPS, timers and more.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onPrivacy, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Policy, null); Spacer(Modifier.padding(4.dp)); Text("Privacy policy") }
                OutlinedButton(onClick = { context.openUrl(GITHUB_URL) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Code, null); Spacer(Modifier.padding(4.dp)); Text("View source on GitHub") }
                OutlinedButton(onClick = { context.openUrl(WEBSITE_URL) }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Language, null); Spacer(Modifier.padding(4.dp)); Text("landenlabs.com") }
                TitledCard("Privacy") {
                    // Whole row toggles (bigger touch target; one accessibility node).
                    Row(
                        Modifier.fillMaxWidth().toggleable(
                            value = app.shareTelemetry, enabled = Telemetry.available, role = Role.Switch,
                            onValueChange = { app.updateTelemetry(it) },
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Share usage and crash reports", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (Telemetry.available) "Pages opened and crash details, sent to Google Firebase. No ads ID, no page values."
                                else "This build has no Firebase configuration; nothing is sent.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(app.shareTelemetry, onCheckedChange = null, enabled = Telemetry.available)
                    }
                }
                TitledCard("Build") {
                    ValueLine("Version", "${pkg.versionName} (${if (Build.VERSION.SDK_INT >= 28) pkg.longVersionCode else @Suppress("DEPRECATION") pkg.versionCode})")
                    ValueLine("Build type", BuildConfig.BUILD_TYPE)
                    ValueLine("Package", context.packageName)
                    ValueLine("Target / min SDK", "${context.applicationInfo.targetSdkVersion} / ${if (Build.VERSION.SDK_INT >= 24) context.applicationInfo.minSdkVersion else "—"}")
                    ValueLine("Installed", java.text.DateFormat.getDateInstance().format(java.util.Date(pkg.lastUpdateTime)))
                }
                Text("Successor to LanDen Labs all-DevTool. No ads. Usage and crash reports are optional (see Privacy).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Text("© 2026 LanDen Labs — Dennis Lang", style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** Shows the bundled docs/privacy.html; links open in the browser. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PrivacyDialog(onDismiss: () -> Unit) {
    val dark = LocalDevColors.current.dark
    val bg = MaterialTheme.colorScheme.surface.toArgb()
    FullDialog("Privacy policy", onDismiss) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    setBackgroundColor(bg)
                    // Local asset only; JS is used just to apply the app's light/dark theme.
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                            val url = request.url.toString()
                            if (url.startsWith("file:///android_asset/")) return false
                            ctx.openUrl(url); return true
                        }
                        override fun onPageFinished(view: WebView, url: String) {
                            view.evaluateJavascript("document.documentElement.classList.add('${if (dark) "dark" else "light"}')", null)
                        }
                    }
                    loadUrl(PRIVACY_ASSET)
                }
            },
        )
    }
}
