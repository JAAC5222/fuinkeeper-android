package com.example.finance.presentation.navigation

sealed class Screen(val route: String) {
    data object Login : Screen("login")
    data object Setup : Screen("setup")
    data object Home : Screen("home")
    data object Register : Screen("register")
    data object Balance : Screen("balance")
    data object Account : Screen("account")
    data object Transactions : Screen("transactions")
    data object Budget : Screen("budget")
    data object Statistics : Screen("statistics")
    data object PendingMovements : Screen("pending_movements")
    data object CategoryDetail : Screen("category_detail/{categoryId}") {
        fun createRoute(categoryId: Long) = "category_detail/$categoryId"
    }
}
