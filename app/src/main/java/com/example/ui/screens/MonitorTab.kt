package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.GamingSessionEntity
import com.example.data.model.DeviceTelemetrySnapshot
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetrySparklineChart
import com.example.ui.navigation.SubScreen
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacialMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MonitorTab(
    telemetry: DeviceTelemetrySnapshot,
    ramHistory: List<Int>,
    fpsHistory: List<Float?>,
    tempHistory: List<Float?>,
    sessions: List<GamingSessionEntity>,
    onOpenSubScreen: (SubScreen) -> Unit,
    contentPadding: PaddingValues
) {
    val realFpsSeries = fpsHistory.filterNotNull()
    val realTempSeries = tempHistory.filterNotNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("monitor_tab_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Real Telemetry",
                subtitle = "Prioritas FPS: TS → SF → SF* → GFX (3-sample smooth)"
            )
        }

        // FPS Sparkline Card
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("FPS Eksternal Real", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(telemetry.fps.statusNote.ifBlank { "Menunggu game eksternal" }, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(
                        label = telemetry.fps.avgFps?.let { String.format("%.1f • %s", it, telemetry.fps.source) } ?: telemetry.fps.source,
                        accent = if (telemetry.fps.hasRealData) GlacialMint else AmberHeat
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (realFpsSeries.isEmpty()) {
                    Text(
                        text = "Tidak ada sampel FPS valid (${telemetry.fps.source}). Aplikasi ini tidak pernah memalsukan FPS atau memakai FrameMetrics milik window sendiri.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                } else {
                    TelemetrySparklineChart(
                        values = realFpsSeries,
                        maxValue = 120f,
                        lineColor = GlacialMint
                    )
                }
            }
        }

        // RAM Sparkline Card
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Penggunaan RAM", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("${telemetry.ram.usedMb} MB terpakai • ${telemetry.ram.availableMb} MB tersedia", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    StatusPill(
                        label = "${telemetry.ram.usedPercent}%",
                        accent = when {
                            telemetry.ram.usedPercent >= 85 -> CrimsonAlert
                            telemetry.ram.usedPercent >= 78 -> AmberHeat
                            else -> ElectricCyan
                        }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                TelemetrySparklineChart(
                    values = ramHistory.map { it.toFloat() },
                    maxValue = 100f,
                    lineColor = ElectricCyan
                )
            }
        }

        // Battery Temperature Sparkline Card
        item {
            GlassCard(
                onClick = { onOpenSubScreen(SubScreen.ThermalAndBatteryGuard) },
                modifier = Modifier.testTag("monitor_thermal_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Suhu Baterai (Real)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Tegangan: ${telemetry.battery.voltageMv?.let { "${it} mV" } ?: "N/A"} • ${telemetry.battery.statusLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    StatusPill(
                        label = telemetry.battery.tempCelsius?.let { String.format("%.1f°C", it) } ?: "N/A",
                        accent = if (telemetry.isThermalWarning) AmberHeat else ElectricCyan
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (realTempSeries.isNotEmpty()) {
                    TelemetrySparklineChart(
                        values = realTempSeries,
                        maxValue = 55f,
                        lineColor = if (telemetry.isThermalWarning) AmberHeat else ElectricCyan
                    )
                }
            }
        }

        // Thermal Zones from Shizuku
        if (telemetry.thermalZones.isNotEmpty()) {
            item {
                GlassCard {
                    Text("Zona Termal Sistem (Shizuku)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    telemetry.thermalZones.take(8).forEach { z ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(z.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                String.format("%.1f°C", z.tempCelsius),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (z.tempCelsius >= 60f) AmberHeat else TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Session History
        item {
            SectionHeader(
                title = "Riwayat Sesi & Post-Match",
                subtitle = "Perbandingan delta FPS antar sesi game"
            )
        }
        if (sessions.isEmpty()) {
            item {
                GlassCard {
                    Text(
                        text = "Belum ada sesi tercatat. Sesi otomatis tersimpan saat game terdaftar ditutup dan kembali ke launcher (~6 detik).",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        } else {
            items(sessions, key = { it.id }) { s ->
                GlassCard(
                    onClick = { onOpenSubScreen(SubScreen.SessionPostMatchReport(s.id)) },
                    modifier = Modifier.testTag("session_item_${s.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.gameLabel, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                text = "FPS ${s.avgFps?.let { String.format("%.1f", it) } ?: "N/A"} (${s.telemetrySource}) • 1% Low ${s.onePercentLowFps?.let { String.format("%.1f", it) } ?: "N/A"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Text(
                                text = "Suhu puncak ${s.peakTempC?.let { String.format("%.1f°C", it) } ?: "N/A"} • Purge ${s.purgedCount} app",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                        val delta = s.fpsDeltaFromPrev
                        if (delta != null) {
                            val sign = if (delta >= 0f) "+" else ""
                            StatusPill(
                                label = "$sign${String.format("%.1f", delta)} FPS",
                                accent = if (delta >= 0f) GlacialMint else CrimsonAlert,
                                showDot = false
                            )
                        } else {
                            StatusPill(label = s.presetUsed, accent = ElectricCyan, showDot = false)
                        }
                    }
                }
            }
        }
    }
}
