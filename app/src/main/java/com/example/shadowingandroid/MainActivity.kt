package com.example.shadowingandroid

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.shadowingandroid.data.AppDatabase
import com.example.shadowingandroid.data.StoryRepository
import com.example.shadowingandroid.ui.DashboardScreen
import com.example.shadowingandroid.ui.PracticeScreen
import com.example.shadowingandroid.ui.Screen
import com.example.shadowingandroid.ui.VocabularyScreen
import com.example.shadowingandroid.viewmodel.ShadowingViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = AppDatabase.getDatabase(applicationContext, CoroutineScope(SupervisorJob()))
        val repository = StoryRepository(database.storyDao())

        setContent {
            MaterialTheme {
                val navController = rememberNavController()
                NavHost(navController = navController, startDestination = Screen.Dashboard.route) {
                    composable(Screen.Dashboard.route) {
                        val adventStories by repository.adventStories.collectAsState(initial = emptyList())
                        val maxStories by repository.maxStories.collectAsState(initial = emptyList())
                        val practiceStories by repository.practiceStories.collectAsState(initial = emptyList())
                        val completedStories by repository.completedStoryIds.collectAsState(initial = emptyList())
                        val storyScoresList by repository.storyScores.collectAsState(initial = emptyList())
                        
                        val storyScores = storyScoresList.associate { it.storyId to it.maxScore }

                        DashboardScreen(
                            adventStories = adventStories,
                            maxStories = maxStories,
                            practiceStories = practiceStories,
                            completedStoryIds = completedStories.toSet(),
                            storyScores = storyScores,
                            onStoryClick = { id ->
                                navController.navigate(Screen.Practice.createRoute(id))
                            },
                            onVocabularyClick = {
                                navController.navigate(Screen.Vocabulary.route)
                            },
                            onImpersonationClick = {
                                navController.navigate(Screen.Impersonation.route)
                            }
                        )
                    }
                    composable(Screen.Practice.route) { backStackEntry ->
                        val storyId = backStackEntry.arguments?.getString("storyId") ?: return@composable
                        val viewModel: ShadowingViewModel = viewModel(
                            factory = ShadowingViewModelFactory(application, repository)
                        )
                        
                        LaunchedEffect(storyId) {
                            viewModel.loadStory(storyId)
                        }

                        PracticeScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.Vocabulary.route) {
                        val vocabulary by repository.allVocabulary.collectAsState(initial = emptyList())
                        VocabularyScreen(
                            vocabularyList = vocabulary,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Screen.Impersonation.route) {
                         com.example.shadowingandroid.ui.ImpersonationScreen()
                    }
                }
            }
        }
    }
}

class ShadowingViewModelFactory(
    private val application: Application,
    private val repository: StoryRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ShadowingViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ShadowingViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
