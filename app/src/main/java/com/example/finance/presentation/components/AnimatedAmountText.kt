package com.example.finance.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.example.finance.presentation.theme.MoneyMedium
import com.example.finance.util.formatMoney

/**
 * Contador numérico animado. Usar estilos con fontFeatureSettings "tnum"
 * (MoneyDisplay/MoneyMedium) para que la anchura no baile.
 * Precisión Float suficiente para importes < ~16M.
 */
@Composable
fun AnimatedAmountText(
    amount: Double,
    modifier: Modifier = Modifier,
    style: TextStyle = MoneyMedium,
    color: Color = Color.Unspecified,
    prefix: String = ""
) {
    val animated by animateFloatAsState(
        targetValue = amount.toFloat(),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "amount"
    )
    Text(
        text = prefix + formatMoney(animated.toDouble()),
        modifier = modifier,
        style = style,
        color = color
    )
}

@Composable
fun AnimatedPercentText(
    percent: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MoneyMedium,
    color: Color = Color.Unspecified
) {
    val animated by animateFloatAsState(
        targetValue = percent.toFloat(),
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "percent"
    )
    Text(
        text = "${animated.toInt()}%",
        modifier = modifier,
        style = style,
        color = color
    )
}
