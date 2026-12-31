package io.github.bigknoxy.dumbkaiju.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.bigknoxy.dumbkaiju.data.ChecklistItem
import io.github.bigknoxy.dumbkaiju.data.CountdownMath
import io.github.bigknoxy.dumbkaiju.data.sortChecklistItems
import io.github.bigknoxy.dumbkaiju.ui.LauncherUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuScreenHeader
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

private enum class PluginHubTab(val label: String) {
    CHECKLIST("CHECKLIST"),
    COUNTDOWN("T-MINUS"),
    TIMER("TIMER"),
    ARCADE("ARCADE")
}

@Composable
fun PluginsHubScreen(
    uiState: LauncherUiState,
    onNavigateHome: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddChecklistItem: (String) -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onDeleteChecklistItem: (String) -> Unit,
    onArchiveCompletedChecklistItems: () -> Unit,
    onSaveCountdownLabel: (String) -> Unit,
    onUpdateCountdown: (String, Long) -> Unit,
    onShiftCountdownDays: (Long) -> Unit,
    onResetCountdownToday: () -> Unit,
    onSelectTimerPreset: (Int) -> Unit,
    onToggleTimerRunning: () -> Unit,
    onResetTimer: () -> Unit,
    onDismissTimerAlert: () -> Unit,
    onUpdateArcadeHighScore: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val settings = uiState.settings

    val enabledTabs = remember(
        settings.pluginChecklistEnabled,
        settings.pluginCountdownEnabled,
        settings.pluginTimerEnabled,
        settings.pluginArcadeEnabled
    ) {
        buildList {
            if (settings.pluginChecklistEnabled) add(PluginHubTab.CHECKLIST)
            if (settings.pluginCountdownEnabled) add(PluginHubTab.COUNTDOWN)
            if (settings.pluginTimerEnabled) add(PluginHubTab.TIMER)
            if (settings.pluginArcadeEnabled) add(PluginHubTab.ARCADE)
        }
    }

    var selectedTab by remember { mutableStateOf(enabledTabs.firstOrNull() ?: PluginHubTab.CHECKLIST) }
    LaunchedEffect(enabledTabs) {
        if (enabledTabs.isNotEmpty() && selectedTab !in enabledTabs) {
            selectedTab = enabledTabs.first()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        KaijuScreenHeader(
            title = "KAIJU PLUGINS HUB",
            onBack = onNavigateHome,
            rightActionLabel = "[CFG]",
            onRightAction = onOpenSettings
        )

        if (enabledTabs.isEmpty()) {
            KaijuPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "NO PLUGINS ENABLED",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "ENABLE MICRO-UTILITIES OR ARCADE IN SETTINGS -> [PLUGINS].",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    KaijuButton(
                        label = "[OPEN SETTINGS]",
                        onClick = onOpenSettings,
                        accent = true
                    )
                }
            }
            return@Column
        }

        // Compact Retro Tab Bar for enabled plugins
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            enabledTabs.forEach { tab ->
                val active = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(if (active) palette.accent else palette.surface)
                        .border(
                            width = palette.borderWidthDp.dp,
                            color = if (active) palette.accent else palette.border
                        )
                        .clickable { selectedTab = tab }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "[${tab.label}]",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (active) palette.onPrimary else palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (selectedTab) {
                PluginHubTab.CHECKLIST -> FieldChecklistPlugin(
                    items = settings.checklistItems,
                    onAddItem = onAddChecklistItem,
                    onToggleItem = onToggleChecklistItem,
                    onDeleteItem = onDeleteChecklistItem,
                    onArchiveCompleted = onArchiveCompletedChecklistItems
                )

                PluginHubTab.COUNTDOWN -> TMinusCountdownPlugin(
                    label = settings.countdownLabel,
                    targetEpochDay = settings.countdownTargetEpochDay,
                    onSaveLabel = onSaveCountdownLabel,
                    onUpdateCountdown = onUpdateCountdown,
                    onShiftDays = onShiftCountdownDays,
                    onResetToday = onResetCountdownToday
                )

                PluginHubTab.TIMER -> ReactorTimerPlugin(
                    durationMinutes = uiState.timerDurationMinutes,
                    remainingSeconds = uiState.timerRemainingSeconds,
                    isRunning = uiState.timerRunning,
                    completedAlert = uiState.timerCompletedAlert,
                    roarEnabled = settings.roarSoundEnabled,
                    onSelectPreset = onSelectTimerPreset,
                    onToggleRunning = onToggleTimerRunning,
                    onReset = onResetTimer,
                    onDismissAlert = onDismissTimerAlert
                )

                PluginHubTab.ARCADE -> KaijuGridArcadePlugin(
                    highScore = settings.arcadeHighScore,
                    onNewHighScore = onUpdateArcadeHighScore
                )
            }
        }
    }
}

