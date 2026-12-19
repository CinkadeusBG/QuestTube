package com.questtube.ui

import android.app.Application
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Issue #17: the seek bar is the same composable from one video to the next, and its pointer block keeps
 * running across them. A drop has to land in the video playing now. Before the fix it landed at that
 * fraction of the first video the bar was used on.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TransportBarSeekTest {
    /** The Compose rule hosts the bar in a plain activity, which the app's manifest does not declare. */
    @get:Rule(order = 0)
    val hostActivity = object : ExternalResource() {
        override fun before() {
            val app = ApplicationProvider.getApplicationContext<Application>()
            shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName(app.packageName, ComponentActivity::class.java.name))
        }
    }

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private val settings = PlayerSettings(emptyList(), null, 1f, false, {}, {}, {})

    @Test
    fun aDropOnALaterVideoLandsInThatVideo() {
        // The player: the bar reads it, as it reads the real one, and is never told the video changed.
        var durationMs = HALF_HOUR_MS
        val seeks = mutableListOf<Long>()
        compose.setContent {
            TransportBar(
                read = { TransportSnapshot(positionMs = 0, durationMs = durationMs, bufferedMs = 0, playing = true) },
                onSeekTo = { seeks += it },
                settings = settings,
                menuOpen = false,
                onMenu = {},
            )
        }

        dropAtTheMiddle()
        assertEquals(1, seeks.size)
        assertNear(HALF_HOUR_MS / 2, seeks[0], HALF_HOUR_MS)

        // The next video starts. The bar picks up its length on its next poll and draws again.
        durationMs = THREE_HOURS_MS
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()

        dropAtTheMiddle()
        assertEquals(2, seeks.size)
        assertNear(THREE_HOURS_MS / 2, seeks[1], THREE_HOURS_MS)
    }

    @Test
    fun aDropTheMomentTheVideoChangesLandsInTheNewVideo() {
        // The drop comes before the bar's next poll, so nothing has been composed with the new length yet.
        var durationMs = HALF_HOUR_MS
        val seeks = mutableListOf<Long>()
        compose.setContent {
            TransportBar(
                read = { TransportSnapshot(positionMs = 0, durationMs = durationMs, bufferedMs = 0, playing = true) },
                onSeekTo = { seeks += it },
                settings = settings,
                menuOpen = false,
                onMenu = {},
            )
        }
        dropAtTheMiddle()

        durationMs = THREE_HOURS_MS
        dropAtTheMiddle()
        assertEquals(2, seeks.size)
        assertNear(THREE_HOURS_MS / 2, seeks[1], THREE_HOURS_MS)
    }

    private fun dropAtTheMiddle() {
        compose.onNodeWithTag(SEEK_BAR_TAG).performTouchInput { down(center); up() }
        compose.waitForIdle()
    }

    /** Within a hundredth of the video: a pixel of rounding in the pointer's place is not the fault tested. */
    private fun assertNear(expectedMs: Long, actualMs: Long, durationMs: Long) =
        assertTrue("seek to $actualMs ms, expected about $expectedMs ms", abs(actualMs - expectedMs) <= durationMs / 100)

    private companion object {
        const val HALF_HOUR_MS = 1_818_000L
        const val THREE_HOURS_MS = 11_283_000L
    }
}
