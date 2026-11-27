package com.landenlabs.all_devpages.pages

import com.landenlabs.all_devpages.ui.theme.cardColor
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.landenlabs.all_devpages.data.androidRes
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.ui.components.DevScaffold
import com.landenlabs.all_devpages.ui.components.HighlightedText
import com.landenlabs.all_devpages.ui.components.PageSearchBar
import com.landenlabs.all_devpages.ui.components.TitledCard
import com.landenlabs.all_devpages.ui.components.ValueLine
import com.landenlabs.all_devpages.ui.components.rememberSearchState
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle
import com.landenlabs.all_devpages.ui.theme.textPairs

// ---- Theme colors ----------------------------------------------------------------------------

private fun schemeColors(s: ColorScheme) = listOf(
    "primary" to s.primary, "onPrimary" to s.onPrimary, "primaryContainer" to s.primaryContainer, "onPrimaryContainer" to s.onPrimaryContainer,
    "secondary" to s.secondary, "onSecondary" to s.onSecondary, "secondaryContainer" to s.secondaryContainer, "onSecondaryContainer" to s.onSecondaryContainer,
    "tertiary" to s.tertiary, "onTertiary" to s.onTertiary, "tertiaryContainer" to s.tertiaryContainer, "onTertiaryContainer" to s.onTertiaryContainer,
    "error" to s.error, "onError" to s.onError, "errorContainer" to s.errorContainer, "onErrorContainer" to s.onErrorContainer,
    "surface" to s.surface, "onSurface" to s.onSurface, "surfaceVariant" to s.surfaceVariant, "onSurfaceVariant" to s.onSurfaceVariant,
    "surfaceContainerLowest" to s.surfaceContainerLowest, "surfaceContainerLow" to s.surfaceContainerLow, "surfaceContainer" to s.surfaceContainer,
    "surfaceContainerHigh" to s.surfaceContainerHigh, "surfaceContainerHighest" to s.surfaceContainerHighest,
    "outline" to s.outline, "outlineVariant" to s.outlineVariant, "inverseSurface" to s.inverseSurface, "inversePrimary" to s.inversePrimary,
)

