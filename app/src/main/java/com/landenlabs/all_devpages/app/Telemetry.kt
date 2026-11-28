package com.landenlabs.all_devpages.app

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.landenlabs.all_devpages.BuildConfig

/**
 * Thin wrapper over Firebase Analytics + Crashlytics.
 *  - Does nothing when the build has no google-services.json (FirebaseApp not initialized).
 *  - Collection follows the user's "Share usage and crash reports" setting; the manifest
 *    starts with collection off, so nothing is sent before this is applied.
 *  - Only page ids / section names are logged, never values shown on the pages.
 */
object Telemetry {
    private const val TAG = "Telemetry"
    private var analytics: FirebaseAnalytics? = null
    private var enabled = false

    val available: Boolean get() = analytics != null

    fun init(context: Context, enabled: Boolean) {
        if (!BuildConfig.FIREBASE_CONFIGURED || FirebaseApp.getApps(context).isEmpty()) {
            Log.i(TAG, "Firebase not configured; telemetry off"); return
        }
        analytics = FirebaseAnalytics.getInstance(context)
        setEnabled(enabled)
        FirebaseCrashlytics.getInstance().setCustomKey("build_type", BuildConfig.BUILD_TYPE)
    }

    fun setEnabled(on: Boolean) {
        enabled = on
        val a = analytics ?: return
        a.setAnalyticsCollectionEnabled(on)
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = on
        if (!on) FirebaseCrashlytics.getInstance().deleteUnsentReports()
    }

    /** Screen view for a page or top-level screen (e.g. "home", "about", "battery"). */
    fun screen(name: String, section: String) {
        val a = analytics ?: return
        if (!enabled) return
        a.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, name)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, section)
        })
        FirebaseCrashlytics.getInstance().setCustomKey("screen", name)
    }

    /** Non-fatal error worth knowing about (caught exceptions). */
    fun recordError(t: Throwable) {
        if (analytics == null || !enabled) return
        FirebaseCrashlytics.getInstance().recordException(t)
    }
}
