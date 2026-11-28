package com.landenlabs.all_devpages.pages

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.landenlabs.all_devpages.data.f1
import com.landenlabs.all_devpages.data.f2
import com.landenlabs.all_devpages.model.PageHost
import com.landenlabs.all_devpages.ui.components.DevScaffold
import com.landenlabs.all_devpages.ui.theme.LocalDevColors
import com.landenlabs.all_devpages.ui.theme.ValueTextStyle
import com.landenlabs.all_devpages.ui.theme.cardColor
import kotlin.math.roundToInt

/** Three canvas modes; the toolbar button cycles through them. */
enum class TouchView(val label: String) { GRID("Grid"), PLAIN("No grid"), FULLSCREEN("Full screen") }

class TouchStroke(val id: Long, val colorIndex: Int) { val points = mutableStateListOf<Offset>() }
data class PointerInfo(val pos: Offset, val pressure: Float, val velocity: Float, val index: Int)

/** Touch traces shared by the in-page canvas and the full-screen view. */
@Stable
class TouchState {
    val strokes = mutableStateListOf<TouchStroke>()
    val active = mutableStateMapOf<Long, PointerInfo>()
    var maxPointers by mutableIntStateOf(0)
    var last by mutableStateOf<Offset?>(null)
    private var nextColor = 0
    fun clear() { strokes.clear(); maxPointers = 0; last = null }

    fun Modifier.tracking(): Modifier = pointerInput(Unit) {
        val prev = HashMap<Long, Pair<Offset, Long>>()
        awaitPointerEventScope {
            while (true) {
                val ev = awaitPointerEvent()
                ev.changes.forEach { c ->
                    val id = c.id.value
                    if (c.pressed) {
                        if (!c.previousPressed) {
                            strokes += TouchStroke(id, nextColor++)
                            if (strokes.size > 40) strokes.removeAt(0)
                        }
                        strokes.lastOrNull { it.id == id }?.points?.add(c.position)
                        val p = prev[id]
                        val v = if (p != null && c.uptimeMillis > p.second) (c.position - p.first).getDistance() / ((c.uptimeMillis - p.second) / 1000f) else 0f
                        prev[id] = c.position to c.uptimeMillis
                        active[id] = PointerInfo(c.position, c.pressure, v, strokes.lastOrNull { it.id == id }?.colorIndex ?: 0)
                        last = c.position
                    } else { active.remove(id); prev.remove(id) }
                    c.consume()
                }
                maxPointers = maxOf(maxPointers, active.size)
            }
        }
    }

