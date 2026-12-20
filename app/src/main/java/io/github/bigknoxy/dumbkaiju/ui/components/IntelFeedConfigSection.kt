package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bigknoxy.dumbkaiju.data.LauncherSettings
import io.github.bigknoxy.dumbkaiju.data.sanitizeCustomFeedUrl
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntelFeedConfigSection(
    selectedTopics: Set<String>,
    keywords: List<String>,
    customUrls: List<String>,
    onToggleTopic: (String) -> Unit,
    onAddKeyword: (String) -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onAddCustomUrl: (String) -> Unit,
    onRemoveCustomUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalKaijuPalette.current
    var keywordDraft by remember { mutableStateOf("") }
    var customUrlDraft by remember { mutableStateOf("") }
    var urlError by remember { mutableStateOf<String?>(null) }

    fun submitKeyword() {
        val trimmed = keywordDraft.trim()
        if (trimmed.isNotEmpty()) {
            onAddKeyword(trimmed)
            keywordDraft = ""
        }
    }

    fun submitCustomUrl() {
        val cleaned = sanitizeCustomFeedUrl(customUrlDraft)
        if (cleaned == null) {
            urlError = "INVALID URL: USE http:// OR https://"
        } else {
            urlError = null
            onAddCustomUrl(cleaned)
            customUrlDraft = ""
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Topic toggle chips
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "TOPICS (${selectedTopics.size}/${LauncherSettings.AVAILABLE_INTEL_TOPICS.size})",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LauncherSettings.AVAILABLE_INTEL_TOPICS.forEach { topic ->
                    val active = topic in selectedTopics
                    Box(
                        modifier = Modifier
                            .background(if (active) palette.accent else palette.surfaceElevated)
                            .border(
                                width = palette.borderWidthDp.dp,
                                color = if (active) palette.accent else palette.border
                            )
                            .clickable { onToggleTopic(topic) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (active) "[*] $topic" else topic,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (active) palette.onPrimary else palette.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Custom keywords
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "CUSTOM KEYWORDS (${keywords.size})",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RetroTextInputBox(
                    value = keywordDraft,
                    onValueChange = { keywordDraft = it.take(48) },
                    placeholder = "KAIJU, AI, LINUX...",
                    onDone = ::submitKeyword,
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[+ KEYWORD]",
                    onClick = ::submitKeyword,
                    accent = true,
                    enabled = keywordDraft.trim().isNotEmpty(),
                    horizontalPadding = 8.dp
                )
            }
            if (keywords.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    keywords.forEach { keyword ->
                        Box(
                            modifier = Modifier
                                .background(palette.surfaceElevated)
                                .border(width = palette.borderWidthDp.dp, color = palette.accent)
                                .clickable { onRemoveKeyword(keyword) }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${keyword.uppercase(Locale.US)} [X]",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Custom RSS URLs
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "CUSTOM RSS URLS (${customUrls.size})",
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RetroTextInputBox(
                    value = customUrlDraft,
                    onValueChange = {
                        customUrlDraft = it.take(256)
                        urlError = null
                    },
                    placeholder = "https://example.com/rss.xml",
                    keyboardType = KeyboardType.Uri,
                    onDone = ::submitCustomUrl,
                    modifier = Modifier.weight(1f)
                )
                KaijuButton(
                    label = "[+ RSS URL]",
                    onClick = ::submitCustomUrl,
                    accent = true,
                    enabled = customUrlDraft.trim().isNotEmpty(),
                    horizontalPadding = 8.dp
                )
            }
            if (urlError != null) {
                Text(
                    text = urlError!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.danger
                )
            }
            if (customUrls.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    customUrls.forEach { feedUrl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.surfaceElevated)
                                .border(width = palette.borderWidthDp.dp, color = palette.border)
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = feedUrl,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Text(
                                text = "[X]",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.accent,
                                modifier = Modifier.clickable { onRemoveCustomUrl(feedUrl) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RetroTextInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val palette = LocalKaijuPalette.current
    Box(
        modifier = modifier
            .background(palette.surfaceElevated)
            .border(width = palette.borderWidthDp.dp, color = palette.border)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.labelSmall,
                color = palette.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.primary),
            cursorBrush = SolidColor(palette.primary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
