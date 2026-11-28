package com.landenlabs.all_devpages.data

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import android.view.Display
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.info
import com.landenlabs.all_devpages.model.toDisplay
import java.lang.reflect.Modifier
import java.util.Locale
import java.util.TimeZone
import kotlin.math.sqrt

/** Public static fields of [cls] as rows, sorted by name. */
private fun staticFields(cls: Class<*>, skip: Set<String> = emptySet()): List<InfoNode> =
    cls.fields.filter { Modifier.isStatic(it.modifiers) && it.name !in skip && it.type != Int::class.javaPrimitiveType }
        .sortedBy { it.name }
        .map { f -> InfoNode(f.name, runCatching { f.get(null).toDisplay() }.getOrElse { "⚠ ${it.javaClass.simpleName}" }, "${cls.simpleName}.${f.name}") }

fun buildInfo(context: Context): List<InfoNode> {
    val versionNames = intConstants(Build.VERSION_CODES::class.java, "")
    return info {
        group("Build", actions = SysActions.about(context)) { staticFields(Build::class.java, setOf("UNKNOWN", "SUPPORTED_ABIS", "SUPPORTED_32_BIT_ABIS", "SUPPORTED_64_BIT_ABIS")).forEach(::add) }
        group("Version", actions = SysActions.about(context)) {
            item("Codename", versionNames[Build.VERSION.SDK_INT] ?: Build.VERSION.CODENAME, "Build.VERSION_CODES name for SDK_INT")
            staticFields(Build.VERSION::class.java).forEach(::add)
        }
        group("ABIs") {
            item("SUPPORTED_ABIS", Build.SUPPORTED_ABIS)
            item("SUPPORTED_64_BIT_ABIS", Build.SUPPORTED_64_BIT_ABIS)
            item("SUPPORTED_32_BIT_ABIS", Build.SUPPORTED_32_BIT_ABIS)
            item("os.arch", System.getProperty("os.arch"))
        }
        group("Radio & kernel") {
            safe("Radio version") { Build.getRadioVersion() }
            item("Kernel", System.getProperty("os.version"))
            item("VM", "${System.getProperty("java.vm.name")} ${System.getProperty("java.vm.version")}")
        }
        if (Build.VERSION.SDK_INT >= 29) group("Partitions") {
            Build.getFingerprintedPartitions().forEach { p ->
                item(p.name, p.fingerprint, "Build time ${java.util.Date(p.buildTimeMillis)}")
            }
        }
    }
}

