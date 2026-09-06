package com.rusty.sofa.data.repository

import com.rusty.sofa.data.model.CodingLayoutMode
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.DefaultCodingShortcuts
import com.rusty.sofa.data.model.firstEmptySlot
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

    /**
     * Re-flows every visible shortcut into [layout]'s grid, preserving
     * their relative order (sorted by current page then slot - a valid
     * page-major, row-major visual order regardless of what grid size
     * produced those coordinates), so switching density doesn't scramble
     * the layout. Hidden shortcuts keep whatever stale page/slot they had;
     * it's irrelevant until they're unhidden via [unhideInto], which
     * always finds a fresh slot under the *current* layout first.
     *
     * A denser->sparser switch can leave more visible shortcuts than the
     * new layout has room for; rather than placing some beyond the last
     * page (technically "visible" but unreachable by paging), the overflow
     * gets hidden instead - returns how many, so the caller can tell the
     * user rather than have shortcuts silently vanish from view.
     */
    suspend fun remapToLayout(layout: CodingLayoutMode): Int {
        val list = currentList()
        val visible = list.filter { !it.hidden }.sortedWith(compareBy({ it.page }, { it.slot }))
        val capacity = layout.pageCount * layout.pageSize
        val fitting = visible.take(capacity)
        val overflow = visible.drop(capacity)
        val remapped = fitting.mapIndexed { index, shortcut ->
            shortcut.copy(page = index / layout.pageSize, slot = index % layout.pageSize)
        }
        val newlyHidden = overflow.map { it.copy(hidden = true) }
        val alreadyHidden = list.filter { it.hidden }
        save(remapped + newlyHidden + alreadyHidden)
        return overflow.size
    }

    suspend fun resetToDefaults() {
        save(DefaultCodingShortcuts.LIST)
    }

    /**
     * Adds any [DefaultCodingShortcuts.LIST] entry whose id isn't already
     * saved - a shipped update that adds new built-in shortcuts otherwise
     * has no effect once a device has any saved list at all, since
     * [shortcuts] only falls back to the defaults when that list is
     * literally empty. Placed into the first empty slot under [layout] like
     * a normal "add hotkey", hidden if the grid is already full. Call once
     * on cold start (see SofaApp) - a no-op once nothing new is missing.
     */
    suspend fun mergeNewDefaults(layout: CodingLayoutMode) {
        val list = currentList()
        val existingIds = list.map { it.id }.toSet()
        val missing = DefaultCodingShortcuts.LIST.filterNot { it.id in existingIds }
        if (missing.isEmpty()) return

        var visible = list.filter { !it.hidden }
        val placed = missing.map { shortcut ->
            val slot = layout.firstEmptySlot(visible)
            val placedShortcut = shortcut.copy(
                page = slot?.first ?: shortcut.page,
                slot = slot?.second ?: shortcut.slot,
                hidden = slot == null,
            )
            if (slot != null) visible = visible + placedShortcut
            placedShortcut
        }
        save(list + placed)
    }

    fun newId(): String = java.util.UUID.randomUUID().toString()
}
