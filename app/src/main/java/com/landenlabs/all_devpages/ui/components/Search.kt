package com.landenlabs.all_devpages.ui.components

import com.landenlabs.all_devpages.ui.theme.cardColor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.landenlabs.all_devpages.ui.theme.LocalDevColors

/** Case/regex-aware matcher shared by page search, global search and highlighting. */
class TextMatcher(query: String, caseSensitive: Boolean, regex: Boolean) {
    val error: String?
    private val re: Regex?

    init {
        var err: String? = null
        re = runCatching {
            val opts = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Regex(if (regex) query else Regex.escape(query), opts)
        }.onFailure { err = it.message?.lineSequence()?.firstOrNull() ?: "bad regex" }.getOrNull()
        error = err
    }

    fun matches(text: String?): Boolean = text != null && re?.containsMatchIn(text) == true

    fun ranges(text: String): List<IntRange> =
        re?.findAll(text)?.filter { !it.range.isEmpty() }?.map { it.range }?.toList() ?: emptyList()
}

/** State for the inline page search bar. Survives rotation via [rememberSearchState]. */
@Stable
class SearchState(initialQuery: String = "") {
    var active by mutableStateOf(initialQuery.isNotEmpty())
    var query by mutableStateOf(initialQuery)
    var caseSensitive by mutableStateOf(false)
    var regex by mutableStateOf(false)
    var filter by mutableStateOf(false)
    var current by mutableIntStateOf(0)

    val matcher: TextMatcher? by derivedStateOf {
        if (!active || query.isBlank()) null
        else TextMatcher(query, caseSensitive, regex).takeIf { it.error == null }
    }
    val error: String? by derivedStateOf {
        if (!active || query.isBlank()) null else TextMatcher(query, caseSensitive, regex).error
    }

    fun close() { active = false; query = ""; current = 0 }
}

@Composable
fun rememberSearchState(initialQuery: String? = null): SearchState =
    remember(initialQuery) { SearchState(initialQuery.orEmpty()) }

/** Text with every match highlighted; the current match gets the stronger color. */
@Composable
fun HighlightedText(
    text: String,
    matcher: TextMatcher?,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    textAlign: androidx.compose.ui.text.style.TextAlign? = null,
    onTextLayout: ((androidx.compose.ui.text.TextLayoutResult) -> Unit)? = null,
) {
    val dev = LocalDevColors.current
    val annotated: AnnotatedString = remember(text, matcher, isCurrent, dev) {
        val ranges = matcher?.ranges(text).orEmpty()
        if (ranges.isEmpty()) AnnotatedString(text) else buildAnnotatedString {
            append(text)
            val span = if (isCurrent) SpanStyle(background = dev.currentMatch, color = dev.onCurrentMatch)
            else SpanStyle(background = dev.match, color = dev.onMatch)
            ranges.forEach { addStyle(span, it.first, it.last + 1) }
        }
    }
    Text(
        annotated, modifier = modifier, style = style, color = color, maxLines = maxLines,
        overflow = TextOverflow.Ellipsis, textAlign = textAlign,
        onTextLayout = { onTextLayout?.invoke(it) },
    )
}

/**
 * Inline search bar: query, "n / m" match count, previous/next, and Aa / .* / Filter toggles.
 * Pass [matchCount] = null to hide navigation (e.g. grids that only filter).
 */
@Composable
fun PageSearchBar(
    state: SearchState,
    matchCount: Int?,
    modifier: Modifier = Modifier,
    placeholder: String = "Search this page",
    showFilter: Boolean = true,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (state.query.isEmpty()) focus.requestFocus() }
    Column(modifier.padding(horizontal = 12.dp)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 14.dp, end = 4.dp)) {
                Icon(Icons.Rounded.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                androidx.compose.foundation.layout.Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    if (state.query.isEmpty()) Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BasicTextField(
                        value = state.query,
                        onValueChange = { state.query = it; state.current = 0 },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (matchCount != null && matchCount > 0) state.current = (state.current + 1) % matchCount
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
                if (matchCount != null && state.query.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = cardColor()) {
                        Text(
                            if (matchCount == 0) "0" else "${state.current + 1} / $matchCount",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    IconButton(enabled = matchCount > 0, onClick = {
                        state.current = (state.current - 1 + matchCount) % matchCount
                    }) { Icon(Icons.Rounded.KeyboardArrowUp, "Previous match") }
                    IconButton(enabled = matchCount > 0, onClick = {
                        state.current = (state.current + 1) % matchCount
                    }) { Icon(Icons.Rounded.KeyboardArrowDown, "Next match") }
                }
                IconButton(onClick = { state.close() }) { Icon(Icons.Rounded.Close, "Close search") }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
        ) {
            FilterChip(state.caseSensitive, { state.caseSensitive = !state.caseSensitive }, label = { Text("Aa") })
            FilterChip(state.regex, { state.regex = !state.regex }, label = { Text(".*") })
            if (showFilter) FilterChip(state.filter, { state.filter = !state.filter }, label = { Text("Hide non-matches") })
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
        }
    }
}
