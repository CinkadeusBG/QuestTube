package com.questtube.state

import com.questtube.state.Engagement.Write
import com.questtube.youtube.watch.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EngagementTest {
    @Test fun likeAndDislikeToggleAndReplaceEachOther() {
        val none = Engagement(rating = Rating.INDIFFERENT)
        assertEquals(Write.Rate(Rating.LIKE), none.pressLike())
        val liked = none.applying(none.pressLike()!!).done(Write.Rate(Rating.LIKE))
        assertEquals(Write.Rate(Rating.INDIFFERENT), liked.pressLike())
        assertEquals(Write.Rate(Rating.DISLIKE), liked.pressDislike())
    }

    @Test fun showsAtOnceAndIgnoresPressesWhileInFlight() {
        val e = Engagement(rating = Rating.INDIFFERENT, saved = false)
        val w = e.pressLike()!!
        val shown = e.applying(w)
        assertEquals(Rating.LIKE, shown.rating)
        assertNull("a second press sends nothing", shown.pressLike())
        assertNull(shown.pressDislike())
        // Other kinds are independent.
        assertEquals(Write.Save(true), shown.pressSave())
    }

    @Test fun aFailedWriteRollsBackOnlyItsOwnField() {
        val before = Engagement(rating = Rating.INDIFFERENT, subscribed = false, saved = false)
        val like = before.pressLike()!!
        val save = before.pressSave()!!
        val both = before.applying(like).applying(save).done(save)
        val after = both.rolledBack(like, before)
        assertEquals(Rating.INDIFFERENT, after.rating)
        assertEquals(true, after.saved)
        assertEquals(emptySet<Engagement.Kind>(), after.pending)
    }

    @Test fun unknownStatesPressToOn() {
        val e = Engagement()
        assertEquals(Write.Subscribe(true), e.pressSubscribe())
        assertEquals(Write.Save(true), e.pressSave())
        assertEquals(Write.Rate(Rating.LIKE), e.pressLike())
    }
}
