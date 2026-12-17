package com.questtube.youtube.streams

/**
 * A static DASH manifest for one video and one audio stream, each a single file addressed by byte ranges
 * (`SegmentBase` with the index and initialization ranges YouTube gives). The player reads the index and
 * then fetches each segment as its own ranged request, which is the chunked download P1-6 measured.
 */
object DashManifest {
    fun build(selection: Selection, durationSeconds: Long): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
        append("""<MPD xmlns="urn:mpeg:dash:schema:mpd:2011" profiles="urn:mpeg:dash:profile:isoff-on-demand:2011" """)
        append("""type="static" mediaPresentationDuration="PT${durationSeconds}S" minBufferTime="PT2S">""").append('\n')
        append("""<Period start="PT0S">""").append('\n')
        adaptationSet(0, selection.video)
        adaptationSet(1, selection.audio)
        append("</Period>\n</MPD>\n")
    }

    private fun StringBuilder.adaptationSet(id: Int, f: StreamFormat) {
        val mime = f.mimeType!!.substringBefore(';').trim()
        val codecs = f.mimeType.substringAfter("codecs=\"", "").substringBefore('"')
        append("""<AdaptationSet id="$id" mimeType="${xml(mime)}" subsegmentAlignment="true">""").append('\n')
        append("""<Representation id="${f.itag}" codecs="${xml(codecs)}" bandwidth="${f.bitrate ?: 0}"""")
        if (f.isVideo) {
            append(""" width="${f.width}" height="${f.height}"""")
            f.fps?.let { append(""" frameRate="$it"""") }
        }
        // Sample rate and channels are left to the container's own headers.
        append(">\n")
        append("<BaseURL>").append(xml(f.url!!)).append("</BaseURL>\n")
        val index = f.indexRange!!
        val init = f.initRange!!
        append("""<SegmentBase indexRange="${index.first}-${index.last}">""")
        append("""<Initialization range="${init.first}-${init.last}"/></SegmentBase>""").append('\n')
        append("</Representation>\n</AdaptationSet>\n")
    }

    private fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
}
