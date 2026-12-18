package com.questtube.playback

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException

/**
 * Debug only (P5-9 check): wraps the HTTP source so the `drop-connection` command can make every new
 * request fail as a lost connection would, without touching the headset's Wi-Fi. Nothing reaches YouTube
 * while dropped.
 */
@OptIn(UnstableApi::class)
class DroppableDataSource(private val upstream: DataSource) : DataSource {
    override fun addTransferListener(transferListener: TransferListener) = upstream.addTransferListener(transferListener)

    override fun open(dataSpec: DataSpec): Long {
        if (System.currentTimeMillis() < droppedUntil) {
            throw HttpDataSource.HttpDataSourceException(
                IOException("debug: connection dropped"), dataSpec,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, HttpDataSource.HttpDataSourceException.TYPE_OPEN,
            )
        }
        return upstream.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = upstream.read(buffer, offset, length)
    override fun getUri(): Uri? = upstream.uri
    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders
    override fun close() = upstream.close()

    companion object {
        /** Wall-clock time until which requests fail. */
        @Volatile var droppedUntil = 0L
    }
}
