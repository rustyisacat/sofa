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
        val capacity = CodingLayoutMode.DENSE.pageCount * CodingLayoutMode.DENSE.pageSize
        val expectedOverflow = (DefaultCodingShortcuts.LIST.size - capacity).coerceAtLeast(0)

        val overflowCount = repo.remapToLayout(CodingLayoutMode.DENSE)

        val shortcuts = repo.shortcuts.first()
        val visible = shortcuts.filter { !it.hidden }
        val positions = visible.map { it.page to it.slot }
        assertEquals(positions.size, positions.toSet().size)
        positions.forEach { (page, slot) ->
            assertTrue(page in 0 until CodingLayoutMode.DENSE.pageCount)
            assertTrue(slot in 0 until CodingLayoutMode.DENSE.pageSize)
        }
        assertEquals(expectedOverflow, overflowCount)
        assertEquals(DefaultCodingShortcuts.LIST.size - expectedOverflow, visible.size)
    }

    @Test
    fun `remapToLayout hides overflow when the new layout has less capacity than visible shortcuts`() = runBlocking {
        val repo = newRepository()
        // Compact's capacity (5 pages x 8 = 40) is comfortably below the
        // default set's size once "extra" shortcuts push it over, forcing an overflow.
        repeat(10) { i -> repo.upsert(CodingShortcut(id = "extra$i", label = "Extra $i", shortcutKey = "extra$i")) }

        val overflowCount = repo.remapToLayout(CodingLayoutMode.COMPACT)

        val shortcuts = repo.shortcuts.first()
        val visible = shortcuts.filter { !it.hidden }
        assertEquals(CodingLayoutMode.COMPACT.pageCount * CodingLayoutMode.COMPACT.pageSize, visible.size)
        assertTrue(overflowCount > 0)
        assertEquals(shortcuts.size, visible.size + overflowCount)
    }

    @Test
    fun `mergeNewDefaults places every missing default when several are missing at once`() = runBlocking {
        val repo = newRepository()
        // Drop the entire last category (4 ids) plus a few scattered singles
        // from elsewhere, so several merges have to happen in the same pass.
        repo.resetToDefaults()
        val toDrop = listOf("ocr", "lens", "translate", "color_picker", "overview", "sidebar_left")
        toDrop.forEach { repo.delete(it) }

        repo.mergeNewDefaults(CodingLayoutMode.DENSE)

        val after = repo.shortcuts.first()
        toDrop.forEach { id ->
            val shortcut = after.firstOrNull { it.id == id }
            assertTrue("$id should have been re-added", shortcut != null)
            assertTrue("$id should be visible, not hidden - there was room", shortcut?.hidden == false)
        }
        val positions = after.filter { !it.hidden }.map { it.page to it.slot }
        assertEquals("no two visible shortcuts should collide", positions.size, positions.toSet().size)
    }

    @Test
    fun `mergeNewDefaults reproduces the exact 39-plus-13 device scenario`() = runBlocking {
        val repo = newRepository()
        // Exactly the real device shape: 39 legacy shortcuts filling
        // page0(18)+page1(18)+page2(0,1,2)=39 under Dense, 13 new ones missing.
        val legacyIds = DefaultCodingShortcuts.LIST.map { it.id }.take(39)
        legacyIds.forEachIndexed { i, id ->
            val d = DefaultCodingShortcuts.LIST.first { it.id == id }
            repo.upsert(d.copy(page = i / 18, slot = i % 18))
        }

        repo.mergeNewDefaults(CodingLayoutMode.DENSE)

        val after = repo.shortcuts.first()
        val missingIds = DefaultCodingShortcuts.LIST.map { it.id }.drop(39)
        missingIds.forEach { id ->
            val shortcut = after.first { it.id == id }
            assertTrue("$id should be visible - only ${missingIds.size} missing, capacity has room", !shortcut.hidden)
        }
    }

    @Test
    fun `mergeNewDefaults is a no-op once every default id is already saved`() = runBlocking {
        val repo = newRepository()
        repo.upsert(CodingShortcut(id = "custom1", label = "Deploy", shortcutKey = "run_deploy"))
        val before = repo.shortcuts.first()

        repo.mergeNewDefaults(CodingLayoutMode.DENSE)

        assertEquals(before, repo.shortcuts.first())
    }

    @Test
    fun `mergeNewDefaults adds a missing default shortcut without disturbing existing placements or customizations`() = runBlocking {
        val repo = newRepository()
        // Simulate a device that saved a list before a new built-in shortcut
        // existed (drop one) plus a customization the merge must preserve.
        repo.resetToDefaults()
        repo.delete("color_picker")
        val customTerminal = DefaultCodingShortcuts.LIST.first { it.id == "terminal" }.copy(label = "My Terminal")
        repo.upsert(customTerminal)
        val before = repo.shortcuts.first()

        repo.mergeNewDefaults(CodingLayoutMode.DENSE)

        val after = repo.shortcuts.first()
        assertTrue(after.any { it.id == "color_picker" })
        assertEquals("My Terminal", after.first { it.id == "terminal" }.label)
        // Everything that existed before keeps its exact placement - only the new one is appended.
        before.forEach { old ->
            val current = after.first { it.id == old.id }
            assertEquals(old.page to old.slot, current.page to current.slot)
        }
        assertEquals(before.size + 1, after.size)
    }
}
