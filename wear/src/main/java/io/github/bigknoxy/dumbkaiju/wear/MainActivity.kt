package io.github.bigknoxy.dumbkaiju.wear

import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.Colors
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Typography
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import io.github.bigknoxy.dumbkaiju.wear.complication.DumbKaijuComplicationService
import io.github.bigknoxy.dumbkaiju.wear.data.KaijuTheme
import io.github.bigknoxy.dumbkaiju.wear.data.WearDataLayerContract
import io.github.bigknoxy.dumbkaiju.wear.data.WearStateRepository
import io.github.bigknoxy.dumbkaiju.wear.data.WearSyncedState
import io.github.bigknoxy.dumbkaiju.wear.data.formatScreenTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = WearStateRepository(applicationContext)

        setContent {
            DumbKaijuWearApp(repository = repository)
        }
    }
}

private data class KaijuWearPalette(
    val background: Color,
    val surface: Color,
    val primary: Color,
    val alert: Color,
    val onSurface: Color,
    val muted: Color
)

private fun paletteForTheme(theme: KaijuTheme): KaijuWearPalette {
    return when (theme) {
        KaijuTheme.SHOWA_CRT -> KaijuWearPalette(
            background = Color(0xFF050E05),
            surface = Color(0xFF0C210C),
            primary = Color(0xFF39FF14),
            alert = Color(0xFFFFB000),
            onSurface = Color(0xFFD8FFD8),
            muted = Color(0xFF79B879)
        )

        KaijuTheme.HEISEI_SHIN -> KaijuWearPalette(
            background = Color(0xFF090612),
            surface = Color(0xFF1A0E2E),
            primary = Color(0xFFFF2A55),
            alert = Color(0xFFA855F7),
            onSurface = Color(0xFFF8FAFC),
            muted = Color(0xFFB79CED)
        )

        KaijuTheme.PIXEL_8BIT -> KaijuWearPalette(
            background = Color(0xFF0F1A0E),
            surface = Color(0xFF1E331B),
            primary = Color(0xFF8BAC0F),
            alert = Color(0xFFE0F8D0),
            onSurface = Color(0xFFE0F8D0),
            muted = Color(0xFF9BBC0F)
        )

        KaijuTheme.AMBER_RADAR -> KaijuWearPalette(
            background = Color(0xFF161008),
            surface = Color(0xFF21180C),
            primary = Color(0xFFE0A44A),
            alert = Color(0xFFF5C978),
            onSurface = Color(0xFFF5E6C8),
            muted = Color(0xFF8C6630)
        )

        KaijuTheme.PACIFIC_BACKLIGHT -> KaijuWearPalette(
            background = Color(0xFF7AB8A8),
            surface = Color(0xFF6CA999),
            primary = Color(0xFF0E2826),
            alert = Color(0xFF071A19),
            onSurface = Color(0xFF0E2826),
            muted = Color(0xFF2B5752)
        )

        KaijuTheme.GLACIER_ICE -> KaijuWearPalette(
            background = Color(0xFF9FB5C9),
            surface = Color(0xFF8FA6BC),
            primary = Color(0xFF122030),
            alert = Color(0xFF0A1420),
            onSurface = Color(0xFF122030),
            muted = Color(0xFF3D546B)
        )

        KaijuTheme.EINK_PAPER -> KaijuWearPalette(
            background = Color(0xFFD8D6CE),
            surface = Color(0xFFCBC9C0),
            primary = Color(0xFF1A1A18),
            alert = Color(0xFF000000),
            onSurface = Color(0xFF1A1A18),
            muted = Color(0xFF5C5B55)
        )

        KaijuTheme.BSOD_CRASH -> KaijuWearPalette(
            background = Color(0xFF0B1FB8),
            surface = Color(0xFF081794),
            primary = Color(0xFFF2F5FF),
            alert = Color(0xFF8CE8FF),
            onSurface = Color(0xFFF2F5FF),
            muted = Color(0xFF9BB0F5)
        )

        KaijuTheme.PRISM_SHRIEK -> KaijuWearPalette(
            background = Color(0xFF0C154A),
            surface = Color(0xFF142066),
            primary = Color(0xFF4CE4FF),
            alert = Color(0xFFFF4D8D),
            onSurface = Color(0xFFEAF0FF),
            muted = Color(0xFF8A9BE8)
        )
    }
}

@Composable
private fun KaijuWearTheme(
    theme: KaijuTheme,
    content: @Composable () -> Unit
) {
    val palette = paletteForTheme(theme)
    val wearColors = Colors(
        primary = palette.primary,
        primaryVariant = palette.alert,
        secondary = palette.alert,
        secondaryVariant = palette.primary,
        background = palette.background,
        surface = palette.surface,
        error = Color(0xFFFF5252),
        onPrimary = Color.Black,
        onSecondary = Color.Black,
        onBackground = palette.onSurface,
        onSurface = palette.onSurface,
        onSurfaceVariant = palette.muted,
        onError = Color.Black
    )
    val wearTypography = Typography(defaultFontFamily = FontFamily.Monospace)

    MaterialTheme(
        colors = wearColors,
        typography = wearTypography,
        content = content
    )
}

