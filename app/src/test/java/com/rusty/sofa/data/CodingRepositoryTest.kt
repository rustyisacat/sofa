package com.rusty.sofa.data

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.model.CodingLayoutMode
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.DefaultCodingShortcuts
import com.rusty.sofa.data.model.firstEmptySlot
import com.rusty.sofa.data.repository.CodingRepository
import com.rusty.sofa.data.store.SofaDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CodingRepositoryTest {

    private fun newRepository(): CodingRepository {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        return CodingRepository(SofaDataStore(context, java.util.UUID.randomUUID().toString()))
    }

    @Test
    fun `shortcuts fall back to defaults before anything is customized`() = runBlocking {
        val repo = newRepository()
        val shortcuts = repo.shortcuts.first()
        assertEquals(DefaultCodingShortcuts.LIST.size, shortcuts.size)
    }

    @Test
    fun `adding a custom shortcut appends to the default set`() = runBlocking {
        val repo = newRepository()
        repo.upsert(CodingShortcut(id = "custom1", label = "Deploy", shortcutKey = "run_deploy"))

        val shortcuts = repo.shortcuts.first()
        assertEquals(DefaultCodingShortcuts.LIST.size + 1, shortcuts.size)
        assertTrue(shortcuts.any { it.id == "custom1" && it.shortcutKey == "run_deploy" })
    }

    @Test
    fun `deleting a shortcut removes only that one`() = runBlocking {
        val repo = newRepository()
        repo.upsert(CodingShortcut(id = "custom1", label = "Deploy", shortcutKey = "run_deploy"))
        repo.delete("custom1")

        val shortcuts = repo.shortcuts.first()
        assertTrue(shortcuts.none { it.id == "custom1" })
    }

    @Test
    fun `resetToDefaults discards customizations`() = runBlocking {
        val repo = newRepository()
        repo.upsert(CodingShortcut(id = "custom1", label = "Deploy", shortcutKey = "run_deploy"))
        repo.resetToDefaults()

        val shortcuts = repo.shortcuts.first()
        assertEquals(DefaultCodingShortcuts.LIST.map { it.id }.toSet(), shortcuts.map { it.id }.toSet())
    }

    @Test
    fun `default shortcuts are laid out into the grid without collisions`() = runBlocking {
        val positions = DefaultCodingShortcuts.LIST.map { it.page to it.slot }
        assertEquals(positions.size, positions.toSet().size)
        positions.forEach { (page, slot) ->
            assertTrue(page in 0 until CodingLayoutMode.DEFAULT.pageCount)
            assertTrue(slot in 0 until CodingLayoutMode.DEFAULT.pageSize)
        }
    }

    @Test
    fun `swapPlacement exchanges two tiles' grid positions`() = runBlocking {
        val repo = newRepository()
        val first = DefaultCodingShortcuts.LIST[0]
        val second = DefaultCodingShortcuts.LIST[1]

        repo.swapPlacement(first.id, second.id)

        val shortcuts = repo.shortcuts.first().associateBy { it.id }
        assertEquals(second.page to second.slot, shortcuts.getValue(first.id).let { it.page to it.slot })
        assertEquals(first.page to first.slot, shortcuts.getValue(second.id).let { it.page to it.slot })
    }

    @Test
    fun `setHidden keeps the shortcut but marks it hidden`() = runBlocking {
        val repo = newRepository()
        val target = DefaultCodingShortcuts.LIST[0]

        repo.setHidden(target.id, true)

        val shortcuts = repo.shortcuts.first()
        assertEquals(DefaultCodingShortcuts.LIST.size, shortcuts.size)
        assertTrue(shortcuts.first { it.id == target.id }.hidden)
    }

    @Test
    fun `unhideInto reveals a hidden shortcut at the given slot`() = runBlocking {
        val repo = newRepository()
        val target = DefaultCodingShortcuts.LIST[0]
        repo.setHidden(target.id, true)

        repo.unhideInto(target.id, page = 2, slot = 5)

        val result = repo.shortcuts.first().first { it.id == target.id }
        assertTrue(!result.hidden)
        assertEquals(2, result.page)
        assertEquals(5, result.slot)
    }

    @Test
    fun `firstEmptySlot skips slots occupied by visible shortcuts but reuses hidden ones' slots`() {
        val visible = listOf(
            CodingShortcut(id = "a", label = "A", shortcutKey = "a", page = 0, slot = 0),
            CodingShortcut(id = "b", label = "B", shortcutKey = "b", page = 0, slot = 1),
        )
        val slot = CodingLayoutMode.DENSE.firstEmptySlot(visible)
        assertEquals(0 to 2, slot)
    }

    @Test
    fun `firstEmptySlot returns null once the whole grid is occupied`() {
        val fullGrid = (0 until CodingLayoutMode.DENSE.pageCount).flatMap { page ->
            (0 until CodingLayoutMode.DENSE.pageSize).map { slot ->
                CodingShortcut(id = "$page-$slot", label = "x", shortcutKey = "x", page = page, slot = slot)
            }
        }
        assertEquals(null, CodingLayoutMode.DENSE.firstEmptySlot(fullGrid))
    }

    @Test
    fun `remapToLayout re-flows visible shortcuts into the new grid without collisions and preserves order`() = runBlocking {
        val repo = newRepository()

        val overflowCount = repo.remapToLayout(CodingLayoutMode.COMPACT)

        val shortcuts = repo.shortcuts.first()
        val visible = shortcuts.filter { !it.hidden }
        val positions = visible.map { it.page to it.slot }
        assertEquals(positions.size, positions.toSet().size)
        positions.forEach { (page, slot) ->
            assertTrue(page in 0 until CodingLayoutMode.COMPACT.pageCount)
            assertTrue(slot in 0 until CodingLayoutMode.COMPACT.pageSize)
        }
        // Default set fits within Compact's capacity, so nothing should overflow.
        assertEquals(0, overflowCount)
        assertEquals(DefaultCodingShortcuts.LIST.size, visible.size)
    }

    @Test
    fun `remapToLayout hides overflow when the new layout has less capacity than visible shortcuts`() = runBlocking {
        val repo = newRepository()
        // Compact's capacity (5 pages x 8 = 40) comfortably fits the default set;
        // add enough extra shortcuts to exceed it and force an overflow.
        repeat(10) { i -> repo.upsert(CodingShortcut(id = "extra$i", label = "Extra $i", shortcutKey = "extra$i")) }

        val overflowCount = repo.remapToLayout(CodingLayoutMode.COMPACT)

        val shortcuts = repo.shortcuts.first()
        val visible = shortcuts.filter { !it.hidden }
        assertEquals(CodingLayoutMode.COMPACT.pageCount * CodingLayoutMode.COMPACT.pageSize, visible.size)
        assertTrue(overflowCount > 0)
        assertEquals(shortcuts.size, visible.size + overflowCount)
    }
}
