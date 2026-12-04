package com.landenlabs.all_devpages.pages

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import com.landenlabs.all_devpages.data.SysActions
import com.landenlabs.all_devpages.data.attributesInfo
import com.landenlabs.all_devpages.data.audioInfo
import com.landenlabs.all_devpages.data.batteryInfo
import com.landenlabs.all_devpages.data.buildInfo
import com.landenlabs.all_devpages.data.bytes
import com.landenlabs.all_devpages.data.cameraInfo
import com.landenlabs.all_devpages.data.connectivityInfo
import com.landenlabs.all_devpages.data.dimensionsInfo
import com.landenlabs.all_devpages.data.displayInfo
import com.landenlabs.all_devpages.data.featureInfo
import com.landenlabs.all_devpages.data.inputInfo
import com.landenlabs.all_devpages.data.interfacesInfo
import com.landenlabs.all_devpages.data.locationInfo
import com.landenlabs.all_devpages.data.PACKAGE_SORT_CHOICES
import com.landenlabs.all_devpages.data.PACKAGE_VALUE_CHOICES
import com.landenlabs.all_devpages.data.packagesInfo
import com.landenlabs.all_devpages.data.processInfo
import com.landenlabs.all_devpages.data.rate
import com.landenlabs.all_devpages.data.sensorsInfo
import com.landenlabs.all_devpages.data.settingsInfo
import com.landenlabs.all_devpages.data.storageInfo
import com.landenlabs.all_devpages.data.systemInfo
import com.landenlabs.all_devpages.data.systemProperties
import com.landenlabs.all_devpages.data.trafficFlow
import com.landenlabs.all_devpages.model.CustomContent
import com.landenlabs.all_devpages.model.InfoContent
import com.landenlabs.all_devpages.model.PageSpec
import com.landenlabs.all_devpages.model.Section
import com.landenlabs.all_devpages.model.info
import com.landenlabs.all_devpages.model.staticSource
import kotlinx.coroutines.flow.map

/**
 * The page registry. Adding a page = one entry here. It then shows up in its section,
 * the global search index (data pages), and can be pinned to Home.
 */
