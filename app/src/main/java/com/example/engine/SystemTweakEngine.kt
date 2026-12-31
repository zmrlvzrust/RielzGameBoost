package com.example.engine

import com.example.data.local.GameProfileEntity
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.local.TweakStateEntity
import com.example.data.repository.RielzRepository
import com.example.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Applies reversible system & heavy-game performance tweaks backed by restore_snapshots in Room.
 * Original values are ALWAYS captured before applying a change.
 */
class SystemTweakEngine(
    private val shizukuBridge: ShizukuBridge,
    private val repository: RielzRepository
) {

    private data class SettingSpec(val namespace: String, val key: String, val category: String)

    private val tweakMap = mapOf(
        "anim_window_scale" to SettingSpec("global", "window_animation_scale", "ANIMATION"),
        "anim_transition_scale" to SettingSpec("global", "transition_animation_scale", "ANIMATION"),
        "anim_animator_duration" to SettingSpec("global", "animator_duration_scale", "ANIMATION"),
        "peak_refresh_rate" to SettingSpec("system", "peak_refresh_rate", "DISPLAY"),
        "min_refresh_rate_lock" to SettingSpec("system", "min_refresh_rate", "DISPLAY"),
        "wifi_scan_throttle_off" to SettingSpec("global", "wifi_scan_throttle_enabled", "GLOBAL"),
        "game_driver_pref" to SettingSpec("global", "updatable_driver_all_apps", "GLOBAL"),
        "stay_on_while_plugged" to SettingSpec("global", "stay_on_while_plugged_in", "SYSTEM"),
        "low_power_sticky_off" to SettingSpec("global", "low_power_sticky", "GLOBAL"),
        "adaptive_brightness_lock" to SettingSpec("system", "screen_brightness_mode", "DISPLAY")
    )

    suspend fun toggleTweak(tweak: TweakStateEntity, enable: Boolean): Result<String> =
        withContext(Dispatchers.IO) {
            if (!tweak.requiresShizuku) {
                repository.updateTweak(
                    tweak.copy(
                        isEnabled = enable,
                        currentValue = if (enable) "ACTIVE" else "OFF",
                        lastUpdatedAt = System.currentTimeMillis()
                    )
                )
                return@withContext Result.success("${tweak.title} ${if (enable) "diaktifkan" else "dimatikan"}")
            }

            if (shizukuBridge.serviceOrNull() == null) {
                return@withContext Result.failure(
                    IllegalStateException("NO_SHIZUKU: Hubungkan Shizuku terlebih dahulu untuk mengubah pengaturan sistem.")
                )
            }

            // Special real power API: cmd power set-fixed-performance-mode-enabled
            if (tweak.tweakKey == "fixed_perf_mode") {
                if (enable) {
                    repository.saveSnapshot(
                        RestoreSnapshotEntity(
                            snapshotKey = "fixed_perf_mode",
                            category = "POWER_MODE",
                            label = tweak.title,
                            originalValue = "false",
                            appliedValue = "true",
                            isRestored = false
                        )
                    )
                    val res = shizukuBridge.setFixedPerformanceMode(true)
                    if (res.isFailure) return@withContext res
                    repository.updateTweak(
                        tweak.copy(isEnabled = true, currentValue = "ON", lastUpdatedAt = System.currentTimeMillis())
                    )
                    return@withContext Result.success("Fixed Performance Mode aktif (reversibel)")
                } else {
                    return@withContext restoreSnapshotByKey("fixed_perf_mode")
                }
            }

            val spec = tweakMap[tweak.tweakKey]
                ?: return@withContext Result.failure(IllegalArgumentException("Tweak tidak dikenal"))

            if (enable) {
                val original = shizukuBridge.getSetting(spec.namespace, spec.key) ?: "DEFAULT"
                repository.saveSnapshot(
                    RestoreSnapshotEntity(
                        snapshotKey = tweak.tweakKey,
                        category = spec.category,
                        label = tweak.title,
                        originalValue = "${spec.namespace}:${spec.key}=$original",
                        appliedValue = tweak.targetValue,
                        isRestored = false
                    )
                )
                val ok = shizukuBridge.putSetting(spec.namespace, spec.key, tweak.targetValue)
                if (!ok) {
                    return@withContext Result.failure(
                        IllegalStateException("Sistem menolak perubahan ${spec.key}")
                    )
                }
                repository.updateTweak(
                    tweak.copy(
                        isEnabled = true,
                        currentValue = tweak.targetValue,
                        lastUpdatedAt = System.currentTimeMillis()
                    )
                )
                Result.success("${tweak.title} aktif (snapshot disimpan)")
            } else {
                restoreSnapshotByKey(tweak.tweakKey)
            }
        }

    suspend fun applyGameProfile(profile: GameProfileEntity, sessionId: Long?): Result<Int> =
        withContext(Dispatchers.IO) {
            if (shizukuBridge.serviceOrNull() == null) {
                return@withContext Result.failure(IllegalStateException("NO_SHIZUKU"))
            }
            var applied = 0
            val animTarget = profile.animationScaleOverride.toString()
            val settingPairs = mutableListOf(
                "anim_window_scale" to animTarget,
                "anim_transition_scale" to animTarget,
                "anim_animator_duration" to animTarget,
                "peak_refresh_rate" to profile.targetRefreshHz.toFloat().toString()
            )
            if (profile.lockMinRefreshRate) {
                settingPairs.add("min_refresh_rate_lock" to profile.targetRefreshHz.toFloat().toString())
            }

            settingPairs.forEach { (key, value) ->
                val spec = tweakMap[key] ?: return@forEach
                val original = shizukuBridge.getSetting(spec.namespace, spec.key) ?: "DEFAULT"
                repository.saveSnapshot(
                    RestoreSnapshotEntity(
                        snapshotKey = "profile_${key}",
                        category = spec.category,
                        label = "${profile.label} • $key",
                        originalValue = "${spec.namespace}:${spec.key}=$original",
                        appliedValue = value,
                        sessionId = sessionId,
                        isRestored = false
                    )
                )
                if (shizukuBridge.putSetting(spec.namespace, spec.key, value)) {
                    applied++
                }
            }

            // Real Heavy-Game Boost: Android Game Mode Override (Android 12+)
            if (profile.gameModeOverride != "NONE") {
                repository.saveSnapshot(
                    RestoreSnapshotEntity(
                        snapshotKey = "game_mode_${profile.packageName}",
                        category = "GAME_MODE",
                        label = "${profile.label} • Game Mode",
                        originalValue = profile.packageName,
                        appliedValue = profile.gameModeOverride,
                        sessionId = sessionId,
                        isRestored = false
                    )
                )
                if (shizukuBridge.setGameMode(profile.packageName, profile.gameModeOverride).isSuccess) {
                    applied++
                }
            }

            // Real Heavy-Game Boost: Per-Game GPU Resolution Downscale
            if (profile.downscaleFactor < 0.99f) {
                repository.saveSnapshot(
                    RestoreSnapshotEntity(
                        snapshotKey = "game_downscale_${profile.packageName}",
                        category = "GAME_MODE",
                        label = "${profile.label} • Downscale ${String.format("%.2fx", profile.downscaleFactor)}",
                        originalValue = profile.packageName,
                        appliedValue = String.format("%.2f", profile.downscaleFactor),
                        sessionId = sessionId,
                        isRestored = false
                    )
                )
                if (shizukuBridge.setGameDownscale(profile.packageName, profile.downscaleFactor).isSuccess) {
                    applied++
                }
            }

            Result.success(applied)
        }

    suspend fun compileGameArt(pkg: String, mode: String): Result<String> =
        shizukuBridge.compilePackage(pkg, mode)

    suspend fun restoreSnapshotByKey(key: String): Result<String> = withContext(Dispatchers.IO) {
        val active = repository.getActiveSnapshots().firstOrNull { it.snapshotKey == key }
            ?: return@withContext Result.failure(IllegalStateException("Snapshot aktif tidak ditemukan"))

        if (shizukuBridge.serviceOrNull() == null) {
            return@withContext Result.failure(IllegalStateException("NO_SHIZUKU: Sambungkan Shizuku untuk restore"))
        }

        when (active.category) {
            "APP_STATE" -> {
                val ok = shizukuBridge.setPackageEnabled(active.originalValue, true)
                if (!ok) return@withContext Result.failure(IllegalStateException("Gagal mengaktifkan ${active.originalValue}"))
                repository.markSnapshotRestored(active.snapshotKey)
                repository.removeFrozenApp(active.originalValue)
                return@withContext Result.success("Dipulihkan: ${active.label}")
            }
            "GAME_MODE" -> {
                val res = shizukuBridge.resetGameIntervention(active.originalValue)
                if (res.isFailure) return@withContext res
                repository.markSnapshotRestored(active.snapshotKey)
                return@withContext Result.success("Reset Game Mode & Downscale: ${active.originalValue}")
            }
            "POWER_MODE" -> {
                val res = shizukuBridge.setFixedPerformanceMode(false)
                if (res.isFailure) return@withContext res
                repository.markSnapshotRestored(active.snapshotKey)
                repository.getTweak("fixed_perf_mode")?.let { t ->
                    repository.updateTweak(t.copy(isEnabled = false, currentValue = "OFF", lastUpdatedAt = System.currentTimeMillis()))
                }
                return@withContext Result.success("Dipulihkan: Fixed Performance Mode OFF")
            }
            "BG_RESTRICT" -> {
                val pkg = active.originalValue
                val allowOk = shizukuBridge.setRunAnyInBackground(pkg, true)
                val bucketOk = shizukuBridge.setStandbyBucket(pkg, "working_set")
                if (!allowOk && !bucketOk) {
                    return@withContext Result.failure(IllegalStateException("Gagal memulihkan batas background $pkg"))
                }
                repository.markSnapshotRestored(active.snapshotKey)
                return@withContext Result.success("Izin background dipulihkan: $pkg")
            }
        }

        val parsed = parseEncodedSetting(active.originalValue)
            ?: return@withContext Result.failure(IllegalStateException("Format snapshot tidak valid"))

        val (ns, settingKey, origVal) = parsed
        val restoreVal = if (origVal == "DEFAULT") {
            when (settingKey) {
                "window_animation_scale", "transition_animation_scale", "animator_duration_scale" -> "1.0"
                "screen_brightness_mode" -> "1"
                "wifi_scan_throttle_enabled" -> "1"
                else -> "0"
            }
        } else origVal

        val ok = shizukuBridge.putSetting(ns, settingKey, restoreVal)
        if (!ok) {
            return@withContext Result.failure(IllegalStateException("Gagal memulihkan $settingKey"))
        }

        repository.markSnapshotRestored(active.snapshotKey)
        repository.getTweak(key)?.let { t ->
            repository.updateTweak(
                t.copy(
                    isEnabled = false,
                    currentValue = restoreVal,
                    lastUpdatedAt = System.currentTimeMillis()
                )
            )
        }
        Result.success("Dipulihkan: ${active.label} → $restoreVal")
    }

    suspend fun restoreAllSnapshots(): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val snapshots = repository.getActiveSnapshots()
        var restoredCount = 0
        var failedCount = 0
        for (snap in snapshots) {
            val result = restoreSnapshotByKey(snap.snapshotKey)
            if (result.isSuccess) restoredCount++ else failedCount++
        }
        restoredCount to failedCount
    }

    private fun parseEncodedSetting(raw: String): Triple<String, String, String>? {
        val colonIdx = raw.indexOf(':')
        val eqIdx = raw.indexOf('=')
        if (colonIdx <= 0 || eqIdx <= colonIdx) return null
        val ns = raw.substring(0, colonIdx)
        val key = raw.substring(colonIdx + 1, eqIdx)
        val value = raw.substring(eqIdx + 1)
        return Triple(ns, key, value)
    }
}
