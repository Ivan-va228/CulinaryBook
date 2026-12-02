
package com.example.myapplication.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.SerializationException
import java.io.IOException
import retrofit2.HttpException
import com.example.myapplication.data.model.Recipe
import com.example.myapplication.data.mapper.toRecipe
import com.example.myapplication.data.remote.MealApiService
import com.example.myapplication.data.preferences.SettingsDataStore

class MealViewModel(application: Application) : AndroidViewModel(application) {

    var categories by mutableStateOf<List<String>>(emptyList())
        private set

    var recipes by mutableStateOf<List<Recipe>>(emptyList())
        private set

    var isLoading by mutableStateOf(false)
        private set

    var isLoadingMore by mutableStateOf(false)
        private set

    var isRefreshing by mutableStateOf(false)
        private set

    var hasMore by mutableStateOf(true)
        private set

    var errorMessage by mutableStateOf<String?>(null)
        private set

    private var mealIds = emptyList<String>()
    private var nextIndex = 0
    private var requestNumber = 0
    private var loadedCategory: String? = null
    private var loadedQuery = ""

    private var loadJob: Job? = null

    private val requestSemaphore = Semaphore(4)

    private val settingsDataStore = SettingsDataStore(application)

    var favoriteIds by mutableStateOf<Set<String>>(emptySet())
        private set

    var favoriteRecipes by mutableStateOf<List<Recipe>>(emptyList())
        private set

    var isLoadingFavorites by mutableStateOf(false)
        private set

    var favoriteErrorMessage by mutableStateOf<String?>(null)
        private set

    private var favoriteLoadJob: Job? = null

    init {
        viewModelScope.launch {
            settingsDataStore.favoriteIds.collect { ids ->
                favoriteIds = ids
            }
        }
    }

    private fun getErrorMessage(e: Exception): String {
        return when (e) {
            is IOException -> "No internet connection. Check your network."
            is HttpException -> "Server error. Please try again later."
            is SerializationException -> "Invalid server response. Please try again."
            else -> "Something went wrong. Please try again."
        }
    }

    fun toggleFavorite(id: Int) {
        viewModelScope.launch {
            val idString = id.toString()

            val updatedIds = if (idString in favoriteIds) {
                favoriteIds - idString
            } else {
                favoriteIds + idString
            }

            settingsDataStore.saveFavoriteIds(updatedIds)
        }
    }

