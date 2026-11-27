package com.example.finance.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

@Immutable
data class FinanceGradients(
    val hero: Brush,
    val income: Brush,
    val expense: Brush,
    val accent: Brush,
    val memberA: Brush,
    val memberB: Brush
)

val LightFinanceGradients = FinanceGradients(
    hero = Brush.linearGradient(
        listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFA855F7))
    ),
    income = Brush.linearGradient(
        listOf(Color(0xFF059669), Color(0xFF34D399))
    ),
    expense = Brush.linearGradient(
        listOf(Color(0xFFE11D48), Color(0xFFFB7185))
    ),
    accent = Brush.linearGradient(
        listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6))
    ),
    memberA = Brush.linearGradient(
        listOf(Color(0xFF4F46E5), Color(0xFF818CF8))
    ),
    memberB = Brush.linearGradient(
        listOf(Color(0xFFDB2777), Color(0xFFF472B6))
    )
)

val DarkFinanceGradients = FinanceGradients(
    hero = Brush.linearGradient(
        listOf(Color(0xFF312E81), Color(0xFF5B21B6))
    ),
    income = Brush.linearGradient(
        listOf(Color(0xFF065F46), Color(0xFF10B981))
    ),
    expense = Brush.linearGradient(
        listOf(Color(0xFF9F1239), Color(0xFFF43F5E))
    ),
    accent = Brush.linearGradient(
        listOf(Color(0xFF1D4ED8), Color(0xFF7C3AED))
    ),
    memberA = Brush.linearGradient(
        listOf(Color(0xFF3730A3), Color(0xFF6366F1))
    ),
    memberB = Brush.linearGradient(
        listOf(Color(0xFF9D174D), Color(0xFFEC4899))
    )
)

val LocalFinanceGradients = staticCompositionLocalOf { LightFinanceGradients }
