package dev.eightsix.opencode.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion

/**
 * Shows [content] when [visible], growing and shrinking from the top with the content drawn the whole time, so the
 * chat moves with the card instead of jumping or leaving an empty gap. [onExpand] runs once each time it finishes
 * opening. Reduced motion uses a short fade instead of the vertical expansion.
 */
@Composable
fun OcCollapsible(
    visible: Boolean,
    modifier: Modifier = Modifier,
    onExpand: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val transition = remember { MutableTransitionState(visible) }
    transition.targetState = visible
    val currentOnExpanded = rememberUpdatedState(onExpand)
    LaunchedEffect(transition) {
        var wasOpen = transition.currentState
        snapshotFlow { transition.isIdle && transition.currentState }.collect { open ->
            if (open && !wasOpen) currentOnExpanded.value()
            wasOpen = open
        }
    }
    val spec = tween<androidx.compose.ui.unit.IntSize>(EXPAND_MS, easing = FastOutSlowInEasing)
    AnimatedVisibility(
        visibleState = transition,
        modifier = modifier,
        enter =
            if (reduce) {
                fadeIn(tween(FADE_MS))
            } else {
                expandVertically(spec, expandFrom = Alignment.Top) + fadeIn(tween(EXPAND_MS))
            },
        exit =
            if (reduce) {
                fadeOut(tween(FADE_MS))
            } else {
                shrinkVertically(spec, shrinkTowards = Alignment.Top) + fadeOut(tween(EXPAND_MS))
            },
    ) { content() }
}

private const val EXPAND_MS = 240
private const val FADE_MS = 120

/** Explicit visibility animation kept in core/ui so feature modules never call AnimatedVisibility directly. */
@Composable
fun OcAnimatedVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn(),
    exit: ExitTransition = fadeOut(),
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visible, modifier, enter, exit) { content() }
}

/** State-driven visibility animation for popups and transitions that start in a remembered state. */
@Composable
fun OcAnimatedVisibility(
    visibleState: MutableTransitionState<Boolean>,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn(),
    exit: ExitTransition = fadeOut(),
    content: @Composable () -> Unit,
) {
    AnimatedVisibility(visibleState = visibleState, modifier = modifier, enter = enter, exit = exit) { content() }
}
