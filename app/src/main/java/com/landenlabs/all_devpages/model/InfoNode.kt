package com.landenlabs.all_devpages.model

/**
 * One row of technical data. Every data page is just a list of these; the shared
 * [com.landenlabs.all_devpages.ui.components.InfoTreeScreen] renders, searches and expands them.
 *
 * Top-level nodes with children become section cards; deeper nodes with children become
 * expandable rows.
 */
data class InfoNode(
    val label: String,
    val value: String? = null,
    /** Extra text shown when a row is opened and in the detail sheet (API name, units, raw data). */
    val detail: String? = null,
    val children: List<InfoNode> = emptyList(),
    val badge: String? = null,
) {
    val hasChildren: Boolean get() = children.isNotEmpty()
}

/** Small DSL so providers read like a table of contents. */
class InfoBuilder {
    val nodes = mutableListOf<InfoNode>()

    fun item(label: String, value: Any?, detail: String? = null) {
        nodes += InfoNode(label, value.toDisplay(), detail)
    }

    /** Adds a row whose value comes from [block]; any exception becomes the row value. */
    fun safe(label: String, detail: String? = null, block: () -> Any?) {
        item(label, runCatching(block).getOrElse { "⚠ ${it.javaClass.simpleName}" }, detail)
    }

    fun group(label: String, value: Any? = null, detail: String? = null, block: InfoBuilder.() -> Unit) {
        val kids = InfoBuilder().apply(block).nodes
        nodes += InfoNode(label, value?.toDisplay(), detail, kids, badge = kids.size.toString())
    }

    fun add(node: InfoNode) { nodes += node }
}

fun info(block: InfoBuilder.() -> Unit): List<InfoNode> = InfoBuilder().apply(block).nodes

fun Any?.toDisplay(): String = when (this) {
    null -> "—"
    is Array<*> -> joinToString(", ", "[", "]") { it.toDisplay() }
    is IntArray -> joinToString(", ", "[", "]")
    is LongArray -> joinToString(", ", "[", "]")
    is FloatArray -> joinToString(", ", "[", "]")
    is Collection<*> -> joinToString(", ", "[", "]") { it.toDisplay() }
    is String -> this
    else -> toString()
}

/** Renders a tree as indented text for Copy / Share. */
fun List<InfoNode>.toShareText(title: String): String = buildString {
    appendLine(title)
    fun walk(nodes: List<InfoNode>, depth: Int) {
        nodes.forEach { n ->
            append("  ".repeat(depth)).append(n.label)
            if (n.value != null) append(": ").append(n.value)
            appendLine()
            walk(n.children, depth + 1)
        }
    }
    walk(this@toShareText, 1)
}
