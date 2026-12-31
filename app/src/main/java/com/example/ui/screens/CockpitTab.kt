package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GamingSessionEntity
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.model.DeviceTelemetrySnapshot
import com.example.data.model.PurgeReport
import com.example.data.model.ShizukuConnectionState
import com.example.data.model.ShizukuStatus
import com.example.data.remote.UpdateCheckResult
import com.example.ui.components.FpsArcGauge
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.SubScreen
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacialMint
import com.example.ui.theme.ObsidianAbyss
import com.example.ui.theme.OceanElevated
import com.example.ui.theme.OceanGlassBorder
import com.example.ui.theme.OceanSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CockpitTab(
    telemetry: DeviceTelemetrySnapshot,
    shizukuStatus: ShizukuStatus,
    hudRunning: Boolean,
    crosshairEnabled: Boolean,
    isPurging: Boolean,
    lastPurgeReport: PurgeReport?,
    activeSnapshots: List<RestoreSnapshotEntity>,
    latestSession: GamingSessionEntity?,
    updateState: UpdateCheckResult,
    onRunPurge: () -> Unit,
    onToggleHud: () -> Unit,
    onTriggerAfkDim: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onEmergencyRestore: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cockpit_tab_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "RielzGameBoost",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Real Telemetry Cockpit",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                StatusPill(
                    label = if (shizukuStatus.isOperational) "SHIZUKU ON" else "BASIC MODE",
                    accent = if (shizukuStatus.isOperational) GlacialMint else AmberHeat,
                    modifier = Modifier
                        .clickable { onOpenSubScreen(SubScreen.ShizukuBridgeGuide) }
                        .testTag("cockpit_shizuku_pill")
                )
            }
        }

        // Important Notice Banner when Shizuku is not connected/bound
        if (!shizukuStatus.isOperational) {
            item {
                val (headline, description, primaryLabel, primaryAction) = when (shizukuStatus.state) {
                    ShizukuConnectionState.PERMISSION_DENIED -> QuadNotice(
                        "Izin Shizuku Diperlukan",
                        "Sambungkan izin agar FPS real (SurfaceFlinger), force-stop aman, freeze app, dan tweak sistem aktif. Tanpa Shizuku, data tampil N/A / NO_SHIZUKU.",
                        "Minta Izin",
                        onRequestShizuku
                    )
                    ShizukuConnectionState.READY_BINDING -> QuadNotice(
                        "Menghubungkan ArielUserService",
                        "Izin sudah aktif, tetapi layanan AIDL Shizuku belum terikat. Ketuk Hubungkan Ulang jika belum berubah otomatis.",
                        "Bind Ulang",
                        onRefreshShizuku
                    )
                    ShizukuConnectionState.NOT_RUNNING -> QuadNotice(
                        "Penting: Shizuku Belum Berjalan",
                        "Nyalakan Shizuku dulu (Wireless Debugging) agar FPS real & fitur sistem aktif. Fitur dasar (Volume Media, AFK Layar Gelap) tetap bisa dipakai.",
                        "Buka Panduan",
                        { onOpenSubScreen(SubScreen.ShizukuBridgeGuide) }
                    )
                    else -> QuadNotice(
                        "Penting: Sambungkan ke Shizuku",
                        "Pasang & aktifkan Shizuku v13+ untuk membuka FPS real, force-stop aman, dan tweak sistem. Tanpa Shizuku, nilai telemetri sengaja tampil N/A.",
                        "Sambungkan",
                        { onOpenSubScreen(SubScreen.ShizukuBridgeGuide) }
                    )
                }

                GlassCard(
                    borderColor = AmberHeat,
                    containerColor = AmberContainer,
                    modifier = Modifier.testTag("cockpit_shizuku_important_notice")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(AmberHeat.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = "Pemberitahuan Shizuku",
                                    tint = AmberHeat,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = headline,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AmberHeat,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = primaryAction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("cockpit_shizuku_connect_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmberHeat,
                                    contentColor = ObsidianAbyss
                                )
                            ) {
                                Text(primaryLabel, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onRefreshShizuku,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("cockpit_shizuku_recheck_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Cek Ulang Shizuku",
                                    modifier = Modifier.size(18.dp),
                                    tint = AmberHeat
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Cek", color = AmberHeat)
                            }
                        }
                    }
                }
            }
        }

        // Update Available Alert Pill
        if (updateState is UpdateCheckResult.UpdateAvailable) {
            item {
                GlassCard(
                    borderColor = ElectricCyan,
                    containerColor = OceanElevated,
                    onClick = { onOpenSubScreen(SubScreen.UpdateAndBackup) },
                    modifier = Modifier.testTag("cockpit_update_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Pembaruan ${updateState.latestTag} tersedia", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                            Text("Ketuk untuk melihat catatan rilis GitHub.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusPill(label = "BARU", accent = ElectricCyan)
                    }
                }
            }
        }

        // Thermal / Charging Heat Warning Banner
        if (telemetry.isThermalWarning || telemetry.isChargingHeatWarning) {
            item {
                GlassCard(
                    borderColor = AmberHeat,
                    containerColor = AmberContainer,
                    onClick = { onOpenSubScreen(SubScreen.ThermalAndBatteryGuard) },
                    modifier = Modifier.testTag("cockpit_thermal_warning")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = "Peringatan Suhu", tint = AmberHeat)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (telemetry.isChargingHeatWarning) "Peringatan Panas Saat Mengisi Daya" else "Thermal Guard Aktif",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberHeat
                            )
                            Text(
                                text = "Suhu baterai ${telemetry.battery.tempCelsius?.let { String.format("%.1f°C", it) } ?: "N/A"}. Ketuk untuk detail.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Hero Telemetry Card (Clean Matte Hardware Panel)
        item {
            GlassCard(
                cornerRadius = 12.dp,
                borderColor = OceanGlassBorder,
                containerColor = OceanSurface,
                contentPadding = 16.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        FpsArcGauge(
                            fpsValue = telemetry.fps.avgFps,
                            sourceTag = telemetry.fps.source,
                            ramPercent = telemetry.ram.usedPercent
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroMetricRow(
                                label = "1% LOW FPS",
                                value = telemetry.fps.onePercentLowFps?.let { String.format("%.1f", it) } ?: "—",
                                color = if (telemetry.fps.onePercentLowFps != null) GlacialMint else TextMuted
                            )
                            HeroMetricRow(
                                label = "FRAME TIME",
                                value = telemetry.fps.avgFrameTimeMs?.let { String.format("%.1f ms", it) } ?: "—",
                                color = if (telemetry.fps.avgFrameTimeMs != null) ElectricCyan else TextMuted
                            )
                            HeroMetricRow(
                                label = "JANK RATE",
                                value = telemetry.fps.jankPercent?.let { String.format("%.1f%%", it) } ?: "—",
                                color = when {
                                    telemetry.fps.jankPercent == null -> TextMuted
                                    telemetry.fps.jankPercent > 8f -> AmberHeat
                                    else -> TextPrimary
                                }
                            )
                            HeroMetricRow(
                                label = "SUHU BATERAI",
                                value = telemetry.battery.tempCelsius?.let { String.format("%.1f°C", it) } ?: "—",
                                color = when {
                                    telemetry.battery.tempCelsius == null -> TextMuted
                                    telemetry.isThermalWarning -> AmberHeat
                                    else -> TextPrimary
                                }
                            )
                        }
                    }

                    if (telemetry.fps.avgFps == null && telemetry.fps.statusNote.isNotBlank()) {
                        Text(
                            text = "Status FPS: ${telemetry.fps.statusNote}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.testTag("cockpit_fps_diagnostic_note")
                        )
                    }

                    // RAM Usage Linear Bar + Super Hemat RAM Badge
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RAM ${telemetry.ram.usedMb} / ${telemetry.ram.totalMb} MB (${telemetry.ram.usedPercent}%)",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            if (telemetry.isSuperLowRamActive) {
                                StatusPill(label = "SUPER HEMAT RAM", accent = AmberHeat)
                            } else {
                                StatusPill(label = "POLL ${telemetry.pollingIntervalMs / 1000.0}s", accent = ElectricCyan, showDot = false)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { (telemetry.ram.usedPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = when {
                                telemetry.ram.usedPercent >= 85 -> CrimsonAlert
                                telemetry.ram.usedPercent >= 78 -> AmberHeat
                                else -> ElectricCyan
                            },
                            trackColor = Color(0xFF222A37)
                        )
                    }

                    // Primary Deep Safe Purge CTA (Solid Clean Steel-Blue)
                    Button(
                        onClick = onRunPurge,
                        enabled = !isPurging,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cockpit_purge_button"),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianAbyss
                        )
                    ) {
                        if (isPurging) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ObsidianAbyss
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Memverifikasi Foreground...", fontWeight = FontWeight.SemiBold)
                        } else {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Deep Safe RAM Purge", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Quick Action Grid (2x2)
        item {
            SectionHeader(title = "Kontrol Cepat", subtitle = "Overlay Native View ringan & anti-LMK")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = if (hudRunning) "HUD Aktif" else "Edge Cockpit",
                        subtitle = if (hudRunning) "Ketuk tutup" else "Overlay + Sidebar",
                        icon = Icons.Filled.Layers,
                        active = hudRunning,
                        onClick = onToggleHud,
                        modifier = Modifier.weight(1f).testTag("cockpit_hud_toggle")
                    )
                    QuickActionTile(
                        title = "AFK Layar Gelap",
                        subtitle = "OLED Anti Burn-in",
                        icon = Icons.Filled.DarkMode,
                        active = false,
                        onClick = onTriggerAfkDim,
                        modifier = Modifier.weight(1f).testTag("cockpit_afk_dim_btn")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = if (crosshairEnabled) "Crosshair ON" else "Crosshair",
                        subtitle = "Reticle Native",
                        icon = Icons.Filled.GpsFixed,
                        active = crosshairEnabled,
                        onClick = onToggleCrosshair,
                        modifier = Modifier.weight(1f).testTag("cockpit_crosshair_toggle")
                    )
                    QuickActionTile(
                        title = "Thermal Guard",
                        subtitle = telemetry.battery.tempCelsius?.let { String.format("%.1f°C • %s", it, telemetry.battery.statusLabel) } ?: "N/A",
                        icon = Icons.Filled.Thermostat,
                        active = telemetry.isThermalWarning,
                        onClick = { onOpenSubScreen(SubScreen.ThermalAndBatteryGuard) },
                        modifier = Modifier.weight(1f).testTag("cockpit_thermal_tile")
                    )
                }
            }
        }

        // Last RAM Purge Report Card
        if (lastPurgeReport != null) {
            item {
                GlassCard(
                    onClick = { onOpenSubScreen(SubScreen.RamPurgeResult) },
                    borderColor = if (lastPurgeReport.isAborted) CrimsonAlert else OceanGlassBorder,
                    containerColor = if (lastPurgeReport.isAborted) CrimsonContainer else OceanSurface,
                    modifier = Modifier.testTag("cockpit_last_purge_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (lastPurgeReport.isAborted) "Purge Terakhir Dibatalkan" else "Hasil Deep Safe Purge",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (lastPurgeReport.isAborted) CrimsonAlert else TextPrimary
                            )
                            Text(
                                text = if (lastPurgeReport.isAborted) {
                                    lastPurgeReport.abortReason ?: "Foreground gagal diverifikasi"
                                } else {
                                    "${lastPurgeReport.stoppedPackages.size} aplikasi dihentikan • +${lastPurgeReport.freedMb} MB lega (${lastPurgeReport.methodUsed})"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(Icons.Filled.Security, contentDescription = null, tint = if (lastPurgeReport.isAborted) CrimsonAlert else GlacialMint)
                    }
                }
            }
        }

        // Active Restore Snapshots Emergency Card
        if (activeSnapshots.isNotEmpty()) {
            item {
                GlassCard(
                    borderColor = AmberHeat.copy(alpha = 0.6f),
                    containerColor = OceanElevated,
                    modifier = Modifier.testTag("cockpit_restore_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeSnapshots.size} Perubahan Sistem Aktif",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberHeat
                                )
                                Text(
                                    text = "Tersimpan aman di restore_snapshots Room.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            StatusPill(label = "REVERSIBEL", accent = GlacialMint, showDot = false)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = { onOpenSubScreen(SubScreen.RestoreSnapshots) },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("cockpit_view_snapshots_btn"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Lihat Detail")
                            }
                            Button(
                                onClick = onEmergencyRestore,
                                modifier = Modifier.weight(1f).height(48.dp).testTag("cockpit_emergency_restore_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberHeat, contentColor = ObsidianAbyss)
                            ) {
                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pulihkan")
                            }
                        }
                    }
                }
            }
        }

        // Latest Post-Match Session Teaser
        if (latestSession != null) {
            item {
                GlassCard(
                    onClick = { onOpenSubScreen(SubScreen.SessionPostMatchReport(latestSession.id)) },
                    modifier = Modifier.testTag("cockpit_latest_session_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("POST-MATCH REPORT TERAKHIR", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(latestSession.gameLabel, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "FPS: ${latestSession.avgFps?.let { String.format("%.1f", it) } ?: "N/A"} (${latestSession.telemetrySource}) • Puncak ${latestSession.peakTempC?.let { String.format("%.1f°C", it) } ?: "N/A"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(Icons.Filled.Memory, contentDescription = null, tint = ElectricCyan)
                    }
                }
            }
        }

        // Foreground & Honest Telemetry Info
        item {
            GlassCard(
                containerColor = OceanSurface,
                borderColor = OceanGlassBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Foreground Terdeteksi", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = telemetry.foregroundPackage ?: "UNVERIFIED",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (telemetry.foregroundPackage != null) TextPrimary else AmberHeat,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    StatusPill(
                        label = telemetry.foregroundSource,
                        accent = if (telemetry.foregroundPackage != null) ElectricCyan else AmberHeat,
                        showDot = false
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetricRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Text(value, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        borderColor = if (active) ElectricCyan else OceanGlassBorder,
        containerColor = if (active) OceanElevated else OceanSurface,
        onClick = onClick,
        contentPadding = 14.dp
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) ElectricCyan.copy(alpha = 0.16f) else OceanElevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (active) ElectricCyan else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private data class QuadNotice(
    val headline: String,
    val description: String,
    val primaryLabel: String,
    val primaryAction: () -> Unit
)

