package com.questtube.youtube.watch

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shapes trimmed from a TV `next` response seen 17 Dec 2026. Names and IDs are invented. */
class TvWatchParserTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun tile(id: String) =
        """{"tileRenderer":{"contentType":"TILE_CONTENT_TYPE_VIDEO","contentId":"$id","metadata":{"tileMetadataRenderer":{"title":{"simpleText":"R $id"}}},"onSelectCommand":{"watchEndpoint":{"videoId":"$id"}}}}"""

    private fun next(commentsPanel: String) = json(
        """{
          "contents":{"singleColumnWatchNextResults":{
            "results":{"results":{"contents":[{"itemSectionRenderer":{"contents":[{"videoMetadataRenderer":{
              "videoId":"vvvvvvvvvv1","title":{"runs":[{"text":"A test video"}]},"dateText":{"simpleText":"17y ago"},
              "publishedTimeText":{"simpleText":"Published on Oct 25, 2009"},
              "viewCount":{"videoViewCountRenderer":{"viewCount":{"simpleText":"1,234 views"}}},
              "owner":{"videoOwnerRenderer":{"title":{"simpleText":"Some Channel"},
                "thumbnail":{"thumbnails":[{"url":"https://yt3.example/small"},{"url":"https://yt3.example/big"}]},
                "navigationEndpoint":{"browseEndpoint":{"browseId":"UCxxxxxxxxxxxxxxxxxxxxxx"}},
                "subscriberCountText":{"simpleText":"4.5M subscribers"},
                "subscribeButton":{"subscribeButtonRenderer":{"subscribed":true,"channelId":"UCxxxxxxxxxxxxxxxxxxxxxx"}}}}}}]}}]}},
            "pivot":{"sectionListRenderer":{
              "contents":[{"shelfRenderer":{"content":{"horizontalListRenderer":{"items":[${tile("r0000000001")},${tile("r0000000002")}]}}}}],
              "continuations":[{"nextContinuationData":{"continuation":"RELATED_2"}}]}}}},
          "transportControls":{"transportControlsRenderer":{"buttons":[
            {"button":{"toggleButtonRenderer":{"isToggled":false}}},
            {"button":{"likeButtonRenderer":{"likeStatus":"DISLIKE","likesAllowed":true}}}]}},
          "engagementPanels":[
            $commentsPanel,
            {"engagementPanelSectionListRenderer":{"content":{"structuredDescriptionContentRenderer":{"items":[
              {"videoDescriptionHeaderRenderer":{"factoid":[
                {"factoidRenderer":{"value":{"simpleText":"19M"},"label":{"simpleText":"Likes"}}},
                {"factoidRenderer":{"value":{"simpleText":"1,234"},"label":{"simpleText":"Views"}}}]}},
              {"expandableVideoDescriptionBodyRenderer":{"descriptionBodyText":{"runs":[{"text":"Line one.\n"},{"text":"Line two."}]}}}]}}}}
          ]
        }"""
    )

    private val commentsOn = """{"engagementPanelSectionListRenderer":{"panelIdentifier":"comment-item-section",
        "header":{"engagementPanelTitleHeaderRenderer":{"title":{"runs":[{"text":"Comments"}]},"contextualInfo":{"runs":[{"text":"2.4M"}]}}},
        "content":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"continuations":[{"reloadContinuationData":{"continuation":"COMMENTS_1"}}]}}]}}}}"""

    @Test
    fun readsDetails() {
        val d = TvWatchParser.watch(next(commentsOn))!!.details
        assertEquals("vvvvvvvvvv1", d.id)
        assertEquals("A test video", d.title)
        assertEquals("Some Channel", d.channel)
        assertEquals("UCxxxxxxxxxxxxxxxxxxxxxx", d.channelId)
        assertEquals("https://yt3.example/big", d.channelThumbnailUrl)
        assertEquals("4.5M subscribers", d.subscribers)
        assertEquals(true, d.subscribed)
        assertEquals("1,234 views", d.views)
        assertEquals("Published on Oct 25, 2009", d.published)
        assertEquals("19M", d.likes)
        assertEquals("Line one.\nLine two.", d.description)
        assertEquals("2.4M", d.commentCount)
        assertEquals(Rating.DISLIKE, d.rating)
    }

    @Test
    fun readsRelatedFromThePivotWithItsNextPage() {
        val related = TvWatchParser.watch(next(commentsOn))!!.related
        assertEquals(listOf("r0000000001", "r0000000002"), related.items.map { it.id })
        assertEquals("RELATED_2", related.continuation)
    }

    @Test
    fun commentsOnGivesTheFirstPageToken() {
        assertEquals(CommentsState.Available("COMMENTS_1"), TvWatchParser.watch(next(commentsOn))!!.comments)
    }

    @Test
    fun commentsPanelWithoutATokenMeansOff() {
        val off = """{"engagementPanelSectionListRenderer":{"panelIdentifier":"comment-item-section",
            "content":{"sectionListRenderer":{"contents":[{"itemSectionRenderer":{"contents":[
              {"messageRenderer":{"text":{"runs":[{"text":"Comments are turned off."}]}}}]}}]}}}}"""
        assertEquals(CommentsState.Off("Comments are turned off."), TvWatchParser.watch(next(off))!!.comments)
    }

    @Test
    fun noCommentsPanelAtAllMeansOff() {
        val page = TvWatchParser.watch(next("""{"engagementPanelSectionListRenderer":{"panelIdentifier":"something-else"}}"""))!!
        assertEquals(CommentsState.Off(null), page.comments)
        assertNull(page.details.commentCount)
    }

    @Test
    fun readsACommentPage() {
        val root = json(
            """{"continuationContents":{"itemSectionContinuation":{
                 "contents":[
                   {"handoffInstructionRenderer":{"text":{"runs":[{"text":"Open the app to comment."}]}}},
                   {"commentThreadRenderer":{"comment":{"commentRenderer":{"commentId":"c1","authorText":{"simpleText":"@someone"},
                     "contentText":{"runs":[{"text":"Nice "},{"text":"song"}]},"publishedTimeText":{"simpleText":"1 day ago"},
                     "voteCount":{"simpleText":"336"},"replyCount":11}}}},
                   {"commentThreadRenderer":{"comment":{"commentRenderer":{"commentId":"c2","contentText":{"simpleText":"Second"}}}}}],
                 "continuations":[{"nextContinuationData":{"continuation":"COMMENTS_2"}}]}}}"""
        )
        val page = TvWatchParser.comments(root)
        assertEquals(listOf("c1", "c2"), page.comments.map { it.id })
        assertEquals(Comment("c1", "@someone", "Nice song", "1 day ago", "336", 11), page.comments[0])
        assertEquals(0, page.comments[1].replyCount)
        assertEquals("COMMENTS_2", page.continuation)
    }

    @Test
    fun notAWatchResponseGivesNull() {
        assertNull(TvWatchParser.watch(json("""{"contents":{}}""")))
        assertTrue(TvWatchParser.comments(json("{}")).comments.isEmpty())
    }
}
