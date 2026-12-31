package com.example.ui.navigation

enum class MainTab(val route: String, val label: String) {
    COCKPIT("cockpit", "Cockpit"),
    GAMES("games", "Games"),
    BOOST("boost", "Boost"),
    MONITOR("monitor", "Monitor"),
    SYSTEM("system", "System")
}

sealed interface SubScreen {
    data class GameProfileDetail(val packageName: String) : SubScreen
    data object RamPurgeResult : SubScreen
    data object ProtectedAppsManager : SubScreen
    data object FrozenAppsManager : SubScreen
    data class SessionPostMatchReport(val sessionId: Long) : SubScreen
    data object RestoreSnapshots : SubScreen
    data object QuickShellConsole : SubScreen
    data object ShizukuBridgeGuide : SubScreen
    data object OverlayCockpitSettings : SubScreen
    data object ThermalAndBatteryGuard : SubScreen
    data object UpdateAndBackup : SubScreen
}
