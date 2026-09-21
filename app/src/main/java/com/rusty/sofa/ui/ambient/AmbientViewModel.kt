package com.rusty.sofa.ui.ambient

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.model.AppSettings
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.music.MusicController
import com.rusty.sofa.music.NowPlaying
import com.rusty.sofa.notifications.NoticeBoard
import com.rusty.sofa.notifications.Notice
import com.rusty.sofa.system.UserActivityTracker
import com.rusty.sofa.timer.TimerManager
import com.rusty.sofa.timer.TimerState
import com.rusty.sofa.weather.HourlyForecast
import com.rusty.sofa.weather.WeatherNow
import com.rusty.sofa.weather.WeatherStore
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AmbientUiState(
    val settings: AppSettings = AppSettings(),
    val weather: WeatherNow? = null,
    val forecast: List<HourlyForecast> = emptyList(),
    val nowPlaying: NowPlaying? = null,
    val timer: TimerState = TimerState(),
    val notices: List<Notice> = emptyList(),
)

/**
 * Read-only: Ambient has no controls beyond "tap anywhere to leave" (handled
 * by the screen). Weather comes from the shared [WeatherStore] - already
 * fetched, retried and kept fresh app-wide - instead of this screen doing its
 * own one-shot fetch on entry like it used to (which stayed blank for the
 * whole session if that single request happened to fail).
 */
class AmbientViewModel(
    settingsRepository: SettingsRepository,
    weatherStore: WeatherStore,
    private val musicController: MusicController,
    timerManager: TimerManager,
    noticeBoard: NoticeBoard,
    private val userActivityTracker: UserActivityTracker,
) : ViewModel() {

    /** Milliseconds since anyone last touched Sofa - drives the "hide album art after a while" rule. */
    fun idleMillis(): Long = userActivityTracker.idleMillis()


    private data class Environment(val weather: WeatherNow?, val forecast: List<HourlyForecast>)
    private data class Activity(val nowPlaying: NowPlaying?, val timer: TimerState, val notices: List<Notice>)

    private val environment = combine(weatherStore.current, weatherStore.forecast) { w, f -> Environment(w, f) }
    private val activity = combine(musicController.nowPlaying, timerManager.state, noticeBoard.recent) { n, t, r -> Activity(n, t, r) }

    val uiState: StateFlow<AmbientUiState> = combine(settingsRepository.settings, environment, activity) { settings, env, act ->
        AmbientUiState(settings, env.weather, env.forecast, act.nowPlaying, act.timer, act.notices)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AmbientUiState())

    init {
        // Picks up whatever the Echo Show's own media session is doing right now.
        musicController.refresh()
    }
}
