package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherRefreshPolicyTest {

    @Test
    fun initialFetch_refreshesWhenNeverFetched() {
        assertTrue(shouldRefreshWeather(lastFetchedAtMs = 0L, nowMs = 1_000L))
    }

    @Test
    fun withinTtl_doesNotRefresh() {
        val now = 1_000_000L
        assertFalse(
            shouldRefreshWeather(
                lastFetchedAtMs = now - (WEATHER_CACHE_TTL_MS - 1L),
                nowMs = now
            )
        )
        assertFalse(
            shouldRefreshWeather(
                lastFetchedAtMs = now,
                nowMs = now
            )
        )
    }

    @Test
    fun atOrPastTtl_refreshes() {
        val now = 2_000_000L
        assertTrue(
            shouldRefreshWeather(
                lastFetchedAtMs = now - WEATHER_CACHE_TTL_MS,
                nowMs = now
            )
        )
        assertTrue(
            shouldRefreshWeather(
                lastFetchedAtMs = now - WEATHER_CACHE_TTL_MS - 1L,
                nowMs = now
            )
        )
    }

    @Test
    fun forceRefresh_alwaysRefreshesEvenWithinTtl() {
        val now = 5_000L
        assertTrue(
            shouldRefreshWeather(
                lastFetchedAtMs = now,
                nowMs = now,
                forceRefresh = true
            )
        )
    }
}
