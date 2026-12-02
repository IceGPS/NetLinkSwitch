package com.icegps.netlinkswitch.logic

enum class JumpGroup {
    WIFI,
    SIM,
    GENERIC,
}

enum class JumpEvidence {
    AOSP_PUBLIC,
    COMMUNITY_REPORT,
}

object JumpIds {
    const val PANEL_INTERNET = "panel_internet"
    const val PANEL_WIFI = "panel_wifi"
    const val WIFI_SETTINGS = "wifi_settings"
    const val PHONE_SETTINGS_MOBILE = "phone_settings_mobile"
    const val PHONE_MOBILE = "phone_mobile"
    const val SIM_SETTINGS = "sim_settings"
    const val MOBILE_NETWORK_LIST = "mobile_network_list"
    const val MANAGE_ALL_SIM = "manage_all_sim"
    const val NETWORK_OPERATOR = "network_operator"
    const val DATA_ROAMING = "data_roaming"
    const val WIRELESS_SETTINGS = "wireless_settings"

    val defaultOrder: List<String> = listOf(
        PANEL_INTERNET,
        PANEL_WIFI,
        WIFI_SETTINGS,
        PHONE_SETTINGS_MOBILE,
        PHONE_MOBILE,
        SIM_SETTINGS,
        MOBILE_NETWORK_LIST,
        MANAGE_ALL_SIM,
        NETWORK_OPERATOR,
        DATA_ROAMING,
        WIRELESS_SETTINGS,
    )

    val known: Set<String> = defaultOrder.toSet()

    val groups: Map<String, JumpGroup> = mapOf(
        PANEL_INTERNET to JumpGroup.WIFI,
        PANEL_WIFI to JumpGroup.WIFI,
        WIFI_SETTINGS to JumpGroup.WIFI,
        PHONE_SETTINGS_MOBILE to JumpGroup.SIM,
        PHONE_MOBILE to JumpGroup.SIM,
        SIM_SETTINGS to JumpGroup.SIM,
        MOBILE_NETWORK_LIST to JumpGroup.SIM,
        MANAGE_ALL_SIM to JumpGroup.SIM,
        NETWORK_OPERATOR to JumpGroup.SIM,
        DATA_ROAMING to JumpGroup.SIM,
        WIRELESS_SETTINGS to JumpGroup.GENERIC,
    )

    val evidence: Map<String, JumpEvidence> = mapOf(
        PANEL_INTERNET to JumpEvidence.AOSP_PUBLIC,
        PANEL_WIFI to JumpEvidence.AOSP_PUBLIC,
        WIFI_SETTINGS to JumpEvidence.AOSP_PUBLIC,
        PHONE_SETTINGS_MOBILE to JumpEvidence.COMMUNITY_REPORT,
        PHONE_MOBILE to JumpEvidence.COMMUNITY_REPORT,
        SIM_SETTINGS to JumpEvidence.AOSP_PUBLIC,
        MOBILE_NETWORK_LIST to JumpEvidence.AOSP_PUBLIC,
        MANAGE_ALL_SIM to JumpEvidence.AOSP_PUBLIC,
        NETWORK_OPERATOR to JumpEvidence.AOSP_PUBLIC,
        DATA_ROAMING to JumpEvidence.AOSP_PUBLIC,
        WIRELESS_SETTINGS to JumpEvidence.AOSP_PUBLIC,
    )

    fun validate() {
        check(defaultOrder.distinct().size == defaultOrder.size)
        check(groups.keys == known)
        check(evidence.keys == known)
    }
}

object ChainSelector {
    fun mergeOrder(saved: List<String>?, defaults: List<String>, known: Set<String>): List<String> {
        if (saved.isNullOrEmpty()) return defaults.filter { it in known }
        val kept = saved.filter { it in known }.distinct()
        val missing = defaults.filter { it in known && it !in kept }
        return kept + missing
    }

    fun select(
        order: List<String>,
        disabled: Set<String>,
        resolvable: Set<String>,
        groups: Map<String, JumpGroup>,
        group: JumpGroup?,
    ): String? {
        return order.firstOrNull { id ->
            id !in disabled &&
                id in resolvable &&
                (group == null || groups[id] == group)
        }
    }

    fun selectForFocus(
        order: List<String>,
        disabled: Set<String>,
        resolvable: Set<String>,
        groups: Map<String, JumpGroup>,
        focus: LaunchFocus,
    ): String? = when (focus) {
        LaunchFocus.ANY -> select(order, disabled, resolvable, groups, null)
        LaunchFocus.WIFI ->
            select(order, disabled, resolvable, groups, JumpGroup.WIFI)
                ?: select(order, disabled, resolvable, groups, JumpGroup.GENERIC)
        LaunchFocus.SIM ->
            select(order, disabled, resolvable, groups, JumpGroup.SIM)
                ?: select(order, disabled, resolvable, groups, JumpGroup.GENERIC)
    }

    fun selectSimPage(
        order: List<String>,
        disabled: Set<String>,
        resolvable: Set<String>,
        groups: Map<String, JumpGroup>,
    ): String? {
        return select(order, disabled, resolvable, groups, JumpGroup.SIM)
            ?: select(order, disabled, resolvable, groups, JumpGroup.GENERIC)
    }
}
