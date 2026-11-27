package com.landenlabs.all_devpages.data

import java.util.Locale

fun bytes(v: Long): String {
    if (v < 0) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var x = v.toDouble(); var u = 0
    while (x >= 1024 && u < units.lastIndex) { x /= 1024; u++ }
    return if (u == 0) "$v B" else String.format(Locale.US, "%.1f %s", x, units[u])
}

fun rate(bytesPerSec: Double): String = bytes(bytesPerSec.toLong()) + "/s"

fun duration(ms: Long): String {
    val s = ms / 1000
    val d = s / 86400; val h = (s % 86400) / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return when {
        d > 0 -> "${d}d ${h}h ${m}m"
        h > 0 -> "${h}h ${m}m ${sec}s"
        else -> "${m}m ${sec}s"
    }
}

fun f1(v: Float) = String.format(Locale.US, "%.1f", v)
fun f2(v: Float) = String.format(Locale.US, "%.2f", v)
fun f3(v: Float) = String.format(Locale.US, "%.3f", v)
fun pct(v: Float) = String.format(Locale.US, "%.0f%%", v * 100)

/** "camelCase_or_SNAKE" constant names to "Title case" when needed. */
fun constName(map: Map<Int, String>, v: Int) = map[v] ?: "unknown ($v)"

/** Builds value -> NAME from public static int constants with [prefix] on [cls]. */
fun intConstants(cls: Class<*>, prefix: String): Map<Int, String> =
    cls.fields.filter { it.name.startsWith(prefix) && it.type == Int::class.javaPrimitiveType && java.lang.reflect.Modifier.isStatic(it.modifiers) }
        .mapNotNull { f -> runCatching { f.getInt(null) to f.name.removePrefix(prefix) }.getOrNull() }
        .toMap()
