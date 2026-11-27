package com.example.finance.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ── Light scheme ─────────────────────────────────────────────────────
val LightPrimary = Color(0xFF4F46E5)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE0E7FF)
val LightOnPrimaryContainer = Color(0xFF312E81)
val LightSecondary = Color(0xFF7C3AED)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFEDE9FE)
val LightOnSecondaryContainer = Color(0xFF4C1D95)
val LightTertiary = Color(0xFFEC4899)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFFCE7F3)
val LightOnTertiaryContainer = Color(0xFF831843)
val LightBackground = Color(0xFFF6F7FB)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF111827)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF4F5FA)
val LightSurfaceContainer = Color(0xFFEFF1F7)
val LightSurfaceContainerHigh = Color(0xFFE8EAF2)
val LightSurfaceContainerHighest = Color(0xFFE2E5EE)
val LightOnSurfaceVariant = Color(0xFF6B7280)
val LightOutline = Color(0xFF9CA3AF)
val LightOutlineVariant = Color(0xFFE5E7EB)
val LightError = Color(0xFFDC2626)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFEE2E2)
val LightOnErrorContainer = Color(0xFF7F1D1D)

// ── Dark scheme (ink navy) ───────────────────────────────────────────
val DarkPrimary = Color(0xFF818CF8)
val DarkOnPrimary = Color(0xFF1E1B4B)
val DarkPrimaryContainer = Color(0xFF3730A3)
val DarkOnPrimaryContainer = Color(0xFFE0E7FF)
val DarkSecondary = Color(0xFFA78BFA)
val DarkOnSecondary = Color(0xFF2E1065)
val DarkSecondaryContainer = Color(0xFF5B21B6)
val DarkOnSecondaryContainer = Color(0xFFEDE9FE)
val DarkTertiary = Color(0xFFF472B6)
val DarkOnTertiary = Color(0xFF500724)
val DarkTertiaryContainer = Color(0xFF9D174D)
val DarkOnTertiaryContainer = Color(0xFFFCE7F3)
val DarkBackground = Color(0xFF0E1116)
val DarkSurface = Color(0xFF151A22)
val DarkOnSurface = Color(0xFFF3F4F6)
val DarkSurfaceContainerLowest = Color(0xFF10141B)
val DarkSurfaceContainerLow = Color(0xFF171D26)
val DarkSurfaceContainer = Color(0xFF1C2330)
val DarkSurfaceContainerHigh = Color(0xFF242C3B)
val DarkSurfaceContainerHighest = Color(0xFF2C3546)
val DarkOnSurfaceVariant = Color(0xFF9AA3B2)
val DarkOutline = Color(0xFF4B5563)
val DarkOutlineVariant = Color(0xFF2A3342)
val DarkError = Color(0xFFF87171)
val DarkOnError = Color(0xFF450A0A)
val DarkErrorContainer = Color(0xFF7F1D1D)
val DarkOnErrorContainer = Color(0xFFFECACA)

// ── Semantic finance colors ──────────────────────────────────────────
@Immutable
data class FinanceColors(
    val income: Color,
    val onIncomeContainer: Color,
    val incomeContainer: Color,
    val expense: Color,
    val onExpenseContainer: Color,
    val expenseContainer: Color,
    val warning: Color,
    val accentBlue: Color,
    val accentPurple: Color
)

val LightFinanceColors = FinanceColors(
    income = Color(0xFF10B981),
    incomeContainer = Color(0xFFD1FAE5),
    onIncomeContainer = Color(0xFF065F46),
    expense = Color(0xFFF43F5E),
    expenseContainer = Color(0xFFFFE4E6),
    onExpenseContainer = Color(0xFF9F1239),
    warning = Color(0xFFF59E0B),
    accentBlue = Color(0xFF3B82F6),
    accentPurple = Color(0xFF8B5CF6)
)

val DarkFinanceColors = FinanceColors(
    income = Color(0xFF34D399),
    incomeContainer = Color(0xFF065F46),
    onIncomeContainer = Color(0xFFD1FAE5),
    expense = Color(0xFFFB7185),
    expenseContainer = Color(0xFF9F1239),
    onExpenseContainer = Color(0xFFFFE4E6),
    warning = Color(0xFFFBBF24),
    accentBlue = Color(0xFF60A5FA),
    accentPurple = Color(0xFFA78BFA)
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }
