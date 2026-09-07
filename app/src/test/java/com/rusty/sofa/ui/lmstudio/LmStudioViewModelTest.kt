package com.rusty.sofa.ui.lmstudio

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.data.store.SofaDataStore
import com.rusty.sofa.network.laptop.FakeLaptopController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LmStudioViewModelTest {

    private fun newSettingsRepository(): SettingsRepository {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        return SettingsRepository(SofaDataStore(context, java.util.UUID.randomUUID().toString()))
    }

    @Test
    fun `load reports success and clears busy state`() = runBlocking {
        val laptop = FakeLaptopController().apply { lmStudioLoadResult = true to "loaded" }
        val vm = LmStudioViewModel(newSettingsRepository(), laptop)
        val model = LmStudioModels.ALL.first()

        vm.load(model)

        val state = vm.uiState.first { it.lastResult != LmStudioResult.NONE }
        assertEquals(LmStudioResult.SUCCESS, state.lastResult)
        assertTrue(state.lastMessage!!.contains(model.label))
        assertEquals(null, state.busyKey)
        assertEquals(listOf(model.key), laptop.lmStudioLoadRequests)
    }

    @Test
    fun `load reports failure with the daemon's message`() = runBlocking {
        val laptop = FakeLaptopController().apply { lmStudioLoadResult = false to "lms not installed" }
        val vm = LmStudioViewModel(newSettingsRepository(), laptop)
        val model = LmStudioModels.ALL.first()

        vm.load(model)

        val state = vm.uiState.first { it.lastResult != LmStudioResult.NONE }
        assertEquals(LmStudioResult.FAILURE, state.lastResult)
        assertTrue(state.lastMessage!!.contains("lms not installed"))
    }

    @Test
    fun `unloadAll reports success`() = runBlocking {
        val laptop = FakeLaptopController().apply { lmStudioUnloadAllResult = true to "unloaded" }
        val vm = LmStudioViewModel(newSettingsRepository(), laptop)

        vm.unloadAll()

        val state = vm.uiState.first { it.lastResult != LmStudioResult.NONE }
        assertEquals(LmStudioResult.SUCCESS, state.lastResult)
        assertTrue(laptop.lmStudioUnloadAllCalled)
    }

    @Test
    fun `note updates persist through the settings repository`() = runBlocking {
        val settingsRepository = newSettingsRepository()
        val vm = LmStudioViewModel(settingsRepository, FakeLaptopController())
        val model = LmStudioModels.ALL.first()

        vm.updateNote(model.key, "Quick chat answers")

        val note = vm.uiState.first { it.notes[model.key] != null }.notes[model.key]
        assertEquals("Quick chat answers", note)
    }
}
