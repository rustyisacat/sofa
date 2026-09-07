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

enum class LmStudioResult { NONE, SUCCESS, FAILURE }

data class LmStudioUiState(
    val notes: Map<String, String> = emptyMap(),
    val lastMessage: String? = null,
    val lastResult: LmStudioResult = LmStudioResult.NONE,
    /** Non-null while a load/unload is in flight - the key being loaded, or UNLOAD_ALL_KEY. Used to disable the grid so a second tap can't fire a concurrent `lms` call while one is already running. */
    val busyKey: String? = null,
) {
    val busy: Boolean get() = busyKey != null
}

class LmStudioViewModel(
    private val settingsRepository: SettingsRepository,
    private val laptopController: LaptopController,
) : ViewModel() {

    private val _lastMessage = MutableStateFlow<String?>(null)
    private val _lastResult = MutableStateFlow(LmStudioResult.NONE)
    private val _busyKey = MutableStateFlow<String?>(null)

    val uiState: StateFlow<LmStudioUiState> = combine(
        settingsRepository.settings.map { it.lmStudioNotes },
        combine(_lastMessage, _lastResult, _busyKey) { message, result, busyKey -> Triple(message, result, busyKey) },
    ) { notes, (message, result, busyKey) ->
        LmStudioUiState(notes = notes, lastMessage = message, lastResult = result, busyKey = busyKey)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LmStudioUiState())

    fun load(model: LmStudioModelDef) {
        if (_busyKey.value != null) return
        viewModelScope.launch {
            _busyKey.value = model.key
            _lastResult.value = LmStudioResult.NONE
            _lastMessage.value = "Loading ${model.label}…"
            val (ok, message) = laptopController.loadLmStudioModel(model.key)
            _lastResult.value = if (ok) LmStudioResult.SUCCESS else LmStudioResult.FAILURE
            _lastMessage.value = if (ok) {
                "Loaded ${model.label}"
            } else {
                "Failed to load ${model.label}" + if (message.isNotBlank()) ": $message" else ""
            }
            _busyKey.value = null
        }
    }

    fun unloadAll() {
        if (_busyKey.value != null) return
        viewModelScope.launch {
            _busyKey.value = LmStudioModels.UNLOAD_ALL_KEY
            _lastResult.value = LmStudioResult.NONE
            _lastMessage.value = "Unloading all models…"
            val (ok, message) = laptopController.unloadAllLmStudioModels()
            _lastResult.value = if (ok) LmStudioResult.SUCCESS else LmStudioResult.FAILURE
            _lastMessage.value = if (ok) "All models unloaded" else "Unload failed" + if (message.isNotBlank()) ": $message" else ""
            _busyKey.value = null
        }
    }

    fun updateNote(key: String, note: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(lmStudioNotes = it.lmStudioNotes + (key to note)) }
        }
    }
}
