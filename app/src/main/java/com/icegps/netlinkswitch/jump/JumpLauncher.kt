package com.icegps.netlinkswitch.jump

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import android.util.Log
import com.icegps.netlinkswitch.logic.JumpGroup

sealed class LaunchResult {
    data class Opened(val jumpId: String) : LaunchResult()
    data class None(val tried: List<String>) : LaunchResult()
}

class JumpLauncher(private val catalog: JumpCatalog) {
    fun resolvableIds(context: Context): Set<String> {
        return catalog.all().mapNotNull { jump ->
            if (resolveInfo(context, jump.createIntent()) != null) jump.id else null
        }.toSet()
    }

    fun componentLabel(context: Context, id: String): String? {
        val jump = catalog.byId(id) ?: return null
        val info = resolveInfo(context, jump.createIntent()) ?: return null
        val activity = info.activityInfo ?: return null
        return "${activity.packageName}/${activity.name}"
    }

    fun launchExact(context: Context, id: String): LaunchResult {
        val jump = catalog.byId(id) ?: return LaunchResult.None(listOf(id))
        return tryStart(context, jump) ?: LaunchResult.None(listOf(id))
    }

    fun launchFirst(
        context: Context,
        order: List<String>,
        disabled: Set<String>,
        group: JumpGroup?,
        fallbackGroup: JumpGroup? = null,
    ): LaunchResult {
        val primary = walk(context, order, disabled, group)
        if (primary is LaunchResult.Opened) return primary
        if (fallbackGroup != null && fallbackGroup != group) {
            val fallback = walk(context, order, disabled, fallbackGroup)
            if (fallback is LaunchResult.Opened) return fallback
        }
        return primary
    }

    private fun walk(
        context: Context,
        order: List<String>,
        disabled: Set<String>,
        group: JumpGroup?,
    ): LaunchResult {
        val tried = mutableListOf<String>()
        for (id in order) {
            if (id in disabled) continue
            val jump = catalog.byId(id) ?: continue
            if (group != null && jump.group != group) continue
            tried += id
            val opened = tryStart(context, jump)
            if (opened != null) return opened
        }
        return LaunchResult.None(tried)
    }

    private fun tryStart(context: Context, jump: SystemJump): LaunchResult.Opened? {
        val intent = jump.createIntent()
        if (resolveInfo(context, intent) == null) return null
        return try {
            context.startActivity(intent)
            LaunchResult.Opened(jump.id)
        } catch (t: Throwable) {
            Log.w(TAG, "Could not open ${jump.id}", t)
            null
        }
    }

    private fun resolveInfo(context: Context, intent: Intent): ResolveInfo? {
        val pm = context.packageManager
        val primary = resolveWith(pm, intent, PackageManager.MATCH_DEFAULT_ONLY)
        if (primary != null) return primary
        if (intent.component != null) return resolveWith(pm, intent, 0)
        return null
    }

    private fun resolveWith(pm: PackageManager, intent: Intent, flags: Int): ResolveInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, flags)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "resolveActivity failed", t)
            null
        }
    }

    private companion object {
        const val TAG = "NetLinkSwitch"
    }
}
