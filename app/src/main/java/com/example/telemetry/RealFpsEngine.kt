package com.example.telemetry

import com.example.data.model.FpsSample
import com.example.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque

/**
 * Real FPS Engine strictly obeying zero fake/gimmick data:
 * Priority:
 * 1. SurfaceFlinger --timestats (TS) — with histogram weighted FPS fallback
 * 2. SurfaceFlinger --list + --latency <layer> (SF / SF*) — tries up to 8 prioritized layers
 * 3. SurfaceFlinger hardware page-flip counter delta via Binder tx 1013 / dumpsys (SFΔ)
 * 4. dumpsys gfxinfo <pkg> framestats (GFX)
 *
 * ZERO fallback to RielzGameBoost's own FrameMetrics when monitoring external apps.
 */
class RealFpsEngine(private val shizukuBridge: ShizukuBridge) {

    private val fpsWindow = ArrayDeque<Float>(3)
    private val flipFpsHistory = ArrayDeque<Float>(16)
    private var timestatsInitializedForPkg: String? = null
    private var cachedLayer: String? = null
    private var lastLayerPackage: String? = null

    private var lastFlipCount: Long? = null
    private var lastFlipTimeMs: Long = 0L
    private var lastFlipPackage: String? = null

    fun resetSmoothing() {
        fpsWindow.clear()
        flipFpsHistory.clear()
        cachedLayer = null
        lastLayerPackage = null
        timestatsInitializedForPkg = null
        lastFlipCount = null
        lastFlipTimeMs = 0L
        lastFlipPackage = null
    }

    suspend fun sample(targetPackage: String?, selfPackage: String): FpsSample =
        withContext(Dispatchers.IO) {
            val svc = shizukuBridge.serviceOrNull()
                ?: return@withContext FpsSample.unavailable(
                    reason = "NO_SHIZUKU",
                    note = "Hubungkan Shizuku untuk telemetri FPS real"
                )

            if (targetPackage.isNullOrBlank() || targetPackage == selfPackage) {
                lastFlipCount = null
                lastFlipTimeMs = 0L
                lastFlipPackage = null
                return@withContext FpsSample.unavailable(
                    reason = "NO_GAME",
                    note = "Buka game di layar depan (FPS app sendiri tidak dihitung)"
                )
            }

            if (lastLayerPackage != targetPackage) {
                fpsWindow.clear()
                flipFpsHistory.clear()
                cachedLayer = null
                lastLayerPackage = targetPackage
                timestatsInitializedForPkg = null
                lastFlipCount = null
                lastFlipTimeMs = 0L
                lastFlipPackage = null
            }

            val diag = mutableListOf<String>()

            // 1. SurfaceFlinger --timestats (TS)
            if (timestatsInitializedForPkg != targetPackage) {
                val initOut = runCatching { svc.resetSurfaceFlingerTimestats().orEmpty().trim() }
                    .getOrElse { "ERROR: ${it.message ?: "err"}" }
                timestatsInitializedForPkg = targetPackage
                if (initOut.contains("Permission denied", ignoreCase = true) || initOut.startsWith("ERROR:")) {
                    diag.add("TS:${shortErr(initOut)}")
                } else {
                    diag.add("TS:init")
                }
            } else {
                val tsDump = runCatching { svc.readSurfaceFlingerTimestats().orEmpty() }
                    .getOrElse { "ERROR: ${it.message ?: "err"}" }
                if (tsDump.isBlank()) {
                    diag.add("TS:kosong")
                } else if (tsDump.contains("Permission denied", ignoreCase = true) || tsDump.startsWith("ERROR:")) {
                    diag.add("TS:${shortErr(tsDump)}")
                } else {
                    parseTimestats(tsDump, targetPackage)?.let { parsed ->
                        return@withContext applySmoothing(parsed)
                    }
                    diag.add("TS:layer tidak cocok")
                }
            }

            // 2. SurfaceFlinger --list + --latency (SF / SF*) — try up to 8 prioritized layers
            val layersRaw = runCatching { svc.listSurfaceFlingerLayers().orEmpty() }
                .getOrElse { "ERROR: ${it.message ?: "err"}" }
            if (layersRaw.isBlank()) {
                diag.add("SF:list kosong")
            } else if (layersRaw.contains("Permission denied", ignoreCase = true) || layersRaw.startsWith("ERROR:")) {
                diag.add("SF:${shortErr(layersRaw)}")
            } else {
                val candidates = findTargetLayers(layersRaw, targetPackage)
                if (candidates.isEmpty()) {
                    cachedLayer = null
                    diag.add("SF:0 layer")
                } else {
                    val ordered = buildList {
                        cachedLayer?.takeIf { it in candidates }?.let { add(it) }
                        candidates.forEach { if (it != cachedLayer && size < 8) add(it) }
                    }
                    var sfErrNote: String? = null
                    for (layer in ordered) {
                        val latencyRaw = runCatching { svc.readSurfaceFlingerLatency(layer).orEmpty() }
                            .getOrElse { "ERROR: ${it.message ?: "err"}" }
                        if (latencyRaw.contains("Permission denied", ignoreCase = true) || latencyRaw.startsWith("ERROR:")) {
                            sfErrNote = shortErr(latencyRaw)
                            continue
                        }
                        val isSurfaceView = layer.contains("SurfaceView", ignoreCase = true)
                        val parsed = parseSurfaceFlingerLatency(
                            raw = latencyRaw,
                            layer = layer,
                            sourceTag = if (isSurfaceView) "SF" else "SF*"
                        )
                        if (parsed != null) {
                            cachedLayer = layer
                            return@withContext applySmoothing(parsed)
                        }
                    }
                    cachedLayer = null
                    diag.add(sfErrNote?.let { "SF:$it" } ?: "SF:${ordered.size} layer, 0 frame")
                }
            }

            // 3. Real SurfaceFlinger Hardware Page-Flip Counter Delta (SFΔ) — works on Android 7-16 Vulkan/UE4/Unity!
            sampleFlipDelta(targetPackage)?.let { parsed ->
                return@withContext parsed
            }
            diag.add("SFΔ:${if (lastFlipCount == null) "tidak tersedia" else "hitung awal"}")

            // 4. dumpsys gfxinfo <pkg> framestats (GFX)
            val gfxRaw = runCatching { svc.readGfxInfoFramestats(targetPackage).orEmpty() }
                .getOrElse { "ERROR: ${it.message ?: "err"}" }
            if (gfxRaw.isBlank()) {
                diag.add("GFX:kosong")
            } else if (gfxRaw.contains("Permission denied", ignoreCase = true) || gfxRaw.startsWith("ERROR:")) {
                diag.add("GFX:${shortErr(gfxRaw)}")
            } else {
                parseGfxInfoFramestats(gfxRaw, targetPackage)?.let { parsed ->
                    return@withContext applySmoothing(parsed)
                }
                diag.add("GFX:0 frame")
            }

            FpsSample.unavailable(
                reason = "N/A",
                note = diag.joinToString(" • ").ifBlank { "Layer render belum mengirim sampel frame" }
            )
        }

