package com.icegps.netlinkswitch.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.icegps.netlinkswitch.NetLinkApp
import com.icegps.netlinkswitch.R
import com.icegps.netlinkswitch.data.UserSettings
import com.icegps.netlinkswitch.jump.JumpCatalog
import com.icegps.netlinkswitch.jump.LaunchResult
import com.icegps.netlinkswitch.jump.OemPages
import com.icegps.netlinkswitch.logic.ChainSelector
import com.icegps.netlinkswitch.logic.JumpIds
import com.icegps.netlinkswitch.logic.LaunchPlanner
import com.icegps.netlinkswitch.logic.LinkKind
import com.icegps.netlinkswitch.logic.TargetMatch
import com.icegps.netlinkswitch.logic.TargetState
import com.icegps.netlinkswitch.net.LinkSnapshot
import com.icegps.netlinkswitch.overlay.OverlayService
import com.icegps.netlinkswitch.ui.theme.NetLinkTheme
import kotlinx.coroutines.launch

private enum class AppScreen { Home, Guide, Order, Test }

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val expanded = calculateWindowSizeClass(this).widthSizeClass == WindowWidthSizeClass.Expanded
            NetLinkTheme {
                NetLinkRoot(expanded)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NetLinkRoot(expanded: Boolean) {
    val context = LocalContext.current
    val app = context.applicationContext as NetLinkApp
    val container = app.container
    var screenName by rememberSaveable { mutableStateOf(AppScreen.Home.name) }
    val screen = runCatching { AppScreen.valueOf(screenName) }.getOrDefault(AppScreen.Home)
    var link by remember { mutableStateOf(container.links.current) }
    var settings by remember { mutableStateOf(container.prefs.snapshot()) }
    var running by remember { mutableStateOf(OverlayService.isRunning.get()) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var awaitingStart by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(Unit) {
        val stopLink = container.links.addListener { link = it }
        val stopPrefs = container.prefs.observe { settings = container.prefs.snapshot() }
        onDispose {
            stopLink()
            stopPrefs()
        }
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick += 1
                running = OverlayService.isRunning.get()
                container.links.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (awaitingStart) {
            awaitingStart = false
            ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
            running = true
        }
    }
    val phoneLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        container.links.refresh()
    }

    fun report(result: LaunchResult) {
        val text = when (result) {
            is LaunchResult.Opened -> {
                val title = container.jumps.byId(result.jumpId)?.titleRes?.let(context::getString).orEmpty()
                context.getString(R.string.toast_opened, title)
            }
            is LaunchResult.None -> context.getString(R.string.toast_none)
        }
        scope.launch { snackbar.showSnackbar(text) }
    }

    fun startOverlay() {
        if (!Settings.canDrawOverlays(context)) {
            OemPages.openOverlay(context)
            scope.launch { snackbar.showSnackbar(context.getString(R.string.home_need_overlay)) }
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            awaitingStart = true
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        ContextCompat.startForegroundService(context, Intent(context, OverlayService::class.java))
        running = true
    }

    BackHandler(enabled = screen != AppScreen.Home) { screenName = AppScreen.Home.name }

    val title = when (screen) {
        AppScreen.Home -> stringResource(R.string.app_name)
        AppScreen.Guide -> stringResource(R.string.home_guide)
        AppScreen.Order -> stringResource(R.string.home_order)
        AppScreen.Test -> stringResource(R.string.home_test)
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (screen != AppScreen.Home) {
                        IconButton(onClick = { screenName = AppScreen.Home.name }) {
                            Icon(
                                imageVector = ImageVector.vectorResource(R.drawable.ic_back),
                                contentDescription = stringResource(R.string.cd_back),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        when (screen) {
            AppScreen.Home -> HomeScreen(
                modifier = Modifier.padding(padding),
                link = link,
                settings = settings,
                running = running,
                expanded = expanded,
                resumeTick = resumeTick,
                onStart = ::startOverlay,
                onStop = {
                    context.startService(Intent(context, OverlayService::class.java).setAction(OverlayService.ACTION_STOP))
                    running = false
                },
                onArm = { container.prefs.setArmed(it) },
                onOpenTarget = { report(container.switcher.openTarget(context, it, link)) },
                onOpenSim = { report(container.switcher.openSim(context)) },
                onGuide = { screenName = AppScreen.Guide.name },
                onOrder = { screenName = AppScreen.Order.name },
                onTest = { screenName = AppScreen.Test.name },
            )
            AppScreen.Guide -> GuideScreen(
                modifier = Modifier.padding(padding),
                resumeTick = resumeTick,
                onRequestPhone = { phoneLauncher.launch(Manifest.permission.READ_PHONE_STATE) },
                onRequestNotifications = {
                    if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                },
                onMessage = { text -> scope.launch { snackbar.showSnackbar(text) } },
            )
            AppScreen.Order -> OrderScreen(
                modifier = Modifier.padding(padding),
                settings = settings,
                resumeTick = resumeTick,
                onToggle = { id, enabled ->
                    val next = container.prefs.disabled().toMutableSet()
                    if (enabled) next.remove(id) else next.add(id)
                    container.prefs.setDisabled(next)
                },
                onMove = { target, id, delta ->
                    val order = container.prefs.orderFor(target).toMutableList()
                    val index = order.indexOf(id)
                    val dest = index + delta
                    if (index >= 0 && dest in order.indices) {
                        val item = order.removeAt(index)
                        order.add(dest, item)
                        container.prefs.setOrder(target, order)
                    }
                },
                onReset = {
                    container.prefs.clearOrders()
                    container.prefs.setDisabled(emptySet())
                },
            )
            AppScreen.Test -> TestScreen(
                modifier = Modifier.padding(padding),
                resumeTick = resumeTick,
                onOpen = { id -> report(container.launcher.launchExact(context, id)) },
            )
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    link: LinkSnapshot,
    settings: UserSettings,
    running: Boolean,
    expanded: Boolean,
    resumeTick: Int,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onArm: (TargetState) -> Unit,
    onOpenTarget: (TargetState) -> Unit,
    onOpenSim: () -> Unit,
    onGuide: () -> Unit,
    onOrder: () -> Unit,
    onTest: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as NetLinkApp
    val resolvable = remember(settings, resumeTick, link.kind, link.dataSlot) {
        app.container.launcher.resolvableIds(context)
    }
    val focus = LaunchPlanner.focus(link.kind, link.dataSlot, settings.armed)
    val primaryId = ChainSelector.selectForFocus(
        settings.orders.getValue(settings.armed),
        settings.disabled,
        resolvable,
        JumpIds.groups,
        focus,
    )
    val simTarget = settings.lastLaunched ?: settings.armed
    val simId = ChainSelector.selectSimPage(
        settings.orders.getValue(simTarget),
        settings.disabled,
        resolvable,
        JumpIds.groups,
    )
    val primaryTitle = primaryId?.let { stringResource(JumpCatalog.byId(it)!!.titleRes) }
    val simTitle = simId?.let { stringResource(JumpCatalog.byId(it)!!.titleRes) }
    val fold = rememberFold()
    val status: @Composable () -> Unit = {
        StatusBlock(link, fold)
        TargetCard(TargetState.WIFI_ON_SIM1, settings.armed, link, onArm, onOpenTarget)
        TargetCard(TargetState.WIFI_OFF_SIM2, settings.armed, link, onArm, onOpenTarget)
    }
    val controls: @Composable () -> Unit = {
        NextBlock(settings, simTarget, primaryTitle, simTitle, link)
        OverlayBlock(running, Settings.canDrawOverlays(context), onStart, onStop, onOpenSim)
        TextButton(onClick = onOrder, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_order)) }
        TextButton(onClick = onTest, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_test)) }
        TextButton(onClick = onGuide, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.home_guide)) }
    }
    if (expanded) {
        Row(
            modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(Modifier.weight(1.1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                status()
            }
            Column(Modifier.weight(0.9f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                controls()
            }
        }
    } else {
        Column(
            modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            status()
            controls()
        }
    }
}

@Composable
private fun rememberFold(): FoldUi {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val flow = remember(activity) { WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity) }
    val info by flow.collectAsStateWithLifecycle(initialValue = WindowLayoutInfo(emptyList()))
    val configuration = LocalConfiguration.current
    val bounds = remember(configuration.screenWidthDp, configuration.screenHeightDp, configuration.orientation) {
        val wm = context.getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics.bounds
        } else {
            val point = android.graphics.Point()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealSize(point)
            android.graphics.Rect(0, 0, point.x, point.y)
        }
    }
    val feature = info.displayFeatures.filterIsInstance<FoldingFeature>().firstOrNull()
    val posture = when (feature?.state) {
        FoldingFeature.State.FLAT -> stringResource(R.string.fold_flat)
        FoldingFeature.State.HALF_OPENED -> stringResource(R.string.fold_half)
        else -> stringResource(R.string.fold_none)
    }
    val hinge = when (feature?.orientation) {
        FoldingFeature.Orientation.VERTICAL -> stringResource(R.string.fold_hinge_vertical)
        FoldingFeature.Orientation.HORIZONTAL -> stringResource(R.string.fold_hinge_horizontal)
        else -> null
    }
    return FoldUi(posture, hinge, bounds.width(), bounds.height())
}

private data class FoldUi(val posture: String, val hinge: String?, val widthPx: Int, val heightPx: Int)

@Composable
private fun StatusBlock(link: LinkSnapshot, fold: FoldUi) {
    androidx.compose.material3.Surface(
        color = if (link.monitorFailed) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.home_current), style = MaterialTheme.typography.titleMedium)
            Text(linkLabel(LocalContext.current, link), style = MaterialTheme.typography.headlineLarge)
            Text(dataSimLine(link), style = MaterialTheme.typography.bodyLarge)
            val hint = statusHint(link)
            if (hint != null) Text(stringResource(hint), style = MaterialTheme.typography.bodyMedium)
        }
    }
    Text(
        stringResource(R.string.home_window, fold.widthPx, fold.heightPx, fold.posture, fold.hinge ?: stringResource(R.string.fold_hinge_none)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun dataSimLine(link: LinkSnapshot): String {
    val context = LocalContext.current
    return when {
        link.dataSlot == null && !link.phonePermissionGranted -> context.getString(R.string.data_sim_need_permission)
        link.dataSlot == null -> context.getString(R.string.data_sim_unknown)
        else -> {
            val slot = context.getString(R.string.data_sim_slot, link.dataSlot + 1)
            if (link.carrier != null) "$slot · ${link.carrier}" else slot
        }
    }
}

private fun statusHint(link: LinkSnapshot): Int? = when {
    link.monitorFailed -> R.string.hint_monitor_failed
    link.kind == LinkKind.WIFI && link.dataSlot == 0 -> R.string.hint_wifi_sim1
    link.kind == LinkKind.WIFI && link.dataSlot == 1 -> R.string.hint_wifi_sim2
    link.kind == LinkKind.WIFI -> R.string.hint_wifi_slot_unknown
    link.kind == LinkKind.SIM2 -> R.string.hint_on_sim2
    link.kind == LinkKind.SIM1 -> R.string.hint_on_sim1
    link.kind == LinkKind.NONE -> R.string.hint_none
    link.kind == LinkKind.VPN -> R.string.hint_vpn
    else -> null
}

@Composable
private fun TargetCard(
    target: TargetState,
    armed: TargetState,
    link: LinkSnapshot,
    onArm: (TargetState) -> Unit,
    onOpen: (TargetState) -> Unit,
) {
    val selected = target == armed
    val detail = when (target) {
        TargetState.WIFI_ON_SIM1 -> R.string.target_wifi_sim1_detail
        TargetState.WIFI_OFF_SIM2 -> R.string.target_sim2_detail
    }
    OutlinedCard(
        onClick = { onArm(target) },
        modifier = Modifier.fillMaxWidth(),
        border = androidx.compose.foundation.BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        colors = androidx.compose.material3.CardDefaults.outlinedCardColors(
            containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (selected) {
                Text(stringResource(R.string.home_armed_badge), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Text(targetLabel(LocalContext.current, target), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(detail), style = MaterialTheme.typography.bodyMedium)
            val wifi = TargetMatch.wifiMet(link.kind, target)
            val sim = TargetMatch.simMet(link.dataSlot, target)
            Text(stringResource(R.string.step_line, stringResource(R.string.step_wifi), stepWord(wifi)))
            Text(stringResource(R.string.step_line, stringResource(R.string.step_sim), stepWord(sim)))
            TextButton(onClick = { onOpen(target) }) { Text(stringResource(R.string.home_open)) }
        }
    }
}

@Composable
private fun stepWord(met: Boolean?): String = when (met) {
    true -> stringResource(R.string.step_met)
    false -> stringResource(R.string.step_missing)
    null -> stringResource(R.string.step_unknown)
}

@Composable
private fun NextBlock(
    settings: UserSettings,
    simTarget: TargetState,
    primaryTitle: String?,
    simTitle: String?,
    link: LinkSnapshot,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.home_semi_auto), style = MaterialTheme.typography.bodyMedium)
        if (TargetMatch.achieved(link.kind, link.dataSlot, settings.armed)) {
            Text(stringResource(R.string.home_achieved), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            if (primaryTitle != null) stringResource(R.string.home_primary, primaryTitle) else stringResource(R.string.home_primary_missing),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            if (simTitle != null) {
                stringResource(R.string.home_sim_jump, targetLabel(LocalContext.current, simTarget), simTitle)
            } else {
                stringResource(R.string.home_sim_missing)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun OverlayBlock(
    running: Boolean,
    canDraw: Boolean,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenSim: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(if (running) R.string.home_overlay_running else R.string.home_overlay_stopped),
            style = MaterialTheme.typography.titleMedium,
        )
        if (!canDraw) Text(stringResource(R.string.home_need_overlay), color = MaterialTheme.colorScheme.error)
        if (running) {
            FilledTonalButton(onClick = onStop, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_stop))
            }
        } else {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.home_start))
            }
        }
        FilledTonalButton(onClick = onOpenSim, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.home_open_sim))
        }
    }
}
