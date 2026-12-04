package com.landenlabs.all_devpages.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import com.landenlabs.all_devpages.model.ActionKind
import com.landenlabs.all_devpages.model.NodeAction
import java.util.concurrent.ConcurrentHashMap

/**
 * Row actions that open Android system screens. Each one is only offered when this device
 * actually has an activity for it (vendors differ), so menus never contain dead entries.
 */
object SysActions {
    private const val NONE = ""
    /** action -> package that should handle it ("" = not available on this device). */
    private val handler = ConcurrentHashMap<String, String>()

    /**
     * Some actions have several handlers (e.g. Samsung Device care also claims Storage),
     * which would show a chooser. Prefer the system Settings app, then any system app.
     */
    private fun handlerFor(context: Context, action: String): String? = handler.getOrPut(action) {
        @Suppress("DEPRECATION")
        val infos = context.packageManager.queryIntentActivities(Intent(action), PackageManager.MATCH_DEFAULT_ONLY)
        val pkgs = infos.map { it.activityInfo.packageName }
        when {
            pkgs.isEmpty() -> NONE
            "com.android.settings" in pkgs -> "com.android.settings"
            else -> infos.firstOrNull { it.activityInfo.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0 }
                ?.activityInfo?.packageName ?: pkgs.first()
        }
    }.takeIf { it != NONE }

    fun settings(context: Context, label: String, action: String?): NodeAction? {
        if (action == null) return null
        val pkg = handlerFor(context, action) ?: return null
        return NodeAction(label, ActionKind.SETTINGS, action, pkg)
    }

    fun appInfo(packageName: String) = NodeAction("App info", ActionKind.APP_INFO, packageName)

