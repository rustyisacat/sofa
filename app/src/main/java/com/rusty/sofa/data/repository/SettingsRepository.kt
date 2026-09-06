package com.rusty.sofa.data.repository

import com.rusty.sofa.data.model.AppSettings
import com.rusty.sofa.data.model.LaptopConfig
import com.rusty.sofa.data.model.MovieModeConfig
import com.rusty.sofa.data.model.ReminderSettings
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.model.TvSettings
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.serializer

class SettingsRepository(private val store: SofaDataStore) {

    val settings: Flow<AppSettings> =
        store.flowOf(SofaDataStore.KEY_SETTINGS, AppSettings.serializer(), AppSettings())

    val laptopConfig: Flow<LaptopConfig> =
        store.flowOf(SofaDataStore.KEY_LAPTOP_CONFIG, LaptopConfig.serializer(), LaptopConfig())

    val tvSettings: Flow<TvSettings> =
        store.flowOf(SofaDataStore.KEY_TV_SETTINGS, TvSettings.serializer(), TvSettings())

    val movieModeConfig: Flow<MovieModeConfig> =
        store.flowOf(SofaDataStore.KEY_MOVIE_MODE_CONFIG, MovieModeConfig.serializer(), MovieModeConfig())

    val reminderSettings: Flow<ReminderSettings> =
        store.flowOf(SofaDataStore.KEY_REMINDER_SETTINGS, ReminderSettings.serializer(), ReminderSettings())

    val currentMode: Flow<SofaMode> =
        store.flowOf(SofaDataStore.KEY_CURRENT_MODE, String.serializer(), SofaMode.HOME.name)
            .map { runCatching { SofaMode.valueOf(it) }.getOrDefault(SofaMode.HOME) }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val current = readOnce(settings)
        store.save(SofaDataStore.KEY_SETTINGS, AppSettings.serializer(), transform(current))
    }

    suspend fun updateLaptopConfig(transform: (LaptopConfig) -> LaptopConfig) {
        val current = readOnce(laptopConfig)
        store.save(SofaDataStore.KEY_LAPTOP_CONFIG, LaptopConfig.serializer(), transform(current))
    }

    suspend fun updateTvSettings(transform: (TvSettings) -> TvSettings) {
        val current = readOnce(tvSettings)
        store.save(SofaDataStore.KEY_TV_SETTINGS, TvSettings.serializer(), transform(current))
    }

    suspend fun updateMovieModeConfig(transform: (MovieModeConfig) -> MovieModeConfig) {
        val current = readOnce(movieModeConfig)
        store.save(SofaDataStore.KEY_MOVIE_MODE_CONFIG, MovieModeConfig.serializer(), transform(current))
    }

    suspend fun updateReminderSettings(transform: (ReminderSettings) -> ReminderSettings) {
        val current = readOnce(reminderSettings)
        store.save(SofaDataStore.KEY_REMINDER_SETTINGS, ReminderSettings.serializer(), transform(current))
    }

    suspend fun setCurrentMode(mode: SofaMode) {
        store.save(SofaDataStore.KEY_CURRENT_MODE, String.serializer(), mode.name)
    }
}

// Small helper: Flow -> first value, without pulling in a full StateFlow
// wrapper for repositories that are mostly write-then-recombine.
suspend fun <T> readOnce(flow: Flow<T>): T = flow.first()
