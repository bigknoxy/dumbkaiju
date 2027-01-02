package io.github.bigknoxy.dumbkaiju.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.data.FeedImageCache
import io.github.bigknoxy.dumbkaiju.data.IntelFeedItem
import io.github.bigknoxy.dumbkaiju.data.IntelFeedUiState
import io.github.bigknoxy.dumbkaiju.data.groupFeedItemsByCategory
import io.github.bigknoxy.dumbkaiju.ui.components.IntelFeedConfigSection
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuButton
import io.github.bigknoxy.dumbkaiju.ui.components.KaijuPanel
import io.github.bigknoxy.dumbkaiju.ui.theme.KaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuThemeMode
import io.github.bigknoxy.dumbkaiju.ui.theme.paletteForMode
import java.util.Locale
import kotlin.math.abs

private const val GOOGLE_APP_PACKAGE = "com.google.android.googlequicksearchbox"
private const val GOOGLE_NEWS_FALLBACK_URL = "https://news.google.com"
private val HEISEI_RULE_RED = Color(0xFFE60012)

@Composable
fun IntelFeedScreen(
    intelFeedState: IntelFeedUiState,
    selectedTopics: Set<String>,
    keywords: List<String>,
    customUrls: List<String>,
    groupByCategory: Boolean = true,
    onToggleTopic: (String) -> Unit,
    onToggleGroupByCategory: (Boolean) -> Unit = {},
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onAddCustomUrl: (String) -> Unit,
    onRemoveCustomUrl: (String) -> Unit,
    onNavigateHome: () -> Unit,
    onRefresh: () -> Unit,
    statusMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    val themeMode = LocalKaijuThemeMode.current
    val context = LocalContext.current
    val currentOnNavigateHome by rememberUpdatedState(onNavigateHome)
    val retroColorFilter = remember(themeMode) { buildRetroFeedColorFilter(themeMode) }
    var showTopicsPanel by remember { mutableStateOf(false) }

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
                        if (totalDragX <= -thresholdPx && abs(totalDragX) > abs(totalDragY)) {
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
                            .padding(end = 6.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        KaijuButton(
                            label = "[TOPICS]",
                            onClick = { showTopicsPanel = !showTopicsPanel },
                            filled = showTopicsPanel,
                            accent = showTopicsPanel,
                            horizontalPadding = 8.dp
                        )
                        KaijuButton(
                            label = "[OPEN GOOGLE]",
                            onClick = { openGoogleFeed(context) },
                            horizontalPadding = 8.dp
                        )
                    }
                }

                if (statusMessage != null) {
                    Text(
                        text = "> $statusMessage",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        AnimatedVisibility(visible = showTopicsPanel) {
            KaijuPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                accentBorder = true,
                contentPadding = PaddingValues(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "FEED PERSONALIZATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.accent
                        )
                        KaijuButton(
                            label = "[CLOSE]",
                            onClick = { showTopicsPanel = false },
                            horizontalPadding = 8.dp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "GROUP BY CATEGORY",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                        KaijuButton(
                            label = if (groupByCategory) "[ON]" else "[OFF]",
                            onClick = { onToggleGroupByCategory(!groupByCategory) },
                            filled = groupByCategory,
                            accent = groupByCategory,
                            horizontalPadding = 8.dp
                        )
                    }
                    IntelFeedConfigSection(
                        selectedTopics = selectedTopics,
                        keywords = keywords,
                        customUrls = customUrls,
                        onToggleTopic = onToggleTopic,
                        onAddKeyword = onAddKeyword,
                        onRemoveKeyword = onRemoveKeyword,
                        onAddCustomUrl = onAddCustomUrl,
                        onRemoveCustomUrl = onRemoveCustomUrl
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
                                text = "SOURCE: WIRE RSS // SWIPE LEFT TO RETURN",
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (groupByCategory) {
                                var runningIndex = 0
                                groupFeedItemsByCategory(intelFeedState.items).forEach { (category, groupItems) ->
                                    val baseIndex = runningIndex
                                    runningIndex += groupItems.size
                                    item(key = "category_$category") {
                                        CategorySectionHeader(
                                            category = category,
                                            count = groupItems.size
                                        )
                                    }
                                    itemsIndexed(
                                        items = groupItems,
                                        key = { index, item -> "${baseIndex + index}_${item.link}" }
                                    ) { index, item ->
                                        IntelFeedCard(
                                            index = baseIndex + index,
                                            item = item,
                                            themeMode = themeMode,
                                            retroColorFilter = retroColorFilter,
                                            onClick = { openArticleUrl(context, item.link) }
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = intelFeedState.items,
                                    key = { index, item -> "${index}_${item.link}" }
                                ) { index, item ->
                                    IntelFeedCard(
                                        index = index,
                                        item = item,
                                        themeMode = themeMode,
                                        retroColorFilter = retroColorFilter,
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
}

@Composable
private fun CategorySectionHeader(
    category: String,
    count: Int
) {
    val palette = LocalKaijuPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "// $category ($count)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = palette.accent
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.border)
        )
    }
}

@Composable
private fun IntelFeedCard(
    index: Int,
    item: IntelFeedItem,
    themeMode: KaijuThemeMode,
    retroColorFilter: ColorFilter,
    onClick: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    val imageUrl = item.imageUrl
    var expanded by remember(item.link, item.title) { mutableStateOf(false) }
    var bannerBitmap by remember(imageUrl) {
        mutableStateOf<ImageBitmap?>(imageUrl?.let { FeedImageCache.getCached(it) })
    }

    LaunchedEffect(imageUrl) {
        if (imageUrl != null && bannerBitmap == null) {
            bannerBitmap = FeedImageCache.loadImage(imageUrl)
        }
    }

    KaijuPanel(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        backgroundColor = palette.surfaceElevated,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            bannerBitmap?.let { bitmap ->
                RetroBannerImage(
                    bitmap = bitmap,
                    contentDescription = item.title,
                    themeMode = themeMode,
                    colorFilter = retroColorFilter,
                    dividerColor = palette.border
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.source.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Text(
                        text = "${item.pubDate} [${(index + 1).toString().padStart(2, '0')}]",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1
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

                if (expanded && item.summary.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.border)
                    )
                    Text(
                        text = item.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.primary.copy(alpha = 0.85f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "[OPEN ARTICLE \u25B8]",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        maxLines = 1
                    )
                    if (item.summary.isNotBlank()) {
                        Text(
                            text = if (expanded) "[\u25B4 HIDE]" else "[\u25BE SUMMARY]",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.accent,
                            maxLines = 1,
                            modifier = Modifier
                                .clickable { expanded = !expanded }
                                .padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RetroBannerImage(
    bitmap: ImageBitmap,
    contentDescription: String,
    themeMode: KaijuThemeMode,
    colorFilter: ColorFilter,
    dividerColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
    ) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize()
        )

        when (themeMode) {
            KaijuThemeMode.SHOWA_CRT -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepPx = 2.dp.toPx().coerceAtLeast(2f)
                    val strokePx = 1.dp.toPx().coerceAtLeast(1f)
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = Color(0x4D000000),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokePx
                        )
                        y += stepPx
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )
            }

            KaijuThemeMode.HEISEI_SHIN -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(HEISEI_RULE_RED)
                )
            }

            KaijuThemeMode.PIXEL_8BIT -> {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepPx = 3.dp.toPx().coerceAtLeast(3f)
                    val strokePx = 1f
                    val gridColor = Color(0x2E0F380F)
                    var x = 0f
                    while (x < size.width) {
                        drawLine(
                            color = gridColor,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = strokePx
                        )
                        x += stepPx
                    }
                    var y = 0f
                    while (y < size.height) {
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = strokePx
                        )
                        y += stepPx
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )
            }

            else -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(dividerColor)
                )
            }
        }
    }
}

private fun buildRetroFeedColorFilter(mode: KaijuThemeMode): ColorFilter {
    val palette = paletteForMode(mode)
    val contrast = when (mode) {
        KaijuThemeMode.SHOWA_CRT -> 1.35f
        KaijuThemeMode.HEISEI_SHIN -> 1.40f
        KaijuThemeMode.PIXEL_8BIT -> 1.45f
        else -> if (palette.isLight) 1.40f else 1.35f
    }
    return buildLuminanceTintColorFilter(
        lowColor = palette.background,
        highColor = palette.primary,
        contrast = contrast
    )
}

private fun buildLuminanceTintColorFilter(
    lowColor: Color,
    highColor: Color,
    contrast: Float
): ColorFilter {
    val lr = 0.2126f
    val lg = 0.7152f
    val lb = 0.0722f
    val dr = (highColor.red - lowColor.red) * contrast
    val dg = (highColor.green - lowColor.green) * contrast
    val db = (highColor.blue - lowColor.blue) * contrast
    val bias = 0.5f * (1f - contrast)
    val offsetR = (lowColor.red + (highColor.red - lowColor.red) * bias) * 255f
    val offsetG = (lowColor.green + (highColor.green - lowColor.green) * bias) * 255f
    val offsetB = (lowColor.blue + (highColor.blue - lowColor.blue) * bias) * 255f
    val matrix = ColorMatrix(
        floatArrayOf(
            lr * dr, lg * dr, lb * dr, 0f, offsetR,
            lr * dg, lg * dg, lb * dg, 0f, offsetG,
            lr * db, lg * db, lb * db, 0f, offsetB,
            0f, 0f, 0f, 1f, 0f
        )
    )
    return ColorFilter.colorMatrix(matrix)
}

internal fun openGoogleFeed(context: Context) {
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
