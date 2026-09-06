package com.rusty.sofa.automation

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.data.store.SofaDataStore
import com.rusty.sofa.network.laptop.FakeLaptopController
import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.music.FakeMusicController
import com.rusty.sofa.network.roku.FakeRokuController
import com.rusty.sofa.network.roku.RokuKeys
import com.rusty.sofa.smarthome.NoOpSmartHomeController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.timer.InMemoryTimerPersistence
import com.rusty.sofa.timer.TimerManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AutomationEngineTest {

    private fun context() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun newEngine(scope: kotlinx.coroutines.CoroutineScope): Triple<AutomationEngine, AutomationRepository, FakeRokuController> {
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        val timerManager = TimerManager(InMemoryTimerPersistence(), scope)
        val rokuController = FakeRokuController()
        val laptopController = FakeLaptopController()
        val engine = AutomationEngine(
            scope = scope,
            repository = automationRepository,
            settingsRepository = settingsRepository,
            timerManager = timerManager,
            rokuController = rokuController,
            laptopController = laptopController,
            smartHomeController = NoOpSmartHomeController(),
            deviceController = DeviceController(context()),
            musicController = FakeMusicController(),
        )
        return Triple(engine, automationRepository, rokuController)
    }

    @Test
    fun `entering TV mode fires a matching rule's Roku command action`() = runTest {
        val (engine, repo, roku) = newEngine(backgroundScope)
        repo.upsert(
            AutomationRule(
                id = "r1",
                name = "TV mode home",
                trigger = Trigger(TriggerType.ENTER_TV_MODE),
                actions = listOf(Action(ActionType.ROKU_COMMAND, stringParam = RokuKeys.HOME)),
            ),
        )
        engine.start()

        engine.onModeEntered(SofaMode.TV).join()

        assertTrue(roku.sentKeys.contains(RokuKeys.HOME))
    }

    @Test
    fun `a disabled rule does not fire`() = runTest {
        val (engine, repo, roku) = newEngine(backgroundScope)
        repo.upsert(
            AutomationRule(
                id = "r1",
                name = "Disabled rule",
                enabled = false,
                trigger = Trigger(TriggerType.ENTER_SCHOOL_MODE),
                actions = listOf(Action(ActionType.ROKU_COMMAND, stringParam = RokuKeys.HOME)),
            ),
        )
        engine.start()

        engine.onModeEntered(SofaMode.SCHOOL).join()

        assertTrue(roku.sentKeys.isEmpty())
    }

    @Test
    fun `a laptop command action reaches the laptop controller`() = runTest {
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        val timerManager = TimerManager(InMemoryTimerPersistence(), backgroundScope)
        val laptopController = FakeLaptopController()
        val engine = AutomationEngine(
            scope = backgroundScope,
            repository = automationRepository,
            settingsRepository = settingsRepository,
            timerManager = timerManager,
            rokuController = FakeRokuController(),
            laptopController = laptopController,
            smartHomeController = NoOpSmartHomeController(),
            deviceController = DeviceController(context()),
            musicController = FakeMusicController(),
        )
        automationRepository.upsert(
            AutomationRule(
                id = "r1",
                name = "Lock on study finished",
                trigger = Trigger(TriggerType.STUDY_FINISHED),
                actions = listOf(Action(ActionType.LAPTOP_COMMAND, stringParam = LaptopCommand.LOCK.name)),
            ),
        )
        engine.start()

        engine.onStudyFinished().join()

        assertEquals(1, laptopController.sentCommands.size)
        assertEquals(LaptopCommand.LOCK, laptopController.sentCommands.first().command)
    }

    @Test
    fun `switch mode action updates the persisted current mode`() = runTest {
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        val engine = AutomationEngine(
            scope = backgroundScope,
            repository = automationRepository,
            settingsRepository = settingsRepository,
            timerManager = TimerManager(InMemoryTimerPersistence(), backgroundScope),
            rokuController = FakeRokuController(),
            laptopController = FakeLaptopController(),
            smartHomeController = NoOpSmartHomeController(),
            deviceController = DeviceController(context()),
            musicController = FakeMusicController(),
        )
        val rule = AutomationRule(
            id = "r1",
            name = "Manual switch",
            trigger = Trigger(TriggerType.MANUAL),
            actions = listOf(Action(ActionType.SWITCH_MODE, stringParam = SofaMode.TV.name)),
        )
        engine.runManual(rule)
        advanceUntilIdle()

        assertEquals(SofaMode.TV, settingsRepository.currentMode.first())
    }

    @Test
    fun `a music control action reaches the music controller`() = runTest {
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        val musicController = FakeMusicController()
        val engine = AutomationEngine(
            scope = backgroundScope,
            repository = automationRepository,
            settingsRepository = settingsRepository,
            timerManager = TimerManager(InMemoryTimerPersistence(), backgroundScope),
            rokuController = FakeRokuController(),
            laptopController = FakeLaptopController(),
            smartHomeController = NoOpSmartHomeController(),
            deviceController = DeviceController(context()),
            musicController = musicController,
        )
        val rule = AutomationRule(
            id = "r1",
            name = "Pause music",
            trigger = Trigger(TriggerType.MANUAL),
            actions = listOf(Action(ActionType.MUSIC_CONTROL, stringParam = MusicControlCommand.PLAY_PAUSE)),
        )

        engine.runManual(rule)
        advanceUntilIdle()

        assertEquals(1, musicController.playPauseCount)
    }

    @Test
    fun `suggested automation templates have unique ids and at least one action each`() {
        val ids = SuggestedAutomations.TEMPLATES.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        SuggestedAutomations.TEMPLATES.forEach { assertTrue(it.actions.isNotEmpty()) }
    }

    @Test
    fun `every suggested automation template runs without throwing`() = runTest {
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        val engine = AutomationEngine(
            scope = backgroundScope,
            repository = automationRepository,
            settingsRepository = settingsRepository,
            timerManager = TimerManager(InMemoryTimerPersistence(), backgroundScope),
            rokuController = FakeRokuController(),
            laptopController = FakeLaptopController(),
            smartHomeController = NoOpSmartHomeController(),
            deviceController = DeviceController(context()),
            musicController = FakeMusicController(),
        )

        SuggestedAutomations.TEMPLATES.forEach { template ->
            engine.runManual(template)
        }
        advanceUntilIdle()
    }
}
