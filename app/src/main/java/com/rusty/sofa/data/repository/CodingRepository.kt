package com.rusty.sofa.data.repository

import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.DefaultCodingShortcuts
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class CodingRepository(private val store: SofaDataStore) {

    val shortcuts: Flow<List<CodingShortcut>> =
        store.listFlowOf(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer())
            .map { it.ifEmpty { DefaultCodingShortcuts.LIST } }

    suspend fun upsert(shortcut: CodingShortcut) {
        val current = store.listFlowOf(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer()).first()
            .ifEmpty { DefaultCodingShortcuts.LIST }
        val updated = current.filterNot { it.id == shortcut.id } + shortcut
        store.saveList(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer(), updated)
    }

    suspend fun delete(id: String) {
        val current = shortcuts.first()
        store.saveList(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer(), current.filterNot { it.id == id })
    }

    suspend fun resetToDefaults() {
        store.saveList(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer(), DefaultCodingShortcuts.LIST)
    }

    fun newId(): String = java.util.UUID.randomUUID().toString()
}
