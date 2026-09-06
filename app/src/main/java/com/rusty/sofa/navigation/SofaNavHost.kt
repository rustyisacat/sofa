package com.rusty.sofa.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rusty.sofa.ui.SofaViewModelFactory
import com.rusty.sofa.ui.coding.CodingScreen
import com.rusty.sofa.ui.coding.CodingViewModel
import com.rusty.sofa.ui.home.HomeScreen
import com.rusty.sofa.ui.home.HomeViewModel
import com.rusty.sofa.ui.school.SchoolScreen
import com.rusty.sofa.ui.school.SchoolViewModel
import com.rusty.sofa.ui.settings.SettingsScreen
import com.rusty.sofa.ui.settings.SettingsViewModel
import com.rusty.sofa.ui.tv.TvScreen
import com.rusty.sofa.ui.tv.TvViewModel

object Routes {
    const val HOME = "home"
    const val SCHOOL = "school"
    const val TV = "tv"
    const val CODING = "coding"
    const val SETTINGS = "settings"
}

@Composable
fun SofaNavHost(factory: SofaViewModelFactory, navController: NavHostController = rememberNavController()) {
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
            )
        }
        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(factory = factory)
            SettingsScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }
    }
}
