package com.questtube.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.questtube.youtube.ClientProfiles

/**
 * R29 (P7-5, your choice of 18 Dec 2026): asks for a `VISIONOS` stream in bounded pieces of at most
 * [chunkBytes], one request after another, as yt-dlp does (10 MiB, `CHUNK_SIZE` in yt-dlp's YouTube
 * extractor). The player still sees one continuous read. A 4K segment used to go out as one 17 MB request.
 * Requests of unknown length, and every other URL, pass straight through.
 */
@UnstableApi
class ChunkedDataSource(private val upstream: DataSource, private val chunkBytes: Long) : DataSource {

    class Factory(private val upstream: DataSource.Factory, private val chunkBytes: Long = CHUNK_BYTES) : DataSource.Factory {
        override fun createDataSource(): DataSource = ChunkedDataSource(upstream.createDataSource(), chunkBytes)
    }

    private var whole: DataSpec? = null
    private var passThrough = false
    private var offset = 0L     // bytes of [whole] already read
    private var chunkLeft = 0L  // bytes left in the open piece

    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        val chunked = dataSpec.length != C.LENGTH_UNSET.toLong() &&
            dataSpec.uri.path?.startsWith("/videoplayback") == true &&
            ClientProfiles.streamUserAgent(dataSpec.uri.toString()) != null
        if (!chunked) {
            passThrough = true
            return upstream.open(dataSpec)
        }
        passThrough = false
        whole = dataSpec
        offset = 0
        openPiece()
        return dataSpec.length
    }

    private fun openPiece() {
        val spec = whole!!
        val length = minOf(chunkBytes, spec.length - offset)
        upstream.open(spec.subrange(offset, length))
        chunkLeft = length
    }

    override fun read(buffer: ByteArray, bufferOffset: Int, length: Int): Int {
        if (passThrough) return upstream.read(buffer, bufferOffset, length)
        val spec = whole ?: return C.RESULT_END_OF_INPUT
        if (length == 0) return 0
        if (offset >= spec.length) return C.RESULT_END_OF_INPUT
        if (chunkLeft == 0L) {
            upstream.close()
            openPiece()
        }
        val n = upstream.read(buffer, bufferOffset, minOf(length.toLong(), chunkLeft).toInt())
        if (n == C.RESULT_END_OF_INPUT) return n
        chunkLeft -= n
        offset += n
        return n
    }

    override fun getUri(): Uri? = upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        whole = null
        upstream.close()
    }

    companion object {
        /** yt-dlp's `CHUNK_SIZE = 10 << 20`. */
        const val CHUNK_BYTES = 10L shl 20
    }
}
