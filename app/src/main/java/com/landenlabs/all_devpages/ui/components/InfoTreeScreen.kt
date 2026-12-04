package com.landenlabs.all_devpages.ui.components

import com.landenlabs.all_devpages.ui.theme.nestedCardColor
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close

import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.state.ToggleableState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.landenlabs.all_devpages.model.InfoContent
import com.landenlabs.all_devpages.model.ActionKind
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.NodeAction
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.model.RowSelection
import com.landenlabs.all_devpages.model.toShareText
import com.landenlabs.all_devpages.model.withSortChoice
import com.landenlabs.all_devpages.model.withValueChoice
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------
// Flattening: tree + expand state + search -> list of rows for a LazyColumn.
// ---------------------------------------------------------------------------------------------

internal data class FlatRow(
    val key: String,
    val node: InfoNode,
    val depth: Int,
    val header: Boolean,
    val expandable: Boolean,
    val expanded: Boolean,
    val selfMatch: Boolean,
    /** Matches inside this node's subtree (for header badges). */
    val subtreeMatches: Int,
    val first: Boolean = false,
    val last: Boolean = false,
    val path: String,
)

/** Groups consecutive loose top-level leaves into a headerless card. */
internal fun normalize(nodes: List<InfoNode>): List<InfoNode> {
    val out = mutableListOf<InfoNode>()
    val loose = mutableListOf<InfoNode>()
    fun flush() { if (loose.isNotEmpty()) { out += InfoNode("", children = loose.toList()); loose.clear() } }
    nodes.forEach { if (it.hasChildren) { flush(); out += it } else loose += it }
    flush()
    return out
}

private fun InfoNode.selfMatches(m: TextMatcher?) = m != null && (m.matches(label) || m.matches(value))
private fun InfoNode.countMatches(m: TextMatcher?): Int =
    if (m == null) 0 else (if (selfMatches(m)) 1 else 0) + children.sumOf { it.countMatches(m) }

internal fun flatten(
    sections: List<InfoNode>,
    expandedOverride: Map<String, Boolean>,
    startCollapsed: Boolean,
    matcher: TextMatcher?,
    filter: Boolean,
): List<FlatRow> {
    val out = mutableListOf<FlatRow>()
    sections.forEachIndexed { si, section ->
        val sKey = "$si"
        val sMatches = section.countMatches(matcher)
        if (filter && matcher != null && sMatches == 0) return@forEachIndexed
        val headerless = section.label.isEmpty()
        val expanded = headerless || (if (matcher != null && sMatches > 0) true else expandedOverride[sKey] ?: !startCollapsed)
        val start = out.size
        if (!headerless) out += FlatRow(sKey, section, 0, true, true, expanded, section.selfMatches(matcher), sMatches, path = section.label)

        fun walk(nodes: List<InfoNode>, parentKey: String, depth: Int, ancestorMatched: Boolean, parentPath: String) {
            nodes.forEachIndexed { i, n ->
                val key = "$parentKey/$i"
                val self = n.selfMatches(matcher)
                val sub = n.countMatches(matcher)
                if (filter && matcher != null && !ancestorMatched && sub == 0) return@forEachIndexed
                val exp = n.hasChildren && (if (matcher != null && sub - (if (self) 1 else 0) > 0) true else expandedOverride[key] ?: false)
                val path = if (parentPath.isEmpty()) n.label else "$parentPath › ${n.label}"
                out += FlatRow(key, n, depth, false, n.hasChildren, exp, self, sub, path = path)
                if (exp) walk(n.children, key, depth + 1, ancestorMatched || self, path)
            }
        }
        if (expanded) walk(section.children, sKey, 0, section.selfMatches(matcher), section.label)
        if (out.size > start) {
            out[start] = out[start].copy(first = true)
            out[out.size - 1] = out[out.size - 1].copy(last = true)
        }
    }
    return out
}

private fun allGroupKeys(sections: List<InfoNode>): List<String> {
    val keys = mutableListOf<String>()
    fun walk(nodes: List<InfoNode>, parent: String) {
        nodes.forEachIndexed { i, n -> val k = "$parent/$i"; if (n.hasChildren) { keys += k; walk(n.children, k) } }
    }
    sections.forEachIndexed { i, s -> keys += "$i"; walk(s.children, "$i") }
    return keys
}

// ---------------------------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------------------------

