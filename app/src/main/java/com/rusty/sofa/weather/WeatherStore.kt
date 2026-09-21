package com.rusty.sofa.weather

import com.rusty.sofa.data.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The one place weather is fetched and kept fresh, shared by Home and
 * Ambient Mode (previously each screen fetched its own copy, and Ambient's
 * was one-shot with no retry at all).
 *
 * Retries fast on failure (5s, 15s, 60s, then every 2 minutes) - right after
 * the Echo Show wakes, the first attempt often fails while wifi is still
 * coming back, and waiting a flat 2 minutes left "Weather unavailable" on
 * screen far longer than the actual outage. Once it works it refreshes every
 * 30 minutes. A failed refresh keeps the last good value instead of blanking
 * it, and changing the saved location restarts the loop immediately.
 */
class WeatherStore(
    private val provider: WeatherProvider,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
) {
    private val _current = MutableStateFlow<WeatherNow?>(null)
    val current: StateFlow<WeatherNow?> = _current

    private val _forecast = MutableStateFlow<List<HourlyForecast>>(emptyList())
    val forecast: StateFlow<List<HourlyForecast>> = _forecast

    fun start() {
        scope.launch {
            settingsRepository.settings
                .map { it.weatherLat to it.weatherLon }
                .distinctUntilChanged()
                .collectLatest { (lat, lon) ->
                    if (lat == null || lon == null) {
                        _current.value = null
                        _forecast.value = emptyList()
                        return@collectLatest
                    }
                    var failures = 0
                    while (true) {
                        if (fetchOnce(lat, lon)) {
                            failures = 0
                            delay(REFRESH_MILLIS)
                        } else {
                            delay(RETRY_BACKOFF_MILLIS[minOf(failures++, RETRY_BACKOFF_MILLIS.lastIndex)])
                        }
                    }
                }
        }
    }

    private suspend fun fetchOnce(lat: Double, lon: Double): Boolean {
        val weather = provider.current(lat, lon)
        if (weather != null) _current.value = weather
        val forecast = provider.forecast(lat, lon)
        if (forecast != null) _forecast.value = forecast
        return weather != null
    }

    private companion object {
        const val REFRESH_MILLIS = 30 * 60_000L
        val RETRY_BACKOFF_MILLIS = longArrayOf(5_000, 15_000, 60_000, 120_000)
    }
}
