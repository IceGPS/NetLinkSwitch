package com.icegps.netlinkswitch

import android.app.Application
import com.google.android.material.color.DynamicColors
import com.icegps.netlinkswitch.data.UserPrefs
import com.icegps.netlinkswitch.jump.JumpCatalog
import com.icegps.netlinkswitch.jump.JumpLauncher
import com.icegps.netlinkswitch.jump.Switcher
import com.icegps.netlinkswitch.logic.LinkClassifier
import com.icegps.netlinkswitch.net.LinkMonitor

class NetLinkApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(this)
        container = AppContainer(this)
        container.links.start()
        if (!container.prefs.hasArmed()) {
            container.prefs.setArmed(LinkClassifier.initialTarget(container.links.current.kind))
        }
    }
}

class AppContainer(app: Application) {
    val prefs = UserPrefs(app)
    val jumps = JumpCatalog
    val launcher = JumpLauncher(jumps)
    val links = LinkMonitor(app)
    val switcher = Switcher(prefs, launcher)
}
