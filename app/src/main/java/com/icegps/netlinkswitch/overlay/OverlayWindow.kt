package com.icegps.netlinkswitch.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Toast
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.data.UserPrefs
import com.icegps.netlinkswitch.logic.OverlayPlacement
import com.icegps.netlinkswitch.logic.RectI
import com.icegps.netlinkswitch.logic.SafeArea
import com.icegps.netlinkswitch.logic.StoredPosition
import com.icegps.netlinkswitch.net.LinkSnapshot
import kotlin.math.abs
import kotlin.math.roundToInt

class OverlayWindow(
    private val context: Context,
    private val windowContext: Context,
    private val prefs: UserPrefs,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit,
) {
    private val wm = windowContext.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val button = OverlayButtonView(context)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = 0
        y = 200
    }

    private var added = false
    private var dragging = false
    private var longFired = false
    private var downRawX = 0f
    private var downRawY = 0f
    private var startX = 0
    private var startY = 0
    private var fold: RectI? = null

    private val longPress = Runnable {
        longFired = true
        button.performLongClick()
    }

    init {
        button.setOnClickListener { onTap() }
        button.setOnLongClickListener {
            onLongPress()
            true
        }
        button.setOnTouchListener { _, event ->
            handleTouch(event)
            true
        }
    }

    fun attach(snapshot: LinkSnapshot) {
        button.render(snapshot)
        if (!added) {
            wm.addView(button, params)
            added = true
            button.viewTreeObserver.addOnGlobalLayoutListener(object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
                override fun onGlobalLayout() {
                    if (button.width == 0) return
                    button.viewTreeObserver.removeOnGlobalLayoutListener(this)
                    place()
                }
            })
        }
    }

    fun detach() {
        handler.removeCallbacks(longPress)
        if (added) {
            wm.removeView(button)
            added = false
        }
    }

    fun render(snapshot: LinkSnapshot) {
        button.render(snapshot)
    }

    fun pulse() = button.pulse()

    fun setFold(rect: RectI?) {
        fold = rect
        if (!dragging) place()
    }

    fun onMetricsChanged() {
        button.resizeForDensity()
        button.requestLayout()
        button.post { if (!dragging) place() }
    }

    fun toastBlocked() {
        Toast.makeText(context, R.string.toast_blocked, Toast.LENGTH_LONG).show()
    }

    private fun handleTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downRawX = event.rawX
                downRawY = event.rawY
                startX = params.x
                startY = params.y
                dragging = false
                longFired = false
                handler.postDelayed(longPress, longPressTimeout)
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.rawX - downRawX
                val dy = event.rawY - downRawY
                if (!dragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                    dragging = true
                    handler.removeCallbacks(longPress)
                }
                if (dragging) {
                    val area = currentArea() ?: return
                    val (x, y) = OverlayPlacement.clamp(startX + dx.roundToInt(), startY + dy.roundToInt(), area)
                    params.x = x
                    params.y = y
                    if (added) wm.updateViewLayout(button, params)
                }
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(longPress)
                if (dragging) {
                    save()
                    dragging = false
                } else if (!longFired) {
                    button.performClick()
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(longPress)
                if (dragging) save()
                dragging = false
            }
        }
    }

    private fun place() {
        try {
            val area = currentArea() ?: return
            val key = sizeKey() ?: return
            val saved = prefs.positionFor(key)
            val (x, y) = OverlayPlacement.resolve(
                saved = saved,
                fraction = prefs.fraction(),
                area = area,
                fold = if (saved == null) fold else null,
                viewW = button.width,
                viewH = button.height,
                foldGap = dp(8),
            )
            params.x = x
            params.y = y
            if (added) wm.updateViewLayout(button, params)
        } catch (t: RuntimeException) {
            Log.w(TAG, "Could not place the overlay", t)
        }
    }

    private fun save() {
        val area = currentArea() ?: return
        val key = sizeKey() ?: return
        prefs.setPosition(key, params.x, params.y)
        val fraction = OverlayPlacement.toFraction(params.x, params.y, area)
        prefs.setFraction(fraction.first, fraction.second)
    }

    private fun currentArea(): SafeArea? {
        if (button.width == 0 || button.height == 0) return null
        val margin = dp(8)
        if (Build.VERSION.SDK_INT >= 30) {
            val metrics = wm.currentWindowMetrics
            val bounds = metrics.bounds
            val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            return OverlayPlacement.safeArea(
                screenW = bounds.width(),
                screenH = bounds.height(),
                viewW = button.width,
                viewH = button.height,
                insetLeft = insets.left,
                insetTop = insets.top,
                insetRight = insets.right,
                insetBottom = insets.bottom,
                margin = margin,
            )
        }
        @Suppress("DEPRECATION")
        val display = wm.defaultDisplay
        val size = android.graphics.Point()
        @Suppress("DEPRECATION")
        display.getRealSize(size)
        val status = statusBarHeight()
        return OverlayPlacement.safeArea(size.x, size.y, button.width, button.height, 0, status, 0, dp(48), margin)
    }

    private fun sizeKey(): String? {
        val (width, height, displayId) = if (Build.VERSION.SDK_INT >= 30) {
            val bounds = wm.currentWindowMetrics.bounds
            Triple(bounds.width(), bounds.height(), displayId())
        } else {
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            val size = android.graphics.Point()
            @Suppress("DEPRECATION")
            display.getRealSize(size)
            Triple(size.x, size.y, 0)
        }
        if (width <= 0 || height <= 0) return null
        return StoredPosition.sizeKey(displayId, width, height)
    }

    private fun statusBarHeight(): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else dp(24)
    }

    private fun displayId(): Int {
        if (Build.VERSION.SDK_INT < 30) return Display.DEFAULT_DISPLAY
        return try {
            windowContext.display.displayId
        } catch (t: RuntimeException) {
            Display.DEFAULT_DISPLAY
        }
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).roundToInt().coerceAtLeast(1)

    private companion object {
        const val TAG = "NetLinkSwitch"
    }
}
