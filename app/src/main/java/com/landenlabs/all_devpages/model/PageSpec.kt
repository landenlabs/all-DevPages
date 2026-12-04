package com.landenlabs.all_devpages.model

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Science
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

enum class Section(val title: String, val icon: ImageVector) {
    DEVICE("Device", Icons.Rounded.PhoneAndroid),
    HARDWARE("Hardware", Icons.Rounded.Memory),
    NETWORK("Network", Icons.Rounded.Language),
    APPS("Apps & Storage", Icons.Rounded.Apps),
    RESOURCES("Resources", Icons.Rounded.Palette),
    LAB("Lab", Icons.Rounded.Science),
}

/** What a page shows. Most pages are [InfoContent]; demos are [CustomContent]. */
sealed interface PageContent

class InfoContent(
    /** Emits the page's tree. Static pages emit once; live pages keep emitting. */
    val source: (Context) -> Flow<List<InfoNode>>,
    val live: Boolean = false,
    /** Start with section cards collapsed (pages with hundreds of rows). */
    val startCollapsed: Boolean = false,
    /** Optional note shown above the data (limits, permissions). */
    val note: String? = null,
    /**
     * Names of alternate compact values a row can show (InfoNode.alt). The first is the
     * default and maps to InfoNode.value. Shows a "Show: ▾" menu when not empty.
     */
    val valueChoices: List<String> = emptyList(),
    /**
     * Names of row orders for a "Sort: ▾" menu (InfoNode.sort keys, or SORT_NAME). The first
     * is the default and keeps the provider's order. Shows the menu when not empty.
     */
    val sortChoices: List<String> = emptyList(),
    /** Optional composable above the tree (meters, charts, toggles). */
    val header: (@Composable () -> Unit)? = null,
    /** Multi-select on rows that have [InfoNode.selectKey], one entry per batch action (pro builds). */
    val selections: List<RowSelection> = emptyList(),
    /** Extra overflow-menu entries that open system apps / settings screens for this page. */
    val pageActions: (Context) -> List<NodeAction> = { emptyList() },
) : PageContent

/**
 * A batch action over selected rows. [verb] labels the button ("Uninstall (3)"). While a batch
 * runs, [runner] is shown over the page; it calls onFinished(changed) when done, and the page
 * reloads when changed is true.
 */
class RowSelection(
    val verb: String,
    val selectLabel: String,
    /** Top-bar button that starts selecting for this action. */
    val icon: ImageVector,
    val runner: @Composable (keys: List<String>, onFinished: (changed: Boolean) -> Unit) -> Unit,
)

class CustomContent(val content: @Composable (PageHost) -> Unit) : PageContent

data class PageSpec(
    val id: String,
    val section: Section,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val content: PageContent,
)

/** Everything a page needs from its host. */
class PageHost(
    val spec: PageSpec,
    /** Null when the page is shown next to its list (two panes): no back arrow. */
    val onBack: (() -> Unit)?,
    val initialQuery: String?,
    val pinned: Boolean,
    val onTogglePin: () -> Unit,
)

/** Wraps a one-shot loader as a page source that runs off the main thread. */
fun staticSource(load: suspend (Context) -> List<InfoNode>): (Context) -> Flow<List<InfoNode>> =
    { ctx -> flow { emit(load(ctx)) }.flowOn(Dispatchers.IO) }
