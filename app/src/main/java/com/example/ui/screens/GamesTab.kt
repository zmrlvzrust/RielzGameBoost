package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.GameProfileEntity
import com.example.data.model.InstalledAppInfo
import com.example.ui.components.GlassCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacialMint
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianAbyss
import com.example.ui.theme.OceanElevated
import com.example.ui.theme.OceanSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GamesTab(
    profiles: List<GameProfileEntity>,
    installedApps: List<InstalledAppInfo>,
    onRefreshApps: () -> Unit,
    onAddProfile: (InstalledAppInfo) -> Unit,
    onLaunchGame: (GameProfileEntity) -> Unit,
    onOpenProfileDetail: (String) -> Unit,
    contentPadding: PaddingValues
) {
    var query by remember { mutableStateOf("") }
    var showAddPicker by remember { mutableStateOf(false) }

    val registeredPkgs = remember(profiles) { profiles.map { it.packageName }.toSet() }
    val filteredProfiles = remember(profiles, query) {
        if (query.isBlank()) profiles
        else profiles.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }
    val candidateApps = remember(installedApps, registeredPkgs, query) {
        installedApps.filter { it.packageName !in registeredPkgs }.filter {
            query.isBlank() || it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("games_tab_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Game Library",
                subtitle = "Auto-detect & auto-apply profil saat game dibuka",
                trailing = {
                    Button(
                        onClick = {
                            if (!showAddPicker && installedApps.isEmpty()) onRefreshApps()
                            showAddPicker = !showAddPicker
                        },
                        modifier = Modifier.height(48.dp).testTag("games_add_toggle_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricCyan,
                            contentColor = ObsidianAbyss
                        )
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (showAddPicker) "Tutup" else "Tambah")
                    }
                }
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari game atau package...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("games_search_input")
            )
        }

        if (showAddPicker) {
            item {
                Text(
                    text = "Pilih Aplikasi Terpasang (${candidateApps.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = ElectricCyan
                )
            }
            if (candidateApps.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "Daftar aplikasi kosong atau sedang dimuat. Ketuk Tambah/Muat Ulang untuk menyegarkan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(candidateApps.take(40), key = { "cand_${it.packageName}" }) { app ->
                    GlassCard(
                        containerColor = OceanSurface,
                        onClick = {
                            onAddProfile(app)
                            showAddPicker = false
                        },
                        modifier = Modifier.testTag("candidate_app_${app.packageName}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(app.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (app.isGameCategory) {
                                        StatusPill(label = "GAME", accent = GlacialMint, showDot = false)
                                    }
                                }
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Icon(Icons.Filled.Add, contentDescription = "Tambah ke profil", tint = ElectricCyan)
                        }
                    }
                }
            }
        }

        if (filteredProfiles.isEmpty() && !showAddPicker) {
            item {
                GlassCard(containerColor = OceanSurface) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(OceanElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(28.dp))
                        }
                        Text("Belum Ada Profil Game", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            text = "Tambahkan game asli yang terpasang di HP kamu untuk mengaktifkan Auto-Detect, Deep Safe Purge otomatis, dan Post-Match Report.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(filteredProfiles, key = { it.packageName }) { profile ->
                val presetAccent = when (profile.preset) {
                    "EXTREME" -> NeonMagenta
                    "COMPETITIVE" -> AmberHeat
                    "ECO" -> GlacialMint
                    else -> ElectricCyan
                }
                val dsLabel = if (profile.downscaleFactor < 0.99f) " • DS ${String.format("%.2fx", profile.downscaleFactor)}" else ""
                GlassCard(
                    onClick = { onOpenProfileDetail(profile.packageName) },
                    glowAccent = if (profile.preset == "EXTREME") NeonMagenta else null,
                    modifier = Modifier.testTag("game_profile_card_${profile.packageName}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(profile.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                StatusPill(label = profile.preset, accent = presetAccent, showDot = false)
                            }
                            Text(profile.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = "${profile.targetRefreshHz}Hz • ${profile.gameModeOverride}$dsLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onOpenProfileDetail(profile.packageName) },
                                modifier = Modifier.testTag("edit_profile_${profile.packageName}")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Atur Profil", tint = TextSecondary)
                            }
                            IconButton(
                                onClick = { onLaunchGame(profile) },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(ElectricCyan)
                                    .testTag("launch_game_${profile.packageName}")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Buka & Boost", tint = ObsidianAbyss)
                            }
                        }
                    }
                }
            }
        }
    }
}
