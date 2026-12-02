package com.icegps.netlinkswitch.jump

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log

object OemPages {
    fun openOverlay(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        return start(context, intent)
    }

    fun openNotificationSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        return start(context, intent)
    }

    fun openAppDetails(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        )
        return start(context, intent)
    }

    fun openBattery(context: Context): Boolean {
        val request = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:${context.packageName}"),
        )
        if (start(context, request)) return true
        val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        if (start(context, list)) return true
        return openAppDetails(context)
    }

    fun openMiuiPermissionEditor(context: Context): Boolean {
        val classes = listOf(
            "com.miui.permcenter.permissions.PermissionsEditorActivity",
            "com.miui.permcenter.permissions.AppPermissionsEditorActivity",
        )
        for (className in classes) {
            val intent = Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", className)
                .putExtra("extra_pkgname", context.packageName)
            if (start(context, intent)) return true
        }
        return false
    }

    fun openMiuiAutostart(context: Context): Boolean {
        val intent = Intent().setComponent(
            ComponentName(
                "com.miui.securitycenter",
                "com.miui.permcenter.autostart.AutoStartManagementActivity",
            ),
        )
        return start(context, intent)
    }

    fun systemProperty(key: String): String? {
        try {
            val clazz = Class.forName("android.os.SystemProperties")
            val value = clazz.getMethod("get", String::class.java).invoke(null, key) as String
            if (value.isNotBlank()) return value
        } catch (t: Throwable) {
            Log.w(TAG, "SystemProperties lookup failed for $key", t)
        }
        return try {
            val process = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
            val text = process.inputStream.bufferedReader().readText().trim()
            process.waitFor()
            text.ifBlank { null }
        } catch (t: Throwable) {
            Log.w(TAG, "getprop failed for $key", t)
            null
        }
    }

    fun osLabel(): String? {
        val hyper = systemProperty("ro.mi.os.version.name")
        val miui = systemProperty("ro.miui.ui.version.name")
        return when {
            !hyper.isNullOrBlank() && !miui.isNullOrBlank() -> "HyperOS $hyper · MIUI $miui"
            !hyper.isNullOrBlank() -> "HyperOS $hyper"
            !miui.isNullOrBlank() -> "MIUI $miui"
            else -> null
        }
    }

    private fun start(context: Context, intent: Intent): Boolean {
        val flagged = Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!resolves(context, flagged)) return false
        return try {
            context.startActivity(flagged)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "Could not open system page", t)
            false
        }
    }

    private fun resolves(context: Context, intent: Intent): Boolean {
        val pm = context.packageManager
        return try {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, 0)
            }
            info != null
        } catch (t: Throwable) {
            false
        }
    }

    private const val TAG = "NetLinkSwitch"
}
