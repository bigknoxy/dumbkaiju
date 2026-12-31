package io.github.bigknoxy.dumbkaiju.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.terminal.HerdrConnectionState
import io.github.bigknoxy.dumbkaiju.terminal.TerminalKey
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import kotlinx.coroutines.delay

private data class QuickLaunchPill(val label: String, val command: String)

private val QuickLaunchPills = listOf(
    QuickLaunchPill("HC", "hc"),
    QuickLaunchPill("FREEHAND", "freehand"),
    QuickLaunchPill("PI", "pi"),
    QuickLaunchPill("OPENCODE", "opencode"),
    QuickLaunchPill("LS", "ls")
)

private val SpecialKeyBarKeys = listOf(
    TerminalKey.ENTER,
    TerminalKey.CTRL_C,
    TerminalKey.ESC,
    TerminalKey.TAB,
    TerminalKey.UP,
    TerminalKey.DOWN,
    TerminalKey.CTRL_BACKSLASH
)

@Composable
fun HerdrTerminalPanelPage(
    settings: LauncherSettings,
    connectionState: HerdrConnectionState,
    terminalLines: List<String>,
    pageIndicator: String,
    onPageIndicatorClick: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onSendCommand: (String) -> Unit,
    onSendKey: (TerminalKey) -> Unit,
    onClearTerminal: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    lastRxEpochMs: Long = 0L,
    onResize: (Int, Int) -> Unit = { _, _ -> }
) {
    val palette = LocalKaijuPalette.current
    var expanded by remember { mutableStateOf(false) }
    val hostConfigured = settings.herdrHost.isNotBlank()
    val isRxActive = rememberRxActive(lastRxEpochMs)

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HerdrCompactHeader(
            connectionState = connectionState,
            isRxActive = isRxActive,
            hostConfigured = hostConfigured,
            pageIndicator = pageIndicator,
            onPageIndicatorClick = onPageIndicatorClick,
            onConnect = onConnect,
            onDisconnect = onDisconnect,
            onExpand = { expanded = true }
        )

        if (!hostConfigured) {
            HerdrSetupPrompt(
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        } else {
            HerdrSessionBody(
                connectionState = connectionState,
                terminalLines = terminalLines,
                onSendCommand = onSendCommand,
                onSendKey = onSendKey,
                onClearTerminal = onClearTerminal,
                onResize = onResize,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }

    if (expanded) {
        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .background(palette.background)
                    .border(width = palette.borderWidthDp.dp, color = palette.accent)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            HerdrGlowDot(active = connectionState is HerdrConnectionState.Connected)
                            Text(
                                text = "HERDR TERMINAL // EXPANDED",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        HerdrStatusBadge(
                            connectionState = connectionState,
                            isRxActive = isRxActive
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val active = connectionState is HerdrConnectionState.Connected ||
                            connectionState is HerdrConnectionState.Connecting
                        KaijuButton(
                            label = if (active) "[DISC]" else "[CONNECT]",
                            onClick = { if (active) onDisconnect() else onConnect() },
                            enabled = hostConfigured,
                            horizontalPadding = 8.dp
                        )
                        KaijuButton(
                            label = "[CLOSE]",
                            onClick = { expanded = false },
                            accent = true,
                            horizontalPadding = 8.dp
                        )
                    }
                }

                if (!hostConfigured) {
                    HerdrSetupPrompt(
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                } else {
                    HerdrSessionBody(
                        connectionState = connectionState,
                        terminalLines = terminalLines,
                        onSendCommand = onSendCommand,
                        onSendKey = onSendKey,
                        onClearTerminal = onClearTerminal,
                        onResize = onResize,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HerdrCompactHeader(
    connectionState: HerdrConnectionState,
    isRxActive: Boolean,
    hostConfigured: Boolean,
    pageIndicator: String,
    onPageIndicatorClick: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    onExpand: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val active = connectionState is HerdrConnectionState.Connected ||
        connectionState is HerdrConnectionState.Connecting
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                HerdrGlowDot(active = connectionState is HerdrConnectionState.Connected)
                Text(
                    text = "HERDR TERMINAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HerdrStatusBadge(
                connectionState = connectionState,
                isRxActive = isRxActive
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            KaijuButton(
                label = if (active) "[DISC]" else "[CONNECT]",
                onClick = { if (active) onDisconnect() else onConnect() },
                enabled = hostConfigured,
                horizontalPadding = 6.dp
            )
            KaijuButton(
                label = "[EXPAND]",
                onClick = onExpand,
                horizontalPadding = 6.dp
            )
            Text(
                text = pageIndicator,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.accent,
                maxLines = 1,
                modifier = Modifier
                    .clickable(onClick = onPageIndicatorClick)
                    .padding(horizontal = 2.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun rememberRxActive(lastRxEpochMs: Long): Boolean {
    var isRxActive by remember { mutableStateOf(false) }
    LaunchedEffect(lastRxEpochMs) {
        if (lastRxEpochMs > 0L) {
            isRxActive = true
            delay(RX_ACTIVITY_PILL_MS)
            isRxActive = false
        }
    }
    return isRxActive
}

@Composable
private fun HerdrGlowDot(active: Boolean) {
    val palette = LocalKaijuPalette.current
    val color = if (active) palette.accent else palette.muted
    Text(
        text = "\u25CF",
        style = MaterialTheme.typography.labelSmall.copy(
            shadow = if (active) Shadow(color = color, blurRadius = 8f) else null
        ),
        color = color,
        maxLines = 1
    )
}

@Composable
private fun HerdrStatusBadge(
    connectionState: HerdrConnectionState,
    isRxActive: Boolean = false
) {
    val palette = LocalKaijuPalette.current
    val (label, color) = when (connectionState) {
        is HerdrConnectionState.Connected -> "[ONLINE]" to palette.accent
        is HerdrConnectionState.Connecting -> "[CONNECTING]" to palette.primary
        is HerdrConnectionState.Error -> "[ERR]" to palette.danger
        is HerdrConnectionState.Disconnected -> "[OFFLINE]" to palette.muted
    }
    val detail = when (connectionState) {
        is HerdrConnectionState.Connected -> " // ${connectionState.hostLabel}"
        is HerdrConnectionState.Error -> " // ${connectionState.message}"
        else -> ""
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1
        )
        if (connectionState is HerdrConnectionState.Connected) {
            val rxColor = if (isRxActive) palette.accent else palette.muted
            Text(
                text = if (isRxActive) "[RX \u25CF]" else "[IDLE]",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    shadow = if (isRxActive) {
                        Shadow(color = palette.accent, blurRadius = 10f)
                    } else {
                        null
                    }
                ),
                color = rxColor,
                maxLines = 1
            )
        }
        if (detail.isNotEmpty()) {
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HerdrSetupPrompt(
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    Box(
        modifier = modifier
            .background(palette.background)
            .border(width = palette.borderWidthDp.dp, color = palette.border)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "SSH HOST NOT CONFIGURED",
                style = MaterialTheme.typography.titleSmall,
                color = palette.primary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "ADD YOUR HERDR SERVER HOST AND CREDENTIALS IN SETTINGS -> PLUGINS.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.muted,
                textAlign = TextAlign.Center
            )
            KaijuButton(
                label = "[CONFIGURE SSH]",
                onClick = onOpenSettings,
                accent = true
            )
        }
    }
}

@Composable
private fun HerdrSessionBody(
    connectionState: HerdrConnectionState,
    terminalLines: List<String>,
    onSendCommand: (String) -> Unit,
    onSendKey: (TerminalKey) -> Unit,
    onClearTerminal: () -> Unit,
    onResize: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    var command by remember { mutableStateOf("") }
    val connected = connectionState is HerdrConnectionState.Connected

    fun submitCommand() {
        // Empty input still sends Enter (CR) so prompts can be confirmed.
        onSendCommand(command.trim())
        command = ""
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QuickLaunchPills.forEach { pill ->
                KaijuButton(
                    label = "[${pill.label}]",
                    onClick = { onSendCommand(pill.command) },
                    horizontalPadding = 7.dp
                )
            }
            KaijuButton(
                label = "[CLEAR]",
                onClick = onClearTerminal,
                horizontalPadding = 7.dp
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val cols = (maxWidth.value / 6.8f).toInt().coerceIn(40, 80)
            val rows = (maxHeight.value / 15f).toInt().coerceIn(16, 48)
            LaunchedEffect(cols, rows, connected) {
                if (connected) {
                    onResize(cols, rows)
                }
            }
            HerdrTerminalViewport(
                lines = terminalLines,
                connected = connected,
                modifier = Modifier.fillMaxSize()
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SpecialKeyBarKeys.forEach { key ->
                KaijuButton(
                    label = "[${key.label}]",
                    onClick = { onSendKey(key) },
                    horizontalPadding = 7.dp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .background(palette.surfaceElevated)
                    .border(width = 1.dp, color = palette.border)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = ">",
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.accent,
                    maxLines = 1
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (command.isEmpty()) {
                        Text(
                            text = "Type command or prompt...",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace
                            ),
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = command,
                        onValueChange = { command = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = palette.primary,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { submitCommand() }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            KaijuButton(
                label = "[SEND]",
                onClick = { submitCommand() },
                accent = true,
                filled = true,
                horizontalPadding = 8.dp
            )
        }
    }
}

@Composable
private fun HerdrTerminalViewport(
    lines: List<String>,
    connected: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val listState = rememberLazyListState()
    val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) {
            listState.scrollToItem(lines.lastIndex)
        }
    }

    LaunchedEffect(imeBottomPx) {
        if (imeBottomPx > 0 && lines.isNotEmpty()) {
            listState.animateScrollToItem(lines.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .background(palette.background)
            .border(width = 1.dp, color = palette.border)
            .padding(8.dp)
    ) {
        if (lines.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (connected) {
                        "SESSION ONLINE // AWAITING OUTPUT"
                    } else {
                        "NO OUTPUT // TAP [CONNECT] OR RUN A COMMAND"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
                items(lines) { line ->
                    Text(
                        text = line.ifEmpty { " " },
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            lineHeight = 14.5.sp
                        ),
                        color = palette.primary,
                        softWrap = true
                    )
                }
            }
        }
    }
}

private const val RX_ACTIVITY_PILL_MS = 1600L
