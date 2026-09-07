package com.rusty.sofa.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.automation.AutomationEngine
import com.rusty.sofa.data.model.AppSettings
import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.repository.RokuRepository
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.music.MusicController
import com.rusty.sofa.music.NowPlaying
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.system.NetworkStatus
import com.rusty.sofa.system.NetworkStatusMonitor
import com.rusty.sofa.timer.TimerManager
import com.rusty.sofa.timer.TimerState
import com.rusty.sofa.weather.HourlyForecast
import com.rusty.sofa.weather.WeatherNow
import com.rusty.sofa.weather.WeatherProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val settings: AppSettings = AppSettings(),
    val mode: SofaMode = SofaMode.HOME,
    val network: NetworkStatus = NetworkStatus(false, false),
    val batteryPercent: Int = 100,
    val charging: Boolean = false,
    val timer: TimerState = TimerState(),
    val weather: WeatherNow? = null,
    val forecast: List<HourlyForecast> = emptyList(),
    val activeRoku: RokuDevice? = null,
    val nowPlaying: NowPlaying? = null,
    val nextAssignmentName: String? = null,
)

class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    schoolRepository: SchoolRepository,
    rokuRepository: RokuRepository,
    private val deviceController: DeviceController,
    private val networkStatusMonitor: NetworkStatusMonitor,
    private val timerManager: TimerManager,
    private val weatherProvider: WeatherProvider,
    private val musicController: MusicController,
    val automationEngine: AutomationEngine,
) : ViewModel() {

    private val _weather = MutableStateFlow<WeatherNow?>(null)
    private val _forecast = MutableStateFlow<List<HourlyForecast>>(emptyList())

    private data class ModeTimerWeather(val mode: SofaMode, val timer: TimerState, val weather: WeatherNow?, val forecast: List<HourlyForecast>)
    private data class RokuAndAssignment(val device: RokuDevice?, val nextAssignmentName: String?)

    private val modeTimerWeather = combine(
        settingsRepository.currentMode,
        timerManager.state,
        _weather,
        _forecast,
    ) { mode, timer, weather, forecast -> ModeTimerWeather(mode, timer, weather, forecast) }

    private val rokuAndAssignment = combine(
        rokuRepository.knownDevices,
        rokuRepository.activeDeviceId,
        schoolRepository.assignments,
    ) { devices, activeId, assignments ->
        val next = assignments.filterNot { it.completed }
            .minByOrNull { it.dueDateEpochDay * 10_000 + it.dueTimeMinutes }
        RokuAndAssignment(devices.firstOrNull { it.id == activeId }, next?.name)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.settings,
        modeTimerWeather,
        rokuAndAssignment,
        musicController.nowPlaying,
    ) { settings, mtw, ra, nowPlaying ->
        HomeUiState(
            settings = settings,
            mode = mtw.mode,
            network = networkStatusMonitor.status.value,
            batteryPercent = deviceController.batteryPercent(),
            charging = deviceController.isCharging(),
            timer = mtw.timer,
            weather = mtw.weather,
            forecast = mtw.forecast,
            activeRoku = ra.device,
            nowPlaying = nowPlaying,
            nextAssignmentName = ra.nextAssignmentName,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    init {
        refreshDeviceStatus()
        refreshWeather()
        musicController.refresh()
    }

    fun refreshDeviceStatus() {
        networkStatusMonitor.refresh()
    }

    fun refreshWeather() {
        // uiState.value can't be trusted here: it's a stateIn-backed flow
        // seeded with a default HomeUiState() until the upstream combine
        // actually emits, which hasn't happened yet when this runs from
        // init{} - reading it synchronously always saw null lat/lon and
        // silently no-opped, so weather never loaded on a fresh launch.
        // Read the settings straight from the repository instead.
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val lat = settings.weatherLat
            val lon = settings.weatherLon
            if (lat == null || lon == null) return@launch
            launch { _weather.value = weatherProvider.current(lat, lon) }
            launch { _forecast.value = weatherProvider.forecast(lat, lon) ?: emptyList() }
        }
    }

    fun setMode(mode: SofaMode) {
        viewModelScope.launch {
            settingsRepository.setCurrentMode(mode)
            automationEngine.onModeEntered(mode)
        }
    }

    fun setBrightness(fraction: Float) = deviceController.setScreenBrightness(fraction)
    fun getBrightness(): Float = deviceController.getScreenBrightness()
    fun setVolume(fraction: Float) = deviceController.setMediaVolume(fraction)
    fun getVolume(): Float = deviceController.getMediaVolumeFraction()
    fun toggleMute() = deviceController.setMuted(!deviceController.isMuted())
    fun isMuted() = deviceController.isMuted()

    fun playPauseTrack() {
        musicController.playPause()
        musicController.refresh()
    }
    fun nextTrack() {
        musicController.next()
        musicController.refresh()
    }
    fun previousTrack() {
        musicController.previous()
        musicController.refresh()
    }

    fun toggleNightMode() {
        viewModelScope.launch {
            settingsRepository.updateSettings { current ->
                val nightNow = current.themeMode == com.rusty.sofa.data.model.ThemeMode.NIGHT.name
                current.copy(
                    themeMode = if (nightNow) com.rusty.sofa.data.model.ThemeMode.DARK.name
                    else com.rusty.sofa.data.model.ThemeMode.NIGHT.name,
                )
            }
        }
    }
}