@SuppressLint("HardwareIds")
fun systemInfo(context: Context): List<InfoNode> {
    val am = context.getSystemService(ActivityManager::class.java)
    val pm = context.getSystemService(PowerManager::class.java)
    val mem = memorySnapshot(context)
    val cfg = context.resources.configuration
    return info {
        group("Memory") {
            item("Installed", bytes(mem.total), "ActivityManager.MemoryInfo.totalMem")
            item("Available", bytes(mem.avail), "ActivityManager.MemoryInfo.availMem")
            item("Used", "${bytes(mem.used)} (${pct(mem.used / mem.total.toFloat())})")
            item("Low-memory threshold", bytes(mem.threshold))
            item("Low memory now", mem.low)
            item("Heap class (default)", "${am.memoryClass} MB", "ActivityManager.getMemoryClass()")
            item("Heap class (large)", "${am.largeMemoryClass} MB", "ActivityManager.getLargeMemoryClass()")
            item("Low-RAM device", am.isLowRamDevice)
        }
        group("CPU & runtime") {
            item("Processors", Runtime.getRuntime().availableProcessors())
            item("SoC", if (Build.VERSION.SDK_INT >= 31) "${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}" else Build.HARDWARE)
            item("Heap max (this app)", bytes(Runtime.getRuntime().maxMemory()))
            item("Heap used (this app)", bytes(mem.appHeap))
            item("Java VM", System.getProperty("java.vm.version"))
        }
        group("Time", actions = SysActions.date(context)) {
            item("Uptime (incl. sleep)", duration(SystemClock.elapsedRealtime()), "SystemClock.elapsedRealtime()")
            item("Uptime (awake)", duration(SystemClock.uptimeMillis()), "SystemClock.uptimeMillis()")
            item("Time zone", TimeZone.getDefault().id)
            item("UTC offset", "${TimeZone.getDefault().rawOffset / 3_600_000.0} h")
            item("24-hour clock", DateFormat.is24HourFormat(context))
            item("Epoch ms", System.currentTimeMillis())
        }
        group("Locale", actions = SysActions.locale(context)) {
            val l = Locale.getDefault()
            item("Locale", l.toLanguageTag())
            item("Display name", l.displayName)
            item("Country", l.country)
            item("Locales", cfg.locales.toLanguageTags())
            item("Layout direction", if (cfg.layoutDirection == 1) "RTL" else "LTR")
        }
        group("Power", actions = SysActions.batterySaver(context) + SysActions.batteryUsage(context)) {
            item("Power save mode", pm.isPowerSaveMode, actions = SysActions.batterySaver(context))
            item("Device idle (doze)", pm.isDeviceIdleMode)
            item("Interactive", pm.isInteractive)
            if (Build.VERSION.SDK_INT >= 29) item("Thermal status", constName(intConstants(PowerManager::class.java, "THERMAL_STATUS_"), pm.currentThermalStatus))
            item("Ignoring battery optimizations", pm.isIgnoringBatteryOptimizations(context.packageName), actions = SysActions.batteryOptimization(context))
        }
        group("Graphics") {
            item("OpenGL ES", am.deviceConfigurationInfo.glEsVersion)
            val features = context.packageManager.systemAvailableFeatures
            features.firstOrNull { it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION }?.let {
                item("Vulkan", "${it.version shr 22}.${(it.version shr 12) and 0x3ff}.${it.version and 0xfff}")
            }
            item("Wide color gamut", cfg.isScreenWideColorGamut)
            item("HDR", cfg.isScreenHdr)
        }
        group("Configuration", actions = SysActions.display(context)) {
            item("Night mode", if (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES) "dark" else "light")
            item("Orientation", if (cfg.orientation == Configuration.ORIENTATION_LANDSCAPE) "landscape" else "portrait")
            item("Smallest width", "${cfg.smallestScreenWidthDp} dp")
            item("Window size", "${cfg.screenWidthDp} × ${cfg.screenHeightDp} dp")
            item("Density", "${cfg.densityDpi} dpi")
            item("Font scale", cfg.fontScale, actions = SysActions.display(context))
            item("Touchscreen", if (cfg.touchscreen == Configuration.TOUCHSCREEN_FINGER) "finger" else "none/stylus")
            item("Keyboard", when (cfg.keyboard) { Configuration.KEYBOARD_QWERTY -> "qwerty"; Configuration.KEYBOARD_12KEY -> "12-key"; else -> "none" }, actions = SysActions.keyboard(context))
        }
        group("Security & accessibility") {
            val km = context.getSystemService(KeyguardManager::class.java)
            item("Device secure (lock set)", km.isDeviceSecure, actions = SysActions.security(context))
            item("Android ID", Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID), "Per app-signing-key ID")
            val acc = context.getSystemService(AccessibilityManager::class.java)
            item("Accessibility on", acc.isEnabled, actions = SysActions.accessibility(context))
            item("Touch exploration", acc.isTouchExplorationEnabled, actions = SysActions.accessibility(context))
        }
    }
}

/** Runs `getprop` and groups keys by their first segment (ro, persist, sys, vendor, ...). */
fun systemProperties(): List<InfoNode> {
    val re = Regex("""^\[(.+?)]: \[(.*)]$""")
    val lines = runCatching {
        ProcessBuilder("getprop").redirectErrorStream(true).start().inputStream.bufferedReader().readLines()
    }.getOrElse { return listOf(InfoNode("getprop failed", it.toString())) }
    return lines.mapNotNull { re.find(it)?.destructured }
        .groupBy({ it.component1().substringBefore('.') }, { InfoNode(it.component1(), it.component2()) })
        .toSortedMap()
        .map { (prefix, rows) -> InfoNode(prefix, children = rows.sortedBy { it.label }, badge = rows.size.toString()) }
}

