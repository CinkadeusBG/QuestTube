package com.questtube.playback

import com.questtube.playback.FileTracks.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** P10-6: what a file holds, and what the screen says when the headset has no decoder for it. */
class FileTracksTest {
    private val h264 = Track("video/avc", playable = true, chosen = true, width = 1920, height = 1080, frameRate = 23.976f)
    private val opus = Track("audio/opus", playable = true, chosen = true, channels = 2)

    @Test fun anOrdinaryFilePlaysAndSaysWhatItIs() {
        val t = FileTracks(listOf(h264), listOf(opus))
        assertNull(t.cantPlayReason()); assertNull(t.silentReason())
        assertEquals("H.264 · 1920×1080 · 23.976 fps", t.pictureLine())
        assertEquals("Opus · stereo", t.soundLine())
        assertEquals(1920 to 1080, t.shownSize)
    }

    @Test fun aPictureWithNoDecoderCannotPlayAndTheReasonNamesIt() {
        val t = FileTracks(listOf(Track("video/mpeg2", playable = false, chosen = false, width = 720, height = 576)), listOf(opus))
        assertTrue(t.pictureCantPlay)
        assertEquals("This file can't play here: the headset has no decoder for its picture (MPEG-2).", t.cantPlayReason())
        assertNull(t.silentReason()) // one reason at a time: the picture's
        assertEquals("MPEG-2 · 720×576", t.pictureLine())
    }

    @Test fun soundWithNoDecoderIsItsOwnReasonAndThePictureStillCan() {
        val t = FileTracks(listOf(h264), listOf(Track("audio/vnd.dts", playable = false, chosen = false, channels = 6)))
        assertNull(t.cantPlayReason())
        assertEquals("The headset has no decoder for this file's sound (DTS).", t.silentReason())
        assertEquals("DTS · 5.1", t.soundLine())
    }

    @Test fun oneSoundTrackThatPlaysIsEnough() {
        val t = FileTracks(listOf(h264), listOf(
            Track("audio/true-hd", playable = false, chosen = false, channels = 8),
            Track("audio/ac3", playable = true, chosen = true, channels = 6),
        ))
        assertFalse(t.soundCantPlay); assertNull(t.silentReason())
        assertEquals("Dolby Digital · 5.1", t.soundLine())
    }

    @Test fun aFileWithNoSoundIsNotAProblem() {
        val t = FileTracks(listOf(h264), emptyList())
        assertNull(t.silentReason()); assertNull(t.soundLine())
    }

    @Test fun theShownSizeSquaresThePixelsAndTurnsThePicture() {
        // Anamorphic DVD-style video: 720×576 with wide pixels is shown 1024 wide.
        assertEquals(1024 to 576, FileTracks(listOf(h264.copy(width = 720, height = 576, pixelRatio = 1.4222f)), emptyList()).shownSize)
        // A phone's upright video is stored on its side.
        assertEquals(1080 to 1920, FileTracks(listOf(h264.copy(rotation = 90)), emptyList()).shownSize)
        assertNull(FileTracks(listOf(h264.copy(width = 0, height = 0)), emptyList()).shownSize)
        assertNull(FileTracks(emptyList(), listOf(opus)).shownSize)
    }

    @Test fun hdrAndWholeFrameRatesRead() {
        assertEquals("HEVC · 3840×2160 · 24 fps · HDR",
            FileTracks(listOf(Track("video/hevc", true, true, 3840, 2160, 24f, hdr = true)), emptyList()).pictureLine())
    }

    @Test fun anUnknownCodecIsShownAsItIs() {
        assertEquals("x-strange", CodecNames.of("video/x-strange"))
        assertEquals("unknown", CodecNames.of(null))
    }

    @Test fun whyAFileStopped() {
        assertEquals("The media server didn't send this file (HTTP 404).", Failures.file(404, "ERROR_CODE_IO_BAD_HTTP_STATUS"))
        assertEquals("This file can't play here: the player can't read this kind of file.", Failures.file(null, "ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED"))
        assertEquals("This file can't play here: the headset couldn't decode it.", Failures.file(null, "ERROR_CODE_DECODER_INIT_FAILED"))
        assertEquals("This file can't play here: the headset couldn't decode it.", Failures.file(null, "ERROR_CODE_DECODING_FAILED"))
        assertEquals("This file can't play here.", Failures.file(null, "ERROR_CODE_UNSPECIFIED"))
    }
}
