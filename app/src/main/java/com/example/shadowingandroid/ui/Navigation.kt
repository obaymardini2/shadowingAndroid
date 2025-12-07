package com.example.shadowingandroid.ui

sealed class Screen(val route: String) {
    data object Dashboard : Screen("dashboard")
    data object Practice : Screen("practice/{storyId}") {
        fun createRoute(storyId: String) = "practice/$storyId"
    }
    data object Vocabulary : Screen("vocabulary")
    data object Impersonation : Screen("impersonation")
}
