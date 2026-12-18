package com.questtube.screen

import com.questtube.state.AppState
import com.questtube.state.DeviceCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenLayoutTest {
    private val eps = 1e-4f
    private val hinge = ScreenLayout.SCREEN.width / 2 + ScreenLayout.GAP

    @Test fun sidePanelsHingeOnTheScreenEdgesAndAngleTowardTheViewer() {
        val (lOuter, lInner) = ScreenLayout.edges(PanelId.LEFT)
        assertEquals(-hinge, lInner.first, eps); assertEquals(0f, lInner.second, eps)
        assertTrue("left outer edge comes toward the viewer", lOuter.second < -0.3f)
        val (rInner, rOuter) = ScreenLayout.edges(PanelId.RIGHT)
        assertEquals(hinge, rInner.first, eps); assertEquals(0f, rInner.second, eps)
        assertTrue("right outer edge comes toward the viewer", rOuter.second < -0.3f)
    }

    @Test fun sidesMirrorEachOther() {
        val l = ScreenLayout.pose(PanelId.LEFT); val r = ScreenLayout.pose(PanelId.RIGHT)
        assertEquals(-l.x, r.x, eps); assertEquals(l.z, r.z, eps); assertEquals(-l.yawDegrees, r.yawDegrees, eps)
    }

    @Test fun nothingOverlapsThePicturesSides() {
        for (id in listOf(PanelId.LEFT, PanelId.RIGHT)) {
            val (a, b) = ScreenLayout.edges(id)
            assertTrue(minOf(kotlin.math.abs(a.first), kotlin.math.abs(b.first)) >= ScreenLayout.SCREEN.width / 2)
        }
    }

    @Test fun topBarSitsAboveTheScreen() {
        val t = ScreenLayout.pose(PanelId.TOP)
        assertTrue(t.y - ScreenLayout.TOP.height / 2 > ScreenLayout.SCREEN.height / 2)
    }

    @Test fun transportFloatsInFrontOfTheLowerEdge() {
        val t = ScreenLayout.pose(PanelId.TRANSPORT)
        assertTrue(t.z < 0f)
        assertTrue(t.y - ScreenLayout.TRANSPORT.height / 2 >= -ScreenLayout.SCREEN.height / 2)
        assertTrue(t.y < 0f)
    }

    @Test fun screenPanelsShareOnePlace() = assertEquals(ScreenLayout.pose(PanelId.SCREEN_UI), ScreenLayout.pose(PanelId.SCREEN_VIDEO))

    @Test fun visibilityFollowsTheTable() {
        assertEquals(setOf(PanelId.SCREEN_UI), PanelVisibility.visible(AppState.SignedOut(DeviceCode("u", "c"))))
        assertEquals(setOf(PanelId.SCREEN_UI, PanelId.LEFT, PanelId.TOP), PanelVisibility.visible(AppState.Browsing(AppState.HOME)))
        assertEquals(setOf(PanelId.SCREEN_VIDEO), PanelVisibility.visible(AppState.Watching(videoId = "v", stack = AppState.HOME)))
        assertEquals(PanelId.entries.toSet() - PanelId.SCREEN_UI,
            PanelVisibility.visible(AppState.Watching(videoId = "v", menusVisible = true, stack = AppState.HOME)))
    }

    @Test fun screenUiAndVideoAreNeverVisibleTogether() {
        val states = listOf(AppState.SignedOut(), AppState.Browsing(AppState.HOME),
            AppState.Watching(videoId = "v", stack = AppState.HOME), AppState.Watching(videoId = "v", menusVisible = true, stack = AppState.HOME))
        for (s in states) assertTrue(!PanelVisibility.visible(s).containsAll(setOf(PanelId.SCREEN_UI, PanelId.SCREEN_VIDEO)))
    }
}
