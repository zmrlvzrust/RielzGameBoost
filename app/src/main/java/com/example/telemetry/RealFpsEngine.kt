package com.example.telemetry

import com.example.data.model.FpsSample
import com.example.shizuku.ShizukuBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque

/**
 * Real FPS Engine strictly obeying:
 * Priority: SurfaceFlinger --timestats (TS) -> --list + --latency (SF / SF*) -> gfxinfo framestats (GFX).
 * 3-sample smoothing window.
 * ZERO fallback to Ariel's own FrameMetrics when monitoring external apps.
 */
class RealFpsEngine(private val shizukuBridge: ShizukuBridge) {

    private val fpsWindow = ArrayDeque<Float>(3)
    private var timestatsInitialized = false
    private var cachedLayer: String? = null
    private var lastLayerPackage: String? = null

    fun resetSmoothing() {
        fpsWindow.clear()
        cachedLayer = null
        lastLayerPackage = null
        timestatsInitialized = false
    }

    suspend fun sample(targetPackage: String?, selfPackage: String): FpsSample =
        withContext(Dispatchers.IO) {
            val svc = shizukuBridge.serviceOrNull()
                ?: return@withContext FpsSample.unavailable(
                    reason = "NO_SHIZUKU",
                    note = "Hubungkan Shizuku untuk telemetri FPS real"
                )

            if (targetPackage.isNullOrBlank() || targetPackage == selfPackage) {
                return@withContext FpsSample.unavailable(
                    reason = "NO_GAME",
                    note = "Tidak ada game eksternal di foreground"
                )
            }

            if (lastLayerPackage != targetPackage) {
                fpsWindow.clear()
                cachedLayer = null
                lastLayerPackage = targetPackage
            }

            // 1. SurfaceFlinger --timestats (TS)
            runCatching {
                if (!timestatsInitialized) {
                    svc.resetSurfaceFlingerTimestats()
                    timestatsInitialized = true
                }
                val tsDump = svc.readSurfaceFlingerTimestats().orEmpty()
                parseTimestats(tsDump, targetPackage)?.let { parsed ->
                    return@withContext applySmoothing(parsed)
                }
            }

            // 2. SurfaceFlinger --list + --latency (SF / SF*)
            runCatching {
                val layersRaw = svc.listSurfaceFlingerLayers().orEmpty()
                val layer = findTargetLayer(layersRaw, targetPackage) ?: cachedLayer
                if (!layer.isNullOrBlank()) {
                    cachedLayer = layer
                    val isSurfaceView = layer.contains("SurfaceView", ignoreCase = true)
                    val latencyRaw = svc.readSurfaceFlingerLatency(layer).orEmpty()
                    parseSurfaceFlingerLatency(
                        raw = latencyRaw,
                        layer = layer,
                        sourceTag = if (isSurfaceView) "SF" else "SF*"
                    )?.let { parsed ->
                        return@withContext applySmoothing(parsed)
                    }
                }
            }

            // 3. dumpsys gfxinfo <pkg> framestats (GFX)
            runCatching {
                val gfxRaw = svc.readGfxInfoFramestats(targetPackage).orEmpty()
                parseGfxInfoFramestats(gfxRaw, targetPackage)?.let { parsed ->
                    return@withContext applySmoothing(parsed)
                }
            }

            FpsSample.unavailable(
                reason = "N/A",
                note = "Layer render game belum mengirim sampel frame"
            )
        }

    private fun applySmoothing(sample: FpsSample): FpsSample {
        val rawFps = sample.avgFps ?: return sample
        if (fpsWindow.size >= 3) fpsWindow.removeFirst()
        fpsWindow.addLast(rawFps)
        val smoothed = fpsWindow.average().toFloat()
        return sample.copy(avgFps = smoothed)
    }

    internal fun parseTimestats(raw: String, pkg: String): FpsSample? {
        if (raw.isBlank() || raw.startsWith("ERROR:")) return null
        val blocks = raw.split("layerName = ")
        val matchedBlock = blocks.firstOrNull { block ->
            val firstLine = block.substringBefore('\n')
            firstLine.contains(pkg, ignoreCase = true) &&
                (firstLine.contains("SurfaceView", ignoreCase = true) || firstLine.contains("BLAST", ignoreCase = true))
        } ?: blocks.firstOrNull { it.substringBefore('\n').contains(pkg, ignoreCase = true) }
            ?: return null

        val avgFpsMatch = Regex("averageFPS\\s*=\\s*([0-9]+(?:\\.[0-9]+)?)").find(matchedBlock)
            ?: return null
        val avgFps = avgFpsMatch.groupValues[1].toFloatOrNull() ?: return null
        if (avgFps <= 0.1f || avgFps > 240f) return null

        val frameMs = 1000f / avgFps
        val jankMatch = Regex("totalFrames\\s*=\\s*([0-9]+)").find(matchedBlock)
        val jankFramesMatch = Regex("jankyFrames\\s*=\\s*([0-9]+)").find(matchedBlock)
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

    internal fun findTargetLayer(listRaw: String, pkg: String): String? {
        if (listRaw.isBlank()) return null
        val lines = listRaw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        return lines.firstOrNull {
            it.contains(pkg, ignoreCase = true) && it.contains("SurfaceView", ignoreCase = true)
        } ?: lines.firstOrNull {
            it.contains(pkg, ignoreCase = true) && it.contains("BLAST", ignoreCase = true)
        } ?: lines.firstOrNull { it.contains(pkg, ignoreCase = true) }
    }

    internal fun parseSurfaceFlingerLatency(raw: String, layer: String, sourceTag: String): FpsSample? {
        if (raw.isBlank() || raw.startsWith("ERROR:")) return null
        val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.size < 4) return null
        val refreshPeriodNs = lines.first().toLongOrNull()?.takeIf { it > 0L } ?: 16_666_667L
        val presentTimestamps = lines.drop(1).mapNotNull { line ->
            val cols = line.split(Regex("\\s+"))
            if (cols.size >= 2) {
                cols[1].toLongOrNull()?.takeIf { it > 0L && it != Long.MAX_VALUE }
            } else null
        }.sorted()

        if (presentTimestamps.size < 3) return null
        val frameDurationsMs = mutableListOf<Float>()
        for (i in 1 until presentTimestamps.size) {
            val deltaNs = presentTimestamps[i] - presentTimestamps[i - 1]
            val deltaMs = deltaNs / 1_000_000f
            if (deltaMs in 2f..500f) {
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
                    if (ms in 1f..500f) frameTimesMs.add(ms)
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
