package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import android.view.inputmethod.InputMethodManager
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.model.PurgeReport
import com.example.data.repository.RielzRepository
import com.example.shizuku.ShizukuBridge
import com.example.telemetry.DeviceTelemetryReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Triple-Protected Deep Safe RAM Purge Engine.
 * NEVER touches:
 * - Important system apps (FLAG_SYSTEM & FLAG_UPDATED_SYSTEM_APP + explicit prefix whitelist)
 * - Target game & all registered games
 * - RielzGameBoost itself
 * - Keyboards (all enabled IMEs + Gboard/SwiftKey/etc.)
 * - Phone / Dialer / Telecom / SMS / Wi-Fi / Bluetooth / NetworkStack
 * - Shizuku & OEM GameSpaces (XArena, ColorOS, MIUI, Samsung Game)
 * - Active foreground / protected adj processes (TOP/PER/PERU/FGS/BTOP/BFGS/IMPF)
 * - User-locked protected_apps from Room
 *
 * STRICT RULE: If foreground cannot be verified, ABORT ALL force-stop / killBackgroundProcesses calls.
 */
class SafeRamPurgeEngine(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge,
    private val telemetryReader: DeviceTelemetryReader,
    private val repository: RielzRepository
) {

    private val coreExactWhitelist = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.dialer",
        "com.android.incallui",
        "com.android.mms",
        "com.android.messaging",
        "com.android.contacts",
        "com.android.networkstack",
        "com.android.bluetooth",
        "com.android.wifi",
        "com.android.nfc",
        "com.android.se",
        "com.android.keychain",
        "com.android.emergency",
        "com.android.cellbroadcastreceiver",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.webview",
        "com.google.android.trichromelibrary",
        "com.google.android.networkstack",
        "com.google.android.dialer",
        "com.google.android.inputmethod.latin",
        "com.google.android.apps.messaging",
        "com.google.android.contacts",
        "com.google.android.permissioncontroller",
        "com.google.android.ext.services",
        "com.google.android.ims",
        "moe.shizuku.privileged.api",
        "com.touchtype.swiftkey",
        "com.samsung.android.honeyboard",
        "com.miui.securitycenter",
        "com.miui.securityinputmethod",
        "com.transsion.gamespace.app",
        "com.transsion.xarena"
    )

    private val corePrefixWhitelist = listOf(
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.server.telecom",
        "com.android.networkstack",
        "com.android.bluetooth",
        "com.android.wifi",
        "com.android.providers.",
        "com.android.inputmethod.",
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.google.android.webview",
        "com.google.android.trichromelibrary",
        "com.google.android.networkstack",
        "com.google.android.dialer",
        "com.google.android.inputmethod.",
        "moe.shizuku.",
        "rikka.shizuku",
        "com.transsion.gamespace",
        "com.transsion.xarena",
        "com.heytap.gamespace",
        "com.coloros.gamespace",
        "com.oplus.games",
        "com.miui.securitycenter",
        "com.samsung.android.game.",
        "com.facemoji.",
        "com.qualcomm.",
        "com.mediatek."
    )

    suspend fun executeDeepSafePurge(targetGamePackage: String?): PurgeReport =
        withContext(Dispatchers.IO) {
            val ramBefore = telemetryReader.readRam()
            val (verifiedFg, fgMethod) = telemetryReader.detectForegroundPackage()

            val protectedDb = repository.getProtectedPackageNames()
            val registeredGames = repository.getRegisteredGamePackages()
            val launcherPkgs = resolveLauncherPackages()
            val imePkgs = resolveImePackages()
            val phoneAndSmsPkgs = resolveDialerAndSmsPackages()

            val baseWhitelist = buildSet {
                add(context.packageName)
                targetGamePackage?.let { add(it) }
                addAll(registeredGames)
                addAll(protectedDb)
                addAll(launcherPkgs)
                addAll(imePkgs)
                addAll(phoneAndSmsPkgs)
                addAll(coreExactWhitelist)
            }

            val pm = context.packageManager
            val installed = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())

            fun isSystemOrProtected(app: ApplicationInfo, dynamicActive: Set<String>): Boolean {
                val pkg = app.packageName
                val isSystemFlag = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val isCorePrefix = corePrefixWhitelist.any { pkg.startsWith(it) }
                return isSystemFlag || isUpdatedSystem || isCorePrefix || pkg in baseWhitelist || pkg in dynamicActive
            }

            // STRICT RULE: Abort completely if foreground cannot be verified!
            // Still populate skippedWhitelisted so user sees every important app is strictly shielded.
            if (verifiedFg.isNullOrBlank()) {
                val shieldedList = installed
                    .filter { isSystemOrProtected(it, emptySet()) }
                    .map { it.packageName }
                    .sorted()
                return@withContext PurgeReport(
                    isAborted = true,
                    abortReason = "Foreground gagal diverifikasi. Semua force-stop / killBackgroundProcesses dibatalkan demi keamanan sistem. Aktifkan Shizuku atau izin UsageStats agar foreground terdeteksi.",
                    verifiedForegroundPkg = null,
                    foregroundDetectionMethod = fgMethod,
                    targetGamePkg = targetGamePackage,
                    stoppedPackages = emptyList(),
                    skippedWhitelisted = shieldedList,
                    methodUsed = "ABORTED",
                    ramBeforeMb = ramBefore.usedMb,
                    ramAfterMb = ramBefore.usedMb,
                    freedMb = 0L
                )
            }

            val dynamicActive = shizukuBridge.getActiveProtectedPackages() + verifiedFg
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val useShizuku = shizukuBridge.serviceOrNull() != null
            val installedByPkg = installed.associateBy { it.packageName }

            // Capture real PSS top RAM consumers BEFORE stopping non-whitelisted user apps
            val topConsumers = if (useShizuku) {
                shizukuBridge.readTopMemoryConsumers()
                    .filter { entry ->
                        val info = installedByPkg[entry.packageName]
                        info != null && !isSystemOrProtected(info, dynamicActive)
                    }
                    .take(12)
            } else {
                emptyList()
            }

            val stopped = mutableListOf<String>()
            val restricted = mutableListOf<String>()
            val skipped = mutableListOf<String>()

            for (app in installed) {
                val pkg = app.packageName
                if (isSystemOrProtected(app, dynamicActive)) {
                    skipped.add(pkg)
                    continue
                }

                if (useShizuku) {
                    val ok = shizukuBridge.forceStop(pkg)
                    if (ok) {
                        stopped.add(pkg)
                        // Reversible background restriction to prevent auto-restart during gameplay
                        repository.saveSnapshot(
                            RestoreSnapshotEntity(
                                snapshotKey = "bg_restrict_$pkg",
                                category = "BG_RESTRICT",
                                label = "Auto-Restrict $pkg",
                                originalValue = pkg,
                                appliedValue = "ignore+restricted",
                                isRestored = false
                            )
                        )
                        val opOk = shizukuBridge.setRunAnyInBackground(pkg, false)
                        val bucketOk = shizukuBridge.setStandbyBucket(pkg, "restricted")
                        if (opOk || bucketOk) {
                            restricted.add(pkg)
                        }
                    }
                } else {
                    runCatching { am?.killBackgroundProcesses(pkg) }
                    stopped.add(pkg)
                }
            }

            var killedCached = false
            var trimmedCaches = false
            if (useShizuku) {
                killedCached = shizukuBridge.killAllCachedProcesses()
                trimmedCaches = shizukuBridge.trimAppCaches("512M")
            }

            // Give kernel a brief moment to reclaim memory before measuring real delta
            delay(350L)
            val ramAfter = telemetryReader.readRam()
            val freedMb = (ramBefore.usedMb - ramAfter.usedMb).coerceAtLeast(0L)

            PurgeReport(
                isAborted = false,
                verifiedForegroundPkg = verifiedFg,
                foregroundDetectionMethod = fgMethod,
                targetGamePkg = targetGamePackage,
                stoppedPackages = stopped.sorted(),
                restrictedPackages = restricted.sorted(),
                skippedWhitelisted = skipped.sorted(),
                topMemoryConsumers = topConsumers,
                killedCachedProcesses = killedCached,
                trimmedAppCaches = trimmedCaches,
                methodUsed = if (useShizuku) "SHIZUKU_FORCE_STOP" else "FALLBACK_KILL_BG",
                ramBeforeMb = ramBefore.usedMb,
                ramAfterMb = ramAfter.usedMb,
                freedMb = freedMb
            )
        }

    /**
     * Lightweight mid-game RAM guard (Option 1):
     * Calls ONLY `am kill-all` (idle cached processes). Avoids `pm trim-caches` I/O spikes and mass `force-stop` stutter.
     */
    suspend fun executeLightCachedTrim(): Boolean = withContext(Dispatchers.IO) {
        if (shizukuBridge.serviceOrNull() == null) return@withContext false
        shizukuBridge.killAllCachedProcesses()
    }

    /**
     * Critical mid-game sniper guard (Option 2):
     * Strictly verifies foreground == targetGamePackage, protects active adj processes (TOP/PER/PERU/FGS/BTOP/BFGS/IMPF),
     * full system/keyboard/phone/Shizuku/game/protected_apps whitelist, and force-stops at most [maxCount] top RAM consumers.
     */
    suspend fun executeSniperTopConsumers(
        targetGamePackage: String,
        maxCount: Int = 3
    ): Result<Pair<List<String>, Long>> = withContext(Dispatchers.IO) {
        if (shizukuBridge.serviceOrNull() == null) {
            return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
        }
        val (verifiedFg, _) = telemetryReader.detectForegroundPackage()
        if (verifiedFg.isNullOrBlank() || verifiedFg != targetGamePackage) {
            return@withContext Result.failure(IllegalStateException("ABORTED_FOREGROUND_MISMATCH"))
        }

        val ramBefore = telemetryReader.readRam()
        val protectedDb = repository.getProtectedPackageNames()
        val registeredGames = repository.getRegisteredGamePackages()
        val baseWhitelist = buildSet {
            add(context.packageName)
            add(targetGamePackage)
            addAll(registeredGames)
            addAll(protectedDb)
            addAll(resolveLauncherPackages())
            addAll(resolveImePackages())
            addAll(resolveDialerAndSmsPackages())
            addAll(coreExactWhitelist)
        }
        val dynamicActive = shizukuBridge.getActiveProtectedPackages() + verifiedFg
        val pm = context.packageManager
        val installedByPkg = runCatching { pm.getInstalledApplications(0) }
            .getOrDefault(emptyList())
            .associateBy { it.packageName }

        val targets = shizukuBridge.readTopMemoryConsumers()
            .filter { entry ->
                val app = installedByPkg[entry.packageName] ?: return@filter false
                val isSystemFlag = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val isCorePrefix = corePrefixWhitelist.any { app.packageName.startsWith(it) }
                !(isSystemFlag || isUpdatedSystem || isCorePrefix || app.packageName in baseWhitelist || app.packageName in dynamicActive)
            }
            .take(maxCount)

        val stopped = mutableListOf<String>()
        for (target in targets) {
            if (shizukuBridge.forceStop(target.packageName)) {
                stopped.add(target.packageName)
            }
        }
        delay(250L)
        val ramAfter = telemetryReader.readRam()
        val freedMb = (ramBefore.usedMb - ramAfter.usedMb).coerceAtLeast(0L)
        Result.success(stopped to freedMb)
    }

    fun resolveLauncherPackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return runCatching {
            context.packageManager.queryIntentActivities(intent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .toSet()
        }.getOrDefault(emptySet())
    }

    private fun resolveImePackages(): Set<String> {
        val result = mutableSetOf<String>()
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.enabledInputMethodList?.forEach { info ->
                info.packageName?.let { result.add(it) }
            }
        }
        runCatching {
            val defaultIme = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.DEFAULT_INPUT_METHOD
            )
            defaultIme?.substringBefore('/')?.takeIf { it.isNotBlank() }?.let { result.add(it) }
        }
        return result
    }

    private fun resolveDialerAndSmsPackages(): Set<String> {
        val result = mutableSetOf<String>()
        runCatching {
            val tm = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            tm?.defaultDialerPackage?.takeIf { it.isNotBlank() }?.let { result.add(it) }
        }
        runCatching {
            Telephony.Sms.getDefaultSmsPackage(context)?.takeIf { it.isNotBlank() }?.let { result.add(it) }
        }
        return result
    }
}
