package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.ShizukuStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.SubScreen
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacialMint
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SystemTab(
    shizukuStatus: ShizukuStatus,
    hasOverlayPerm: Boolean,
    hasUsagePerm: Boolean,
    protectedCount: Int,
    frozenCount: Int,
    activeSnapshotCount: Int,
    onOpenSubScreen: (SubScreen) -> Unit,
    contentPadding: PaddingValues
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("system_tab_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "System Hub",
                subtitle = "RielzGameBoost v${BuildConfig.VERSION_NAME} • ${BuildConfig.APPLICATION_ID}"
            )
        }

        // Core Permissions Overview
        item {
            GlassCard {
                Text("Status Jembatan & Izin", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = if (shizukuStatus.isOperational) "Shizuku OK" else "Shizuku OFF",
                        accent = if (shizukuStatus.isOperational) GlacialMint else AmberHeat
                    )
                    StatusPill(
                        label = if (hasOverlayPerm) "Overlay OK" else "Overlay OFF",
                        accent = if (hasOverlayPerm) GlacialMint else AmberHeat
                    )
                    StatusPill(
                        label = if (hasUsagePerm) "Usage OK" else "Usage OFF",
                        accent = if (hasUsagePerm) GlacialMint else AmberHeat
                    )
                }
            }
        }

        item {
            SystemMenuCard(
                title = "Shizuku Bridge & AIDL Diagnostics",
                subtitle = shizukuStatus.detailMessage,
                icon = Icons.Filled.Shield,
                accent = if (shizukuStatus.isOperational) GlacialMint else AmberHeat,
                onClick = { onOpenSubScreen(SubScreen.ShizukuBridgeGuide) },
                testTag = "system_menu_shizuku"
            )
        }
        item {
            SystemMenuCard(
                title = "Protected Apps Whitelist",
                subtitle = "$protectedCount aplikasi inti & pilihan pengguna dilindungi",
                icon = Icons.Filled.Security,
                accent = ElectricCyan,
                onClick = { onOpenSubScreen(SubScreen.ProtectedAppsManager) },
                testTag = "system_menu_protected"
            )
        }
        item {
            SystemMenuCard(
                title = "Frozen Apps Manager",
                subtitle = "$frozenCount aplikasi dibekukan sementara (pm disable-user)",
                icon = Icons.Filled.AcUnit,
                accent = ElectricCyan,
                onClick = { onOpenSubScreen(SubScreen.FrozenAppsManager) },
                testTag = "system_menu_frozen"
            )
        }
        item {
            SystemMenuCard(
                title = "System Restore Snapshots",
                subtitle = "$activeSnapshotCount perubahan aktif siap dikembalikan",
                icon = Icons.Filled.Restore,
                accent = if (activeSnapshotCount > 0) AmberHeat else GlacialMint,
                onClick = { onOpenSubScreen(SubScreen.RestoreSnapshots) },
                testTag = "system_menu_snapshots"
            )
        }
        item {
            SystemMenuCard(
                title = "Overlay Cockpit & AFK OLED",
                subtitle = "Edge Sidebar, anti burn-in 15s, Crosshair reticle",
                icon = Icons.Filled.Layers,
                accent = ElectricCyan,
                onClick = { onOpenSubScreen(SubScreen.OverlayCockpitSettings) },
                testTag = "system_menu_overlay"
            )
        }
        item {
            SystemMenuCard(
                title = "Thermal & Charging Heat Guard",
                subtitle = "Batas suhu baterai, tegangan & zona termal real",
                icon = Icons.Filled.Thermostat,
                accent = AmberHeat,
                onClick = { onOpenSubScreen(SubScreen.ThermalAndBatteryGuard) },
                testTag = "system_menu_thermal"
            )
        }
        item {
            SystemMenuCard(
                title = "QuickShell Terminal",
                subtitle = "Eksekusi perintah Shizuku langsung (riwayat dibatasi saat RAM tinggi)",
                icon = Icons.Filled.Terminal,
                accent = ElectricCyan,
                onClick = { onOpenSubScreen(SubScreen.QuickShellConsole) },
                testTag = "system_menu_quickshell"
            )
        }
        item {
            SystemMenuCard(
                title = "Update GitHub & Backup Profil",
                subtitle = "Cek rilis zmrlvzrust/RielzGameBoost & ekspor/impor JSON",
                icon = Icons.Filled.CloudDownload,
                accent = GlacialMint,
                onClick = { onOpenSubScreen(SubScreen.UpdateAndBackup) },
                testTag = "system_menu_update"
            )
        }
    }
}

@Composable
private fun SystemMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    GlassCard(
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Buka", tint = TextMuted)
        }
    }
}