@Composable
fun DumbKaijuWearApp(repository: WearStateRepository) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val state by repository.stateFlow.collectAsState(initial = WearSyncedState())
    val activeTheme = KaijuTheme.fromKey(state.activeTheme)
    val palette = paletteForTheme(activeTheme)

    val linkedLabel = stringResource(R.string.sync_status_linked)
    val offlineLabel = stringResource(R.string.sync_status_offline)
    var syncStatus by remember { mutableStateOf(linkedLabel) }
    var isSending by remember { mutableStateOf(false) }

    // Pull latest DataItem snapshot on launch so cached state stays current if synced offline.
    LaunchedEffect(Unit) {
        try {
            val nodes = Wearable.getNodeClient(context).connectedNodes.await()
            syncStatus = if (nodes.isNotEmpty()) linkedLabel else offlineLabel

            val stateUri = Uri.parse("wear://*${WearDataLayerContract.PATH_STATE}")
            val buffer = Wearable.getDataClient(context).getDataItems(stateUri).await()
            try {
                val latestItem = buffer.lastOrNull()
                if (latestItem != null) {
                    val parsed = repository.parseDataMap(
                        dataMap = DataMapItem.fromDataItem(latestItem).dataMap,
                        fallback = repository.getCurrentState()
                    )
                    repository.updateState(
                        pagerModeActive = parsed.pagerModeActive,
                        activeTheme = parsed.activeTheme,
                        dailyScreenTimeMinutes = parsed.dailyScreenTimeMinutes
                    )
                    ComplicationDataSourceUpdateRequester.create(
                        context,
                        ComponentName(context, DumbKaijuComplicationService::class.java)
                    ).requestUpdateAll()
                }
            } finally {
                buffer.release()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            syncStatus = offlineLabel
        }
    }

    KaijuWearTheme(theme = activeTheme) {
        val listState = rememberScalingLazyListState()

        Scaffold(
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
        ) {
            ScalingLazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background),
                state = listState,
                contentPadding = PaddingValues(
                    top = 28.dp,
                    bottom = 28.dp,
                    start = 12.dp,
                    end = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                item {
                    Text(
                        text = "DUMB KAIJU [${activeTheme.shortLabel}]",
                        color = palette.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                item {
                    StatusReadoutCard(
                        state = state,
                        theme = activeTheme,
                        palette = palette
                    )
                }

                item {
                    val targetPagerMode = !state.pagerModeActive
                    val actionLabel = if (state.pagerModeActive) {
                        "PAGER: ON -> OFF"
                    } else {
                        "PAGER: OFF -> ON"
                    }

                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isSending,
                        onClick = {
                            if (isSending) return@Chip
                            isSending = true
                            coroutineScope.launch {
                                try {
                                    val nodes = Wearable.getNodeClient(context).connectedNodes.await()
                                    if (nodes.isEmpty()) {
                                        syncStatus = offlineLabel
                                    } else {
                                        val payload = byteArrayOf(if (targetPagerMode) 1 else 0)
                                        val messageClient = Wearable.getMessageClient(context)
                                        for (node in nodes) {
                                            messageClient.sendMessage(
                                                node.id,
                                                WearDataLayerContract.PATH_TOGGLE_PAGER,
                                                payload
                                            ).await()
                                        }
                                        repository.setPagerModeActive(targetPagerMode)
                                        ComplicationDataSourceUpdateRequester.create(
                                            context,
                                            ComponentName(context, DumbKaijuComplicationService::class.java)
                                        ).requestUpdateAll()
                                        syncStatus = "SYNCED TO PHONE"
                                    }
                                } catch (ce: CancellationException) {
                                    throw ce
                                } catch (_: Exception) {
                                    syncStatus = "SYNC FAILED"
                                } finally {
                                    isSending = false
                                }
                            }
                        },
                        colors = ChipDefaults.chipColors(
                            backgroundColor = if (state.pagerModeActive) palette.alert else palette.primary,
                            contentColor = Color.Black,
                            secondaryContentColor = Color.Black.copy(alpha = 0.8f)
                        ),
                        border = ChipDefaults.chipBorder(
                            borderStroke = BorderStroke(1.dp, palette.onSurface.copy(alpha = 0.4f))
                        ),
                        label = {
                            Text(
                                text = actionLabel,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = if (isSending) "TRANSMITTING..." else syncStatus,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusReadoutCard(
    state: WearSyncedState,
    theme: KaijuTheme,
    palette: KaijuWearPalette
) {
    val pagerColor = if (state.pagerModeActive) palette.alert else palette.primary
    val pagerText = if (state.pagerModeActive) {
        stringResource(R.string.pager_mode_on)
    } else {
        stringResource(R.string.pager_mode_off)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.surface, RoundedCornerShape(8.dp))
            .border(1.dp, palette.primary.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "STATUS",
                color = palette.muted,
                fontSize = 10.sp
            )
            Text(
                text = pagerText,
                color = pagerColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SCREEN",
                color = palette.muted,
                fontSize = 10.sp
            )
            Text(
                text = formatScreenTime(state.dailyScreenTimeMinutes),
                color = palette.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(1.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "THEME",
                color = palette.muted,
                fontSize = 10.sp
            )
            Text(
                text = theme.displayName,
                color = palette.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
