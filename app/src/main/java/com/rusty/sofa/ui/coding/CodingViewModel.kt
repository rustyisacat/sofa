package com.rusty.sofa.ui.coding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.model.CodingLayoutMode
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.repository.CodingRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.network.laptop.LaptopConnState
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.network.laptop.LaptopStatus
import com.rusty.sofa.system.DeviceController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CodingUiState(
    val shortcuts: List<CodingShortcut> = emptyList(),
    val connState: LaptopConnState = LaptopConnState.OFFLINE,
    val status: LaptopStatus? = null,
    val layoutMode: CodingLayoutMode = CodingLayoutMode.DEFAULT,
)

/** Session-only editor state - not persisted, resets each time Coding Mode is (re)entered. */
data class CodingEditState(
    val page: Int = 0,
    val editMode: Boolean = false,
    val selectedId: String? = null,
    /** Non-null while the "place a hidden shortcut here" picker is open, holding its target slot. */
    val pickerTarget: Pair<Int, Int>? = null,
)

class CodingViewModel(
    private val codingRepository: CodingRepository,
    private val laptopController: LaptopController,
    private val settingsRepository: SettingsRepository,
    private val deviceController: DeviceController,
) : ViewModel() {

    val uiState: StateFlow<CodingUiState> = combine(
        codingRepository.shortcuts,
        laptopController.connState,
        laptopController.lastKnownStatus,
        settingsRepository.settings.map { CodingLayoutMode.fromName(it.codingLayoutMode) },
    ) { shortcuts, connState, status, layoutMode ->
        CodingUiState(shortcuts = shortcuts, connState = connState, status = status, layoutMode = layoutMode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CodingUiState())

    private val _editState = MutableStateFlow(CodingEditState())
    val editState: StateFlow<CodingEditState> = _editState

    private val _lastRun = MutableStateFlow<String?>(null)
    val lastRunMessage: StateFlow<String?> = _lastRun

    private var pollJob: Job? = null

    fun enterCodingMode() {
        viewModelScope.launch { laptopController.refreshStatus() }
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                laptopController.refreshStatus()
                delay(10_000)
            }
        }
    }

    fun leaveCodingMode() {
        pollJob?.cancel()
    }

    fun run(shortcut: CodingShortcut) {
        if (shortcut.shortcutKey.startsWith(SOFA_LOCAL_PREFIX)) {
            runLocal(shortcut)
            return
        }
        viewModelScope.launch {
            val ok = laptopController.runShortcut(shortcut.shortcutKey)
            _lastRun.value = if (ok) "${shortcut.label} sent" else "${shortcut.label} failed - check laptop link"
        }
    }

    /** Shortcuts that act on the Echo Show itself rather than the laptop. */
    private fun runLocal(shortcut: CodingShortcut) {
        val step = 0.1f
        val current = deviceController.getScreenBrightness()
        val next = when (shortcut.shortcutKey.removePrefix(SOFA_LOCAL_PREFIX)) {
            "brightness_up" -> current + step
            "brightness_down" -> current - step
            else -> {
                _lastRun.value = "${shortcut.label}: unknown local action"
                return
            }
        }.coerceIn(0.05f, 1f)
        deviceController.setScreenBrightness(next)
        _lastRun.value = "Echo brightness ${(next * 100).toInt()}%"
    }

    fun nextPage() {
        val lastPage = uiState.value.layoutMode.pageCount - 1
        _editState.update { it.copy(page = (it.page + 1).coerceAtMost(lastPage), selectedId = null, pickerTarget = null) }
    }

    fun prevPage() {
        _editState.update { it.copy(page = (it.page - 1).coerceAtLeast(0), selectedId = null, pickerTarget = null) }
    }

    fun toggleEditMode() {
        _editState.update { CodingEditState(page = it.page, editMode = !it.editMode) }
    }

    /** Tap on a filled tile while editing: first tap selects it, a second tap on another tile swaps them, tapping itself again deselects. */
    fun onEditTapFilled(shortcut: CodingShortcut) {
        val current = _editState.value
        val selectedId = current.selectedId
        if (selectedId == null) {
            _editState.update { it.copy(selectedId = shortcut.id, pickerTarget = null) }
        } else if (selectedId == shortcut.id) {
            _editState.update { it.copy(selectedId = null) }
        } else {
            viewModelScope.launch { codingRepository.swapPlacement(selectedId, shortcut.id) }
            _editState.update { it.copy(selectedId = null) }
        }
    }

    /** Tap on an empty slot while editing: if something's selected, move it here; otherwise open the "bring back a hidden shortcut" picker. */
    fun onEditTapEmpty(page: Int, slot: Int) {
        val selectedId = _editState.value.selectedId
        if (selectedId != null) {
            viewModelScope.launch { codingRepository.moveToEmptySlot(selectedId, page, slot) }
            _editState.update { it.copy(selectedId = null) }
        } else {
            _editState.update { it.copy(pickerTarget = page to slot) }
        }
    }

    fun closePicker() {
        _editState.update { it.copy(pickerTarget = null) }
    }

    fun placeHiddenShortcut(shortcut: CodingShortcut) {
        val target = _editState.value.pickerTarget ?: return
        viewModelScope.launch { codingRepository.unhideInto(shortcut.id, target.first, target.second) }
        _editState.update { it.copy(pickerTarget = null) }
    }

    fun hide(shortcut: CodingShortcut) {
        viewModelScope.launch { codingRepository.setHidden(shortcut.id, true) }
        _editState.update { if (it.selectedId == shortcut.id) it.copy(selectedId = null) else it }
    }
}

private const val SOFA_LOCAL_PREFIX = "sofa:"
