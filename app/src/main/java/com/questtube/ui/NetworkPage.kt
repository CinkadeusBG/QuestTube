package com.questtube.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meta.spatial.uiset.input.SpatialSearchBar
import com.meta.spatial.uiset.theme.SpatialTheme
import com.meta.spatial.uiset.theme.darkSpatialColorScheme
import com.questtube.input.stickScrollable
import com.questtube.lan.LanServer
import com.questtube.lan.LanServers

/**
 * The Network page (Phase 10, `planning/08-dlna.md`): the media servers on the local network. One that
 * answers opens its folders. One remembered from before that stays silent is greyed and can be forgotten.
 * "Scan again" searches once more; nothing here searches by itself after the first time. Under the list, a
 * server the search cannot reach is added by its address. [address] is hoisted so the debug `type` command
 * can type into it.
 */
@Composable
fun NetworkPage(
    state: LanServers,
    listState: LazyListState,
    address: MutableState<String>,
    onScan: () -> Unit,
    onOpen: (LanServer) -> Unit,
    onForget: (LanServer) -> Unit,
    onAdd: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    fun add() {
        val text = address.value.trim()
        if (text.isEmpty()) return
        focus.clearFocus()
        onAdd(text)
    }
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = LocalPageBackground.current) {
            LazyColumn(
                Modifier.fillMaxSize().stickScrollable("screen", listState),
                state = listState,
                contentPadding = PaddingValues(40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Network", style = MaterialTheme.typography.headlineLarge, color = Qt.Text, modifier = Modifier.weight(1f))
                        QtButton(if (state.scanning) "Scanning…" else "Scan again", icon = QtIcons.Refresh, enabled = !state.scanning && !state.adding, onClick = onScan)
                    }
                }
                state.notice?.let { notice -> item { Text(notice, style = MaterialTheme.typography.bodyLarge, color = Qt.Error) } }
                items(state.servers, key = { it.id }) { server ->
                    ServerRow(server, checking = state.scanning, onOpen = { onOpen(server) }, onForget = { onForget(server) })
                }
                item {
                    when {
                        state.scanning && state.servers.isEmpty() -> Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) { QtSpinner() }
                        state.scanned && state.servers.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("No media server answered.", style = MaterialTheme.typography.bodyLarge, color = Qt.Text)
                            Text("A server must have DLNA switched on and be on the same network as the headset. " +
                                "One that a scan cannot reach can be added by its address below.",
                                style = MaterialTheme.typography.bodyMedium, color = Qt.Dim)
                        }
                        else -> Spacer(Modifier.width(1.dp))
                    }
                }
                item {
                    Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Add a server by its address", style = MaterialTheme.typography.titleMedium, color = Qt.Text)
                        Box(
                            // Enter from a keyboard that sends keys: both halves taken, the add on the release (as search, issue #35).
                            Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
                                if (event.key != Key.Enter && event.key != Key.NumPadEnter) return@onPreviewKeyEvent false
                                if (event.type == KeyEventType.KeyUp) add()
                                true
                            },
                        ) {
                            // The UI Set's bar brings up the system keyboard. Drawn three times larger, as the search page does.
                            SubmitOnEnter(::add) {
                                SpatialTheme(colorScheme = darkSpatialColorScheme()) {
                                    SpatialSearchBar(
                                        modifier = Modifier.scaledUp(SEARCH_BAR_SCALE),
                                        query = address.value,
                                        placeholder = "192.168.1.10",
                                        enableAudio = false,
                                        onQueryChange = { new ->
                                            address.value = SearchEntry.withoutLineBreaks(new)
                                            if (SearchEntry.hasLineBreak(new)) add()
                                        },
                                        onQuerySubmit = { add() },
                                    )
                                }
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            QtButton(if (state.adding) "Looking…" else "Add", enabled = !state.adding && !state.scanning && address.value.isNotBlank(), onClick = ::add)
                            Text("The machine's address, or the full address of the server's description.",
                                style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/** One server: its name, and under it what tells it from another. The whole row opens it when it answers. */
@Composable
private fun ServerRow(server: LanServer, checking: Boolean, onOpen: () -> Unit, onForget: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val open = server.online == true
    val bg by animateColorAsState(if (hovered && open) Qt.Hover else Qt.Raised, tween(Qt.QUICK_MS), label = "server")
    val ring by animateColorAsState(Qt.Text.copy(alpha = if (hovered && open) 0.95f else 0f), tween(Qt.QUICK_MS), label = "server ring")
    Row(
        Modifier.fillMaxWidth().clip(Qt.Corner).background(bg).border(2.dp, ring, Qt.Corner)
            .clickable(interactionSource = source, indication = null, enabled = open, onClick = onOpen)
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .testTag(NetworkTags.SERVER),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        QtIcon(QtIcons.Server, size = 56.dp, tint = if (open) Qt.Text else Qt.Faint)
        Spacer(Modifier.width(28.dp))
        Column(Modifier.weight(1f).alpha(if (open) 1f else 0.55f)) {
            Text(server.name, style = MaterialTheme.typography.titleMedium, color = Qt.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val status = when (server.online) {
                true -> null
                false -> "Not answering"
                null -> if (checking) "Checking…" else "Not asked yet"
            }
            val line = listOfNotNull(server.detail, status).joinToString(" · ")
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (server.online == false) {
            Spacer(Modifier.width(20.dp))
            QtButton("Forget", icon = QtIcons.Close, onClick = onForget)
        }
    }
}

/** Where a test finds a server's row. */
object NetworkTags {
    const val SERVER = "network-server"
}
