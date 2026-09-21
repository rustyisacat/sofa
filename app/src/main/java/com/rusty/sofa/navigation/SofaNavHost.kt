package com.rusty.sofa.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rusty.sofa.ui.SofaViewModelFactory
import com.rusty.sofa.ui.ambient.AmbientScreen
import com.rusty.sofa.ui.ambient.AmbientViewModel
import com.rusty.sofa.ui.coding.CodingScreen
import com.rusty.sofa.ui.coding.CodingViewModel
import com.rusty.sofa.ui.home.HomeScreen
import com.rusty.sofa.ui.home.HomeViewModel
import com.rusty.sofa.ui.lmstudio.LmStudioScreen
import com.rusty.sofa.ui.lmstudio.LmStudioViewModel
import com.rusty.sofa.ui.school.SchoolScreen
import com.rusty.sofa.ui.school.SchoolViewModel
import com.rusty.sofa.ui.settings.SettingsScreen
import com.rusty.sofa.ui.settings.SettingsViewModel
import com.rusty.sofa.ui.tv.TvScreen
import com.rusty.sofa.ui.tv.TvViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

object Routes {
    const val HOME = "home"
    const val SCHOOL = "school"
    const val TV = "tv"
    const val CODING = "coding"
    const val SETTINGS = "settings"
    const val AMBIENT = "ambient"
    const val LMSTUDIO = "lmstudio"
}

@Composable
fun SofaNavHost(factory: SofaViewModelFactory, navController: NavHostController = rememberNavController()) {
    // Auto-enters Ambient Mode after the configured idle timeout, but only
    // from Home - never interrupts School/TV/Coding/Settings, where "no
    // touches for a while" can mean "reading" or "using a physical Roku
    // remote," not "nobody's here." Lives at the nav-host level since it's
    // the one place that can see both the idle clock and the back stack.
    val currentRoute by navController.currentBackStackEntryAsState()
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            // Same reasoning as AutomationEngine.checkInactivity(): if
            // another app (Fully Kiosk) is what's actually on screen, Sofa
            // can't see activity happening there and must not silently
            // navigate its own back stack to Ambient in the background -
            // landing on the screensaver instead of where they left off
            // the next time Sofa is brought back to the front.
            if (!factory.app.userActivityTracker.foregrounded) continue
            // "Stay on" (Quick Controls): no screensaver until it's turned off.
            if (factory.app.userActivityTracker.holding.value) continue
            val settings = factory.app.settingsRepository.settings.first()
            if (!settings.ambientModeEnabled) continue
            val timeoutMs = settings.inactivityTimeoutSeconds * 1000L
            if (timeoutMs <= 0) continue
            val idle = factory.app.userActivityTracker.idleMillis()
            if (idle >= timeoutMs && currentRoute?.destination?.route == Routes.HOME) {
                navController.navigate(Routes.AMBIENT)
            }
        }
    }
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(factory = factory)
            HomeScreen(
                viewModel = vm,
                onOpenSchool = { navController.navigate(Routes.SCHOOL) },
                onOpenTv = { navController.navigate(Routes.TV) },
                onOpenCoding = { navController.navigate(Routes.CODING) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SCHOOL) {
            val vm: SchoolViewModel = viewModel(factory = factory)
            SchoolScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }
        composable(Routes.TV) {
            val vm: TvViewModel = viewModel(factory = factory)
            TvScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }
        composable(Routes.CODING) {
            val vm: CodingViewModel = viewModel(factory = factory)
            CodingScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenLmStudio = { navController.navigate(Routes.LMSTUDIO) },
            )
        }
        composable(Routes.LMSTUDIO) {
            val vm: LmStudioViewModel = viewModel(factory = factory)
            LmStudioScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(factory = factory)
            SettingsScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }
        composable(Routes.AMBIENT) {
            val vm: AmbientViewModel = viewModel(factory = factory)
            AmbientScreen(viewModel = vm, onExit = { navController.popBackStack() })
        }
    }
}
