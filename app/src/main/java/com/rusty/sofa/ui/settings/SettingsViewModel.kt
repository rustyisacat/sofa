package com.rusty.sofa.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.automation.AutomationRepository
import com.rusty.sofa.automation.AutomationRule
import com.rusty.sofa.data.model.AppSettings
import com.rusty.sofa.data.model.CodingLayoutMode
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.LaptopConfig
import com.rusty.sofa.data.model.MovieModeConfig
import com.rusty.sofa.data.model.PomodoroConfig
import com.rusty.sofa.data.model.ReminderSettings
import com.rusty.sofa.data.model.RokuChannel
import com.rusty.sofa.data.model.RokuDevice
import com.rusty.sofa.data.model.TvSettings
import com.rusty.sofa.data.model.firstEmptySlot
import com.rusty.sofa.data.repository.CodingRepository
import com.rusty.sofa.data.repository.RokuRepository
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.network.laptop.LaptopShortcut
import com.rusty.sofa.network.roku.RokuController
import com.rusty.sofa.system.DeviceController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val pomodoroConfig: PomodoroConfig = PomodoroConfig(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val tvSettings: TvSettings = TvSettings(),
    val movieModeConfig: MovieModeConfig = MovieModeConfig(),
    val laptopConfig: LaptopConfig = LaptopConfig(),
    val rokuDevices: List<RokuDevice> = emptyList(),
    val activeRokuId: String = "",
    val automationRules: List<AutomationRule> = emptyList(),
    val codingShortcuts: List<CodingShortcut> = emptyList(),
    val laptopTestResult: String? = null,
    val codingLayoutMessage: String? = null,
    val availableChannels: List<RokuChannel> = emptyList(),
    val availableLaptopShortcuts: List<LaptopShortcut> = emptyList(),
    /** WRITE_SETTINGS is an appops-style grant Android never prompts for automatically - brightness/night-mode/automation dimming all silently no-op without it. */
    val canWriteSystemSettings: Boolean = true,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val schoolRepository: SchoolRepository,
    private val rokuRepository: RokuRepository,
    private val automationRepository: AutomationRepository,
    private val codingRepository: CodingRepository,
    private val laptopController: LaptopController,
    private val rokuController: RokuController,
    private val deviceController: DeviceController,
) : ViewModel() {

    private val _laptopTestResult = MutableStateFlow<String?>(null)
    private val _codingLayoutMessage = MutableStateFlow<String?>(null)
    // Populated on demand (see loadAvailableChannels) rather than eagerly -
    // fetching means a live network call to whatever Roku is currently
    // set as active on the shared RokuController, which only has a device
    // set once TV Mode has been entered at least once this session.
    private val _availableChannels = MutableStateFlow<List<RokuChannel>>(emptyList())
    // Same on-demand pattern as _availableChannels - a live fetch of the
    // daemon's full shortcut safelist (built-ins + anything added via the
    // desktop sofa_shortcut_manager.py GUI), each carrying the icon key
    // that GUI guessed, so "Add hotkey" doesn't have to hardcode "terminal"
    // for everything the way it used to.
    private val _availableLaptopShortcuts = MutableStateFlow<List<LaptopShortcut>>(emptyList())
    // Refreshed on demand (see refreshWriteSettingsStatus) since Android
    // grants this outside the app entirely (a system Settings screen) -
    // nothing pushes a change notification, so General settings polls it
    // while visible rather than trusting a stale value from when the
    // screen first opened.
    private val _canWriteSystemSettings = MutableStateFlow(deviceController.canWriteSettings())

    private data class GroupA(val settings: AppSettings, val pomodoro: PomodoroConfig, val reminders: ReminderSettings)
    private data class GroupB(val tv: TvSettings, val movie: MovieModeConfig, val laptop: LaptopConfig)
    private data class GroupC(val devices: List<RokuDevice>, val activeId: String, val rules: List<AutomationRule>)

    private val groupA = combine(settingsRepository.settings, schoolRepository.pomodoroConfig, settingsRepository.reminderSettings, ::GroupA)
    private val groupB = combine(settingsRepository.tvSettings, settingsRepository.movieModeConfig, settingsRepository.laptopConfig, ::GroupB)
    private val groupC = combine(rokuRepository.knownDevices, rokuRepository.activeDeviceId, automationRepository.rules, ::GroupC)

    val uiState: StateFlow<SettingsUiState> = combine(
        groupA,
        groupB,
        groupC,
        codingRepository.shortcuts,
        _laptopTestResult,
        _codingLayoutMessage,
        _availableChannels,
        _availableLaptopShortcuts,
        _canWriteSystemSettings,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val a = values[0] as GroupA
        val b = values[1] as GroupB
        val c = values[2] as GroupC
        val shortcuts = values[3] as List<CodingShortcut>
        val testResult = values[4] as String?
        val layoutMessage = values[5] as String?
        val availableChannels = values[6] as List<RokuChannel>
        val availableLaptopShortcuts = values[7] as List<LaptopShortcut>
        val canWriteSystemSettings = values[8] as Boolean
        SettingsUiState(
            settings = a.settings,
            pomodoroConfig = a.pomodoro,
            reminderSettings = a.reminders,
            tvSettings = b.tv,
            movieModeConfig = b.movie,
            laptopConfig = b.laptop,
            rokuDevices = c.devices,
            activeRokuId = c.activeId,
            automationRules = c.rules,
            codingShortcuts = shortcuts,
            laptopTestResult = testResult,
            codingLayoutMessage = layoutMessage,
            availableChannels = availableChannels,
            availableLaptopShortcuts = availableLaptopShortcuts,
            canWriteSystemSettings = canWriteSystemSettings,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SettingsUiState())

    /** Re-checks WRITE_SETTINGS - call while General settings is visible, since Android grants/revokes this from its own Settings screen with no callback into the app. */
    fun refreshWriteSettingsStatus() {
        _canWriteSystemSettings.value = deviceController.canWriteSettings()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepository.updateSettings(transform) }
    fun updatePomodoro(config: PomodoroConfig) = viewModelScope.launch { schoolRepository.savePomodoroConfig(config) }
    fun updateReminders(transform: (ReminderSettings) -> ReminderSettings) =
        viewModelScope.launch { settingsRepository.updateReminderSettings(transform) }
    fun updateTvSettings(transform: (TvSettings) -> TvSettings) = viewModelScope.launch { settingsRepository.updateTvSettings(transform) }

    /** Fetches the active Roku's real installed-app list for the quick-launch picker - empty if TV Mode hasn't set an active device yet this session. */
    fun loadAvailableChannels() = viewModelScope.launch { _availableChannels.value = rokuController.listChannels() }

    /** Adds/removes [channelId] from TvSettings.favoriteChannelIds, appending new favorites in the order they're picked. */
    fun toggleFavoriteChannel(channelId: String) {
        viewModelScope.launch {
            settingsRepository.updateTvSettings { tv ->
                val current = tv.favoriteChannelIds
                tv.copy(favoriteChannelIds = if (channelId in current) current - channelId else current + channelId)
            }
        }
    }
    fun updateMovieMode(transform: (MovieModeConfig) -> MovieModeConfig) =
        viewModelScope.launch { settingsRepository.updateMovieModeConfig(transform) }

    fun updateLaptopConfig(host: String, port: Int, token: String) {
        viewModelScope.launch {
            settingsRepository.updateLaptopConfig { it.copy(host = host, port = port, pairingToken = token) }
            laptopController.configure(host, port, token)
        }
    }

    fun testLaptopConnection() {
        viewModelScope.launch {
            val ok = laptopController.testConnection()
            _laptopTestResult.value = if (ok) "Connected" else "Could not reach laptop"
            settingsRepository.updateLaptopConfig { it.copy(paired = ok) }
        }
    }

    fun renameRoku(id: String, nickname: String) = viewModelScope.launch { rokuRepository.rename(id, nickname) }
    fun forgetRoku(id: String) = viewModelScope.launch { rokuRepository.forget(id) }
    fun setActiveRoku(id: String) = viewModelScope.launch { rokuRepository.setActive(id) }

    fun toggleAutomation(id: String, enabled: Boolean) = viewModelScope.launch { automationRepository.setEnabled(id, enabled) }
    fun deleteAutomation(id: String) = viewModelScope.launch { automationRepository.delete(id) }
    fun addSuggestedAutomation(rule: AutomationRule) = viewModelScope.launch { automationRepository.upsert(rule) }

    /** Fetches the daemon's live shortcut list (with icons) for the "Add hotkey" picker. */
    fun loadAvailableLaptopShortcuts() = viewModelScope.launch { _availableLaptopShortcuts.value = laptopController.listShortcuts() }

    fun addCodingShortcut(label: String, shortcutKey: String, icon: String) {
        viewModelScope.launch {
            val visible = codingRepository.shortcuts.first().filterNot { it.hidden }
            val layoutMode = CodingLayoutMode.fromName(settingsRepository.settings.first().codingLayoutMode)
            val slot = layoutMode.firstEmptySlot(visible)
            codingRepository.upsert(
                CodingShortcut(
                    id = codingRepository.newId(),
                    label = label,
                    shortcutKey = shortcutKey,
                    icon = icon,
                    page = slot?.first ?: 0,
                    slot = slot?.second ?: 0,
                    // The grid is full: keep it hidden rather than silently
                    // overwriting whatever else already occupies (0, 0) -
                    // the user can free a slot and un-hide it from here.
                    hidden = slot == null,
                ),
            )
        }
    }
    fun setCodingShortcutHidden(id: String, hidden: Boolean) = viewModelScope.launch { codingRepository.setHidden(id, hidden) }
    fun deleteCodingShortcut(id: String) = viewModelScope.launch { codingRepository.delete(id) }
    fun resetCodingShortcuts() = viewModelScope.launch { codingRepository.resetToDefaults() }

    /** Switches the grid density and re-flows existing placements into it in one step - see [CodingRepository.remapToLayout]. */
    fun setCodingLayoutMode(mode: CodingLayoutMode) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(codingLayoutMode = mode.name) }
            val hiddenCount = codingRepository.remapToLayout(mode)
            _codingLayoutMessage.value = if (hiddenCount > 0) {
                "$hiddenCount shortcut${if (hiddenCount == 1) "" else "s"} hidden - not enough room in this layout"
            } else {
                null
            }
        }
    }
}
