package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Every drawer in the app shares this limit, so none of them covers the whole screen. */
const val SHEET_MAX_SCREEN_FRACTION = 0.78f

/** The one modal bottom sheet: same maximum height and width everywhere. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcModalSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val max = (LocalConfiguration.current.screenHeightDp * SHEET_MAX_SCREEN_FRACTION).dp
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        sheetMaxWidth = 640.dp,
        // Bottom insets belong to the sheet body (navigationBarsPadding / imePadding), applied once per sheet.
        contentWindowInsets = { WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top) },
    ) {
        Column(modifier.fillMaxWidth().heightIn(max = max), content = content)
    }
}

/** Human name of a provider id; the server only sends ids such as "claude-agent". */
fun providerName(id: String): String =
    when (id.lowercase()) {
        "claude-agent", "anthropic" -> "Claude"
        "openai" -> "OpenAI"
        "opencode" -> "OpenCode"
        "google", "google-vertex" -> "Google"
        "github-copilot" -> "GitHub Copilot"
        "openrouter" -> "OpenRouter"
        "xai" -> "xAI"
        "deepseek" -> "DeepSeek"
        "mistral" -> "Mistral"
        "ollama" -> "Ollama"
        "amazon-bedrock" -> "Amazon Bedrock"
        "azure" -> "Azure"
        "groq" -> "Groq"
        "lmstudio" -> "LM Studio"
        else -> id.split('-', '_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    }

private fun providerColor(id: String): Color =
    when (id.lowercase()) {
        "claude-agent", "anthropic" -> Color(0xFFD97757)
        "openai" -> Color(0xFF10A37F)
        "google", "google-vertex" -> Color(0xFF4285F4)
        "deepseek" -> Color(0xFF4D6BFE)
        "mistral" -> Color(0xFFFA520F)
        "xai" -> Color(0xFF444444)
        "github-copilot" -> Color(0xFF6E40C9)
        "openrouter" -> Color(0xFF6467F2)
        "groq" -> Color(0xFFF55036)
        "ollama" -> Color(0xFF555555)
        else -> Color.hsv((id.hashCode().mod(360)).toFloat(), 0.45f, 0.62f)
    }

/** Provider mark from Rune, with a monogram fallback for unknown providers. */
@Composable
fun ProviderBadge(
    providerId: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
) {
    val mark = providerMark(providerId)
    if (mark != null) {
        Icon(
            painter = painterResource(mark),
            contentDescription = null,
            modifier = modifier.size(size),
            tint = if (mark == R.drawable.provider_302ai) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        val name = providerName(providerId)
        val color = providerColor(providerId)
        Box(modifier.size(size).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Text(
                name.firstOrNull()?.uppercase().orEmpty(),
                color = Color.White,
                fontSize = (size.value * 0.46f).sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** A discrete slider with its labels underneath; the value is committed when the thumb is released. */
@Composable
fun StepSlider(
    labels: List<String>,
    selected: Int,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (labels.size < 2) return
    var drag by remember(selected) { mutableFloatStateOf(selected.coerceAtLeast(0).toFloat()) }
    val index = drag.roundToInt().coerceIn(0, labels.lastIndex)
    Column(modifier.padding(horizontal = 12.dp)) {
        Slider(
            value = drag,
            onValueChange = { drag = it },
            onValueChangeFinished = { if (index != selected) onCommit(index) },
            valueRange = 0f..labels.lastIndex.toFloat(),
            steps = (labels.size - 2).coerceAtLeast(0),
        )
        if (labels.size <= MAX_INLINE_LABELS) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                labels.forEachIndexed { i, label ->
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (i == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (i == index) FontWeight.SemiBold else null,
                        maxLines = 1,
                    )
                }
            }
        } else {
            Text(
                labels[index],
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

private const val MAX_INLINE_LABELS = 5
