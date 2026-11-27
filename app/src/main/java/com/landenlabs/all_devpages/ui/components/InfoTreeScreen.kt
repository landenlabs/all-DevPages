package com.landenlabs.all_devpages.ui.components

import com.landenlabs.all_devpages.ui.theme.cardColor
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.material3.AssistChip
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
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.model.toShareText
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
    var sheetRow by remember { mutableStateOf<FlatRow?>(null) }

    LaunchedEffect(refresh, paused) {
        if (paused) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            runCatching { content.source(context).collect { nodes = normalize(it); error = null } }
                .onFailure { if (it !is kotlinx.coroutines.CancellationException) error = it.toString() }
        }
    }

    val sections = nodes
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
            MenuAction(if (host.pinned) "Unpin from Home" else "Pin to Home", if (host.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin) { host.onTogglePin() },
        ),
        belowBar = { if (search.active) PageSearchBar(search, matchIdx.size) },
    ) {
        when {
            error != null && sections == null -> MessageState("Could not load", error!!)
            sections == null -> LoadingState()
            sections.isEmpty() -> MessageState("Nothing here", "This device reports no data for this page.")
            else -> LazyColumn(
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
                    val isOpen = opened[row.key] == true
                    InfoRowItem(
                        row = row,
                        matcher = matcher,
                        isCurrent = index == current,
                        opened = isOpen,
                        onClick = {
                            if (row.expandable) overrides[row.key] = !row.expanded
                            else opened[row.key] = !isOpen
                        },
                        onLongClick = {
                            context.copyText(row.node.label, "${row.node.label}: ${row.node.value ?: ""}")
                            scope.launch { snackbar.showSnackbar("Copied ${row.node.label}") }
                        },
                        onDetails = { sheetRow = row },
                        onCopy = {
                            context.copyText(row.node.label, row.node.value ?: row.node.label)
                            scope.launch { snackbar.showSnackbar("Copied value") }
                        },
                        onShare = { context.shareText(row.node.label, "${row.path}: ${row.node.value ?: ""}") },
                    )
                }
            }
        }
    }

    sheetRow?.let { row ->
        ModalBottomSheet(onDismissRequest = { sheetRow = null }) { DetailSheetContent(row, title) }
    }
}

@Composable
private fun DetailSheetContent(row: FlatRow, pageTitle: String) {
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
        Text("$pageTitle › ${row.path}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(row.node.label, style = MaterialTheme.typography.titleLarge.copy(fontFamily = ValueTextStyle.fontFamily))
        row.node.value?.let {
            Spacer(Modifier.height(10.dp))
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp)) {
                SelectionContainer { Text(it, style = ValueTextStyle, modifier = Modifier.padding(12.dp).fillMaxWidth()) }
            }
        }
        row.node.detail?.let {
            Spacer(Modifier.height(10.dp))
            SelectionContainer { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { context.copyText(row.node.label, row.node.value ?: "") }, label = { Text("Copy value") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)) })
            AssistChip(onClick = { context.shareText(row.node.label, "${row.path}: ${row.node.value ?: ""}") }, label = { Text("Share") }, leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)) })
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Row rendering
// ---------------------------------------------------------------------------------------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun InfoRowItem(
    row: FlatRow,
    matcher: TextMatcher?,
    isCurrent: Boolean,
    opened: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDetails: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    val r = 20.dp
    val shape = RoundedCornerShape(
        topStart = if (row.first) r else 0.dp, topEnd = if (row.first) r else 0.dp,
        bottomStart = if (row.last) r else 0.dp, bottomEnd = if (row.last) r else 0.dp,
    )
    val bg = when {
        isCurrent -> MaterialTheme.colorScheme.secondaryContainer
        opened -> MaterialTheme.colorScheme.surfaceContainerHighest
        else -> cardColor()
    }
    Column(
        Modifier
            .padding(horizontal = 12.dp)
            .padding(top = if (row.first) 10.dp else 0.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(bg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        if (!row.first) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f), modifier = Modifier.padding(start = 14.dp))
        if (row.header) HeaderContent(row, matcher, isCurrent) else LeafOrGroupContent(row, matcher, isCurrent, opened, onDetails, onCopy, onShare)
    }
}

@Composable
private fun HeaderContent(row: FlatRow, matcher: TextMatcher?, isCurrent: Boolean) {
    val angle by animateFloatAsState(if (row.expanded) 0f else -90f, label = "chevron")
    Row(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        HighlightedText(row.node.label, matcher, Modifier.weight(1f), isCurrent, MaterialTheme.typography.titleMedium, maxLines = 1)
        val badge = when {
            matcher != null -> "${row.subtreeMatches} ${if (row.subtreeMatches == 1) "match" else "matches"}"
            else -> row.node.badge ?: row.node.children.size.toString()
        }
        Badge(badge, strong = matcher != null && row.subtreeMatches > 0)
        Icon(Icons.Rounded.KeyboardArrowDown, if (row.expanded) "Collapse" else "Expand", Modifier.padding(start = 6.dp).rotate(angle), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LeafOrGroupContent(
    row: FlatRow, matcher: TextMatcher?, isCurrent: Boolean, opened: Boolean,
    onDetails: () -> Unit, onCopy: () -> Unit, onShare: () -> Unit,
) {
    val n = row.node
    val indent = 16.dp + 18.dp * row.depth
    val angle by animateFloatAsState(if (row.expanded) 90f else 0f, label = "chevron")
    Column(Modifier.padding(start = indent, end = 14.dp, top = 10.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (row.expandable) Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                Modifier.size(20.dp).rotate(angle), tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            KeyValueLayout(Modifier.weight(1f)) {
                HighlightedText(
                    n.label, matcher, isCurrent = isCurrent && (matcher?.matches(n.label) == true),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                )
                val v = n.value ?: if (row.expandable) (n.badge ?: n.children.size.toString()) else ""
                HighlightedText(
                    v, matcher, isCurrent = isCurrent && (matcher?.matches(n.value) == true),
                    style = ValueTextStyle, color = MaterialTheme.colorScheme.primary, maxLines = 1, textAlign = TextAlign.End,
                )
            }
        }
        if (opened && !row.expandable) {
            Spacer(Modifier.height(8.dp))
            if (!n.value.isNullOrEmpty()) SelectionContainer {
                HighlightedText(n.value, matcher, style = ValueTextStyle, color = MaterialTheme.colorScheme.onSurface)
            }
            n.detail?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                AssistChip(onClick = onCopy, label = { Text("Copy") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(16.dp)) })
                AssistChip(onClick = onShare, label = { Text("Share") }, leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(16.dp)) })
                AssistChip(onClick = onDetails, label = { Text("Details") }, leadingIcon = { Icon(Icons.Rounded.Info, null, Modifier.size(16.dp)) })
            }
        }
    }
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