    private suspend fun sampleFlipDelta(targetPackage: String): FpsSample? {
        val currentFlips = shizukuBridge.readSurfaceFlingerFlipCount() ?: return null
        val nowMs = System.currentTimeMillis()
        val prevFlips = lastFlipCount
        val prevMs = lastFlipTimeMs
        val prevPkg = lastFlipPackage

        lastFlipCount = currentFlips
        lastFlipTimeMs = nowMs
        lastFlipPackage = targetPackage

        if (prevFlips == null || prevMs <= 0L || prevPkg != targetPackage) {
            return null
        }
        val dtMs = nowMs - prevMs
        if (dtMs !in 250L..12_000L) return null

        // Handle 32-bit unsigned counter wraparound safely
        val deltaFlips = if (currentFlips >= prevFlips) {
            currentFlips - prevFlips
        } else {
            (0x1_0000_0000L - prevFlips) + currentFlips
        }
        if (deltaFlips <= 0L) return null

        val rawFps = ((deltaFlips * 1000f) / dtMs.toFloat()).coerceIn(1f, 240f)
        if (flipFpsHistory.size >= 16) flipFpsHistory.removeFirst()
        flipFpsHistory.addLast(rawFps)

        val smoothed = applySmoothingValue(rawFps)
        val oneLow = if (flipFpsHistory.size >= 5) flipFpsHistory.minOrNull() else null
        val frameMs = 1000f / smoothed

        return FpsSample(
            avgFps = smoothed,
            onePercentLowFps = oneLow,
            avgFrameTimeMs = frameMs,
            jankPercent = null,
            source = "SFΔ",
            targetLayerOrPackage = targetPackage,
            statusNote = "SurfaceFlinger page-flip counter real"
        )
    }

    private fun shortErr(raw: String): String {
        val lower = raw.lowercase()
        return when {
            lower.contains("permission denied") || lower.contains("selinux") -> "diblokir izin"
            lower.contains("timeout") -> "timeout"
            else -> raw.removePrefix("ERROR:").trim().take(24).ifBlank { "error" }
        }
    }

    private fun applySmoothingValue(rawFps: Float): Float {
        if (fpsWindow.size >= 3) fpsWindow.removeFirst()
        fpsWindow.addLast(rawFps)
        return fpsWindow.average().toFloat()
    }

    private fun applySmoothing(sample: FpsSample): FpsSample {
        val rawFps = sample.avgFps ?: return sample
        return sample.copy(avgFps = applySmoothingValue(rawFps))
    }

