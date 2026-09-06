package com.rusty.sofa.weather

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class WeatherNow(
    val tempF: Double,
    val tempC: Double,
    val conditionCode: Int,
    val isDay: Boolean,
)

data class HourlyForecast(
    /** Hour-of-day, 0-23, in the device's local time (Open-Meteo returns local ISO times when no explicit timezone is requested). */
    val hour: Int,
    val tempF: Double,
    val tempC: Double,
    val conditionCode: Int,
)

interface WeatherProvider {
    suspend fun current(lat: Double, lon: Double): WeatherNow?
    /** Next few hours from now, today (and rolling into tomorrow near midnight). Empty/null on any failure - same "just don't show it" degradation as [current]. */
    suspend fun forecast(lat: Double, lon: Double, hours: Int = 6): List<HourlyForecast>?
}

/**
 * Open-Meteo's forecast endpoint needs no API key and no account, which
 * matters for a device meant to just work out of the box - the only
 * network-dependent quick-glance widget on Home, so it degrades to "no
 * weather data" rather than crashing when offline.
 */
class OpenMeteoWeatherProvider : WeatherProvider {
    override suspend fun current(lat: Double, lon: Double): WeatherNow? = withContext(Dispatchers.IO) {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,is_day&temperature_unit=fahrenheit",
        )
        var conn: HttpURLConnection? = null
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().readText()
            val current = JSONObject(body).getJSONObject("current")
            val tempF = current.getDouble("temperature_2m")
            WeatherNow(
                tempF = tempF,
                tempC = (tempF - 32) * 5.0 / 9.0,
                conditionCode = current.optInt("weather_code", -1),
                isDay = current.optInt("is_day", 1) == 1,
            )
        } catch (e: IOException) {
            null
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    override suspend fun forecast(lat: Double, lon: Double, hours: Int): List<HourlyForecast>? = withContext(Dispatchers.IO) {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&hourly=temperature_2m,weather_code&temperature_unit=fahrenheit&forecast_days=2",
        )
        var conn: HttpURLConnection? = null
        try {
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 4000
                readTimeout = 4000
            }
            if (conn.responseCode !in 200..299) return@withContext null
            val body = conn.inputStream.bufferedReader().readText()
            val hourly = JSONObject(body).getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val temps = hourly.getJSONArray("temperature_2m")
            val codes = hourly.getJSONArray("weather_code")
            // Open-Meteo returns local-time ISO strings like "2026-09-06T14:00"
            // when latitude/longitude implies the timezone (no explicit tz
            // param needed) - the hour is just the substring after "T".
            val nowHourString = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH':00'"))
            val startIndex = (0 until times.length()).firstOrNull { times.getString(it) >= nowHourString } ?: 0
            (startIndex until minOf(startIndex + hours, times.length())).map { i ->
                val tempF = temps.getDouble(i)
                HourlyForecast(
                    hour = times.getString(i).substringAfter("T").substringBefore(":").toInt(),
                    tempF = tempF,
                    tempC = (tempF - 32) * 5.0 / 9.0,
                    conditionCode = codes.optInt(i, -1),
                )
            }
        } catch (e: IOException) {
            null
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}

/** WMO weather codes -> a short label, per Open-Meteo's documented code table. */
fun weatherCodeLabel(code: Int): String = when (code) {
    0 -> "Clear"
    1, 2 -> "Partly cloudy"
    3 -> "Overcast"
    45, 48 -> "Fog"
    51, 53, 55 -> "Drizzle"
    61, 63, 65 -> "Rain"
    71, 73, 75, 77 -> "Snow"
    80, 81, 82 -> "Showers"
    95, 96, 99 -> "Thunderstorm"
    else -> "—"
}
