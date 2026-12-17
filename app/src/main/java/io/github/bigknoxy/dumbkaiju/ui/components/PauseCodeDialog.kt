package io.github.bigknoxy.dumbkaiju.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.bigknoxy.dumbkaiju.data.AppInfo
import io.github.bigknoxy.dumbkaiju.ui.theme.LocalKaijuPalette

@Composable
fun PauseCodeDialog(
    targetApp: AppInfo,
    expectedLength: Int,
    expectedCode: String,
    onAuthorized: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalKaijuPalette.current
    var entered by remember(targetApp.packageName, expectedLength) { mutableStateOf("") }
    var errorMessage by remember(targetApp.packageName) { mutableStateOf<String?>(null) }

    fun submitDigit(digit: String) {
        if (entered.length >= expectedLength) return
        val next = entered + digit
        errorMessage = null
        if (next.length == expectedLength) {
            if (next == expectedCode) {
                entered = next
                onAuthorized()
            } else {
                entered = ""
                errorMessage = "ACCESS DENIED // INVALID CODE"
            }
        } else {
            entered = next
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .background(palette.background)
                .border(width = (palette.borderWidthDp + 1f).dp, color = palette.accent)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "CONFIRM LAUNCH: AUTHORIZATION REQUIRED",
                style = MaterialTheme.typography.titleMedium,
                color = palette.accent
            )

            Text(
                text = "TARGET // ${targetApp.label.uppercase()}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.primary
            )

            // Digit indicator slots
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                repeat(expectedLength) { index ->
                    val filled = index < entered.length
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = palette.borderWidthDp.dp,
                                color = if (filled) palette.accent else palette.border
                            )
                            .background(palette.surface)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (filled) "*" else "_",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (filled) palette.accent else palette.muted
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage!!,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.danger,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Text(
                    text = "ENTER $expectedLength-DIGIT PAUSE CODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.muted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("CLR", "0", "DEL")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                rows.forEach { rowKeys ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowKeys.forEach { key ->
                            val isAction = key == "CLR" || key == "DEL"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(palette.surfaceElevated)
                                    .border(
                                        width = palette.borderWidthDp.dp,
                                        color = if (isAction) palette.accent else palette.border
                                    )
                                    .clickable {
                                        when (key) {
                                            "CLR" -> {
                                                entered = ""
                                                errorMessage = null
                                            }
                                            "DEL" -> {
                                                if (entered.isNotEmpty()) {
                                                    entered = entered.dropLast(1)
                                                }
                                                errorMessage = null
                                            }
                                            else -> submitDigit(key)
                                        }
                                    }
                                    .padding(vertical = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isAction) palette.accent else palette.primary
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            KaijuButton(
                label = "[ ABORT LAUNCH ]",
                onClick = onDismiss,
                accent = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
