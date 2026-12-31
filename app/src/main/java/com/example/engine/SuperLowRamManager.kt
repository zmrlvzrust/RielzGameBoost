package com.example.engine

import android.graphics.drawable.Drawable
import android.util.LruCache

/**
 * Super Hemat RAM Manager.
 * Activates automatically when a game is active, app is in background, OR RAM >= threshold (default 82%).
 * - Aggressively evicts icon cache during active gameplay or high RAM in background
 * - Caps QuickShell history to max 8 entries
 * - Recommends clearing heavy _managerApps list when game is active OR (background && RAM >= 85%)
 * - Throttles polling interval to 2.6s during active gameplay / 2.4s in low-RAM mode
 */
class SuperLowRamManager {

    private val iconCache = LruCache<String, Drawable>(48)

    var isSuperLowRamActive: Boolean = false
        private set

    fun evaluate(
        isBackground: Boolean,
        ramUsedPercent: Int,
        thresholdPct: Int,
        isGameActive: Boolean = false
    ): Boolean {
        val active = isGameActive || isBackground || ramUsedPercent >= thresholdPct
        val aggressive = isGameActive || (isBackground && ramUsedPercent >= 85)
        if (active && (!isSuperLowRamActive || aggressive)) {
            trimCaches(aggressive = aggressive)
        }
        isSuperLowRamActive = active
        return active
    }

    fun pollingIntervalMs(active: Boolean, isGameActive: Boolean = false): Long = when {
        isGameActive -> 2600L
        active -> 2400L
        else -> 1200L
    }

    fun watchdogIntervalMs(): Long = 2500L

    fun maxQuickShellHistory(active: Boolean): Int = if (active) 8 else 32

    fun shouldClearManagerApps(
        isBackground: Boolean,
        ramUsedPercent: Int,
        isGameActive: Boolean = false
    ): Boolean = isGameActive || (isBackground && ramUsedPercent >= 85)

    fun getCachedIcon(pkg: String): Drawable? = iconCache.get(pkg)

    fun putCachedIcon(pkg: String, drawable: Drawable) {
        if (!isSuperLowRamActive) {
            iconCache.put(pkg, drawable)
        }
    }

    fun trimCaches(aggressive: Boolean = false) {
        if (aggressive) {
            iconCache.evictAll()
        } else {
            iconCache.trimToSize(12)
        }
    }
}
