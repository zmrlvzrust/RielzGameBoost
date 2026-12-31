package com.example.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.example.BuildConfig
import com.example.data.model.RamConsumerEntry
import com.example.data.model.ShizukuConnectionState
import com.example.data.model.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

class ShizukuBridge(private val context: Context) {

    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var userService: IArielUserService? = null
    private var isBoundAttempted = false

    private val permissionRequestCode = 9204

    private val serviceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, ArielUserService::class.java.name))
            .daemon(true)
            .processNameSuffix("ariel_service")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val userServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service != null && service.pingBinder()) {
                userService = IArielUserService.Stub.asInterface(service)
                _status.value = ShizukuStatus(
                    state = ShizukuConnectionState.CONNECTED,
                    uid = runCatching { Shizuku.getUid() }.getOrNull(),
                    versionCode = runCatching { Shizuku.getVersion() }.getOrNull(),
                    isUserServiceBound = true,
                    detailMessage = "ArielUserService AIDL terhubung"
                )
            } else {
                refreshStatus()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            isBoundAttempted = false
            refreshStatus()
        }
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatus()
        if (hasPermission()) bindUserService()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        isBoundAttempted = false
        _status.value = ShizukuStatus(
            state = ShizukuConnectionState.NOT_RUNNING,
            detailMessage = "Binder Shizuku terputus"
        )
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == permissionRequestCode) {
                if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    refreshStatus()
                    bindUserService()
                } else {
                    _status.value = ShizukuStatus(
                        state = ShizukuConnectionState.PERMISSION_DENIED,
                        detailMessage = "Izin Shizuku ditolak pengguna"
                    )
                }
            }
        }

    fun registerListeners() {
        runCatching {
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
            Shizuku.addRequestPermissionResultListener(permissionResultListener)
        }
        refreshStatus()
    }

    fun unregisterListeners() {
        runCatching {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        }
    }

    fun isShizukuInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo("moe.shizuku.privileged.api", 0)
            true
        }.getOrDefault(false)
    }

    fun hasPermission(): Boolean {
        return runCatching {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
    }

    fun refreshStatus() {
        val installed = isShizukuInstalled()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            userService = null
            _status.value = ShizukuStatus(
                state = if (installed) ShizukuConnectionState.NOT_RUNNING else ShizukuConnectionState.NOT_INSTALLED,
                detailMessage = if (installed) {
                    "Shizuku terpasang tapi belum berjalan"
                } else {
                    "Shizuku belum terpasang (mode dasar aktif)"
                }
            )
            return
        }
        val granted = runCatching {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)
        if (!granted) {
            _status.value = ShizukuStatus(
                state = ShizukuConnectionState.PERMISSION_DENIED,
                uid = runCatching { Shizuku.getUid() }.getOrNull(),
                versionCode = runCatching { Shizuku.getVersion() }.getOrNull(),
                detailMessage = "Izin Shizuku diperlukan untuk telemetri & kontrol sistem"
            )
            return
        }
        val bound = userService?.asBinder()?.pingBinder() == true
        _status.value = ShizukuStatus(
            state = if (bound) ShizukuConnectionState.CONNECTED else ShizukuConnectionState.READY_BINDING,
            uid = runCatching { Shizuku.getUid() }.getOrNull(),
            versionCode = runCatching { Shizuku.getVersion() }.getOrNull(),
            isUserServiceBound = bound,
            detailMessage = if (bound) "ArielUserService AIDL terhubung" else "Menunggu binding ArielUserService..."
        )
        if (!bound && !isBoundAttempted) {
            bindUserService()
        }
    }

    fun requestPermission() {
        runCatching {
            if (Shizuku.pingBinder()) {
                if (Shizuku.isPreV11()) {
                    _status.value = _status.value.copy(detailMessage = "Versi Shizuku terlalu lama")
                } else if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    bindUserService()
                } else {
                    Shizuku.requestPermission(permissionRequestCode)
                }
            } else {
                refreshStatus()
            }
        }.onFailure {
            refreshStatus()
        }
    }

    fun bindUserService() {
        if (!hasPermission()) return
        isBoundAttempted = true
        runCatching {
            Shizuku.bindUserService(serviceArgs, userServiceConnection)
        }.onFailure {
            isBoundAttempted = false
            _status.value = _status.value.copy(
                state = ShizukuConnectionState.READY_BINDING,
                detailMessage = "Gagal bind UserService: ${it.message ?: "unknown"}"
            )
        }
    }

    fun unbindUserService() {
        runCatching {
            Shizuku.unbindUserService(serviceArgs, userServiceConnection, true)
        }
        userService = null
        isBoundAttempted = false
    }

    fun serviceOrNull(): IArielUserService? {
        val svc = userService ?: return null
        return if (runCatching { svc.asBinder().pingBinder() }.getOrDefault(false)) svc else null
    }

    suspend fun exec(command: String): String = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext "NO_SHIZUKU: ArielUserService belum terhubung."
        runCatching { svc.execCommand(command) }
            .getOrElse { "ERROR: ${it.message ?: it.javaClass.simpleName}" }
    }

    suspend fun getTopPackage(): String? = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext null
        runCatching { svc.topPackage?.takeIf { it.isNotBlank() } }.getOrNull()
    }

    suspend fun getActiveProtectedPackages(): Set<String> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext emptySet()
        runCatching {
            svc.protectedActivePackages
                ?.lineSequence()
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.toSet()
                .orEmpty()
        }.getOrDefault(emptySet())
    }

    suspend fun forceStop(pkg: String): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.forceStopPackage(pkg) == 0 }.getOrDefault(false)
    }

    suspend fun setPackageEnabled(pkg: String, enabled: Boolean): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.setPackageEnabled(pkg, enabled) == 0 }.getOrDefault(false)
    }

    suspend fun setScreenBrightness(value0to255: Int): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.setScreenBrightness(value0to255) == 0 }.getOrDefault(false)
    }

    suspend fun getScreenBrightness(): Int? = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext null
        runCatching { svc.screenBrightness.takeIf { it in 0..255 } }.getOrNull()
    }

    suspend fun putSetting(namespace: String, key: String, value: String): Boolean =
        withContext(Dispatchers.IO) {
            val svc = serviceOrNull() ?: return@withContext false
            runCatching { svc.putSetting(namespace, key, value) == 0 }.getOrDefault(false)
        }

    suspend fun getSetting(namespace: String, key: String): String? = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext null
        runCatching {
            svc.getSetting(namespace, key)?.takeIf { it.isNotBlank() && it != "null" }
        }.getOrNull()
    }

    suspend fun readThermalZonesRaw(): String = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext ""
        runCatching { svc.readThermalZones().orEmpty() }.getOrDefault("")
    }

    suspend fun setGameMode(pkg: String, mode: String): Result<String> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
        runCatching {
            val out = svc.setGameMode(pkg, mode).orEmpty().trim()
            if (out.startsWith("ERROR:", ignoreCase = true) || out.contains("Exception", ignoreCase = true)) {
                Result.failure(IllegalStateException(out))
            } else {
                Result.success(out.ifBlank { "Game Mode $mode diterapkan" })
            }
        }.getOrElse { Result.failure(it) }
    }

    suspend fun setGameDownscale(pkg: String, scale: Float): Result<String> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
        runCatching {
            val out = svc.setGameDownscale(pkg, scale.toString()).orEmpty().trim()
            if (out.startsWith("ERROR:", ignoreCase = true) || out.contains("Exception", ignoreCase = true)) {
                Result.failure(IllegalStateException(out))
            } else {
                Result.success(out.ifBlank { "Downscale ${String.format("%.2fx", scale)} diterapkan" })
            }
        }.getOrElse { Result.failure(it) }
    }

    suspend fun resetGameIntervention(pkg: String): Result<String> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
        runCatching {
            val out = svc.resetGameIntervention(pkg).orEmpty().trim()
            Result.success(out.ifBlank { "Intervensi game direset" })
        }.getOrElse { Result.failure(it) }
    }

    suspend fun compilePackage(pkg: String, mode: String): Result<String> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
        runCatching {
            val out = svc.compilePackage(pkg, mode).orEmpty().trim()
            if (out.startsWith("ERROR:", ignoreCase = true) || out.contains("Failure", ignoreCase = true)) {
                Result.failure(IllegalStateException(out.ifBlank { "Kompilasi gagal" }))
            } else {
                Result.success(out.ifBlank { "Success ($mode)" })
            }
        }.getOrElse { Result.failure(it) }
    }

    suspend fun setFixedPerformanceMode(enabled: Boolean): Result<String> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
        runCatching {
            val out = svc.setFixedPerformanceMode(enabled).orEmpty().trim()
            if (out.startsWith("ERROR:", ignoreCase = true) || out.contains("Exception", ignoreCase = true)) {
                Result.failure(IllegalStateException(out))
            } else {
                Result.success(out.ifBlank { if (enabled) "Fixed Perf ON" else "Fixed Perf OFF" })
            }
        }.getOrElse { Result.failure(it) }
    }

    suspend fun setRunAnyInBackground(pkg: String, allow: Boolean): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.setRunAnyInBackground(pkg, allow) == 0 }.getOrDefault(false)
    }

    suspend fun setStandbyBucket(pkg: String, bucket: String): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.setStandbyBucket(pkg, bucket) == 0 }.getOrDefault(false)
    }

    suspend fun killAllCachedProcesses(): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.killAllCachedProcesses() == 0 }.getOrDefault(false)
    }

    suspend fun trimAppCaches(sizeLimit: String = "512M"): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.trimAppCaches(sizeLimit) == 0 }.getOrDefault(false)
    }

    suspend fun readTopMemoryConsumers(): List<RamConsumerEntry> = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext emptyList()
        val raw = runCatching { svc.readTopMemoryConsumers().orEmpty() }.getOrDefault("")
        if (raw.isBlank()) return@withContext emptyList()

        // Matches lines like: "  145,212K: com.whatsapp (pid 1234 / activities)" or "145212K: com.whatsapp"
        val lineRegex = Regex("""^\s*([0-9][0-9,]*)\s*K:\s*([a-zA-Z0-9_]+(?:\.[a-zA-Z0-9_]+)+)(?::[a-zA-Z0-9_.-]+)?""")
        val byPkg = linkedMapOf<String, Long>()
        raw.lineSequence().forEach { line ->
            val match = lineRegex.find(line) ?: return@forEach
            val kb = match.groupValues[1].replace(",", "").toLongOrNull() ?: return@forEach
            val pkg = match.groupValues[2]
            if (kb > 0L) {
                byPkg[pkg] = (byPkg[pkg] ?: 0L) + kb
            }
        }
        byPkg.entries
            .map { (pkg, totalKb) -> RamConsumerEntry(packageName = pkg, pssMb = totalKb / 1024L) }
            .filter { it.pssMb > 0L }
            .sortedByDescending { it.pssMb }
    }

    suspend fun whitelistFromDoze(pkg: String): Boolean = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext false
        runCatching { svc.whitelistFromDoze(pkg) == 0 }.getOrDefault(false)
    }

    suspend fun applyKeepAliveForSelf(): Int = withContext(Dispatchers.IO) {
        if (serviceOrNull() == null) return@withContext 0
        var applied = 0
        listOf(context.packageName, "moe.shizuku.privileged.api").forEach { pkg ->
            if (whitelistFromDoze(pkg)) applied++
            if (setRunAnyInBackground(pkg, true)) applied++
            if (setStandbyBucket(pkg, "active")) applied++
        }
        applied
    }

    /**
     * Reads real compositor page flip counter from SurfaceFlinger (Binder tx 1013 or dumpsys fallback).
     */
    suspend fun readSurfaceFlingerFlipCount(): Long? = withContext(Dispatchers.IO) {
        val svc = serviceOrNull() ?: return@withContext null
        val raw = runCatching { svc.readSurfaceFlingerFlipCount().orEmpty() }.getOrDefault("")
        if (raw.isBlank()) return@withContext null
        if (raw.startsWith("BINDER:")) {
            // Formats:
            // - Result: Parcel(0001a2b3    '....')
            // - Result: Parcel(00000000 0001a2b3   '........')
            val parcelBody = Regex("Parcel\\(([^')]+)").find(raw)?.groupValues?.getOrNull(1) ?: return@withContext null
            val words = Regex("[0-9a-fA-F]{8}").findAll(parcelBody).map { it.value }.toList()
            if (words.isEmpty()) return@withContext null
            val targetHex = if (words.size >= 2 && words[0] == "00000000") words[1] else words[0]
            return@withContext targetHex.toLongOrNull(16)?.takeIf { it > 0L }
        }
        val decMatch = Regex("(?:flips|numFlips|totalFrames|page flips)\\s*[:=]?\\s*([0-9]+)", RegexOption.IGNORE_CASE)
            .find(raw) ?: return@withContext null
        decMatch.groupValues[1].toLongOrNull()?.takeIf { it > 0L }
    }
}
