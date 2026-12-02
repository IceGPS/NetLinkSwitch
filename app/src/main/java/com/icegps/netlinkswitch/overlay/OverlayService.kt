package com.icegps.netlinkswitch.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentCallbacks
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.google.android.material.color.DynamicColors
import com.icegps.netlinkswitch.NetLinkApp
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.logic.RectI
import com.icegps.netlinkswitch.net.LinkSnapshot
import com.icegps.netlinkswitch.ui.LaunchActivity
import com.icegps.netlinkswitch.ui.MainActivity
import com.icegps.netlinkswitch.ui.linkLabel
import com.icegps.netlinkswitch.ui.targetLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class OverlayService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private var window: OverlayWindow? = null
    private var removeLink: (() -> Unit)? = null
    private var removePrefs: (() -> Unit)? = null
    private var windowContext: Context? = null

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = relayout()
        override fun onDisplayRemoved(displayId: Int) = relayout()
        override fun onDisplayChanged(displayId: Int) = relayout()
    }

    private val componentCallbacks = object : ComponentCallbacks {
        override fun onConfigurationChanged(newConfig: Configuration) = relayout()

        @Deprecated("ComponentCallbacks.onLowMemory is obsolete. Nothing here is trimmed.")
        override fun onLowMemory() = Unit
    }

    private val relayoutRunnable = Runnable { window?.onMetricsChanged() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
        val app = application as NetLinkApp
        removeLink = app.container.links.addListener {
            window?.render(it)
            updateNotification(it)
            refreshTile()
        }
        removePrefs = app.container.prefs.observe {
            updateNotification((application as NetLinkApp).container.links.current)
        }
        application.registerComponentCallbacks(componentCallbacks)
        val displays = getSystemService(DisplayManager::class.java)
        displays.registerDisplayListener(displayListener, handler)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            (application as NetLinkApp).container.prefs.overlayEnabled = false
            shutdown()
            return START_NOT_STICKY
        }
        val app = application as NetLinkApp
        app.container.prefs.overlayEnabled = true
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(app.container.links.current),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } catch (t: Throwable) {
            Log.e(TAG, "startForeground failed", t)
            RestoreNotifier.show(this)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Settings.canDrawOverlays(this)) {
            app.container.prefs.overlayEnabled = false
            RestoreNotifier.show(this)
            shutdown()
            return START_NOT_STICKY
        }
        try {
            showOverlay()
        } catch (t: Throwable) {
            Log.e(TAG, "Overlay window failed", t)
            app.container.prefs.overlayEnabled = false
            window?.toastBlocked()
            shutdown()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning.set(false)
        removeLink?.invoke()
        removePrefs?.invoke()
        application.unregisterComponentCallbacks(componentCallbacks)
        getSystemService(DisplayManager::class.java).unregisterDisplayListener(displayListener)
        window?.detach()
        window = null
        scope.cancel()
        super.onDestroy()
    }

    private fun showOverlay() {
        val app = application as NetLinkApp
        val base = try {
            overlayContext()
        } catch (t: Throwable) {
            Log.w(TAG, "createWindowContext failed", t)
            this
        }
        windowContext = base
        val themed = DynamicColors.wrapContextIfAvailable(ContextThemeWrapper(base, R.style.Theme_NetLinkSwitch))
        val overlay = OverlayWindow(
            context = themed,
            windowContext = base,
            prefs = app.container.prefs,
            onTap = { openLauncher(LaunchActivity.ACTION_TOGGLE) },
            onLongPress = { openLauncher(LaunchActivity.ACTION_SIM) },
        )
        overlay.attach(app.container.links.current)
        window = overlay
        isRunning.set(true)
        observeFold(base)
    }

    private fun overlayContext(): Context {
        if (Build.VERSION.SDK_INT < 30) return this
        val display = getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            ?: return this
        val displayContext = createDisplayContext(display)
        return if (Build.VERSION.SDK_INT >= 31) {
            displayContext.createWindowContext(
                display,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                null,
            )
        } else {
            displayContext.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
        }
    }

    private fun observeFold(base: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        scope.launch {
            try {
                WindowInfoTracker.getOrCreate(base).windowLayoutInfo(base).collect { info ->
                    val feature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
                    val rect = feature?.bounds?.let { RectI(it.left, it.top, it.right, it.bottom) }
                    window?.setFold(rect)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "WindowInfoTracker is unavailable for the overlay", t)
            }
        }
    }

    private fun openLauncher(action: String) {
        window?.pulse()
        val intent = Intent(this, LaunchActivity::class.java).setAction(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (t: Throwable) {
            Log.w(TAG, "Could not start launcher activity", t)
            window?.toastBlocked()
        }
    }

    private fun relayout() {
        if (handler.hasCallbacks(relayoutRunnable)) return
        handler.post(relayoutRunnable)
    }

    private fun shutdown() {
        isRunning.set(false)
        window?.detach()
        window = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun updateNotification(link: LinkSnapshot) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(link))
    }

    private fun buildNotification(link: LinkSnapshot): Notification {
        val app = application as NetLinkApp
        val text = getString(
            R.string.notif_text,
            linkLabel(this, link),
            targetLabel(this, app.container.prefs.armed()),
        )
        val openApp = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val toggle = activityAction(LaunchActivity.ACTION_TOGGLE, 2)
        val sim = activityAction(LaunchActivity.ACTION_SIM, 3)
        val stop = PendingIntent.getService(
            this,
            4,
            Intent(this, OverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_netlink)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text + "\n" + getString(R.string.notif_hint)))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openApp)
            .addAction(0, getString(R.string.notif_action_toggle), toggle)
            .addAction(0, getString(R.string.notif_action_sim), sim)
            .addAction(0, getString(R.string.notif_action_stop), stop)
            .build()
    }

    private fun activityAction(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, LaunchActivity::class.java).setAction(action)
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun refreshTile() {
        try {
            android.service.quicksettings.TileService.requestListeningState(
                this,
                ComponentName(this, com.icegps.netlinkswitch.tile.NetLinkTileService::class.java),
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Tile refresh skipped", t)
        }
    }

    companion object {
        const val ACTION_STOP = "com.icegps.netlinkswitch.STOP_OVERLAY"
        const val CHANNEL_ID = "netlink_status"
        const val NOTIFICATION_ID = 42
        val isRunning = AtomicBoolean(false)
        private const val TAG = "NetLinkSwitch"
    }
}

object RestoreNotifier {
    fun show(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL,
                context.getString(R.string.notif_restore_channel),
                NotificationManager.IMPORTANCE_DEFAULT,
            )
            manager.createNotificationChannel(channel)
        }
        val open = PendingIntent.getActivity(
            context,
            7,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_netlink)
            .setContentTitle(context.getString(R.string.notif_restore_title))
            .setContentText(context.getString(R.string.notif_restore_text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, context.getString(R.string.notif_restore_action), open)
            .build()
        try {
            manager.notify(43, notification)
        } catch (t: Throwable) {
            Log.w("NetLinkSwitch", "Restore notification failed", t)
        }
    }

    private const val CHANNEL = "netlink_restore"
}