object Pages {
    val all: List<PageSpec> = listOf(
        // ---- Device
        PageSpec("build", Section.DEVICE, "Build", "android.os.Build fields, version, ABIs", Icons.Rounded.Build,
            InfoContent(staticSource { buildInfo(it) })),
        PageSpec("system", Section.DEVICE, "System", "Memory, CPU, power, locale, configuration", Icons.Rounded.Computer,
            InfoContent(staticSource { systemInfo(it) })),
        PageSpec("props", Section.DEVICE, "Properties", "System properties (getprop)", Icons.Rounded.Tune,
            InfoContent(staticSource { systemProperties() }, startCollapsed = true)),
        PageSpec("display", Section.DEVICE, "Display", "Screens, density, refresh rates, HDR", Icons.Rounded.Fullscreen,
            InfoContent(staticSource { displayInfo(it) })),
        PageSpec("features", Section.DEVICE, "Features", "Hardware and software feature flags", Icons.Rounded.Checklist,
            InfoContent(staticSource { featureInfo(it) })),
        PageSpec("settings", Section.DEVICE, "Settings", "Readable Global, System and Secure settings", Icons.Rounded.Settings,
            InfoContent(staticSource { settingsInfo(it) }, startCollapsed = true)),

        // ---- Hardware
        PageSpec("sensors", Section.HARDWARE, "Sensors", "Every sensor with range, rate and power", Icons.Rounded.Sensors,
            InfoContent(staticSource { sensorsInfo(it) })),
        PageSpec("battery", Section.HARDWARE, "Battery", "Level, health, temperature, current", Icons.Rounded.BatteryStd,
            InfoContent({ batteryInfo(it) }, live = true, header = { BatteryHeader() })),
        PageSpec("location", Section.HARDWARE, "Location", "Providers and GNSS hardware", Icons.Rounded.LocationOn,
            InfoContent(staticSource { locationInfo(it) })),
        PageSpec("camera", Section.HARDWARE, "Camera", "Lenses, sensors, capabilities, flashlight", Icons.Rounded.CameraAlt,
            InfoContent(staticSource { cameraInfo(it) }, header = { TorchHeader() })),
        PageSpec("audio", Section.HARDWARE, "Audio", "Volumes, devices, sample rates", Icons.Rounded.VolumeUp,
            InfoContent(staticSource { audioInfo(it) })),
        PageSpec("input", Section.HARDWARE, "Input devices", "Touchscreens, keys, styluses", Icons.Rounded.Keyboard,
            InfoContent(staticSource { inputInfo(it) })),

        // ---- Network
        PageSpec("connectivity", Section.NETWORK, "Connectivity", "Active network, capabilities, Wi-Fi", Icons.Rounded.Wifi,
            InfoContent(staticSource { connectivityInfo(it) })),
        PageSpec("interfaces", Section.NETWORK, "Interfaces", "Network interfaces and addresses", Icons.Rounded.SettingsEthernet,
            InfoContent(staticSource { interfacesInfo(it) })),
        PageSpec("traffic", Section.NETWORK, "Traffic", "Live bytes and rates (TrafficStats)", Icons.Rounded.DataUsage,
            InfoContent({ ctx -> trafficFlow(1000).map { t ->
                info {
                    group("Rates", actions = SysActions.dataUsage(ctx)) { item("Receive", rate(t.rxRate)); item("Transmit", rate(t.txRate)) }
                    group("Since boot", actions = SysActions.dataUsage(ctx)) {
                        item("Total received", bytes(t.rxBytes)); item("Total sent", bytes(t.txBytes))
                        item("Mobile received", bytes(t.mobileRx)); item("Mobile sent", bytes(t.mobileTx))
                    }
                    group("This app", actions = listOf(SysActions.appInfo(ctx.packageName))) { item("Received", bytes(t.appRx)); item("Sent", bytes(t.appTx)) }
                }
            } }, live = true, header = { TrafficHeader() })),

        // ---- Apps & storage
        PageSpec("packages", Section.APPS, "Packages", "Installed, running, default apps, cache, libraries", Icons.Rounded.Apps,
            InfoContent(staticSource { packagesInfo(it) }, valueChoices = PACKAGE_VALUE_CHOICES, sortChoices = PACKAGE_SORT_CHOICES, startCollapsed = true,
                selections = com.landenlabs.all_devpages.flavor.Flavor.packageSelections,
                note = "Long-press an app (or use ⋮) for App info: force stop, uninstall, permissions, storage. " +
                    "Running, last-used and cache sizes need Usage access for apps other than this one." +
                    (if (com.landenlabs.all_devpages.flavor.Flavor.PRO) " Pro: tap the uninstall or stop icon at the top to pick apps and uninstall or force stop them as a batch." else ""))),
        PageSpec("process", Section.APPS, "This process", "PID, memory, limits, exit reasons", Icons.Rounded.Memory,
            InfoContent(staticSource { processInfo(it) },
                note = "Android 7+ hides other apps' processes, so only this app's process is shown.")),
        PageSpec("storage", Section.APPS, "Storage", "Partitions, volumes, app directories", Icons.Rounded.Storage,
            InfoContent(staticSource { storageInfo(it) }, header = { StorageHeader() }, pageActions = { SysActions.storageMenu(it) })),
        PageSpec("files", Section.APPS, "Files", "Browse, search, preview and manage files", Icons.Rounded.FolderOpen,
            CustomContent { FilesPage(it) }),

        // ---- Resources
        PageSpec("colors", Section.RESOURCES, "Theme colors", "Material roles and dynamic palettes", Icons.Rounded.ColorLens,
            CustomContent { ThemeColorsPage(it) }),
        PageSpec("fonts", Section.RESOURCES, "Fonts & text", "Families, weights and sizes", Icons.Rounded.TextFields,
            CustomContent { FontsPage(it) }),
        PageSpec("drawables", Section.RESOURCES, "Drawables", "android.R.drawable gallery", Icons.Rounded.Image,
            CustomContent { DrawablesPage(it) }),
        PageSpec("attrs", Section.RESOURCES, "Attributes", "android.R.attr resolved in the theme", Icons.Rounded.Animation,
            InfoContent(staticSource { attributesInfo(it) }, startCollapsed = true)),
        PageSpec("dimens", Section.RESOURCES, "Dimensions", "android.R.dimen, integers, booleans", Icons.Rounded.Straighten,
            InfoContent(staticSource { dimensionsInfo(it) })),

        // ---- Lab
        PageSpec("touch", Section.LAB, "Touch", "Multi-touch traces, pressure, velocity", Icons.Rounded.TouchApp,
            CustomContent { TouchPage(it) }),
        PageSpec("timers", Section.LAB, "Timers", "Clock, stopwatch, countdown", Icons.Rounded.Timer,
            CustomContent { TimersPage(it) }),
        PageSpec("scope", Section.LAB, "Sensor scope", "Live graph of any sensor", Icons.Rounded.ShowChart,
            CustomContent { SensorScopePage(it) }),
        PageSpec("gps", Section.LAB, "GPS tracker", "Fix, satellites and sky plot", Icons.Rounded.GpsFixed,
            CustomContent { GpsPage(it) }),
        PageSpec("vibration", Section.LAB, "Vibration", "One-shot, patterns, primitives", Icons.Rounded.Vibration,
            CustomContent { VibrationPage(it) }),
        PageSpec("monitor", Section.LAB, "Monitor", "Live RAM, heap, network, battery charts", Icons.Rounded.MonitorHeart,
            CustomContent { MonitorPage(it) }),
    )

    private val byId = all.associateBy { it.id }
    fun byId(id: String): PageSpec? = byId[id]
    fun inSection(s: Section): List<PageSpec> = all.filter { it.section == s }
}

