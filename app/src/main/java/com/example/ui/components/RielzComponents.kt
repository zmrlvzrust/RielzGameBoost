package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.navigation.MainTab
import com.example.ui.theme.AmberHeat
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacialMint
import com.example.ui.theme.ObsidianAbyss
import com.example.ui.theme.OceanElevated
import com.example.ui.theme.OceanGlass
import com.example.ui.theme.OceanGlassBorder
import com.example.ui.theme.OceanMidnight
import com.example.ui.theme.SubtleHairline
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Clean matte charcoal backdrop — zero grid lines, zero pulsing glow circles, zero wasted GPU work.
 */
@Composable
fun ObsidianBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianAbyss)
    ) {
        content()
    }
}

/**
 * Matte graphite hardware card with a crisp single-tone hairline border.
 * When [glowAccent] is provided, displays a restrained tinted border instead of rainbow gradients.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    borderColor: Color = OceanGlassBorder,
    containerColor: Color = OceanGlass,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    glowAccent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val effectiveBorder = glowAccent?.copy(alpha = 0.65f) ?: borderColor

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, effectiveBorder),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun StatusPill(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = true
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(accent.copy(alpha = 0.12f))
            .border(0.8.dp, accent.copy(alpha = 0.35f), shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SubScreenTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("subscreen_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Kembali",
                    tint = TextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
        HorizontalDivider(color = SubtleHairline, thickness = 1.dp)
    }
}

/**
 * Clean single-tone hardware FPS & RAM dial gauge (no rainbow sweep gradients).
 */
@Composable
fun FpsArcGauge(
    fpsValue: Float?,
    sourceTag: String,
    ramPercent: Int,
    modifier: Modifier = Modifier
) {
    val sweepFraction = ((fpsValue ?: 0f) / 120f).coerceIn(0f, 1f)
    val arcColor = when {
        fpsValue == null -> TextMuted
        fpsValue >= 55f -> GlacialMint
        fpsValue >= 38f -> ElectricCyan
        fpsValue >= 28f -> AmberHeat
        else -> CrimsonAlert
    }

    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 8.dp.toPx()
            val inset = strokeWidth / 2f + 10.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)

            // Minimal subtle instrument ticks
            val tickOuter = size.minDimension / 2f - 2.dp.toPx()
            val tickInner = tickOuter - 4.dp.toPx()
            val totalTicks = 20
            for (i in 0..totalTicks) {
                val angleDeg = 140f + (260f / totalTicks) * i
                val rad = angleDeg * (PI / 180.0)
                val sx = center.x + (tickInner * cos(rad)).toFloat()
                val sy = center.y + (tickInner * sin(rad)).toFloat()
                val ex = center.x + (tickOuter * cos(rad)).toFloat()
                val ey = center.y + (tickOuter * sin(rad)).toFloat()
                val active = fpsValue != null && (i.toFloat() / totalTicks) <= sweepFraction
                drawLine(
                    color = if (active) arcColor.copy(alpha = 0.8f) else Color(0xFF263040),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = if (i % 5 == 0) 2.5f else 1.5f,
                    cap = StrokeCap.Round
                )
            }

            // Outer track
            drawArc(
                color = Color(0xFF222A37),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active FPS arc (single clean status color)
            if (fpsValue != null && sweepFraction > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = 140f,
                    sweepAngle = 260f * sweepFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Inner subtle RAM ring
            val innerInset = inset + 12.dp.toPx()
            val innerSize = Size(size.width - innerInset * 2, size.height - innerInset * 2)
            val ramColor = when {
                ramPercent >= 85 -> CrimsonAlert
                ramPercent >= 75 -> AmberHeat
                else -> ElectricCyan
            }
            drawArc(
                color = Color(0xFF1E2531),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = innerSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = ramColor,
                startAngle = 140f,
                sweepAngle = 260f * (ramPercent / 100f).coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = innerSize,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = fpsValue?.let { String.format("%.0f", it) } ?: "N/A",
                style = MaterialTheme.typography.displayMedium,
                color = if (fpsValue != null) TextPrimary else TextSecondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "FPS",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            StatusPill(
                label = sourceTag,
                accent = if (fpsValue != null) arcColor else TextSecondary,
                showDot = fpsValue != null
            )
        }
    }
}

@Composable
fun TelemetrySparklineChart(
    values: List<Float>,
    maxValue: Float,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxWidth().height(90.dp)) {
        if (values.isEmpty()) return@Canvas
        val w = size.width
        val h = size.height
        val safeMax = maxValue.coerceAtLeast(1f)

        for (i in 0..2) {
            val y = h * (i / 2f)
            drawLine(
                color = SubtleHairline,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1f
            )
        }

        if (values.size == 1) {
            val y = h - (values.first() / safeMax).coerceIn(0f, 1f) * h
            drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(w / 2f, y))
            return@Canvas
        }

        val stepX = w / (values.size - 1)
        val path = Path()
        val fillPath = Path()
        values.forEachIndexed { idx, v ->
            val x = idx * stepX
            val y = h - (v / safeMax).coerceIn(0f, 1f) * (h - 10f) - 5f
            if (idx == 0) {
                path.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                path.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((values.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent)
            )
        )
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Clean docked bottom navigation bar with subtle top divider and crisp active indicator.
 */
@Composable
fun GlassBottomDock(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = OceanMidnight,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = OceanGlassBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val icon = tabIcon(tab, isSelected)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp)
                            .testTag("nav_tab_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(20.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (isSelected) ElectricCyan else Color.Transparent)
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (isSelected) ElectricCyan else TextMuted,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) TextPrimary else TextMuted,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

fun tabIcon(tab: MainTab, selected: Boolean): ImageVector = when (tab) {
    MainTab.COCKPIT -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
    MainTab.GAMES -> if (selected) Icons.Filled.SportsEsports else Icons.Outlined.SportsEsports
    MainTab.BOOST -> if (selected) Icons.Filled.Bolt else Icons.Outlined.Bolt
    MainTab.MONITOR -> if (selected) Icons.Filled.Insights else Icons.Outlined.Insights
    MainTab.SYSTEM -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