/**
 * Generic page for any [InfoContent]: loads (or streams) the tree, shows section cards and
 * expandable rows, page search with highlight / auto-expand / filter, copy, share and details.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoTreeScreen(host: PageHost, content: InfoContent) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    val search = rememberSearchState(host.initialQuery)

    var nodes by remember { mutableStateOf<List<InfoNode>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    val overrides = remember { mutableStateMapOf<String, Boolean>() }
    val opened = remember { mutableStateMapOf<String, Boolean>() }
    // Multi-select (pages with InfoContent.selections): the action being picked for, keys in
    // pick order, and the running batch.
    var active by remember { mutableStateOf<RowSelection?>(null) }
    val selecting = active != null
    val selected = remember { mutableStateListOf<String>() }
    var batch by remember { mutableStateOf<List<String>?>(null) }
    val pageActions = remember { content.pageActions(context) }

    LaunchedEffect(refresh, paused) {
        if (paused) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runCatching { content.source(context).collect { nodes = normalize(it); error = null } }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) error = it.toString() }
        }
    }

    val prefs = remember { context.getSharedPreferences("devpages", android.content.Context.MODE_PRIVATE) }
    val prefKey = "valueChoice.${host.spec.id}"
    var choice by remember { mutableStateOf(prefs.getString(prefKey, null)?.takeIf { it in content.valueChoices } ?: content.valueChoices.firstOrNull()) }
    // The first choice is the node's own value; others come from InfoNode.alt.
    val sortKey = "sortChoice.${host.spec.id}"
    var sort by remember { mutableStateOf(prefs.getString(sortKey, null)?.takeIf { it in content.sortChoices } ?: content.sortChoices.firstOrNull()) }
    // The first choice of each is the provider's own value / order.
    val sections = remember(nodes, choice, sort) {
        nodes?.withValueChoice(choice?.takeIf { it != content.valueChoices.firstOrNull() })
            ?.withSortChoice(sort?.takeIf { it != content.sortChoices.firstOrNull() })
    }
    val matcher = search.matcher
    val rows = remember(sections, overrides.toMap(), matcher, search.filter) {
        sections?.let { flatten(it, overrides, content.startCollapsed, matcher, search.filter) } ?: emptyList()
    }
    val matchIdx = remember(rows) { rows.indices.filter { rows[it].selfMatch } }
    val current = if (matchIdx.isEmpty()) -1 else matchIdx[search.current.coerceIn(0, matchIdx.size - 1)]
    val listState = rememberLazyListState()
    val extraTop = (if (content.note != null) 1 else 0) + (if (content.header != null) 1 else 0)
    LaunchedEffect(current, matcher) { if (current >= 0) listState.animateScrollToItem((current + extraTop - 2).coerceAtLeast(0)) }

    val title = host.spec.title
    DevScaffold(
        title = title,
        onBack = host.onBack,
        subtitle = sections?.let { s -> "${s.sumOf { it.children.size }} items" + if (content.live) " · live" else "" },
        actions = {
            if (content.live) LivePill(!paused)
            IconButton(onClick = { if (search.active) search.close() else search.active = true }) { Icon(Icons.Rounded.Search, "Search") }
            // Batch actions (pro): in the bar, not only the overflow menu, so they can be found.
            // While picking, only the active action's button shows, as Cancel.
            content.selections.forEach { sel ->
                if (active == null) IconButton(onClick = { active = sel }) { Icon(sel.icon, sel.selectLabel) }
                else if (active === sel) IconButton(onClick = { active = null; selected.clear() }) { Icon(Icons.Rounded.Close, "Cancel selection") }
            }
            if (content.live) PauseButton(paused) { paused = !paused }
            else IconButton(onClick = { refresh++ }) { Icon(Icons.Rounded.Refresh, "Refresh") }
        },
        menu = listOf(
            MenuAction("Expand all", Icons.Rounded.UnfoldMore) { sections?.let { allGroupKeys(it).forEach { k -> overrides[k] = true } } },
            MenuAction("Collapse all", Icons.Rounded.UnfoldLess) { sections?.let { allGroupKeys(it).forEach { k -> overrides[k] = false } } },
            MenuAction("Copy page", Icons.Rounded.ContentCopy) {
                sections?.let { context.copyText(title, it.toShareText(title)); scope.launch { snackbar.showSnackbar("Page copied") } }
            },
            MenuAction("Share page", Icons.Rounded.Share) { sections?.let { context.shareText("DevPages · $title", it.toShareText(title)) } },
            *(if (selecting) listOf(MenuAction("Cancel selection", Icons.Rounded.Checklist) { active = null; selected.clear() })
            else content.selections.map { sel -> MenuAction(sel.selectLabel, Icons.Rounded.Checklist) { active = sel } }).toTypedArray(),
            *pageActions.map { a ->
                MenuAction(a.label, actionIcon(a.kind)) { if (!context.runNodeAction(a)) scope.launch { snackbar.showSnackbar("Can't open ${a.label}") } }
            }.toTypedArray(),
            MenuAction(if (host.pinned) "Unpin from Home" else "Pin to Home", if (host.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin) { host.onTogglePin() },
        ),
        belowBar = {
            if (search.active) PageSearchBar(search, matchIdx.size)
            if (content.valueChoices.isNotEmpty() || content.sortChoices.isNotEmpty()) Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (content.valueChoices.isNotEmpty()) ChoiceMenu("Show", "Choose value", content.valueChoices, choice) {
                    choice = it; prefs.edit().putString(prefKey, it).apply()
                }
                if (content.sortChoices.isNotEmpty()) ChoiceMenu("Sort", "Choose order", content.sortChoices, sort) {
                    sort = it; prefs.edit().putString(sortKey, it).apply()
                }
            }
        },
    ) {
        when {
            error != null && sections == null -> MessageState("Could not load", error!!)
            sections == null -> LoadingState()
            sections.isEmpty() -> MessageState("Nothing here", "This device reports no data for this page.")
            else -> Box(Modifier.fillMaxSize()) { LazyColumn(
                state = listState,
                contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (content.note != null) item("note") {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp).fillMaxWidth(),
                    ) {
                        Text(content.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(12.dp))
                    }
                }
                if (content.header != null) item("header") { Box(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) { content.header.invoke() } }
                itemsIndexed(rows, key = { _, r -> r.key }) { index, row ->
                    fun copyRow() {
                        context.copyText(row.node.label, "${row.node.label}: ${row.node.value ?: ""}")
                        scope.launch { snackbar.showSnackbar("Copied ${row.node.label}") }
                    }
                    fun run(a: NodeAction) {
                        if (!context.runNodeAction(a)) scope.launch { snackbar.showSnackbar("${a.label} is not available") }
                    }
                    InfoRowItem(
                        row = row,
                        matcher = matcher,
                        isCurrent = index == current,
                        opened = opened[row.key] == true,
                        onToggleGroup = { overrides[row.key] = !row.expanded },
                        onToggleFull = { opened[row.key] = opened[row.key] != true },
                        // Legacy behavior: long-press runs the row's main action (e.g. App info).
                        onLongClick = { row.node.actions.firstOrNull()?.let(::run) ?: copyRow() },
                        onAction = ::run,
                        onCopy = ::copyRow,
                        select = if (!selecting) null else selectionFor(row, selected),
                    )
                }
            }
                val sel = active
                if (sel != null && batch != null) Box(Modifier.align(Alignment.BottomCenter)) {
                    sel.runner(batch!!) { changed ->
                        batch = null; active = null; selected.clear()
                        if (changed) refresh++
                    }
                } else if (sel != null && selecting) SelectionBar(
                    count = selected.size, verb = sel.verb, modifier = Modifier.align(Alignment.BottomCenter),
                    onClear = { selected.clear() }, onCancel = { active = null; selected.clear() },
                    onRun = { batch = selected.toList() },
                )
            }
        }
    }
}

/** Checkbox state for a row in selection mode: an app row, or a section header (select all). */
internal class RowSelect(val state: ToggleableState, val onToggle: () -> Unit)

