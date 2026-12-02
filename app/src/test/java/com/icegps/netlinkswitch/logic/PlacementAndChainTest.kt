package com.icegps.netlinkswitch.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlacementAndChainTest {
    private val area = SafeArea(minX = 8, minY = 40, maxX = 400, maxY = 800)

    @Test
    fun clampPullsOffscreenPointsInside() {
        assertEquals(8 to 40, OverlayPlacement.clamp(-1000, -20, area))
        assertEquals(400 to 800, OverlayPlacement.clamp(9000, 9000, area))
    }

    @Test
    fun clampSurvivesInvertedArea() {
        val inverted = SafeArea(minX = 50, minY = 80, maxX = 10, maxY = 20)
        val (x, y) = OverlayPlacement.clamp(0, 0, inverted)
        assertTrue(x in 10..50)
        assertTrue(y in 20..80)
    }

    @Test
    fun fractionRoundTripAtEdges() {
        val topLeft = OverlayPlacement.fromFraction(0f, 0f, area)
        val bottomRight = OverlayPlacement.fromFraction(1f, 1f, area)
        assertEquals(area.minX to area.minY, topLeft)
        assertEquals(area.maxX to area.maxY, bottomRight)
        assertEquals(0f to 0f, OverlayPlacement.toFraction(topLeft.first, topLeft.second, area))
        assertEquals(1f to 1f, OverlayPlacement.toFraction(bottomRight.first, bottomRight.second, area))
    }

    @Test
    fun savedPositionIsClampedAndNotNudgedOffItsSpot() {
        val fold = RectI(left = 180, top = 0, right = 220, bottom = 900)
        val resolved = OverlayPlacement.resolve(
            saved = 190 to 100,
            fraction = 0f to 0f,
            area = area,
            fold = fold,
            viewW = 40,
            viewH = 40,
            foldGap = 8,
        )
        assertEquals(190 to 100, resolved)
    }

    @Test
    fun newSizeUsesFractionThenAvoidsVerticalHinge() {
        val fold = RectI(left = 180, top = 0, right = 220, bottom = 900)
        val resolved = OverlayPlacement.resolve(
            saved = null,
            fraction = 0.5f to 0.2f,
            area = area,
            fold = fold,
            viewW = 48,
            viewH = 48,
            foldGap = 8,
        )
        val overlaps = resolved.first < fold.right &&
            resolved.first + 48 > fold.left &&
            resolved.second < fold.bottom &&
            resolved.second + 48 > fold.top
        assertTrue(!overlaps)
        assertTrue(resolved.first >= fold.right || resolved.first + 48 <= fold.left)
    }

    @Test
    fun horizontalHingePushesVertically() {
        val fold = RectI(left = 0, top = 300, right = 500, bottom = 340)
        val nudged = OverlayPlacement.avoidFold(
            x = 20,
            y = 280,
            viewW = 40,
            viewH = 40,
            fold = fold,
            area = area,
            gap = 8,
        )
        val overlaps = nudged.first < fold.right &&
            nudged.first + 40 > fold.left &&
            nudged.second < fold.bottom &&
            nudged.second + 40 > fold.top
        assertTrue(!overlaps)
    }

    @Test
    fun safeAreaShrinksByInsetsAndView() {
        val safe = OverlayPlacement.safeArea(
            screenW = 1000,
            screenH = 2000,
            viewW = 80,
            viewH = 80,
            insetLeft = 10,
            insetTop = 20,
            insetRight = 12,
            insetBottom = 30,
            margin = 8,
        )
        assertEquals(SafeArea(18, 28, 1000 - 12 - 80 - 8, 2000 - 30 - 80 - 8), safe)
    }

    @Test
    fun storedPositionCodecRejectsGarbage() {
        assertEquals(12 to -3, StoredPosition.decodePosition("12,-3"))
        assertNull(StoredPosition.decodePosition("nope"))
        assertNull(StoredPosition.decodePosition(null))
        assertEquals(0.25f to 1f, StoredPosition.decodeFraction("0.25,1"))
        assertNull(StoredPosition.decodeFraction("NaN,1"))
        assertEquals("d2_1080x2520", StoredPosition.sizeKey(2, 1080, 2520))
    }

    @Test
    fun mergeOrderKeepsSavedAndAppendsNew() {
        val saved = listOf(JumpIds.WIFI_SETTINGS, "gone", JumpIds.PANEL_INTERNET, JumpIds.WIFI_SETTINGS)
        val merged = ChainSelector.mergeOrder(saved, JumpIds.defaultOrder, JumpIds.known)
        assertEquals(JumpIds.WIFI_SETTINGS, merged[0])
        assertEquals(JumpIds.PANEL_INTERNET, merged[1])
        assertTrue(JumpIds.PANEL_WIFI in merged)
        assertTrue("gone" !in merged)
        assertEquals(JumpIds.known, merged.toSet())
        assertEquals(JumpIds.defaultOrder, ChainSelector.mergeOrder(null, JumpIds.defaultOrder, JumpIds.known))
        assertEquals(JumpIds.defaultOrder, ChainSelector.mergeOrder(emptyList(), JumpIds.defaultOrder, JumpIds.known))
    }

    @Test
    fun selectorHonorsEnabledResolvedAndFocus() {
        JumpIds.validate()
        val order = JumpIds.defaultOrder
        val resolvable = setOf(
            JumpIds.PANEL_INTERNET,
            JumpIds.PHONE_SETTINGS_MOBILE,
            JumpIds.WIRELESS_SETTINGS,
        )
        assertEquals(
            JumpIds.PANEL_INTERNET,
            ChainSelector.select(order, emptySet(), resolvable, JumpIds.groups, null),
        )
        assertEquals(
            JumpIds.PHONE_SETTINGS_MOBILE,
            ChainSelector.select(
                order,
                setOf(JumpIds.PANEL_INTERNET),
                resolvable,
                JumpIds.groups,
                null,
            ),
        )
        assertEquals(
            JumpIds.PHONE_SETTINGS_MOBILE,
            ChainSelector.selectForFocus(order, emptySet(), resolvable, JumpIds.groups, LaunchFocus.SIM),
        )
        assertEquals(
            JumpIds.PANEL_INTERNET,
            ChainSelector.selectForFocus(order, emptySet(), resolvable, JumpIds.groups, LaunchFocus.WIFI),
        )
        assertEquals(
            JumpIds.WIRELESS_SETTINGS,
            ChainSelector.selectForFocus(
                order,
                setOf(JumpIds.PANEL_INTERNET, JumpIds.PANEL_WIFI, JumpIds.WIFI_SETTINGS),
                resolvable,
                JumpIds.groups,
                LaunchFocus.WIFI,
            ),
        )
        assertNull(ChainSelector.select(order, JumpIds.known, resolvable, JumpIds.groups, null))
    }
}
