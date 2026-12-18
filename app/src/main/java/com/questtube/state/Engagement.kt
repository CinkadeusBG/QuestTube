package com.questtube.state

import com.questtube.youtube.watch.Rating

/**
 * Your standing with the video being watched (P5-6): its rating, whether you subscribe to its channel, and
 * whether it is in Watch later. Null means the app does not know. [pending] names the writes in flight;
 * a press on one of those is ignored, so taps never queue up requests.
 */
data class Engagement(
    val rating: Rating? = null,
    val subscribed: Boolean? = null,
    val saved: Boolean? = null,
    val pending: Set<Kind> = emptySet(),
) {
    enum class Kind { RATING, SUBSCRIPTION, SAVE }

    /** One write: what to send, and the state shown at once while it goes. */
    sealed interface Write {
        val kind: Kind
        data class Rate(val rating: Rating) : Write { override val kind get() = Kind.RATING }
        data class Subscribe(val on: Boolean) : Write { override val kind get() = Kind.SUBSCRIPTION }
        data class Save(val on: Boolean) : Write { override val kind get() = Kind.SAVE }
    }

    /** Like toggles: a liked video goes back to no rating; anything else becomes liked. */
    fun pressLike(): Write? = if (Kind.RATING in pending) null else Write.Rate(if (rating == Rating.LIKE) Rating.INDIFFERENT else Rating.LIKE)

    fun pressDislike(): Write? = if (Kind.RATING in pending) null else Write.Rate(if (rating == Rating.DISLIKE) Rating.INDIFFERENT else Rating.DISLIKE)

    fun pressSubscribe(): Write? = if (Kind.SUBSCRIPTION in pending) null else Write.Subscribe(subscribed != true)

    fun pressSave(): Write? = if (Kind.SAVE in pending) null else Write.Save(saved != true)

    /** Shown at once: the write's outcome, marked pending. */
    fun applying(w: Write): Engagement = when (w) {
        is Write.Rate -> copy(rating = w.rating)
        is Write.Subscribe -> copy(subscribed = w.on)
        is Write.Save -> copy(saved = w.on)
    }.let { it.copy(pending = it.pending + w.kind) }

    /** The write went through: no longer pending. */
    fun done(w: Write): Engagement = copy(pending = pending - w.kind)

    /** The write failed: that field goes back to what it was [before], the others stay. */
    fun rolledBack(w: Write, before: Engagement): Engagement = when (w) {
        is Write.Rate -> copy(rating = before.rating)
        is Write.Subscribe -> copy(subscribed = before.subscribed)
        is Write.Save -> copy(saved = before.saved)
    }.let { it.copy(pending = it.pending - w.kind) }
}
