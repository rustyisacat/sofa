package com.rusty.sofa.ui.lmstudio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.network.laptop.LaptopController
import kotlinx.coroutines.delay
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
    /** Which model(s) `lms ps` actually reports loaded right now - not just "the last thing tapped," so reopening this screen later still shows real state. */
    val loadedKeys: Set<String> = emptySet(),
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
    private val _loadedKeys = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<LmStudioUiState> = combine(
        settingsRepository.settings.map { it.lmStudioNotes },
        combine(_lastMessage, _lastResult, _busyKey, _loadedKeys) { message, result, busyKey, loadedKeys ->
            Quad(message, result, busyKey, loadedKeys)
        },
    ) { notes, (message, result, busyKey, loadedKeys) ->
        LmStudioUiState(notes = notes, lastMessage = message, lastResult = result, busyKey = busyKey, loadedKeys = loadedKeys)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LmStudioUiState())

    init {
        viewModelScope.launch {
            // Polls rather than fetching once, so status recovers on its
            // own if it's ever out of date (e.g. a model was loaded/unloaded
            // from LM Studio directly, not through Sofa) - 8s keeps it
            // feeling live without hammering the daemon.
            while (true) {
                _loadedKeys.value = laptopController.fetchLoadedLmStudioKeys().toSet()
                delay(8_000)
            }
        }
    }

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
            _loadedKeys.value = laptopController.fetchLoadedLmStudioKeys().toSet()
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
            _loadedKeys.value = laptopController.fetchLoadedLmStudioKeys().toSet()
        }
    }

    fun updateNote(key: String, note: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(lmStudioNotes = it.lmStudioNotes + (key to note)) }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
