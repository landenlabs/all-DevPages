package com.landenlabs.all_devpages.pages

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.landenlabs.all_devpages.data.DenyFix
import com.landenlabs.all_devpages.data.DirListing
import com.landenlabs.all_devpages.data.FileAccess
import com.landenlabs.all_devpages.data.FileEntry
import com.landenlabs.all_devpages.data.FileKind
import com.landenlabs.all_devpages.data.FileLocation
import com.landenlabs.all_devpages.data.FilePreview
import com.landenlabs.all_devpages.data.FileSort
import com.landenlabs.all_devpages.data.LocationGroup
import com.landenlabs.all_devpages.data.allFilesAccessIntent
import com.landenlabs.all_devpages.data.bytes
import com.landenlabs.all_devpages.data.decodeSampled
import com.landenlabs.all_devpages.data.deleteFiles
import com.landenlabs.all_devpages.data.dirSize
import com.landenlabs.all_devpages.data.fileAccess
import com.landenlabs.all_devpages.data.fileDate
import com.landenlabs.all_devpages.data.fileLocations
import com.landenlabs.all_devpages.data.fileStat
import com.landenlabs.all_devpages.data.listDir
import com.landenlabs.all_devpages.data.mimeOf
import com.landenlabs.all_devpages.data.openFileIntent
import com.landenlabs.all_devpages.data.pasteFiles
import com.landenlabs.all_devpages.data.preview
import com.landenlabs.all_devpages.data.searchTree
import com.landenlabs.all_devpages.data.shareFilesIntent
import com.landenlabs.all_devpages.data.sorted
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.ui.components.DevScaffold
import com.landenlabs.all_devpages.ui.components.HighlightedText
import com.landenlabs.all_devpages.ui.components.LocalSnackbar
import com.landenlabs.all_devpages.ui.components.MenuAction
import com.landenlabs.all_devpages.ui.components.MeterBar
import com.landenlabs.all_devpages.ui.components.PageSearchBar
import com.landenlabs.all_devpages.ui.components.TextMatcher
import com.landenlabs.all_devpages.ui.components.ValueLine
import com.landenlabs.all_devpages.ui.components.copyText
import com.landenlabs.all_devpages.ui.components.rememberSearchState
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle
import com.landenlabs.all_devpages.ui.theme.cardColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class FileClip(val paths: List<String>, val move: Boolean)

