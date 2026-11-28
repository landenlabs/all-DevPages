package com.landenlabs.all_devpages.app

import com.landenlabs.all_devpages.ui.theme.cardColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.NavigableListDetailPaneScaffold
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffoldDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.landenlabs.all_devpages.model.CustomContent
import com.landenlabs.all_devpages.model.InfoContent
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.model.PageSpec
import com.landenlabs.all_devpages.model.Section
import com.landenlabs.all_devpages.pages.Pages
import com.landenlabs.all_devpages.ui.components.IconBubble
import com.landenlabs.all_devpages.ui.components.InfoTreeScreen
import com.landenlabs.all_devpages.ui.components.LocalSnackbar
import kotlinx.coroutines.launch

private const val HOME = "HOME"

/** Root: adaptive navigation (bottom bar on phones, rail on tablets) + global search palette. */
@Composable
fun DevPagesApp() {
    val context = LocalContext.current
    val app = remember { AppState(context.applicationContext) }
    com.landenlabs.all_devpages.ui.theme.DevPagesTheme(app.themeMode, app.palette) {
        // Keep all content out of the system navigation bar (3-button or gesture) and display
        // cutouts. windowInsetsPadding consumes these insets, so the bottom bar / rail below
        // don't pad a second time. Screens still draw under the status bar and pad it themselves.
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surface) {
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
            ) { AppContent(app) }
        }
    }
}

@Composable
private fun AppContent(app: AppState) {
    var dest by rememberSaveable { mutableStateOf(HOME) }
    val snackbar = remember { SnackbarHostState() }

    val adaptive = currentWindowAdaptiveInfo()
    val layoutType = NavigationSuiteScaffoldDefaults.calculateFromAdaptiveInfo(adaptive)
    val compact = layoutType == NavigationSuiteType.NavigationBar
    // Phones get 5 bottom items (Material limit); Apps and Resources are reached from Home.
    val navSections = if (compact) listOf(Section.DEVICE, Section.HARDWARE, Section.NETWORK, Section.LAB) else Section.entries

    fun openPage(spec: PageSpec, query: String? = null) {
        app.openRequest = OpenRequest(spec.id, query)
        dest = spec.section.name
    }

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        NavigationSuiteScaffold(
            layoutType = layoutType,
            navigationSuiteItems = {
                item(selected = dest == HOME, onClick = { dest = HOME }, icon = { Icon(Icons.Rounded.Home, null) }, label = { Text("Home") })
                navSections.forEach { s ->
                    item(
                        selected = dest == s.name,
                        onClick = { dest = s.name },
                        icon = { Icon(s.icon, null) },
                        label = { Text(if (s == Section.APPS) "Apps" else s.title, maxLines = 1) },
                    )
                }
            },
        ) {
            LaunchedEffect(dest) { if (dest == HOME) Telemetry.screen("home", "home") }
            if (dest == HOME) {
                HomeScreen(
                    app = app,
                    onOpenPage = { openPage(it) },
                    onOpenSection = { dest = it.name },
                    onSearch = { app.paletteOpen = true },
                    onAppearance = { app.appearanceOpen = true },
                    onAbout = { app.aboutOpen = true },
                )
            } else {
                val section = Section.valueOf(dest)
                key(section) {
                    SectionScreen(section, app, onExit = { dest = HOME }, onSearch = { app.paletteOpen = true })
                }
            }
        }
        if (app.appearanceOpen) AppearanceSheet(app) { app.appearanceOpen = false }
        if (app.aboutOpen) AboutDialog(app, onDismiss = { app.aboutOpen = false }, onPrivacy = { app.privacyOpen = true })
        if (app.privacyOpen) PrivacyDialog { app.privacyOpen = false }
        if (app.paletteOpen) {
            GlobalSearchDialog(
                app = app,
                onDismiss = { app.paletteOpen = false },
                onOpen = { spec, q -> app.paletteOpen = false; openPage(spec, q) },
            )
        }
    }
}

/** List of a section's pages beside (tablet) or before (phone) the selected page. */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun SectionScreen(section: Section, app: AppState, onExit: () -> Unit, onSearch: () -> Unit) {
    val pages = remember(section) { Pages.inSection(section) }
    val navigator = rememberListDetailPaneScaffoldNavigator<String>()
    val scope = rememberCoroutineScope()
    val twoPane = navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded &&
        navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Expanded

    // Open a page requested from Home, pins or global search.
    val request = app.openRequest
    LaunchedEffect(request) {
        if (request != null && pages.any { it.id == request.pageId }) {
            navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, request.pageId)
        }
    }
    BackHandler(enabled = !navigator.canNavigateBack()) { onExit() }

    NavigableListDetailPaneScaffold(
        navigator = navigator,
        listPane = {
            AnimatedPane {
                SectionList(
                    section = section,
                    pages = pages,
                    selectedId = if (twoPane) (navigator.currentDestination?.contentKey ?: pages.first().id) else null,
                    onSearch = onSearch,
                    onPick = { scope.launch { navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, it.id) } },
                )
            }
        },
        detailPane = {
            AnimatedPane {
                val id = navigator.currentDestination?.contentKey ?: if (twoPane) pages.first().id else null
                val spec = id?.let { Pages.byId(it) }
                if (spec != null) key(spec.id, app.openRequest?.nonce) {
                    PageScreen(
                        PageHost(
                            spec = spec,
                            onBack = if (twoPane) null else ({ scope.launch { navigator.navigateBack() } }),
                            initialQuery = app.consumeQuery(spec.id),
                            pinned = app.isPinned(spec.id),
                            onTogglePin = { app.togglePin(spec.id) },
                        ),
                    )
                }
            }
        },
    )
}

@Composable
fun PageScreen(host: PageHost) {
    LaunchedEffect(host.spec.id) { Telemetry.screen(host.spec.id, host.spec.section.name.lowercase()) }
    when (val c = host.spec.content) {
        is InfoContent -> InfoTreeScreen(host, c)
        is CustomContent -> c.content(host)
    }
}

@Composable
private fun SectionList(section: Section, pages: List<PageSpec>, selectedId: String?, onSearch: () -> Unit, onPick: (PageSpec) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 12.dp)) {
                Text(section.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search everything") }
            }
        }
        items(pages, key = { it.id }) { p -> PageCard(p, selected = p.id == selectedId) { onPick(p) } }
    }
}

@Composable
fun PageCard(p: PageSpec, selected: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else cardColor(),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBubble(p.icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(p.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Text(p.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

