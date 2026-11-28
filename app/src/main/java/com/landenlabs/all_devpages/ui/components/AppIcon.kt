package com.landenlabs.all_devpages.ui.components

import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Rendered icons keyed by "package@px"; ~200 small bitmaps covers several screens of scrolling. */
private val iconCache = LruCache<String, ImageBitmap>(200)

/**
 * An app's launcher icon. Loaded off the main thread only when the row is on screen
 * (LazyColumn composes visible rows only), then cached. Reserves its space while loading so
 * rows don't shift, and stays blank if the package has no icon or is gone.
 */
@Composable
fun AppIcon(pkg: String, modifier: Modifier = Modifier, size: Dp = 28.dp) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.roundToPx() }
    val key = "$pkg@$px"
    val bitmap by produceState(iconCache.get(key), key) {
        if (value == null) value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(px, px).asImageBitmap() }
                .getOrNull()?.also { iconCache.put(key, it) }
        }
    }
    Box(modifier.size(size)) { bitmap?.let { Image(it, contentDescription = null, modifier = Modifier.fillMaxSize()) } }
}
