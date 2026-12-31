package com.example

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RielzGameBoostApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.shizukuBridge.registerListeners()
        appScope.launch {
            container.repository.seedInitialData()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized) {
            container.lowRamManager.trimCaches(aggressive = level >= TRIM_MEMORY_BACKGROUND)
        }
    }

    override fun onTerminate() {
        if (::container.isInitialized) {
            container.shizukuBridge.unregisterListeners()
        }
        super.onTerminate()
    }
}