    internal fun parseTimestats(raw: String, pkg: String): FpsSample? {
        if (raw.isBlank() || raw.startsWith("ERROR:")) return null
        val blocks = raw.split(Regex("layerName\\s*[:=]\\s*"))
        val matchedBlock = blocks.firstOrNull { block ->
            val firstLine = block.substringBefore('\n')
            firstLine.contains(pkg, ignoreCase = true) &&
                (firstLine.contains("SurfaceView", ignoreCase = true) || firstLine.contains("BLAST", ignoreCase = true))
        } ?: blocks.firstOrNull { it.substringBefore('\n').contains(pkg, ignoreCase = true) }
            ?: return null

        val avgFpsMatch = Regex("averageFPS\\s*[:=]\\s*([0-9]+(?:\\.[0-9]+)?)").find(matchedBlock)
        var avgFps = avgFpsMatch?.groupValues?.getOrNull(1)?.toFloatOrNull()

        // Fallback: compute weighted average FPS directly from presentToPresent histogram if averageFPS key missing
        if (avgFps == null || avgFps <= 0.1f) {
            avgFps = parseHistogramWeightedAvgFps(matchedBlock)
        }
        if (avgFps == null || avgFps <= 0.1f || avgFps > 240f) return null

        val frameMs = 1000f / avgFps
        val jankMatch = Regex("totalFrames\\s*[:=]\\s*([0-9]+)").find(matchedBlock)
        val jankFramesMatch = Regex("jankyFrames\\s*[:=]\\s*([0-9]+)").find(matchedBlock)
        val total = jankMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
        val janky = jankFramesMatch?.groupValues?.getOrNull(1)?.toFloatOrNull() ?: 0f
        val jankPct = if (total > 0f) (janky / total) * 100f else null

        val onePercentLow = parsePresentToPresentHistogramLow(matchedBlock, avgFps)
        val layerName = matchedBlock.substringBefore('\n').trim()

        return FpsSample(
            avgFps = avgFps,
            onePercentLowFps = onePercentLow,
            avgFrameTimeMs = frameMs,
            jankPercent = jankPct,
            source = "TS",
            targetLayerOrPackage = layerName,
            statusNote = "SurfaceFlinger --timestats"
        )
    }

    private fun parseHistogramWeightedAvgFps(block: String): Float? {
        val histLine = block.lineSequence()
            .firstOrNull { it.contains("presentToPresent", ignoreCase = true) }
            ?: return null
        val msBuckets = Regex("([0-9]+)ms=([0-9]+)").findAll(histLine)
            .mapNotNull { m ->
                val ms = m.groupValues[1].toFloatOrNull()
                val count = m.groupValues[2].toIntOrNull()
                if (ms != null && ms > 0f && count != null && count > 0) ms to count else null
            }.toList()
        if (msBuckets.isEmpty()) return null
        val totalFrames = msBuckets.sumOf { it.second }
        if (totalFrames < 3) return null
        val totalMs = msBuckets.sumOf { (ms, count) -> (ms * count).toDouble() }
        if (totalMs <= 0.0) return null
        return ((totalFrames * 1000.0) / totalMs).toFloat().coerceIn(1f, 240f)
    }

    private fun parsePresentToPresentHistogramLow(block: String, fallbackAvgFps: Float): Float? {
        val histLine = block.lineSequence()
            .firstOrNull { it.contains("presentToPresent", ignoreCase = true) }
            ?: return null
        val msBuckets = Regex("([0-9]+)ms=([0-9]+)").findAll(histLine)
            .mapNotNull { m ->
                val ms = m.groupValues[1].toFloatOrNull()
                val count = m.groupValues[2].toIntOrNull()
                if (ms != null && count != null && count > 0) ms to count else null
            }.toList()
        if (msBuckets.isEmpty()) return null
        val totalFrames = msBuckets.sumOf { it.second }
        if (totalFrames < 10) return null
        val sortedDesc = msBuckets.sortedByDescending { it.first }
        val onePercentTarget = maxOf(1, (totalFrames * 0.01f).toInt())
        var acc = 0
        var sumWorstMs = 0f
        for ((ms, count) in sortedDesc) {
            val take = minOf(count, onePercentTarget - acc)
            sumWorstMs += ms * take
            acc += take
            if (acc >= onePercentTarget) break
        }
        val avgWorstMs = if (acc > 0) sumWorstMs / acc else return null
        return if (avgWorstMs > 0f) (1000f / avgWorstMs).coerceIn(1f, fallbackAvgFps) else null
    }

    internal fun findTargetLayers(listRaw: String, pkg: String): List<String> {
        if (listRaw.isBlank()) return emptyList()
        val matching = listRaw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.contains(pkg, ignoreCase = true) }
            .filterNot {
                it.contains("Background for", ignoreCase = true) ||
                    it.contains("Splash Screen", ignoreCase = true) ||
                    it.contains("Bounds for", ignoreCase = true)
            }
            .distinct()
            .toList()

