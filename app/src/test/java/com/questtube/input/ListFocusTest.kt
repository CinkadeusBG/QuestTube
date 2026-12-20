package com.questtube.input

import android.os.Looper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * D6: what the stick's forward/back axis scrolls. With no list it moves the screen ([ListFocus.isOverList]
 * is what the screen's motion asks). Settings over a video is a list the stick scrolls wherever the pointer
 * is (the owner's word, 20 Dec 2026).
 */
@RunWith(RobolectricTestRunner::class)
class ListFocusTest {
    private val scrolled = mutableListOf<String>()
    private fun list(name: String) = ListFocus.Target(name) { px -> scrolled += "$name $px" }
    private fun settle() = shadowOf(Looper.getMainLooper()).idle()

    @After fun tidy() {
        ListFocus.always = null
        ListFocus.debugTarget = null
        ListFocus.hovered?.let(ListFocus::exit)
        ListFocus.byName.clear()
    }

    @Test fun withNoListTheStickIsLeftToTheScreen() {
        assertFalse(ListFocus.isOverList())
        assertFalse(ListFocus.scroll(40f))
        settle()
        assertTrue(scrolled.isEmpty())
    }

    @Test fun aNamedListScrollsWhereverThePointerIs() {
        ListFocus.byName["settings"] = list("settings")
        ListFocus.always = "settings"
        assertTrue("the screen must not move", ListFocus.isOverList())
        assertTrue(ListFocus.scroll(40f))
        settle()
        assertEquals(listOf("settings 40.0"), scrolled)
    }

    @Test fun theListUnderThePointerComesBeforeTheNamedOne() {
        ListFocus.byName["settings"] = list("settings")
        ListFocus.always = "settings"
        val under = list("under")
        ListFocus.enter(under)
        ListFocus.scroll(10f)
        ListFocus.exit(under)
        ListFocus.scroll(20f)
        settle()
        assertEquals(listOf("under 10.0", "settings 20.0"), scrolled)
    }

    @Test fun aNameWithNoListOnShowScrollsNothingAndFreesTheStick() {
        // The page is not composed yet, or has gone: the name alone claims nothing.
        ListFocus.always = "settings"
        assertFalse(ListFocus.isOverList())
        assertFalse(ListFocus.scroll(40f))
    }

    @Test fun clearingTheNameGivesTheStickBack() {
        ListFocus.byName["settings"] = list("settings")
        ListFocus.always = "settings"
        ListFocus.always = null
        assertFalse(ListFocus.isOverList())
    }
}
