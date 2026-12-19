package com.questtube.youtube.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Shapes trimmed from the TV client's reel answers of 19 Dec 2026 (issue #25); IDs and tokens made up. */
class ShortsParserTest {
    private fun json(s: String) = Json.parseToJsonElement(s).jsonObject

    private fun entry(id: String) = """{"command": {"reelWatchEndpoint": {"videoId": "$id", "playerParams": "x",
        "thumbnail": {"thumbnails": [{"url": "https://i.ytimg.com/vi/$id/frame0.jpg", "width": 1080, "height": 1920}]},
        "overlay": {"reelPlayerOverlayRenderer": {}}}}, "trackingParams": "t"}"""

    @Test fun theStartGivesTheFirstShortAndTheSequenceToken() {
        val s = ShortsParser.start(json("""{"replacementEndpoint": {"reelWatchEndpoint": {"videoId": "short000001",
            "thumbnail": {"thumbnails": [{"url": "https://i.ytimg.com/vi/short000001/frame0.jpg"}]}}},
            "sequenceContinuation": "SEQ1"}"""))
        assertEquals("short000001", s.first?.id)
        assertEquals("https://i.ytimg.com/vi/short000001/frame0.jpg", s.first?.thumbnailUrl)
        assertEquals("SEQ1", s.sequence)
    }

    @Test fun aSequencePageListsItsShortsInOrderWithTheNextToken() {
        val p = ShortsParser.sequence(json("""{"entries": [${entry("short000002")}, ${entry("short000003")}, {"command": {}}],
            "continuation": "SEQ2"}"""))
        assertEquals(listOf("short000002", "short000003"), p.items.map { it.id })
        assertEquals("SEQ2", p.continuation)
        // Entries carry no title: it comes with the Short's details when it plays.
        assertEquals("", p.items.first().title)
    }

    @Test fun theNextTokenIsAlsoReadFromAContinuationCommand() {
        val p = ShortsParser.sequence(json("""{"entries": [${entry("short000004")}],
            "continuationEndpoint": {"continuationCommand": {"token": "SEQ3", "request": "CONTINUATION_REQUEST_TYPE_REEL_WATCH_SEQUENCE"}}}"""))
        assertEquals("SEQ3", p.continuation)
    }

    @Test fun noTokenMeansTheEnd() {
        assertNull(ShortsParser.sequence(json("""{"entries": [${entry("short000005")}]}""")).continuation)
        val s = ShortsParser.start(json("""{"status": "REEL_ITEM_WATCH_STATUS_SUCCEEDED"}"""))
        assertNull(s.first); assertNull(s.sequence)
    }
}
