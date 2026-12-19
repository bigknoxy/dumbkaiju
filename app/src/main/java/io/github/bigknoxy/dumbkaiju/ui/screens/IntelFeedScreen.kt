package io.github.bigknoxy.dumbkaiju.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.data.IntelFeedItem
import io.github.bigknoxy.dumbkaiju.data.IntelFeedUiState
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import java.util.Locale
import kotlin.math.abs

private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"
private const val GOOGLE_NEWS_FALLBACK_URL = "https://news.google.com"

@Composable
fun IntelFeedScreen(
    intelFeedState: IntelFeedUiState,
    onNavigateHome: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val context = LocalContext.current
    val currentOnNavigateHome by rememberUpdatedState(onNavigateHome)

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val thresholdPx = 80.dp.toPx()
                var totalDragX = 0f
                var totalDragY = 0f
                detectDragGestures(
                    onDragStart = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDragCancel = {
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDragEnd = {
                        if (totalDragX >= thresholdPx && totalDragX > abs(totalDragY)) {
                            currentOnNavigateHome()
                        }
                        totalDragX = 0f
                        totalDragY = 0f
                    },
                    onDrag = { _, dragAmount ->
                        totalDragX += dragAmount.x
                        totalDragY += dragAmount.y
                    }
                )
            }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: INTEL FEED + [REFRESH] + [OPEN GOOGLE] + [BACK]
        KaijuPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    KaijuButton(
                        label = "[BACK]",
                        onClick = onNavigateHome
                    )
                    Text(
                        text = "INTEL FEED",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    KaijuButton(
                        label = "[REFRESH]",
                        onClick = onRefresh,
                        accent = true,
                        enabled = intelFeedState !is IntelFeedUiState.Loading
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val statusText = when (intelFeedState) {
                        IntelFeedUiState.Loading -> "WIRE // SYNCING..."
                        is IntelFeedUiState.Ready -> "WIRE // ${intelFeedState.items.size} DISPATCHES"
                        is IntelFeedUiState.Error -> "WIRE // SIGNAL LOST"
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (intelFeedState is IntelFeedUiState.Error) palette.danger else palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    KaijuButton(
                        label = "[OPEN GOOGLE]",
                        onClick = { openGoogleFeed(context) }
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (intelFeedState) {
                IntelFeedUiState.Loading -> {
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "INTERCEPTING GLOBAL INTEL STREAM...",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                            Text(
                                text = "SOURCE: GOOGLE NEWS RSS // SWIPE RIGHT TO RETURN",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                        }
                    }
                }

                is IntelFeedUiState.Error -> {
                    KaijuPanel(
                        modifier = Modifier.fillMaxWidth(),
                        accentBorder = true,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "SIGNAL LOST // ${intelFeedState.message}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = palette.danger
                            )
                            Text(
                                text = "CHECK NETWORK CONNECTION OR RETRY STREAM SYNC.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                            KaijuButton(
                                label = "[RETRY SYNC]",
                                onClick = onRefresh,
                                accent = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                is IntelFeedUiState.Ready -> {
                    if (intelFeedState.items.isEmpty()) {
                        KaijuPanel(
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(16.dp)
                        ) {
                            Text(
                                text = "NO INTEL DISPATCHES AVAILABLE",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.muted
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(
                                items = intelFeedState.items,
                                key = { index, item -> "${index}_${item.link}" }
                            ) { index, item ->
                                IntelFeedCard(
                                    index = index,
                                    item = item,
                                    onClick = { openArticleUrl(context, item.link) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntelFeedCard(
    index: Int,
    item: IntelFeedItem,
    onClick: () -> Unit
) {
    val palette = LocalKaijuPalette.current

    KaijuPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        backgroundColor = palette.surfaceElevated,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${item.source.uppercase(Locale.US)} // ${item.pubDate}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Text(
                    text = "[${(index + 1).toString().padStart(2, '0')}]",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted
                )
            }
            Text(
                text = item.title.uppercase(Locale.US),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = palette.primary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun openGoogleFeed(context: Context) {
    val launchIntent = context.packageManager
        .getLaunchIntentForPackage(GOOGLE_APP_PACKAGE)
        ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    val launchedApp = launchIntent != null && runCatching {
        context.startActivity(launchIntent)
    }.isSuccess
    if (!launchedApp) {
        openArticleUrl(context, GOOGLE_NEWS_FALLBACK_URL)
    }
}

private fun openArticleUrl(context: Context, url: String) {
    if (url.isBlank()) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
