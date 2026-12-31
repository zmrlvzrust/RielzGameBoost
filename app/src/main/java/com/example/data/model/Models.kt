package com.example.data.model

import android.graphics.drawable.Drawable

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isGameCategory: Boolean,
    val isSystemApp: Boolean,
    val isEnabled: Boolean,
    val icon: Drawable? = null
)

enum class ShizukuConnectionState {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_DENIED,
    READY_BINDING,
    CONNECTED
}

data class ShizukuStatus(
    val state: ShizukuConnectionState = ShizukuConnectionState.NOT_RUNNING,
    val uid: Int? = null,
    val versionCode: Int? = null,
    val isUserServiceBound: Boolean = false,
    val detailMessage: String = "Memeriksa status Shizuku..."
) {
    val isOperational: Boolean
        get() = state == ShizukuConnectionState.CONNECTED && isUserServiceBound
}

data class FpsSample(
    val avgFps: Float? = null,
    val onePercentLowFps: Float? = null,
    val avgFrameTimeMs: Float? = null,
    val jankPercent: Float? = null,
    val source: String = "N/A", // TS | SF | SF* | GFX | NO_SHIZUKU | NO_GAME | N/A
    val targetLayerOrPackage: String? = null,
    val timestampMs: Long = System.currentTimeMillis(),
    val statusNote: String = ""
) {
    val hasRealData: Boolean get() = avgFps != null && source in setOf("TS", "SF", "SF*", "GFX")

    companion object {
        fun unavailable(reason: String, note: String = ""): FpsSample = FpsSample(
            source = reason,
            statusNote = note
        )
    }
}

data class RamTelemetry(
    val usedMb: Long = 0L,
    val totalMb: Long = 0L,
    val availableMb: Long = 0L,
    val usedPercent: Int = 0,
    val isLowMemorySystemFlag: Boolean = false
)

data class BatteryTelemetry(
    val levelPercent: Int? = null,
    val tempCelsius: Float? = null,
    val voltageMv: Int? = null,
    val isCharging: Boolean = false,
    val statusLabel: String = "N/A"
)

data class ThermalZoneReading(
    val name: String,
    val tempCelsius: Float
)

data class DeviceTelemetrySnapshot(
    val fps: FpsSample = FpsSample.unavailable("NO_SHIZUKU", "Shizuku belum terhubung"),
    val ram: RamTelemetry = RamTelemetry(),
    val battery: BatteryTelemetry = BatteryTelemetry(),
    val foregroundPackage: String? = null,
    val foregroundSource: String = "N/A",
    val activeGamePackage: String? = null,
    val isSuperLowRamActive: Boolean = false,
    val pollingIntervalMs: Long = 1200L,
    val watchdogIntervalMs: Long = 2500L,
    val thermalZones: List<ThermalZoneReading> = emptyList(),
    val isThermalWarning: Boolean = false,
    val isChargingHeatWarning: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class RamConsumerEntry(
    val packageName: String,
    val pssMb: Long
)

data class PurgeReport(
    val timestampMs: Long = System.currentTimeMillis(),
    val isAborted: Boolean = false,
    val abortReason: String? = null,
    val verifiedForegroundPkg: String? = null,
    val foregroundDetectionMethod: String = "N/A",
    val targetGamePkg: String? = null,
    val stoppedPackages: List<String> = emptyList(),
    val restrictedPackages: List<String> = emptyList(),
    val skippedWhitelisted: List<String> = emptyList(),
    val topMemoryConsumers: List<RamConsumerEntry> = emptyList(),
    val killedCachedProcesses: Boolean = false,
    val trimmedAppCaches: Boolean = false,
    val methodUsed: String = "N/A", // SHIZUKU_FORCE_STOP | FALLBACK_KILL_BG | ABORTED
    val ramBeforeMb: Long = 0L,
    val ramAfterMb: Long = 0L,
    val freedMb: Long = 0L
)

data class QuickShellEntry(
    val id: Long = System.nanoTime(),
    val command: String,
    val output: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val isError: Boolean = false
)

data class OverlayControlSnapshot(
    val fpsLabel: String = "N/A",
    val fpsSource: String = "NO_SHIZUKU",
    val ramPercent: Int = 0,
    val batteryTempC: Float? = null,
    val batteryPercent: Int? = null,
    val activeGameLabel: String? = null,
    val isShizukuConnected: Boolean = false,
    val isSuperLowRam: Boolean = false,
    val isThermalWarning: Boolean = false,
    val sessionStartedAtMs: Long? = null,
    val timestampMs: Long = System.currentTimeMillis()
)
