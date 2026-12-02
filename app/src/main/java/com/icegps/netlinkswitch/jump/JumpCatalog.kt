package com.icegps.netlinkswitch.jump

import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import androidx.annotation.StringRes
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.logic.JumpEvidence
import com.icegps.netlinkswitch.logic.JumpGroup
import com.icegps.netlinkswitch.logic.JumpIds

class SystemJump(
    val id: String,
    val group: JumpGroup,
    val evidence: JumpEvidence,
    @StringRes val titleRes: Int,
    @StringRes val detailRes: Int,
    private val build: () -> Intent,
) {
    fun createIntent(): Intent = build().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

object JumpCatalog {
    private val entries: List<SystemJump> = listOf(
        jump(JumpIds.PANEL_INTERNET, R.string.jump_panel_internet, R.string.jump_panel_internet_detail) {
            @Suppress("DEPRECATION")
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        },
        jump(JumpIds.PANEL_WIFI, R.string.jump_panel_wifi, R.string.jump_panel_wifi_detail) {
            @Suppress("DEPRECATION")
            Intent(Settings.Panel.ACTION_WIFI)
        },
        jump(JumpIds.WIFI_SETTINGS, R.string.jump_wifi_settings, R.string.jump_wifi_settings_detail) {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        },
        // MIUI's status-bar data shortcut has long used this class. HyperOS
        // discussions still cite it. It is not verified on MIX Fold 4.
        jump(JumpIds.PHONE_SETTINGS_MOBILE, R.string.jump_phone_settings_mobile, R.string.jump_phone_settings_mobile_detail) {
            component("com.android.phone", "com.android.phone.settings.MobileNetworkSettings")
        },
        // SetPreferredNetwork lists this different class for Xiaomi MIUI/HyperOS.
        jump(JumpIds.PHONE_MOBILE, R.string.jump_phone_mobile, R.string.jump_phone_mobile_detail) {
            component("com.android.phone", "com.android.phone.MobileNetworkSettings")
        },
        jump(JumpIds.SIM_SETTINGS, R.string.jump_sim_settings, R.string.jump_sim_settings_detail) {
            component("com.android.settings", "com.android.settings.Settings\$SimSettingsActivity")
        },
        jump(JumpIds.MOBILE_NETWORK_LIST, R.string.jump_mobile_list, R.string.jump_mobile_list_detail) {
            component("com.android.settings", "com.android.settings.Settings\$MobileNetworkListActivity")
        },
        jump(JumpIds.MANAGE_ALL_SIM, R.string.jump_manage_all_sim, R.string.jump_manage_all_sim_detail) {
            Intent(Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS)
        },
        jump(JumpIds.NETWORK_OPERATOR, R.string.jump_operator, R.string.jump_operator_detail) {
            Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS)
        },
        jump(JumpIds.DATA_ROAMING, R.string.jump_roaming, R.string.jump_roaming_detail) {
            Intent(Settings.ACTION_DATA_ROAMING_SETTINGS)
        },
        jump(JumpIds.WIRELESS_SETTINGS, R.string.jump_wireless, R.string.jump_wireless_detail) {
            Intent(Settings.ACTION_WIRELESS_SETTINGS)
        },
    )

    init {
        JumpIds.validate()
        check(entries.map { it.id }.toSet() == JumpIds.known)
    }

    fun all(): List<SystemJump> = entries

    fun byId(id: String): SystemJump? = entries.firstOrNull { it.id == id }

    private fun jump(
        id: String,
        @StringRes title: Int,
        @StringRes detail: Int,
        intent: () -> Intent,
    ): SystemJump {
        return SystemJump(
            id = id,
            group = JumpIds.groups.getValue(id),
            evidence = JumpIds.evidence.getValue(id),
            titleRes = title,
            detailRes = detail,
            build = intent,
        )
    }

    private fun component(packageName: String, className: String): Intent {
        return Intent().setComponent(ComponentName(packageName, className))
    }
}