        return matching.sortedByDescending { name ->
            var score = 0
            if (name.contains("SurfaceView", ignoreCase = true)) score += 4
            if (name.contains("BLAST", ignoreCase = true)) score += 2
            if (name.contains("GameActivity", ignoreCase = true) ||
                name.contains("UnityPlayer", ignoreCase = true) ||
                name.contains("ue4", ignoreCase = true) ||
                name.contains("Unreal", ignoreCase = true)
            ) score += 3
            score
        }
    }

    internal fun parseSurfaceFlingerLatency(raw: String, layer: String, sourceTag: String): FpsSample? {
        if (raw.isBlank() || raw.startsWith("ERROR:")) return null
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 4) return null
        val refreshPeriodNs = lines.first().toLongOrNull()?.takeIf { it > 0L } ?: 16_666_667L

        val dataRows = lines.drop(1).map { it.split(Regex("\\s+")) }.filter { it.size >= 2 }
        var presentTimestamps = dataRows.mapNotNull { cols ->
            cols[1].toLongOrNull()?.takeIf { it > 0L && it != Long.MAX_VALUE }
        }.distinct().sorted()

        if (presentTimestamps.size < 3) {
            presentTimestamps = dataRows.mapNotNull { cols ->
                cols[0].toLongOrNull()?.takeIf { it > 0L && it != Long.MAX_VALUE }
            }.distinct().sorted()
        }

        if (presentTimestamps.size < 3) return null
        val frameDurationsMs = mutableListOf<Float>()
        for (i in 1 until presentTimestamps.size) {
            val deltaNs = presentTimestamps[i] - presentTimestamps[i - 1]
            val deltaMs = deltaNs / 1_000_000f
            if (deltaMs in 2f..1000f) {
                frameDurationsMs.add(deltaMs)
            }
        }
        return computeStatsFromFrameTimes(
            frameTimesMs = frameDurationsMs,
            jankThresholdMs = maxOf(16.67f, (refreshPeriodNs / 1_000_000f) * 1.5f),
            source = sourceTag,
            target = layer,
            note = "SurfaceFlinger --latency"
        )
    }

    internal fun parseGfxInfoFramestats(raw: String, pkg: String): FpsSample? {
        if (raw.isBlank() || raw.startsWith("ERROR:")) return null
        val startIdx = raw.indexOf("---PROFILEDATA---")
        if (startIdx == -1) return null
        val section = raw.substring(startIdx)
        val endIdx = section.indexOf("---PROFILEDATA---", startIndex = 17)
        val csv = if (endIdx != -1) section.substring(17, endIdx) else section.substring(17)
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 4) return null

        val frameTimesMs = mutableListOf<Float>()
        lines.drop(1).forEach { line ->
            val cols = line.split(",")
            if (cols.size >= 14) {
                val intendedVsync = cols[1].toLongOrNull() ?: return@forEach
                val frameCompleted = cols[13].toLongOrNull() ?: return@forEach
                if (intendedVsync > 0L && frameCompleted > intendedVsync) {
                    val ms = (frameCompleted - intendedVsync) / 1_000_000f
                    if (ms in 1f..1000f) frameTimesMs.add(ms)
                }
            }
        }
        return computeStatsFromFrameTimes(
            frameTimesMs = frameTimesMs,
            jankThresholdMs = 16.67f,
            source = "GFX",
            target = pkg,
            note = "dumpsys gfxinfo framestats"
        )
    }

    private fun computeStatsFromFrameTimes(
        frameTimesMs: List<Float>,
        jankThresholdMs: Float,
        source: String,
        target: String,
        note: String
    ): FpsSample? {
        if (frameTimesMs.size < 3) return null
        val avgMs = frameTimesMs.average().toFloat()
        if (avgMs <= 0f) return null
        val avgFps = (1000f / avgMs).coerceIn(1f, 240f)
        val sortedDesc = frameTimesMs.sortedDescending()
        val worstCount = maxOf(1, (sortedDesc.size * 0.01f).toInt())
        val worstAvgMs = sortedDesc.take(worstCount).average().toFloat()
        val onePercentLow = (1000f / worstAvgMs).coerceIn(1f, avgFps)
        val jankCount = frameTimesMs.count { it > jankThresholdMs }
        val jankPct = (jankCount.toFloat() / frameTimesMs.size) * 100f

        return FpsSample(
            avgFps = avgFps,
            onePercentLowFps = onePercentLow,
            avgFrameTimeMs = avgMs,
            jankPercent = jankPct,
            source = source,
            targetLayerOrPackage = target,
            statusNote = note
        )
    }
}
