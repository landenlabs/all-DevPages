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
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Presses the buttons of Android's own uninstall and App info screens for the one app the batch
 * runner is on ([BatchAutomation.target]), and shows a floating progress panel with Stop / Abort
 * while a batch runs. Same idea as all-Stop's force-stop service.
 *
 * Uninstall: Uninstall (App info) then OK; the screen closes itself when the app is gone.
 * Force stop: Force stop then OK on the App info page, then Back to return to DevPages.
 *
 * Safety: it acts only while a target is set, only when the screen names that app (the force
 * stop dialog doesn't, so it is pressed only right after Force stop was pressed for that app),
 * and presses each button at most once per app. Everything else is ignored.
 *
 * (Class name kept from when it only uninstalled, so an already enabled service stays enabled.)
 */
private const val TAG = "DevPagesA11y"

class UninstallAccessibilityService : AccessibilityService() {
    private val scope = MainScope()
    private var overlay: View? = null
    private var overlayText: TextView? = null
    private var overlayStop: Button? = null
    /** Package for which each step was already pressed (one press per app). */
    private var pressedUninstall: String? = null
    private var pressedConfirm: String? = null
    private var pressedForceStop: String? = null
    private var confirmedForceStop: String? = null
    private var pressedBack: String? = null
    private var disabledCheck: Job? = null
    private var lastTarget: BatchAutomation.Target? = null
    private lateinit var uninstallWords: Set<String>
    private lateinit var confirmWords: Set<String>
    private lateinit var forceStopWords: Set<String>
    private lateinit var okWords: Set<String>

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
        forceStopWords = setOfNotNull("Force stop", localized("com.android.settings", "force_stop"))
        okWords = setOfNotNull("OK", getString(android.R.string.ok), localized("com.android.settings", "dlg_ok"))
        BatchAutomation.connected.value = true
        scope.launch { BatchAutomation.status.collect { showOverlay(it) } }
    }

    override fun onDestroy() {
        BatchAutomation.connected.value = false
        BatchAutomation.target = null
        removeOverlay()
        scope.cancel()
        super.onDestroy()
    }

    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val t = BatchAutomation.target ?: return
        // New target (even the same app again in a later batch): allow one press per step again.
        if (t !== lastTarget) {
            lastTarget = t; pressedUninstall = null; pressedConfirm = null
            pressedForceStop = null; confirmedForceStop = null; pressedBack = null; disabledCheck?.cancel()
        }
        val root = rootInActiveWindow
        Log.d(TAG, "event ${AccessibilityEvent.eventTypeToString(event.eventType)} pkg=${event.packageName} root=${root?.packageName} target=${t.pkg} label='${t.label}'")
        if (root == null) return
        if (t.op == BatchOp.FORCE_STOP) forceStop(t, root) else uninstall(t, root)
    }

    private fun uninstall(t: BatchAutomation.Target, root: AccessibilityNodeInfo) {
        if (BatchAutomation.stopRequested.value && pressedUninstall != t.pkg && pressedConfirm != t.pkg) return
        // The screen must name the app being removed (App info page or "Uninstall <app>?" dialog).
        if (findByText(root, t.label).isEmpty()) return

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

    private fun forceStop(t: BatchAutomation.Target, root: AccessibilityNodeInfo) {
        val inProgress = pressedForceStop == t.pkg
        if (BatchAutomation.stopRequested.value && !inProgress) return
        // "Force stop?" confirm dialog: it doesn't name the app, so press OK only right after we
        // pressed Force stop for this app.
        if (inProgress && confirmedForceStop != t.pkg) {
            // Classic AlertDialog has android:id/button1; the Compose (SpaActivity) dialog on
            // newer Settings has no view ids, so fall back to the OK button's text.
            (root.findAccessibilityNodeInfosByViewId("android:id/button1").firstOrNull { it.isEnabled && clickable(it) != null }
                ?: findButton(root, okWords))?.let { ok ->
                confirmedForceStop = t.pkg
                clickable(ok)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            }
            return
        }
        // Everything else happens on this app's App info page.
        if (findByText(root, t.label).isEmpty()) { Log.d(TAG, "label not on screen"); return }
        if (confirmedForceStop == t.pkg) { backOnce(t); return }   // stopped: return to DevPages
        if (inProgress) return
        val button = findButton(root, forceStopWords, enabledOnly = false)
        Log.d(TAG, "forceStop words=$forceStopWords button=${button?.let { "enabled=${it.isEnabled} text=${it.text}" }} inProgress=$inProgress confirmed=$confirmedForceStop")
        if (button == null) return
        if (button.isEnabled) {
            pressedForceStop = t.pkg
            clickable(button)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else if (disabledCheck?.isActive != true) {
            // Disabled = already stopped. Settings can enable it a moment after the page opens
            // (it asks the app first), so look again before going back.
            disabledCheck = scope.launch {
                delay(1500)
                val now = rootInActiveWindow ?: return@launch
                if (BatchAutomation.target !== t || pressedForceStop == t.pkg) return@launch
                if (findByText(now, t.label).isEmpty()) return@launch
                if (findButton(now, forceStopWords, enabledOnly = false)?.isEnabled == false) backOnce(t)
            }
        }
    }

    /** Presses Back once for [t] (closes App info), after the confirm dialog has gone. */
    private fun backOnce(t: BatchAutomation.Target) {
        if (pressedBack == t.pkg) return
        pressedBack = t.pkg
        scope.launch {
            delay(500)
            if (BatchAutomation.target === t) performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun isDialog(root: AccessibilityNodeInfo) = root.packageName?.contains("packageinstaller") == true ||
        root.findAccessibilityNodeInfosByViewId("android:id/button2").isNotEmpty()

    /** First (enabled) node whose whole text is one of [words] ("Uninstall" but not "Uninstall updates"). */
    private fun findButton(root: AccessibilityNodeInfo, words: Set<String>, enabledOnly: Boolean = true): AccessibilityNodeInfo? =
        words.asSequence().flatMap { w -> findByText(root, w).asSequence() }
            .firstOrNull { n -> (n.isEnabled || !enabledOnly) && words.any { it.equals(n.text?.toString()?.trim(), ignoreCase = true) } && clickable(n) != null }

    /**
     * Nodes whose text or content description contains [s] (ignoring case), like
     * findAccessibilityNodeInfosByText. That API finds nothing on the Compose (SpaActivity)
     * App info page of newer Settings, so fall back to walking the tree.
     */
    private fun findByText(root: AccessibilityNodeInfo, s: String): List<AccessibilityNodeInfo> {
        root.findAccessibilityNodeInfosByText(s).takeIf { it.isNotEmpty() }?.let { return it }
        val out = mutableListOf<AccessibilityNodeInfo>()
        fun walk(n: AccessibilityNodeInfo, depth: Int) {
            if (n.text?.contains(s, ignoreCase = true) == true || n.contentDescription?.contains(s, ignoreCase = true) == true) out += n
            if (depth < 40) for (i in 0 until n.childCount) n.getChild(i)?.let { walk(it, depth + 1) }
        }
        walk(root, 0)
        return out
    }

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

    private fun showOverlay(s: BatchAutomation.Status?) {
        if (s == null) { removeOverlay(); return }
        if (overlay == null) createOverlay()
        overlayText?.text = buildString {
            append("${s.op.verbing} ${s.position} of ${s.total}")
            if (s.current.isNotEmpty()) append(" · ").append(s.current)
            append("\n${s.op.doneWord} ${s.done} · Skipped ${s.skipped}")
        }
        val abort = s.op == BatchOp.FORCE_STOP   // "Stop" would read as "force stop this app"
        overlayStop?.isEnabled = !s.stopping
        overlayStop?.text = if (abort) (if (s.stopping) "Aborting…" else "Abort") else if (s.stopping) "Stopping…" else "Stop"
    }

    private fun createOverlay() {
        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt() }
        val label = TextView(this).apply { setTextColor(0xFFFFFFFF.toInt()); textSize = 14f }
        val stop = Button(this).apply { text = "Stop"; setOnClickListener { BatchAutomation.stopRequested.value = true } }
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
