package com.icegps.netlinkswitch.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.icegps.netlinkswitch.data.UserPrefs
import com.icegps.netlinkswitch.overlay.OverlayService
import com.icegps.netlinkswitch.overlay.RestoreNotifier

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs = UserPrefs(context)
        if (!prefs.overlayEnabled) return
        if (!Settings.canDrawOverlays(context)) {
            RestoreNotifier.show(context)
            return
        }
        try {
            ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
        } catch (t: Throwable) {
            Log.w(TAG, "Could not restore the overlay after boot", t)
            RestoreNotifier.show(context)
        }
    }

    private companion object {
        const val TAG = "NetLinkSwitch"
    }
}
