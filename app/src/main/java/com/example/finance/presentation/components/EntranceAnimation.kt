package com.example.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/** Entrada escalonada para items de lista: fade + slide con delay según índice. */
@Composable
fun StaggeredItem(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = remember { MutableTransitionState(false).apply { targetState = true } }
    val delay = (index * 45).coerceAtMost(360)
    AnimatedVisibility(
        visibleState = state,
        modifier = modifier,
        enter = fadeIn(tween(durationMillis = 300, delayMillis = delay)) +
                slideInVertically(tween(durationMillis = 350, delayMillis = delay)) { it / 3 }
    ) {
        content()
    }
}
