package com.icegps.netlinkswitch.jump

import android.content.Context
import com.icegps.netlinkswitch.data.UserPrefs
import com.icegps.netlinkswitch.logic.JumpGroup
import com.icegps.netlinkswitch.logic.LaunchFocus
import com.icegps.netlinkswitch.logic.LaunchPlanner
import com.icegps.netlinkswitch.logic.TargetState
import com.icegps.netlinkswitch.net.LinkSnapshot

class Switcher(
    private val prefs: UserPrefs,
    private val launcher: JumpLauncher,
) {
    fun toggle(context: Context, link: LinkSnapshot): LaunchResult {
        val armed = prefs.armed()
        val target = if (com.icegps.netlinkswitch.logic.TargetMatch.achieved(link.kind, link.dataSlot, armed)) {
            armed.other()
        } else {
            armed
        }
        val result = launchFocused(context, target, link)
        if (result is LaunchResult.Opened) {
            prefs.setLastLaunched(target)
            prefs.setArmed(target.other())
        }
        return result
    }

    fun openTarget(context: Context, target: TargetState, link: LinkSnapshot): LaunchResult {
        return launchFocused(context, target, link)
    }

    fun openSim(context: Context): LaunchResult {
        val target = prefs.lastLaunched() ?: prefs.armed()
        return launcher.launchFirst(
            context = context,
            order = prefs.orderFor(target),
            disabled = prefs.disabled(),
            group = JumpGroup.SIM,
            fallbackGroup = JumpGroup.GENERIC,
        )
    }

    private fun launchFocused(context: Context, target: TargetState, link: LinkSnapshot): LaunchResult {
        val focus = LaunchPlanner.focus(link.kind, link.dataSlot, target)
        val group = when (focus) {
            LaunchFocus.ANY -> null
            LaunchFocus.WIFI -> JumpGroup.WIFI
            LaunchFocus.SIM -> JumpGroup.SIM
        }
        val fallback = if (focus == LaunchFocus.ANY) null else JumpGroup.GENERIC
        return launcher.launchFirst(
            context = context,
            order = prefs.orderFor(target),
            disabled = prefs.disabled(),
            group = group,
            fallbackGroup = fallback,
        )
    }
}
