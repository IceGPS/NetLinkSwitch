package com.icegps.netlinkswitch.logic

import kotlin.math.roundToInt

data class SafeArea(
    val minX: Int,
    val minY: Int,
    val maxX: Int,
    val maxY: Int,
)

data class RectI(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

object OverlayPlacement {
    val defaultFraction: Pair<Float, Float> = 1f to 0.38f

    fun safeArea(
        screenW: Int,
        screenH: Int,
        viewW: Int,
        viewH: Int,
        insetLeft: Int,
        insetTop: Int,
        insetRight: Int,
        insetBottom: Int,
        margin: Int,
    ): SafeArea {
        return SafeArea(
            minX = insetLeft + margin,
            minY = insetTop + margin,
            maxX = screenW - insetRight - viewW - margin,
            maxY = screenH - insetBottom - viewH - margin,
        )
    }

    fun clamp(x: Int, y: Int, area: SafeArea): Pair<Int, Int> {
        val loX = minOf(area.minX, area.maxX)
        val hiX = maxOf(area.minX, area.maxX)
        val loY = minOf(area.minY, area.maxY)
        val hiY = maxOf(area.minY, area.maxY)
        return x.coerceIn(loX, hiX) to y.coerceIn(loY, hiY)
    }

    fun toFraction(x: Int, y: Int, area: SafeArea): Pair<Float, Float> {
        val spanX = area.maxX - area.minX
        val spanY = area.maxY - area.minY
        val fx = if (spanX == 0) defaultFraction.first else (x - area.minX).toFloat() / spanX
        val fy = if (spanY == 0) defaultFraction.second else (y - area.minY).toFloat() / spanY
        return fx.coerceIn(0f, 1f) to fy.coerceIn(0f, 1f)
    }

    fun fromFraction(fx: Float, fy: Float, area: SafeArea): Pair<Int, Int> {
        val spanX = area.maxX - area.minX
        val spanY = area.maxY - area.minY
        val x = area.minX + (spanX * fx.coerceIn(0f, 1f)).roundToInt()
        val y = area.minY + (spanY * fy.coerceIn(0f, 1f)).roundToInt()
        return clamp(x, y, area)
    }

    /**
     * Push the button off a hinge band. The caller should skip this when the
     * user already has a saved position for this screen size.
     */
    fun avoidFold(
        x: Int,
        y: Int,
        viewW: Int,
        viewH: Int,
        fold: RectI?,
        area: SafeArea,
        gap: Int,
    ): Pair<Int, Int> {
        val clamped = clamp(x, y, area)
        if (fold == null) return clamped
        val overlaps = clamped.first < fold.right &&
            clamped.first + viewW > fold.left &&
            clamped.second < fold.bottom &&
            clamped.second + viewH > fold.top
        if (!overlaps) return clamped
        val verticalHinge = (fold.right - fold.left) <= (fold.bottom - fold.top)
        return if (verticalHinge) {
            val leftSpace = fold.left - viewW - area.minX
            val rightSpace = area.maxX - fold.right
            val nudgedX = if (rightSpace >= leftSpace) fold.right + gap else fold.left - viewW - gap
            clamp(nudgedX, clamped.second, area)
        } else {
            val topSpace = fold.top - viewH - area.minY
            val bottomSpace = area.maxY - fold.bottom
            val nudgedY = if (bottomSpace >= topSpace) fold.bottom + gap else fold.top - viewH - gap
            clamp(clamped.first, nudgedY, area)
        }
    }

    fun resolve(
        saved: Pair<Int, Int>?,
        fraction: Pair<Float, Float>?,
        area: SafeArea,
        fold: RectI?,
        viewW: Int,
        viewH: Int,
        foldGap: Int,
        defaultFraction: Pair<Float, Float> = this.defaultFraction,
    ): Pair<Int, Int> {
        if (saved != null) {
            return clamp(saved.first, saved.second, area)
        }
        val base = fromFraction(
            (fraction ?: defaultFraction).first,
            (fraction ?: defaultFraction).second,
            area,
        )
        return avoidFold(base.first, base.second, viewW, viewH, fold, area, foldGap)
    }
}

object StoredPosition {
    fun encodePosition(x: Int, y: Int): String = "$x,$y"

    fun decodePosition(raw: String?): Pair<Int, Int>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val x = parts[0].trim().toIntOrNull() ?: return null
        val y = parts[1].trim().toIntOrNull() ?: return null
        return x to y
    }

    fun encodeFraction(x: Float, y: Float): String = "$x,$y"

    fun decodeFraction(raw: String?): Pair<Float, Float>? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val x = parts[0].trim().toFloatOrNull() ?: return null
        val y = parts[1].trim().toFloatOrNull() ?: return null
        if (!x.isFinite() || !y.isFinite()) return null
        return x to y
    }

    fun sizeKey(displayId: Int, width: Int, height: Int): String = "d${displayId}_${width}x$height"
}
