package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.RielzGameBoostApp
import com.example.data.local.FrozenAppEntity
import com.example.data.local.GameProfileEntity
import com.example.data.local.GamingSessionEntity
import com.example.data.local.InGameRamGuardMode
import com.example.data.local.ProtectedAppEntity
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.local.RielzPrefsState
import com.example.data.local.TweakStateEntity
import com.example.data.model.DeviceTelemetrySnapshot
import com.example.data.model.InstalledAppInfo
import com.example.data.model.OverlayControlSnapshot
import com.example.data.model.PurgeReport
import com.example.data.model.QuickShellEntry
import com.example.data.model.ShizukuStatus
import com.example.data.remote.UpdateCheckResult
import com.example.data.remote.VersionComparator
import com.example.overlay.FloatingHudService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ActiveSessionTracker(
    val packageName: String,
    val gameLabel: String,
    val startedAtMs: Long,
    val startRamPercent: Int,
    var minRamPercent: Int,
    val startTempC: Float?,
    var peakTempC: Float?,
    var purgedCount: Int,
    val presetUsed: String,
    val fpsSamples: MutableList<Float> = mutableListOf(),
    val onePercentLows: MutableList<Float> = mutableListOf(),
    val frameTimesMs: MutableList<Float> = mutableListOf(),
    val jankPercents: MutableList<Float> = mutableListOf(),
    var lastSource: String = "N/A",
    var launcherDetectedSinceMs: Long? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as RielzGameBoostApp
    private val container = app.container
    private val repository = container.repository
    private val shizukuBridge = container.shizukuBridge
    private val telemetryReader = container.telemetryReader
    private val fpsEngine = container.fpsEngine
    private val purgeEngine = container.ramPurgeEngine
    private val tweakEngine = container.tweakEngine
    private val lowRamManager = container.lowRamManager
    private val prefs = container.preferences

    // Reactive Room & DataStore streams
    val gameProfiles: StateFlow<List<GameProfileEntity>> = repository.gameProfiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val protectedApps: StateFlow<List<ProtectedAppEntity>> = repository.protectedApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val frozenApps: StateFlow<List<FrozenAppEntity>> = repository.frozenApps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val gamingSessions: StateFlow<List<GamingSessionEntity>> = repository.gamingSessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val restoreSnapshots: StateFlow<List<RestoreSnapshotEntity>> = repository.restoreSnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val tweakStates: StateFlow<List<TweakStateEntity>> = repository.tweakStates
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val prefsState: StateFlow<RielzPrefsState> = prefs.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), RielzPrefsState())

    val shizukuStatus: StateFlow<ShizukuStatus> = shizukuBridge.status

    private val _telemetry = MutableStateFlow(DeviceTelemetrySnapshot())
    val telemetry: StateFlow<DeviceTelemetrySnapshot> = _telemetry.asStateFlow()

    private val _ramHistory = MutableStateFlow<List<Int>>(emptyList())
    val ramHistory: StateFlow<List<Int>> = _ramHistory.asStateFlow()

    private val _fpsHistory = MutableStateFlow<List<Float?>>(emptyList())
    val fpsHistory: StateFlow<List<Float?>> = _fpsHistory.asStateFlow()

    private val _tempHistory = MutableStateFlow<List<Float?>>(emptyList())
    val tempHistory: StateFlow<List<Float?>> = _tempHistory.asStateFlow()

    // Heavy app list cleared automatically when in background && RAM >= 85%
    private val _managerApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val managerApps: StateFlow<List<InstalledAppInfo>> = _managerApps.asStateFlow()

    private val _lastPurgeReport = MutableStateFlow<PurgeReport?>(null)
    val lastPurgeReport: StateFlow<PurgeReport?> = _lastPurgeReport.asStateFlow()

    private val _isPurging = MutableStateFlow(false)
    val isPurging: StateFlow<Boolean> = _isPurging.asStateFlow()

    private val _quickShellEntries = MutableStateFlow<List<QuickShellEntry>>(emptyList())
    val quickShellEntries: StateFlow<List<QuickShellEntry>> = _quickShellEntries.asStateFlow()

    private val _updateState = MutableStateFlow<UpdateCheckResult>(UpdateCheckResult.Idle)
    val updateState: StateFlow<UpdateCheckResult> = _updateState.asStateFlow()

    private val _hudRunning = MutableStateFlow(FloatingHudService.isServiceAlive(app))
    val hudRunning: StateFlow<Boolean> = _hudRunning.asStateFlow()

    private val _compilingPackage = MutableStateFlow<String?>(null)
    val compilingPackage: StateFlow<String?> = _compilingPackage.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    private val _postMatchSessionId = MutableSharedFlow<Long>(extraBufferCapacity = 2)
    val postMatchSessionId = _postMatchSessionId.asSharedFlow()

    private val _isInBackground = MutableStateFlow(false)
    private var activeSession: ActiveSessionTracker? = null
    private var pollingJob: Job? = null
    private var launcherPackages: Set<String> = emptySet()

    // Mid-game RAM guard trackers (prevents false spikes & thrashing)
    private var highRam85SinceMs: Long? = null
    private var highRam90SinceMs: Long? = null
    private var lastLightTrimAtMs: Long = 0L
    private var lastSniperAtMs: Long = 0L
    private var lastManualRamWarnAtMs: Long = 0L
    private var sniperRunsThisSession: Int = 0
    private var keepAliveAppliedForSession: Boolean = false

    init {
        viewModelScope.launch(Dispatchers.IO) {
            launcherPackages = purgeEngine.resolveLauncherPackages()
        }
        loadInstalledApps()
        startTelemetryLoop()
    }

    fun setBackgroundState(isBackground: Boolean) {
        _isInBackground.value = isBackground
        val ramPct = _telemetry.value.ram.usedPercent
        val isGameActive = _telemetry.value.activeGamePackage != null || activeSession != null
        val lowRamActive = lowRamManager.evaluate(
            isBackground = isBackground,
            ramUsedPercent = ramPct,
            thresholdPct = prefsState.value.superLowRamThresholdPct,
            isGameActive = isGameActive
        )
        if (lowRamManager.shouldClearManagerApps(isBackground, ramPct, isGameActive)) {
            _managerApps.value = emptyList()
        }
        if (lowRamActive) {
            capQuickShellHistory(lowRamManager.maxQuickShellHistory(true))
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val apps = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
            val result = apps
                .filter { info ->
                    val isLauncherApp = pm.getLaunchIntentForPackage(info.packageName) != null
                    isLauncherApp && info.packageName != app.packageName
                }
                .map { info ->
                    val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                    val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        info.category == ApplicationInfo.CATEGORY_GAME
                    } else {
                        false
                    }
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val cachedIcon = lowRamManager.getCachedIcon(info.packageName)
                    val icon = cachedIcon ?: if (!lowRamManager.isSuperLowRamActive) {
                        runCatching { pm.getApplicationIcon(info) }.getOrNull()?.also {
                            lowRamManager.putCachedIcon(info.packageName, it)
                        }
                    } else null
                    InstalledAppInfo(
                        packageName = info.packageName,
                        label = label,
                        isGameCategory = isGame,
                        isSystemApp = isSys,
                        isEnabled = info.enabled,
                        icon = icon
                    )
                }
                .sortedWith(compareByDescending<InstalledAppInfo> { it.isGameCategory }.thenBy { it.label.lowercase() })
            _managerApps.value = result
        }
    }

    private fun startTelemetryLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val p = prefsState.value
                val ram = telemetryReader.readRam()
                val bat = telemetryReader.readBattery()
                val (fgPkg, fgSource) = telemetryReader.detectForegroundPackage()
                val registeredGame = gameProfiles.value.firstOrNull { it.packageName == fgPkg }
                val isGameActive = registeredGame != null || activeSession != null
                val superLow = lowRamManager.evaluate(
                    isBackground = _isInBackground.value,
                    ramUsedPercent = ram.usedPercent,
                    thresholdPct = p.superLowRamThresholdPct,
                    isGameActive = isGameActive
                )
                if (lowRamManager.shouldClearManagerApps(_isInBackground.value, ram.usedPercent, isGameActive)) {
                    _managerApps.value = emptyList()
                }
                if (superLow) {
                    capQuickShellHistory(lowRamManager.maxQuickShellHistory(true))
                }
                val targetPkg = when {
                    registeredGame != null -> registeredGame.packageName
                    !fgPkg.isNullOrBlank() && fgPkg != app.packageName && fgPkg !in launcherPackages -> fgPkg
                    else -> null
                }

                val fpsSample = fpsEngine.sample(targetPkg, app.packageName)
                val shizukuReady = shizukuStatus.value.isOperational
                if (shizukuReady && !keepAliveAppliedForSession) {
                    keepAliveAppliedForSession = true
                    shizukuBridge.applyKeepAliveForSelf()
                } else if (!shizukuReady) {
                    keepAliveAppliedForSession = false
                }
                val zones = if (shizukuReady) {
                    telemetryReader.readThermalZones()
                } else emptyList()

                val isThermalWarn = (bat.tempCelsius ?: 0f) >= p.thermalGuardThresholdC
                val isChargingWarn = p.chargingHeatGuardEnabled && bat.isCharging && (bat.tempCelsius ?: 0f) >= (p.thermalGuardThresholdC - 3f)

                val interval = lowRamManager.pollingIntervalMs(superLow, isGameActive)
                val snap = DeviceTelemetrySnapshot(
                    fps = fpsSample,
                    ram = ram,
                    battery = bat,
                    foregroundPackage = fgPkg,
                    foregroundSource = fgSource,
                    activeGamePackage = registeredGame?.packageName,
                    isSuperLowRamActive = superLow,
                    pollingIntervalMs = interval,
                    watchdogIntervalMs = lowRamManager.watchdogIntervalMs(),
                    thermalZones = zones,
                    isThermalWarning = isThermalWarn,
                    isChargingHeatWarning = isChargingWarn,
                    timestampMs = System.currentTimeMillis()
                )
                _telemetry.value = snap

                // Append lightweight rolling history (max 28 points)
                _ramHistory.value = (_ramHistory.value + ram.usedPercent).takeLast(28)
                _fpsHistory.value = (_fpsHistory.value + fpsSample.avgFps).takeLast(28)
                _tempHistory.value = (_tempHistory.value + bat.tempCelsius).takeLast(28)

                // Push heartbeat snapshot to Native View FloatingHudService
                FloatingHudService.activeInstanceSnapshotListener?.invoke(
                    OverlayControlSnapshot(
                        fpsLabel = fpsSample.avgFps?.let { String.format("%.0f", it) } ?: "N/A",
                        fpsSource = fpsSample.source,
                        ramPercent = ram.usedPercent,
                        batteryTempC = bat.tempCelsius,
                        batteryPercent = bat.levelPercent,
                        activeGameLabel = registeredGame?.label ?: fgPkg,
                        isShizukuConnected = shizukuStatus.value.isOperational,
                        isSuperLowRam = superLow,
                        isThermalWarning = isThermalWarn,
                        sessionStartedAtMs = activeSession?.startedAtMs,
                        timestampMs = System.currentTimeMillis()
                    )
                )

                // Auto-detect game & Post-Match Report tracking
                if (p.autoDetectGameEnabled) {
                    handleAutoGameLifecycle(fgPkg, registeredGame, snap, p.autoExitSeconds)
                }

                // In-game RAM guard (Option 1 / Option 2 / Option 3 selected by user)
                handleInGameRamGuard(
                    mode = p.inGameRamGuardMode,
                    fgPkg = fgPkg,
                    registeredGame = registeredGame,
                    ramUsedPercent = ram.usedPercent,
                    now = snap.timestampMs
                )

                _hudRunning.value = FloatingHudService.isServiceAlive(app)
                delay(interval)
            }
        }
    }

    private suspend fun handleInGameRamGuard(
        mode: String,
        fgPkg: String?,
        registeredGame: GameProfileEntity?,
        ramUsedPercent: Int,
        now: Long
    ) {
        if (registeredGame == null || fgPkg != registeredGame.packageName) {
            highRam85SinceMs = null
            highRam90SinceMs = null
            return
        }

        if (ramUsedPercent >= 85) {
            if (highRam85SinceMs == null) highRam85SinceMs = now
        } else {
            highRam85SinceMs = null
        }

        if (ramUsedPercent >= 90) {
            if (highRam90SinceMs == null) highRam90SinceMs = now
        } else {
            highRam90SinceMs = null
        }

        val sustained85Ms = highRam85SinceMs?.let { now - it } ?: 0L
        val sustained90Ms = highRam90SinceMs?.let { now - it } ?: 0L

        when (mode) {
            InGameRamGuardMode.LIGHT_KILL_ALL -> {
                if (sustained85Ms >= 6_000L && now - lastLightTrimAtMs >= 75_000L) {
                    lastLightTrimAtMs = now
                    val ok = purgeEngine.executeLightCachedTrim()
                    if (ok) {
                        _uiMessages.tryEmit("RAM Guard Ringan: proses cached dibersihkan (RAM $ramUsedPercent%)")
                    }
                }
            }
            InGameRamGuardMode.SNIPER_TOP3 -> {
                if (
                    sustained90Ms >= 8_000L &&
                    now - lastSniperAtMs >= 120_000L &&
                    sniperRunsThisSession < 3 &&
                    shizukuStatus.value.isOperational
                ) {
                    lastSniperAtMs = now
                    sniperRunsThisSession++
                    purgeEngine.executeSniperTopConsumers(registeredGame.packageName, maxCount = 3)
                        .onSuccess { (stopped, freedMb) ->
                            if (stopped.isNotEmpty()) {
                                _uiMessages.tryEmit("RAM Sniper: ${stopped.size} app dihentikan • +${freedMb} MB lega")
                            }
                        }
                } else if (
                    ramUsedPercent in 85..89 &&
                    sustained85Ms >= 6_000L &&
                    now - lastLightTrimAtMs >= 75_000L
                ) {
                    lastLightTrimAtMs = now
                    val ok = purgeEngine.executeLightCachedTrim()
                    if (ok) {
                        _uiMessages.tryEmit("RAM Guard Ringan: proses cached dibersihkan (RAM $ramUsedPercent%)")
                    }
                }
            }
            InGameRamGuardMode.MANUAL_ONLY -> {
                if (sustained85Ms >= 8_000L && now - lastManualRamWarnAtMs >= 120_000L) {
                    lastManualRamWarnAtMs = now
                    _uiMessages.tryEmit("RAM tinggi ($ramUsedPercent%) — mode Manual aktif, tidak ada kill otomatis")
                }
            }
        }
    }

    private suspend fun handleAutoGameLifecycle(
        fgPkg: String?,
        profile: GameProfileEntity?,
        snap: DeviceTelemetrySnapshot,
        autoExitSeconds: Int
    ) {
        val current = activeSession
        val now = System.currentTimeMillis()

        if (current == null && profile != null) {
            val tracker = ActiveSessionTracker(
                packageName = profile.packageName,
                gameLabel = profile.label,
                startedAtMs = now,
                startRamPercent = snap.ram.usedPercent,
                minRamPercent = snap.ram.usedPercent,
                startTempC = snap.battery.tempCelsius,
                peakTempC = snap.battery.tempCelsius,
                purgedCount = 0,
                presetUsed = profile.preset
            )
            activeSession = tracker
            sniperRunsThisSession = 0
            highRam85SinceMs = null
            highRam90SinceMs = null
            repository.upsertGameProfile(profile.copy(lastPlayedAt = now))
            if (profile.autoPurgeOnLaunch) {
                val report = purgeEngine.executeDeepSafePurge(profile.packageName)
                tracker.purgedCount = report.stoppedPackages.size
                _lastPurgeReport.value = report
            }
            if (profile.autoBoost && shizukuStatus.value.isOperational) {
                tweakEngine.applyGameProfile(profile, null)
            }
            _uiMessages.tryEmit("Auto-Boost aktif untuk ${profile.label}")
            return
        }

        if (current != null) {
            if (fgPkg == current.packageName) {
                current.launcherDetectedSinceMs = null
                current.minRamPercent = minOf(current.minRamPercent, snap.ram.usedPercent)
                snap.battery.tempCelsius?.let { t ->
                    current.peakTempC = maxOf(current.peakTempC ?: t, t)
                }
                if (snap.fps.hasRealData) {
                    snap.fps.avgFps?.let { current.fpsSamples.add(it) }
                    snap.fps.onePercentLowFps?.let { current.onePercentLows.add(it) }
                    snap.fps.avgFrameTimeMs?.let { current.frameTimesMs.add(it) }
                    snap.fps.jankPercent?.let { current.jankPercents.add(it) }
                    current.lastSource = snap.fps.source
                }
            } else if (fgPkg != null && fgPkg in launcherPackages) {
                val since = current.launcherDetectedSinceMs ?: now.also {
                    current.launcherDetectedSinceMs = it
                }
                if (now - since >= autoExitSeconds * 1000L) {
                    finalizeActiveSessionAndRestore(current)
                }
            }
        }
    }

    private suspend fun finalizeActiveSessionAndRestore(session: ActiveSessionTracker) {
        activeSession = null
        sniperRunsThisSession = 0
        highRam85SinceMs = null
        highRam90SinceMs = null
        val prev = repository.getLastSessionWithFps(session.packageName)
        val avgFps = session.fpsSamples.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val oneLow = session.onePercentLows.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val avgFrameMs = session.frameTimesMs.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val jankPct = session.jankPercents.takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val delta = if (avgFps != null && prev?.avgFps != null) avgFps - prev.avgFps else null

        val entity = GamingSessionEntity(
            packageName = session.packageName,
            gameLabel = session.gameLabel,
            startedAt = session.startedAtMs,
            endedAt = System.currentTimeMillis(),
            avgFps = avgFps,
            onePercentLowFps = oneLow,
            avgFrameTimeMs = avgFrameMs,
            jankPercent = jankPct,
            startTempC = session.startTempC,
            peakTempC = session.peakTempC,
            startRamPercent = session.startRamPercent,
            minRamPercent = session.minRamPercent,
            purgedCount = session.purgedCount,
            telemetrySource = if (avgFps != null) session.lastSource else _telemetry.value.fps.source,
            fpsDeltaFromPrev = delta,
            presetUsed = session.presetUsed
        )
        val id = repository.recordSession(entity)
        tweakEngine.restoreAllSnapshots()
        _postMatchSessionId.tryEmit(id)
        _uiMessages.tryEmit("Sesi ${session.gameLabel} selesai — sistem dipulihkan")
    }

    fun runDeepSafePurge(targetGamePkg: String? = null, onDone: (() -> Unit)? = null) {
        if (_isPurging.value) return
        viewModelScope.launch {
            _isPurging.value = true
            val report = purgeEngine.executeDeepSafePurge(targetGamePkg ?: _telemetry.value.activeGamePackage)
            _lastPurgeReport.value = report
            _isPurging.value = false
            val msg = if (report.isAborted) {
                "Purge dibatalkan: foreground tidak terverifikasi"
            } else {
                "Selesai: ${report.stoppedPackages.size} app diproses • +${report.freedMb} MB lega"
            }
            _uiMessages.tryEmit(msg)
            onDone?.invoke()
        }
    }

    fun launchGameAndBoost(profile: GameProfileEntity) {
        viewModelScope.launch {
            if (profile.autoPurgeOnLaunch) {
                val report = purgeEngine.executeDeepSafePurge(profile.packageName)
                _lastPurgeReport.value = report
            }
            if (profile.autoBoost && shizukuStatus.value.isOperational) {
                tweakEngine.applyGameProfile(profile, null)
            }
            repository.upsertGameProfile(profile.copy(lastPlayedAt = System.currentTimeMillis()))
            val launchIntent = app.packageManager.getLaunchIntentForPackage(profile.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { app.startActivity(launchIntent) }
                    .onFailure { _uiMessages.tryEmit("Gagal membuka ${profile.label}") }
            } else {
                _uiMessages.tryEmit("Aplikasi ${profile.label} tidak ditemukan")
            }
        }
    }

    fun saveGameProfile(profile: GameProfileEntity) {
        viewModelScope.launch {
            repository.upsertGameProfile(profile)
            _uiMessages.tryEmit("Profil ${profile.label} disimpan")
        }
    }

    fun removeGameProfile(packageName: String) {
        viewModelScope.launch {
            repository.deleteGameProfile(packageName)
            _uiMessages.tryEmit("Profil dihapus")
        }
    }

    fun compileGameArt(profile: GameProfileEntity, mode: String) {
        if (_compilingPackage.value != null) return
        if (!shizukuStatus.value.isOperational) {
            _uiMessages.tryEmit("NO_SHIZUKU: Pre-compile ART membutuhkan Shizuku aktif")
            return
        }
        viewModelScope.launch {
            _compilingPackage.value = profile.packageName
            _uiMessages.tryEmit("Menjalankan compile $mode untuk ${profile.label}...")
            val result = tweakEngine.compileGameArt(profile.packageName, mode)
            _compilingPackage.value = null
            result.onSuccess { msg ->
                repository.upsertGameProfile(profile.copy(lastCompiledAt = System.currentTimeMillis()))
                _uiMessages.tryEmit("Compile selesai: $msg")
            }.onFailure { err ->
                _uiMessages.tryEmit("Compile gagal: ${err.message ?: "unknown"}")
            }
        }
    }

    fun toggleTweak(tweak: TweakStateEntity, enable: Boolean) {
        viewModelScope.launch {
            val res = tweakEngine.toggleTweak(tweak, enable)
            res.onSuccess { _uiMessages.tryEmit(it) }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Gagal mengubah tweak") }
        }
    }

    fun restoreSingleSnapshot(key: String) {
        viewModelScope.launch {
            tweakEngine.restoreSnapshotByKey(key)
                .onSuccess { _uiMessages.tryEmit(it) }
                .onFailure { _uiMessages.tryEmit(it.message ?: "Gagal memulihkan snapshot") }
        }
    }

    fun emergencyRestoreAll() {
        viewModelScope.launch {
            val (ok, fail) = tweakEngine.restoreAllSnapshots()
            if (FloatingHudService.isServiceAlive(app)) {
                FloatingHudService.stop(app)
                _hudRunning.value = false
            }
            _uiMessages.tryEmit("System Restore: $ok dipulihkan, $fail gagal/dilewati")
        }
    }

    fun clearRestoredHistory() {
        viewModelScope.launch {
            repository.clearRestoredSnapshots()
            _uiMessages.tryEmit("Riwayat snapshot lama dibersihkan")
        }
    }

    fun addProtectedApp(appInfo: InstalledAppInfo, reason: String = "Dilindungi pengguna") {
        viewModelScope.launch {
            repository.addProtectedApp(
                ProtectedAppEntity(
                    packageName = appInfo.packageName,
                    label = appInfo.label,
                    reason = reason,
                    isSystemLocked = false
                )
            )
            _uiMessages.tryEmit("${appInfo.label} ditambahkan ke daftar lindung")
        }
    }

    fun removeProtectedApp(pkg: String) {
        viewModelScope.launch {
            repository.removeUserProtectedApp(pkg)
            _uiMessages.tryEmit("Aplikasi dihapus dari daftar lindung")
        }
    }

    fun freezeApp(appInfo: InstalledAppInfo, note: String = "") {
        viewModelScope.launch {
            if (!shizukuStatus.value.isOperational) {
                _uiMessages.tryEmit("NO_SHIZUKU: Freeze aplikasi membutuhkan Shizuku")
                return@launch
            }
            repository.saveSnapshot(
                RestoreSnapshotEntity(
                    snapshotKey = "freeze_${appInfo.packageName}",
                    category = "APP_STATE",
                    label = "Freeze ${appInfo.label}",
                    originalValue = appInfo.packageName,
                    appliedValue = "DISABLED",
                    isRestored = false
                )
            )
            val ok = shizukuBridge.setPackageEnabled(appInfo.packageName, false)
            if (ok) {
                repository.markAppFrozen(
                    FrozenAppEntity(
                        packageName = appInfo.packageName,
                        label = appInfo.label,
                        note = note
                    )
                )
                _uiMessages.tryEmit("${appInfo.label} dibekukan")
            } else {
                _uiMessages.tryEmit("Sistem menolak freeze ${appInfo.label}")
            }
        }
    }

    fun unfreezeApp(frozen: FrozenAppEntity) {
        viewModelScope.launch {
            if (!shizukuStatus.value.isOperational) {
                _uiMessages.tryEmit("NO_SHIZUKU: Unfreeze aplikasi membutuhkan Shizuku")
                return@launch
            }
            val ok = shizukuBridge.setPackageEnabled(frozen.packageName, true)
            if (ok) {
                repository.removeFrozenApp(frozen.packageName)
                repository.markSnapshotRestored("freeze_${frozen.packageName}")
                _uiMessages.tryEmit("${frozen.label} diaktifkan kembali")
            } else {
                _uiMessages.tryEmit("Gagal mengaktifkan ${frozen.label}")
            }
        }
    }

    fun executeQuickShell(command: String) {
        val trimmed = command.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val output = shizukuBridge.exec(trimmed)
            val isErr = output.startsWith("ERROR:") || output.startsWith("NO_SHIZUKU:")
            val entry = QuickShellEntry(command = trimmed, output = output.ifBlank { "(exit 0 — tidak ada output)" }, isError = isErr)
            val maxItems = lowRamManager.maxQuickShellHistory(lowRamManager.isSuperLowRamActive)
            _quickShellEntries.value = (_quickShellEntries.value + entry).takeLast(maxItems)
            prefs.saveQuickShellHistory(_quickShellEntries.value.map { it.command }, maxItems)
        }
    }

    fun clearQuickShell() {
        _quickShellEntries.value = emptyList()
    }

    private fun capQuickShellHistory(maxItems: Int) {
        if (_quickShellEntries.value.size > maxItems) {
            _quickShellEntries.value = _quickShellEntries.value.takeLast(maxItems)
        }
    }

    fun requestShizukuPermission() = shizukuBridge.requestPermission()
    fun refreshShizuku() = shizukuBridge.refreshStatus()
    fun rebindShizuku() = shizukuBridge.bindUserService()

    fun toggleFloatingHud() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(app)) {
            _uiMessages.tryEmit("Aktifkan izin Overlay (Tampil di atas aplikasi lain) dulu")
            return
        }
        if (FloatingHudService.isServiceAlive(app)) {
            FloatingHudService.stop(app)
            _hudRunning.value = false
            _uiMessages.tryEmit("Floating HUD & Edge Cockpit dimatikan")
        } else {
            FloatingHudService.start(app, prefs = prefsState.value)
            _hudRunning.value = true
            _uiMessages.tryEmit("Floating HUD & Edge Cockpit aktif")
        }
    }

    fun triggerAfkDimOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(app)) {
            _uiMessages.tryEmit("Aktifkan izin Overlay untuk memakai AFK Layar Gelap")
            return
        }
        FloatingHudService.start(app, FloatingHudService.ACTION_SHOW_AFK_DIM, prefsState.value)
        _hudRunning.value = true
    }

    fun toggleCrosshairOverlay() {
        viewModelScope.launch {
            val next = !prefsState.value.crosshairEnabled
            prefs.setCrosshairEnabled(next)
            val updated = prefsState.value.copy(crosshairEnabled = next)
            if (FloatingHudService.isServiceAlive(app)) {
                FloatingHudService.start(app, FloatingHudService.ACTION_RELOAD_PREFS, updated)
            }
            _uiMessages.tryEmit(if (next) "Crosshair diaktifkan" else "Crosshair dimatikan")
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch(Dispatchers.IO) {
            _updateState.value = UpdateCheckResult.Checking
            runCatching { container.updateApi.getLatestRelease() }
                .onSuccess { release ->
                    val remoteTag = release.tagName?.takeIf { it.isNotBlank() }
                    prefs.setLastUpdateCheck(System.currentTimeMillis())
                    if (remoteTag != null && VersionComparator.isNewer(remoteTag, BuildConfig.VERSION_NAME)) {
                        _updateState.value = UpdateCheckResult.UpdateAvailable(
                            latestTag = remoteTag,
                            title = release.name ?: "Rilis $remoteTag",
                            releaseNotes = release.body ?: "Pembaruan tersedia di GitHub Releases.",
                            releaseUrl = release.htmlUrl ?: "https://github.com/zmrlvzrust/RielzGameBoost/releases"
                        )
                    } else {
                        _updateState.value = UpdateCheckResult.UpToDate(
                            currentVersion = BuildConfig.VERSION_NAME,
                            checkedTag = remoteTag
                        )
                    }
                }
                .onFailure { err ->
                    _updateState.value = UpdateCheckResult.Error(
                        err.message ?: "Gagal menghubungi GitHub Releases"
                    )
                }
        }
    }

    fun setInGameRamGuardMode(mode: String) {
        viewModelScope.launch {
            prefs.setInGameRamGuardMode(mode)
            val label = when (mode) {
                InGameRamGuardMode.SNIPER_TOP3 -> "Sniper Top 3 (>90%)"
                InGameRamGuardMode.MANUAL_ONLY -> "Manual / Awal Sesi"
                else -> "Ringan Otomatis (am kill-all)"
            }
            _uiMessages.tryEmit("Mode RAM Guard: $label")
        }
    }

    fun updatePreference(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            val latest = prefs.prefsFlow.first()
            if (FloatingHudService.isServiceAlive(app)) {
                FloatingHudService.start(app, FloatingHudService.ACTION_RELOAD_PREFS, latest)
            }
        }
    }

    suspend fun exportProfilesJson(): String = withContext(Dispatchers.IO) {
        repository.exportProfilesToJson()
    }

    fun importProfilesJson(raw: String) {
        viewModelScope.launch {
            repository.importProfilesFromJson(raw)
                .onSuccess { count -> _uiMessages.tryEmit("$count profil game berhasil diimpor") }
                .onFailure { _uiMessages.tryEmit("Format JSON profil tidak valid") }
        }
    }

    fun buildSessionCsv(session: GamingSessionEntity): String = repository.buildSessionCsv(session)

    fun hasOverlayPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(app)

    fun hasUsageStatsPermission(): Boolean = telemetryReader.hasUsageStatsPermission()

    fun getPrefsRef() = prefs

    override fun onCleared() {
        pollingJob?.cancel()
        super.onCleared()
    }
}
