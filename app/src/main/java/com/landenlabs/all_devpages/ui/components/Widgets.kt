package com.landenlabs.all_devpages.ui.components

import com.landenlabs.all_devpages.ui.theme.cardColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.landenlabs.all_devpages.ui.theme.LocalDevColors
import com.landenlabs.all_devpages.ui.theme.ensureContrast
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle

/** Rounded surface card used everywhere for grouped content. */
@Composable
fun DevCard(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val m = modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
    Surface(
        color = cardColor(),
        modifier = if (onClick != null) m.clickable(onClick = onClick) else m,
    ) { content() }
}

/** Card with a title row; used by custom pages to match the InfoTree look. */
@Composable
fun TitledCard(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    DevCard(modifier) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                trailing()
            }
            Spacer(Modifier.height(8.dp))
            content()
        }
    }
}

/** Simple label / monospace value line for custom pages. */
@Composable
fun ValueLine(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = ValueTextStyle, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** Small count / state pill. */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier, strong: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (strong) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        modifier = modifier,
    ) {
        Text(
            text, style = MaterialTheme.typography.labelSmall,
            color = if (strong) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Green "● LIVE" or grey "PAUSED" pill for live pages. */
@Composable
fun LivePill(live: Boolean) {
    val dev = LocalDevColors.current
    Surface(shape = RoundedCornerShape(8.dp), color = Color.Transparent, border = androidx.compose.foundation.BorderStroke(1.dp, if (live) dev.live else MaterialTheme.colorScheme.outline)) {
        Text(
            if (live) "● LIVE" else "PAUSED", style = MaterialTheme.typography.labelMedium,
            color = if (live) dev.live else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun PauseButton(paused: Boolean, onToggle: () -> Unit) {
    IconButton(onClick = onToggle) {
        Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (paused) "Resume" else "Pause")
    }
}

/** Icon in a tinted rounded square (section lists, tiles). */
@Composable
fun IconBubble(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 40.dp, tint: Color = MaterialTheme.colorScheme.primaryContainer) {
    Box(modifier.size(size).clip(RoundedCornerShape(size / 3)).background(tint), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(size * 0.55f))
    }
}

/** Used / total bar (RAM, storage, battery). */
@Composable
fun MeterBar(fraction: Float, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    val f = fraction.coerceIn(0f, 1f)
    val start = MaterialTheme.colorScheme.primary
    val end = MaterialTheme.colorScheme.tertiary
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(f).height(height).clip(CircleShape).background(Brush.horizontalGradient(listOf(start, end))))
    }
}

/** Tiny line graph with no axes. */
@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val min = values.min(); val max = values.max()
        val span = (max - min).takeIf { it > 1e-6f } ?: 1f
        val dx = size.width / (values.size - 1)
        val path = Path()
        values.forEachIndexed { i, v ->
            val x = i * dx
            val y = size.height - (v - min) / span * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/**
 * Multi-series line chart with a light grid. [series] are equally spaced samples; if [min]/[max]
 * are null the range auto-fits.
 */
@Composable
fun LineChart(
    series: List<List<Float>>,
    modifier: Modifier = Modifier,
    colors: List<Color> = LocalDevColors.current.series,
    min: Float? = null,
    max: Float? = null,
    capacity: Int = 120,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        for (i in 1..3) {
            val y = size.height * i / 4
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        val all = series.flatten()
        if (all.isEmpty()) return@Canvas
        val lo = min ?: all.min()
        val hi = max ?: all.max()
        val span = (hi - lo).takeIf { it > 1e-6f } ?: 1f
        val dx = size.width / (capacity - 1).coerceAtLeast(1)
        series.forEachIndexed { s, values ->
            if (values.size < 2) return@forEachIndexed
            val path = Path()
            val offset = capacity - values.size
            values.forEachIndexed { i, v ->
                val x = (i + offset) * dx
                val y = size.height - ((v - lo) / span).coerceIn(0f, 1f) * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, colors[s % colors.size], style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round))
        }
    }
}

/** Keeps the last [capacity] values of [value]; appends whenever [value] changes or [tick] changes. */
@Composable
fun rememberHistory(value: Float?, capacity: Int = 60, tick: Any? = value): SnapshotStateList<Float> {
    val list = remember { mutableStateListOf<Float>() }
    LaunchedEffect(tick) {
        if (value != null && !value.isNaN()) {
            list.add(value)
            while (list.size > capacity) list.removeAt(0)
        }
    }
    return list
}

/** Dashboard tile: icon, big value, caption and optional sparkline. */
@Composable
fun LiveTile(
    icon: ImageVector,
    value: String,
    caption: String,
    tint: Color,
    modifier: Modifier = Modifier,
    history: List<Float> = emptyList(),
    lineColor: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    Surface(color = tint, shape = RoundedCornerShape(24.dp), modifier = modifier.height(116.dp).clip(RoundedCornerShape(24.dp)).clickable(onClick = onClick)) {
        Box(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = lineColor.ensureContrast(tint, com.landenlabs.all_devpages.ui.theme.Wcag.UI_GRAPHIC), modifier = Modifier.size(22.dp))
            if (history.size > 1) Sparkline(history, lineColor, Modifier.align(Alignment.TopEnd).width(70.dp).height(24.dp))
            Column(Modifier.align(Alignment.BottomStart)) {
                Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium, maxLines = 1)
                val minText = LocalDevColors.current.minText
                Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.ensureContrast(tint, minText), maxLines = 1)
            }
        }
    }
}

/** Grid of small stat boxes (used by GPS, battery, monitor). */
@Composable
fun StatRow(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        stats.forEach { (label, value) ->
            Surface(shape = RoundedCornerShape(16.dp), color = cardColor(), modifier = Modifier.weight(1f)) {
                Column(Modifier.padding(10.dp)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    // Twice the default size on tablets and other large screens (smallest width 600dp+).
    val large = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (large) CircularProgressIndicator(Modifier.size(80.dp), strokeWidth = 8.dp) else CircularProgressIndicator()
    }
}

@Composable
fun MessageState(title: String, message: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Rounded.ErrorOutline, action: @Composable () -> Unit = {}) {
    Column(modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        action()
    }
}
