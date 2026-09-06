package com.rusty.sofa.ui.coding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.repository.CodingRepository
import com.rusty.sofa.network.laptop.LaptopConnState
import com.rusty.sofa.network.laptop.LaptopController
import com.rusty.sofa.network.laptop.LaptopStatus
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CodingUiState(
    val shortcuts: List<CodingShortcut> = emptyList(),
    val connState: LaptopConnState = LaptopConnState.OFFLINE,
    val status: LaptopStatus? = null,
    val lastRun: String? = null,
)

class CodingViewModel(
    private val codingRepository: CodingRepository,
    private val laptopController: LaptopController,
) : ViewModel() {

    val uiState: StateFlow<CodingUiState> = combine(
        codingRepository.shortcuts,
        laptopController.connState,
        laptopController.lastKnownStatus,
    ) { shortcuts, connState, status ->
        CodingUiState(shortcuts = shortcuts, connState = connState, status = status)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CodingUiState())

    private var pollJob: kotlinx.coroutines.Job? = null

    fun enterCodingMode() {
        viewModelScope.launch { laptopController.refreshStatus() }
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (true) {
                laptopController.refreshStatus()
                kotlinx.coroutines.delay(10_000)
            }
        }
    }

    fun leaveCodingMode() {
        pollJob?.cancel()
    }

    fun run(shortcut: CodingShortcut) {
        viewModelScope.launch {
            val ok = laptopController.runShortcut(shortcut.shortcutKey)
            _lastRun.value = if (ok) "${shortcut.label} sent" else "${shortcut.label} failed - check laptop link"
        }
    }

    private val _lastRun = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val lastRunMessage: StateFlow<String?> = _lastRun
}