private fun kindIcon(k: FileKind): ImageVector = when (k) {
    FileKind.FOLDER -> Icons.Rounded.Folder; FileKind.STORAGE -> Icons.Rounded.SdStorage
    FileKind.IMAGE -> Icons.Rounded.Image; FileKind.VIDEO -> Icons.Rounded.Movie; FileKind.AUDIO -> Icons.Rounded.AudioFile
    FileKind.TEXT -> Icons.Rounded.Description; FileKind.PDF -> Icons.Rounded.PictureAsPdf; FileKind.APK -> Icons.Rounded.Android
    FileKind.ARCHIVE -> Icons.Rounded.FolderZip; FileKind.OTHER -> Icons.Rounded.InsertDriveFile
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesPage(host: PageHost) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val prefs = remember { context.getSharedPreferences("files", android.content.Context.MODE_PRIVATE) }

    var access by remember { mutableStateOf(fileAccess(context)) }
    var reload by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = fileAccess(context); reload++ }
    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { access = fileAccess(context); reload++ }
    fun requestAccess() {
        if (Build.VERSION.SDK_INT >= 30) runCatching { context.startActivity(allFilesAccessIntent(context)) }
        else legacyLauncher.launch(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE))
    }

    var bookmarks by remember { mutableStateOf(prefs.getStringSet("bookmarks", emptySet())!!.sorted()) }
    val locations = remember(bookmarks, access) { fileLocations(context, bookmarks) }
    var dir by rememberSaveable { mutableStateOf(locations.first().path) }
    var showHidden by rememberSaveable { mutableStateOf(prefs.getBoolean("hidden", false)) }
    var sort by rememberSaveable { mutableStateOf(FileSort.NAME) }
    var descending by rememberSaveable { mutableStateOf(false) }
    var foldersFirst by rememberSaveable { mutableStateOf(true) }
    val search = rememberSearchState(host.initialQuery)
    var deep by remember { mutableStateOf(false) }

    var listing by remember { mutableStateOf<DirListing?>(null) }
    LaunchedEffect(dir, showHidden, reload) {
        listing = withContext(Dispatchers.IO) { listDir(context, File(dir), showHidden) }
    }

    val selection = remember { mutableStateListOf<String>() }
    var clip by remember { mutableStateOf<FileClip?>(null) }
    var details by remember { mutableStateOf<FileEntry?>(null) }
    var confirmDelete by remember { mutableStateOf<List<File>?>(null) }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(dir) { selection.clear() }
    val root = locations.filter { dir == it.path || dir.startsWith(it.path.trimEnd('/') + "/") }.maxByOrNull { it.path.length }
    fun goUp() { File(dir).parentFile?.let { dir = it.path } }
    BackHandler(enabled = selection.isNotEmpty() || (dir != "/" && dir != root?.path)) {
        if (selection.isNotEmpty()) selection.clear() else goUp()
    }
    fun say(msg: String) { scope.launch { snackbar.showSnackbar(msg) } }
    fun report(action: String, result: Pair<Int, List<String>>) {
        val (n, errs) = result
        say(if (errs.isEmpty()) "$action $n item${if (n == 1) "" else "s"}" else "$action $n · ${errs.size} failed: ${errs.first()}")
        reload++
    }

    val ok = listing as? DirListing.Ok
    val matcher = search.matcher
    val shown = remember(ok, sort, descending, foldersFirst, matcher, search.filter) {
        ok?.entries?.sorted(sort, descending, foldersFirst)?.let { list -> if (matcher != null) list.filter { matcher.matches(it.name) } else list }.orEmpty()
    }

    // Deep (recursive) search below the current folder.
    val deepHits = remember { mutableStateListOf<FileEntry>() }
    var deepRunning by remember { mutableStateOf(false) }
    LaunchedEffect(deep, matcher, dir, showHidden) {
        deepHits.clear()
        if (!deep || matcher == null) return@LaunchedEffect
        deepRunning = true
        val coroutine = coroutineContext
        withContext(Dispatchers.IO) {
            searchTree(File(dir), { matcher.matches(it) }, showHidden, 1000, { coroutine.isActive }) { e ->
                scope.launch(Dispatchers.Main) { if (deepHits.size < 1000) deepHits += e }
            }
        }
        deepRunning = false
    }

    val selecting = selection.isNotEmpty()
    DevScaffold(
        title = if (selecting) "${selection.size} selected" else host.spec.title,
        subtitle = if (selecting) null else when (access) {
            FileAccess.ALL_FILES -> "All files access"; FileAccess.LEGACY_GRANTED -> "Storage permission"; FileAccess.LIMITED -> "Limited access"
        },
        onBack = if (selecting) ({ selection.clear() }) else host.onBack,
        actions = {
            if (selecting) {
                IconButton(onClick = { selection.clear(); selection += shown.map { it.file.path } }) { Icon(Icons.Rounded.SelectAll, "Select all") }
                IconButton(onClick = { clip = FileClip(selection.toList(), false); selection.clear(); say("Copied — open a folder and tap Paste") }) { Icon(Icons.Rounded.ContentCopy, "Copy") }
                IconButton(onClick = { clip = FileClip(selection.toList(), true); selection.clear(); say("Cut — open a folder and tap Paste") }) { Icon(Icons.Rounded.ContentCut, "Cut") }
                IconButton(onClick = { runCatching { context.startActivity(shareFilesIntent(context, selection.map(::File))) }.onFailure { say("Share failed: ${it.message}") } }) { Icon(Icons.Rounded.Share, "Share") }
                IconButton(onClick = { confirmDelete = selection.map(::File) }) { Icon(Icons.Rounded.Delete, "Delete") }
            } else {
                IconButton(onClick = { if (search.active) { search.close(); deep = false } else search.active = true }) { Icon(Icons.Rounded.Search, "Search") }
                Box {
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Rounded.Sort, "Sort") }
                    DropdownMenu(sortMenu, { sortMenu = false }) {
                        FileSort.entries.forEach { s ->
                            DropdownMenuItem(text = { Text(s.label + if (sort == s) (if (descending) "  ↓" else "  ↑") else "") },
                                onClick = { if (sort == s) descending = !descending else { sort = s; descending = s != FileSort.NAME }; sortMenu = false })
                        }
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(if (foldersFirst) "✓ Folders first" else "Folders first") }, onClick = { foldersFirst = !foldersFirst; sortMenu = false })
                    }
                }
                IconButton(onClick = { reload++ }) { Icon(Icons.Rounded.Refresh, "Refresh") }
            }
        },
        menu = if (selecting) emptyList() else listOf(
            MenuAction(if (showHidden) "Hide hidden files" else "Show hidden files", if (showHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility) {
                showHidden = !showHidden; prefs.edit { putBoolean("hidden", showHidden) }
            },
            MenuAction("New folder", Icons.Rounded.CreateNewFolder) { newFolder = true },
            MenuAction(if (dir in bookmarks) "Remove bookmark" else "Bookmark this folder", if (dir in bookmarks) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder) {
                bookmarks = (if (dir in bookmarks) bookmarks - dir else bookmarks + dir).sorted()
                prefs.edit { putStringSet("bookmarks", bookmarks.toSet()) }
            },
            MenuAction("Copy folder path", Icons.Rounded.ContentCopy) { context.copyText("path", dir); say("Path copied") },
            MenuAction("All files access…", Icons.Rounded.Lock) { requestAccess() },
        ),
        belowBar = {
            if (search.active) {
                PageSearchBar(search, null, showFilter = false, placeholder = if (deep) "Search names in all subfolders" else "Filter this folder")
                Row(Modifier.padding(horizontal = 12.dp)) {
                    FilterChip(deep, { deep = !deep }, label = { Text("Include subfolders") })
                    if (deepRunning) LinearProgressIndicator(Modifier.padding(start = 12.dp).align(Alignment.CenterVertically).width(80.dp))
                }
            }
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth > 720.dp
            Row(Modifier.fillMaxSize()) {
                if (wide) LocationsPanel(locations, root, Modifier.width(250.dp).fillMaxHeight()) { dir = it.path }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (!wide) LocationChips(locations, root) { dir = it.path }
                    if (access == FileAccess.LIMITED) AccessBanner { requestAccess() }
                    Breadcrumbs(dir) { dir = it }
                    root?.let { r -> r.total?.let { t -> if (r.group == LocationGroup.STORAGE) StorageBar(r, t) } }
                    ok?.note?.let { Text(it, Modifier.padding(horizontal = 18.dp, vertical = 2.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Box(Modifier.weight(1f)) {
                        when {
                            deep && matcher != null -> FileList(deepHits, matcher, selection, showPath = true, onOpen = { e -> if (e.isDir) { deep = false; search.close(); dir = e.file.path } else details = e }, onDetails = { details = it })
                            listing == null -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                            listing is DirListing.Denied -> DeniedState(listing as DirListing.Denied) { requestAccess() }
                            shown.isEmpty() -> Text(if (matcher != null) "No names match in this folder" else "Empty folder" + (ok?.hiddenCount?.takeIf { it > 0 }?.let { " ($it hidden)" } ?: ""),
                                Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else -> FileList(shown, matcher, selection, showPath = false,
                                onOpen = { e -> if (selecting) toggle(selection, e) else if (e.isDir) dir = e.file.path else details = e },
                                onDetails = { details = it })
                        }
                    }
                    clip?.let { c -> PasteBar(c, onPaste = {
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { pasteFiles(c.paths.map(::File), File(dir), c.move) }
                            clip = null; report(if (c.move) "Moved" else "Copied", r)
                        }
                    }, onCancel = { clip = null }) }
                }
            }
        }
    }

    details?.let { e ->
        ModalBottomSheet(onDismissRequest = { details = null }, sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            FileDetails(e, matcher,
                onOpen = { runCatching { context.startActivity(openFileIntent(context, e.file)) }.onFailure { say("No app can open this: ${it.message}") } },
                onShare = { runCatching { context.startActivity(shareFilesIntent(context, listOf(e.file))) }.onFailure { say("Share failed: ${it.message}") } },
                onCopyPath = { context.copyText("path", e.file.path); say("Path copied") },
                onRename = { renameTarget = e.file; details = null },
                onDelete = { confirmDelete = listOf(e.file); details = null },
                onGoTo = { e.file.parentFile?.let { dir = it.path }; details = null; deep = false })
        }
    }
    confirmDelete?.let { files ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete ${files.size} item${if (files.size == 1) "" else "s"}?") },
            text = { Text(files.take(5).joinToString("\n") { it.name } + (if (files.size > 5) "\n…" else "") + "\n\nFolders are deleted with everything inside. This cannot be undone.") },
            confirmButton = { TextButton(onClick = {
                confirmDelete = null; selection.clear()
                scope.launch { report("Deleted", withContext(Dispatchers.IO) { deleteFiles(files) }) }
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
    renameTarget?.let { f ->
        NameDialog("Rename", f.name, onDismiss = { renameTarget = null }) { name ->
            renameTarget = null
            val ok2 = name.isNotBlank() && !name.contains('/') && !File(f.parentFile, name).exists() && f.renameTo(File(f.parentFile, name))
            say(if (ok2) "Renamed to $name" else "Rename failed (name taken or no permission)"); reload++
        }
    }
    if (newFolder) NameDialog("New folder", "", onDismiss = { newFolder = false }) { name ->
        newFolder = false
        val ok2 = name.isNotBlank() && !name.contains('/') && File(dir, name).mkdir()
        say(if (ok2) "Created $name" else "Could not create folder here"); reload++
    }
}

private fun toggle(sel: MutableList<String>, e: FileEntry) { if (e.file.path in sel) sel.remove(e.file.path) else sel.add(e.file.path) }

@Composable
private fun LocationsPanel(locations: List<FileLocation>, current: FileLocation?, modifier: Modifier, onPick: (FileLocation) -> Unit) {
    LazyColumn(modifier.padding(start = 12.dp, end = 4.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        locations.groupBy { it.group }.forEach { (g, locs) ->
            item(g.name) { Text(g.title.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 4.dp)) }
            items(locs, key = { g.name + it.path }) { l ->
                val sel = current?.path == l.path
                Surface(onClick = { onPick(l) }, shape = RoundedCornerShape(14.dp), color = if (sel) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (g == LocationGroup.BOOKMARKS) Icons.Rounded.Bookmark else kindIcon(l.kind), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Column(Modifier.padding(start = 10.dp)) {
                            Text(l.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (g == LocationGroup.STORAGE) l.free?.let { Text("${bytes(it)} free", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationChips(locations: List<FileLocation>, current: FileLocation?, onPick: (FileLocation) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(locations, key = { it.group.name + it.path }) { l ->
            FilterChip(current?.path == l.path, { onPick(l) }, label = { Text(l.name) },
                leadingIcon = { Icon(if (l.group == LocationGroup.BOOKMARKS) Icons.Rounded.Bookmark else kindIcon(l.kind), null, Modifier.size(18.dp)) })
        }
    }
}

@Composable
private fun AccessBanner(onGrant: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            Text("Only some folders are visible. Grant All files access to browse all of shared storage, SD cards and USB drives.",
                Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Button(onClick = onGrant) { Text("Grant") }
        }
    }
}

@Composable
private fun Breadcrumbs(path: String, onPick: (String) -> Unit) {
    val parts = remember(path) {
        val segs = path.split('/').filter { it.isNotEmpty() }
        listOf("/" to "/") + segs.mapIndexed { i, s -> s to "/" + segs.take(i + 1).joinToString("/") }
    }
    val state = rememberLazyListState()
    LaunchedEffect(path) { state.scrollToItem(parts.lastIndex) }
    LazyRow(state = state, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        items(parts.size) { i ->
            val (label, p) = parts[i]
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { onPick(p) }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text(label, style = ValueTextStyle, fontWeight = if (i == parts.lastIndex) FontWeight.Bold else FontWeight.Normal,
                        color = if (i == parts.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun StorageBar(l: FileLocation, total: Long) {
    val free = l.free ?: 0
    Column(Modifier.padding(horizontal = 18.dp, vertical = 2.dp)) {
        MeterBar((total - free) / total.toFloat(), height = 6.dp)
        Text("${bytes(total - free)} used · ${bytes(free)} free of ${bytes(total)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DeniedState(d: DirListing.Denied, onGrant: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text("Can't open ${d.dir.name.ifEmpty { d.dir.path }}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(d.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (d.fix == DenyFix.GRANT_ALL_FILES) { Spacer(Modifier.height(12.dp)); Button(onClick = onGrant) { Text("Grant All files access") } }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileList(entries: List<FileEntry>, matcher: TextMatcher?, selection: MutableList<String>, showPath: Boolean, onOpen: (FileEntry) -> Unit, onDetails: (FileEntry) -> Unit) {
    val selecting = selection.isNotEmpty()
    LazyColumn(contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 80.dp)) {
        item { Text("${entries.size} items", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, bottom = 4.dp)) }
        items(entries, key = { it.file.path }) { e ->
            val sel = e.file.path in selection
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (sel) MaterialTheme.colorScheme.secondaryContainer else cardColor())
                    .combinedClickable(onClick = { onOpen(e) }, onLongClick = { if (selecting) onDetails(e) else selection.add(e.file.path) })
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selecting) Icon(if (sel) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 10.dp))
                FileThumb(e)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HighlightedText(e.name, matcher, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        if (e.isLink) Icon(Icons.Rounded.Link, "symlink", Modifier.padding(start = 4.dp).size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!e.readable) Icon(Icons.Rounded.Lock, "not readable", Modifier.padding(start = 4.dp).size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val meta = (if (e.isDir) (e.childCount?.let { "$it items" } ?: "folder") else bytes(e.size)) + " · " + fileDate(e.modified)
                    Text(if (showPath) "${e.file.parent} · $meta" else meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (e.isDir) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun FileThumb(e: FileEntry) {
    val thumb by produceState<ImageBitmap?>(null, e.file.path) {
        if (e.kind == FileKind.IMAGE && e.size in 1..40_000_000) value = withContext(Dispatchers.IO) { runCatching { decodeSampled(e.file, 96)?.asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        val t = thumb
        if (t != null) Image(t, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(kindIcon(e.kind), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PasteBar(c: FileClip, onPaste: () -> Unit, onCancel: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.padding(12.dp).fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${c.paths.size} item${if (c.paths.size == 1) "" else "s"} to ${if (c.move) "move" else "copy"}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSecondaryContainer)
            TextButton(onClick = onCancel) { Text("Cancel") }
            Button(onClick = onPaste) { Icon(Icons.Rounded.ContentPaste, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Paste here") }
        }
    }
}

@Composable
private fun FileDetails(
    e: FileEntry, matcher: TextMatcher?, onOpen: () -> Unit, onShare: () -> Unit, onCopyPath: () -> Unit,
    onRename: () -> Unit, onDelete: () -> Unit, onGoTo: () -> Unit,
) {
    val context = LocalContext.current
    val stat = remember(e) { fileStat(context, e.file) }
    var size by remember(e) { mutableStateOf<Pair<Long, Int>?>(null) }
    var sizing by remember(e) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pv by produceState<FilePreview?>(null, e) { if (!e.isDir) value = withContext(Dispatchers.IO) { preview(e.file, e.kind) } }

    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FileThumb(e)
            Text(e.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 12.dp))
        }
        Spacer(Modifier.height(8.dp))
        SelectionContainer { Text(e.file.path, style = ValueTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!e.isDir) AssistChip(onClick = onOpen, label = { Text("Open with") }, leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, Modifier.size(18.dp)) })
            if (!e.isDir) AssistChip(onClick = onShare, label = { Text("Share") }, leadingIcon = { Icon(Icons.Rounded.Share, null, Modifier.size(18.dp)) })
            AssistChip(onClick = onCopyPath, label = { Text("Copy path") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp)) })
            AssistChip(onClick = onGoTo, label = { Text("Show in folder") }, leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(18.dp)) })
            AssistChip(onClick = onRename, label = { Text("Rename") }, leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) })
            AssistChip(onClick = onDelete, label = { Text("Delete") }, leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) })
        }
        Spacer(Modifier.height(8.dp))
        if (e.isDir) {
            ValueLine("Items", e.childCount?.toString() ?: "—")
            Row(verticalAlignment = Alignment.CenterVertically) {
                ValueLine("Total size", size?.let { "${bytes(it.first)} in ${it.second} files" } ?: if (sizing) "calculating…" else "—", Modifier.weight(1f))
                if (size == null && !sizing) TextButton(onClick = {
                    sizing = true
                    scope.launch { size = withContext(Dispatchers.IO) { dirSize(e.file) }; sizing = false }
                }) { Text("Calculate") }
            }
        } else {
            ValueLine("Size", "${bytes(e.size)} (${"%,d".format(e.size)} bytes)")
            ValueLine("Type", mimeOf(e.name) ?: "unknown")
        }
        ValueLine("Modified", fileDate(e.modified))
        stat?.let { s ->
            ValueLine("Mode", s.mode)
            ValueLine("Owner / group", "${s.owner} / ${s.group}")
            ValueLine("Inode · links", "${s.inode} · ${s.links}")
            s.linkTarget?.let { ValueLine("Link target", it) }
        }
        ValueLine("Readable · writable · executable", listOf(e.file.canRead(), e.file.canWrite(), e.file.canExecute()).joinToString(" · ") { if (it) "yes" else "no" })
        when (val p = pv) {
            is FilePreview.Text -> PreviewBox("Text preview" + if (p.truncated) " (first 64 KB)" else "") {
                SelectionContainer { HighlightedText(p.text, matcher, style = ValueTextStyle.copy(fontSize = 12.sp), maxLines = 400) }
            }
            is FilePreview.Hex -> PreviewBox("Hex (first 512 bytes)") { Text(p.dump, style = ValueTextStyle.copy(fontSize = 11.sp)) }
            is FilePreview.Image -> PreviewBox("Image ${p.width} × ${p.height}") {
                Image(p.bitmap.asImageBitmap(), e.name, Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
            }
            is FilePreview.None -> PreviewBox("Preview") { Text(p.why, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            null -> if (!e.isDir) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
}

@Composable
private fun PreviewBox(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(12.dp))
    Text(title, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(4.dp))
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.padding(10.dp).horizontalScroll(rememberScrollState())) { content() }
    }
}

@Composable
private fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }) },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = name.isNotBlank()) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

