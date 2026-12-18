package com.questtube.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchSpansTest {
    @Test fun steadyPlayIsReported() {
        assertEquals(WatchSpans.Span(30.0, 40.0), WatchSpans.span(30_000, 40_000, 10_000, 1f))
        // Double speed covers twice the video in the same wall time.
        assertEquals(WatchSpans.Span(30.0, 50.0), WatchSpans.span(30_000, 50_000, 10_000, 2f))
    }

    @Test fun aSeekIsNotReportedAsWatched() {
        assertNull("forward jump", WatchSpans.span(30_000, 95_000, 10_000, 1f))
        assertNull("step back", WatchSpans.span(30_000, 20_000, 10_000, 1f))
        assertNull("no progress (paused or stalled)", WatchSpans.span(30_000, 30_000, 10_000, 1f))
    }
}
