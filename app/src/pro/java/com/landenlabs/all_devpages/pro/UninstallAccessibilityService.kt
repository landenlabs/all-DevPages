package com.landenlabs.all_devpages.pro

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Presses the buttons of Android's own uninstall screens for the one app the batch runner is
 * on ([UninstallAutomation.target]), and shows a floating progress panel with Stop while a batch
 * runs. Same idea as all-Stop's force-stop service.
 *
 * Safety: it acts only while a target is set, only when the screen names that app, and presses
 * each button at most once per app. Everything else is ignored.
 */
class UninstallAccessibilityService : AccessibilityService() {
    private val scope = MainScope()
    private var overlay: View? = null
    private var overlayText: TextView? = null
    private var overlayStop: Button? = null
    /** Package for which each step was already pressed (one press per app). */
    private var pressedUninstall: String? = null
    private var pressedConfirm: String? = null
    private var lastTarget: UninstallAutomation.Target? = null
    private lateinit var uninstallWords: Set<String>
    private lateinit var confirmWords: Set<String>

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Watch only the apps that show uninstall screens on this device.
        val pm = packageManager
        val handlers = listOf(
            Intent(Intent.ACTION_DELETE, Uri.fromParts("package", packageName, null)),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
        ).mapNotNull { pm.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }
        serviceInfo = serviceInfo.apply { packageNames = ((packageNames ?: emptyArray()).toSet() + handlers).toTypedArray() }
        // Button words in the device language, from the apps that show them, plus English.
        uninstallWords = setOfNotNull("Uninstall", localized("com.android.settings", "uninstall_text"))
        confirmWords = setOfNotNull("OK", "Uninstall", getString(android.R.string.ok), localized("com.android.settings", "uninstall_text"))
        UninstallAutomation.connected.value = true
        scope.launch { UninstallAutomation.status.collect { showOverlay(it) } }
    }

    override fun onDestroy() {
        UninstallAutomation.connected.value = false
        UninstallAutomation.target = null
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val t = UninstallAutomation.target ?: return
        // New target (even the same app again in a later batch): allow one press per step again.
        if (t !== lastTarget) { lastTarget = t; pressedUninstall = null; pressedConfirm = null }
        if (UninstallAutomation.stopRequested.value && pressedUninstall != t.pkg && pressedConfirm != t.pkg) return
        val root = rootInActiveWindow ?: return
        // The screen must name the app being removed (App info page or "Uninstall <app>?" dialog).
        if (root.findAccessibilityNodeInfosByText(t.label).isEmpty()) return

        // A confirm dialog: AlertDialog positive button.
        val positive = root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull { it.isEnabled && clickable(it) != null }
            ?: findButton(root, confirmWords).takeIf { isDialog(root) }
        if (positive != null) {
            if (pressedConfirm == t.pkg) return
            if (!t.viaAppInfo || pressedUninstall == t.pkg || isDialog(root)) {
                pressedConfirm = t.pkg
                clickable(positive)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            return
        }
        // App info page: its Uninstall button opens the confirm dialog handled above.
        if (t.viaAppInfo && pressedUninstall != t.pkg) {
            findButton(root, uninstallWords)?.let { b ->
                pressedUninstall = t.pkg
                clickable(b)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
        }
    }

    private fun isDialog(root: AccessibilityNodeInfo) = root.packageName?.contains("packageinstaller") == true ||
        root.findAccessibilityNodeInfosByViewId("android:id/button2").isNotEmpty()

    /** First enabled node whose whole text is one of [words] ("Uninstall" but not "Uninstall updates"). */
    private fun findButton(root: AccessibilityNodeInfo, words: Set<String>): AccessibilityNodeInfo? =
        words.asSequence().flatMap { w -> root.findAccessibilityNodeInfosByText(w).asSequence() }
            .firstOrNull { n -> n.isEnabled && words.any { it.equals(n.text?.toString()?.trim(), ignoreCase = true) } && clickable(n) != null }

    /** The node itself or its nearest clickable parent (text is often inside the button view). */
    private fun clickable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = n
        repeat(4) { if (cur?.isClickable == true) return cur; cur = cur?.parent }
        return null
    }

    private fun localized(pkg: String, name: String): String? = runCatching {
        val res = packageManager.getResourcesForApplication(pkg)
        res.getString(res.getIdentifier(name, "string", pkg).takeIf { it != 0 }!!)
    }.getOrNull()

    // ---- Floating progress panel (accessibility overlay: no extra permission needed) ----

    private fun showOverlay(s: UninstallAutomation.Status?) {
        if (s == null) { removeOverlay(); return }
        if (overlay == null) createOverlay()
        overlayText?.text = buildString {
            append("Uninstalling ${s.position} of ${s.total}")
            if (s.current.isNotEmpty()) append(" · ").append(s.current)
            append("\nRemoved ${s.removed} · Skipped ${s.skipped}")
        }
        overlayStop?.isEnabled = !s.stopping
        overlayStop?.text = if (s.stopping) "Stopping…" else "Stop"
    }

    private fun createOverlay() {
        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt() }
        val label = TextView(this).apply { setTextColor(0xFFFFFFFF.toInt()); textSize = 14f }
        val stop = Button(this).apply { text = "Stop"; setOnClickListener { UninstallAutomation.stopRequested.value = true } }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(8), dp(8))
            background = GradientDrawable().apply { cornerRadius = dp(20).toFloat(); setColor(0xE0202124.toInt()) }
            addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(stop)
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP; x = 0; y = dp(48); horizontalMargin = 0.03f }
        runCatching { getSystemService(WindowManager::class.java).addView(panel, lp) }.onSuccess {
            overlay = panel; overlayText = label; overlayStop = stop
        }
    }

    private fun removeOverlay() {
        overlay?.let { runCatching { getSystemService(WindowManager::class.java).removeView(it) } }
        overlay = null; overlayText = null; overlayStop = null
    }
}
