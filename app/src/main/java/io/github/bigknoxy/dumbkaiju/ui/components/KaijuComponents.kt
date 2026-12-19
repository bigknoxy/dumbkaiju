package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette

@Composable
fun KaijuPanel(
    modifier: Modifier = Modifier,
    accentBorder: Boolean = false,
    backgroundColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalKaijuPalette.current
    val bg = backgroundColor ?: palette.surface
    val borderColor = if (accentBorder) palette.accent else palette.border

    Box(
        modifier = modifier
            .background(bg)
            .border(width = palette.borderWidthDp.dp, color = borderColor)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun KaijuButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    accent: Boolean = false,
    enabled: Boolean = true,
    horizontalPadding: Dp = 12.dp
) {
    val palette = LocalKaijuPalette.current
    val borderColor = when {
        !enabled -> palette.muted
        accent -> palette.accent
        else -> palette.border
    }
    val bgColor = when {
        !enabled -> palette.surface
        filled && accent -> palette.accent
        filled -> palette.primary
        else -> palette.surfaceElevated
    }
    val textColor = when {
        !enabled -> palette.muted
        filled -> palette.onPrimary
        accent -> palette.accent
        else -> palette.primary
    }

    Box(
        modifier = modifier
            .background(bgColor)
            .border(width = palette.borderWidthDp.dp, color = borderColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun KaijuScreenHeader(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    rightActionLabel: String? = null,
    onRightAction: (() -> Unit)? = null
) {
    val palette = LocalKaijuPalette.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(palette.surface)
            .border(width = palette.borderWidthDp.dp, color = palette.border)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        KaijuButton(
            label = "[< HOME]",
            onClick = onBack
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp)
        )
        if (rightActionLabel != null && onRightAction != null) {
            KaijuButton(
                label = rightActionLabel,
                onClick = onRightAction,
                accent = true
            )
        }
    }
}

fun formatDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).toInt()
    if (totalMinutes <= 0) return "< 1m"
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
