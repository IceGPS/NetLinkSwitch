package com.icegps.netlinkswitch.ui

import android.content.Context
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.logic.JumpEvidence
import com.icegps.netlinkswitch.logic.LinkKind
import com.icegps.netlinkswitch.logic.TargetState
import com.icegps.netlinkswitch.net.LinkSnapshot

fun linkLabel(context: Context, link: LinkSnapshot): String = when (link.kind) {
    LinkKind.WIFI -> context.getString(R.string.link_wifi)
    LinkKind.SIM1 -> context.getString(R.string.link_sim1)
    LinkKind.SIM2 -> context.getString(R.string.link_sim2)
    LinkKind.CELLULAR_UNKNOWN -> if (link.dataSlot != null && link.dataSlot >= 0) {
        context.getString(R.string.link_slot, link.dataSlot + 1)
    } else {
        context.getString(R.string.link_cellular)
    }
    LinkKind.VPN -> context.getString(R.string.link_vpn)
    LinkKind.OTHER -> context.getString(R.string.link_other)
    LinkKind.NONE -> context.getString(R.string.link_none)
}

fun linkShort(context: Context, link: LinkSnapshot): String = when (link.kind) {
    LinkKind.WIFI -> context.getString(R.string.link_short_wifi)
    LinkKind.SIM1 -> context.getString(R.string.link_short_sim1)
    LinkKind.SIM2 -> context.getString(R.string.link_short_sim2)
    LinkKind.CELLULAR_UNKNOWN -> context.getString(R.string.link_short_cell)
    LinkKind.VPN -> context.getString(R.string.link_short_vpn)
    LinkKind.OTHER -> context.getString(R.string.link_short_other)
    LinkKind.NONE -> context.getString(R.string.link_short_none)
}

fun targetLabel(context: Context, target: TargetState): String = when (target) {
    TargetState.WIFI_ON_SIM1 -> context.getString(R.string.target_wifi_sim1)
    TargetState.WIFI_OFF_SIM2 -> context.getString(R.string.target_sim2)
}

fun evidenceLabel(context: Context, evidence: JumpEvidence): String = when (evidence) {
    JumpEvidence.AOSP_PUBLIC -> context.getString(R.string.evidence_aosp)
    JumpEvidence.COMMUNITY_REPORT -> context.getString(R.string.evidence_community)
}

fun iconFor(kind: LinkKind): Int = when (kind) {
    LinkKind.WIFI -> R.drawable.ic_wifi
    LinkKind.SIM1, LinkKind.SIM2, LinkKind.CELLULAR_UNKNOWN -> R.drawable.ic_sim
    LinkKind.VPN -> R.drawable.ic_vpn
    LinkKind.OTHER -> R.drawable.ic_other
    LinkKind.NONE -> R.drawable.ic_link_off
}
