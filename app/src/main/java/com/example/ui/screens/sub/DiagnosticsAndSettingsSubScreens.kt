package com.example.ui.screens.sub

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.RielzPreferences
import com.example.data.local.RielzPrefsState
import com.example.data.model.DeviceTelemetrySnapshot
import com.example.data.model.ShizukuStatus
import com.example.data.remote.UpdateCheckResult
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacialMint
import com.example.ui.theme.ObsidianAbyss
import com.example.ui.theme.OceanElevated
import com.example.ui.theme.OceanSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun ShizukuBridgeGuideScreen(
    status: ShizukuStatus,
    hasOverlayPerm: Boolean,
    hasUsagePerm: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onRebind: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val powerManager = remember(context) { context.getSystemService(PowerManager::class.java) }
    var ignoringBatteryOpt by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                (powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true)
        )
    }
    DisposableEffect(lifecycleOwner, powerManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoringBatteryOpt = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
                    (powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Shizuku Bridge",
            subtitle = "AIDL • ArielUserService",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    borderColor = if (status.isOperational) GlacialMint else AmberHeat,
                    containerColor = OceanElevated
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(status.state.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Text(status.detailMessage, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusPill(
                            label = if (status.isUserServiceBound) "BOUND" else "UNBOUND",
                            accent = if (status.isUserServiceBound) GlacialMint else AmberHeat
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("UID: ${status.uid ?: "N/A"}  •  Versi API: ${status.versionCode ?: "N/A"}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRequestPermission,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("shizuku_request_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
                    ) {
                        Text("Minta Izin", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            onRefresh()
                            onRebind()
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("shizuku_rebind_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Bind Ulang")
                    }
                }
            }

            item {
                GlassCard {
                    Text("Izin Pendukung Android", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionActionRow(
                        label = "Tampil di Atas Aplikasi Lain (Overlay)",
                        granted = hasOverlayPerm,
                        testTag = "perm_overlay_btn"
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            runCatching { context.startActivity(intent) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionActionRow(
                        label = "Akses Data Penggunaan (UsageStats)",
                        granted = hasUsagePerm,
                        testTag = "perm_usage_btn"
                    ) {
                        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                        runCatching { context.startActivity(intent) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    PermissionActionRow(
                        label = "Abaikan Optimasi Baterai (Anti-Kill)",
                        granted = ignoringBatteryOpt,
                        testTag = "perm_battery_opt_btn"
                    ) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            val reqIntent = Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            )
                            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            runCatching { context.startActivity(reqIntent) }
                                .onFailure { runCatching { context.startActivity(fallback) } }
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text("Catatan Kejujuran Mode Dasar", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Tanpa Shizuku, fitur Volume Media di Edge Cockpit, AFK Layar Gelap OLED, Thermal Guard baterai, dan fallback killBackgroundProcesses() tetap bekerja normal. FPS real dan am force-stop otomatis dilabeli NO_SHIZUKU sampai layanan aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionActionRow(label: String, granted: Boolean, testTag: String, onOpen: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(if (granted) "Aktif" else "Belum diizinkan", style = MaterialTheme.typography.labelSmall, color = if (granted) GlacialMint else AmberHeat)
        }
        OutlinedButton(
            onClick = onOpen,
            modifier = Modifier.height(48.dp).testTag(testTag),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(if (granted) "Cek" else "Izinkan")
        }
    }
}

@Composable
fun OverlayCockpitSettingsScreen(
    prefsState: RielzPrefsState,
    preferences: RielzPreferences,
    hudRunning: Boolean,
    onToggleHud: () -> Unit,
    onTriggerAfkDim: () -> Unit,
    onUpdatePref: (suspend () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val reticleColor = remember(prefsState.crosshairColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(prefsState.crosshairColorHex)) }.getOrDefault(ElectricCyan)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Overlay & Cockpit",
            subtitle = "Native View + Caching GradientDrawable",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleHud,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("overlay_settings_hud_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
                    ) {
                        Text(if (hudRunning) "Tutup HUD" else "Aktifkan HUD", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onTriggerAfkDim,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("overlay_settings_afk_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Uji AFK Dim")
                    }
                }
            }

            item {
                GlassCard {
                    SettingSwitch("Edge Sidebar Cockpit", "Slider kecerahan Shizuku & volume media non-root", prefsState.edgeSidebarEnabled) {
                        onUpdatePref { preferences.setEdgeSidebarEnabled(it) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitch("Posisi Handle di Kanan", "Matikan untuk memindahkan pegangan ke sisi kiri", prefsState.sidebarOnRight) {
                        onUpdatePref { preferences.setSidebarOnRight(it) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitch("OLED Anti Burn-In (15s)", "Geser teks AFK dim tiap 15 detik otomatis", prefsState.oledAntiBurnInEnabled) {
                        onUpdatePref { preferences.setOledAntiBurnIn(it) }
                    }
                }
            }

            item {
                GlassCard {
                    SettingSwitch("Crosshair Reticle Minimalis", "Overlay garis tipis Native View nyaris nol RAM", prefsState.crosshairEnabled) {
                        onUpdatePref { preferences.setCrosshairEnabled(it) }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(ObsidianAbyss),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.size(64.dp)) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val r = prefsState.crosshairSizeDp.dp.toPx() / 2f
                            val gap = r * 0.35f
                            drawLine(reticleColor, Offset(cx - r, cy), Offset(cx - gap, cy), strokeWidth = 3f)
                            drawLine(reticleColor, Offset(cx + gap, cy), Offset(cx + r, cy), strokeWidth = 3f)
                            drawLine(reticleColor, Offset(cx, cy - r), Offset(cx, cy - gap), strokeWidth = 3f)
                            drawLine(reticleColor, Offset(cx, cy + gap), Offset(cx, cy + r), strokeWidth = 3f)
                            drawCircle(reticleColor, radius = 2.5f, center = Offset(cx, cy))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Ukuran Crosshair: ${prefsState.crosshairSizeDp} dp", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(
                        value = prefsState.crosshairSizeDp.toFloat(),
                        onValueChange = { onUpdatePref { preferences.setCrosshairSize(it.toInt()) } },
                        valueRange = 10f..34f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf("#38BDF8", "#2DD4BF", "#FBBF24", "#F87171", "#FFFFFF").forEach { hex ->
                            val c = Color(android.graphics.Color.parseColor(hex))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(c)
                                    .clickable { onUpdatePref { preferences.setCrosshairColor(hex) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThermalAndBatteryGuardScreen(
    telemetry: DeviceTelemetrySnapshot,
    prefsState: RielzPrefsState,
    preferences: RielzPreferences,
    onUpdatePref: (suspend () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Thermal Guard",
            subtitle = "Sensor Baterai Real • BatteryManager",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    borderColor = if (telemetry.isThermalWarning) AmberHeat else ElectricCyan,
                    containerColor = OceanElevated
                ) {
                    Text("SUHU BATERAI SAAT INI", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                    Text(
                        text = telemetry.battery.tempCelsius?.let { String.format("%.1f °C", it) } ?: "N/A",
                        style = MaterialTheme.typography.displayLarge,
                        color = if (telemetry.isThermalWarning) AmberHeat else TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Level ${telemetry.battery.levelPercent ?: 0}%  •  ${telemetry.battery.voltageMv ?: 0} mV  •  ${telemetry.battery.statusLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "Ambang Peringatan Suhu: ${String.format("%.0f°C", prefsState.thermalGuardThresholdC)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Slider(
                        value = prefsState.thermalGuardThresholdC,
                        onValueChange = { onUpdatePref { preferences.setThermalThresholdC(it) } },
                        valueRange = 36f..48f,
                        steps = 11
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitch(
                        title = "Charging + Heat Guard",
                        subtitle = "Peringatkan lebih awal saat bermain sambil mengisi daya",
                        checked = prefsState.chargingHeatGuardEnabled
                    ) {
                        onUpdatePref { preferences.setChargingHeatGuard(it) }
                    }
                }
            }

            if (telemetry.thermalZones.isNotEmpty()) {
                item {
                    GlassCard {
                        Text("Pembacaan Thermal Zones (Shizuku)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        telemetry.thermalZones.forEach { z ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(z.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text(String.format("%.1f°C", z.tempCelsius), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateAndBackupScreen(
    updateState: UpdateCheckResult,
    prefsState: RielzPrefsState,
    preferences: RielzPreferences,
    onCheckUpdate: () -> Unit,
    onExportJson: suspend () -> String,
    onImportJson: (String) -> Unit,
    onUpdatePref: (suspend () -> Unit) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var jsonText by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Update & Backup",
            subtitle = "GitHub Releases • Profil JSON",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard {
                    Text("Update Checker (GitHub Releases)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Sumber rilis: zmrlvzrust/RielzGameBoost", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(10.dp))
                    when (updateState) {
                        is UpdateCheckResult.Checking -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ElectricCyan)
                                Text("Memeriksa rilis terbaru...", style = MaterialTheme.typography.bodySmall, color = ElectricCyan)
                            }
                        }
                        is UpdateCheckResult.UpToDate -> {
                            val label = updateState.checkedTag?.let { "SUDAH TERBARU ($it)" } ?: "SUDAH TERBARU"
                            StatusPill(label = label, accent = GlacialMint)
                        }
                        is UpdateCheckResult.UpdateAvailable -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(label = "TERSEDIA ${updateState.latestTag}", accent = ElectricCyan)
                                Text(updateState.releaseNotes, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 6)
                                OutlinedButton(
                                    onClick = {
                                        val i = Intent(Intent.ACTION_VIEW, Uri.parse(updateState.releaseUrl))
                                        runCatching { context.startActivity(i) }
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Buka Halaman Rilis")
                                }
                            }
                        }
                        is UpdateCheckResult.Error -> {
                            Text("Gagal: ${updateState.message}", style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                        }
                        UpdateCheckResult.Idle -> {}
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onCheckUpdate,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("check_update_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
                    ) {
                        Text("Periksa Pembaruan Sekarang", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                GlassCard {
                    Text("Otomatisasi & Super Hemat RAM", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingSwitch("Auto-Detect Game & Auto-Exit", "Terapkan profil otomatis & pulihkan saat balik ke launcher", prefsState.autoDetectGameEnabled) {
                        onUpdatePref { preferences.setAutoDetectGame(it) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Timer Auto-Exit Launcher: ${prefsState.autoExitSeconds} detik", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(
                        value = prefsState.autoExitSeconds.toFloat(),
                        onValueChange = { onUpdatePref { preferences.setAutoExitSeconds(it.toInt()) } },
                        valueRange = 3f..15f,
                        steps = 11
                    )
                    Text("Ambang Super Hemat RAM: ${prefsState.superLowRamThresholdPct}%", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Slider(
                        value = prefsState.superLowRamThresholdPct.toFloat(),
                        onValueChange = { onUpdatePref { preferences.setSuperLowRamThreshold(it.toInt()) } },
                        valueRange = 65f..90f,
                        steps = 24
                    )
                }
            }

            item {
                GlassCard {
                    Text("Backup / Restore Profil Game (JSON)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { scope.launch { jsonText = onExportJson() } },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("export_json_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Ekspor")
                        }
                        Button(
                            onClick = { if (jsonText.isNotBlank()) onImportJson(jsonText) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("import_json_btn"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GlacialMint, contentColor = ObsidianAbyss)
                        ) {
                            Text("Impor JSON", fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = jsonText,
                        onValueChange = { jsonText = it },
                        label = { Text("JSON Profil") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth().testTag("json_backup_field"),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
