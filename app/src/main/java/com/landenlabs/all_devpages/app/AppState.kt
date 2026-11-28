package com.landenlabs.all_devpages.app

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.landenlabs.all_devpages.ui.theme.Palette
import com.landenlabs.all_devpages.ui.theme.ThemeMode

/** A request to open a page, optionally with a search query already applied. */
data class OpenRequest(val pageId: String, val query: String?, val nonce: Long = System.nanoTime())

@Stable
class AppState(context: Context) {
    private val prefs = context.getSharedPreferences("devpages", Context.MODE_PRIVATE)

    var pins by mutableStateOf(prefs.getString("pins", "")!!.split(',').filter { it.isNotBlank() })
        private set
    var openRequest by mutableStateOf<OpenRequest?>(null)
    var paletteOpen by mutableStateOf(false)
    var appearanceOpen by mutableStateOf(false)
    var aboutOpen by mutableStateOf(false)
    var privacyOpen by mutableStateOf(false)

    var themeMode by mutableStateOf(runCatching { ThemeMode.valueOf(prefs.getString("themeMode", "")!!) }.getOrDefault(ThemeMode.SYSTEM))
        private set
    var palette by mutableStateOf(runCatching { Palette.valueOf(prefs.getString("palette", "")!!) }.getOrDefault(Palette.DYNAMIC))
        private set

    /** "Share usage and crash reports" (Firebase); on by default, off stops all uploads. */
    var shareTelemetry by mutableStateOf(prefs.getBoolean("shareTelemetry", true))
        private set

    fun updateTelemetry(on: Boolean) {
        shareTelemetry = on
        prefs.edit { putBoolean("shareTelemetry", on) }
        Telemetry.setEnabled(on)
    }

    fun updateTheme(mode: ThemeMode = themeMode, palette: Palette = this.palette) {
        themeMode = mode; this.palette = palette
        prefs.edit { putString("themeMode", mode.name); putString("palette", palette.name) }
    }

    fun isPinned(id: String) = id in pins
    fun togglePin(id: String) {
        pins = if (id in pins) pins - id else pins + id
        prefs.edit { putString("pins", pins.joinToString(",")) }
    }

    /** Query handed to a page once, when it opens. */
    fun consumeQuery(pageId: String): String? {
        val r = openRequest ?: return null
        return if (r.pageId == pageId) r.query else null
    }
}
