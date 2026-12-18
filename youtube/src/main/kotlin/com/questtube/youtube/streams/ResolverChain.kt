package com.questtube.youtube.streams

/**
 * The resolver chain (architecture 4.5): tries each resolver in order. A bot check takes that resolver
 * out for [botCheckPauseMs], since it is about the address and every request would meet it, and the chain
 * moves on. No resolver is ever asked twice for one video. A bot check on a request sent without a
 * visitor ID only moves on: it is the fresh-install refusal of P2-2, and the next request carries the ID
 * it handed out.
 *
 * P7-2, chain health: when a resolver fails with an error and a later one then opens the same video, the
 * failing one is broken while YouTube is reachable, so it goes to the back of the order for [demoteMs].
 * When every resolver fails (no network, say) nobody is demoted. The order you set (D1) comes back by
 * itself. [health] says what each resolver last did, for the diagnostics page.
 */
class ResolverChain(
    private val resolvers: List<StreamResolver>,
    private val botCheckPauseMs: Long = 30 * 60_000L,
    private val demoteMs: Long = 10 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) : StreamResolver {
    override val name = "chain"
    private val pausedUntil = HashMap<String, Long>()
    private val demotedUntil = HashMap<String, Long>()
    private val lastOk = HashMap<String, Long>()
    private val lastFailure = HashMap<String, Pair<Long, String>>()

    /** The resolver that gave the last video its streams, or null before any did. */
    @Volatile var lastUsed: String? = null
        private set

    /** One resolver's state, for the diagnostics page. Times are epoch millis. */
    data class Health(
        val name: String,
        val pausedUntilMs: Long?,
        val demotedUntilMs: Long?,
        val lastOkMs: Long?,
        val lastFailureMs: Long?,
        val lastFailure: String?,
    )

    /** Every resolver in the order the next video would try them, with what each last did. */
    fun health(): List<Health> = synchronized(this) {
        order().map { r ->
            val now = clock()
            Health(
                r.name,
                pausedUntil[r.name]?.takeIf { it > now },
                demotedUntil[r.name]?.takeIf { it > now },
                lastOk[r.name],
                lastFailure[r.name]?.first,
                lastFailure[r.name]?.second,
            )
        }
    }

    /** The order for the next video: your order, with demoted resolvers moved to the back. */
    private fun order(): List<StreamResolver> {
        val now = clock()
        val (behind, ahead) = resolvers.partition { (demotedUntil[it.name] ?: 0) > now }
        return ahead + behind
    }

    override suspend fun resolve(videoId: String): ResolvedStreams {
        val failures = mutableListOf<StreamException>()
        val erred = mutableListOf<String>()
        for (r in synchronized(this) { order() }) {
            val until = synchronized(this) { pausedUntil[r.name] }
            if (until != null && clock() < until) continue
            try {
                val streams = r.resolve(videoId)
                synchronized(this) {
                    val now = clock()
                    lastOk[r.name] = now
                    for (name in erred) demotedUntil[name] = now + demoteMs
                }
                lastUsed = r.name
                return streams
            } catch (e: StreamException) {
                failures += e
                synchronized(this) {
                    lastFailure[r.name] = clock() to "${e.failure}: ${e.message?.take(120)}"
                    if (e.failure == StreamFailure.BOT_CHECK && !e.withoutVisitorId) {
                        pausedUntil[r.name] = clock() + botCheckPauseMs
                    }
                }
                if (e.failure == StreamFailure.ERROR) erred += r.name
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
