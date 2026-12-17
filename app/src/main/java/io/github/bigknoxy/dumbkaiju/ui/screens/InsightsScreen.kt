package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.data.DailyUsageReport
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuScreenHeader
import io.github.bigknoxy.dumbkaiju.ui.components.formatDuration
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InsightsScreen(
    usageReport: DailyUsageReport,
    onNavigateHome: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onRefreshUsage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        KaijuScreenHeader(
            title = "TELEMETRY // INSIGHTS",
            onBack = onNavigateHome,
            rightActionLabel = "[SYNC]",
            onRightAction = onRefreshUsage
        )

        if (!usageReport.hasAccess) {
            KaijuPanel(
                accentBorder = true,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "USAGE ACCESS PERMISSION REQUIRED",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.accent
                    )
                    Text(
                        text = "TO TRACK TODAY'S SCREEN TIME AND TOP APPS, AUTHORIZE USAGE ACCESS FOR DUMBKAIJU IN ANDROID SETTINGS.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.primary
                    )
                    Text(
                        text = "SIDELOADED ON ANDROID 13+? IF THE TOGGLE IS GRAYED OUT (\"RESTRICTED SETTING\"), TAP [OPEN APP INFO] BELOW -> TAP ⋮ (TOP-RIGHT) -> \"ALLOW RESTRICTED SETTINGS\", THEN GRANT USAGE ACCESS.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    KaijuButton(
                        label = "[1. OPEN APP INFO (RESTRICTED SETTINGS)]",
                        onClick = onOpenAppDetails,
                        modifier = Modifier.fillMaxWidth()
                    )
                    KaijuButton(
                        label = "[2. GRANT USAGE ACCESS]",
                        onClick = onGrantUsageAccess,
                        filled = true,
                        accent = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    KaijuButton(
                        label = "[RECHECK PERMISSION]",
                        onClick = onRefreshUsage,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KaijuPanel(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "DAILY SCREEN TIME // TODAY",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                        Text(
                            text = formatDuration(usageReport.totalScreenTimeMillis),
                            style = MaterialTheme.typography.displayLarge,
                            color = palette.primary
                        )
                        Text(
                            text = "${usageReport.totalScreenTimeMinutes} TOTAL MINUTES RECORDED",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                    }
                }

                KaijuPanel(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "TOP 5 ACTIVE MODULES",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )

                        if (usageReport.topApps.isEmpty()) {
                            Text(
                                text = "NO FOREGROUND USAGE LOGGED TODAY YET.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted
                            )
                        } else {
                            val totalMillis = usageReport.totalScreenTimeMillis.coerceAtLeast(1L)
                            usageReport.topApps.forEachIndexed { index, app ->
                                val fraction = (app.totalTimeMillis.toFloat() / totalMillis.toFloat())
                                    .coerceIn(0f, 1f)
                                val percent = (fraction * 100f).roundToInt()
                                val bar = buildAsciiBar(fraction = fraction, width = 16)

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${index + 1}. ${app.appLabel.uppercase(Locale.US)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "${formatDuration(app.totalTimeMillis)} ($percent%)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.accent,
                                            modifier = Modifier.padding(start = 8.dp)
                                        )
                                    }
                                    Text(
                                        text = "[$bar]",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = palette.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildAsciiBar(fraction: Float, width: Int): String {
    val filledCount = (fraction * width).roundToInt().coerceIn(0, width)
    val emptyCount = (width - filledCount).coerceAtLeast(0)
    return "█".repeat(filledCount) + "░".repeat(emptyCount)
}