    // Common screens, each returns a one-element list or an empty list.
    fun about(c: Context) = listOfNotNull(settings(c, "About device", Settings.ACTION_DEVICE_INFO_SETTINGS))
    fun display(c: Context) = listOfNotNull(settings(c, "Display settings", Settings.ACTION_DISPLAY_SETTINGS))
    fun date(c: Context) = listOfNotNull(settings(c, "Date & time settings", Settings.ACTION_DATE_SETTINGS))
    fun locale(c: Context) = listOfNotNull(settings(c, "Language settings", Settings.ACTION_LOCALE_SETTINGS))
    fun batterySaver(c: Context) = listOfNotNull(settings(c, "Battery saver", Settings.ACTION_BATTERY_SAVER_SETTINGS))
    fun batteryUsage(c: Context) = listOfNotNull(settings(c, "Battery usage", Intent.ACTION_POWER_USAGE_SUMMARY))
    fun batteryOptimization(c: Context) = listOfNotNull(settings(c, "Battery optimization", Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
    fun security(c: Context) = listOfNotNull(settings(c, "Security settings", Settings.ACTION_SECURITY_SETTINGS))
    fun accessibility(c: Context) = listOfNotNull(settings(c, "Accessibility settings", Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun keyboard(c: Context) = listOfNotNull(settings(c, "Keyboard settings", Settings.ACTION_INPUT_METHOD_SETTINGS))
    fun hardKeyboard(c: Context) = listOfNotNull(settings(c, "Physical keyboard", Settings.ACTION_HARD_KEYBOARD_SETTINGS))
    fun location(c: Context) = listOfNotNull(settings(c, "Location settings", Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    fun sound(c: Context) = listOfNotNull(settings(c, "Sound settings", Settings.ACTION_SOUND_SETTINGS))
    fun wifi(c: Context) = listOfNotNull(settings(c, "Wi-Fi settings", Settings.ACTION_WIFI_SETTINGS))
    fun network(c: Context) = listOfNotNull(settings(c, "Network settings", Settings.ACTION_WIRELESS_SETTINGS))
    fun vpn(c: Context) = listOfNotNull(settings(c, "VPN settings", Settings.ACTION_VPN_SETTINGS))
    fun mobileData(c: Context) = listOfNotNull(settings(c, "Mobile network", Settings.ACTION_DATA_ROAMING_SETTINGS))
    fun dataUsage(c: Context) = listOfNotNull(settings(c, "Data usage", if (Build.VERSION.SDK_INT >= 28) Settings.ACTION_DATA_USAGE_SETTINGS else null))
    fun bluetooth(c: Context) = listOfNotNull(settings(c, "Bluetooth settings", Settings.ACTION_BLUETOOTH_SETTINGS))
    fun nfc(c: Context) = listOfNotNull(settings(c, "NFC settings", Settings.ACTION_NFC_SETTINGS))
    fun airplane(c: Context) = listOfNotNull(settings(c, "Airplane mode", Settings.ACTION_AIRPLANE_MODE_SETTINGS))
    fun developer(c: Context) = listOfNotNull(settings(c, "Developer options", Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
    fun storage(c: Context) = listOfNotNull(settings(c, "Storage settings", Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    fun memoryCard(c: Context) = listOfNotNull(settings(c, "SD card settings", Settings.ACTION_MEMORY_CARD_SETTINGS))
    /** The device's cleaner: Files by Google, Samsung Device care, AOSP Storage manager. */
    fun freeUpSpace(c: Context) = listOfNotNull(settings(c, "Free up space", StorageManager.ACTION_MANAGE_STORAGE))
    fun allApps(c: Context) = listOfNotNull(settings(c, "All apps", Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS))
    /** Every app that can free up space (often both a system cleaner and Files by Google), labelled by app. */
    fun cleaners(c: Context): List<NodeAction> {
        val pm = c.packageManager
        @Suppress("DEPRECATION")
        val infos = pm.queryIntentActivities(Intent(StorageManager.ACTION_MANAGE_STORAGE), PackageManager.MATCH_DEFAULT_ONLY)
        return infos.distinctBy { it.activityInfo.packageName }.map {
            NodeAction("Free up space · ${it.loadLabel(pm)}", ActionKind.SETTINGS, StorageManager.ACTION_MANAGE_STORAGE, it.activityInfo.packageName)
        }
    }
    /** Storage page overflow menu: cleaners first, then the settings screens about storage. */
    fun storageMenu(c: Context) = cleaners(c) + storage(c) + memoryCard(c) + allApps(c)
    fun nightLight(c: Context) = listOfNotNull(settings(c, "Night light", Settings.ACTION_NIGHT_DISPLAY_SETTINGS))
    fun cast(c: Context) = listOfNotNull(settings(c, "Cast settings", Settings.ACTION_CAST_SETTINGS))
    fun usageAccess(c: Context) = listOfNotNull(settings(c, "Usage access", Settings.ACTION_USAGE_ACCESS_SETTINGS))

    /** Settings.Global/System/Secure key -> the screen where a user changes it. */
    fun forSettingKey(c: Context, key: String): List<NodeAction> = when {
        key.startsWith("airplane_mode") -> airplane(c)
        key.startsWith("bluetooth") -> bluetooth(c)
        key.startsWith("wifi") -> wifi(c)
        key.startsWith("nfc") -> nfc(c)
        key.startsWith("location") -> location(c)
        key == "adb_enabled" || key.startsWith("development_settings") || key.startsWith("stay_on_while_plugged") ||
            key.endsWith("_scale") && key.contains("animat") -> developer(c)
        key.startsWith("auto_time") || key == "time_12_24" || key.startsWith("date_format") -> date(c)
        key.startsWith("screen_brightness") || key == "screen_off_timeout" || key == "font_scale" ||
            key.startsWith("display_") || key == "peak_refresh_rate" || key == "min_refresh_rate" -> display(c)
        key.startsWith("night_display") -> nightLight(c) + display(c)
        key.startsWith("accessibility") || key.startsWith("enabled_accessibility") || key.startsWith("touch_exploration") -> accessibility(c)
        key.startsWith("default_input_method") || key.startsWith("enabled_input_methods") || key.startsWith("selected_input_method") -> keyboard(c)
        key.startsWith("volume_") || key.contains("ringtone") || key.contains("notification_sound") || key.startsWith("vibrate") ||
            key.startsWith("haptic") || key.startsWith("sound_effects") || key == "mode_ringer" -> sound(c)
        key.startsWith("data_roaming") || key.startsWith("mobile_data") || key.startsWith("preferred_network") -> mobileData(c)
        key.startsWith("low_power") -> batterySaver(c)
        key.startsWith("lock_screen") || key.startsWith("lockscreen") -> security(c)
        key.startsWith("private_dns") -> network(c)
        else -> emptyList()
    }

    /** Feature flag -> settings screen for that hardware/software. */
    fun forFeature(c: Context, name: String): List<NodeAction> = when {
        name.startsWith("android.hardware.wifi") -> wifi(c)
        name.startsWith("android.hardware.bluetooth") -> bluetooth(c)
        name.startsWith("android.hardware.nfc") -> nfc(c)
        name.startsWith("android.hardware.location") -> location(c)
        name.startsWith("android.hardware.telephony") -> mobileData(c)
        name.startsWith("android.hardware.audio") || name.startsWith("android.hardware.microphone") -> sound(c)
        name.startsWith("android.hardware.screen") || name.startsWith("android.hardware.touchscreen") -> display(c)
        name.startsWith("android.hardware.fingerprint") || name.startsWith("android.hardware.biometrics") -> security(c)
        name.startsWith("android.software.input_methods") -> keyboard(c)
        name.startsWith("android.software.device_admin") || name.startsWith("android.software.secure_lock_screen") -> security(c)
        else -> emptyList()
    }
}
