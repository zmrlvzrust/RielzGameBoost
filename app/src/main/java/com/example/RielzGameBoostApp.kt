package com.example

import android.app.Application
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import rikka.shizuku.ShizukuProvider
import java.io.File

class RielzGameBoostApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val isHudProcess: Boolean by lazy {
        val procName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            runCatching { File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n') }.getOrDefault("")
        }
        procName.endsWith(":hud")
    }

    override fun onCreate() {
        super.onCreate()
        // Allow Shizuku binder access from both main process and lightweight :hud process
        runCatching {
            ShizukuProvider.enableMultiProcessSupport(!isHudProcess)
        }
        container = AppContainer(this)
        container.shizukuBridge.registerListeners()
        if (!isHudProcess) {
            appScope.launch {
                container.repository.seedInitialData()
            }
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::container.isInitialized && !isHudProcess) {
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
