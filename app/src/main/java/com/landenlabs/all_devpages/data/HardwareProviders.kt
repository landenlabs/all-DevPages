package com.landenlabs.all_devpages.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.view.InputDevice
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.info
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map as mapFlow

private val sensorTypeNames by lazy { intConstants(Sensor::class.java, "TYPE_") }

fun sensorTypeName(s: Sensor) = sensorTypeNames[s.type]?.lowercase()?.replace('_', ' ') ?: s.stringType

fun sensorsInfo(context: Context): List<InfoNode> {
    val sm = context.getSystemService(SensorManager::class.java)
    val list = sm.getSensorList(Sensor.TYPE_ALL)
    val reporting = mapOf(0 to "continuous", 1 to "on change", 2 to "one shot", 3 to "special trigger")
    fun node(s: Sensor) = InfoNode(s.name, sensorTypeName(s), children = info {
        item("Type", "${s.type} · ${s.stringType}")
        item("Vendor", s.vendor)
        item("Version", s.version)
        item("Max range", s.maximumRange)
        item("Resolution", s.resolution)
        item("Power", "${s.power} mA")
        item("Min delay", "${s.minDelay} µs" + if (s.minDelay > 0) " (${1_000_000 / s.minDelay} Hz max)" else "")
        item("Max delay", "${s.maxDelay} µs")
        item("Reporting", reporting[s.reportingMode] ?: s.reportingMode.toString())
        item("Wake-up", s.isWakeUpSensor)
        item("Dynamic", s.isDynamicSensor)
        item("FIFO reserved / max", "${s.fifoReservedEventCount} / ${s.fifoMaxEventCount}")
        if (Build.VERSION.SDK_INT >= 31) item("Id", s.id)
    })
    val (wake, normal) = list.partition { it.isWakeUpSensor }
    return info {
        group("Sensors") { normal.sortedBy { it.type }.forEach { add(node(it)) } }
        if (wake.isNotEmpty()) group("Wake-up sensors") { wake.sortedBy { it.type }.forEach { add(node(it)) } }
        group("Summary") {
            item("Total", list.size)
            item("Dynamic sensor discovery", sm.isDynamicSensorDiscoverySupported)
            list.groupBy { it.vendor }.forEach { (v, s) -> item("Vendor $v", "${s.size} sensors") }
        }
    }
}

private val batteryStatus = mapOf(1 to "unknown", 2 to "charging", 3 to "discharging", 4 to "not charging", 5 to "full")
// Public BatteryManager codes are 1-7; newer health HALs (e.g. Pixel) also report 11 and 12.
private val batteryHealth = mapOf(
    1 to "unknown", 2 to "good", 3 to "overheat", 4 to "dead", 5 to "over voltage",
    6 to "failure", 7 to "cold", 11 to "not available", 12 to "inconsistent",
)
private val batteryPlug = mapOf(0 to "unplugged", 1 to "AC", 2 to "USB", 4 to "wireless", 8 to "dock")

fun batteryInfo(context: Context): Flow<List<InfoNode>> = batteryFlow(context).mapFlow { b ->
    val bm = context.getSystemService(BatteryManager::class.java)
    info {
        group("State", actions = SysActions.batteryUsage(context) + SysActions.batterySaver(context)) {
            item("Level", pct(b.level), actions = SysActions.batteryUsage(context))
            item("Status", batteryStatus[b.status] ?: b.status.toString())
            item("Plugged", batteryPlug[b.plugged] ?: b.plugged.toString())
            item("Health", constName(batteryHealth, b.health))
            item("Charging", bm.isCharging)
            if (Build.VERSION.SDK_INT >= 28) bm.computeChargeTimeRemaining().takeIf { it > 0 }?.let { item("Time to full", duration(it)) }
        }
        group("Electrical") {
            item("Temperature", "${f1(b.tempC)} °C")
            item("Voltage", "${b.voltageMv} mV")
            item("Current now", "${b.currentUa / 1000} mA", "BATTERY_PROPERTY_CURRENT_NOW (negative = discharging on most devices)")
            item("Charge counter", "${b.chargeCounterUah / 1000} mAh")
            safe("Current average") { "${bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE) / 1000} mA" }
            safe("Energy counter") { bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_ENERGY_COUNTER).let { if (it == Long.MIN_VALUE) "n/a" else "$it nWh" } }
        }
        group("Battery") {
            item("Technology", b.technology)
            b.cycleCount?.let { item("Cycle count", it) }
        }
    }
}

fun locationInfo(context: Context): List<InfoNode> {
    val lm = context.getSystemService(LocationManager::class.java)
    return info {
        group("Location", actions = SysActions.location(context)) {
            if (Build.VERSION.SDK_INT >= 28) item("Location enabled", lm.isLocationEnabled, actions = SysActions.location(context))
            if (Build.VERSION.SDK_INT >= 28) item("GNSS hardware", lm.gnssHardwareModelName)
            if (Build.VERSION.SDK_INT >= 28) item("GNSS hardware year", lm.gnssYearOfHardware)
            if (Build.VERSION.SDK_INT >= 30) item("GNSS capabilities", lm.gnssCapabilities.toString())
        }
        group("Providers", actions = SysActions.location(context)) {
            lm.allProviders.forEach { p ->
                item(p, if (lm.isProviderEnabled(p)) "enabled" else "disabled", actions = SysActions.location(context))
            }
        }
    }
}

