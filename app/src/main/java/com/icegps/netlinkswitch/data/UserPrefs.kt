package com.icegps.netlinkswitch.data

import android.content.Context
import android.content.SharedPreferences
import com.icegps.netlinkswitch.logic.ChainSelector
import com.icegps.netlinkswitch.logic.JumpIds
import com.icegps.netlinkswitch.logic.StoredPosition
import com.icegps.netlinkswitch.logic.TargetState

data class UserSettings(
    val overlayEnabled: Boolean,
    val armed: TargetState,
    val lastLaunched: TargetState?,
    val orders: Map<TargetState, List<String>>,
    val disabled: Set<String>,
)

class UserPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun snapshot(): UserSettings {
        return UserSettings(
            overlayEnabled = overlayEnabled,
            armed = armed(),
            lastLaunched = lastLaunched(),
            orders = mapOf(
                TargetState.WIFI_ON_SIM1 to orderFor(TargetState.WIFI_ON_SIM1),
                TargetState.WIFI_OFF_SIM2 to orderFor(TargetState.WIFI_OFF_SIM2),
            ),
            disabled = disabled(),
        )
    }

    var overlayEnabled: Boolean
        get() = sp.getBoolean(KEY_OVERLAY, false)
        set(value) {
            sp.edit().putBoolean(KEY_OVERLAY, value).apply()
        }

    fun hasArmed(): Boolean = sp.contains(KEY_ARMED)

    fun armed(fallback: TargetState = TargetState.WIFI_ON_SIM1): TargetState {
        return decodeTarget(sp.getString(KEY_ARMED, null)) ?: fallback
    }

    fun setArmed(value: TargetState) {
        sp.edit().putString(KEY_ARMED, value.name).apply()
    }

    fun lastLaunched(): TargetState? = decodeTarget(sp.getString(KEY_LAST, null))

    fun setLastLaunched(value: TargetState) {
        sp.edit().putString(KEY_LAST, value.name).apply()
    }

    fun orderFor(target: TargetState): List<String> {
        val saved = sp.getString(orderKey(target), null)
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
        return ChainSelector.mergeOrder(saved, JumpIds.defaultOrder, JumpIds.known)
    }

    fun setOrder(target: TargetState, order: List<String>) {
        sp.edit().putString(orderKey(target), order.joinToString(",")).apply()
    }

    fun clearOrders() {
        sp.edit().remove(orderKey(TargetState.WIFI_ON_SIM1)).remove(orderKey(TargetState.WIFI_OFF_SIM2)).apply()
    }

    fun disabled(): Set<String> {
        return sp.getString(KEY_DISABLED, null)
            .orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it in JumpIds.known }
            .toSet()
    }

    fun setDisabled(ids: Set<String>) {
        sp.edit().putString(KEY_DISABLED, ids.filter { it in JumpIds.known }.joinToString(",")).apply()
    }

    fun positionFor(sizeKey: String): Pair<Int, Int>? {
        return StoredPosition.decodePosition(sp.getString(posKey(sizeKey), null))
    }

    fun setPosition(sizeKey: String, x: Int, y: Int) {
        sp.edit().putString(posKey(sizeKey), StoredPosition.encodePosition(x, y)).apply()
    }

    fun fraction(): Pair<Float, Float>? = StoredPosition.decodeFraction(sp.getString(KEY_FRACTION, null))

    fun setFraction(x: Float, y: Float) {
        sp.edit().putString(KEY_FRACTION, StoredPosition.encodeFraction(x, y)).apply()
    }

    fun observe(onChange: () -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        sp.registerOnSharedPreferenceChangeListener(listener)
        return { sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun orderKey(target: TargetState): String = when (target) {
        TargetState.WIFI_ON_SIM1 -> KEY_ORDER_1
        TargetState.WIFI_OFF_SIM2 -> KEY_ORDER_2
    }

    private fun posKey(sizeKey: String) = "pos_$sizeKey"

    private fun decodeTarget(raw: String?): TargetState? {
        if (raw.isNullOrBlank()) return null
        return runCatching { TargetState.valueOf(raw) }.getOrNull()
    }

    private companion object {
        const val PREFS = "netlink"
        const val KEY_OVERLAY = "overlay_enabled"
        const val KEY_ARMED = "armed"
        const val KEY_LAST = "last_launched"
        const val KEY_ORDER_1 = "order_wifi_on_sim1"
        const val KEY_ORDER_2 = "order_wifi_off_sim2"
        const val KEY_DISABLED = "disabled"
        const val KEY_FRACTION = "fraction"
    }
}
