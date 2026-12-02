
package com.example.myapplication.ui.navigation

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import kotlinx.coroutines.launch

import com.example.myapplication.ui.theme.MyApplicationTheme
import com.example.myapplication.data.preferences.SettingsDataStore
import com.example.myapplication.ui.screens.main.MainScreen
import com.example.myapplication.ui.screens.details.RecipeDetailsScreen
import com.example.myapplication.ui.screens.settings.SettingsScreen
import com.example.myapplication.ui.screens.favorites.FavoritesScreen
import com.example.myapplication.ui.viewmodel.MealViewModel
import com.example.myapplication.notifications.DailyReminderScheduler

@Suppress("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun AppNavigation() {

    val context = LocalContext.current

    val settingsDataStore = remember {
        SettingsDataStore(context)
    }

    val darkTheme by settingsDataStore.darkTheme
        .collectAsState(initial = false)

    val dailyReminder by settingsDataStore.dailyReminder
        .collectAsState(initial = false)

    val coroutineScope = rememberCoroutineScope()

    MyApplicationTheme(darkTheme = darkTheme) {

        val mealViewModel: MealViewModel = viewModel()
        val navController = rememberNavController()
        val listState = rememberLazyListState()

        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route

        Scaffold(
            bottomBar = {
                if (currentRoute == "main" || currentRoute == "favorites") {
                    NavigationBar {

                        NavigationBarItem(
                            selected = currentRoute == "main",
                            onClick = {
                                navController.navigate("main") {
                                    popUpTo("main") {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Text("⌂")
                            },
                            label = {
                                Text("Catalog")
                            }
                        )

                        NavigationBarItem(
                            selected = currentRoute == "favorites",
                            onClick = {
                                navController.navigate("favorites") {
                                    popUpTo("main") {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Text("♥")
                            },
                            label = {
                                Text("Favorites")
                            }
                        )
                    }
                }
            }
        ) {

            NavHost(
                navController = navController,
                startDestination = "main"
            ) {

                composable("main") {
                    MainScreen(
                        mealViewModel = mealViewModel,
                        listState = listState,
                        onSettingsClick = {
                            navController.navigate("settings")
                        },
                        onItemClick = { recipeId ->
                            navController.navigate("details/$recipeId")
                        }
                    )
                }

                composable("favorites") {
                    FavoritesScreen(
                        mealViewModel = mealViewModel,
                        onItemClick = { recipeId ->
                            navController.navigate("details/$recipeId")
                        }
                    )
                }

                composable("settings") {
                    SettingsScreen(
                        darkTheme = darkTheme,
                        onDarkThemeChange = { value ->
                            coroutineScope.launch {
                                settingsDataStore.saveDarkTheme(value)
                            }
                        },
                        dailyReminder = dailyReminder,
                        onDailyReminderChange = { value ->
                            coroutineScope.launch {
                                settingsDataStore.saveDailyReminder(value)

                                if (value) {
                                    DailyReminderScheduler.schedule(context)
                                } else {
                                    DailyReminderScheduler.cancel(context)
                                }
                            }
                        },
                        onBackClick = {
                            navController.popBackStack()
                        }
                    )
                }

                composable(
                    route = "details/{recipeId}",
                    arguments = listOf(
                        navArgument("recipeId") {
                            type = NavType.IntType
                        }
                    )
                ) { backStackEntry ->

                    val recipeId = backStackEntry.arguments
                        ?.getInt("recipeId")

                    var recipe by remember(recipeId) {
                        mutableStateOf(
                            mealViewModel.recipes.find {
                                it.id == recipeId
                            }
                        )
                    }

                    var isLoadingDetails by remember(recipeId) {
                        mutableStateOf(true)
                    }

                    LaunchedEffect(recipeId) {
                        if (recipeId != null) {
                            mealViewModel.loadRecipeDetails(recipeId) { loadedRecipe ->
                                recipe = loadedRecipe
                                isLoadingDetails = false
                            }
                        } else {
                            isLoadingDetails = false
                        }
                    }

                    RecipeDetailsScreen(
                        recipe = recipe,
                        isLoading = isLoadingDetails,
                        isFavorite = recipeId?.toString() in mealViewModel.favoriteIds,
                        onFavoriteClick = {
                            if (recipeId != null) {
                                mealViewModel.toggleFavorite(recipeId)
                            }
                        },
                        onBackClick = {
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
    }
}