@Suppress("DEPRECATION")
fun displayInfo(context: Context): List<InfoNode> {
    val dm = context.getSystemService(DisplayManager::class.java)
    val wm = context.getSystemService(WindowManager::class.java)
    val res = context.resources.displayMetrics
    return info {
        group("Window", actions = SysActions.display(context)) {
            if (Build.VERSION.SDK_INT >= 30) {
                val b = wm.currentWindowMetrics.bounds
                item("Current window", "${b.width()} × ${b.height()} px")
                item("Current window (dp)", "${(b.width() / res.density).toInt()} × ${(b.height() / res.density).toInt()} dp")
                val mb = wm.maximumWindowMetrics.bounds
                item("Maximum window", "${mb.width()} × ${mb.height()} px")
            }
            item("Density", "${res.density} (${res.densityDpi} dpi)")
            item("Scaled density", res.scaledDensity)
            item("Physical dpi (x, y)", "${f1(res.xdpi)}, ${f1(res.ydpi)}")
        }
        dm.displays.forEach { d ->
            group("Display ${d.displayId}: ${d.name}", actions = if (d.displayId == Display.DEFAULT_DISPLAY) SysActions.display(context) else SysActions.cast(context)) {
                val m = android.util.DisplayMetrics().also { d.getRealMetrics(it) }
                item("Real size", "${m.widthPixels} × ${m.heightPixels} px")
                val inches = sqrt((m.widthPixels / m.xdpi).let { it * it } + (m.heightPixels / m.ydpi).let { it * it })
                item("Diagonal (approx)", "${f1(inches)} in")
                item("Refresh rate", "${f1(d.refreshRate)} Hz", actions = SysActions.display(context))
                item("Rotation", "${d.rotation * 90}°")
                item("State", when (d.state) { Display.STATE_ON -> "on"; Display.STATE_OFF -> "off"; Display.STATE_DOZE -> "doze"; else -> d.state.toString() })
                item("HDR types", d.hdrCapabilities?.supportedHdrTypes?.map { t -> when (t) { 1 -> "Dolby Vision"; 2 -> "HDR10"; 3 -> "HLG"; 4 -> "HDR10+"; else -> t.toString() } })
                if (Build.VERSION.SDK_INT >= 26) item("Wide color gamut", d.isWideColorGamut)
                if (Build.VERSION.SDK_INT >= 29) d.cutout?.let { c -> item("Cutout insets", "L${c.safeInsetLeft} T${c.safeInsetTop} R${c.safeInsetRight} B${c.safeInsetBottom}") }
                group("Modes") {
                    d.supportedModes.forEach { md -> item("Mode ${md.modeId}", "${md.physicalWidth}×${md.physicalHeight} @ ${f1(md.refreshRate)} Hz") }
                }
            }
        }
    }
}

fun featureInfo(context: Context): List<InfoNode> {
    val all = context.packageManager.systemAvailableFeatures.filter { it.name != null }.sortedBy { it.name }
    fun row(f: android.content.pm.FeatureInfo) = InfoNode(f.name, if (f.version != 0) "v${f.version}" else "✓", actions = SysActions.forFeature(context, f.name))
    return info {
        group("Hardware") { all.filter { it.name.startsWith("android.hardware.") }.forEach { add(row(it)) } }
        group("Software") { all.filter { it.name.startsWith("android.software.") }.forEach { add(row(it)) } }
        group("Vendor & other") { all.filter { !it.name.startsWith("android.hardware.") && !it.name.startsWith("android.software.") }.forEach { add(row(it)) } }
    }
}

/** Readable Settings.Global / System / Secure values, found via their public key constants. */
fun settingsInfo(context: Context): List<InfoNode> {
    val cr = context.contentResolver
    fun table(cls: Class<*>, read: (String) -> String?): List<InfoNode> =
        cls.fields.filter { Modifier.isStatic(it.modifiers) && it.type == String::class.java }
            .mapNotNull { f ->
                val key = runCatching { f.get(null) as String }.getOrNull() ?: return@mapNotNull null
                if (key.startsWith("content:") || key.contains('/')) return@mapNotNull null
                val v = runCatching { read(key) }.getOrNull() ?: return@mapNotNull null
                InfoNode(key, v, "Settings.${cls.simpleName}.${f.name}", actions = SysActions.forSettingKey(context, key))
            }.distinctBy { it.label }.sortedBy { it.label }
    return listOf(
        InfoNode("Global", children = table(Settings.Global::class.java) { Settings.Global.getString(cr, it) }),
        InfoNode("System", children = table(Settings.System::class.java) { Settings.System.getString(cr, it) }),
        InfoNode("Secure", children = table(Settings.Secure::class.java) { Settings.Secure.getString(cr, it) }),
    ).map { it.copy(badge = it.children.size.toString()) }
}
