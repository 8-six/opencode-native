package dev.eightsix.opencode.core.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion

private const val PAGE_MS = 300

/** Material 3 emphasized decelerate for screen transitions (01 §5.2). */
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

/** Forward navigation (01 §5.2): the new page slides in from the end (10% width) and fades in; reduced motion fades. */
fun ocPushTransition(reduceMotion: Boolean): ContentTransform = pageTransition(reduceMotion, forward = true)

/** Back navigation: the mirror of [ocPushTransition]. */
fun ocPopTransition(reduceMotion: Boolean): ContentTransform = pageTransition(reduceMotion, forward = false)

private fun pageTransition(
    reduceMotion: Boolean,
    forward: Boolean,
): ContentTransform {
    val fade = tween<Float>(PAGE_MS, easing = EmphasizedDecelerate)
    if (reduceMotion) return fadeIn(fade) togetherWith fadeOut(fade)
    val slide = tween<IntOffset>(PAGE_MS, easing = EmphasizedDecelerate)
    val enter = slideInHorizontally(slide) { if (forward) it / 10 else -it / 10 }
    return (enter + fadeIn(fade)) togetherWith fadeOut(fade)
}

/**
 * Swaps in-screen pages (Settings categories, the Files preview) with the same push/pop motion as the navigation stack.
 * [depth] orders pages: a deeper page pushes, a shallower one pops. [key] decides when the page changes (state updates
 * inside the same page do not animate).
 */
@Composable
fun <T> OcPageHost(
    page: T,
    depth: (T) -> Int,
    modifier: Modifier = Modifier,
    key: (T) -> Any? = { it },
    content: @Composable (T) -> Unit,
) {
    val reduce = LocalReduceMotion.current
    AnimatedContent(
        targetState = page,
        modifier = modifier,
        contentKey = key,
        transitionSpec = {
            if (depth(targetState) >= depth(initialState)) ocPushTransition(reduce) else ocPopTransition(reduce)
        },
        label = "page",
    ) { content(it) }
}