    fun DrawScope.drawStrokes(colors: List<Color>, width: Float, glow: Boolean = false) {
        strokes.forEach { s ->
            if (s.points.size < 2) return@forEach
            val path = Path().apply { moveTo(s.points[0].x, s.points[0].y); s.points.drop(1).forEach { lineTo(it.x, it.y) } }
            val c = colors[s.colorIndex % colors.size]
            if (glow) drawPath(path, c.copy(alpha = .3f), style = Stroke(width * 3, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(path, c, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun TouchPage(host: PageHost) {
    val dev = LocalDevColors.current
    val state = remember { TouchState() }
    var mode by rememberSaveable { mutableStateOf(TouchView.GRID) }
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val measurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurface
    val next = TouchView.entries[(mode.ordinal + 1) % TouchView.entries.size]

    DevScaffold(
        title = host.spec.title, onBack = host.onBack, subtitle = "Multi-touch traces · max ${state.maxPointers} pointers",
        actions = {
            IconButton(onClick = { mode = next }) {
                Icon(when (mode) { TouchView.GRID -> Icons.Rounded.GridOn; TouchView.PLAIN -> Icons.Rounded.GridOff; TouchView.FULLSCREEN -> Icons.Rounded.Fullscreen },
                    "${mode.label} (tap for ${next.label})")
            }
            IconButton(onClick = { state.clear() }) { Icon(Icons.Rounded.Delete, "Clear") }
        },
    ) {
        Box(Modifier.fillMaxSize().padding(12.dp).clip(RoundedCornerShape(20.dp)).background(cardColor())) {
            Canvas(with(state) { Modifier.fillMaxSize().tracking() }) {
                if (mode == TouchView.GRID) {
                    val step = 48.dp.toPx()
                    var x = step; while (x < size.width) { drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
                    var y = step; while (y < size.height) { drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f); y += step }
                }
                with(state) { drawStrokes(dev.series.map { it.copy(alpha = .85f) }, 6.dp.toPx()) }
                state.active.forEach { (id, p) ->
                    val c = dev.series[p.index % dev.series.size]
                    val r = (24 + 30 * p.pressure.coerceIn(0f, 1f)).dp.toPx()
                    drawLine(c.copy(alpha = .35f), Offset(p.pos.x, 0f), Offset(p.pos.x, size.height), 2f)
                    drawLine(c.copy(alpha = .35f), Offset(0f, p.pos.y), Offset(size.width, p.pos.y), 2f)
                    drawCircle(c, r, p.pos, style = Stroke(3.dp.toPx()))
                    drawText(measurer, "#$id", p.pos + Offset(r + 6f, -r), TextStyle(color = labelColor, fontSize = 13.sp))
                }
            }
            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .9f), shape = RoundedCornerShape(12.dp), modifier = Modifier.padding(10.dp)) {
                Column(Modifier.padding(10.dp)) {
                    Text("pointers ${state.active.size} · max ${state.maxPointers}", style = ValueTextStyle)
                    state.active.entries.sortedBy { it.key }.forEach { (id, p) ->
                        Text("#$id  ${p.pos.x.toInt()},${p.pos.y.toInt()}  p=${f2(p.pressure)}  v=${f1(p.velocity / 1000)}k px/s",
                            style = ValueTextStyle, color = dev.series[p.index % dev.series.size])
                    }
                    if (state.active.isEmpty()) Text("Touch with one or more fingers", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    if (mode == TouchView.FULLSCREEN) FullScreenGrid(state) { mode = TouchView.GRID }
}

// ---- Full screen measuring view (replicates the legacy all-DevTool Screen page) ---------------

private val GridDark = Color(0xFF000000)
private val GridLight = Color(0xFF333333)
private val WidthArrow = Color(0xFF4CAF50)    // ≥ 4.6:1 on both grid squares
private val HeightArrow = Color(0xFFFF4081)   // ≥ 3.8:1 on both grid squares
private val TraceRed = Color(0xFFFF3B30)
private val LabelBg = Color(0xD9000000)       // white text on this ≥ 15:1

@Composable
private fun FullScreenGrid(state: TouchState, onExit: () -> Unit) {
    Dialog(onDismissRequest = onExit, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            (view.parent as? DialogWindowProvider)?.window?.let { w ->
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
                WindowCompat.setDecorFitsSystemWindows(w, false)
                if (Build.VERSION.SDK_INT >= 28) w.attributes = w.attributes.apply {
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
                WindowInsetsControllerCompat(w, w.decorView).apply {
                    hide(WindowInsetsCompat.Type.systemBars())
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }
            onDispose { }
        }
        FullScreenContent(state, onExit)
    }
}

@Composable
private fun FullScreenContent(state: TouchState, onExit: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val dm = context.resources.displayMetrics
    val measurer = rememberTextMeasurer()
    val wm = remember { context.getSystemService(WindowManager::class.java) }
    val screen = remember {
        if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
        else android.util.DisplayMetrics().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
    }
    fun dp(px: Int) = (px / dm.density).roundToInt()

    BoxWithConstraints(Modifier.fillMaxSize().background(GridDark)) {
        val wPx = with(density) { maxWidth.toPx() }.roundToInt()
        val hPx = with(density) { maxHeight.toPx() }.roundToInt()
        val edge = with(density) { 14.dp.toPx() }
        Canvas(with(state) { Modifier.fillMaxSize().tracking() }) {
            // 100 x 100 px checkerboard (pixels, not dp, like the original).
            val cell = 100f
            var row = 0; var y = 0f
            while (y < size.height) {
                var col = 0; var x = 0f
                while (x < size.width) {
                    if ((row + col) % 2 == 1) drawRect(GridLight, Offset(x, y), androidx.compose.ui.geometry.Size(cell, cell))
                    x += cell; col++
                }
                y += cell; row++
            }
            with(state) { drawStrokes(listOf(TraceRed), 5.dp.toPx(), glow = true) }
            // Width arrow: full width near the bottom.
            val ay = size.height - edge
            doubleArrow(Offset(0f, ay), Offset(size.width, ay), WidthArrow)
            // Height arrow: full height at the right edge.
            val ax = size.width - edge
            doubleArrow(Offset(ax, 0f), Offset(ax, size.height), HeightArrow)
            state.active.values.forEach { p -> drawCircle(Color.White, 28.dp.toPx(), p.pos, style = Stroke(2.dp.toPx())) }
            drawText(measurer, "Grid 100 × 100 px", Offset(8f, 8f), TextStyle(color = Color.White, fontSize = 11.sp, background = LabelBg))
        }

        // Center: device, density, full screen size, live touch position.
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Label("${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}")
            Label("Density ${dm.densityDpi} dpi · px/dp = ${f2(dm.density)}")
            Label("Full screen size\n${dp(screen.first)} dp × ${dp(screen.second)} dp\n${screen.first} px × ${screen.second} px\n" +
                "${f1(screen.first / dm.xdpi)} in × ${f1(screen.second / dm.ydpi)} in", big = true)
            Label(state.last?.let { "${it.x.roundToInt()}, ${it.y.roundToInt()}" } ?: "touch to show x, y")
            Label("Grid 100 × 100 px")
        }
        // Width label above the bottom arrow, height label left of the right arrow.
        Label("$wPx px  |  ${dp(wPx)} dp  |  ${f2(wPx / dm.xdpi)} in", Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp), border = WidthArrow)
        Label("$hPx px\n${dp(hPx)} dp\n${f2(hPx / dm.ydpi)} in", Modifier.align(Alignment.CenterEnd).padding(end = 30.dp), border = HeightArrow)

        IconButton(
            onClick = onExit,
            modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(-(edge * 3).roundToInt(), (edge * 2).roundToInt()) }
                .size(44.dp).clip(CircleShape).background(LabelBg),
        ) { Icon(Icons.Rounded.Close, "Exit full screen", tint = Color.White) }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier, big: Boolean = false, border: Color? = null) {
    val shape = RoundedCornerShape(6.dp)
    Text(
        text, color = Color.White, textAlign = TextAlign.Center,
        style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
        modifier = modifier.clip(shape).background(LabelBg).let { if (border != null) it.border(2.dp, border, shape) else it }.padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Line with arrowheads at both ends. */
private fun DrawScope.doubleArrow(a: Offset, b: Offset, color: Color) {
    val w = 3.dp.toPx(); val head = 14.dp.toPx()
    drawLine(color, a, b, w)
    val d = (b - a); val len = d.getDistance(); if (len == 0f) return
    val u = Offset(d.x / len, d.y / len); val n = Offset(-u.y, u.x)
    fun headAt(tip: Offset, dir: Offset) {
        val base = tip - dir * head
        val p = Path().apply { moveTo(tip.x, tip.y); lineTo(base.x + n.x * head / 2, base.y + n.y * head / 2); lineTo(base.x - n.x * head / 2, base.y - n.y * head / 2); close() }
        drawPath(p, color)
    }
    headAt(b, u); headAt(a, Offset(-u.x, -u.y))
}
