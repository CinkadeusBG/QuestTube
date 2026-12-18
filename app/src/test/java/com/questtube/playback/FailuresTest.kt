package com.questtube.playback

import com.questtube.youtube.streams.StreamFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FailuresTest {
    @Test fun youTubesReasonIsShownForAnUnplayableVideo() {
        assertEquals("This video is unavailable.",
            Failures.reason(StreamFailure.UNPLAYABLE, "NewPipe: ContentNotAvailableException: Got error ERROR: \"This video is unavailable\""))
        assertEquals("This video can't be played here.", Failures.reason(StreamFailure.UNPLAYABLE, "SomeException without a quoted reason"))
        assertEquals("This video can't be played here.", Failures.reason(StreamFailure.UNPLAYABLE, null))
        assertEquals("Couldn't load this video.", Failures.reason(StreamFailure.ERROR, "HTTP 500 at …"))
    }

    @Test fun aDroppedConnectionIsTriedThreeTimesWithGrowingWaits() {
        assertEquals(2_000L, Failures.networkRetryDelay(0))
        assertEquals(10_000L, Failures.networkRetryDelay(2))
        assertNull(Failures.networkRetryDelay(3))
    }
}
