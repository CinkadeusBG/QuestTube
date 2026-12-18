package com.questtube.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.questtube.browse.CommentPager
import com.questtube.state.Engagement
import com.questtube.youtube.watch.Rating
import com.questtube.input.stickScrollable
import com.questtube.youtube.watch.Comment
import com.questtube.youtube.watch.CommentsState
import com.questtube.youtube.watch.WatchPage

/**
 * What the app knows about the video being watched: the `next` response once it arrives, or why it
 * didn't. [comments] exists when the video has comments turned on.
 */
/** The left panel's account actions (P5-6) and what they show. [notice] says why a write was undone. */
data class DetailsActions(
    val engagement: Engagement,
    val notice: String?,
    val onLike: () -> Unit,
    val onDislike: () -> Unit,
    val onSubscribe: () -> Unit,
    val onSave: () -> Unit,
)

data class WatchInfo(
    val videoId: String,
    val page: WatchPage? = null,
    val error: String? = null,
    val comments: CommentPager? = null,
    /** Related videos (P5-4): the first page came with [page]; more on request. */
    val related: com.questtube.browse.FeedPager? = null,
)

/**
 * The left panel while watching (P5-3): title, counts, the channel row (opens the channel), a description
 * that expands, then comments, a page at a time. Comments are fetched only once the panel is [active]
 * (menus shown), so watching without opening the menus costs no comment requests.
 */
@Composable
fun VideoDetailsPanel(
    info: WatchInfo?,
    active: Boolean,
    listState: LazyListState,
    descriptionExpanded: MutableState<Boolean>,
    onChannel: (String) -> Unit,
    onRetry: () -> Unit,
    actions: DetailsActions,
) {
    QtTheme {
        Surface(Modifier.fillMaxSize(), color = Qt.Panel) {
            val page = info?.page
            when {
                info == null || (page == null && info.error == null) -> Centered { Text("Loading…", style = Body, color = Qt.Dim) }
                page == null -> Centered {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Couldn't load the details.", style = Body, color = Qt.Text)
                        QtButton("Try again", onClick = onRetry)
                    }
                }
                else -> Details(page, info.comments, active, listState, descriptionExpanded, onChannel, actions)
            }
        }
    }
}

@Composable
private fun Details(
    page: WatchPage,
    pager: CommentPager?,
    active: Boolean,
    listState: LazyListState,
    descriptionExpanded: MutableState<Boolean>,
    onChannel: (String) -> Unit,
    actions: DetailsActions,
) {
    val d = page.details
    val e = actions.engagement
    val comments = pager?.state?.collectAsState()?.value
    LaunchedEffect(pager, active) { if (active) pager?.start() }
    // The next page when the last few comments come into view.
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(nearEnd, comments?.comments?.size, active) { if (nearEnd && active) pager?.loadMore() }

    LazyColumn(
        Modifier.fillMaxSize().stickScrollable("details", listState),
        state = listState,
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { Text(d.title, style = Title, color = Qt.Text) }
        item {
            val counts = listOfNotNull(d.views, d.published?.removePrefix("Published on ")).joinToString(" · ")
            val likes = d.likes?.let { "$it likes" }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (counts.isNotEmpty()) Text(counts, style = Small, color = Qt.Dim)
                if (likes != null) Text(likes, style = Small, color = Qt.Dim)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val rating = e.rating
                    QtToggle("Like", rating == Rating.LIKE, Modifier.weight(1f), busy = Engagement.Kind.RATING in e.pending, onClick = actions.onLike)
                    QtToggle("Dislike", rating == Rating.DISLIKE, Modifier.weight(1f), busy = Engagement.Kind.RATING in e.pending, onClick = actions.onDislike)
                }
                QtToggle(if (e.saved == true) "Saved to Watch later" else "Save to Watch later", e.saved == true, Modifier.fillMaxWidth(),
                    busy = Engagement.Kind.SAVE in e.pending, onClick = actions.onSave)
                actions.notice?.let { Text(it, style = Small, color = Qt.Error) }
            }
        }
        d.channel?.let { name -> item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChannelRow(name, d.subscribers, d.channelThumbnailUrl, d.channelId?.let { id -> { onChannel(id) } })
                if (d.channelId != null) QtToggle(if (e.subscribed == true) "Subscribed" else "Subscribe", e.subscribed == true,
                    Modifier.fillMaxWidth(), busy = Engagement.Kind.SUBSCRIPTION in e.pending, onClick = actions.onSubscribe)
            }
        } }
        d.description?.takeIf { it.isNotBlank() }?.let { description -> item {
            Column(Modifier.fillMaxWidth().background(Qt.Raised, Qt.Corner).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    description,
                    style = Small,
                    color = Qt.Text,
                    maxLines = if (descriptionExpanded.value) Int.MAX_VALUE else 4,
                    overflow = TextOverflow.Ellipsis,
                )
                QtButton(if (descriptionExpanded.value) "Show less" else "Show more") { descriptionExpanded.value = !descriptionExpanded.value }
            }
        } }
        item {
            Text(listOfNotNull("Comments", d.commentCount).joinToString(" · "), style = Heading, color = Qt.Text, modifier = Modifier.padding(top = 8.dp))
        }
        when (val c = page.comments) {
            is CommentsState.Off -> item { Text(c.message ?: "Comments are turned off.", style = Small, color = Qt.Dim) }
            is CommentsState.Available -> {
                items(comments?.comments.orEmpty(), key = { it.id }) { CommentRow(it) }
                item {
                    when {
                        comments == null || comments.loading -> Text("Loading comments…", style = Small, color = Qt.Dim)
                        comments.error != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(if (comments.pages == 0) "Couldn't load comments." else "Couldn't load more comments.", style = Small, color = Qt.Error)
                            QtButton("Try again") { pager?.retry() }
                        }
                        comments.endReached && comments.comments.isEmpty() -> Text("No comments yet.", style = Small, color = Qt.Dim)
                        else -> Spacer(Modifier.size(1.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(name: String, subscribers: String?, avatar: String?, onClick: (() -> Unit)?) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (hovered && onClick != null) Qt.Hover else Color.Transparent, Qt.Corner)
            .let { m -> if (onClick != null) m.clickable(interactionSource = source, indication = null, onClick = onClick) else m }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(avatar, null, contentScale = ContentScale.Crop, modifier = Modifier.size(Qt.MinTarget).clip(CircleShape).background(Qt.Raised))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(name, style = Heading, color = Qt.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subscribers != null) Text(subscribers, style = Small, color = Qt.Dim)
        }
    }
}

@Composable
private fun CommentRow(c: Comment) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val head = listOfNotNull(c.author, c.published).joinToString(" · ")
        if (head.isNotEmpty()) Text(head, style = Small, color = Qt.Dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(c.text, style = Body, color = Qt.Text)
        val foot = listOfNotNull(c.likes?.takeIf { it.isNotBlank() && it != "0" }?.let { "$it likes" }, c.replyCount.takeIf { it > 0 }?.let { "$it replies" })
        if (foot.isNotEmpty()) Text(foot.joinToString(" · "), style = Small, color = Qt.Faint)
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { content() }

// The side panel is narrow (0.9 m), so its text is a step smaller than the screen's.
private val Title = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, lineHeight = 38.sp)
private val Heading = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Medium)
private val Body = TextStyle(fontSize = 24.sp, lineHeight = 32.sp)
private val Small = TextStyle(fontSize = 22.sp, lineHeight = 28.sp)
