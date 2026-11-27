package com.example.finance.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ModernCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.bouncyClickable(onClick = onClick) else Modifier
        ),
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        shadowElevation = if (isDark) 0.dp else 2.dp,
        content = content
    )
}
