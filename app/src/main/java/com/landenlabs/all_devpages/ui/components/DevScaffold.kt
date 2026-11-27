package com.landenlabs.all_devpages.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow

/** App-wide snackbar so any component can say "Copied". */
val LocalSnackbar = compositionLocalOf { SnackbarHostState() }

data class MenuAction(val label: String, val icon: ImageVector? = null, val onClick: () -> Unit)

/**
 * Common page frame: top bar (back, title, actions, overflow menu), optional content under the
 * bar (search), floating action, and the shared snackbar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevScaffold(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    menu: List<MenuAction> = emptyList(),
    belowBar: @Composable ColumnScope.() -> Unit = {},
    floatingAction: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val snackbar = LocalSnackbar.current
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = floatingAction,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (subtitle != null) Text(
                                subtitle, style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            )
                        }
                    },
                    navigationIcon = {
                        if (onBack != null) IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                    },
                    actions = {
                        actions()
                        if (menu.isNotEmpty()) {
                            var open by remember { mutableStateOf(false) }
                            IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "More") }
                            DropdownMenu(open, onDismissRequest = { open = false }) {
                                menu.forEach { a ->
                                    DropdownMenuItem(
                                        text = { Text(a.label) },
                                        leadingIcon = a.icon?.let { { Icon(it, null) } },
                                        onClick = { open = false; a.onClick() },
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                )
                belowBar()
            }
        },
    ) { padding -> Column(Modifier.fillMaxSize().padding(padding)) { content(PaddingValues()) } }
}
