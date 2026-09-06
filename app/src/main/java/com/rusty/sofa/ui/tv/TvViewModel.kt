package com.rusty.sofa.ui.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.model.ClockFormat
import com.rusty.sofa.data.model.RokuChannel
import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.data.model.RokuState
import com.rusty.sofa.data.model.TvSettings
import com.rusty.sofa.data.model.MovieModeConfig
import com.rusty.sofa.data.repository.RokuRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.data.model.KnownRokuChannels
import com.rusty.sofa.network.roku.RokuController
import com.rusty.sofa.network.roku.RokuDiscoveryService
import com.rusty.sofa.smarthome.SmartHomeController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.timer.TimerKind
import com.rusty.sofa.timer.TimerManager
import com.rusty.sofa.timer.TimerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TvScreenState { LOADING, DISCOVERING, NO_DEVICES, SELECT_DEVICE, REMOTE }

data class TvUiState(
    val screen: TvScreenState = TvScreenState.LOADING,
    val knownDevices: List<RokuDevice> = emptyList(),
    val rokuState: RokuState = RokuState(),
    val tvSettings: TvSettings = TvSettings(),
    val movieModeConfig: MovieModeConfig = MovieModeConfig(),
    val timer: TimerState = TimerState(),
    val channels: List<RokuChannel> = KnownRokuChannels.DEFAULTS,
    val clockFormat: String = ClockFormat.H12.name,
)

class TvViewModel(
    private val rokuRepository: RokuRepository,
    val rokuController: RokuController,
    private val rokuDiscoveryService: RokuDiscoveryService,
    private val settingsRepository: SettingsRepository,
    private val timerManager: TimerManager,
    private val deviceController: DeviceController,
    private val smartHomeController: SmartHomeController,
) : ViewModel() {

    private val _screen = MutableStateFlow(TvScreenState.LOADING)
    private val _channelsOverride = MutableStateFlow<List<RokuChannel>?>(null)

    val uiState: StateFlow<TvUiState> = combine(
        _screen,
        rokuRepository.knownDevices,
        rokuController.state,
        settingsRepository.tvSettings,
        settingsRepository.movieModeConfig,
        timerManager.state,
        _channelsOverride,
        settingsRepository.settings,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        TvUiState(
            screen = values[0] as TvScreenState,
            knownDevices = values[1] as List<RokuDevice>,
            rokuState = values[2] as RokuState,
            tvSettings = values[3] as TvSettings,
            movieModeConfig = values[4] as MovieModeConfig,
            timer = values[5] as TimerState,
            // Real apps fetched from the Roku (see loadChannels()) once
            // available, falling back to KnownRokuChannels.DEFAULTS until
            // then - previously this fetch was never actually wired into
            // uiState, so the app grid silently never reflected it.
            channels = (values[6] as List<RokuChannel>?) ?: KnownRokuChannels.DEFAULTS,
            clockFormat = (values[7] as com.rusty.sofa.data.model.AppSettings).clockFormat,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TvUiState())

    fun enterTvMode() {
        viewModelScope.launch {
            val activeId = rokuRepository.activeDeviceId.first()
            val known = rokuRepository.knownDevices.first()
            val active = known.firstOrNull { it.id == activeId }
            if (active != null) {
                rokuController.setActiveDevice(active)
                rokuController.startPolling()
                _screen.value = TvScreenState.REMOTE
            } else {
                rescan()
            }
        }
    }

    fun leaveTvMode() {
        rokuController.stopPolling()
    }

    fun rescan() {
        viewModelScope.launch {
            _screen.value = TvScreenState.DISCOVERING
            val found = rokuDiscoveryService.discover()
            rokuRepository.mergeDiscovered(found)
            val known = rokuRepository.knownDevices.first()
            when {
                known.isEmpty() -> _screen.value = TvScreenState.NO_DEVICES
                known.size == 1 -> selectDevice(known.first())
                else -> _screen.value = TvScreenState.SELECT_DEVICE
            }
        }
    }

    fun selectDevice(device: RokuDevice) {
        viewModelScope.launch {
            rokuRepository.setActive(device.id)
            rokuController.setActiveDevice(device)
            rokuController.startPolling()
            _screen.value = TvScreenState.REMOTE
        }
    }

    fun addManualIp(ip: String) {
        viewModelScope.launch {
            _screen.value = TvScreenState.DISCOVERING
            val device = rokuDiscoveryService.probeManual(ip)
            if (device != null) {
                rokuRepository.addManual(device)
                selectDevice(device)
            } else {
                _screen.value = if (rokuRepository.knownDevices.first().isEmpty()) TvScreenState.NO_DEVICES else TvScreenState.SELECT_DEVICE
            }
        }
    }

    fun showDeviceList() {
        _screen.value = TvScreenState.SELECT_DEVICE
    }

    fun sendKey(key: String) = viewModelScope.launch { rokuController.sendKey(key) }

    fun sendText(text: String) = viewModelScope.launch { rokuController.sendText(text) }

    fun launchChannel(channelId: String) = viewModelScope.launch { rokuController.launchChannel(channelId) }

    fun loadChannels() {
        viewModelScope.launch {
            val fetched = rokuController.listChannels()
            if (fetched.isNotEmpty()) {
                _channelsOverride.value = fetched
            }
        }
    }

    fun startWatchTimer(minutes: Int) = timerManager.startCountdown(minutes * 60_000L, "Watch timer", TimerKind.WATCH)
    fun cancelWatchTimer() = timerManager.reset()

    fun movieMode() {
        viewModelScope.launch {
            val config = settingsRepository.movieModeConfig.first()
            val device = rokuRepository.knownDevices.first().firstOrNull { it.id == config.rokuDeviceId }
            if (device != null) selectDevice(device)
            if (config.channelId.isNotBlank()) rokuController.launchChannel(config.channelId)
            deviceController.setMediaVolume(config.volume / 100f)
            deviceController.setScreenBrightness(config.brightness / 100f)
            if (config.watchTimerMinutes > 0) startWatchTimer(config.watchTimerMinutes)
        }
    }

    fun doneWatching() {
        viewModelScope.launch {
            timerManager.reset()
            deviceController.setScreenBrightness(0.5f)
        }
    }
}
