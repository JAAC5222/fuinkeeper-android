package com.example.finance.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.example.finance.presentation.theme.FinTheme

@Composable
fun GradientHeroCard(
    modifier: Modifier = Modifier,
    brush: Brush = FinTheme.gradients.hero,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val base = modifier
        .then(if (onClick != null) Modifier.bouncyClickable(onClick = onClick) else Modifier)
        .clip(MaterialTheme.shapes.extraLarge)
        .background(brush)
        .padding(24.dp)
    Box(modifier = base, content = content)
}
