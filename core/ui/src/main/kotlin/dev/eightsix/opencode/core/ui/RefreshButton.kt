package dev.eightsix.opencode.core.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion

/** Reload button: turns once per tap, and keeps turning while [loading]. */
@Composable
fun RefreshButton(
    onClick: () -> Unit,
    description: String?,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
    enabled: Boolean = true,
    tonal: Boolean = false,
) {
    val reduce = LocalReduceMotion.current
    var taps by remember { mutableIntStateOf(0) }
    val turn by animateFloatAsState(taps * FULL_TURN, if (reduce) snap() else tween(TURN_MS), label = "refresh")
    val click = {
        taps++
        onClick()
    }
    val icon: @Composable () -> Unit = {
        if (loading && !reduce) {
            val spin by rememberInfiniteTransition(label = "spin")
                .animateFloat(0f, FULL_TURN, infiniteRepeatable(tween(SPIN_MS, easing = LinearEasing), RepeatMode.Restart), label = "angle")
            OcIcon(OcIcons.Sync, description, Modifier.rotate(spin))
        } else {
            OcIcon(OcIcons.Sync, description, Modifier.rotate(if (loading) 0f else turn))
        }
    }
    if (tonal) {
        FilledTonalIconButton(onClick = click, modifier = modifier, enabled = enabled, content = icon)
    } else {
        IconButton(onClick = click, modifier = modifier, enabled = enabled, content = icon)
    }
}

private const val FULL_TURN = 360f
private const val TURN_MS = 500
private const val SPIN_MS = 900
