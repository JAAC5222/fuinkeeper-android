package com.example.finance.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

fun iconForName(name: String): ImageVector = when (name) {
    "restaurant" -> Icons.Filled.Restaurant
    "directions_car" -> Icons.Filled.DirectionsCar
    "home" -> Icons.Filled.Home
    "favorite" -> Icons.Filled.Favorite
    "shopping_cart" -> Icons.Filled.ShoppingCart
    "movie" -> Icons.Filled.Movie
    "school" -> Icons.Filled.School
    "more_horiz" -> Icons.Filled.MoreHoriz
    "work" -> Icons.Filled.Work
    "computer" -> Icons.Filled.Computer
    "trending_up" -> Icons.AutoMirrored.Filled.TrendingUp
    "card_giftcard" -> Icons.Filled.CardGiftcard
    "attach_money" -> Icons.Filled.AttachMoney
    "account_balance_wallet" -> Icons.Filled.AccountBalanceWallet
    "savings" -> Icons.Filled.Savings
    "credit_card" -> Icons.Filled.CreditCard
    "account_balance" -> Icons.Filled.AccountBalance
    else -> Icons.Filled.Category
}

val walletIcons = listOf("account_balance_wallet", "credit_card", "savings", "account_balance", "attach_money")
val categoryExpenseIcons = listOf("restaurant", "directions_car", "home", "favorite", "shopping_cart", "movie", "school", "more_horiz")
val categoryIncomeIcons = listOf("work", "computer", "trending_up", "card_giftcard", "attach_money")
val categoryColors = listOf(
    "#F44336", "#E91E63", "#9C27B0", "#3F51B5", "#2196F3",
    "#00BCD4", "#009688", "#4CAF50", "#8BC34A", "#CDDC39",
    "#FFC107", "#FF9800", "#FF5722", "#795548", "#607D8B"
)
