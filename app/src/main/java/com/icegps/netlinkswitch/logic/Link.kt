package com.icegps.netlinkswitch.logic

enum class LinkKind {
    WIFI,
    SIM1,
    SIM2,
    CELLULAR_UNKNOWN,
    VPN,
    OTHER,
    NONE,
}

enum class TargetState {
    WIFI_ON_SIM1,
    WIFI_OFF_SIM2,
    ;

    fun other(): TargetState = when (this) {
        WIFI_ON_SIM1 -> WIFI_OFF_SIM2
        WIFI_OFF_SIM2 -> WIFI_ON_SIM1
    }
}

/**
 * Facts read from ConnectivityManager, reduced so the decision can be tested
 * without Android types. Slot 0 is the first physical slot (shown as SIM1).
 */
data class TransportFacts(
    val hasDefaultNetwork: Boolean,
    val defaultHasWifi: Boolean,
    val defaultHasCellular: Boolean,
    val defaultHasVpn: Boolean,
    val validatedWifiElsewhere: Boolean,
    val validatedCellularElsewhere: Boolean,
    val wifiElsewhere: Boolean,
    val cellularElsewhere: Boolean,
    val dataSlot: Int?,
)

object LinkClassifier {
    fun classify(facts: TransportFacts): LinkKind {
        if (!facts.hasDefaultNetwork) return LinkKind.NONE
        if (facts.defaultHasWifi) return LinkKind.WIFI
        if (facts.defaultHasCellular) return fromSlot(facts.dataSlot)
        if (facts.defaultHasVpn) {
            return when {
                facts.validatedWifiElsewhere -> LinkKind.WIFI
                facts.validatedCellularElsewhere -> fromSlot(facts.dataSlot)
                facts.wifiElsewhere -> LinkKind.WIFI
                facts.cellularElsewhere -> fromSlot(facts.dataSlot)
                else -> LinkKind.VPN
            }
        }
        return LinkKind.OTHER
    }

    fun fromSlot(slot: Int?): LinkKind = when (slot) {
        0 -> LinkKind.SIM1
        1 -> LinkKind.SIM2
        else -> LinkKind.CELLULAR_UNKNOWN
    }

    /** First-run guess: the next tap should leave the link the user already has. */
    fun initialTarget(kind: LinkKind): TargetState = when (kind) {
        LinkKind.WIFI, LinkKind.SIM1 -> TargetState.WIFI_OFF_SIM2
        else -> TargetState.WIFI_ON_SIM1
    }
}

object TargetMatch {
    fun wifiMet(kind: LinkKind, target: TargetState): Boolean = when (target) {
        TargetState.WIFI_ON_SIM1 -> kind == LinkKind.WIFI
        TargetState.WIFI_OFF_SIM2 ->
            kind == LinkKind.SIM1 || kind == LinkKind.SIM2 || kind == LinkKind.CELLULAR_UNKNOWN
    }

    /** Null when the default-data slot is unknown. */
    fun simMet(slot: Int?, target: TargetState): Boolean? {
        if (slot == null) return null
        return when (target) {
            TargetState.WIFI_ON_SIM1 -> slot == 0
            TargetState.WIFI_OFF_SIM2 -> slot == 1
        }
    }

    fun achieved(kind: LinkKind, slot: Int?, target: TargetState): Boolean {
        return wifiMet(kind, target) && simMet(slot, target) == true
    }
}

enum class LaunchFocus {
    ANY,
    WIFI,
    SIM,
}

object LaunchPlanner {
    /**
     * When only one half of the target is still wrong, open that half.
     * When both are wrong, follow the user's ordered chain.
     * When the slot is unknown, do not pretend the SIM half is done.
     */
    fun focus(kind: LinkKind, slot: Int?, target: TargetState): LaunchFocus {
        val wifiOk = TargetMatch.wifiMet(kind, target)
        val simOk = TargetMatch.simMet(slot, target)
        return when {
            !wifiOk && simOk != false -> LaunchFocus.WIFI
            wifiOk && simOk != true -> LaunchFocus.SIM
            else -> LaunchFocus.ANY
        }
    }
}
