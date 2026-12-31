package com.example.data.repository

import com.example.data.local.FrozenAppEntity
import com.example.data.local.GameProfileEntity
import com.example.data.local.GamingSessionEntity
import com.example.data.local.ProtectedAppEntity
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.local.RielzDao
import com.example.data.local.TweakStateEntity
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class RielzRepository(private val dao: RielzDao) {

    val gameProfiles: Flow<List<GameProfileEntity>> = dao.observeGameProfiles()
    val protectedApps: Flow<List<ProtectedAppEntity>> = dao.observeProtectedApps()
    val frozenApps: Flow<List<FrozenAppEntity>> = dao.observeFrozenApps()
    val gamingSessions: Flow<List<GamingSessionEntity>> = dao.observeGamingSessions()
    val restoreSnapshots: Flow<List<RestoreSnapshotEntity>> = dao.observeRestoreSnapshots()
    val tweakStates: Flow<List<TweakStateEntity>> = dao.observeTweakStates()

    suspend fun seedInitialData() {
        val systemProtected = listOf(
            ProtectedAppEntity("com.android.systemui", "System UI", "Antarmuka Sistem Inti", true),
            ProtectedAppEntity("com.android.settings", "Pengaturan", "Pengaturan Perangkat", true),
            ProtectedAppEntity("com.android.phone", "Telepon / Telephony", "Koneksi Jaringan & Panggilan", true),
            ProtectedAppEntity("com.android.server.telecom", "Telecom Service", "Layanan Panggilan", true),
            ProtectedAppEntity("com.google.android.dialer", "Telepon Google", "Panggilan & Darurat", true),
            ProtectedAppEntity("com.android.dialer", "Telepon Sistem", "Panggilan & Darurat", true),
            ProtectedAppEntity("com.google.android.inputmethod.latin", "Gboard / Keyboard", "Keyboard Sistem", true),
            ProtectedAppEntity("com.google.android.gms", "Google Play Services", "Layanan Inti GMS", true),
            ProtectedAppEntity("com.google.android.gsf", "Google Services Framework", "Framework Sistem", true),
            ProtectedAppEntity("com.google.android.webview", "Android WebView", "Engine Web Aplikasi", true),
            ProtectedAppEntity("com.google.android.trichromelibrary", "Trichrome Library", "WebView Runtime", true),
            ProtectedAppEntity("com.android.bluetooth", "Bluetooth Sistem", "Koneksi Audio & Kontroler", true),
            ProtectedAppEntity("com.android.networkstack", "Network Stack", "Koneksi Internet & Wi-Fi", true),
            ProtectedAppEntity("moe.shizuku.privileged.api", "Shizuku", "Jembatan Sistem Non-Root", true),
            ProtectedAppEntity("com.transsion.gamespace.app", "XArena / GameSpace", "Daemon Game OEM", true),
            ProtectedAppEntity("com.aistudio.rielzgameboost.zmrqtv", "RielzGameBoost", "Aplikasi Utama", true)
        )
        dao.insertProtectedAppsIgnore(systemProtected)

        val defaultTweaks = listOf(
            TweakStateEntity(
                tweakKey = "anim_window_scale",
                title = "Window Animation 0.5x",
                subtitle = "Percepat transisi jendela sistem (reversibel)",
                category = "DISPLAY",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "0.5"
            ),
            TweakStateEntity(
                tweakKey = "anim_transition_scale",
                title = "Transition Animation 0.5x",
                subtitle = "Pangkas jeda animasi saat pindah aplikasi",
                category = "DISPLAY",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "0.5"
            ),
            TweakStateEntity(
                tweakKey = "anim_animator_duration",
                title = "Animator Duration 0.5x",
                subtitle = "Responsivitas sentuh & UI lebih gesit",
                category = "DISPLAY",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "0.5"
            ),
            TweakStateEntity(
                tweakKey = "peak_refresh_rate",
                title = "Kunci Refresh Rate Tinggi",
                subtitle = "Setel peak_refresh_rate ke 120Hz bila panel mendukung",
                category = "DISPLAY",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "120.0"
            ),
            TweakStateEntity(
                tweakKey = "wifi_scan_throttle_off",
                title = "Matikan Wi-Fi Scan Throttle",
                subtitle = "Stabilkan latensi lokal selama sesi game",
                category = "NETWORK",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "0"
            ),
            TweakStateEntity(
                tweakKey = "game_driver_pref",
                title = "Prioritas Game Driver",
                subtitle = "Izinkan profil driver grafis diperbarui otomatis",
                category = "PERFORMANCE",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "1"
            ),
            TweakStateEntity(
                tweakKey = "stay_on_while_plugged",
                title = "Layar Tetap Menyala Saat Cas",
                subtitle = "Mencegah layar padam saat grinding AFK",
                category = "SYSTEM",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "3"
            ),
            TweakStateEntity(
                tweakKey = "low_power_sticky_off",
                title = "Nonaktifkan Sticky Saver",
                subtitle = "Mencegah pembatasan performa agresif saat main",
                category = "PERFORMANCE",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "0"
            ),
            TweakStateEntity(
                tweakKey = "adaptive_brightness_lock",
                title = "Kunci Kecerahan Manual",
                subtitle = "Cegah layar meredup mendadak akibat sensor tertutup jari",
                category = "DISPLAY",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "0"
            ),
            TweakStateEntity(
                tweakKey = "fixed_perf_mode",
                title = "Fixed Performance Mode",
                subtitle = "cmd power set-fixed-performance-mode (Android 11+, kurangi clock dip)",
                category = "PERFORMANCE",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "true"
            ),
            TweakStateEntity(
                tweakKey = "min_refresh_rate_lock",
                title = "Kunci Min Refresh Rate 60Hz",
                subtitle = "Stabilkan pacing frame dengan mengunci min_refresh_rate (anti naik-turun)",
                category = "DISPLAY",
                isEnabled = false,
                requiresShizuku = true,
                currentValue = "DEFAULT",
                targetValue = "60.0"
            ),
            TweakStateEntity(
                tweakKey = "media_volume_boost_guard",
                title = "Proteksi Audio Media",
                subtitle = "Bekerja tanpa Shizuku — kontrol cepat dari Edge Cockpit",
                category = "SYSTEM",
                isEnabled = true,
                requiresShizuku = false,
                currentValue = "ACTIVE",
                targetValue = "1"
            )
        )
        dao.insertDefaultTweaksIgnore(defaultTweaks)
    }

    suspend fun upsertGameProfile(profile: GameProfileEntity) = dao.upsertGameProfile(profile)
    suspend fun getGameProfile(pkg: String): GameProfileEntity? = dao.getGameProfile(pkg)
    suspend fun getRegisteredGamePackages(): Set<String> = dao.getAllGameProfilesOnce().map { it.packageName }.toSet()
    suspend fun deleteGameProfile(pkg: String) = dao.deleteGameProfile(pkg)

    suspend fun addProtectedApp(app: ProtectedAppEntity) = dao.upsertProtectedApp(app)
    suspend fun removeUserProtectedApp(pkg: String) = dao.deleteUserProtectedApp(pkg)
    suspend fun getProtectedPackageNames(): Set<String> = dao.getProtectedPackageNamesOnce().toSet()

    suspend fun markAppFrozen(app: FrozenAppEntity) = dao.upsertFrozenApp(app)
    suspend fun removeFrozenApp(pkg: String) = dao.deleteFrozenApp(pkg)

    suspend fun recordSession(session: GamingSessionEntity): Long = dao.insertGamingSession(session)
    suspend fun getLastSessionWithFps(pkg: String): GamingSessionEntity? = dao.getLastSessionWithFps(pkg)
    suspend fun getSessionById(id: Long): GamingSessionEntity? = dao.getSessionById(id)
    suspend fun deleteSession(id: Long) = dao.deleteGamingSession(id)

    suspend fun saveSnapshot(snapshot: RestoreSnapshotEntity) = dao.upsertRestoreSnapshot(snapshot)
    suspend fun getActiveSnapshots(): List<RestoreSnapshotEntity> = dao.getActiveSnapshotsOnce()
    suspend fun markSnapshotRestored(key: String) = dao.markSnapshotRestored(key)
    suspend fun clearRestoredSnapshots() = dao.clearRestoredSnapshots()

    suspend fun updateTweak(tweak: TweakStateEntity) = dao.updateTweakState(tweak)
    suspend fun getTweak(key: String): TweakStateEntity? = dao.getTweakState(key)

    suspend fun exportProfilesToJson(): String {
        val profiles = dao.getAllGameProfilesOnce()
        val array = JSONArray()
        profiles.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("packageName", p.packageName)
                    put("label", p.label)
                    put("preset", p.preset)
                    put("targetRefreshHz", p.targetRefreshHz)
                    put("autoBoost", p.autoBoost)
                    put("autoPurgeOnLaunch", p.autoPurgeOnLaunch)
                    put("autoDimOnAfk", p.autoDimOnAfk)
                    put("animationScaleOverride", p.animationScaleOverride.toDouble())
                    put("downscaleFactor", p.downscaleFactor.toDouble())
                    put("gameModeOverride", p.gameModeOverride)
                    put("lockMinRefreshRate", p.lockMinRefreshRate)
                    put("customNotes", p.customNotes)
                }
            )
        }
        return JSONObject().apply {
            put("app", "RielzGameBoost")
            put("version", "2.0")
            put("exportedAt", System.currentTimeMillis())
            put("profiles", array)
        }.toString(2)
    }

    suspend fun importProfilesFromJson(jsonText: String): Result<Int> = runCatching {
        val root = JSONObject(jsonText)
        val array = root.getJSONArray("profiles")
        val list = mutableListOf<GameProfileEntity>()
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val pkg = o.getString("packageName").trim()
            if (!Regex("^[a-zA-Z0-9._]+$").matches(pkg)) continue
            list.add(
                GameProfileEntity(
                    packageName = pkg,
                    label = o.optString("label", pkg),
                    preset = o.optString("preset", "BALANCED"),
                    targetRefreshHz = o.optInt("targetRefreshHz", 90).coerceIn(60, 165),
                    autoBoost = o.optBoolean("autoBoost", true),
                    autoPurgeOnLaunch = o.optBoolean("autoPurgeOnLaunch", true),
                    autoDimOnAfk = o.optBoolean("autoDimOnAfk", false),
                    animationScaleOverride = o.optDouble("animationScaleOverride", 0.5).toFloat().coerceIn(0f, 1f),
                    downscaleFactor = o.optDouble("downscaleFactor", 1.0).toFloat().coerceIn(0.6f, 1.0f),
                    gameModeOverride = o.optString("gameModeOverride", "PERFORMANCE"),
                    lockMinRefreshRate = o.optBoolean("lockMinRefreshRate", true),
                    customNotes = o.optString("customNotes", "")
                )
            )
        }
        dao.upsertGameProfiles(list)
        list.size
    }

    fun buildSessionCsv(session: GamingSessionEntity): String {
        val header = "session_id,package,game_label,started_at,ended_at,avg_fps,one_percent_low,avg_frame_time_ms,jank_pct,start_temp_c,peak_temp_c,start_ram_pct,min_ram_pct,purged_count,source,fps_delta,preset"
        val row = listOf(
            session.id,
            session.packageName,
            "\"${session.gameLabel.replace("\"", "'")}\"",
            session.startedAt,
            session.endedAt,
            session.avgFps ?: "N/A",
            session.onePercentLowFps ?: "N/A",
            session.avgFrameTimeMs ?: "N/A",
            session.jankPercent ?: "N/A",
            session.startTempC ?: "N/A",
            session.peakTempC ?: "N/A",
            session.startRamPercent,
            session.minRamPercent,
            session.purgedCount,
            session.telemetrySource,
            session.fpsDeltaFromPrev ?: "N/A",
            session.presetUsed
        ).joinToString(",")
        return "$header\n$row"
    }
}
