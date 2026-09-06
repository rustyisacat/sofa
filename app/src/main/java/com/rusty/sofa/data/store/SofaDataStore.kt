package com.rusty.sofa.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Every piece of Sofa's local state (settings, assignments, tasks, notes,
 * known Roku devices, automation rules) is a small JSON-shaped value, so a
 * single Preferences DataStore keyed by string blobs covers all of it
 * without a schema migration story - see app/build.gradle.kts for why this
 * was chosen over Room.
 *
 * The DataStore instance is built directly (rather than via the
 * `by preferencesDataStore(name=...)` property delegate) because that
 * delegate is a process-wide singleton keyed only by file name, not by
 * Context - harmless in production (SofaApp creates exactly one
 * SofaDataStore), but it silently shares state across every test that runs
 * in the same JVM. [fileName] defaults to a fixed name for the app and is
 * overridden per-instance in tests that need isolation.
 */
class SofaDataStore(context: Context, fileName: String = "sofa_prefs") {

    private val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile(fileName) },
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun <T> flowOf(key: String, serializer: KSerializer<T>, default: T): Flow<T> {
        val prefKey = stringPreferencesKey(key)
        return dataStore.data.map { prefs ->
            val raw = prefs[prefKey]
            if (raw == null) default
            else runCatching { json.decodeFromString(serializer, raw) }.getOrDefault(default)
        }
    }

    fun <T> listFlowOf(key: String, itemSerializer: KSerializer<T>): Flow<List<T>> =
        flowOf(key, ListSerializer(itemSerializer), emptyList())

    suspend fun <T> save(key: String, serializer: KSerializer<T>, value: T) {
        val prefKey = stringPreferencesKey(key)
        val raw = json.encodeToString(serializer, value)
        dataStore.edit { it[prefKey] = raw }
    }

    suspend fun <T> saveList(key: String, itemSerializer: KSerializer<T>, value: List<T>) {
        save(key, ListSerializer(itemSerializer), value)
    }

    companion object {
        const val KEY_SETTINGS = "app_settings"
        const val KEY_LAPTOP_CONFIG = "laptop_config"
        const val KEY_TV_SETTINGS = "tv_settings"
        const val KEY_MOVIE_MODE_CONFIG = "movie_mode_config"
        const val KEY_REMINDER_SETTINGS = "reminder_settings"
        const val KEY_POMODORO_CONFIG = "pomodoro_config"
        const val KEY_STUDY_STATS = "study_stats"
        const val KEY_ASSIGNMENTS = "assignments"
        const val KEY_TODOS = "todos"
        const val KEY_NOTES = "notes"
        const val KEY_STUDY_SESSIONS = "study_sessions"
        const val KEY_ROKU_DEVICES = "roku_devices"
        const val KEY_ACTIVE_ROKU_ID = "active_roku_id"
        const val KEY_AUTOMATION_RULES = "automation_rules"
        const val KEY_CODING_SHORTCUTS = "coding_shortcuts"
        const val KEY_CURRENT_MODE = "current_mode"
        const val KEY_TIMER_STATE = "timer_state"
    }
}
