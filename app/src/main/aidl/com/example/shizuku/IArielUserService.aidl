package com.example.shizuku;

interface IArielUserService {
    void destroy() = 16777114;

    String execCommand(String command) = 1;
    String getTopPackage() = 2;
    String getProtectedActivePackages() = 3;
    int forceStopPackage(String packageName) = 4;
    int setPackageEnabled(String packageName, boolean enabled) = 5;
    int setScreenBrightness(int value0to255) = 6;
    int getScreenBrightness() = 7;
    int putSetting(String namespace, String key, String value) = 8;
    String getSetting(String namespace, String key) = 9;
    String readSurfaceFlingerTimestats() = 10;
    String resetSurfaceFlingerTimestats() = 11;
    String listSurfaceFlingerLayers() = 12;
    String readSurfaceFlingerLatency(String layer) = 13;
    String readGfxInfoFramestats(String packageName) = 14;
    String readThermalZones() = 15;
    String setGameMode(String packageName, String mode) = 16;
    String setGameDownscale(String packageName, String scaleFactor) = 17;
    String resetGameIntervention(String packageName) = 18;
    String compilePackage(String packageName, String mode) = 19;
    String setFixedPerformanceMode(boolean enabled) = 20;
    int setRunAnyInBackground(String packageName, boolean allow) = 21;
    int setStandbyBucket(String packageName, String bucket) = 22;
    int killAllCachedProcesses() = 23;
    int trimAppCaches(String sizeLimit) = 24;
    String readTopMemoryConsumers() = 25;
    int whitelistFromDoze(String packageName) = 26;
    String readSurfaceFlingerFlipCount() = 27;
}
