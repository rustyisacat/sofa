package com.rusty.sofa.ui.lmstudio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.network.laptop.LaptopController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LmStudioUiState(
    val notes: Map<String, String> = emptyMap(),
    val lastMessage: String? = null,
)

class LmStudioViewModel(
    private val settingsRepository: SettingsRepository,
    private val laptopController: LaptopController,
) : ViewModel() {

    private val _lastMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LmStudioUiState> = combine(
        settingsRepository.settings.map { it.lmStudioNotes },
        _lastMessage,
    ) { notes, lastMessage -> LmStudioUiState(notes = notes, lastMessage = lastMessage) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LmStudioUiState())

    fun load(model: LmStudioModelDef) {
        viewModelScope.launch {
            val ok = laptopController.runShortcut(model.key)
            _lastMessage.value = if (ok) "Loading ${model.label}…" else "Failed to reach laptop"
        }
    }

    fun unloadAll() {
        viewModelScope.launch {
            val ok = laptopController.runShortcut(LmStudioModels.UNLOAD_ALL_KEY)
            _lastMessage.value = if (ok) "Unloading all models…" else "Failed to reach laptop"
        }
    }

    fun updateNote(key: String, note: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(lmStudioNotes = it.lmStudioNotes + (key to note)) }
        }
    }
}
