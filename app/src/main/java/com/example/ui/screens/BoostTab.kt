package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.InGameRamGuardMode
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.local.TweakStateEntity
import com.example.data.model.ShizukuStatus
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.navigation.SubScreen
import com.example.ui.theme.AmberHeat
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
fun BoostTab(
    tweaks: List<TweakStateEntity>,
    activeSnapshots: List<RestoreSnapshotEntity>,
    shizukuStatus: ShizukuStatus,
    isPurging: Boolean,
    inGameRamGuardMode: String,
    onSelectRamGuardMode: (String) -> Unit,
    onToggleTweak: (TweakStateEntity, Boolean) -> Unit,
    onRunPurge: () -> Unit,
    onEmergencyRestore: () -> Unit,
    onOpenSubScreen: (SubScreen) -> Unit,
    contentPadding: PaddingValues
) {
    val grouped = tweaks.groupBy { it.category }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("boost_tab_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Boost Engine",
                subtitle = "Semua tweak sistem wajib menyimpan restore_snapshots"
            )
        }

        if (!shizukuStatus.isOperational) {
            item {
                GlassCard(
                    borderColor = AmberHeat.copy(alpha = 0.6f),
                    containerColor = OceanElevated,
                    onClick = { onOpenSubScreen(SubScreen.ShizukuBridgeGuide) },
                    modifier = Modifier.testTag("boost_shizuku_notice")
                ) {
                    Text("Shizuku Belum Terhubung (NO_SHIZUKU)", style = MaterialTheme.typography.titleMedium, color = AmberHeat)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tweak sistem lanjutan butuh Shizuku AIDL. Fitur dasar (Volume Media, AFK Layar Gelap, fallback killBackgroundProcesses) tetap aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRunPurge,
                    enabled = !isPurging,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("boost_purge_btn"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
                ) {
                    Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Safe Purge", fontWeight = FontWeight.SemiBold)
                }
                OutlinedButton(
                    onClick = onEmergencyRestore,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("boost_restore_all_btn"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restore (${activeSnapshots.size})")
                }
            }
        }

        // 3-Option In-Game RAM Guard Selector
        item {
            GlassCard(
                cornerRadius = 10.dp,
                borderColor = OceanGlassBorder,
                containerColor = OceanSurface,
                modifier = Modifier.testTag("ram_guard_selector_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "RAM Guard Saat Main Game",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Aksi otomatis jika RAM bertahan tinggi di tengah game (tanpa pm trim-caches agar bebas stutter).",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    RamGuardOptionRow(
                        title = "Ringan Otomatis (am kill-all)",
                        subtitle = "RAM ≥85% (tahan 6 dtk, jeda 75 dtk). Hanya buang proses cached nganggur — paling aman & minim lag.",
                        badge = "DISARANKAN",
                        badgeAccent = GlacialMint,
                        selected = inGameRamGuardMode == InGameRamGuardMode.LIGHT_KILL_ALL,
                        testTag = "ram_guard_option_light",
                        onClick = { onSelectRamGuardMode(InGameRamGuardMode.LIGHT_KILL_ALL) }
                    )

                    RamGuardOptionRow(
                        title = "Sniper Top 3 (>90%)",
                        subtitle = "Saat RAM ≥90% (tahan 8 dtk, jeda 2 mnt, maks 3×/sesi), force-stop maks 3 app non-sistem di luar whitelist & FGS. Risiko: stutter singkat & Discord/musik mati jika belum dikunci.",
                        badge = "AGRESIF",
                        badgeAccent = AmberHeat,
                        selected = inGameRamGuardMode == InGameRamGuardMode.SNIPER_TOP3,
                        testTag = "ram_guard_option_sniper",
                        onClick = { onSelectRamGuardMode(InGameRamGuardMode.SNIPER_TOP3) }
                    )

                    RamGuardOptionRow(
                        title = "Manual / Awal Sesi Saja",
                        subtitle = "Tidak ada kill otomatis di tengah game. Hanya beri peringatan halus jika RAM ≥85% dan kecilkan RAM aplikasi ini sendiri.",
                        badge = "PASIF",
                        badgeAccent = TextSecondary,
                        selected = inGameRamGuardMode == InGameRamGuardMode.MANUAL_ONLY,
                        testTag = "ram_guard_option_manual",
                        onClick = { onSelectRamGuardMode(InGameRamGuardMode.MANUAL_ONLY) }
                    )
                }
            }
        }

        grouped.forEach { (category, list) ->
            item(key = "cat_$category") {
                Text(
                    text = category,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricCyan
                )
            }
            items(list, key = { it.tweakKey }) { tweak ->
                GlassCard(modifier = Modifier.testTag("tweak_card_${tweak.tweakKey}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(tweak.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (tweak.requiresShizuku) {
                                    StatusPill(label = "SHIZUKU", accent = ElectricCyan, showDot = false)
                                } else {
                                    StatusPill(label = "NON-ROOT", accent = GlacialMint, showDot = false)
                                }
                            }
                            Text(tweak.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(
                                text = "Status: ${tweak.currentValue}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tweak.isEnabled) GlacialMint else TextMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = tweak.isEnabled,
                            onCheckedChange = { checked -> onToggleTweak(tweak, checked) },
                            modifier = Modifier.testTag("tweak_switch_${tweak.tweakKey}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RamGuardOptionRow(
    title: String,
    subtitle: String,
    badge: String,
    badgeAccent: Color,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = shape,
        color = if (selected) OceanElevated else ObsidianAbyss,
        border = BorderStroke(1.dp, if (selected) ElectricCyan else OceanGlassBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(18.dp),
                    shape = CircleShape,
                    color = if (selected) ElectricCyan else Color.Transparent,
                    border = BorderStroke(1.5.dp, if (selected) ElectricCyan else TextMuted)
                ) {
                    if (selected) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianAbyss)
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    StatusPill(label = badge, accent = badgeAccent, showDot = false)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
