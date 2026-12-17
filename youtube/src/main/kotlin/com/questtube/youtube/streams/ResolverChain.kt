package com.questtube.youtube.streams

/**
 * The resolver chain (architecture 4.5): tries each resolver in order. A bot check takes that resolver
 * out for [botCheckPauseMs], since it is about the address and every request would meet it, and the chain
 * moves on. No resolver is ever asked twice for one video. A bot check on a request sent without a
 * visitor ID only moves on: it is the fresh-install refusal of P2-2, and the next request carries the ID
 * it handed out.
 */
class ResolverChain(
    private val resolvers: List<StreamResolver>,
    private val botCheckPauseMs: Long = 30 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) : StreamResolver {
    override val name = "chain"
    private val pausedUntil = HashMap<String, Long>()

    override suspend fun resolve(videoId: String): ResolvedStreams {
        val failures = mutableListOf<StreamException>()
        for (r in resolvers) {
            val until = synchronized(pausedUntil) { pausedUntil[r.name] }
            if (until != null && clock() < until) continue
            try {
                return r.resolve(videoId)
            } catch (e: StreamException) {
                failures += e
                if (e.failure == StreamFailure.BOT_CHECK && !e.withoutVisitorId) {
                    synchronized(pausedUntil) { pausedUntil[r.name] = clock() + botCheckPauseMs }
                }
                // Unplayable is about the video: the next resolver may still open it (it did not in P1-6,
                // but it costs one request to know).
            }
        }
        val worst = failures.firstOrNull { it.failure == StreamFailure.UNPLAYABLE }
            ?: failures.firstOrNull()
            ?: StreamException(StreamFailure.BOT_CHECK, "every resolver is paused after a bot check")
        throw worst
    }
}
