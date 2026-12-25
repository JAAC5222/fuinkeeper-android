package com.example.finance.presentation.navigation

import com.example.finance.presentation.shared.ReceivedPaymentHost
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.finance.R
import com.example.finance.presentation.bank.PendingMovementsScreen
import com.example.finance.presentation.budget.BudgetScreen
import com.example.finance.presentation.categories.CategoryDetailScreen
import com.example.finance.presentation.home.HomeScreen
import com.example.finance.presentation.register.RegisterScreenV2
import com.example.finance.presentation.settings.SettingsScreen
import com.example.finance.presentation.shared.SharedBalanceScreen
import com.example.finance.presentation.statistics.StatisticsScreen
import com.example.finance.presentation.transactions.TransactionsScreen

private data class NavItem(
    val screen: Screen,
    val labelRes: Int,
    val icon: ImageVector
)

private val tabRoutes = setOf(Screen.Home.route, Screen.Register.route, Screen.Account.route)

private const val DETAIL_DURATION = 320

private fun detailEnter(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(DETAIL_DURATION, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(DETAIL_DURATION))
}

private fun detailExit(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(DETAIL_DURATION, easing = FastOutSlowInEasing)) { -it / 4 } + fadeOut(tween(DETAIL_DURATION))
}

private fun detailPopEnter(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
    slideInHorizontally(tween(DETAIL_DURATION, easing = FastOutSlowInEasing)) { -it / 4 } + fadeIn(tween(DETAIL_DURATION))
}

private fun detailPopExit(): AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
    slideOutHorizontally(tween(DETAIL_DURATION, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(DETAIL_DURATION))
}

@Composable
fun MainNavigation(navController: NavHostController = rememberNavController()) {
    val items = listOf(
        NavItem(Screen.Home, R.string.nav_home, Icons.Filled.Home),
        NavItem(Screen.Register, R.string.nav_register, Icons.Filled.AccountBalanceWallet),
        NavItem(Screen.Account, R.string.nav_account, Icons.Filled.Person)
    )

    ReceivedPaymentHost()

    Scaffold(
        bottomBar = {
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            AnimatedVisibility(
                visible = currentRoute in tabRoutes,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    tonalElevation = 0.dp
                ) {
                    items.forEach { item ->
                        val selected = currentRoute == item.screen.route
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.1f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "navIconScale"
                        )
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(item.screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    item.icon,
                                    contentDescription = stringResource(item.labelRes),
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                )
                            },
                            label = {
                                Text(
                                    stringResource(item.labelRes),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)) },
            exitTransition = { fadeOut(tween(180)) },
            popEnterTransition = { fadeIn(tween(220)) + scaleIn(initialScale = 0.96f, animationSpec = tween(220)) },
            popExitTransition = { fadeOut(tween(180)) }
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    onNavigateToTransactions = { navController.navigate(Screen.Transactions.route) },
                    onNavigateToBudget = { navController.navigate(Screen.Budget.route) },
                    onNavigateToStatistics = { navController.navigate(Screen.Statistics.route) },
                    onNavigateToBalance = { navController.navigate(Screen.Balance.route) },
                    onNavigateToPending = { navController.navigate(Screen.PendingMovements.route) }
                )
            }
            composable(Screen.Register.route) {
                RegisterScreenV2(
                    onCategoryLongPress = { categoryId ->
                        navController.navigate(Screen.CategoryDetail.createRoute(categoryId))
                    }
                )
            }
            composable(Screen.Account.route) { SettingsScreen() }
            composable(
                route = Screen.Balance.route,
                enterTransition = detailEnter(),
                exitTransition = detailExit(),
                popEnterTransition = detailPopEnter(),
                popExitTransition = detailPopExit()
            ) { SharedBalanceScreen() }
            composable(
                route = Screen.CategoryDetail.route,
                arguments = listOf(navArgument("categoryId") { type = NavType.LongType }),
                enterTransition = detailEnter(),
                exitTransition = detailExit(),
                popEnterTransition = detailPopEnter(),
                popExitTransition = detailPopExit()
            ) {
                CategoryDetailScreen(onNavigateBack = { navController.popBackStack() })
            }
            composable(
                route = Screen.Transactions.route,
                enterTransition = detailEnter(),
                exitTransition = detailExit(),
                popEnterTransition = detailPopEnter(),
                popExitTransition = detailPopExit()
            ) { TransactionsScreen(onNavigateBack = { navController.popBackStack() }) }
            composable(
                route = Screen.Budget.route,
                enterTransition = detailEnter(),
                exitTransition = detailExit(),
                popEnterTransition = detailPopEnter(),
                popExitTransition = detailPopExit()
            ) { BudgetScreen(onNavigateBack = { navController.popBackStack() }) }
            composable(
                route = Screen.Statistics.route,
                enterTransition = detailEnter(),
                exitTransition = detailExit(),
                popEnterTransition = detailPopEnter(),
                popExitTransition = detailPopExit()
            ) { StatisticsScreen(onNavigateBack = { navController.popBackStack() }) }
            composable(
                route = Screen.PendingMovements.route,
                enterTransition = detailEnter(),
                exitTransition = detailExit(),
                popEnterTransition = detailPopEnter(),
                popExitTransition = detailPopExit()
            ) { PendingMovementsScreen(onNavigateBack = { navController.popBackStack() }) }
        }
    }
}
