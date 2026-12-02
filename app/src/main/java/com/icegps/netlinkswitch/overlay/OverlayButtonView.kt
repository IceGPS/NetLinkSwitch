package com.icegps.netlinkswitch.overlay

import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.color.MaterialColors
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.net.LinkSnapshot
import com.icegps.netlinkswitch.ui.iconFor
import com.icegps.netlinkswitch.ui.linkShort

class OverlayButtonView(context: Context) : FrameLayout(context) {
    private val icon: ImageView
    private val label: TextView
    private val backgroundShape = GradientDrawable()

    init {
        val size = dp(72)
        layoutParams = LayoutParams(size, size)
        backgroundShape.shape = GradientDrawable.OVAL
        background = backgroundShape
        elevation = dp(6).toFloat()
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setOval(0, 0, view.width, view.height)
            }
        }
        clipToOutline = true
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
            setPadding(dp(6), dp(8), dp(6), dp(6))
        }
        icon = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        label = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        column.addView(icon)
        column.addView(label)
        addView(column)
        isClickable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    fun render(snapshot: LinkSnapshot) {
        val container = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimaryContainer, 0xFFB7EBE6.toInt())
        val onContainer = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimaryContainer, 0xFF00201E.toInt())
        val stroke = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, onContainer)
        backgroundShape.setColor(container)
        backgroundShape.setStroke(dp(2), stroke)
        icon.setImageResource(iconFor(snapshot.kind))
        icon.setColorFilter(onContainer)
        label.setTextColor(onContainer)
        label.text = linkShort(context, snapshot)
        contentDescription = context.getString(R.string.cd_overlay, linkShort(context, snapshot))
    }

    fun resizeForDensity() {
        val size = dp(72)
        layoutParams = LayoutParams(size, size)
    }

    fun pulse() {
        animate().scaleX(0.92f).scaleY(0.92f).setDuration(70).withEndAction {
            animate().scaleX(1f).scaleY(1f).setDuration(90).start()
        }.start()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt().coerceAtLeast(1)
}
