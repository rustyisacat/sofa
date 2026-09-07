package com.rusty.sofa.ui.ambient

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.model.AppSettings
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.music.MusicController
import com.rusty.sofa.music.NowPlaying
import com.rusty.sofa.weather.WeatherNow
import com.rusty.sofa.weather.WeatherProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AmbientUiState(
    val settings: AppSettings = AppSettings(),
    val weather: WeatherNow? = null,
    val nowPlaying: NowPlaying? = null,
)

/**
 * Deliberately minimal - Ambient Mode has no controls of its own beyond
 * "tap anywhere to leave" (handled by the screen, not this ViewModel), so
 * there's nothing here but the handful of read-only values the display
 * needs. Weather is fetched once on entry (same one-shot pattern as
 * HomeViewModel.refreshWeather) rather than kept continuously fresh -
 * Ambient is only ever shown for a bounded stretch before either a touch
 * dismisses it or the screen would otherwise sleep.
 */
class AmbientViewModel(
    private val settingsRepository: SettingsRepository,
    private val weatherProvider: WeatherProvider,
    musicController: MusicController,
) : ViewModel() {

    private val _weather = MutableStateFlow<WeatherNow?>(null)

    val uiState: StateFlow<AmbientUiState> = combine(
        settingsRepository.settings,
        _weather,
        musicController.nowPlaying,
    ) { settings, weather, nowPlaying ->
        AmbientUiState(settings = settings, weather = weather, nowPlaying = nowPlaying)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AmbientUiState())

    init {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val lat = settings.weatherLat
            val lon = settings.weatherLon
            if (lat != null && lon != null) {
                _weather.value = weatherProvider.current(lat, lon)
            }
        }
    }
}
