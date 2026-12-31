package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val preset: String = "BALANCED", // ECO | BALANCED | COMPETITIVE | EXTREME
    val targetRefreshHz: Int = 90,
    val autoBoost: Boolean = true,
    val autoPurgeOnLaunch: Boolean = true,
    val autoDimOnAfk: Boolean = false,
    val animationScaleOverride: Float = 0.5f,
    val downscaleFactor: Float = 1.0f, // 0.65f..1.0f via cmd game set --downscale
    val gameModeOverride: String = "PERFORMANCE", // NONE | STANDARD | PERFORMANCE | BATTERY
    val lockMinRefreshRate: Boolean = true,
    val lastCompiledAt: Long = 0L,
    val customNotes: String = "",
    val lastPlayedAt: Long = 0L
)

@Entity(tableName = "protected_apps")
data class ProtectedAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val reason: String,
    val isSystemLocked: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "frozen_apps")
data class FrozenAppEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val frozenAt: Long = System.currentTimeMillis(),
    val originalEnabledState: Boolean = true,
    val note: String = ""
)

@Entity(tableName = "gaming_sessions")
data class GamingSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val packageName: String,
    val gameLabel: String,
    val startedAt: Long,
    val endedAt: Long,
    val avgFps: Float? = null,
    val onePercentLowFps: Float? = null,
    val avgFrameTimeMs: Float? = null,
    val jankPercent: Float? = null,
    val startTempC: Float? = null,
    val peakTempC: Float? = null,
    val startRamPercent: Int = 0,
    val minRamPercent: Int = 0,
    val purgedCount: Int = 0,
    val telemetrySource: String = "N/A",
    val fpsDeltaFromPrev: Float? = null,
    val presetUsed: String = "BALANCED"
)

@Entity(tableName = "restore_snapshots")
data class RestoreSnapshotEntity(
    @PrimaryKey val snapshotKey: String,
    val category: String, // DISPLAY | SYSTEM | GLOBAL | SECURE | ANIMATION | APP_STATE
    val label: String,
    val originalValue: String,
    val appliedValue: String,
    val sessionId: Long? = null,
    val savedAt: Long = System.currentTimeMillis(),
    val isRestored: Boolean = false
)

@Entity(tableName = "tweak_states")
data class TweakStateEntity(
    @PrimaryKey val tweakKey: String,
    val title: String,
    val subtitle: String,
    val category: String, // PERFORMANCE | DISPLAY | SYSTEM | NETWORK
    val isEnabled: Boolean = false,
    val requiresShizuku: Boolean = true,
    val currentValue: String = "DEFAULT",
    val targetValue: String = "",
    val lastUpdatedAt: Long = System.currentTimeMillis()
)
