package com.icegps.netlinkswitch.ui

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.icegps.netlinkswitch.NetLinkApp
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.jump.LaunchResult

/**
 * A tiny activity so the settings page is started from a foreground activity.
 * Notification actions and Quick Settings tiles are allowed to start it.
 * The overlay tries the same path; HyperOS still requires the background
 * pop-up permission or that start is silently dropped.
 */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as NetLinkApp).container
        val link = container.links.current
        val result = when (intent?.action) {
            ACTION_SIM -> container.switcher.openSim(this)
            else -> container.switcher.toggle(this, link)
        }
        val message = when (result) {
            is LaunchResult.Opened -> {
                val title = container.jumps.byId(result.jumpId)?.titleRes
                if (title != null) getString(R.string.toast_opened, getString(title)) else getString(R.string.toast_opened_generic)
            }
            is LaunchResult.None -> getString(R.string.toast_none)
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        Handler(Looper.getMainLooper()).post { finish() }
    }

    companion object {
        const val ACTION_TOGGLE = "com.icegps.netlinkswitch.TOGGLE"
        const val ACTION_SIM = "com.icegps.netlinkswitch.SIM"
    }
}
