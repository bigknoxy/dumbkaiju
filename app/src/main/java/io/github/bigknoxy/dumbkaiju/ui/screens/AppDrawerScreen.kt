package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.ui.LauncherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuScreenHeader
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawerScreen(
    uiState: LauncherUiState,
    onNavigateHome: () -> Unit,
    onAppClick: (AppInfo) -> Unit,
    onToggleEssential: (String) -> Unit,
    onToggleRestricted: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    var query by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<AppInfo?>(null) }

    val filteredApps = remember(uiState.installedApps, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            uiState.installedApps
        } else {
            uiState.installedApps.filter {
                it.label.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KaijuScreenHeader(
            title = "ALL APPS",
            onBack = onNavigateHome
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "MODULES: ${filteredApps.size} // HOLD TO TAG [ESS]/[RST]",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
            Text(
                text = "ESS ${uiState.settings.essentialPackages.size}/${LauncherSettings.MAX_ESSENTIAL_SLOTS}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(
                items = filteredApps,
                key = { it.packageName }
            ) { app ->
                val isEssential = app.packageName in uiState.settings.essentialPackages
                val isRestricted = app.packageName in uiState.settings.restrictedPackages

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.surface)
                        .border(
                            width = palette.borderWidthDp.dp,
                            color = if (isRestricted) palette.accent else palette.border
                        )
                        .combinedClickable(
                            onClick = { onAppClick(app) },
                            onLongClick = { actionTarget = app }
                        )
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = app.label.uppercase(Locale.US),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isEssential) FontWeight.Bold else FontWeight.Normal,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        if (isEssential) {
                            Text(
                                text = "[ESS]",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                        }
                        if (isRestricted) {
                            Text(
                                text = "[RST]",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent
                            )
                        }
                    }
                }
            }
        }

        // Bottom Thumb-Reach Search / Filter Bar
        KaijuPanel(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "> FILTER:",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = "FILTER APPS...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.primary),
                        cursorBrush = SolidColor(palette.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    KaijuButton(
                        label = "[CLR]",
                        onClick = { query = "" }
                    )
                }
            }
        }
    }

    actionTarget?.let { target ->
        val isEssential = target.packageName in uiState.settings.essentialPackages
        val isRestricted = target.packageName in uiState.settings.restrictedPackages
        val essentialsFull =
            !isEssential && uiState.settings.essentialPackages.size >= LauncherSettings.MAX_ESSENTIAL_SLOTS

        Dialog(onDismissRequest = { actionTarget = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.background)
                    .border(width = (palette.borderWidthDp + 1f).dp, color = palette.accent)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "MODULE FLAGS // ${target.label.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.accent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = target.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                KaijuButton(
                    label = when {
                        isEssential -> "REMOVE FROM ESSENTIAL [ESS]"
                        essentialsFull -> "ESSENTIAL SLOTS FULL (MAX ${LauncherSettings.MAX_ESSENTIAL_SLOTS})"
                        else -> "PIN TO ESSENTIAL [ESS]"
                    },
                    onClick = {
                        onToggleEssential(target.packageName)
                        actionTarget = null
                    },
                    enabled = !essentialsFull,
                    filled = isEssential,
                    modifier = Modifier.fillMaxWidth()
                )

                KaijuButton(
                    label = if (isRestricted) {
                        "UNMARK RESTRICTED [RST]"
                    } else {
                        "MARK RESTRICTED [RST]"
                    },
                    onClick = {
                        onToggleRestricted(target.packageName)
                        actionTarget = null
                    },
                    filled = isRestricted,
                    accent = true,
                    modifier = Modifier.fillMaxWidth()
                )

                KaijuButton(
                    label = "[CLOSE]",
                    onClick = { actionTarget = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
