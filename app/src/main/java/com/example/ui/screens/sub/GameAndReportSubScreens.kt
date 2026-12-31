package com.example.ui.screens.sub

import android.content.Intent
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.GameProfileEntity
import com.example.data.local.GamingSessionEntity
import com.example.data.model.PurgeReport
import com.example.ui.components.GlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SubScreenTopBar
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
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
fun GameProfileDetailScreen(
    profile: GameProfileEntity?,
    compilingPackage: String?,
    onSave: (GameProfileEntity) -> Unit,
    onDelete: (String) -> Unit,
    onLaunch: (GameProfileEntity) -> Unit,
    onCompile: (GameProfileEntity, String) -> Unit,
    onBack: () -> Unit
) {
    if (profile == null) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenTopBar(title = "Profil Game", onBack = onBack)
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Profil tidak ditemukan.", color = TextSecondary)
            }
        }
        return
    }

    var preset by remember(profile.packageName) { mutableStateOf(profile.preset) }
    var refreshHz by remember(profile.packageName) { mutableIntStateOf(profile.targetRefreshHz) }
    var animScale by remember(profile.packageName) { mutableFloatStateOf(profile.animationScaleOverride) }
    var downscale by remember(profile.packageName) { mutableFloatStateOf(profile.downscaleFactor) }
    var gameMode by remember(profile.packageName) { mutableStateOf(profile.gameModeOverride) }
    var lockMinHz by remember(profile.packageName) { mutableStateOf(profile.lockMinRefreshRate) }
    var autoBoost by remember(profile.packageName) { mutableStateOf(profile.autoBoost) }
    var autoPurge by remember(profile.packageName) { mutableStateOf(profile.autoPurgeOnLaunch) }
    var autoDim by remember(profile.packageName) { mutableStateOf(profile.autoDimOnAfk) }
    var notes by remember(profile.packageName) { mutableStateOf(profile.customNotes) }
    val isCompiling = compilingPackage == profile.packageName

    val updatedProfile = profile.copy(
        preset = preset,
        targetRefreshHz = refreshHz,
        animationScaleOverride = animScale,
        downscaleFactor = downscale,
        gameModeOverride = gameMode,
        lockMinRefreshRate = lockMinHz,
        autoBoost = autoBoost,
        autoPurgeOnLaunch = autoPurge,
        autoDimOnAfk = autoDim,
        customNotes = notes
    )

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = profile.label,
            subtitle = profile.packageName,
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = {
                        onDelete(profile.packageName)
                        onBack()
                    },
                    modifier = Modifier.testTag("profile_delete_btn")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Hapus Profil", tint = CrimsonAlert)
                }
            }
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(glowAccent = if (preset == "EXTREME") NeonMagenta else ElectricCyan) {
                    Text("PRESET PERFORMA", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("ECO", "BALANCED", "COMPETITIVE", "EXTREME").forEach { mode ->
                            val selected = preset == mode
                            val accent = when (mode) {
                                "EXTREME" -> NeonMagenta
                                "COMPETITIVE" -> AmberHeat
                                "ECO" -> GlacialMint
                                else -> ElectricCyan
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else OceanSurface)
                                    .clickable {
                                        preset = mode
                                        when (mode) {
                                            "ECO" -> { refreshHz = 60; animScale = 0.5f; downscale = 0.85f; gameMode = "BATTERY"; lockMinHz = false }
                                            "BALANCED" -> { refreshHz = 90; animScale = 0.5f; downscale = 1.0f; gameMode = "STANDARD"; lockMinHz = true }
                                            "COMPETITIVE" -> { refreshHz = 120; animScale = 0.25f; downscale = 0.9f; gameMode = "PERFORMANCE"; lockMinHz = true }
                                            "EXTREME" -> { refreshHz = 60; animScale = 0.0f; downscale = 0.75f; gameMode = "PERFORMANCE"; lockMinHz = true }
                                        }
                                    }
                                    .testTag("preset_$mode"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (mode == "COMPETITIVE") "COMP" else mode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) ObsidianAbyss else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Real Heavy-Game Boost: Android Game Mode Override
            item {
                GlassCard(glowAccent = ElectricCyan) {
                    Text("ANDROID GAME MODE (CMD GAME)", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
                    Text(
                        text = "Android 12+ via Shizuku — memberi sinyal performa resmi ke GameManager OS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("NONE", "STANDARD", "PERFORMANCE", "BATTERY").forEach { gm ->
                            val selected = gameMode == gm
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) ElectricCyan else OceanSurface)
                                    .clickable { gameMode = gm }
                                    .testTag("gamemode_$gm"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (gm == "PERFORMANCE") "PERF" else if (gm == "STANDARD") "STD" else gm,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) ObsidianAbyss else TextSecondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Real Heavy-Game Boost: Per-Game GPU Resolution Downscale
            item {
                GlassCard(glowAccent = NeonMagenta) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("GPU DOWNSCALE RESOLUSI", style = MaterialTheme.typography.titleMedium, color = NeonMagenta)
                            Text("Efek FPS & suhu paling nyata pada game 3D berat (reversibel).", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        StatusPill(
                            label = if (downscale >= 0.99f) "NATIVE" else String.format("%.2fx", downscale),
                            accent = if (downscale < 0.99f) NeonMagenta else TextSecondary,
                            showDot = false
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1.0f to "1.0x", 0.9f to "0.9x", 0.85f to "0.85x", 0.75f to "0.75x", 0.65f to "0.65x").forEach { (valRatio, lbl) ->
                            val active = kotlin.math.abs(downscale - valRatio) < 0.02f
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) NeonMagenta else OceanSurface)
                                    .clickable { downscale = valRatio }
                                    .testTag("downscale_$lbl"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = if (active) ObsidianAbyss else TextSecondary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Real Heavy-Game Boost: ART Pre-Compile
            item {
                GlassCard {
                    Text("ART PRE-COMPILE (ANTI STUTTER)", style = MaterialTheme.typography.titleMedium, color = GlacialMint)
                    Text(
                        text = "Kompilasi bytecode game lewat Shizuku untuk menekan micro-stutter saat loading & transisi berat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    if (profile.lastCompiledAt > 0L) {
                        Spacer(modifier = Modifier.height(4.dp))
                        StatusPill(label = "PERNAH DIKOMPILASI", accent = GlacialMint)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCompile(updatedProfile, "speed-profile") },
                            enabled = !isCompiling,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("compile_speed_profile_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isCompiling) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = ElectricCyan)
                            } else {
                                Text("Speed-Profile")
                            }
                        }
                        Button(
                            onClick = { onCompile(updatedProfile, "speed") },
                            enabled = !isCompiling,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("compile_speed_full_btn"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GlacialMint, contentColor = ObsidianAbyss)
                        ) {
                            Text(if (isCompiling) "Proses..." else "Speed Penuh", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text("Target Refresh Rate: ${refreshHz}Hz", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(60, 90, 120, 144).forEach { hz ->
                            val active = refreshHz == hz
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) OceanElevated else OceanSurface)
                                    .clickable { refreshHz = hz }
                                    .testTag("hz_$hz"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("${hz}Hz", color = if (active) ElectricCyan else TextSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow("Kunci Min Refresh Rate", "Samakan min_refresh_rate agar frame pacing stabil", lockMinHz) { lockMinHz = it }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Skala Animasi Sistem: ${String.format("%.2fx", animScale)}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Slider(
                        value = animScale,
                        onValueChange = { animScale = (it * 4).toInt() / 4f },
                        valueRange = 0f..1f,
                        steps = 3
                    )
                }
            }

            item {
                GlassCard {
                    ToggleRow("Auto-Boost saat Game Dibuka", "Snapshot otomatis disimpan sebelum tweak aktif", autoBoost) { autoBoost = it }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow("Auto Deep Safe RAM Purge", "Bersihkan background app aman sebelum main", autoPurge) { autoPurge = it }
                    Spacer(modifier = Modifier.height(8.dp))
                    ToggleRow("Rekomendasikan AFK Dim", "Tandai game ini cocok untuk mode layar gelap OLED", autoDim) { autoDim = it }
                }
            }

            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Profil (Opsional)") },
                    modifier = Modifier.fillMaxWidth().testTag("profile_notes_input"),
                    shape = RoundedCornerShape(16.dp)
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSave(updatedProfile) },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("profile_save_btn"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan")
                    }
                    Button(
                        onClick = {
                            onSave(updatedProfile)
                            onLaunch(updatedProfile)
                        },
                        modifier = Modifier.weight(1f).height(50.dp).testTag("profile_launch_btn"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Boost & Main", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun RamPurgeResultScreen(
    report: PurgeReport?,
    onRunAgain: () -> Unit,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Detail RAM Purge",
            subtitle = report?.methodUsed ?: "BELUM ADA DATA",
            onBack = onBack
        )
        if (report == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Belum ada laporan purge.", color = TextSecondary)
            }
            return
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(
                    borderColor = if (report.isAborted) CrimsonAlert else GlacialMint,
                    containerColor = if (report.isAborted) CrimsonContainer else OceanElevated
                ) {
                    Text(
                        text = if (report.isAborted) "DIBATALKAN DEMI KEAMANAN" else "DEEP SAFE PURGE SELESAI",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (report.isAborted) CrimsonAlert else GlacialMint
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (report.isAborted) {
                            report.abortReason ?: "Foreground tidak terverifikasi"
                        } else {
                            "+${report.freedMb} MB RAM dibebaskan (${report.ramBeforeMb} MB → ${report.ramAfterMb} MB)"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Foreground: ${report.verifiedForegroundPkg ?: "UNVERIFIED"} (${report.foregroundDetectionMethod})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                Button(
                    onClick = onRunAgain,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("purge_result_rerun_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = ObsidianAbyss)
                ) {
                    Text("Jalankan Ulang Deep Safe Purge", fontWeight = FontWeight.Bold)
                }
            }

            if (!report.isAborted) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            label = if (report.killedCachedProcesses) "KILL-ALL: OK" else "KILL-ALL: SKIP",
                            accent = if (report.killedCachedProcesses) GlacialMint else TextMuted
                        )
                        StatusPill(
                            label = if (report.trimmedAppCaches) "TRIM CACHE: OK" else "TRIM CACHE: SKIP",
                            accent = if (report.trimmedAppCaches) ElectricCyan else TextMuted
                        )
                    }
                }
                if (report.restrictedPackages.isNotEmpty()) {
                    item {
                        GlassCard(borderColor = NeonMagenta, containerColor = OceanSurface, contentPadding = 12.dp) {
                            Text(
                                text = "Anti Auto-Restart Aktif (${report.restrictedPackages.size} app)",
                                style = MaterialTheme.typography.labelMedium,
                                color = NeonMagenta,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "RUN_ANY_IN_BACKGROUND=ignore & standby-bucket=restricted. Otomatis dipulihkan saat keluar game atau lewat Restore Darurat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            if (report.topMemoryConsumers.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Pemakan RAM Terbesar (Real PSS)",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmberHeat,
                            modifier = Modifier.testTag("purge_top_consumers_header")
                        )
                        Text(
                            text = "Pengukuran langsung dumpsys meminfo sebelum purge (non-sistem & di luar whitelist).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    }
                }
                items(report.topMemoryConsumers, key = { "pss_${it.packageName}" }) { consumer ->
                    GlassCard(
                        containerColor = OceanSurface,
                        borderColor = AmberHeat.copy(alpha = 0.35f),
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = consumer.packageName,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(
                                label = "${consumer.pssMb} MB",
                                accent = if (consumer.pssMb >= 250L) CrimsonAlert else AmberHeat,
                                showDot = false
                            )
                        }
                    }
                }
            }

            item {
                Text("Aplikasi Dihentikan (${report.stoppedPackages.size})", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            items(report.stoppedPackages, key = { "stop_$it" }) { pkg ->
                GlassCard(containerColor = OceanSurface, contentPadding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(pkg, style = MaterialTheme.typography.labelMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        if (pkg in report.restrictedPackages) {
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(label = "RESTRICTED", accent = NeonMagenta, showDot = false)
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Dilindungi Whitelist (${report.skippedWhitelisted.size})", style = MaterialTheme.typography.titleMedium, color = GlacialMint)
                    Text(
                        text = "Termasuk sistem inti/updated, RielzGameBoost, game target, keyboard (IME), telepon/SMS, Shizuku, launcher & proses aktif.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }
            items(report.skippedWhitelisted.take(100), key = { "skip_$it" }) { pkg ->
                GlassCard(containerColor = OceanSurface, borderColor = GlacialMint.copy(alpha = 0.25f), contentPadding = 10.dp) {
                    Text(pkg, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun SessionPostMatchReportScreen(
    session: GamingSessionEntity?,
    buildCsv: (GamingSessionEntity) -> String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(
            title = "Post-Match Report",
            subtitle = session?.gameLabel ?: "N/A",
            onBack = onBack,
            trailing = {
                if (session != null) {
                    IconButton(
                        onClick = {
                            val csv = buildCsv(session)
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "RielzGameBoost Report - ${session.gameLabel}")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Bagikan Laporan CSV"))
                        },
                        modifier = Modifier.testTag("report_share_csv_btn")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Ekspor CSV", tint = ElectricCyan)
                    }
                }
            }
        )
        if (session == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Data sesi tidak ditemukan.", color = TextSecondary)
            }
            return
        }
        val durationSec = ((session.endedAt - session.startedAt) / 1000L).coerceAtLeast(1L)
        val delta = session.fpsDeltaFromPrev
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                GlassCard(borderColor = ElectricCyan, containerColor = OceanElevated) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("RATA-RATA FPS REAL", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                            Text(
                                text = session.avgFps?.let { String.format("%.1f", it) } ?: "N/A",
                                style = MaterialTheme.typography.displayLarge,
                                color = TextPrimary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(label = session.telemetrySource, accent = if (session.avgFps != null) GlacialMint else AmberHeat)
                            if (delta != null) {
                                val sign = if (delta >= 0f) "+" else ""
                                StatusPill(
                                    label = "$sign${String.format("%.1f", delta)} vs sebelumnya",
                                    accent = if (delta >= 0f) GlacialMint else CrimsonAlert
                                )
                            }
                        }
                    }
                }
            }

            item {
                GlassCard {
                    ReportMetricRow("1% Low FPS", session.onePercentLowFps?.let { String.format("%.1f FPS", it) } ?: "N/A")
                    ReportMetricRow("Avg Frame Time", session.avgFrameTimeMs?.let { String.format("%.2f ms", it) } ?: "N/A")
                    ReportMetricRow("Jank %", session.jankPercent?.let { String.format("%.2f%%", it) } ?: "N/A")
                    ReportMetricRow("Durasi Sesi", "${durationSec / 60}m ${durationSec % 60}d")
                    ReportMetricRow("Suhu Awal → Puncak", "${session.startTempC?.let { String.format("%.1f°C", it) } ?: "N/A"} → ${session.peakTempC?.let { String.format("%.1f°C", it) } ?: "N/A"}")
                    ReportMetricRow("RAM Awal → Minimum", "${session.startRamPercent}% → ${session.minRamPercent}%")
                    ReportMetricRow("App Di-purge Saat Mulai", "${session.purgedCount} aplikasi")
                    ReportMetricRow("Preset Dipakai", session.presetUsed)
                }
            }
        }
    }
}

@Composable
private fun ReportMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
    }
}
