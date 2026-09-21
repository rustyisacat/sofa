package com.rusty.sofa

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import com.rusty.sofa.automation.AutomationEngine
import com.rusty.sofa.automation.AutomationRepository
import com.rusty.sofa.data.model.CodingLayoutMode
import com.rusty.sofa.data.repository.CodingRepository
import com.rusty.sofa.data.repository.RokuRepository
import com.rusty.sofa.data.repository.SchoolRepository
import com.rusty.sofa.data.repository.SettingsRepository
import com.rusty.sofa.data.store.SofaDataStore
import com.rusty.sofa.music.AndroidMusicController
import com.rusty.sofa.network.laptop.LaptopCommandRequest
import com.rusty.sofa.network.laptop.LaptopListenerService
import com.rusty.sofa.network.laptop.LaptopPushBus
import com.rusty.sofa.network.laptop.RealLaptopController
import com.rusty.sofa.notifications.NoticeBoard
import com.rusty.sofa.weather.WeatherStore
import com.rusty.sofa.network.roku.RealRokuController
import com.rusty.sofa.network.roku.RokuDiscoveryService
import com.rusty.sofa.smarthome.NoOpSmartHomeController
import com.rusty.sofa.system.DeviceController
import com.rusty.sofa.system.NetworkStatusMonitor
import com.rusty.sofa.system.UserActivityTracker
import com.rusty.sofa.timer.DataStoreTimerPersistence
import com.rusty.sofa.timer.TimerManager
import com.rusty.sofa.weather.OpenMeteoWeatherProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Manual service locator: this app is small and single-process, so a full
 * DI framework (Hilt/Koin) would be pure ceremony. Every long-lived
 * controller/repository is created once here and handed to ViewModels via
 * [SofaViewModelFactory].
 */
class SofaApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var dataStore: SofaDataStore
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var schoolRepository: SchoolRepository
        private set
    lateinit var rokuRepository: RokuRepository
        private set
    lateinit var automationRepository: AutomationRepository
        private set
    lateinit var codingRepository: CodingRepository
        private set

    lateinit var deviceController: DeviceController
        private set
    val userActivityTracker = UserActivityTracker()
    lateinit var networkStatusMonitor: NetworkStatusMonitor
        private set
    lateinit var timerManager: TimerManager
        private set
    lateinit var rokuController: RealRokuController
        private set
    lateinit var rokuDiscoveryService: RokuDiscoveryService
        private set
    lateinit var laptopController: RealLaptopController
        private set
    lateinit var musicController: AndroidMusicController
        private set
    lateinit var weatherProvider: OpenMeteoWeatherProvider
        private set
    lateinit var weatherStore: WeatherStore
        private set
    val noticeBoard = NoticeBoard()
    lateinit var smartHomeController: NoOpSmartHomeController
        private set
    lateinit var automationEngine: AutomationEngine
        private set

    override fun onCreate() {
        super.onCreate()

        dataStore = SofaDataStore(this)
        settingsRepository = SettingsRepository(dataStore)
        schoolRepository = SchoolRepository(dataStore)
        rokuRepository = RokuRepository(dataStore)
        automationRepository = AutomationRepository(dataStore)
        codingRepository = CodingRepository(dataStore)

        deviceController = DeviceController(this)
        networkStatusMonitor = NetworkStatusMonitor(deviceController)
        timerManager = TimerManager(DataStoreTimerPersistence(dataStore), appScope)
        rokuController = RealRokuController(appScope)
        rokuDiscoveryService = RokuDiscoveryService(this)
        laptopController = RealLaptopController()
        musicController = AndroidMusicController(this, appScope)
        weatherProvider = OpenMeteoWeatherProvider()
        weatherStore = WeatherStore(weatherProvider, settingsRepository, appScope).also { it.start() }
        smartHomeController = NoOpSmartHomeController()
        automationEngine = AutomationEngine(
            scope = appScope,
            repository = automationRepository,
            settingsRepository = settingsRepository,
            timerManager = timerManager,
            rokuController = rokuController,
            laptopController = laptopController,
            smartHomeController = smartHomeController,
            deviceController = deviceController,
            musicController = musicController,
            userActivityTracker = userActivityTracker,
            schoolRepository = schoolRepository,
        )

        appScope.launch { timerManager.restore() }
        musicController.laptopCommandSender = { command ->
            appScope.launch { laptopController.send(LaptopCommandRequest(command)) }
        }
        appScope.launch {
            // Everything the laptop daemon pushes lands here (LaptopListenerService
            // only ever emitted onto the bus - nothing subscribed until now, so
            // pushed media/messages went nowhere even once the listener ran).
            LaptopPushBus.pushes.collect { push ->
                when (push.kind) {
                    "media" -> musicController.applyLaptopMedia(push.media)
                    "message" -> if (push.text.isNotBlank()) automationEngine.showMessage(push.text)
                    "notification" -> if (settingsRepository.settings.first().laptopNotificationsEnabled) {
                        noticeBoard.post(push.app.ifBlank { "Laptop" }, push.title, push.text)
                    }
                }
            }
        }
        appScope.launch {
            // The laptop link is only "configure()"'d in-memory when the
            // user hits Save in Settings - re-apply it from disk on every
            // cold start, or a paired connection silently stops working
            // after the app process is killed and relaunched.
            val config = settingsRepository.laptopConfig.first()
            if (config.host.isNotBlank()) {
                laptopController.configure(config.host, config.port, config.pairingToken)
            }
            // Reverse channel (laptop -> Sofa): now-playing pushes and the
            // desktop GUI's automation rule builder both land here. The
            // service was declared in the manifest but never actually
            // started - nothing sent this way ever arrived until now.
            if (config.pairingToken.isNotBlank()) {
                val intent = Intent(this@SofaApp, LaptopListenerService::class.java)
                    .putExtra(LaptopListenerService.EXTRA_PORT, LaptopListenerService.DEFAULT_PORT)
                    .putExtra(LaptopListenerService.EXTRA_TOKEN, config.pairingToken)
                ContextCompat.startForegroundService(this@SofaApp, intent)
            }
        }
        appScope.launch {
            // A shipped update that adds new built-in Coding Mode shortcuts
            // otherwise has no effect on a device that already saved any
            // list at all - fold in whatever's new (see mergeNewDefaults).
            val layout = CodingLayoutMode.fromName(settingsRepository.settings.first().codingLayoutMode)
            codingRepository.mergeNewDefaults(layout)
        }
        createNotificationChannels()
        automationEngine.start()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel("sofa_timers", "Timers & Pomodoro", NotificationManager.IMPORTANCE_HIGH),
        )
        manager.createNotificationChannel(
            NotificationChannel("sofa_reminders", "Reminders", NotificationManager.IMPORTANCE_DEFAULT),
        )
    }
}
