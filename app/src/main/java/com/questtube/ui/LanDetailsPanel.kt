package com.questtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.questtube.lan.LanTiles
import com.questtube.playback.FileTracks
import com.questtube.state.LanVideo

/**
 * The left panel while a file from a media server plays (P10-5): its name, where it is, and what it holds.
 * No likes, no channel, no comments: none of that exists for a file, and nothing about it goes to YouTube.
 * [tracks] is what the player read from the file; null until it has. [durationMs] is the player's, for
 * servers that give no length.
 */
@Composable
fun LanDetailsPanel(video: LanVideo, tracks: FileTracks?, durationMs: Long?) {
    QtTheme {
        QtCard(dense = true) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(video.title, style = Title, color = Qt.Text, maxLines = 6, overflow = TextOverflow.Ellipsis)
                val place = listOfNotNull(video.folder, video.server).distinct().joinToString(" · ")
                if (place.isNotEmpty()) Text(place, style = Small, color = Qt.Dim, maxLines = 2, overflow = TextOverflow.Ellipsis)
                for ((label, value) in LanDetails.rows(video, tracks, durationMs)) Fact(label, value)
                tracks?.silentReason()?.let { Text(it, style = Small, color = Qt.Error) }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = Label, color = Qt.Faint)
        Text(value, style = Body, color = Qt.Text)
    }
}

/** The panel's facts, as label and value. Pure, so it is tested on the PC. */
object LanDetails {
    fun rows(video: LanVideo, tracks: FileTracks?, durationMs: Long?): List<Pair<String, String>> = listOfNotNull(
        listOfNotNull(LanTiles.container(video.mime), video.sizeBytes?.let(LanTiles::size)).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { "File" to it },
        (video.durationMs ?: durationMs?.takeIf { it > 0 })?.let { "Length" to LanTiles.length(it) },
        // What the player read from the file; before that, the size the server gave, if it gave one.
        (tracks?.pictureLine() ?: LanTiles.resolution(video.width, video.height))?.let { "Picture" to it },
        tracks?.soundLine()?.let { "Sound" to it } ?: tracks?.takeIf { it.audio.isEmpty() }?.let { "Sound" to "None" },
    )
}

private val Title = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 38.sp)
private val Body = TextStyle(fontSize = 24.sp, lineHeight = 32.sp)
private val Small = TextStyle(fontSize = 22.sp, lineHeight = 28.sp)
private val Label = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium)
