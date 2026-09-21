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
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.network.laptop.LaptopConnState
import com.rusty.sofa.network.laptop.LaptopStatus
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.system.NetworkStatus
import com.rusty.sofa.system.NetworkStatusMonitor
import com.rusty.sofa.system.UserActivityTracker
import com.rusty.sofa.timer.TimerManager
import com.rusty.sofa.timer.TimerState
import com.rusty.sofa.weather.HourlyForecast
import com.rusty.sofa.weather.WeatherNow
import com.rusty.sofa.weather.WeatherStore
import com.rusty.sofa.notifications.Notice
import com.rusty.sofa.notifications.NoticeBoard
import kotlinx.coroutines.delay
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
    /** Null when no laptop is paired at all (blank host) - Home hides the row entirely rather than showing a permanent "offline". */
    val laptop: LaptopUi? = null,
    /**
     * False until the first real emission from the saved settings/repositories.
     * Until then every field above is a placeholder default ("Offline", "no
     * location set", no laptop) that looks like real - and alarming - data
     * loss, so Home draws nothing rather than showing them.
     */
    val loaded: Boolean = false,
    /** Forwarded laptop notifications, oldest first (see NoticeBoard). */
    val notices: List<Notice> = emptyList(),
)

data class LaptopUi(val online: Boolean, val status: LaptopStatus?)

class HomeViewModel(
    private val settingsRepository: SettingsRepository,
    schoolRepository: SchoolRepository,
    rokuRepository: RokuRepository,
    private val deviceController: DeviceController,
    private val networkStatusMonitor: NetworkStatusMonitor,
    private val timerManager: TimerManager,
    weatherStore: WeatherStore,
    private val musicController: MusicController,
    val automationEngine: AutomationEngine,
    private val laptopController: LaptopController,
    val noticeBoard: NoticeBoard,
    private val userActivityTracker: UserActivityTracker,
) : ViewModel() {

    /** True while "Stay on" is active (see UserActivityTracker.holding). */
    val holding: StateFlow<Boolean> = userActivityTracker.holding

    fun toggleHolding() = userActivityTracker.setHolding(!userActivityTracker.holding.value)


    private val _weather = weatherStore.current
    private val _forecast = weatherStore.forecast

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

    private val laptopUi = combine(
        settingsRepository.laptopConfig,
        laptopController.connState,
        laptopController.lastKnownStatus,
    ) { config, conn, status ->
        if (config.host.isBlank()) null else LaptopUi(conn == LaptopConnState.CONNECTED, status)
    }

    private data class NowAndLaptop(val nowPlaying: NowPlaying?, val laptop: LaptopUi?, val notices: List<Notice>)

    private val nowAndLaptop = combine(musicController.nowPlaying, laptopUi, noticeBoard.recent) { np, l, n -> NowAndLaptop(np, l, n) }

    val uiState: StateFlow<HomeUiState> = combine(
        settingsRepository.settings,
        modeTimerWeather,
        rokuAndAssignment,
        nowAndLaptop,
    ) { settings, mtw, ra, nl ->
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
            nowPlaying = nl.nowPlaying,
            nextAssignmentName = ra.nextAssignmentName,
            laptop = nl.laptop,
            loaded = true,
            notices = nl.notices,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    init {
        refreshDeviceStatus()
        musicController.refresh()
        viewModelScope.launch {
            // Home's laptop row + the daemon learning where Sofa lives (it
            // records the source address of authorized requests) both hang
            // off this periodic poll - previously only Coding Mode polled.
            while (true) {
                laptopController.refreshStatus()
                delay(30_000)
            }
        }
    }

    fun saveHomeLayout(layout: com.rusty.sofa.data.model.HomeLayout) {
        viewModelScope.launch { settingsRepository.updateSettings { it.copy(homeLayout = layout) } }
    }

    fun refreshDeviceStatus() {
        networkStatusMonitor.refresh()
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
