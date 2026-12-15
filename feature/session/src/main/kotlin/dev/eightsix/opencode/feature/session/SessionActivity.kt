package dev.eightsix.opencode.feature.session

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.AssistantMessage
import dev.eightsix.opencode.core.model.Message
import dev.eightsix.opencode.core.model.ModelRef
import dev.eightsix.opencode.core.model.ToolPart
import dev.eightsix.opencode.core.ui.OcIcon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Model display names by model id, for the transcript (model switch dividers). */
val LocalModelNames = androidx.compose.runtime.compositionLocalOf<Map<String, String>> { emptyMap() }

/** Reduced motion for transcript decorations that animate forever. */
val LocalReduceMotion = androidx.compose.runtime.compositionLocalOf { false }

/**
 * Joins consecutive assistant steps into one block, so a turn's tool calls form one run instead of one run per step.
 * Steps join only when the earlier one has no error and both use the same model; the block keeps the first step's id.
 */
internal fun mergeAssistantSteps(messages: List<Message>): List<Message> {
    val out = ArrayList<Message>(messages.size)
    for (message in messages) {
        val previous = out.lastOrNull()
        if (message is AssistantMessage && previous is AssistantMessage && previous.error == null &&
            sameModel(previous.model, message.model)
        ) {
            out[out.size - 1] =
                previous.copy(
                    content = previous.content + message.content,
                    time = previous.time.copy(completed = message.time.completed, streamed = message.time.streamed),
                    finish = message.finish,
                    cost = sumOrNull(previous.cost, message.cost),
                    tokens = message.tokens ?: previous.tokens,
                    error = message.error,
                    retry = message.retry,
                )
        } else {
            out += message
        }
    }
    return out
}

private fun sameModel(
    a: ModelRef?,
    b: ModelRef?,
): Boolean = a == null || b == null || (a.id == b.id && a.providerID == b.providerID && a.variant == b.variant)

private fun sumOrNull(
    a: Double?,
    b: Double?,
): Double? = if (a == null && b == null) null else (a ?: 0.0) + (b ?: 0.0)

/** Ids of assistant messages whose model (or effort) differs from the assistant message before them. */
internal fun modelSwitches(messages: List<Message>): Map<String, ModelRef> {
    var last: ModelRef? = null
    val out = HashMap<String, ModelRef>()
    for (message in messages) {
        if (message !is AssistantMessage) continue
        val model = message.model ?: continue
        val previous = last
        if (previous != null && (previous.id != model.id || previous.providerID != model.providerID || previous.variant != model.variant)) {
            out[message.id] = model
        }
        last = model
    }
    return out
}

/** "Read ×3, Edit ×2, Bash": the tools of a run in first-use order, with a count when used more than once. */
internal fun toolSummary(parts: List<ToolPart>): String =
    parts
        .groupingBy { titleOf(it.name) }
        .eachCount()
        .entries
        .joinToString(", ") { (name, count) -> if (count > 1) "$name ×$count" else name }

/** Share of the model's context window that the last step used, or null when unknown. */
internal fun contextFill(
    messages: List<Message>,
    limit: Long,
): Float? {
    if (limit <= 0) return null
    val used =
        messages
            .asReversed()
            .firstNotNullOfOrNull { m -> (m as? AssistantMessage)?.tokens?.total?.takeIf { it > 0 } }
            ?: return null
    return (used / limit).toFloat().coerceIn(0f, 1f)
}

/** Whether to name the default reasoning effort ("Default") next to a model. Off by default. */
val LocalShowDefaultEffort = androidx.compose.runtime.compositionLocalOf { false }

/** The effort to show next to a model name, or null when it is the default one and that is hidden. */
fun shownEffort(
    variant: String?,
    showDefault: Boolean,
): String? {
    val isDefault = variant == null || variant.equals("default", ignoreCase = true)
    return when {
        isDefault && !showDefault -> null
        variant == null -> "Default"
        else -> variant.replaceFirstChar { it.uppercase() }
    }
}

