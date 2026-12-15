package dev.eightsix.opencode.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.groupedShape
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** One bucket of the context window as the server measured it (experimental context/usage endpoint). */
data class ContextBucket(
    val id: String,
    val tokens: Long,
    val count: Int,
)

data class ContextUsage(
    val measured: Long,
    val limit: Long,
    val cachePercent: Int,
    val buckets: List<ContextBucket>,
    val tools: List<String>? = null,
    val toolsSource: String? = null,
) {
    val total: Long get() = buckets.sumOf { it.tokens }.coerceAtLeast(1)
}

/** What the sheet shows: nothing, loading, the usage, or a failure (older servers answer 404). */
data class ContextState(
    val open: Boolean = false,
    val usage: ContextUsage? = null,
    val failed: Boolean = false,
    val mcpServers: List<dev.eightsix.opencode.core.model.McpServer>? = null,
    val mcpFailed: Boolean = false,
)

internal fun parseContextUsage(response: JsonElement): ContextUsage? {
    val data = (response as? JsonObject)?.get("data") as? JsonObject ?: return null
    val window = data["window"] as? JsonObject

    fun long(
        o: JsonObject?,
        key: String,
    ) = (o?.get(key) as? JsonPrimitive)?.longOrNull ?: 0L
    val last = (data["cache"] as? JsonObject)?.get("last") as? JsonObject
    val input = long(last, "input")
    val read = long(last, "cacheRead")
    val write = long(last, "cacheWrite")
    val denom = input + read + write
    val buckets =
        (data["buckets"] as? JsonArray)
            .orEmpty()
            .mapNotNull { b ->
                val o = b as? JsonObject ?: return@mapNotNull null
                val id = (o["id"] as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
                val tokens = long(o, "tokens")
                if (tokens <= 0) null else ContextBucket(id, tokens, (o["count"] as? JsonPrimitive)?.intOrNull ?: 0)
            }.sortedByDescending { it.tokens }
    val prompt = data["prompt"] as? JsonObject
    val tools =
        (prompt?.get("tools") as? JsonArray)?.mapNotNull { part ->
            ((part as? JsonObject)?.get("label") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }
    val source = (prompt?.get("source") as? JsonPrimitive)?.contentOrNull
    return ContextUsage(
        long(window, "measured"),
        long(window, "limit"),
        if (denom > 0) (read * 100 / denom).toInt() else 0,
        buckets,
        tools,
        source,
    )
}

internal fun compactTokens(n: Long): String =
    when {
        n >= 1_000_000 -> "%.1fM".format(n / 1_000_000.0)
        n >= 10_000 -> "${n / 1000}k"
        n >= 1_000 -> "%.1fk".format(n / 1_000.0)
        else -> n.toString()
    }

private fun percent(
    part: Long,
    whole: Long,
): String {
    val p = part * 100.0 / whole
    return if (p < 0.1) {
        "<0.1%"
    } else if (p < 1) {
        "%.1f%%".format(p)
    } else {
        "${p.toInt()}%"
    }
}

@Composable
private fun bucketLabel(id: String): String =
    stringResource(
        when (id) {
            "files" -> R.string.ctx_files
            "shell" -> R.string.ctx_shell
            "reasoning" -> R.string.ctx_reasoning
            "media" -> R.string.ctx_media
            "agents" -> R.string.ctx_agents
            "codemode" -> R.string.ctx_codemode
            "chat" -> R.string.ctx_chat
            "compaction" -> R.string.ctx_compaction
            "notices" -> R.string.ctx_notices
            "skills" -> R.string.ctx_skills
            "agents_global" -> R.string.ctx_agents_global
            "agents_local" -> R.string.ctx_agents_local
            "mcp" -> R.string.ctx_mcp
            "cm_catalog" -> R.string.ctx_cm_catalog
            else -> R.string.ctx_baseline
        },
    )

@Composable
private fun bucketColor(index: Int): Color {
    val s = MaterialTheme.colorScheme
    val list =
        listOf(
            s.primary,
            s.tertiary,
            s.error,
            s.secondary,
            androidx.compose.ui.graphics
                .lerp(s.primary, s.error, 0.5f),
            androidx.compose.ui.graphics
                .lerp(s.tertiary, s.secondary, 0.5f),
            s.outline,
            androidx.compose.ui.graphics
                .lerp(s.primary, s.tertiary, 0.5f),
        )
    return list[index % list.size]
}

/** The context usage summary (numbers plus stacked bar), always visible outside the collapsed Context section. */
internal fun androidx.compose.foundation.lazy.LazyListScope.contextSummary(state: ContextState) {
    val usage = state.usage ?: return
    item(key = "ctx-head") {
        Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                compactTokens(usage.measured) + (if (usage.limit > 0) " / " + compactTokens(usage.limit) else "") +
                    " · " + stringResource(R.string.ctx_cached, usage.cachePercent),
                style = MaterialTheme.typography.titleLarge,
            )
            Row(Modifier.fillMaxWidth().height(10.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                usage.buckets.forEachIndexed { i, b ->
                    Box(
                        Modifier
                            .weight(b.tokens.toFloat().coerceAtLeast(1f))
                            .height(10.dp)
                            .background(bucketColor(i), RoundedCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}

/** The collapsible Context details: per-bucket breakdown, or the loading/failure state. */
internal fun androidx.compose.foundation.lazy.LazyListScope.contextDetailItems(state: ContextState) {
    val usage = state.usage
    when {
        usage != null -> {
            bucketRows(R.string.ctx_breakdown, usage.buckets, usage)
        }

        state.failed -> {
            item(key = "ctx-failed") { Text(stringResource(R.string.ctx_failed), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }

        else -> {
            item(key = "ctx-loading") {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.bucketRows(
    title: Int,
    rows: List<ContextBucket>,
    usage: ContextUsage,
) {
    if (rows.isEmpty()) return
    item(key = "grid$title") { BucketGrid(title, rows, usage) }
}

/** Buckets two per row; six show by default so the section keeps a fixed height, the rest unfold on request. */
@Composable
private fun BucketGrid(
    title: Int,
    rows: List<ContextBucket>,
    usage: ContextUsage,
) {
    var all by androidx.compose.runtime.saveable
        .rememberSaveable(title) { androidx.compose.runtime.mutableStateOf(false) }
    val shown = if (all) rows else rows.take(COLLAPSED_BUCKETS)
    Column(Modifier.fillMaxWidth().then(if (LocalReduceMotion.current) Modifier else Modifier.animateContentSize())) {
        SectionTitle(title, compactTokens(rows.sumOf { it.tokens }))
        androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(8.dp)) {
                shown.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth()) {
                        pair.forEach { b -> BucketCell(b, usage.buckets.indexOf(b), Modifier.weight(1f)) }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
        }
        if (rows.size > COLLAPSED_BUCKETS) {
            OcButton(onClick = { all = !all }) {
                Text(stringResource(if (all) R.string.ctx_less else R.string.ctx_more, rows.size - COLLAPSED_BUCKETS))
            }
        }
    }
}

@Composable
private fun BucketCell(
    b: ContextBucket,
    index: Int,
    modifier: Modifier = Modifier,
) {
    Row(modifier.height(40.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.padding(end = 8.dp).size(8.dp).background(bucketColor(index), CircleShape))
        Text(
            bucketLabel(b.id),
            Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            compactTokens(b.tokens),
            style = MaterialTheme.typography.labelLarge,
            fontFamily =
                dev.eightsix.opencode.core.ui
                    .ocMonoFamily(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private const val COLLAPSED_BUCKETS = 6

@Composable
private fun SectionTitle(
    title: Int,
    total: String,
) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
        Text(
            stringResource(title),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(total, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
