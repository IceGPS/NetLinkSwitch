package com.icegps.netlinkswitch.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.icegps.netlinkswitch.NetLinkApp
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.data.UserSettings
import com.icegps.netlinkswitch.jump.JumpCatalog
import com.icegps.netlinkswitch.logic.ChainSelector
import com.icegps.netlinkswitch.logic.JumpIds
import com.icegps.netlinkswitch.logic.TargetState

@Composable
fun OrderScreen(
    modifier: Modifier,
    settings: UserSettings,
    resumeTick: Int,
    onToggle: (String, Boolean) -> Unit,
    onMove: (TargetState, String, Int) -> Unit,
    onReset: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as NetLinkApp
    val resolvable = remember(settings, resumeTick) { app.container.launcher.resolvableIds(context) }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.order_intro), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = onReset) { Text(stringResource(R.string.order_reset)) }
        OrderSection(TargetState.WIFI_ON_SIM1, R.string.order_state1, settings, resolvable, onToggle, onMove)
        OrderSection(TargetState.WIFI_OFF_SIM2, R.string.order_state2, settings, resolvable, onToggle, onMove)
    }
}

@Composable
private fun OrderSection(
    target: TargetState,
    title: Int,
    settings: UserSettings,
    resolvable: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onMove: (TargetState, String, Int) -> Unit,
) {
    val order = settings.orders.getValue(target)
    val primary = ChainSelector.select(order, settings.disabled, resolvable, JumpIds.groups, null)
    val sim = ChainSelector.selectSimPage(order, settings.disabled, resolvable, JumpIds.groups)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
        order.forEachIndexed { index, id ->
            val jump = JumpCatalog.byId(id) ?: return@forEachIndexed
            val enabled = id !in settings.disabled
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(jump.titleRes), style = MaterialTheme.typography.titleSmall)
                            Text(evidenceLabel(LocalContext.current, jump.evidence), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Switch(checked = enabled, onCheckedChange = { onToggle(id, it) })
                    }
                    Text(stringResource(jump.detailRes), style = MaterialTheme.typography.bodySmall)
                    if (!resolvable.contains(id)) {
                        Text(stringResource(R.string.order_unresolved), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (id == primary) Text(stringResource(R.string.order_will_open), style = MaterialTheme.typography.labelLarge)
                    if (id == sim) Text(stringResource(R.string.order_long_press), style = MaterialTheme.typography.labelLarge)
                    Row {
                        TextButton(onClick = { onMove(target, id, -1) }, enabled = index > 0) { Text(stringResource(R.string.order_up)) }
                        TextButton(onClick = { onMove(target, id, 1) }, enabled = index < order.lastIndex) { Text(stringResource(R.string.order_down)) }
                    }
                }
            }
        }
    }
}

@Composable
fun TestScreen(
    modifier: Modifier,
    resumeTick: Int,
    onOpen: (String) -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as NetLinkApp
    val rows = remember(resumeTick) {
        JumpCatalog.all().map { jump ->
            jump.id to app.container.launcher.componentLabel(context, jump.id)
        }
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.test_intro), style = MaterialTheme.typography.bodyMedium)
        rows.forEach { (id, component) ->
            val jump = JumpCatalog.byId(id) ?: return@forEach
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(jump.titleRes), style = MaterialTheme.typography.titleMedium)
                    Text(evidenceLabel(context, jump.evidence), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(stringResource(jump.detailRes), style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (component == null) stringResource(R.string.test_unresolved) else stringResource(R.string.test_resolved, component),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Button(onClick = { onOpen(id) }, enabled = component != null, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.test_open))
                    }
                }
            }
        }
    }
}
