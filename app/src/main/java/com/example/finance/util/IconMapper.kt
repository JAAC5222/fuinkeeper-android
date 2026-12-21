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
    "balance" -> Icons.Filled.Balance
    "calculate" -> Icons.Filled.Calculate
    "euro" -> Icons.Filled.Euro
    "currency_ruble" -> Icons.Filled.CurrencyRuble
    "currency_bitcoin" -> Icons.Filled.CurrencyBitcoin
    "percent" -> Icons.Filled.Percent
    "payments" -> Icons.Filled.Payments
    "local_gas_station" -> Icons.Filled.LocalGasStation
    "flight" -> Icons.Filled.Flight
    "fitness_center" -> Icons.Filled.FitnessCenter
    "pets" -> Icons.Filled.Pets
    "phone_android" -> Icons.Filled.PhoneAndroid
    "coffee" -> Icons.Filled.Coffee
    "checkroom" -> Icons.Filled.Checkroom
    "medical_services" -> Icons.Filled.MedicalServices
    "sports_esports" -> Icons.Filled.SportsEsports
    "receipt" -> Icons.Filled.Receipt
    else -> Icons.Filled.Category
}

val walletIcons = listOf(
    "account_balance_wallet", "account_balance", "credit_card", "savings",
    "balance", "calculate", "directions_car", "home",
    "attach_money", "euro", "currency_ruble", "currency_bitcoin",
    "percent", "payments", "trending_up", "card_giftcard"
)
val walletColors = listOf(
    "#1976F0", "#4FA0D8", "#1CAE66", "#D0AC50", "#FFAA00",
    "#FF5F00", "#F82975", "#E6304B", "#1F4580", "#2E2E30"
)
val categoryExpenseIcons = listOf(
    "restaurant", "directions_car", "home", "favorite", "shopping_cart", "movie",
    "school", "more_horiz", "local_gas_station", "flight", "fitness_center", "pets",
    "phone_android", "coffee", "checkroom", "medical_services", "sports_esports", "receipt"
)
val categoryIncomeIcons = listOf(
    "work", "computer", "trending_up", "card_giftcard", "attach_money", "payments",
    "savings", "account_balance", "home", "school", "favorite", "more_horiz"
)
val categoryColors = listOf(
    "#F44336", "#E91E63", "#9C27B0", "#3F51B5", "#2196F3",
    "#00BCD4", "#009688", "#4CAF50", "#8BC34A", "#CDDC39",
    "#FFC107", "#FF9800", "#FF5722", "#795548", "#607D8B"
)
