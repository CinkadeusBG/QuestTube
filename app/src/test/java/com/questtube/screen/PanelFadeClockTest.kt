package com.questtube.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelFadeClockTest {
    private val ui = setOf(PanelId.LEFT, PanelId.TOP)

    @Test
    fun aPanelThatIsWantedIsVisibleAtOnce() {
        val clock = PanelFadeClock(outMs = 200)
        assertEquals(ui, clock.update(ui, 0))
        assertFalse(clock.fading())
    }

    @Test
    fun aPanelThatGoesStaysVisibleThroughItsFadeOut() {
        val clock = PanelFadeClock(outMs = 200)
        clock.update(ui, 0)
        assertEquals(setOf(PanelId.TOP, PanelId.LEFT), clock.update(setOf(PanelId.TOP), 1000))
        assertTrue(clock.fading())
        assertEquals(ui, clock.update(setOf(PanelId.TOP), 1199))
        assertEquals(setOf(PanelId.TOP), clock.update(setOf(PanelId.TOP), 1200))
        assertFalse(clock.fading())
    }

    @Test
    fun aPanelWantedAgainMidFadeIsNotHidden() {
        val clock = PanelFadeClock(outMs = 200)
        clock.update(ui, 0)
        clock.update(emptySet(), 1000)
        assertEquals(ui, clock.update(ui, 1100))
        assertEquals(ui, clock.update(ui, 5000))
        assertFalse(clock.fading())
    }

    @Test
    fun theVideoSurfaceIsHiddenAtOnce() {
        val clock = PanelFadeClock(outMs = 200)
        clock.update(setOf(PanelId.SCREEN_VIDEO, PanelId.TOP), 0)
        assertEquals(setOf(PanelId.TOP, PanelId.SCREEN_UI), clock.update(setOf(PanelId.TOP, PanelId.SCREEN_UI), 10))
    }

    @Test
    fun theScreenPageFadesOutOverTheVideoThatTakesItsPlace() {
        val clock = PanelFadeClock(outMs = 200)
        clock.update(setOf(PanelId.SCREEN_UI), 0)
        // The first frame is drawn: the video shows at once, the page stays to fade over it.
        assertEquals(setOf(PanelId.SCREEN_VIDEO, PanelId.SCREEN_UI), clock.update(setOf(PanelId.SCREEN_VIDEO), 500))
        assertEquals(setOf(PanelId.SCREEN_VIDEO), clock.update(setOf(PanelId.SCREEN_VIDEO), 700))
    }
}
