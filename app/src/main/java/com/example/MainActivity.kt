package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.GameProfileEntity
import com.example.ui.MainViewModel
import com.example.ui.components.GlassBottomDock
import com.example.ui.components.ObsidianBackdrop
import com.example.ui.components.tabIcon
import com.example.ui.navigation.MainTab
import com.example.ui.navigation.SubScreen
import com.example.ui.screens.BoostTab
import com.example.ui.screens.CockpitTab
import com.example.ui.screens.GamesTab
import com.example.ui.screens.MonitorTab
import com.example.ui.screens.SystemTab
import com.example.ui.screens.sub.FrozenAppsManagerScreen
import com.example.ui.screens.sub.GameProfileDetailScreen
import com.example.ui.screens.sub.OverlayCockpitSettingsScreen
import com.example.ui.screens.sub.ProtectedAppsManagerScreen
import com.example.ui.screens.sub.QuickShellConsoleScreen
import com.example.ui.screens.sub.RamPurgeResultScreen
import com.example.ui.screens.sub.RestoreSnapshotsScreen
import com.example.ui.screens.sub.SessionPostMatchReportScreen
import com.example.ui.screens.sub.ShizukuBridgeGuideScreen
import com.example.ui.screens.sub.ThermalAndBatteryGuardScreen
import com.example.ui.screens.sub.UpdateAndBackupScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ObsidianAbyss
import com.example.ui.theme.OceanElevated
import com.example.ui.theme.OceanMidnight
import com.example.ui.theme.RielzGameBoostTheme
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RielzGameBoostTheme {
                RielzAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun RielzAppShell(viewModel: MainViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setBackgroundState(false)
                Lifecycle.Event.ON_STOP -> viewModel.setBackgroundState(true)
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Request POST_NOTIFICATIONS gracefully on Android 13+
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {}
    )
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
    val gameProfiles by viewModel.gameProfiles.collectAsStateWithLifecycle()
    val protectedApps by viewModel.protectedApps.collectAsStateWithLifecycle()
    val frozenApps by viewModel.frozenApps.collectAsStateWithLifecycle()
    val gamingSessions by viewModel.gamingSessions.collectAsStateWithLifecycle()
    val restoreSnapshots by viewModel.restoreSnapshots.collectAsStateWithLifecycle()
    val tweakStates by viewModel.tweakStates.collectAsStateWithLifecycle()
    val prefsState by viewModel.prefsState.collectAsStateWithLifecycle()
    val installedApps by viewModel.managerApps.collectAsStateWithLifecycle()
    val lastPurgeReport by viewModel.lastPurgeReport.collectAsStateWithLifecycle()
    val isPurging by viewModel.isPurging.collectAsStateWithLifecycle()
    val ramHistory by viewModel.ramHistory.collectAsStateWithLifecycle()
    val fpsHistory by viewModel.fpsHistory.collectAsStateWithLifecycle()
    val tempHistory by viewModel.tempHistory.collectAsStateWithLifecycle()
    val quickShellEntries by viewModel.quickShellEntries.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val hudRunning by viewModel.hudRunning.collectAsStateWithLifecycle()
    val compilingPackage by viewModel.compilingPackage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MainTab.COCKPIT) }
    var currentSubScreen by remember { mutableStateOf<SubScreen?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(Unit) {
        viewModel.postMatchSessionId.collect { sessionId ->
            currentSubScreen = SubScreen.SessionPostMatchReport(sessionId)
        }
    }

    BackHandler(enabled = currentSubScreen != null) {
        currentSubScreen = null
    }

    val activeSnapshots = remember(restoreSnapshots) {
        restoreSnapshots.filter { !it.isRestored }
    }

    ObsidianBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    if (currentSubScreen == null) {
                        FloatingActionButton(
                            onClick = { currentSubScreen = SubScreen.QuickShellConsole },
                            containerColor = OceanElevated,
                            contentColor = ElectricCyan,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .padding(bottom = if (useRail) 8.dp else 4.dp)
                                .testTag("quickshell_fab")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Terminal,
                                contentDescription = "Buka QuickShell Terminal"
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && currentSubScreen == null) {
                        GlassBottomDock(
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && currentSubScreen == null) {
                        NavigationRail(
                            modifier = Modifier.fillMaxHeight(),
                            containerColor = OceanMidnight.copy(alpha = 0.85f)
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(tabIcon(tab, selected), contentDescription = tab.label)
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = TextPrimary,
                                        indicatorColor = OceanElevated,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val sub = currentSubScreen
                        if (sub != null) {
                            when (sub) {
                                is SubScreen.GameProfileDetail -> {
                                    val profile = gameProfiles.firstOrNull { it.packageName == sub.packageName }
                                    GameProfileDetailScreen(
                                        profile = profile,
                                        compilingPackage = compilingPackage,
                                        onSave = viewModel::saveGameProfile,
                                        onDelete = viewModel::removeGameProfile,
                                        onLaunch = viewModel::launchGameAndBoost,
                                        onCompile = viewModel::compileGameArt,
                                        onBack = { currentSubScreen = null }
                                    )
                                }
                                SubScreen.RamPurgeResult -> RamPurgeResultScreen(
                                    report = lastPurgeReport,
                                    onRunAgain = { viewModel.runDeepSafePurge() },
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.ProtectedAppsManager -> ProtectedAppsManagerScreen(
                                    protectedApps = protectedApps,
                                    installedApps = installedApps,
                                    onAddProtected = { viewModel.addProtectedApp(it) },
                                    onRemoveProtected = viewModel::removeProtectedApp,
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.FrozenAppsManager -> FrozenAppsManagerScreen(
                                    frozenApps = frozenApps,
                                    installedApps = installedApps,
                                    isShizukuReady = shizukuStatus.isOperational,
                                    onFreeze = { viewModel.freezeApp(it) },
                                    onUnfreeze = viewModel::unfreezeApp,
                                    onBack = { currentSubScreen = null }
                                )
                                is SubScreen.SessionPostMatchReport -> {
                                    val session = gamingSessions.firstOrNull { it.id == sub.sessionId }
                                    SessionPostMatchReportScreen(
                                        session = session,
                                        buildCsv = viewModel::buildSessionCsv,
                                        onBack = { currentSubScreen = null }
                                    )
                                }
                                SubScreen.RestoreSnapshots -> RestoreSnapshotsScreen(
                                    snapshots = restoreSnapshots,
                                    onRestoreOne = viewModel::restoreSingleSnapshot,
                                    onRestoreAll = viewModel::emergencyRestoreAll,
                                    onClearRestored = viewModel::clearRestoredHistory,
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.QuickShellConsole -> QuickShellConsoleScreen(
                                    entries = quickShellEntries,
                                    isSuperLowRam = telemetry.isSuperLowRamActive,
                                    onExecute = viewModel::executeQuickShell,
                                    onClear = viewModel::clearQuickShell,
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.ShizukuBridgeGuide -> ShizukuBridgeGuideScreen(
                                    status = shizukuStatus,
                                    hasOverlayPerm = viewModel.hasOverlayPermission(),
                                    hasUsagePerm = viewModel.hasUsageStatsPermission(),
                                    onRequestPermission = viewModel::requestShizukuPermission,
                                    onRefresh = viewModel::refreshShizuku,
                                    onRebind = viewModel::rebindShizuku,
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.OverlayCockpitSettings -> OverlayCockpitSettingsScreen(
                                    prefsState = prefsState,
                                    preferences = viewModel.getPrefsRef(),
                                    hudRunning = hudRunning,
                                    onToggleHud = viewModel::toggleFloatingHud,
                                    onTriggerAfkDim = viewModel::triggerAfkDimOverlay,
                                    onUpdatePref = viewModel::updatePreference,
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.ThermalAndBatteryGuard -> ThermalAndBatteryGuardScreen(
                                    telemetry = telemetry,
                                    prefsState = prefsState,
                                    preferences = viewModel.getPrefsRef(),
                                    onUpdatePref = viewModel::updatePreference,
                                    onBack = { currentSubScreen = null }
                                )
                                SubScreen.UpdateAndBackup -> UpdateAndBackupScreen(
                                    updateState = updateState,
                                    prefsState = prefsState,
                                    preferences = viewModel.getPrefsRef(),
                                    onCheckUpdate = viewModel::checkForUpdates,
                                    onExportJson = viewModel::exportProfilesJson,
                                    onImportJson = viewModel::importProfilesJson,
                                    onUpdatePref = viewModel::updatePreference,
                                    onBack = { currentSubScreen = null }
                                )
                            }
                        } else {
                            val listPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = 92.dp
                            )
                            when (selectedTab) {
                                MainTab.COCKPIT -> CockpitTab(
                                    telemetry = telemetry,
                                    shizukuStatus = shizukuStatus,
                                    hudRunning = hudRunning,
                                    crosshairEnabled = prefsState.crosshairEnabled,
                                    isPurging = isPurging,
                                    lastPurgeReport = lastPurgeReport,
                                    activeSnapshots = activeSnapshots,
                                    latestSession = gamingSessions.firstOrNull(),
                                    updateState = updateState,
                                    onRunPurge = {
                                        viewModel.runDeepSafePurge {
                                            currentSubScreen = SubScreen.RamPurgeResult
                                        }
                                    },
                                    onToggleHud = viewModel::toggleFloatingHud,
                                    onTriggerAfkDim = viewModel::triggerAfkDimOverlay,
                                    onToggleCrosshair = viewModel::toggleCrosshairOverlay,
                                    onEmergencyRestore = viewModel::emergencyRestoreAll,
                                    onRequestShizuku = viewModel::requestShizukuPermission,
                                    onRefreshShizuku = {
                                        viewModel.refreshShizuku()
                                        viewModel.rebindShizuku()
                                    },
                                    onOpenSubScreen = { currentSubScreen = it },
                                    contentPadding = listPadding
                                )
                                MainTab.GAMES -> GamesTab(
                                    profiles = gameProfiles,
                                    installedApps = installedApps,
                                    onRefreshApps = viewModel::loadInstalledApps,
                                    onAddProfile = { appInfo ->
                                        viewModel.saveGameProfile(
                                            GameProfileEntity(
                                                packageName = appInfo.packageName,
                                                label = appInfo.label
                                            )
                                        )
                                    },
                                    onLaunchGame = viewModel::launchGameAndBoost,
                                    onOpenProfileDetail = { pkg ->
                                        currentSubScreen = SubScreen.GameProfileDetail(pkg)
                                    },
                                    contentPadding = listPadding
                                )
                                MainTab.BOOST -> BoostTab(
                                    tweaks = tweakStates,
                                    activeSnapshots = activeSnapshots,
                                    shizukuStatus = shizukuStatus,
                                    isPurging = isPurging,
                                    inGameRamGuardMode = prefsState.inGameRamGuardMode,
                                    onSelectRamGuardMode = viewModel::setInGameRamGuardMode,
                                    onToggleTweak = viewModel::toggleTweak,
                                    onRunPurge = {
                                        viewModel.runDeepSafePurge {
                                            currentSubScreen = SubScreen.RamPurgeResult
                                        }
                                    },
                                    onEmergencyRestore = viewModel::emergencyRestoreAll,
                                    onOpenSubScreen = { currentSubScreen = it },
                                    contentPadding = listPadding
                                )
                                MainTab.MONITOR -> MonitorTab(
                                    telemetry = telemetry,
                                    ramHistory = ramHistory,
                                    fpsHistory = fpsHistory,
                                    tempHistory = tempHistory,
                                    sessions = gamingSessions,
                                    onOpenSubScreen = { currentSubScreen = it },
                                    contentPadding = listPadding
                                )
                                MainTab.SYSTEM -> SystemTab(
                                    shizukuStatus = shizukuStatus,
                                    hasOverlayPerm = viewModel.hasOverlayPermission(),
                                    hasUsagePerm = viewModel.hasUsageStatsPermission(),
                                    protectedCount = protectedApps.size,
                                    frozenCount = frozenApps.size,
                                    activeSnapshotCount = activeSnapshots.size,
                                    onOpenSubScreen = { currentSubScreen = it },
                                    contentPadding = listPadding
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
