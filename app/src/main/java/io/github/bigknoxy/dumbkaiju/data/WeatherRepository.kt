package io.github.bigknoxy.dumbkaiju.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

const val WEATHER_CACHE_TTL_MS: Long = 15 * 60_000L

fun shouldRefreshWeather(
    lastFetchedAtMs: Long,
    nowMs: Long,
    ttlMs: Long = WEATHER_CACHE_TTL_MS,
    forceRefresh: Boolean = false
): Boolean = forceRefresh ||
    lastFetchedAtMs <= 0L ||
    (nowMs - lastFetchedAtMs) >= ttlMs

data class ForecastDay(
    val dayLabel: String,
    val conditionLabel: String,
    val highTempF: Int,
    val lowTempF: Int
)

data class WeatherData(
    val currentTempF: Int,
    val currentCondition: String,
    val todayHighF: Int,
    val todayLowF: Int,
    val extendedDays: List<ForecastDay>,
    val usingDefaultLocation: Boolean,
    val feelsLikeF: Int? = null,
    val windSpeedMph: Int? = null,
    val precipProbPct: Int? = null
)

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Ready(val data: WeatherData) : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

class WeatherRepository(private val context: Context) {

    suspend fun getWeather(forceRefresh: Boolean = false): WeatherUiState = withContext(Dispatchers.IO) {
        val (lat, lon, usingDefault) = resolveCoordinates()
        val now = System.currentTimeMillis()
        val cached = sharedCachedWeather
        if (cached != null &&
            sharedCachedUsedDefault == usingDefault &&
            !shouldRefreshWeather(sharedCachedAtMs, now, WEATHER_CACHE_TTL_MS, forceRefresh)
        ) {
            return@withContext WeatherUiState.Ready(cached)
        }

        val urlString =
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,apparent_temperature,wind_speed_10m,precipitation_probability" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&temperature_unit=fahrenheit&wind_speed_unit=mph&forecast_days=4&timezone=auto"

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Cache-Control", "no-cache")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext cached?.let { WeatherUiState.Ready(it) }
                    ?: WeatherUiState.Error("HTTP $code")
            }

            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val parsed = parseWeatherResponse(body, usingDefault)
            sharedCachedWeather = parsed
            sharedCachedAtMs = System.currentTimeMillis()
            sharedCachedUsedDefault = usingDefault
            WeatherUiState.Ready(parsed)
        } catch (e: Exception) {
            cached?.let { WeatherUiState.Ready(it) }
                ?: WeatherUiState.Error(e.message?.uppercase(Locale.US)?.take(28) ?: "OFFLINE")
        } finally {
            connection?.disconnect()
        }
    }

    @SuppressLint("MissingPermission")
    private fun resolveCoordinates(): Triple<Double, Double, Boolean> {
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasCoarse && !hasFine) {
            return Triple(DEFAULT_LATITUDE, DEFAULT_LONGITUDE, true)
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return Triple(DEFAULT_LATITUDE, DEFAULT_LONGITUDE, true)

        val candidates = buildList<Location> {
            runCatching { locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }
                .getOrNull()?.let(::add)
            runCatching { locationManager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER) }
                .getOrNull()?.let(::add)
            if (hasFine) {
                runCatching { locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER) }
                    .getOrNull()?.let(::add)
            }
        }

        val best = candidates.maxByOrNull { it.time }
        return if (best != null) {
            Triple(best.latitude, best.longitude, false)
        } else {
            Triple(DEFAULT_LATITUDE, DEFAULT_LONGITUDE, true)
        }
    }

    private fun parseWeatherResponse(jsonBody: String, usingDefaultLocation: Boolean): WeatherData {
        val root = JSONObject(jsonBody)
        val current = root.getJSONObject("current")
        val currentTempF = current.getDouble("temperature_2m").roundToInt()
        val currentCode = current.getInt("weather_code")
        val feelsLikeF = current.optDoubleOrNull("apparent_temperature")?.roundToInt()
        val windSpeedMph = current.optDoubleOrNull("wind_speed_10m")?.roundToInt()
        val precipProbPct = current.optDoubleOrNull("precipitation_probability")?.roundToInt()

        val daily = root.getJSONObject("daily")
        val times = daily.getJSONArray("time")
        val codes = daily.getJSONArray("weather_code")
        val maxTemps = daily.getJSONArray("temperature_2m_max")
        val minTemps = daily.getJSONArray("temperature_2m_min")

        val todayHighF = if (maxTemps.length() > 0) maxTemps.getDouble(0).roundToInt() else currentTempF
        val todayLowF = if (minTemps.length() > 0) minTemps.getDouble(0).roundToInt() else currentTempF

        val inputDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayNameFormat = SimpleDateFormat("EEE", Locale.US)

        val extended = ArrayList<ForecastDay>(3)
        val count = minOf(times.length(), codes.length(), maxTemps.length(), minTemps.length())
        for (i in 1 until minOf(count, 4)) {
            val rawDate = times.optString(i, "")
            val parsedDate = runCatching { inputDateFormat.parse(rawDate) }.getOrNull()
            val dayLabel = if (parsedDate != null) {
                dayNameFormat.format(parsedDate).uppercase(Locale.US)
            } else {
                "D+$i"
            }
            extended.add(
                ForecastDay(
                    dayLabel = dayLabel,
                    conditionLabel = mapWmoCode(codes.getInt(i)),
                    highTempF = maxTemps.getDouble(i).roundToInt(),
                    lowTempF = minTemps.getDouble(i).roundToInt()
                )
            )
        }

        return WeatherData(
            currentTempF = currentTempF,
            currentCondition = mapWmoCode(currentCode),
            todayHighF = todayHighF,
            todayLowF = todayLowF,
            extendedDays = extended,
            usingDefaultLocation = usingDefaultLocation,
            feelsLikeF = feelsLikeF,
            windSpeedMph = windSpeedMph,
            precipProbPct = precipProbPct
        )
    }

    private fun JSONObject.optDoubleOrNull(key: String): Double? {
        if (!has(key) || isNull(key)) return null
        val value = optDouble(key, Double.NaN)
        return if (value.isNaN()) null else value
    }

    companion object {
        private const val USER_AGENT = "DumbKaiju-Android"
        private const val DEFAULT_LATITUDE = 35.6762
        private const val DEFAULT_LONGITUDE = 139.6503

        @Volatile
        private var sharedCachedWeather: WeatherData? = null

        @Volatile
        private var sharedCachedAtMs: Long = 0L

        @Volatile
        private var sharedCachedUsedDefault: Boolean = true

        fun mapWmoCode(code: Int): String = when (code) {
            0 -> "CLEAR"
            1, 2 -> "PARTLY CLOUDY"
            3 -> "OVERCAST"
            45, 48 -> "FOG"
            51, 53, 55, 56, 57,
            61, 63, 65, 66, 67,
            80, 81, 82 -> "RAIN"
            71, 73, 75, 77,
            85, 86 -> "SNOW"
            95, 96, 99 -> "STORM"
            else -> "OVERCAST"
        }
    }
}
