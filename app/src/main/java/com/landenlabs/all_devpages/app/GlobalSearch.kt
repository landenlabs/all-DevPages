package com.landenlabs.all_devpages.app

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.landenlabs.all_devpages.model.InfoContent
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.PageSpec
import com.landenlabs.all_devpages.pages.Pages
import com.landenlabs.all_devpages.ui.components.HighlightedText
import com.landenlabs.all_devpages.ui.components.IconBubble
import com.landenlabs.all_devpages.ui.components.TextMatcher
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** One searchable value from some page. */
class IndexEntry(val page: PageSpec, val path: String, val label: String, val value: String?)

/** Loads every data page once (live pages contribute their first snapshot). */
suspend fun buildIndex(context: Context): List<IndexEntry> = withContext(Dispatchers.Default) {
    coroutineScope {
        Pages.all.filter { it.content is InfoContent }.map { spec ->
            async {
                val nodes = withTimeoutOrNull(4000) { runCatching { (spec.content as InfoContent).source(context).first() }.getOrNull() }.orEmpty()
                val out = mutableListOf<IndexEntry>()
                fun walk(list: List<InfoNode>, path: String) {
                    list.forEach { n ->
                        val p = if (path.isEmpty()) n.label else "$path › ${n.label}"
                        out += IndexEntry(spec, path, n.label, n.value)
                        walk(n.children, p)
                    }
                }
                walk(nodes, "")
                out
            }
        }.awaitAll().flatten()
    }
}

private var cachedIndex: List<IndexEntry>? = null

@Composable
fun GlobalSearchDialog(app: AppState, onDismiss: () -> Unit, onOpen: (PageSpec, String?) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var index by remember { mutableStateOf(cachedIndex) }
    var results by remember { mutableStateOf<Pair<List<PageSpec>, List<IndexEntry>>>(emptyList<PageSpec>() to emptyList()) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focus.requestFocus()
        if (index == null) { index = buildIndex(context.applicationContext); cachedIndex = index }
    }
    LaunchedEffect(query, index) {
        delay(120)
        if (query.isBlank()) { results = emptyList<PageSpec>() to emptyList(); return@LaunchedEffect }
        val m = TextMatcher(query, caseSensitive = false, regex = false)
        val pages = Pages.all.filter { m.matches(it.title) || m.matches(it.subtitle) || m.matches(it.section.title) }
        val values = withContext(Dispatchers.Default) {
            index.orEmpty().asSequence().filter { m.matches(it.label) || m.matches(it.value) }.take(300).toList()
        }
        results = pages to values
    }
    val matcher = remember(query) { if (query.isBlank()) null else TextMatcher(query, false, false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.padding(12.dp).fillMaxWidth().height(56.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Close") }
                        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                            if (query.isEmpty()) Text("Search pages and values (e.g. wifi, ro.build, battery)", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            BasicTextField(
                                query, { query = it }, singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            )
                        }
                        if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Rounded.Close, "Clear") }
                    }
                }
                if (index == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 24.dp))
                val (pages, values) = results
                LazyColumn(Modifier.fillMaxSize()) {
                    if (pages.isNotEmpty()) {
                        item { GroupLabel("PAGES") }
                        items(pages, key = { "p" + it.id }) { p ->
                            Row(Modifier.fillMaxWidth().clickable { onOpen(p, null) }.padding(horizontal = 18.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconBubble(p.icon, size = 34.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    HighlightedText(p.title, matcher, style = MaterialTheme.typography.titleMedium)
                                    Text("${p.section.title} · ${p.subtitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (values.isNotEmpty()) {
                        item { GroupLabel(if (values.size >= 300) "VALUES (first 300)" else "VALUES (${values.size})") }
                        items(values) { e ->
                            Row(Modifier.fillMaxWidth().clickable { onOpen(e.page, query) }.padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    HighlightedText(e.label, matcher, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                    Text(listOf(e.page.section.title, e.page.title, e.path).filter { it.isNotEmpty() }.joinToString(" › "),
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                                if (e.value != null) {
                                    Spacer(Modifier.width(12.dp))
                                    HighlightedText(e.value, matcher, Modifier.widthIn(max = 200.dp), style = ValueTextStyle, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                }
                            }
                        }
                    }
                    if (query.isNotBlank() && pages.isEmpty() && values.isEmpty() && index != null) item {
                        Text("No matches for \"$query\"", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 18.dp, top = 12.dp, bottom = 4.dp))
}
