package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
) {
    val total: Long get() = buckets.sumOf { it.tokens }.coerceAtLeast(1)
}

/** What the sheet shows: nothing, loading, the usage, or a failure (older servers answer 404). */
data class ContextState(
    val open: Boolean = false,
    val usage: ContextUsage? = null,
    val failed: Boolean = false,
)

private val SETUP_IDS = setOf("skills", "agents_global", "agents_local", "mcp", "cm_catalog", "baseline")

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
    return ContextUsage(long(window, "measured"), long(window, "limit"), if (denom > 0) (read * 100 / denom).toInt() else 0, buckets)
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
    return listOf(s.primary, s.tertiary, s.secondary, s.error, s.inversePrimary, s.outline, s.primaryContainer, s.tertiaryContainer)[
        index %
            8,
    ]
}

/** Context usage like the opencode desktop Context tab: total, cache hit, a stacked bar and per-bucket rows. */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ContextSheet(
    state: ContextState,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        val usage = state.usage
        when {
            usage != null -> {
                val session = usage.buckets.filter { it.id !in SETUP_IDS }
                val setup = usage.buckets.filter { it.id in SETUP_IDS }
                LazyColumn(Modifier.navigationBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    item {
                        Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(R.string.ctx_title),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics { heading() },
                            )
                            Text(
                                compactTokens(usage.measured) + (if (usage.limit > 0) " / " + compactTokens(usage.limit) else "") +
                                    " · " + stringResource(R.string.ctx_cached, usage.cachePercent),
                                style = MaterialTheme.typography.headlineSmall,
                            )
                            if (usage.limit > 0) {
                                LinearProgressIndicator(
                                    progress = { (usage.measured.toFloat() / usage.limit).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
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
                    bucketRows(R.string.ctx_session, session, usage)
                    bucketRows(R.string.ctx_setup, setup, usage)
                    item { Box(Modifier.height(16.dp)) }
                }
            }

            state.failed -> {
                Text(
                    stringResource(R.string.ctx_failed),
                    Modifier.padding(24.dp).navigationBarsPadding(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            else -> {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { LoadingIndicator() }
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
    item(key = "h$title") { SectionTitle(title, compactTokens(rows.sumOf { it.tokens })) }
    items(rows.size, key = { rows[it].id }) { i ->
        val b = rows[i]
        androidx.compose.material3.Surface(
            Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = groupedShape(i, rows.size),
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(bucketLabel(b.id), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                    LinearProgressIndicator(
                        progress = { (b.tokens.toFloat() / usage.total).coerceIn(0f, 1f) },
                        Modifier.padding(top = 6.dp).fillMaxWidth(),
                    )
                }
                Column(Modifier.width(72.dp), horizontalAlignment = Alignment.End) {
                    Text(compactTokens(b.tokens), style = MaterialTheme.typography.titleMedium)
                    Text(
                        percent(b.tokens, usage.total),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(
    title: Int,
    total: String,
) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 12.dp, bottom = 6.dp)) {
        Text(
            stringResource(title),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(total, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
