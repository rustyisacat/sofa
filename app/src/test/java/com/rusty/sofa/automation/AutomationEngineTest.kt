package com.rusty.sofa.automation

import androidx.test.core.app.ApplicationProvider
import com.rusty.sofa.data.model.Assignment
import com.rusty.sofa.data.model.SofaMode
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.data.store.SofaDataStore
import com.rusty.sofa.network.laptop.FakeLaptopController
import com.rusty.sofa.network.laptop.LaptopCommand
import com.rusty.sofa.music.FakeMusicController
import com.rusty.sofa.network.roku.FakeRokuController
import com.rusty.sofa.network.roku.RokuKeys
import com.rusty.sofa.smarthome.NoOpSmartHomeController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.system.UserActivityTracker
import com.rusty.sofa.timer.InMemoryTimerPersistence
import com.rusty.sofa.timer.TimerManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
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
            userActivityTracker = UserActivityTracker(),
            schoolRepository = SchoolRepository(store),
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
            userActivityTracker = UserActivityTracker(),
            schoolRepository = SchoolRepository(store),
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
            userActivityTracker = UserActivityTracker(),
            schoolRepository = SchoolRepository(store),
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
            userActivityTracker = UserActivityTracker(),
            schoolRepository = SchoolRepository(store),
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
            userActivityTracker = UserActivityTracker(),
            schoolRepository = SchoolRepository(store),
        )

        SuggestedAutomations.TEMPLATES.forEach { template ->
            engine.runManual(template)
        }
        advanceUntilIdle()
    }

    @Test
    fun `inactivity trigger fires once after the configured idle timeout, then resets on interaction`() = runTest {
        var fakeNow = 0L
        val tracker = UserActivityTracker(clock = { fakeNow })
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        settingsRepository.updateSettings { it.copy(inactivityTimeoutSeconds = 60) }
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
            userActivityTracker = tracker,
            schoolRepository = SchoolRepository(store),
        )
        automationRepository.upsert(
            AutomationRule(
                id = "r1",
                name = "Inactivity nudge",
                trigger = Trigger(TriggerType.INACTIVITY),
                actions = listOf(Action(ActionType.DISPLAY_MESSAGE, stringParam = "idle")),
            ),
        )
        val messages = mutableListOf<String>()
        backgroundScope.launch { engine.displayMessages.collect { messages.add(it) } }
        runCurrent() // let the collector actually subscribe before anything emits

        // Calling checkInactivity() directly (rather than engine.start() + advanceUntilIdle())
        // exercises the exact same logic deterministically, without racing the real 20s
        // tick loop's virtual-time scheduling against a SharedFlow with no replay buffer.
        fakeNow = 61_000L // past the 60s threshold, tracker's lastInteraction is still 0
        engine.checkInactivity()
        runCurrent()
        assertEquals(listOf("idle"), messages)

        // Still idle on the next check - must not fire again for the same idle stretch.
        engine.checkInactivity()
        runCurrent()
        assertEquals(listOf("idle"), messages)

        // Comes back, goes idle again past the threshold a second time - fires once more.
        tracker.markInteraction()
        fakeNow += 61_000L
        engine.checkInactivity()
        runCurrent()
        assertEquals(listOf("idle", "idle"), messages)
    }

    @Test
    fun `assignment due soon trigger fires for an assignment inside the window but not one far out`() = runTest {
        val store = SofaDataStore(context(), java.util.UUID.randomUUID().toString())
        val automationRepository = AutomationRepository(store)
        val settingsRepository = SettingsRepository(store)
        val schoolRepository = SchoolRepository(store)
        val today = LocalDate.now().toEpochDay()
        val nowMinutes = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        schoolRepository.upsertAssignment(
            Assignment(id = "due-soon", name = "Essay", subject = "English", dueDateEpochDay = today, dueTimeMinutes = (nowMinutes + 10).coerceAtMost(23 * 60 + 59)),
        )
        schoolRepository.upsertAssignment(
            Assignment(id = "due-later", name = "Project", subject = "Science", dueDateEpochDay = today + 30, dueTimeMinutes = 0),
        )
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
            userActivityTracker = UserActivityTracker(),
            schoolRepository = schoolRepository,
        )
        automationRepository.upsert(
            AutomationRule(
                id = "r1",
                name = "Due soon nudge",
                trigger = Trigger(TriggerType.ASSIGNMENT_DUE_SOON),
                actions = listOf(Action(ActionType.DISPLAY_MESSAGE, stringParam = "due soon")),
            ),
        )
        val messages = mutableListOf<String>()
        backgroundScope.launch { engine.displayMessages.collect { messages.add(it) } }
        runCurrent()

        engine.checkAssignmentsDueSoon()
        runCurrent()

        assertEquals(listOf("due soon"), messages)
    }
}
