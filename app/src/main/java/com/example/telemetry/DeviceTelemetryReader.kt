package com.example.telemetry

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import com.example.data.model.BatteryTelemetry
import com.example.data.model.RamTelemetry
import com.example.data.model.ThermalZoneReading
import com.example.shizuku.ShizukuBridge

class DeviceTelemetryReader(
    private val context: Context,
    private val shizukuBridge: ShizukuBridge
) {

    fun readRam(): RamTelemetry {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return RamTelemetry()
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val totalMb = info.totalMem / (1024L * 1024L)
        val availMb = info.availMem / (1024L * 1024L)
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        val pct = if (totalMb > 0L) ((usedMb * 100L) / totalMb).toInt().coerceIn(0, 100) else 0
        return RamTelemetry(
            usedMb = usedMb,
            totalMb = totalMb,
            availableMb = availMb,
            usedPercent = pct,
            isLowMemorySystemFlag = info.lowMemory
        )
    }

    fun readBattery(): BatteryTelemetry {
        val intent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull() ?: return BatteryTelemetry()

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else null

        val tempDeci = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = if (tempDeci != Int.MIN_VALUE) tempDeci / 10f else null

        val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1).takeIf { it > 0 }
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Mengisi"
            BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Pakai Baterai"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Tidak Mengisi"
            else -> "N/A"
        }

        return BatteryTelemetry(
            levelPercent = pct,
            tempCelsius = tempC,
            voltageMv = voltage,
            isCharging = isCharging,
            statusLabel = statusLabel
        )
    }

    suspend fun readThermalZones(): List<ThermalZoneReading> {
        val raw = shizukuBridge.readThermalZonesRaw()
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence().mapNotNull { line ->
            val parts = line.split("=", limit = 2)
            if (parts.size != 2) return@mapNotNull null
            val name = parts[0].trim()
            val rawNum = parts[1].trim().toFloatOrNull() ?: return@mapNotNull null
            val celsius = if (rawNum > 1000f) rawNum / 1000f else if (rawNum > 150f) rawNum / 10f else rawNum
            if (celsius in 10f..120f) ThermalZoneReading(name, celsius) else null
        }.toList()
    }

    fun hasUsageStatsPermission(): Boolean {
        return runCatching {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        }.getOrDefault(false)
    }

    /**
     * Multi-layer foreground detection:
     * 1. Shizuku dumpsys activity activities
     * 2. UsageEvents 2 hours window
     * 3. UsageEvents 24 hours fallback window
     * Returns pair(packageName, source) or (null, "UNVERIFIED").
     */
    suspend fun detectForegroundPackage(): Pair<String?, String> {
        // Layer 1: Shizuku dumpsys
        val shizukuPkg = shizukuBridge.getTopPackage()
        if (!shizukuPkg.isNullOrBlank()) {
            return shizukuPkg to "SHIZUKU_DUMPSYS"
        }

        // Layer 2 & 3: UsageEvents
        if (hasUsageStatsPermission()) {
            val now = System.currentTimeMillis()
            queryUsageEventsForeground(now - 2L * 3600_000L, now)?.let {
                return it to "USAGE_EVENTS_2H"
            }
            queryUsageEventsForeground(now - 24L * 3600_000L, now)?.let {
                return it to "USAGE_EVENTS_24H"
            }
        }

        return null to "UNVERIFIED"
    }

    private fun queryUsageEventsForeground(startMs: Long, endMs: Long): String? {
        return runCatching {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return null
            val events = usm.queryEvents(startMs, endMs) ?: return null
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            var lastTime = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForeground && event.timeStamp >= lastTime && !event.packageName.isNullOrBlank()) {
                    lastTime = event.timeStamp
                    lastPkg = event.packageName
                }
            }
            lastPkg
        }.getOrNull()
    }
}
