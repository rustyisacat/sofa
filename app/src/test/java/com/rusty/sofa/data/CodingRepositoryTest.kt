package com.rusty.sofa.data

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.model.CodingShortcut
import com.rusty.sofa.data.model.DefaultCodingShortcuts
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
}
