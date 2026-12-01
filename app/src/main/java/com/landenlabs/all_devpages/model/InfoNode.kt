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
    /** Alternate compact values keyed by choice name (see InfoContent.valueChoices). */
    val alt: Map<String, String> = emptyMap(),
    /** Numeric sort keys keyed by choice name (see InfoContent.sortChoices). */
    val sort: Map<String, Long> = emptyMap(),
    /** Things the user can do with this row; the first one runs on long-press. */
    val actions: List<NodeAction> = emptyList(),
    /** Package whose launcher icon is drawn before the label (loaded lazily by the UI). */
    val iconPkg: String? = null,
    /** Identity for multi-select (e.g. package name); null = row can't be selected. */
    val selectKey: String? = null,
) {
    val hasChildren: Boolean get() = children.isNotEmpty()
}

enum class ActionKind { APP_INFO, LAUNCH_APP, SETTINGS, URL }

/** A row action, kept as plain data (resolved to an Intent by the UI). */
data class NodeAction(val label: String, val kind: ActionKind, val target: String, val pkg: String? = null)

/** Small DSL so providers read like a table of contents. */
class InfoBuilder {
    val nodes = mutableListOf<InfoNode>()

    fun item(label: String, value: Any?, detail: String? = null, actions: List<NodeAction> = emptyList()) {
        nodes += InfoNode(label, value.toDisplay(), detail, actions = actions)
    }

    /** Adds a row whose value comes from [block]; any exception becomes the row value. */
    fun safe(label: String, detail: String? = null, actions: List<NodeAction> = emptyList(), block: () -> Any?) {
        item(label, runCatching(block).getOrElse { "⚠ ${it.javaClass.simpleName}" }, detail, actions)
    }

    fun group(label: String, value: Any? = null, detail: String? = null, actions: List<NodeAction> = emptyList(), block: InfoBuilder.() -> Unit) {
        val kids = InfoBuilder().apply(block).nodes
        nodes += InfoNode(label, value?.toDisplay(), detail, kids, badge = kids.size.toString(), actions = actions)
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

/** Swaps each node's value for its [choice] alternate, when it has one. */
fun List<InfoNode>.withValueChoice(choice: String?): List<InfoNode> =
    if (choice == null) this else map { n -> n.copy(value = n.alt[choice] ?: n.value, children = n.children.withValueChoice(choice)) }

/** Sort choice that orders rows by label instead of a [InfoNode.sort] key. */
const val SORT_NAME = "Name"

/**
 * Re-orders every list whose rows have sort keys: by label for [SORT_NAME], else by
 * [InfoNode.sort] value, largest / newest first. Rows without keys (notes such as
 * "Usage access not granted") stay on top in their order. null = keep the provider's order.
 */
fun List<InfoNode>.withSortChoice(choice: String?): List<InfoNode> {
    if (choice == null) return this
    val kids = map { n -> if (n.hasChildren) n.copy(children = n.children.withSortChoice(choice)) else n }
    if (kids.none { it.sort.isNotEmpty() }) return kids
    val (keyed, plain) = kids.partition { it.sort.isNotEmpty() }
    return plain + if (choice == SORT_NAME) keyed.sortedBy { it.label.lowercase() }
    else keyed.sortedWith(compareByDescending<InfoNode> { it.sort[choice] ?: Long.MIN_VALUE }.thenBy { it.label.lowercase() })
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