fun cameraInfo(context: Context): List<InfoNode> {
    val cm = context.getSystemService(CameraManager::class.java)
    val levels = mapOf(0 to "LIMITED", 1 to "FULL", 2 to "LEGACY", 3 to "LEVEL_3", 4 to "EXTERNAL")
    val caps = intConstants(CameraCharacteristics::class.java, "REQUEST_AVAILABLE_CAPABILITIES_")
    return cm.cameraIdList.map { id ->
        val c = cm.getCameraCharacteristics(id)
        val facing = when (c.get(CameraCharacteristics.LENS_FACING)) { 0 -> "front"; 1 -> "back"; 2 -> "external"; else -> "?" }
        InfoNode("Camera $id", facing, children = info {
            item("Facing", facing)
            item("Hardware level", levels[c.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)])
            item("Flash", c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))
            item("Sensor orientation", "${c.get(CameraCharacteristics.SENSOR_ORIENTATION)}°")
            item("Pixel array", c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE))
            c.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE)?.let { item("Megapixels", f1(it.width * it.height / 1e6f)) }
            item("Physical sensor size", c.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)?.let { "${f2(it.width)} × ${f2(it.height)} mm" })
            item("Focal lengths", c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)?.joinToString { "${f2(it)} mm" })
            item("Apertures", c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)?.joinToString { "f/${f1(it)}" })
            item("Max digital zoom", c.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM))
            item("FPS ranges", c.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)?.joinToString())
            item("Optical stabilization", c.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)?.any { it == 1 })
            group("Capabilities") {
                c.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.forEach { item(caps[it] ?: it.toString(), "✓") }
            }
            c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(android.graphics.ImageFormat.JPEG)?.let { sizes ->
                group("JPEG output sizes") { sizes.sortedByDescending { it.width * it.height }.forEach { s -> item("${s.width} × ${s.height}", f1(s.width * s.height / 1e6f) + " MP") } }
            }
            if (Build.VERSION.SDK_INT >= 28) c.physicalCameraIds.takeIf { it.isNotEmpty() }?.let { item("Physical cameras", it.toList()) }
        })
    }.ifEmpty { listOf(InfoNode("No cameras", "none reported")) }
}

private val audioDeviceTypes by lazy { intConstants(AudioDeviceInfo::class.java, "TYPE_") }

fun audioInfo(context: Context): List<InfoNode> {
    val am = context.getSystemService(AudioManager::class.java)
    fun device(d: AudioDeviceInfo) = InfoNode(
        "${audioDeviceTypes[d.type]?.lowercase()?.replace('_', ' ') ?: d.type}", d.productName.toString(),
        children = info {
            item("Id", d.id)
            item("Sample rates", d.sampleRates.takeIf { it.isNotEmpty() } ?: "any")
            item("Channel counts", d.channelCounts.takeIf { it.isNotEmpty() } ?: "any")
            item("Encodings", d.encodings.takeIf { it.isNotEmpty() } ?: "any")
            if (Build.VERSION.SDK_INT >= 28) item("Address", d.address.ifEmpty { "—" })
        })
    val streams = listOf("Voice call" to AudioManager.STREAM_VOICE_CALL, "Ring" to AudioManager.STREAM_RING, "Music" to AudioManager.STREAM_MUSIC,
        "Alarm" to AudioManager.STREAM_ALARM, "Notification" to AudioManager.STREAM_NOTIFICATION, "System" to AudioManager.STREAM_SYSTEM)
    return info {
        group("State", actions = SysActions.sound(context)) {
            item("Mode", when (am.mode) { 0 -> "normal"; 1 -> "ringtone"; 2 -> "in call"; 3 -> "in communication"; else -> am.mode.toString() })
            item("Ringer", when (am.ringerMode) { 0 -> "silent"; 1 -> "vibrate"; else -> "normal" }, actions = SysActions.sound(context))
            item("Music active", am.isMusicActive)
            item("Microphone muted", am.isMicrophoneMute)
            item("Output sample rate", am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE))
            item("Output frames / buffer", am.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER))
            item("Low latency", context.packageManager.hasSystemFeature("android.hardware.audio.low_latency"))
            item("Pro audio", context.packageManager.hasSystemFeature("android.hardware.audio.pro"))
        }
        group("Volumes", actions = SysActions.sound(context)) { streams.forEach { (n, s) -> item(n, "${am.getStreamVolume(s)} / ${am.getStreamMaxVolume(s)}", actions = SysActions.sound(context)) } }
        group("Output devices") { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).forEach { add(device(it)) } }
        group("Input devices") { am.getDevices(AudioManager.GET_DEVICES_INPUTS).forEach { add(device(it)) } }
    }
}

fun inputInfo(context: Context): List<InfoNode> {
    val sources = intConstants(InputDevice::class.java, "SOURCE_").filterValues { it != "ANY" && it != "UNKNOWN" && !it.startsWith("CLASS_") }
    return InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }.map { d ->
        val acts = if (d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC && !d.isVirtual) SysActions.hardKeyboard(context) else emptyList()
        InfoNode(d.name, if (d.isVirtual) "virtual" else "id ${d.id}", actions = acts, children = info {
            item("Descriptor", d.descriptor)
            item("Vendor / product", "0x%04x / 0x%04x".format(d.vendorId, d.productId))
            item("Sources", sources.filter { (bits, _) -> bits != 0 && d.sources and bits == bits }.values.sorted())
            item("Keyboard", when (d.keyboardType) { 1 -> "non-alphabetic"; 2 -> "alphabetic"; else -> "none" })
            if (Build.VERSION.SDK_INT >= 29) item("External", d.isExternal)
            item("Has vibrator", d.vibrator.hasVibrator())
            if (d.motionRanges.isNotEmpty()) group("Motion ranges") {
                d.motionRanges.forEach { r -> item(android.view.MotionEvent.axisToString(r.axis), "${f1(r.min)} … ${f1(r.max)}") }
            }
        })
    }
}
