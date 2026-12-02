package com.icegps.netlinkswitch.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkLogicTest {
    private fun facts(
        hasDefault: Boolean = true,
        wifi: Boolean = false,
        cellular: Boolean = false,
        vpn: Boolean = false,
        validatedWifi: Boolean = false,
        validatedCell: Boolean = false,
        wifiElsewhere: Boolean = false,
        cellElsewhere: Boolean = false,
        slot: Int? = null,
    ) = TransportFacts(
        hasDefaultNetwork = hasDefault,
        defaultHasWifi = wifi,
        defaultHasCellular = cellular,
        defaultHasVpn = vpn,
        validatedWifiElsewhere = validatedWifi,
        validatedCellularElsewhere = validatedCell,
        wifiElsewhere = wifiElsewhere,
        cellularElsewhere = cellElsewhere,
        dataSlot = slot,
    )

    @Test
    fun noNetworkIsNone() {
        assertEquals(LinkKind.NONE, LinkClassifier.classify(facts(hasDefault = false, wifi = true)))
    }

    @Test
    fun wifiWinsOverCellularOnTheDefaultNetwork() {
        assertEquals(
            LinkKind.WIFI,
            LinkClassifier.classify(facts(wifi = true, cellular = true, slot = 1)),
        )
    }

    @Test
    fun cellularUsesSlot() {
        assertEquals(LinkKind.SIM1, LinkClassifier.classify(facts(cellular = true, slot = 0)))
        assertEquals(LinkKind.SIM2, LinkClassifier.classify(facts(cellular = true, slot = 1)))
        assertEquals(LinkKind.CELLULAR_UNKNOWN, LinkClassifier.classify(facts(cellular = true, slot = null)))
        assertEquals(LinkKind.CELLULAR_UNKNOWN, LinkClassifier.classify(facts(cellular = true, slot = 2)))
    }

    @Test
    fun vpnPrefersValidatedUnderlyingThenAnyUnderlying() {
        assertEquals(LinkKind.WIFI, LinkClassifier.classify(facts(vpn = true, validatedWifi = true, validatedCell = true)))
        assertEquals(
            LinkKind.SIM2,
            LinkClassifier.classify(facts(vpn = true, validatedCell = true, wifiElsewhere = true, slot = 1)),
        )
        assertEquals(LinkKind.WIFI, LinkClassifier.classify(facts(vpn = true, wifiElsewhere = true)))
        assertEquals(LinkKind.SIM1, LinkClassifier.classify(facts(vpn = true, cellElsewhere = true, slot = 0)))
        assertEquals(LinkKind.VPN, LinkClassifier.classify(facts(vpn = true)))
    }

    @Test
    fun otherTransportIsOther() {
        assertEquals(LinkKind.OTHER, LinkClassifier.classify(facts()))
    }

    @Test
    fun initialTargetLeavesTheCurrentLink() {
        assertEquals(TargetState.WIFI_OFF_SIM2, LinkClassifier.initialTarget(LinkKind.WIFI))
        assertEquals(TargetState.WIFI_OFF_SIM2, LinkClassifier.initialTarget(LinkKind.SIM1))
        assertEquals(TargetState.WIFI_ON_SIM1, LinkClassifier.initialTarget(LinkKind.SIM2))
        assertEquals(TargetState.WIFI_ON_SIM1, LinkClassifier.initialTarget(LinkKind.NONE))
    }

    @Test
    fun targetMatchAndFocus() {
        assertTrue(TargetMatch.achieved(LinkKind.WIFI, 0, TargetState.WIFI_ON_SIM1))
        assertFalse(TargetMatch.achieved(LinkKind.WIFI, 1, TargetState.WIFI_ON_SIM1))
        assertNull(TargetMatch.simMet(null, TargetState.WIFI_OFF_SIM2))
        assertTrue(TargetMatch.wifiMet(LinkKind.SIM2, TargetState.WIFI_OFF_SIM2))
        assertFalse(TargetMatch.wifiMet(LinkKind.NONE, TargetState.WIFI_OFF_SIM2))

        assertEquals(LaunchFocus.ANY, LaunchPlanner.focus(LinkKind.WIFI, 0, TargetState.WIFI_OFF_SIM2))
        assertEquals(LaunchFocus.WIFI, LaunchPlanner.focus(LinkKind.WIFI, 1, TargetState.WIFI_OFF_SIM2))
        assertEquals(LaunchFocus.SIM, LaunchPlanner.focus(LinkKind.SIM1, 0, TargetState.WIFI_OFF_SIM2))
        assertEquals(LaunchFocus.WIFI, LaunchPlanner.focus(LinkKind.NONE, 1, TargetState.WIFI_OFF_SIM2))
        assertEquals(LaunchFocus.WIFI, LaunchPlanner.focus(LinkKind.SIM1, null, TargetState.WIFI_ON_SIM1))
        assertEquals(LaunchFocus.SIM, LaunchPlanner.focus(LinkKind.WIFI, null, TargetState.WIFI_ON_SIM1))
        assertEquals(LaunchFocus.ANY, LaunchPlanner.focus(LinkKind.SIM2, 1, TargetState.WIFI_OFF_SIM2))
    }
}