private fun selectionFor(row: FlatRow, selected: MutableList<String>): RowSelect? {
    row.node.selectKey?.let { k ->
        return RowSelect(ToggleableState(k in selected)) { if (k in selected) selected.remove(k) else selected.add(k) }
    }
    if (!row.header) return null
    val keys = row.node.children.mapNotNull { it.selectKey }.distinct()
    if (keys.isEmpty()) return null
    val n = keys.count { it in selected }
    val state = when (n) { 0 -> ToggleableState.Off; keys.size -> ToggleableState.On; else -> ToggleableState.Indeterminate }
    return RowSelect(state) { if (n == keys.size) selected.removeAll(keys) else keys.filter { it !in selected }.forEach(selected::add) }
}

@Composable
private fun SelectionBar(count: Int, verb: String, modifier: Modifier, onClear: () -> Unit, onCancel: () -> Unit, onRun: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(20.dp), shadowElevation = 6.dp,
        modifier = modifier.padding(12.dp).fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$count selected", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (count > 0) TextButton(onClick = onClear) { Text("Clear") } else TextButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = onRun, enabled = count > 0) { Text("$verb ($count)") }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Row rendering
// ---------------------------------------------------------------------------------------------

/** Resolves a [NodeAction] to an Intent and starts it. Returns false if nothing can handle it. */
fun android.content.Context.runNodeAction(a: NodeAction): Boolean = runCatching {
    val intent = when (a.kind) {
        ActionKind.APP_INFO -> android.content.Intent(
            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package", a.target, null),
        )
        ActionKind.LAUNCH_APP -> packageManager.getLaunchIntentForPackage(a.target) ?: return false
        ActionKind.SETTINGS -> android.content.Intent(a.target).apply { a.pkg?.let { setPackage(it) } }
        ActionKind.URL -> android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(a.target))
    }
    startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); true
}.getOrDefault(false)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InfoRowItem(
    row: FlatRow,
    matcher: TextMatcher?,
    isCurrent: Boolean,
    opened: Boolean,
    onToggleGroup: () -> Unit,
    onToggleFull: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (NodeAction) -> Unit,
    onCopy: () -> Unit,
    select: RowSelect? = null,
) {
    val r = 20.dp
    val shape = RoundedCornerShape(
        topStart = if (row.first) r else 0.dp, topEnd = if (row.first) r else 0.dp,
        bottomStart = if (row.last) r else 0.dp, bottomEnd = if (row.last) r else 0.dp,
    )
    // A leaf row only reacts to tap when there is more to show (cut-off text or extra detail).
    var truncated by remember(row.key) { mutableStateOf(false) }
    val canOpen = !row.expandable && !row.header && (truncated || opened || row.node.detail != null)
    // Rows revealed by expanding a group (depth >= 1) get a tinted background per level.
    val bg = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else nestedCardColor(if (row.header) 0 else row.depth)
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .padding(top = if (row.first) 10.dp else 0.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .combinedClickable(
                onClick = { if (row.expandable) onToggleGroup() else if (canOpen) onToggleFull() },
                onLongClick = onLongClick,
                onLongClickLabel = row.node.actions.firstOrNull()?.label ?: "Copy",
            ),
    ) {
        if (!row.first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f), modifier = Modifier.padding(start = 14.dp))
        if (row.header) HeaderContent(row, matcher, isCurrent, onAction, onCopy, select)
        else LeafOrGroupContent(row, matcher, isCurrent, opened, onTruncated = { truncated = it }, onAction = onAction, onCopy = onCopy, select = select)
    }
}

