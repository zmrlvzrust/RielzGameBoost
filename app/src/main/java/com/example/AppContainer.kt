package com.example

import android.content.Context
import com.example.data.local.RielzDatabase
import com.example.data.local.RielzPreferences
import com.example.data.remote.GitHubUpdateApi
import com.example.data.repository.RielzRepository
import com.example.engine.SafeRamPurgeEngine
import com.example.engine.SuperLowRamManager
import com.example.engine.SystemTweakEngine
import com.example.shizuku.ShizukuBridge
import com.example.telemetry.DeviceTelemetryReader
import com.example.telemetry.RealFpsEngine

/**
 * Manual Dependency Injection container held by RielzGameBoostApp.
 * Heavy components are lazy so the lightweight `:hud` process skips Retrofit, DataStore, and unused caches.
 */
class AppContainer(context: Context) {
    val database: RielzDatabase by lazy { RielzDatabase.getInstance(context) }
    val repository: RielzRepository by lazy { RielzRepository(database.rielzDao()) }
    val preferences: RielzPreferences by lazy { RielzPreferences(context) }
    val shizukuBridge: ShizukuBridge by lazy { ShizukuBridge(context) }
    val telemetryReader: DeviceTelemetryReader by lazy { DeviceTelemetryReader(context, shizukuBridge) }
    val fpsEngine: RealFpsEngine by lazy { RealFpsEngine(shizukuBridge) }
    val ramPurgeEngine: SafeRamPurgeEngine by lazy { SafeRamPurgeEngine(context, shizukuBridge, telemetryReader, repository) }
    val tweakEngine: SystemTweakEngine by lazy { SystemTweakEngine(shizukuBridge, repository) }
    val lowRamManager: SuperLowRamManager by lazy { SuperLowRamManager() }
    val updateApi: GitHubUpdateApi by lazy { GitHubUpdateApi.create() }
}
