package com.icegps.netlinkswitch.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.jump.OemPages

@Composable
fun GuideScreen(
    modifier: Modifier,
    resumeTick: Int,
    onRequestPhone: () -> Unit,
    onRequestNotifications: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val overlay = remember(resumeTick) { Settings.canDrawOverlays(context) }
    val phone = remember(resumeTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    }
    val notifications = remember(resumeTick) {
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
    val battery = remember(resumeTick) {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }
    val os = remember { OemPages.osLabel() }
    val opened = stringResource(R.string.guide_opened)
    val missing = stringResource(R.string.guide_unavailable)

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(R.string.guide_intro), style = MaterialTheme.typography.bodyLarge)
        Text(
            if (os == null) stringResource(R.string.guide_os_unknown) else stringResource(R.string.guide_os_value, os),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(stringResource(R.string.guide_search_tip), style = MaterialTheme.typography.bodyMedium)
        Text(stringResource(R.string.guide_taps), style = MaterialTheme.typography.bodyMedium)

        PermissionBlock(
            title = stringResource(R.string.guide_overlay_title),
            body = stringResource(R.string.guide_overlay_body),
            status = if (overlay) stringResource(R.string.guide_status_on) else stringResource(R.string.guide_status_off),
            button = stringResource(R.string.guide_overlay_button),
            onClick = {
                val ok = OemPages.openOverlay(context)
                onMessage(if (ok) opened else missing)
            },
        )
        PermissionBlock(
            title = stringResource(R.string.guide_popup_title),
            body = stringResource(R.string.guide_popup_body),
            status = stringResource(R.string.guide_status_unknown),
            button = stringResource(R.string.guide_popup_button),
            onClick = {
                val ok = OemPages.openMiuiPermissionEditor(context)
                onMessage(if (ok) opened else context.getString(R.string.guide_popup_missing))
            },
        )
        PermissionBlock(
            title = stringResource(R.string.guide_notif_title),
            body = stringResource(R.string.guide_notif_body),
            status = if (notifications) stringResource(R.string.guide_status_on) else stringResource(R.string.guide_status_off),
            button = stringResource(R.string.guide_notif_button),
            onClick = {
                if (Build.VERSION.SDK_INT >= 33 && !notifications) onRequestNotifications()
                else {
                    val ok = OemPages.openNotificationSettings(context)
                    onMessage(if (ok) opened else missing)
                }
            },
        )
        PermissionBlock(
            title = stringResource(R.string.guide_phone_title),
            body = stringResource(R.string.guide_phone_body),
            status = if (phone) stringResource(R.string.guide_status_on) else stringResource(R.string.guide_status_off),
            button = stringResource(R.string.guide_phone_button),
            onClick = {
                if (!phone) onRequestPhone() else onMessage(context.getString(R.string.guide_status_on))
            },
        )
        PermissionBlock(
            title = stringResource(R.string.guide_auto_title),
            body = stringResource(R.string.guide_auto_body),
            status = stringResource(R.string.guide_status_unknown),
            button = stringResource(R.string.guide_auto_button),
            onClick = {
                val ok = OemPages.openMiuiAutostart(context)
                onMessage(if (ok) opened else context.getString(R.string.guide_auto_missing))
            },
        )
        PermissionBlock(
            title = stringResource(R.string.guide_battery_title),
            body = stringResource(R.string.guide_battery_body),
            status = if (battery) stringResource(R.string.guide_status_on) else stringResource(R.string.guide_status_off),
            button = stringResource(R.string.guide_battery_button),
            onClick = {
                val ok = OemPages.openBattery(context)
                onMessage(if (ok) opened else missing)
            },
        )
        PermissionBlock(
            title = stringResource(R.string.guide_details_title),
            body = stringResource(R.string.guide_details_body),
            status = "",
            button = stringResource(R.string.guide_details_button),
            onClick = {
                val ok = OemPages.openAppDetails(context)
                onMessage(if (ok) opened else missing)
            },
        )
    }
}

@Composable
private fun PermissionBlock(
    title: String,
    body: String,
    status: String,
    button: String,
    onClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (status.isNotEmpty()) {
            Text(status, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Text(body, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { Text(button) }
    }
}