@Composable
fun ThemeColorsPage(host: PageHost) {
    val context = LocalContext.current
    val search = rememberSearchState(host.initialQuery)
    val scheme = MaterialTheme.colorScheme
    val colors = schemeColors(scheme).filter { search.matcher?.matches(it.first) ?: true }
    // Android 12+ exposes the wallpaper-derived tonal palettes as system colors.
    val palettes = remember {
        if (Build.VERSION.SDK_INT < 31) emptyList() else listOf("accent1", "accent2", "accent3", "neutral1", "neutral2").map { p ->
            p to listOf(0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000).mapNotNull { tone ->
                @Suppress("DiscouragedApi")
                val id = context.resources.getIdentifier("system_${p}_$tone", "color", "android")
                if (id == 0) null else tone to Color(ContextCompat.getColor(context, id))
            }
        }
    }
    DevScaffold(
        title = host.spec.title, onBack = host.onBack,
        subtitle = com.landenlabs.all_devpages.ui.theme.LocalDevColors.current.paletteLabel,
        actions = { IconButton(onClick = { search.active = !search.active }) { Icon(Icons.Rounded.Search, "Search") } },
        belowBar = { if (search.active) PageSearchBar(search, null, showFilter = false, placeholder = "Filter color roles") },
    ) {
        val card = cardColor()
        val dev = com.landenlabs.all_devpages.ui.theme.LocalDevColors.current
        LazyVerticalGrid(GridCells.Adaptive(150.dp), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (search.matcher == null) item(key = "contrast", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                TitledCard("Contrast check (WCAG 2.2)", trailing = { Text("target ${dev.minText}:1", style = ValueTextStyle) }) {
                    Text("AA needs 4.5:1 for text and 3:1 for large text and graphics; AAA needs 7:1.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    (scheme.textPairs(card) + listOf(
                        Triple("Search match", dev.onMatch, dev.match),
                        Triple("Current search match", dev.onCurrentMatch, dev.currentMatch),
                        Triple("LIVE pill on surface", dev.live, scheme.surface),
                    ) + dev.series.mapIndexed { i, c -> Triple("Chart line ${i + 1} on card (graphic)", c, card) }).forEach { (label, fg, bg) ->
                        val r = com.landenlabs.all_devpages.ui.theme.contrastRatio(fg, bg)
                        val graphic = label.endsWith("(graphic)")
                        val ok = r >= if (graphic) com.landenlabs.all_devpages.ui.theme.Wcag.UI_GRAPHIC else dev.minText
                        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clip(RoundedCornerShape(6.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp)) { Text("Aa", color = fg) }
                            Text(label, Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.bodyMedium)
                            Text("%.2f:1 %s".format(r, if (graphic) (if (ok) "UI ✓" else "UI ✕") else com.landenlabs.all_devpages.ui.theme.Wcag.grade(r)),
                                style = ValueTextStyle, color = if (ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            items(colors, key = { it.first }) { (name, c) ->
                Column(Modifier.clip(RoundedCornerShape(16.dp)).background(c).border(1.dp, scheme.outlineVariant, RoundedCornerShape(16.dp)).padding(12.dp).height(64.dp)) {
                    val fg = if (c.luminance() > 0.5f) Color.Black else Color.White
                    HighlightedText(name, search.matcher, style = MaterialTheme.typography.labelLarge, color = fg)
                    Spacer(Modifier.weight(1f))
                    Text("#%08X".format(c.toArgb()), style = ValueTextStyle, color = fg)
                }
            }
            if (palettes.isNotEmpty() && search.matcher == null) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Text("System tonal palettes (system_*_tone)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                }
                palettes.forEach { (name, tones) ->
                    item(key = name, span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                        Column {
                            Text(name, style = MaterialTheme.typography.labelLarge)
                            Row(Modifier.fillMaxWidth().padding(top = 4.dp).clip(RoundedCornerShape(10.dp))) {
                                tones.forEach { (tone, c) ->
                                    Box(Modifier.weight(1f).height(40.dp).background(c), contentAlignment = Alignment.Center) {
                                        Text("$tone", fontSize = 9.sp, color = if (c.luminance() > 0.5f) Color.Black else Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---- Fonts -----------------------------------------------------------------------------------

@Composable
fun FontsPage(host: PageHost) {
    var sample by remember { mutableStateOf("The quick brown fox 0123456789") }
    var size by remember { mutableFloatStateOf(18f) }
    val families = listOf("Default" to FontFamily.Default, "SansSerif" to FontFamily.SansSerif, "Serif" to FontFamily.Serif, "Monospace" to FontFamily.Monospace, "Cursive" to FontFamily.Cursive)
    val weights = listOf(FontWeight.Thin, FontWeight.Light, FontWeight.Normal, FontWeight.Medium, FontWeight.Bold, FontWeight.Black)
    val systemFonts = remember { if (Build.VERSION.SDK_INT >= 29) android.graphics.fonts.SystemFonts.getAvailableFonts().mapNotNull { it.file?.name }.distinct().sorted() else emptyList() }
    val density = LocalContext.current.resources.displayMetrics
    DevScaffold(title = host.spec.title, onBack = host.onBack, subtitle = "${systemFonts.size} system font files") {
        LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                TitledCard("Sample") {
                    OutlinedTextField(sample, { sample = it }, Modifier.fillMaxWidth(), singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${size.toInt()} sp", style = ValueTextStyle, modifier = Modifier.width(56.dp))
                        Slider(size, { size = it }, valueRange = 8f..48f, modifier = Modifier.weight(1f))
                    }
                    ValueLine("Line height @ ${size.toInt()} sp", "≈ ${(size * density.scaledDensity * 1.17f).toInt()} px")
                }
            }
            items(families, key = { it.first }) { (name, fam) ->
                TitledCard(name) {
                    weights.forEach { w ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${w.weight}", style = ValueTextStyle, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp))
                            Text(sample, fontFamily = fam, fontWeight = w, fontSize = size.sp, maxLines = 1)
                        }
                    }
                    Text(sample, fontFamily = fam, fontStyle = FontStyle.Italic, fontSize = size.sp, maxLines = 1, modifier = Modifier.padding(start = 40.dp))
                }
            }
            if (systemFonts.isNotEmpty()) item {
                TitledCard("System font files") {
                    systemFonts.forEach { Text(it, style = ValueTextStyle, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            }
        }
    }
}

// ---- Drawables -------------------------------------------------------------------------------

@Composable
fun DrawablesPage(host: PageHost) {
    val context = LocalContext.current
    val search = rememberSearchState(host.initialQuery)
    val all = remember { androidRes(android.R.drawable::class.java) }
    val shown = all.filter { search.matcher?.matches(it.first) ?: true }
    val cache = remember { mutableStateMapOf<Int, Bitmap?>() }
    var selected by remember { mutableStateOf<Pair<String, Int>?>(null) }
    fun load(id: Int): Bitmap? = cache.getOrPut(id) {
        runCatching {
            val d = ContextCompat.getDrawable(context, id) ?: return@runCatching null
            val w = d.intrinsicWidth.takeIf { it > 0 } ?: 96; val h = d.intrinsicHeight.takeIf { it > 0 } ?: 96
            d.toBitmap(w.coerceAtMost(512), h.coerceAtMost(512))
        }.getOrNull()
    }
    DevScaffold(
        title = host.spec.title, onBack = host.onBack, subtitle = "${shown.size} of ${all.size} android.R.drawable",
        actions = { IconButton(onClick = { search.active = !search.active }) { Icon(Icons.Rounded.Search, "Search") } },
        belowBar = { if (search.active) PageSearchBar(search, null, showFilter = false, placeholder = "Filter drawables") },
    ) {
        LazyVerticalGrid(GridCells.Adaptive(96.dp), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.second }) { (name, id) ->
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(cardColor()).clickable { selected = name to id }.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        load(id)?.let { Image(it.asImageBitmap(), name, Modifier.fillMaxSize()) } ?: Text("—")
                    }
                    Spacer(Modifier.height(4.dp))
                    HighlightedText(name, search.matcher, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
    selected?.let { (name, id) ->
        val bmp = load(id)
        AlertDialog(
            onDismissRequest = { selected = null },
            confirmButton = { TextButton(onClick = { selected = null }) { Text("Close") } },
            title = { Text(name, style = ValueTextStyle.copy(fontSize = 16.sp)) },
            text = {
                Column {
                    Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        bmp?.let { Image(it.asImageBitmap(), name, Modifier.size(160.dp)) }
                    }
                    Spacer(Modifier.height(8.dp))
                    ValueLine("Resource id", "0x%08X".format(id))
                    ValueLine("Intrinsic size", bmp?.let { "${it.width} × ${it.height} px" } ?: "—")
                    ValueLine("Name", runCatching { context.resources.getResourceName(id) }.getOrDefault("—"))
                }
            },
        )
    }
}
