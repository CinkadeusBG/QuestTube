package com.questtube.screen

import com.questtube.state.AppState
import com.questtube.state.DeviceCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenLayoutTest {
    private val eps = 1e-4f
    private fun dist(a: Pair<Float, Float>, x: Float, z: Float) = kotlin.math.hypot(a.first - x, a.second - z)

    @Test fun sidePanelsHingeOnTheScreenEdgesAndAngleTowardTheViewer() {
        val edge = ScreenLayout.SCREEN.width / 2
        val (lOuter, lInner) = ScreenLayout.edges(PanelId.LEFT)
        assertEquals(ScreenLayout.GAP, dist(lInner, -edge, 0f), eps)
        assertTrue("left outer edge comes toward the viewer", lOuter.second < -0.3f)
        val (rInner, rOuter) = ScreenLayout.edges(PanelId.RIGHT)
        assertEquals(ScreenLayout.GAP, dist(rInner, edge, 0f), eps)
        assertTrue("right outer edge comes toward the viewer", rOuter.second < -0.3f)
    }

    @Test fun curvedSidePanelsFollowTheCurvedEdges() {
        val a = ScreenLayout.curveHalfAngle
        val r = ScreenLayout.CURVE_RADIUS
        val ex = (r * kotlin.math.sin(a)).toFloat()
        val ez = -(r * (1 - kotlin.math.cos(a))).toFloat()
        val (rInner, rOuter) = ScreenLayout.edges(PanelId.RIGHT, curved = true)
        assertEquals(ScreenLayout.GAP, dist(rInner, ex, ez), eps)
        assertTrue(rOuter.second < rInner.second)
        val (lOuter, lInner) = ScreenLayout.edges(PanelId.LEFT, curved = true)
        assertEquals(ScreenLayout.GAP, dist(lInner, -ex, ez), eps)
        assertTrue(lOuter.second < lInner.second)
    }

    @Test fun curvedScreenEntitySitsOnTheCylinderAxis() {
        // The cylinder's arc is one radius in front of its entity, so the arc's centre lands on the rig origin.
        val p = ScreenLayout.pose(PanelId.SCREEN_VIDEO, curved = true)
        assertEquals(-ScreenLayout.CURVE_RADIUS, p.z, eps)
        assertEquals(0f, ScreenLayout.pose(PanelId.SCREEN_VIDEO).z, eps)
    }

    @Test fun curvedTransportBarStaysInFrontOfTheCurve() {
        val t = ScreenLayout.pose(PanelId.TRANSPORT, curved = true)
        val endZ = -ScreenLayout.sagitta(ScreenLayout.TRANSPORT.width / 2)
        assertTrue("transport ends clear the curved screen", t.z < endZ)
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

    @Test fun aStartingVideoShowsTheLoadingPageNotTheOldFrame() {
        val watching = AppState.Watching(videoId = "v1", stack = AppState.HOME)
        assertEquals(setOf(PanelId.SCREEN_UI), PanelVisibility.visible(watching, videoReady = false))
        assertEquals(setOf(PanelId.SCREEN_VIDEO), PanelVisibility.visible(watching, videoReady = true))
        val menus = watching.copy(menusVisible = true)
        val starting = PanelVisibility.visible(menus, videoReady = false)
        assertTrue(PanelId.SCREEN_UI in starting && PanelId.SCREEN_VIDEO !in starting && PanelId.TRANSPORT in starting)
        // Browsing is unaffected.
        val browsing = AppState.Browsing(AppState.HOME)
        assertEquals(PanelVisibility.visible(browsing), PanelVisibility.visible(browsing, videoReady = false))
    }

    @Test fun aSeekWithMenusHiddenShowsTheTransportBarAlone() {
        val watching = AppState.Watching(videoId = "v1", stack = AppState.HOME)
        assertEquals(setOf(PanelId.SCREEN_VIDEO, PanelId.TRANSPORT), PanelVisibility.visible(watching, videoReady = true, transportPeek = true))
        // With the menus open nothing changes; browsing never shows it.
        val menus = watching.copy(menusVisible = true)
        assertEquals(PanelVisibility.visible(menus), PanelVisibility.visible(menus, videoReady = true, transportPeek = true))
        val browsing = AppState.Browsing(AppState.HOME)
        assertEquals(PanelVisibility.visible(browsing), PanelVisibility.visible(browsing, videoReady = true, transportPeek = true))
    }

    @Test fun issue26TheTopBarComesWithTheProgressBarWhenAsked() {
        val watching = AppState.Watching(videoId = "v1", stack = AppState.HOME)
        // Bar alone: the top bar joins it with the setting on, not with it off.
        assertEquals(setOf(PanelId.SCREEN_VIDEO, PanelId.TRANSPORT, PanelId.TOP),
            PanelVisibility.visible(watching, videoReady = true, transportPeek = true, topWithTransport = true))
        assertEquals(setOf(PanelId.SCREEN_VIDEO, PanelId.TRANSPORT),
            PanelVisibility.visible(watching, videoReady = true, transportPeek = true, topWithTransport = false))
        // No progress bar, no top bar: the picture alone stays alone.
        assertEquals(setOf(PanelId.SCREEN_VIDEO), PanelVisibility.visible(watching, videoReady = true, topWithTransport = true))
        // Browsing never shows the transport bar, so the setting changes nothing there.
        val browsing = AppState.Browsing(AppState.HOME)
        assertEquals(PanelVisibility.visible(browsing), PanelVisibility.visible(browsing, videoReady = true, topWithTransport = true))
    }
}