@Composable
private fun HeaderContent(row: FlatRow, matcher: TextMatcher?, isCurrent: Boolean, onAction: (NodeAction) -> Unit, onCopy: () -> Unit, select: RowSelect?) {
    val angle by animateFloatAsState(if (row.expanded) 0f else -90f, label = "chevron")
    Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        HighlightedText(row.node.label, matcher, Modifier.weight(1f), isCurrent, MaterialTheme.typography.titleMedium, maxLines = 1)
        val badge = when {
            matcher != null -> "${row.subtreeMatches} ${if (row.subtreeMatches == 1) "match" else "matches"}"
            else -> row.node.badge ?: row.node.children.size.toString()
        }
        Badge(badge, strong = matcher != null && row.subtreeMatches > 0)
        select?.let { TriStateCheckbox(it.state, onClick = it.onToggle) }
        if (row.node.actions.isNotEmpty()) RowActionsMenu(row.node, onAction, onCopy)
        Icon(Icons.Rounded.KeyboardArrowDown, if (row.expanded) "Collapse" else "Expand", Modifier.padding(start = 6.dp).rotate(angle), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LeafOrGroupContent(
    row: FlatRow, matcher: TextMatcher?, isCurrent: Boolean, opened: Boolean,
    onTruncated: (Boolean) -> Unit, onAction: (NodeAction) -> Unit, onCopy: () -> Unit, select: RowSelect? = null,
) {
    val n = row.node
    val indent = 16.dp + 18.dp * row.depth
    val angle by animateFloatAsState(if (row.expanded) 90f else 0f, label = "chevron")
    var labelCut by remember(row.key) { mutableStateOf(false) }
    var valueCut by remember(row.key) { mutableStateOf(false) }
    val full = opened && !row.expandable
    Row(Modifier.padding(start = indent, end = if (n.actions.isEmpty()) 14.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (row.expandable) Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                    Modifier.size(20.dp).rotate(angle), tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                select?.let { Checkbox(it.state == ToggleableState.On, onCheckedChange = { _ -> it.onToggle() }, modifier = Modifier.size(36.dp)) }
                n.iconPkg?.let { AppIcon(it, Modifier.padding(start = 2.dp)); Spacer(Modifier.width(10.dp)) }
                val v = n.value ?: if (row.expandable) (n.badge ?: n.children.size.toString()) else ""
                if (full) {
                    // Opened: label and value wrap in full, one above the other.
                    Column(Modifier.weight(1f)) {
                        SelectionContainer { HighlightedText(n.label, matcher, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        if (v.isNotEmpty()) SelectionContainer { HighlightedText(v, matcher, style = ValueTextStyle, color = MaterialTheme.colorScheme.primary) }
                    }
                } else KeyValueLayout(Modifier.weight(1f)) {
                    HighlightedText(
                        n.label, matcher, isCurrent = isCurrent && (matcher?.matches(n.label) == true),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                        onTextLayout = { labelCut = it.hasVisualOverflow; onTruncated(labelCut || valueCut) },
                    )
                    HighlightedText(
                        v, matcher, isCurrent = isCurrent && (matcher?.matches(n.value) == true),
                        style = ValueTextStyle, color = MaterialTheme.colorScheme.primary, maxLines = 1, textAlign = TextAlign.End,
                        onTextLayout = { valueCut = it.hasVisualOverflow; onTruncated(labelCut || valueCut) },
                    )
                }
            }
            if (full) n.detail?.let {
                Spacer(Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (n.actions.isNotEmpty()) RowActionsMenu(n, onAction, onCopy)
    }
}

/** Trailing ⋮ for rows with actions: every action plus Copy. */
@Composable
private fun RowActionsMenu(n: InfoNode, onAction: (NodeAction) -> Unit, onCopy: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Actions for ${n.label}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        androidx.compose.material3.DropdownMenu(open, onDismissRequest = { open = false }) {
            n.actions.forEach { a ->
                androidx.compose.material3.DropdownMenuItem(
                    text = { Text(a.label) },
                    leadingIcon = { Icon(actionIcon(a.kind), null) },
                    onClick = { open = false; onAction(a) },
                )
            }
            androidx.compose.material3.DropdownMenuItem(
                text = { Text("Copy") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                onClick = { open = false; onCopy() },
            )
        }
    }
}

private fun actionIcon(k: ActionKind) = when (k) {
    ActionKind.APP_INFO -> Icons.Rounded.Info
    ActionKind.LAUNCH_APP -> Icons.AutoMirrored.Rounded.OpenInNew
    ActionKind.SETTINGS -> Icons.Rounded.Settings
    ActionKind.URL -> Icons.Rounded.Language
}

/**
 * Lays out exactly two children (label, value) on one line. If both fit they get their natural
 * width; otherwise the value takes at most ~55% and the label gets the rest (ellipsized).
 */
@Composable
fun KeyValueLayout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val w = constraints.maxWidth
        val gap = 12.dp.roundToPx()
        val (labelM, valueM) = measurables
        val labelPref = labelM.maxIntrinsicWidth(constraints.maxHeight)
        val valuePref = valueM.maxIntrinsicWidth(constraints.maxHeight)
        val valueW: Int
        val labelW: Int
        if (labelPref + gap + valuePref <= w) { labelW = labelPref; valueW = valuePref }
        else {
            valueW = minOf(valuePref, maxOf((w * 0.55f).toInt(), w - labelPref - gap)).coerceAtLeast(0)
            labelW = (w - valueW - gap).coerceAtLeast(0)
        }
        val lp = labelM.measure(Constraints.fixedWidth(labelW))
        val vp = valueM.measure(Constraints.fixedWidth(valueW))
        val h = maxOf(lp.height, vp.height)
        layout(w, h) {
            lp.placeRelative(0, (h - lp.height) / 2)
            vp.placeRelative(w - valueW, (h - vp.height) / 2)
        }
    }
}

/** "Show: Version ▾" / "Sort: Name ▾" chip menu: which compact value each row shows, or row order. */
@Composable
private fun ChoiceMenu(title: String, description: String, choices: List<String>, selected: String?, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.padding(start = 8.dp)) {
            androidx.compose.material3.FilterChip(
                selected = true, onClick = { open = true },
                label = { Text(selected ?: choices.first()) },
                trailingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, description, Modifier.size(18.dp)) },
            )
            androidx.compose.material3.DropdownMenu(open, onDismissRequest = { open = false }) {
                choices.forEach { c ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text(c) },
                        leadingIcon = { if (c == selected) Icon(Icons.Rounded.Check, null) },
                        onClick = { open = false; onPick(c) },
                    )
                }
            }
        }
    }
}
