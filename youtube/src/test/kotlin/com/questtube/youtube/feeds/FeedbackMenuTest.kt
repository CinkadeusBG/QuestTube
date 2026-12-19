package com.questtube.youtube.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issues #20, #21. Shapes trimmed by hand from TV captures of 17 Dec 2026; tokens replaced. */
class FeedbackMenuTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private val inlineTile = json("""
        {"contentId":"vidvidvid01","contentType":"TILE_CONTENT_TYPE_VIDEO",
         "metadata":{"tileMetadataRenderer":{"title":{"simpleText":"A video"}}},
         "onSelectCommand":{"watchEndpoint":{"videoId":"vidvidvid01"}},
         "onLongPressCommand":{"showMenuCommand":{"menu":{"menuRenderer":{"items":[
           {"menuNavigationItemRenderer":{"text":{"runs":[{"text":"Play"}]}}},
           {"menuServiceItemRenderer":{"text":{"runs":[{"text":"Save to Watch later"}]},
             "serviceEndpoint":{"playlistEditEndpoint":{"playlistId":"WL"}}}},
           {"menuServiceItemRenderer":{"text":{"runs":[{"text":"Not interested"}]},
             "serviceEndpoint":{"feedbackEndpoint":{"feedbackToken":"NI_TOKEN","uiActions":{"hideEnclosingContainer":true}}}}},
           {"menuServiceItemRenderer":{"text":{"runs":[{"text":"Don't recommend channel"}]},
             "command":{"openPopupAction":{"popup":{"overlaySectionRenderer":{"overlay":{"overlayTwoPanelRenderer":{"actionPanel":{"overlayPanelRenderer":{
               "content":{"overlayPanelItemListRenderer":{"items":[
                 {"compactLinkRenderer":{"title":{"runs":[{"text":"Confirm"}]},"serviceEndpoint":{"commandExecutorCommand":{"commands":[
                   {"feedbackEndpoint":{"feedbackToken":"DRC_TOKEN"}},{"signalAction":{"signal":"CLOSE_POPUP"}}]}}}},
                 {"compactLinkRenderer":{"title":{"runs":[{"text":"Go back"}]},"serviceEndpoint":{"signalAction":{"signal":"POPUP_BACK"}}}}
               ]}}}}}}}}}}}}
         ]}}}}}
    """)

    @Test
    fun inlineMenuGivesBothTokens() {
        val f = FeedbackMenu.fromTile(inlineTile) as TileFeedback.Tokens
        assertEquals("NI_TOKEN", f.notInterested)
        assertEquals("DRC_TOKEN", f.dontRecommendChannel)
        // The parser hands it on with the video.
        assertEquals(f, (TvFeedParser.tile(inlineTile) as VideoItem).feedback)
    }

    @Test
    fun homeTileNamesItsPanel() {
        val tile = json("""{"onLongPressCommand":{"showEngagementPanelEndpoint":{"identifier":{"tag":"PAcontext_menu"},"globalConfiguration":{"params":"PANEL_PARAMS"}}}}""")
        assertEquals(TileFeedback.Panel("PANEL_PARAMS"), FeedbackMenu.fromTile(tile))
    }

    @Test
    fun aMenuWithoutEitherOffersNothing() {
        val tile = json("""{"onLongPressCommand":{"showMenuCommand":{"menu":{"menuRenderer":{"items":[
            {"menuNavigationItemRenderer":{"text":{"runs":[{"text":"Go to channel"}]}}}]}}}}}""")
        assertNull(FeedbackMenu.fromTile(tile))
        assertNull(FeedbackMenu.fromTile(json("{}")))
    }

    @Test
    fun panelMenuTitledByViewModels() {
        val panel = json("""{"items":[
            {"listItemViewModel":{"title":{"content":"Not interested"},"rendererContext":{"commandContext":{"onTap":{"innertubeCommand":{"feedbackEndpoint":{"feedbackToken":"P_NI"}}}}}}},
            {"listItemViewModel":{"title":{"content":"Don’t recommend channel"},"rendererContext":{"commandContext":{"onTap":{"innertubeCommand":{"feedbackEndpoint":{"feedbackToken":"P_DRC"}}}}}}}
        ]}""")
        val t = FeedbackMenu.tokens(panel)
        assertEquals("P_NI", t.notInterested)
        assertEquals("P_DRC", t.dontRecommendChannel)
    }

    @Test
    fun tokensStayOutOfToString() {
        assertFalse(TileFeedback.Tokens("NI_TOKEN", null).toString().contains("NI_TOKEN"))
    }

    @Test
    fun processedFlag() {
        assertTrue(FeedbackMenu.processed(json("""{"feedbackResponses":[{"isProcessed":true}]}""")))
        assertFalse(FeedbackMenu.processed(json("""{"feedbackResponses":[{"isProcessed":false}]}""")))
        assertTrue(FeedbackMenu.processed(json("""{"responseContext":{}}""")))
    }
}
