package com.example.finance.presentation.statistics

import com.example.finance.presentation.components.TranslatedContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.finance.R
import com.example.finance.presentation.components.AnimatedAmountText
import com.example.finance.presentation.components.AnimatedPercentText
import com.example.finance.presentation.components.AnimatedProgressBar
import com.example.finance.presentation.components.GradientHeroCard
import com.example.finance.presentation.components.ModernCard
import com.example.finance.presentation.components.StaggeredItem
import com.example.finance.presentation.theme.FinTheme
import com.example.finance.util.formatMoney
import com.example.finance.util.monthName

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    onNavigateBack: () -> Unit = {},
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savingsRate = if (state.totalIncome > 0) {
        (((state.totalIncome - state.totalExpense) / state.totalIncome) * 100).coerceAtLeast(0.0)
    } else 0.0
    var direction by remember { mutableIntStateOf(1) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_statistics)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        direction = -1
                        viewModel.previousMonth()
                    }) { Icon(Icons.Filled.ChevronLeft, contentDescription = null) }
                    AnimatedContent(
                        targetState = state.month to state.year,
                        transitionSpec = {
                            (slideInHorizontally(tween(250)) { direction * it / 2 } + fadeIn(tween(250))) togetherWith
                                (slideOutHorizontally(tween(250)) { -direction * it / 2 } + fadeOut(tween(200)))
                        },
                        label = "monthLabel"
                    ) { (month, year) ->
                        Text(
                            "${monthName(month)} $year",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = {
                        direction = 1
                        viewModel.nextMonth()
                    }) { Icon(Icons.Filled.ChevronRight, contentDescription = null) }
                }
            }

            item {
                StaggeredItem(index = 0) {
                    GradientHeroCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        stringResource(R.string.stats_monthly_performance).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                    Text(
                                        stringResource(R.string.stats_healthy_growth),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        stringResource(R.string.stats_savings_rate).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )
                                    AnimatedPercentText(
                                        percent = savingsRate.toInt(),
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                val bars = listOf(0.35f, 0.52f, 0.48f, 0.72f, 1f)
                                bars.forEachIndexed { index, ratio ->
                                    val animatedRatio by animateFloatAsState(
                                        targetValue = ratio,
                                        animationSpec = tween(
                                            durationMillis = 700,
                                            delayMillis = index * 80,
                                            easing = FastOutSlowInEasing
                                        ),
                                        label = "bar$index"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height((36 * animatedRatio + 8).dp)
                                            .background(
                                                Color.White.copy(alpha = if (index == bars.lastIndex) 0.85f else 0.35f),
                                                RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                            )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HeroStatChip(
                                    label = stringResource(R.string.stats_income),
                                    value = "+${formatMoney(state.totalIncome)}",
                                    modifier = Modifier.weight(1f)
                                )
                                HeroStatChip(
                                    label = stringResource(R.string.stats_expenses),
                                    value = "-${formatMoney(state.totalExpense)}",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                StaggeredItem(index = 1) {
                    ModernCard(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatRow(
                                label = stringResource(R.string.stats_income),
                                amount = state.totalIncome,
                                color = FinTheme.colors.income
                            )
                            StatRow(
                                label = stringResource(R.string.stats_expenses),
                                amount = state.totalExpense,
                                color = FinTheme.colors.expense
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.stats_net_balance),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                AnimatedAmountText(
                                    amount = state.totalIncome - state.totalExpense,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (state.totalIncome >= state.totalExpense) {
                                        FinTheme.colors.income
                                    } else {
                                        FinTheme.colors.expense
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (state.categoryBreakdown.isEmpty()) {
                item { Text(stringResource(R.string.stats_no_data)) }
            } else {
                val maxAmount = state.categoryBreakdown.maxOf { it.amount }.coerceAtLeast(1.0)
                itemsIndexed(state.categoryBreakdown) { index, item ->
                    StaggeredItem(index = 2 + index) {
                        ModernCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(safeParseColor(item.color))
                                        )
                                        TranslatedContent(listOf(item.name)) { (name) ->
                                            Text(name, style = MaterialTheme.typography.titleSmall)
                                        }
                                    }
                                    Text(
                                        formatMoney(item.amount),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                val categoryColor = safeParseColor(item.color)
                                AnimatedProgressBar(
                                    progress = (item.amount / maxAmount).toFloat(),
                                    brush = Brush.linearGradient(
                                        listOf(categoryColor, categoryColor.copy(alpha = 0.6f))
                                    ),
                                    trackColor = categoryColor.copy(alpha = 0.1f),
                                    height = 6.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .background(Color.White.copy(alpha = 0.15f))
            .padding(12.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f)
        )
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun StatRow(label: String, amount: Double, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Text(formatMoney(amount), fontWeight = FontWeight.SemiBold, color = color)
    }
}

private fun safeParseColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        Color(0xFF3B82F6)
    }
}
