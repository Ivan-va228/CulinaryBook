
package com.example.myapplication.ui.screens.favorites

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.myapplication.ui.components.RecipeCard
import com.example.myapplication.ui.viewmodel.MealViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    mealViewModel: MealViewModel,
    onItemClick: (Int) -> Unit
) {
    val favoriteIds = mealViewModel.favoriteIds
    val favoriteRecipes = mealViewModel.favoriteRecipes
    val isLoading = mealViewModel.isLoadingFavorites
    val errorMessage = mealViewModel.favoriteErrorMessage

    LaunchedEffect(favoriteIds) {
        mealViewModel.loadFavoriteRecipes()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Favorites") }
            )
        }
    ) { padding ->

        when {
            isLoading && favoriteRecipes.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            errorMessage != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(errorMessage)

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            mealViewModel.loadFavoriteRecipes()
                        }
                    ) {
                        Text("Try again")
                    }
                }
            }

            favoriteRecipes.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("You haven't added any favorites yet.")
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = favoriteRecipes,
                        key = { recipe -> recipe.id }
                    ) { recipe ->
                        RecipeCard(
                            recipe = recipe,
                            onClick = {
                                onItemClick(recipe.id)
                            },
                            isFavorite = recipe.id.toString() in favoriteIds,
                            onFavoriteClick = {
                                mealViewModel.toggleFavorite(recipe.id)
                            }
                        )
                    }
                }
            }
        }
    }
}
