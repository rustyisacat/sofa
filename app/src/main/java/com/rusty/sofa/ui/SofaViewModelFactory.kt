package com.rusty.sofa.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.rusty.sofa.SofaApp
import com.rusty.sofa.ui.ambient.AmbientViewModel
import com.rusty.sofa.ui.coding.CodingViewModel
import com.rusty.sofa.ui.home.HomeViewModel
import com.rusty.sofa.ui.lmstudio.LmStudioViewModel
import com.rusty.sofa.ui.school.SchoolViewModel
import com.rusty.sofa.ui.settings.SettingsViewModel
import com.rusty.sofa.ui.tv.TvViewModel

class SofaViewModelFactory(val app: SofaApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        return when (modelClass) {
            HomeViewModel::class.java -> HomeViewModel(
                settingsRepository = app.settingsRepository,
                schoolRepository = app.schoolRepository,
                rokuRepository = app.rokuRepository,
                deviceController = app.deviceController,
                networkStatusMonitor = app.networkStatusMonitor,
                timerManager = app.timerManager,
                weatherStore = app.weatherStore,
                musicController = app.musicController,
                automationEngine = app.automationEngine,
                laptopController = app.laptopController,
                noticeBoard = app.noticeBoard,
                userActivityTracker = app.userActivityTracker,
            ) as T
            SchoolViewModel::class.java -> SchoolViewModel(
                schoolRepository = app.schoolRepository,
                timerManager = app.timerManager,
                laptopController = app.laptopController,
                automationEngine = app.automationEngine,
                deviceController = app.deviceController,
            ) as T
            TvViewModel::class.java -> TvViewModel(
                rokuRepository = app.rokuRepository,
                rokuController = app.rokuController,
                rokuDiscoveryService = app.rokuDiscoveryService,
                settingsRepository = app.settingsRepository,
                timerManager = app.timerManager,
                deviceController = app.deviceController,
                smartHomeController = app.smartHomeController,
            ) as T
            SettingsViewModel::class.java -> SettingsViewModel(
                settingsRepository = app.settingsRepository,
                schoolRepository = app.schoolRepository,
                rokuRepository = app.rokuRepository,
                automationRepository = app.automationRepository,
                codingRepository = app.codingRepository,
                laptopController = app.laptopController,
                rokuController = app.rokuController,
                deviceController = app.deviceController,
            ) as T
            CodingViewModel::class.java -> CodingViewModel(
                codingRepository = app.codingRepository,
                laptopController = app.laptopController,
                settingsRepository = app.settingsRepository,
                deviceController = app.deviceController,
            ) as T
            AmbientViewModel::class.java -> AmbientViewModel(
                settingsRepository = app.settingsRepository,
                weatherStore = app.weatherStore,
                musicController = app.musicController,
                timerManager = app.timerManager,
                noticeBoard = app.noticeBoard,
                userActivityTracker = app.userActivityTracker,
            ) as T
            LmStudioViewModel::class.java -> LmStudioViewModel(
                settingsRepository = app.settingsRepository,
                laptopController = app.laptopController,
            ) as T
            else -> throw IllegalArgumentException("Unknown ViewModel: $modelClass")
        }
    }
}
