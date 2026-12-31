package com.example.shizuku

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

class ArielUserService : IArielUserService.Stub() {

    private val safePkgRegex = Regex("^[a-zA-Z0-9._]+$")
    private val safeNamespaceRegex = Regex("^(system|global|secure)$")
    private val safeKeyRegex = Regex("^[a-zA-Z0-9._]+$")
    private val safeValueRegex = Regex("^[a-zA-Z0-9._-]+$")

    override fun destroy() {
        exitProcess(0)
    }

    override fun execCommand(command: String?): String {
        if (command.isNullOrBlank()) return "ERROR: empty command"
        return runShell(arrayOf("sh", "-c", command), timeoutSec = 8L)
    }

    override fun getTopPackage(): String {
        val output = runShell(arrayOf("sh", "-c", "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity' | head -n 6"), 5L)
        val regex = Regex("([a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)+)/")
        val match = regex.find(output)
        return match?.groupValues?.getOrNull(1) ?: ""
    }

    override fun getProtectedActivePackages(): String {
        val output = runShell(
            arrayOf("sh", "-c", "dumpsys activity processes | grep -E 'Proc #|state=' | head -n 220"),
            6L
        )
        val protectedStates = setOf("TOP", "PER", "PERU", "FGS", "BTOP", "BFGS", "IMPF")
        val pkgs = linkedSetOf<String>()
        var lastLine = ""
        val pkgRegex = Regex("([a-zA-Z0-9_]+(?:\\.[a-zA-Z0-9_]+)+)")
        output.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.contains("Proc #")) {
                lastLine = trimmed
            }
            if (trimmed.contains("state=")) {
                val stateMatch = Regex("state=([A-Z]+)").find(trimmed)
                val state = stateMatch?.groupValues?.getOrNull(1) ?: ""
                if (state in protectedStates) {
                    val combined = "$lastLine $trimmed"
                    pkgRegex.findAll(combined).forEach { m ->
                        val p = m.groupValues[1]
                        if (!p.startsWith("android.") && p.contains(".")) {
                            pkgs.add(p)
                        }
                    }
                }
            }
        }
        return pkgs.joinToString("\n")
    }

    override fun forceStopPackage(packageName: String?): Int {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) return -1
        return runExitCode(arrayOf("am", "force-stop", packageName), 5L)
    }

    override fun setPackageEnabled(packageName: String?, enabled: Boolean): Int {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) return -1
        val cmd = if (enabled) {
            arrayOf("pm", "enable", packageName)
        } else {
            arrayOf("pm", "disable-user", "--user", "0", packageName)
        }
        return runExitCode(cmd, 6L)
    }

    override fun setScreenBrightness(value0to255: Int): Int {
        val v = value0to255.coerceIn(1, 255)
        runExitCode(arrayOf("settings", "put", "system", "screen_brightness_mode", "0"), 3L)
        return runExitCode(arrayOf("settings", "put", "system", "screen_brightness", v.toString()), 3L)
    }

    override fun getScreenBrightness(): Int {
        val out = runShell(arrayOf("settings", "get", "system", "screen_brightness"), 3L).trim()
        return out.toIntOrNull() ?: -1
    }

    override fun putSetting(namespace: String?, key: String?, value: String?): Int {
        if (namespace == null || key == null || value == null) return -1
        if (!safeNamespaceRegex.matches(namespace) || !safeKeyRegex.matches(key) || !safeValueRegex.matches(value)) {
            return -2
        }
        return runExitCode(arrayOf("settings", "put", namespace, key, value), 4L)
    }

    override fun getSetting(namespace: String?, key: String?): String {
        if (namespace == null || key == null) return ""
        if (!safeNamespaceRegex.matches(namespace) || !safeKeyRegex.matches(key)) return ""
        return runShell(arrayOf("settings", "get", namespace, key), 4L).trim()
    }

    override fun readSurfaceFlingerTimestats(): String {
        return runShell(arrayOf("dumpsys", "SurfaceFlinger", "--timestats", "-dump"), 5L)
    }

    override fun resetSurfaceFlingerTimestats(): String {
        return runShell(arrayOf("dumpsys", "SurfaceFlinger", "--timestats", "-enable", "-clear"), 4L)
    }

    override fun listSurfaceFlingerLayers(): String {
        return runShell(arrayOf("dumpsys", "SurfaceFlinger", "--list"), 4L)
    }

    override fun readSurfaceFlingerLatency(layer: String?): String {
        if (layer.isNullOrBlank()) return ""
        return runShell(arrayOf("dumpsys", "SurfaceFlinger", "--latency", layer), 4L)
    }

    override fun readGfxInfoFramestats(packageName: String?): String {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) return ""
        return runShell(arrayOf("dumpsys", "gfxinfo", packageName, "framestats"), 5L)
    }

    override fun readThermalZones(): String {
        val sb = StringBuilder()
        val base = File("/sys/class/thermal")
        val zones = base.listFiles { f -> f.isDirectory && f.name.startsWith("thermal_zone") }
            ?.sortedBy { it.name }
            ?.take(16)
            .orEmpty()
        zones.forEach { zone ->
            val type = runCatching { File(zone, "type").readText().trim() }.getOrDefault("")
            val tempRaw = runCatching { File(zone, "temp").readText().trim() }.getOrDefault("")
            if (type.isNotEmpty() && tempRaw.isNotEmpty()) {
                sb.append(type).append("=").append(tempRaw).append("\n")
            }
        }
        return sb.toString()
    }

    override fun setGameMode(packageName: String?, mode: String?): String {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) {
            return "ERROR: invalid package"
        }
        val cleanMode = mode?.lowercase()?.trim() ?: "standard"
        if (cleanMode !in setOf("standard", "performance", "battery")) {
            return "ERROR: invalid game mode"
        }
        return runShell(arrayOf("cmd", "game", "mode", cleanMode, packageName), 6L)
    }

    override fun setGameDownscale(packageName: String?, scaleFactor: String?): String {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) {
            return "ERROR: invalid package"
        }
        val ratio = scaleFactor?.trim()?.toFloatOrNull() ?: return "ERROR: invalid scale"
        if (ratio !in 0.5f..1.0f) return "ERROR: scale out of range"
        val ratioStr = if (ratio >= 0.99f) "disable" else String.format(java.util.Locale.US, "%.2f", ratio)
        return runShell(arrayOf("cmd", "game", "set", "--downscale", ratioStr, packageName), 6L)
    }

    override fun resetGameIntervention(packageName: String?): String {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) {
            return "ERROR: invalid package"
        }
        return runShell(arrayOf("cmd", "game", "reset", packageName), 6L)
    }

    override fun compilePackage(packageName: String?, mode: String?): String {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) {
            return "ERROR: invalid package"
        }
        val cleanMode = mode?.lowercase()?.trim() ?: "speed-profile"
        if (cleanMode !in setOf("speed-profile", "speed", "everything", "verify")) {
            return "ERROR: invalid compile mode"
        }
        return runShell(arrayOf("cmd", "package", "compile", "-m", cleanMode, "-f", packageName), 90L)
    }

    override fun setFixedPerformanceMode(enabled: Boolean): String {
        return runShell(
            arrayOf("cmd", "power", "set-fixed-performance-mode-enabled", if (enabled) "true" else "false"),
            5L
        )
    }

    override fun setRunAnyInBackground(packageName: String?, allow: Boolean): Int {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) return -1
        val mode = if (allow) "allow" else "ignore"
        return runExitCode(arrayOf("cmd", "appops", "set", packageName, "RUN_ANY_IN_BACKGROUND", mode), 4L)
    }

    override fun setStandbyBucket(packageName: String?, bucket: String?): Int {
        if (packageName.isNullOrBlank() || !safePkgRegex.matches(packageName)) return -1
        val cleanBucket = bucket?.lowercase()?.trim() ?: return -1
        if (cleanBucket !in setOf("active", "working_set", "frequent", "rare", "restricted")) return -2
        return runExitCode(arrayOf("am", "set-standby-bucket", packageName, cleanBucket), 4L)
    }

    override fun killAllCachedProcesses(): Int {
        return runExitCode(arrayOf("am", "kill-all"), 6L)
    }

    override fun trimAppCaches(sizeLimit: String?): Int {
        val cleanLimit = sizeLimit?.trim()?.uppercase() ?: "512M"
        if (!Regex("^[0-9]{1,5}[KMG]$").matches(cleanLimit)) return -2
        return runExitCode(arrayOf("pm", "trim-caches", cleanLimit), 10L)
    }

    override fun readTopMemoryConsumers(): String {
        val raw = runShell(arrayOf("sh", "-c", "dumpsys meminfo | sed -n '/Total PSS by process:/,/Total PSS by OOM adjustment:/p' | head -n 45"), 8L)
        return if (raw.startsWith("ERROR:")) "" else raw
    }

    private fun runShell(cmd: Array<String>, timeoutSec: Long): String {
        return try {
            val process = ProcessBuilder(*cmd)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return "ERROR: timeout"
            }
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
        } catch (t: Throwable) {
            "ERROR: ${t.message ?: t.javaClass.simpleName}"
        }
    }

    private fun runExitCode(cmd: Array<String>, timeoutSec: Long): Int {
        return try {
            val process = ProcessBuilder(*cmd)
                .redirectErrorStream(true)
                .start()
            val finished = process.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return -1
            }
            process.exitValue()
        } catch (_: Throwable) {
            -1
        }
    }
}