@Composable
private fun FieldChecklistPlugin(
    items: List<ChecklistItem>,
    onAddItem: (String) -> Unit,
    onToggleItem: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onArchiveCompleted: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    var draft by remember { mutableStateOf("") }
    val sortedItems = remember(items) { sortChecklistItems(items) }
    val completedCount = remember(items) { items.count { it.done } }

    KaijuPanel(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FIELD CHECKLIST",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (completedCount > 0) {
                        Text(
                            text = "[ARCHIVE ($completedCount)]",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable(onClick = onArchiveCompleted)
                                .padding(horizontal = 2.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = "$completedCount/${items.size} COMPLETE",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(palette.surfaceElevated)
                        .border(width = palette.borderWidthDp.dp, color = palette.border)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "ADD MISSION TASK...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it.take(64) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.primary),
                        cursorBrush = SolidColor(palette.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                KaijuButton(
                    label = "[+ ADD]",
                    onClick = {
                        val trimmed = draft.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddItem(trimmed)
                            draft = ""
                        }
                    },
                    accent = true,
                    enabled = draft.trim().isNotEmpty()
                )
            }

            if (sortedItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .border(width = palette.borderWidthDp.dp, color = palette.border),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "NO FIELD TASKS LOGGED",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = sortedItems, key = { it.id }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (item.done) palette.surface else palette.surfaceElevated)
                                .border(
                                    width = palette.borderWidthDp.dp,
                                    color = if (item.done) palette.border else palette.accent
                                )
                                .clickable { onToggleItem(item.id) }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (item.done) "[X]" else "[ ]",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (item.done) palette.muted else palette.accent
                            )
                            Text(
                                text = item.text.uppercase(Locale.US),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (item.done) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    }
                                ),
                                color = if (item.done) palette.muted else palette.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "[DEL]",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.danger,
                                modifier = Modifier
                                    .clickable { onDeleteItem(item.id) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TMinusCountdownPlugin(
    label: String,
    targetEpochDay: Long,
    onSaveLabel: (String) -> Unit,
    onUpdateCountdown: (String, Long) -> Unit,
    onShiftDays: (Long) -> Unit,
    onResetToday: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current
    var labelDraft by remember(label) { mutableStateOf(label) }
    val todayEpochDay = remember { LocalDate.now().toEpochDay() }
    val deltaDays = CountdownMath.daysRemaining(targetEpochDay, todayEpochDay)
    val absDaysText = abs(deltaDays).toString().padStart(2, '0')
    val headline = when {
        deltaDays > 0 -> "T-MINUS $absDaysText DAYS"
        deltaDays == 0L -> "T-ZERO // TODAY"
        else -> "T-PLUS $absDaysText DAYS"
    }
    val targetDateText = remember(targetEpochDay) {
        CountdownMath.formatTargetDate(targetEpochDay)
    }

    KaijuPanel(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "T-MINUS COUNTDOWN",
                style = MaterialTheme.typography.labelMedium,
                color = palette.accent
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated)
                    .border(width = (palette.borderWidthDp + 1f).dp, color = palette.accent)
                    .padding(horizontal = 14.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "$headline // ${label.uppercase(Locale.US)}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = palette.primary
                    )
                    Text(
                        text = "TARGET: $targetDateText",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                }
            }

            Text(
                text = "ADJUST TARGET OFFSET",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KaijuButton(
                    label = "[-1D]",
                    onClick = { onShiftDays(-1L) },
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[+1D]",
                    onClick = { onShiftDays(1L) },
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[+7D]",
                    onClick = { onShiftDays(7L) },
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[+30D]",
                    onClick = { onShiftDays(30L) },
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KaijuButton(
                    label = "[PICK DATE]",
                    onClick = {
                        val initialDate = LocalDate.ofEpochDay(targetEpochDay)
                        DatePickerDialog(
                            context,
                            { _, year, month, dayOfMonth ->
                                onUpdateCountdown(
                                    label,
                                    CountdownMath.epochDayFromDate(year, month, dayOfMonth)
                                )
                            },
                            initialDate.year,
                            initialDate.monthValue - 1,
                            initialDate.dayOfMonth
                        ).show()
                    },
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[SET TO TODAY]",
                    onClick = onResetToday,
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "MISSION LABEL",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(palette.surfaceElevated)
                        .border(width = palette.borderWidthDp.dp, color = palette.border)
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    BasicTextField(
                        value = labelDraft,
                        onValueChange = { labelDraft = it.take(32) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.primary),
                        cursorBrush = SolidColor(palette.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                KaijuButton(
                    label = "[SAVE]",
                    onClick = { onSaveLabel(labelDraft) },
                    accent = true
                )
            }
        }
    }
}

@Composable
private fun ReactorTimerPlugin(
    durationMinutes: Int,
    remainingSeconds: Int,
    isRunning: Boolean,
    completedAlert: Boolean,
    roarEnabled: Boolean,
    onSelectPreset: (Int) -> Unit,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onDismissAlert: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val mins = (remainingSeconds / 60).toString().padStart(2, '0')
    val secs = (remainingSeconds % 60).toString().padStart(2, '0')

    KaijuPanel(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "REACTOR TIMER",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                Text(
                    text = if (roarEnabled) "ROAR ALERT: ON" else "ROAR ALERT: OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (roarEnabled) palette.primary else palette.muted
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated)
                    .border(
                        width = (palette.borderWidthDp + 1f).dp,
                        color = if (isRunning || completedAlert) palette.accent else palette.border
                    )
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$mins:$secs",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 54.sp,
                        letterSpacing = 3.sp,
                        color = if (completedAlert) palette.accent else palette.primary
                    )
                    Text(
                        text = when {
                            completedAlert -> "<<< REACTOR CYCLE COMPLETE >>>"
                            isRunning -> "CORE ACTIVE // COUNTING DOWN"
                            remainingSeconds < durationMinutes * 60 -> "PAUSED // PRESET ${durationMinutes}M"
                            else -> "STANDBY // PRESET ${durationMinutes}M"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (completedAlert || isRunning) palette.accent else palette.muted
                    )
                }
            }

            if (completedAlert) {
                KaijuButton(
                    label = "[ACKNOWLEDGE ALERT]",
                    onClick = onDismissAlert,
                    filled = true,
                    accent = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = "DURATION PRESETS",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 15, 25).forEach { preset ->
                    val selected = durationMinutes == preset
                    KaijuButton(
                        label = if (selected) "[*] ${preset}M" else "[${preset}M]",
                        onClick = { onSelectPreset(preset) },
                        filled = selected,
                        accent = selected,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KaijuButton(
                    label = if (isRunning) "[PAUSE]" else "[START]",
                    onClick = onToggleRunning,
                    filled = true,
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[RESET]",
                    onClick = onReset,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private enum class GridDirection(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: GridDirection): Boolean = dx + other.dx == 0 && dy + other.dy == 0
}

private data class GridPoint(val x: Int, val y: Int)

private const val ARCADE_GRID_SIZE = 14

@Composable
private fun KaijuGridArcadePlugin(
    highScore: Int,
    onNewHighScore: (Int) -> Unit
) {
    val palette = LocalKaijuPalette.current

    var snake by remember {
        mutableStateOf(
            listOf(
                GridPoint(6, 7),
                GridPoint(5, 7),
                GridPoint(4, 7)
            )
        )
    }
    var direction by remember { mutableStateOf(GridDirection.RIGHT) }
    var queuedDirection by remember { mutableStateOf(GridDirection.RIGHT) }
    var food by remember { mutableStateOf(GridPoint(10, 7)) }
    var score by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var isGameOver by remember { mutableStateOf(false) }

    fun resetGame(autoStart: Boolean) {
        val initialSnake = listOf(
            GridPoint(6, 7),
            GridPoint(5, 7),
            GridPoint(4, 7)
        )
        snake = initialSnake
        direction = GridDirection.RIGHT
        queuedDirection = GridDirection.RIGHT
        food = spawnFood(initialSnake)
        score = 0
        isGameOver = false
        isPlaying = autoStart
    }

    fun requestTurn(nextDir: GridDirection) {
        if (!isPlaying && !isGameOver) {
            isPlaying = true
        }
        if (!nextDir.isOpposite(direction)) {
            queuedDirection = nextDir
        }
    }

    LaunchedEffect(isPlaying, isGameOver) {
        while (isPlaying && !isGameOver) {
            val tickMs = (195L - score * 3L).coerceAtLeast(95L)
            delay(tickMs)
            val activeDir = if (queuedDirection.isOpposite(direction)) direction else queuedDirection
            direction = activeDir
            val head = snake.first()
            val nextHead = GridPoint(head.x + activeDir.dx, head.y + activeDir.dy)

            val hitWall = nextHead.x !in 0 until ARCADE_GRID_SIZE ||
                nextHead.y !in 0 until ARCADE_GRID_SIZE
            val ateFood = nextHead == food
            val bodyToCheck = if (ateFood) snake else snake.dropLast(1)
            val hitSelf = nextHead in bodyToCheck

            if (hitWall || hitSelf) {
                isGameOver = true
                isPlaying = false
                if (score > highScore) {
                    onNewHighScore(score)
                }
            } else {
                val updatedSnake = if (ateFood) {
                    listOf(nextHead) + snake
                } else {
                    listOf(nextHead) + snake.dropLast(1)
                }
                snake = updatedSnake
                if (ateFood) {
                    val nextScore = score + 1
                    score = nextScore
                    if (nextScore > highScore) {
                        onNewHighScore(nextScore)
                    }
                    food = spawnFood(updatedSnake)
                }
            }
        }
    }

    KaijuPanel(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SCORE: ${score.toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.primary
                )
                Text(
                    text = "HIGH: ${maxOf(highScore, score).toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.accent
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    KaijuButton(
                        label = when {
                            isGameOver -> "[RETRY]"
                            isPlaying -> "[PAUSE]"
                            else -> "[START]"
                        },
                        onClick = {
                            if (isGameOver) {
                                resetGame(autoStart = true)
                            } else {
                                isPlaying = !isPlaying
                            }
                        },
                        accent = true
                    )
                    KaijuButton(
                        label = "[RST]",
                        onClick = { resetGame(autoStart = false) }
                    )
                }
            }

            // 14x14 Pure Compose Canvas Grid
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val boardSize = minOf(maxWidth, maxHeight)
                Box(
                    modifier = Modifier
                        .size(boardSize)
                        .background(palette.background)
                        .border(width = palette.borderWidthDp.dp, color = palette.border),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cellW = size.width / ARCADE_GRID_SIZE
                        val cellH = size.height / ARCADE_GRID_SIZE
                        val gridStrokeColor = palette.border.copy(alpha = 0.22f)

                        for (i in 1 until ARCADE_GRID_SIZE) {
                            val x = i * cellW
                            val y = i * cellH
                            drawLine(
                                color = gridStrokeColor,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 1f
                            )
                            drawLine(
                                color = gridStrokeColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1f
                            )
                        }

                        // Draw energy food cell
                        val foodPad = (minOf(cellW, cellH) * 0.16f)
                        drawRect(
                            color = palette.accent,
                            topLeft = Offset(food.x * cellW + foodPad, food.y * cellH + foodPad),
                            size = Size(cellW - foodPad * 2f, cellH - foodPad * 2f)
                        )
                        drawRect(
                            color = palette.primary,
                            topLeft = Offset(food.x * cellW + foodPad, food.y * cellH + foodPad),
                            size = Size(cellW - foodPad * 2f, cellH - foodPad * 2f),
                            style = Stroke(width = 1.5f)
                        )

                        // Draw Kaiju segments
                        snake.forEachIndexed { index, pt ->
                            val pad = if (index == 0) cellW * 0.06f else cellW * 0.14f
                            val segColor = if (index == 0) palette.primary else palette.primary.copy(alpha = 0.78f)
                            drawRect(
                                color = segColor,
                                topLeft = Offset(pt.x * cellW + pad, pt.y * cellH + pad),
                                size = Size(cellW - pad * 2f, cellH - pad * 2f)
                            )
                            if (index == 0) {
                                // Head accent core
                                val eyePad = cellW * 0.34f
                                drawRect(
                                    color = palette.accent,
                                    topLeft = Offset(pt.x * cellW + eyePad, pt.y * cellH + eyePad),
                                    size = Size(cellW - eyePad * 2f, cellH - eyePad * 2f)
                                )
                            }
                        }
                    }

                    if (isGameOver) {
                        Box(
                            modifier = Modifier
                                .background(palette.background.copy(alpha = 0.9f))
                                .border(width = palette.borderWidthDp.dp, color = palette.accent)
                                .clickable { resetGame(autoStart = true) }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "GAME OVER // TAP [RETRY]",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent
                            )
                        }
                    }
                }
            }

            // Retro D-Pad
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KaijuButton(
                    label = "\u25B2",
                    onClick = { requestTurn(GridDirection.UP) },
                    accent = direction == GridDirection.UP,
                    modifier = Modifier.width(68.dp)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KaijuButton(
                        label = "\u25C4",
                        onClick = { requestTurn(GridDirection.LEFT) },
                        accent = direction == GridDirection.LEFT,
                        modifier = Modifier.width(68.dp)
                    )
                    KaijuButton(
                        label = "\u25BC",
                        onClick = { requestTurn(GridDirection.DOWN) },
                        accent = direction == GridDirection.DOWN,
                        modifier = Modifier.width(68.dp)
                    )
                    KaijuButton(
                        label = "\u25BA",
                        onClick = { requestTurn(GridDirection.RIGHT) },
                        accent = direction == GridDirection.RIGHT,
                        modifier = Modifier.width(68.dp)
                    )
                }
            }
        }
    }
}

private fun spawnFood(occupied: List<GridPoint>): GridPoint {
    val occupiedSet = occupied.toSet()
    val freeCells = ArrayList<GridPoint>(ARCADE_GRID_SIZE * ARCADE_GRID_SIZE)
    for (y in 0 until ARCADE_GRID_SIZE) {
        for (x in 0 until ARCADE_GRID_SIZE) {
            val pt = GridPoint(x, y)
            if (pt !in occupiedSet) {
                freeCells.add(pt)
            }
        }
    }
    return if (freeCells.isEmpty()) {
        GridPoint(0, 0)
    } else {
        freeCells[Random.nextInt(freeCells.size)]
    }
}
