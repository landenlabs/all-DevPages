package com.landenlabs.all_devpages.data

import android.content.Context
import android.util.TypedValue
import com.landenlabs.all_devpages.model.InfoNode
import java.lang.reflect.Modifier

/** (name, id) of every public static int in an android.R inner class. */
fun androidRes(cls: Class<*>): List<Pair<String, Int>> =
    cls.fields.filter { Modifier.isStatic(it.modifiers) && it.type == Int::class.javaPrimitiveType }
        .mapNotNull { f -> runCatching { f.name to f.getInt(null) }.getOrNull() }
        .sortedBy { it.first }

/** android.R.attr values resolved against the current theme, grouped by value type. */
fun attributesInfo(context: Context): List<InfoNode> {
    val tv = TypedValue()
    val res = context.resources
    val groups = linkedMapOf<String, MutableList<InfoNode>>()
    androidRes(android.R.attr::class.java).forEach { (name, id) ->
        if (!context.theme.resolveAttribute(id, tv, true)) { groups.getOrPut("Not set in theme") { mutableListOf() } += InfoNode(name, "—"); return@forEach }
        val (type, value) = when (tv.type) {
            in TypedValue.TYPE_FIRST_COLOR_INT..TypedValue.TYPE_LAST_COLOR_INT -> "Colors" to "#%08X".format(tv.data)
            TypedValue.TYPE_DIMENSION -> "Dimensions" to "${TypedValue.coerceToString(tv.type, tv.data)} (${f1(tv.getDimension(res.displayMetrics))} px)"
            TypedValue.TYPE_FLOAT -> "Numbers" to tv.float.toString()
            TypedValue.TYPE_INT_BOOLEAN -> "Booleans" to (tv.data != 0).toString()
            in TypedValue.TYPE_FIRST_INT..TypedValue.TYPE_LAST_INT -> "Numbers" to tv.data.toString()
            TypedValue.TYPE_STRING -> {
                val s = tv.string?.toString().orEmpty()
                if (s.startsWith("res/")) "References" to (runCatching { res.getResourceName(tv.resourceId) }.getOrNull() ?: s) else "Strings" to s
            }
            TypedValue.TYPE_REFERENCE -> "References" to (runCatching { res.getResourceName(tv.data) }.getOrNull() ?: "0x%08X".format(tv.data))
            else -> "Other" to "type ${tv.type} data 0x%08X".format(tv.data)
        }
        groups.getOrPut(type) { mutableListOf() } += InfoNode(name, value, "android.R.attr.$name (0x%08X)".format(id))
    }
    return groups.map { (k, v) -> InfoNode(k, children = v, badge = v.size.toString()) }
}

fun dimensionsInfo(context: Context): List<InfoNode> {
    val res = context.resources
    val dm = res.displayMetrics
    fun dimen(name: String, id: Int) = runCatching {
        val px = res.getDimension(id)
        InfoNode(name, "${f1(px / dm.density)} dp · ${f1(px)} px")
    }.getOrNull()
    @Suppress("DiscouragedApi")
    val system = listOf("status_bar_height", "navigation_bar_height", "navigation_bar_width", "navigation_bar_height_landscape")
        .mapNotNull { n -> res.getIdentifier(n, "dimen", "android").takeIf { it != 0 }?.let { dimen(n, it) } }
    val ints = androidRes(android.R.integer::class.java).mapNotNull { (n, id) -> runCatching { InfoNode(n, res.getInteger(id).toString()) }.getOrNull() }
    val bools = androidRes(android.R.bool::class.java).mapNotNull { (n, id) -> runCatching { InfoNode(n, res.getBoolean(id).toString()) }.getOrNull() }
    return listOf(
        InfoNode("System bars", children = system),
        InfoNode("android.R.dimen", children = androidRes(android.R.dimen::class.java).mapNotNull { (n, id) -> dimen(n, id) }),
        InfoNode("android.R.integer", children = ints),
        InfoNode("android.R.bool", children = bools),
    ).filter { it.hasChildren }.map { it.copy(badge = it.children.size.toString()) }
}
