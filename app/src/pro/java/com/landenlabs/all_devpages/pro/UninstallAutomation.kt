package com.landenlabs.all_devpages.pro

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * State shared between the batch runner (UI) and [UninstallAccessibilityService].
 * The service only ever acts on [target], which the runner sets while that app's
 * uninstall screen is open and clears right after.
 */
object UninstallAutomation {
    /** The app whose uninstall screen is open now and may be pressed for; null = hands off. */
    data class Target(val pkg: String, val label: String, val viaAppInfo: Boolean)

    /** Progress for the floating panel; null = no batch running (panel hidden). */
    data class Status(val position: Int, val total: Int, val removed: Int, val skipped: Int, val current: String, val stopping: Boolean)

    @Volatile var target: Target? = null
    val status = MutableStateFlow<Status?>(null)
    val stopRequested = MutableStateFlow(false)
    /** True while the accessibility service is enabled and connected. */
    val connected = MutableStateFlow(false)
}
