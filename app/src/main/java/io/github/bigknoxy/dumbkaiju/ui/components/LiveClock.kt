package io.github.bigknoxy.dumbkaiju.ui.components

import android.content.Context
import android.os.PowerManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * Lifecycle-scoped wall-clock ticker aligned to second (or minute) boundaries.
 *
 * Collection only runs while the owner is at least STARTED; it suspends
 * immediately when the activity is stopped so the clock never ticks with the
 * screen off.
 */
@Composable
fun LiveClockTicker(
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current,
    includeSeconds: Boolean = true
): State<Long> {
    val nowMillis = remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(lifecycleOwner, includeSeconds) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val now = System.currentTimeMillis()
                nowMillis.longValue = now
                val period = if (includeSeconds) 1_000L else 60_000L
                val untilNextBoundary = period - (now % period)
                delay(untilNextBoundary.coerceAtLeast(16L))
            }
        }
    }
    return nowMillis
}

@Composable
fun rememberIsResumed(): Boolean {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return isResumed
}

/**
 * True only while the UI is actively resumed and the device is not in battery
 * saver mode. Used to pause continuous decorative animations.
 */
@Composable
fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    val isResumed = rememberIsResumed()
    val powerManager = remember(context) {
        context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    }
    var isPowerSaveMode by remember(powerManager) {
        mutableStateOf(powerManager?.isPowerSaveMode == true)
    }
    LaunchedEffect(isResumed) {
        if (isResumed) {
            isPowerSaveMode = powerManager?.isPowerSaveMode == true
        }
    }
    return isResumed && !isPowerSaveMode
}
