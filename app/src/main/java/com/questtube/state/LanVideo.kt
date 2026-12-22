package com.questtube.state

/**
 * A video file on a media server on the local network (Phase 10, `planning/08-dlna.md`): what is needed to
 * play it and to say what it is. It is its own kind of thing to watch, never a YouTube video: nothing about
 * it is looked up on, or reported to, YouTube.
 *
 * [key] stands in for it wherever the app keeps a video by an id (the queue, the watched marks, the log).
 * It is a hash, so the file's name and place never reach the log through it.
 */
data class LanVideo(
    val key: String,
    val serverId: String,
    val objectId: String,
    val title: String,
    /** The file's plain http address on the server. Never logged. */
    val url: String,
    val mime: String? = null,
    val sizeBytes: Long? = null,
    val durationMs: Long? = null,
    /** The picture's size when the server says; many do not, and the player then reads it from the file. */
    val width: Int? = null,
    val height: Int? = null,
    /** The folder it was opened from, and the server's name, for the details panel. */
    val folder: String? = null,
    val server: String? = null,
) {
    init { require(LanKeys.isLan(key)) { "a LAN video's key starts with ${LanKeys.PREFIX}" } }

    /** The state is logged at every transition: the key only, never the title or the address. */
    override fun toString() = "LanVideo($key)"
}

/** Ids for things on a media server. They can never be mistaken for a YouTube id, which has no colon. */
object LanKeys {
    const val PREFIX = "lan:"

    fun isLan(id: String): Boolean = id.startsWith(PREFIX)

    /** The key of the entry [objectId] on the server [serverId]: the same every time, and it says nothing. */
    fun of(serverId: String, objectId: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-1").digest("$serverId\u0000$objectId".toByteArray())
        return PREFIX + digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
