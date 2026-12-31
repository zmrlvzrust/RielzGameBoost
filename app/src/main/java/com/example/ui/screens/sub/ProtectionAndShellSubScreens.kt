package com.example.ui.screens.sub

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.data.local.FrozenAppEntity
import com.example.data.local.ProtectedAppEntity
import com.example.data.local.RestoreSnapshotEntity
import com.example.data.model.InstalledAppInfo
import com.example.data.model.QuickShellEntry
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

@Composable
fun ProtectedAppsManagerScreen(
    protectedApps: List<ProtectedAppEntity>,
    installedApps: List<InstalledAppInfo>,
    onAddProtected: (InstalledAppInfo) -> Unit,
    onRemoveProtected: (String) -> Unit,
    onBack: () -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val protectedPkgs = remember(protectedApps) { protectedApps.map { it.packageName }.toSet() }
    val candidates = remember(installedApps, protectedPkgs) {
        installedApps.filter { it.packageName !in protectedPkgs }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Protected Apps",
            subtitle = "${protectedApps.size} paket dilindungi",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showPicker = !showPicker },
                    modifier = Modifier.testTag("protected_add_toggle")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Tambah Aplikasi Lindung", tint = ElectricCyan)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showPicker) {
                item {
                    Text("Pilih Aplikasi untuk Dilindungi", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                }
                items(candidates.take(30), key = { "p_cand_${it.packageName}" }) { app ->
                    GlassCard(
                        containerColor = OceanSurface,
                        onClick = {
                            onAddProtected(app)
                            showPicker = false
                        },
                        modifier = Modifier.testTag("protect_pick_${app.packageName}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan)
                        }
                    }
                }
            }

            items(protectedApps, key = { it.packageName }) { item ->
                GlassCard(modifier = Modifier.testTag("protected_row_${item.packageName}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(item.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (item.isSystemLocked) {
                                    StatusPill(label = "INTI", accent = GlacialMint, showDot = false)
                                }
                            }
                            Text(item.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.reason, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        if (item.isSystemLocked) {
                            Icon(Icons.Filled.Lock, contentDescription = "Terkunci sistem", tint = GlacialMint)
                        } else {
                            IconButton(
                                onClick = { onRemoveProtected(item.packageName) },
                                modifier = Modifier.testTag("protected_delete_${item.packageName}")
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Hapus", tint = CrimsonAlert)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FrozenAppsManagerScreen(
    frozenApps: List<FrozenAppEntity>,
    installedApps: List<InstalledAppInfo>,
    isShizukuReady: Boolean,
    onFreeze: (InstalledAppInfo) -> Unit,
    onUnfreeze: (FrozenAppEntity) -> Unit,
    onBack: () -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    val frozenPkgs = remember(frozenApps) { frozenApps.map { it.packageName }.toSet() }
    val userCandidates = remember(installedApps, frozenPkgs) {
        installedApps.filter { !it.isSystemApp && it.packageName !in frozenPkgs }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Frozen Apps",
            subtitle = if (isShizukuReady) "${frozenApps.size} dibekukan" else "NO_SHIZUKU",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showPicker = !showPicker },
                    modifier = Modifier.testTag("frozen_add_toggle")
                ) {
                    Icon(Icons.Filled.AcUnit, contentDescription = "Bekukan Aplikasi", tint = ElectricCyan)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isShizukuReady) {
                item {
                    GlassCard(borderColor = AmberHeat, containerColor = OceanElevated) {
                        Text(
                            text = "Membekukan (pm disable-user) & mengaktifkan ulang aplikasi membutuhkan Shizuku AIDL aktif.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberHeat
                        )
                    }
                }
            }
            if (showPicker) {
                item {
                    Text("Pilih Aplikasi Non-Sistem untuk Freeze", style = MaterialTheme.typography.titleSmall, color = ElectricCyan)
                }
                items(userCandidates.take(30), key = { "f_cand_${it.packageName}" }) { app ->
                    GlassCard(
                        containerColor = OceanSurface,
                        onClick = {
                            onFreeze(app)
                            showPicker = false
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            StatusPill(label = "FREEZE", accent = ElectricCyan, showDot = false)
                        }
                    }
                }
            }
            if (frozenApps.isEmpty() && !showPicker) {
                item {
                    GlassCard {
                        Text(
                            text = "Tidak ada aplikasi yang sedang dibekukan. Semua aplikasi yang dibekukan tercatat di restore_snapshots agar bisa dipulihkan 1-klik.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(frozenApps, key = { it.packageName }) { item ->
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.label, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(item.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            OutlinedButton(
                                onClick = { onUnfreeze(item) },
                                modifier = Modifier.height(48.dp).testTag("unfreeze_${item.packageName}"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Unfreeze")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RestoreSnapshotsScreen(
    snapshots: List<RestoreSnapshotEntity>,
    onRestoreOne: (String) -> Unit,
    onRestoreAll: () -> Unit,
    onClearRestored: () -> Unit,
    onBack: () -> Unit
) {
    val activeCount = snapshots.count { !it.isRestored }
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Restore Snapshots",
            subtitle = "$activeCount aktif • ${snapshots.size} total",
            onBack = onBack
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onRestoreAll,
                        enabled = activeCount > 0,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("snapshots_restore_all_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberHeat, contentColor = ObsidianAbyss)
                    ) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pulihkan Semua", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onClearRestored,
                        modifier = Modifier.height(48.dp).testTag("snapshots_clear_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Bersihkan")
                    }
                }
            }
            if (snapshots.isEmpty()) {
                item {
                    GlassCard {
                        Text(
                            text = "Belum ada snapshot. Setiap tweak sistem atau freeze aplikasi otomatis menyimpan nilai asli ke sini sebelum berubah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            } else {
                items(snapshots, key = { it.snapshotKey }) { snap ->
                    GlassCard(
                        borderColor = if (snap.isRestored) OceanSurface else AmberHeat.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(snap.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    StatusPill(
                                        label = if (snap.isRestored) "PULIH" else snap.category,
                                        accent = if (snap.isRestored) GlacialMint else AmberHeat,
                                        showDot = false
                                    )
                                }
                                Text("Asli: ${snap.originalValue}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text("Diterapkan: ${snap.appliedValue}", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            }
                            if (!snap.isRestored) {
                                OutlinedButton(
                                    onClick = { onRestoreOne(snap.snapshotKey) },
                                    modifier = Modifier.height(48.dp).testTag("restore_one_${snap.snapshotKey}"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickShellConsoleScreen(
    entries: List<QuickShellEntry>,
    isSuperLowRam: Boolean,
    onExecute: (String) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    var command by remember { mutableStateOf("") }
    val presets = listOf(
        "getprop ro.build.version.release",
        "dumpsys battery | head -n 12",
        "free -m",
        "wm size"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "QuickShell Terminal",
            subtitle = if (isSuperLowRam) "Riwayat dibatasi max 8 (Super Hemat RAM)" else "Shizuku AIDL Shell",
            onBack = onBack,
            trailing = {
                IconButton(onClick = onClear, modifier = Modifier.testTag("quickshell_clear_btn")) {
                    Icon(Icons.Filled.Delete, contentDescription = "Bersihkan Riwayat", tint = TextSecondary)
                }
            }
        )
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.take(2).forEach { cmd ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(OceanElevated)
                                .clickable { onExecute(cmd) }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(cmd, style = MaterialTheme.typography.labelSmall, color = ElectricCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.drop(2).forEach { cmd ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(OceanElevated)
                                .clickable { onExecute(cmd) }
                                .padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(cmd, style = MaterialTheme.typography.labelSmall, color = ElectricCyan, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            if (entries.isEmpty()) {
                item {
                    GlassCard {
                        Text("Ketik perintah shell aman untuk dieksekusi lewat ArielUserService (Shizuku).", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            } else {
                items(entries.reversed(), key = { it.id }) { e ->
                    GlassCard(
                        containerColor = OceanSurface,
                        borderColor = if (e.isError) CrimsonAlert.copy(alpha = 0.5f) else OceanElevated
                    ) {
                        Text("$ ${e.command}", style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = e.output,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (e.isError) CrimsonAlert else TextPrimary
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text("Masukkan perintah shell...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("quickshell_input")
            )
            Button(
                onClick = {
                    if (command.isNotBlank()) {
                        onExecute(command)
                        command = ""
                    }
                },
                modifier = Modifier.height(52.dp).testTag("quickshell_send_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Jalankan")
            }
        }
    }
}
