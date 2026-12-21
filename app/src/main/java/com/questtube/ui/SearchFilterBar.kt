package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.questtube.youtube.feeds.SearchFilters
import com.questtube.youtube.feeds.SearchFormat
import com.questtube.youtube.feeds.SearchSort
import com.questtube.youtube.feeds.SearchUploaded

/**
 * The search page's filters (issue #36): how the results are ordered, when they were uploaded, and one
 * format to keep. Every choice is on show and one press picks it; the one in force wears the accent bar.
 * Two rows, so the results under them keep most of the screen.
 */
@Composable
fun SearchFilterBar(filters: SearchFilters, onChange: (SearchFilters) -> Unit, modifier: Modifier = Modifier) {
    QtDense {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(ROW_GAP)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
                Heading("Sort")
                for (s in SearchSort.entries) {
                    QtButton(s.label, Modifier.testTag(SearchFilterTags.of(s)), selected = filters.sort == s) { onChange(filters.copy(sort = s)) }
                }
                Spacer(Modifier.width(GROUP_GAP))
                Heading("Uploaded")
                for (u in SearchUploaded.entries) {
                    QtButton(u.label, Modifier.testTag(SearchFilterTags.of(u)), selected = filters.uploaded == u) { onChange(filters.copy(uploaded = u)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CHIP_GAP)) {
                Heading("Format")
                for (f in SearchFormat.entries) {
                    QtButton(f.label, Modifier.testTag(SearchFilterTags.of(f)), selected = filters.format == f) { onChange(filters.copy(format = f)) }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    // The same width for each, so the first choices of both rows line up.
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, maxLines = 1, modifier = Modifier.width(HEADING_WIDTH))
}

/** Where a test, or the debug `search-filter` command's report, finds each choice. */
object SearchFilterTags {
    fun of(choice: Enum<*>): String = "search-filter-${choice.javaClass.simpleName}-${choice.name}".lowercase()
}

/** The debug `search-filter` command's words: `popularity vr180 week`, `2d`, `anytime`, `none`. Pure, so it is tested on the PC. */
object SearchFilterWords {
    /** [base] with each word of [words] applied in turn, or null when a word names nothing. */
    fun apply(base: SearchFilters, words: String): SearchFilters? =
        words.split(' ').filter(String::isNotBlank).fold(base as SearchFilters?) { f, word ->
            val name = word.replace('-', '_')
            val sort = SearchSort.entries.firstOrNull { it.name.equals(name, true) }
            // "any" alone is any format, "anytime" any upload date, and "none" clears all three.
            val format = SearchFormat.entries.firstOrNull { it.name.equals(name, true) || it.label.equals(word, true) }
            val uploaded = SearchUploaded.entries.firstOrNull { it.name.equals(name, true) }
            when {
                f == null -> null
                word.equals("none", true) -> SearchFilters.NONE
                word.equals("anytime", true) -> f.copy(uploaded = SearchUploaded.ANY)
                sort != null -> f.copy(sort = sort)
                format != null -> f.copy(format = format)
                uploaded != null -> f.copy(uploaded = uploaded)
                else -> null
            }
        }
}

private val ROW_GAP = 12.dp
private val CHIP_GAP = 10.dp
private val GROUP_GAP = 26.dp
private val HEADING_WIDTH = 128.dp
