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
 */
class AppContainer(context: Context) {
    val database = RielzDatabase.getInstance(context)
    val repository = RielzRepository(database.rielzDao())
    val preferences = RielzPreferences(context)
    val shizukuBridge = ShizukuBridge(context)
    val telemetryReader = DeviceTelemetryReader(context, shizukuBridge)
    val fpsEngine = RealFpsEngine(shizukuBridge)
    val ramPurgeEngine = SafeRamPurgeEngine(context, shizukuBridge, telemetryReader, repository)
    val tweakEngine = SystemTweakEngine(shizukuBridge, repository)
    val lowRamManager = SuperLowRamManager()
    val updateApi = GitHubUpdateApi.create()
}