@Composable
fun ModelSwitchDivider(
    model: ModelRef,
    modifier: Modifier = Modifier,
) {
    val name = LocalModelNames.current[model.id] ?: modelLabel(model.id)
    val effort = shownEffort(model.variant, LocalShowDefaultEffort.current)
    val label =
        if (effort == null) {
            stringResource(R.string.session_model_switched, name)
        } else {
            stringResource(R.string.session_model_switched_effort, name, effort)
        }
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(Modifier.weight(1f).widthIn(min = 16.dp))
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) {
            OcIcon(OcIcons.AutoAwesome, null, Modifier.size(16.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        HorizontalDivider(Modifier.weight(1f).widthIn(min = 16.dp))
    }
}

/** The agent is busy: an animated dot grid and "Working". */
@Composable
fun WorkingRow(
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.session_working),
) {
    Row(
        modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        DotMatrixSpinner(Modifier.size(18.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A 5×5 dot grid with a wave that sweeps out from the center. Still under reduced motion. */
@Composable
fun DotMatrixSpinner(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    val reduce = LocalReduceMotion.current
    val phase =
        if (reduce) {
            STILL_PHASE
        } else {
            val transition = rememberInfiniteTransition(label = "dots")
            transition
                .animateFloat(
                    0f,
                    1f,
                    infiniteRepeatable(tween(SPINNER_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart),
                    label = "phase",
                ).value
        }
    Canvas(modifier) {
        val n = GRID
        val step = size.minDimension / n
        val radius = step * DOT_RATIO
        val center = (n - 1) / 2f
        for (row in 0 until n) {
            for (col in 0 until n) {
                val dist = abs(row - center) + abs(col - center)
                val wave = sin((dist / (n - 1) - phase) * 2 * PI).toFloat()
                val alpha = MIN_ALPHA + (1 - MIN_ALPHA) * ((wave + 1) / 2)
                drawCircle(color.copy(alpha = color.alpha * alpha), radius, Offset(step * (col + 0.5f), step * (row + 0.5f)))
            }
        }
    }
}

/** A thin ring around the overflow button that fills with the context window use. */
@Composable
fun ContextRing(
    fill: Float,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val percent = (fill * PERCENT).toInt()
    val description = stringResource(R.string.session_context_used, percent)
    val color =
        when {
            fill >= CONTEXT_DANGER -> MaterialTheme.colorScheme.error
            fill >= CONTEXT_WARN -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        }
    Box(modifier.semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            // No minimum arc: a short tick at the top reads as a loading spinner.
            progress = { if (fill < MIN_RING) 0f else fill },
            modifier = Modifier.size(RING_SIZE),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeWidth = 2.5.dp,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
        )
        content()
    }
}

/**
 * Keeps a scroll inside a card from moving the chat when the card reaches its end, and fades the edge that has more content.
 * Put it before the card's verticalScroll.
 */
internal fun Modifier.containedScroll(state: ScrollState): Modifier =
    nestedScroll(ContainScroll).drawWithContent {
        drawContent()
        val fade = FADE_HEIGHT.toPx().coerceAtMost(size.height / 2)
        val shade = Color.Black.copy(alpha = FADE_ALPHA)
        if (state.canScrollBackward) {
            drawRect(Brush.verticalGradient(listOf(shade, Color.Transparent), 0f, fade), size = Size(size.width, fade))
        }
        if (state.canScrollForward) {
            drawRect(
                Brush.verticalGradient(listOf(Color.Transparent, shade), size.height - fade, size.height),
                topLeft = Offset(0f, size.height - fade),
                size = Size(size.width, fade),
            )
        }
    }

private object ContainScroll : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = Offset(0f, available.y)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = Velocity(0f, available.y)
}

/**
 * Shows [content] when [visible], growing and shrinking from the top with the content drawn the whole time, so the chat
 * moves with the card instead of jumping or leaving an empty gap. [onExpand] runs once each time it finishes opening.
 */
@Composable
internal fun Expandable(
    visible: Boolean,
    onExpand: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val transition =
        androidx.compose.runtime.remember {
            androidx.compose.animation.core
                .MutableTransitionState(visible)
        }
    transition.targetState = visible
    val currentOnExpanded = androidx.compose.runtime.rememberUpdatedState(onExpand)
    androidx.compose.runtime.LaunchedEffect(transition) {
        var wasOpen = transition.currentState
        androidx.compose.runtime
            .snapshotFlow { transition.isIdle && transition.currentState }
            .collect { open ->
                if (open && !wasOpen) currentOnExpanded.value()
                wasOpen = open
            }
    }
    val spec = tween<androidx.compose.ui.unit.IntSize>(EXPAND_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing)
    androidx.compose.animation.AnimatedVisibility(
        visibleState = transition,
        enter =
            if (reduce) {
                androidx.compose.animation.fadeIn(tween(FADE_MS))
            } else {
                androidx.compose.animation.expandVertically(spec, expandFrom = Alignment.Top) +
                    androidx.compose.animation.fadeIn(tween(EXPAND_MS))
            },
        exit =
            if (reduce) {
                androidx.compose.animation.fadeOut(tween(FADE_MS))
            } else {
                androidx.compose.animation.shrinkVertically(spec, shrinkTowards = Alignment.Top) +
                    androidx.compose.animation.fadeOut(tween(EXPAND_MS))
            },
    ) { content() }
}

private const val EXPAND_MS = 240
private const val FADE_MS = 120
private const val GRID = 5
private const val DOT_RATIO = 0.28f
private const val MIN_ALPHA = 0.15f
private const val STILL_PHASE = 0.25f
private const val SPINNER_PERIOD_MS = 1100
private const val PERCENT = 100
private const val CONTEXT_WARN = 0.7f
private const val CONTEXT_DANGER = 0.9f
private const val MIN_RING = 0.02f
private const val FADE_ALPHA = 0.35f
private val RING_SIZE = 40.dp
private val FADE_HEIGHT = 16.dp