    fun loadFavoriteRecipes() {
        val ids = favoriteIds.toList()

        favoriteLoadJob?.cancel()

        if (ids.isEmpty()) {
            favoriteRecipes = emptyList()
            isLoadingFavorites = false
            favoriteErrorMessage = null
            return
        }

        favoriteLoadJob = viewModelScope.launch {
            isLoadingFavorites = true
            favoriteErrorMessage = null

            try {
                val loadedRecipes = coroutineScope {
                    ids.map { id ->
                        async {
                            requestSemaphore.withPermit {
                                val response = MealApiService.api.getMealById(id)

                                val meal = response.meals?.firstOrNull()
                                    ?: throw SerializationException(
                                        "Invalid meal response"
                                    )

                                meal.toRecipe()
                            }
                        }
                    }.awaitAll()
                }

                if (ids.toSet() == favoriteIds) {
                    favoriteRecipes = loadedRecipes
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                favoriteErrorMessage = getErrorMessage(e)
            } finally {
                isLoadingFavorites = false
            }
        }
    }

    fun retry(category: String, searchQuery: String = "") {
        if (categories.isEmpty()) {
            loadCategories()
        } else {
            loadRecipes(category, searchQuery, force = true)
        }
    }

    fun refreshRecipes(category: String) {
        loadRecipes(category, force = true, refresh = true)
    }

    fun loadCategories() {
        viewModelScope.launch {
            errorMessage = null

            try {
                val response = requestSemaphore.withPermit {
                    MealApiService.api.getCategories()
                }

                val result = response.categories.orEmpty()
                    .mapNotNull { it.name }

                if (result.isEmpty()) {
                    throw SerializationException("Invalid categories response")
                }

                categories = result

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = getErrorMessage(e)
            }
        }
    }

    fun loadRecipes(
        category: String,
        searchQuery: String = "",
        force: Boolean = false,
        refresh: Boolean = false
    ) {
        val query = searchQuery.trim()

        if (!force &&
            loadedCategory == category &&
            loadedQuery == query &&
            errorMessage == null
        ) {
            return
        }

        val currentRequest = ++requestNumber

        loadJob?.cancel()

        loadJob = viewModelScope.launch {
            isRefreshing = refresh
            isLoading = !refresh
            isLoadingMore = false
            errorMessage = null

            if (!refresh) {
                recipes = emptyList()
                mealIds = emptyList()
                nextIndex = 0
                hasMore = true
            }

            try {
                if (query.isNotEmpty()) {
                    val response = requestSemaphore.withPermit {
                        MealApiService.api.searchMeals(query)
                    }

                    if (currentRequest == requestNumber) {
                        recipes = response.meals.orEmpty().map { it.toRecipe() }
                        mealIds = emptyList()
                        nextIndex = 0
                        hasMore = false
                        loadedCategory = category
                        loadedQuery = query
                    }

                } else {
                    val response = requestSemaphore.withPermit {
                        MealApiService.api.getMealsByCategory(category)
                    }

                    val meals = response.meals.orEmpty()

                    if (meals.any { it.id.isNullOrBlank() }) {
                        throw SerializationException("Invalid meal data")
                    }

                    mealIds = if (refresh) {
                        meals.map { it.id!! }.shuffled()
                    } else {
                        meals.map { it.id!! }
                    }

                    nextIndex = 0
                    loadedCategory = category
                    loadedQuery = ""

                    if (mealIds.isNotEmpty()) {
                        loadNextBatch(currentRequest, replace = refresh)
                    } else {
                        recipes = emptyList()
                        hasMore = false
                    }
                }

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentRequest == requestNumber) {
                    errorMessage = getErrorMessage(e)

                    if (!refresh) {
                        recipes = emptyList()
                        loadedCategory = null
                        loadedQuery = ""
                    }
                }
            } finally {
                if (currentRequest == requestNumber) {
                    isLoading = false
                    isRefreshing = false
                }
            }
        }
    }

    fun loadNextPage() {
        if (isLoading || isLoadingMore || isRefreshing || !hasMore || errorMessage != null) {
            return
        }

        val currentRequest = requestNumber

        viewModelScope.launch {
            isLoadingMore = true

            try {
                loadNextBatch(currentRequest)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (currentRequest == requestNumber) {
                    errorMessage = getErrorMessage(e)
                }
            } finally {
                if (currentRequest == requestNumber) {
                    isLoadingMore = false
                }
            }
        }
    }

    private suspend fun loadNextBatch(
        currentRequest: Int,
        replace: Boolean = false
    ) {
        val batchIds = mealIds
            .drop(nextIndex)
            .take(10)

        if (batchIds.isEmpty()) {
            hasMore = false
            return
        }

        val newRecipes = coroutineScope {
            batchIds.map { id ->
                async {
                    requestSemaphore.withPermit {
                        val response = MealApiService.api.getMealById(id)

                        val meal = response.meals?.firstOrNull()
                            ?: throw SerializationException("Invalid meal response")

                        meal.toRecipe()
                    }
                }
            }.awaitAll()
        }

        if (currentRequest == requestNumber) {
            recipes = if (replace) {
                newRecipes
            } else {
                recipes + newRecipes
            }

            nextIndex += batchIds.size
            hasMore = nextIndex < mealIds.size
        }
    }

    fun loadRecipeDetails(
        id: Int,
        onResult: (Recipe?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val response = requestSemaphore.withPermit {
                    MealApiService.api.getMealById(id.toString())
                }

                val meal = response.meals?.firstOrNull()
                    ?: throw SerializationException("Invalid meal response")

                onResult(meal.toRecipe())

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                errorMessage = getErrorMessage(e)
                onResult(null)
            }
        }
    }
}
