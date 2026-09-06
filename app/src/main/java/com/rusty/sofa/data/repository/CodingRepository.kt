package com.rusty.sofa.data.repository

import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.DefaultCodingShortcuts
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class CodingRepository(private val store: SofaDataStore) {

    /** All saved shortcuts, hidden ones included - callers that render the grid should filter `!hidden`. */
    val shortcuts: Flow<List<CodingShortcut>> =
        store.listFlowOf(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer())
            .map { it.ifEmpty { DefaultCodingShortcuts.LIST } }

    private suspend fun currentList(): List<CodingShortcut> =
        store.listFlowOf(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer()).first()
            .ifEmpty { DefaultCodingShortcuts.LIST }

    private suspend fun save(list: List<CodingShortcut>) {
        store.saveList(SofaDataStore.KEY_CODING_SHORTCUTS, CodingShortcut.serializer(), list)
    }

    suspend fun upsert(shortcut: CodingShortcut) {
        val updated = currentList().filterNot { it.id == shortcut.id } + shortcut
        save(updated)
    }

    suspend fun delete(id: String) {
        save(currentList().filterNot { it.id == id })
    }

    /** Reversible from Settings, unlike [delete] - keeps the shortcut (and its last placement) around, just off the grid. */
    suspend fun setHidden(id: String, hidden: Boolean) {
        save(currentList().map { if (it.id == id) it.copy(hidden = hidden) else it })
    }

    /** Swaps two tiles' grid positions - works whether either/both slots were empty, since "empty" isn't stored, it's just an unoccupied (page, slot). */
    suspend fun swapPlacement(idA: String, idB: String) {
        val list = currentList()
        val a = list.firstOrNull { it.id == idA } ?: return
        val b = list.firstOrNull { it.id == idB } ?: return
        save(
            list.map {
                when (it.id) {
                    a.id -> it.copy(page = b.page, slot = b.slot)
                    b.id -> it.copy(page = a.page, slot = a.slot)
                    else -> it
                }
            },
        )
    }

    /** Moves one tile into an empty (page, slot) - only valid when nothing else already occupies it. */
    suspend fun moveToEmptySlot(id: String, page: Int, slot: Int) {
        save(currentList().map { if (it.id == id) it.copy(page = page, slot = slot) else it })
    }

    /** Un-hides a shortcut and places it at an empty (page, slot) in one step. */
    suspend fun unhideInto(id: String, page: Int, slot: Int) {
        save(currentList().map { if (it.id == id) it.copy(hidden = false, page = page, slot = slot) else it })
    }

    suspend fun resetToDefaults() {
        save(DefaultCodingShortcuts.LIST)
    }

    fun newId(): String = java.util.UUID.randomUUID().toString()
}
