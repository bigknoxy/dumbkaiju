package io.github.bigknoxy.dumbkaiju.wear.complication

import android.app.PendingIntent
import android.content.Intent
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.LongTextComplicationData
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import io.github.bigknoxy.dumbkaiju.wear.MainActivity
import io.github.bigknoxy.dumbkaiju.wear.data.KaijuTheme
import io.github.bigknoxy.dumbkaiju.wear.data.WearStateRepository
import io.github.bigknoxy.dumbkaiju.wear.data.WearSyncedState
import io.github.bigknoxy.dumbkaiju.wear.data.formatScreenTime

/**
 * Watch face complication provider rendering concise retro DumbKaiju status strings
 * (`PGR:ON 42m` or `ACT 1h12m`) for `SHORT_TEXT` and `LONG_TEXT` slots.
 */
class DumbKaijuComplicationService : SuspendingComplicationDataSourceService() {

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        val state = WearStateRepository(applicationContext).getCurrentState()
        return buildComplicationData(
            type = request.complicationType,
            state = state,
            tapAction = createLaunchPendingIntent()
        )
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        val previewState = WearSyncedState(
            pagerModeActive = true,
            activeTheme = KaijuTheme.SHOWA_CRT.key,
            dailyScreenTimeMinutes = 42
        )
        return buildComplicationData(
            type = type,
            state = previewState,
            tapAction = null
        )
    }

    private fun buildComplicationData(
        type: ComplicationType,
        state: WearSyncedState,
        tapAction: PendingIntent?
    ): ComplicationData? {
        val formattedTime = formatScreenTime(state.dailyScreenTimeMinutes)
        val statusText = if (state.pagerModeActive) {
            "PGR:ON $formattedTime"
        } else {
            "ACT $formattedTime"
        }

        val contentDescription = if (state.pagerModeActive) {
            "DumbKaiju Pager Mode active, daily screen time $formattedTime"
        } else {
            "DumbKaiju active mode, daily screen time $formattedTime"
        }

        val theme = KaijuTheme.fromKey(state.activeTheme)

        return when (type) {
            ComplicationType.SHORT_TEXT -> {
                ShortTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(statusText).build(),
                    contentDescription = PlainComplicationText.Builder(contentDescription).build()
                )
                    .setTapAction(tapAction)
                    .build()
            }

            ComplicationType.LONG_TEXT -> {
                LongTextComplicationData.Builder(
                    text = PlainComplicationText.Builder(statusText).build(),
                    contentDescription = PlainComplicationText.Builder(contentDescription).build()
                )
                    .setTitle(PlainComplicationText.Builder("KAIJU · ${theme.shortLabel}").build())
                    .setTapAction(tapAction)
                    .build()
            }

            else -> null
        }
    }

    private fun createLaunchPendingIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
