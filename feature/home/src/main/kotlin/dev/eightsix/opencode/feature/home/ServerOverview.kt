package dev.eightsix.opencode.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.OcDimens
import dev.eightsix.opencode.core.ui.OcGroupTitle
import dev.eightsix.opencode.core.ui.OcSettingRow
import dev.eightsix.opencode.core.ui.groupedShape
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/** The top of the server page: pulse graph, usage totals, then the keys of the server's config. */
internal fun LazyListScope.overviewItems(
    ov: Overview,
    onShell: (String) -> Unit,
    onExperimental: (String, Boolean) -> Unit,
) {
    val facts =
        listOfNotNull(
            ov.info?.hostname?.let { R.string.server_fact_host to it },
            ov.info?.pid?.let { R.string.server_fact_pid to it.toString() },
            ov.info
                ?.paths
                ?.tmp
                ?.let { R.string.server_fact_tmp to it },
        )
    item(key = "ov-pulse") { PulseCard(ov, facts, Modifier.padding(top = 8.dp)) }
    ov.stats?.let { s -> item(key = "ov-stats") { StatsCard(s) } }
    val cfg = ov.config
    if (cfg != null) {
        item(key = "ov-config-title") { OcGroupTitle(R.string.server_config, Modifier.padding(top = OcDimens.sizes.sectionTop)) }
        item(key = "ov-config") { ConfigCard(cfg, ov.shells, onShell, onExperimental) }
    }
}

@Composable
private fun PulseCard(
    ov: Overview,
    facts: List<Pair<Int, String>>,
    modifier: Modifier = Modifier,
) {
    val last = ov.latency.lastOrNull()
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = MaterialTheme.shapes.large) {
                PulseGraph(ov.latency, Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp, vertical = 6.dp))
            }
            Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ov.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(
                            ov.url
                                .removePrefix("http://")
                                .removePrefix("https://")
                                .takeIf { it != ov.name },
                            ov.info?.version?.let { "v$it" },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis,
                    )
                }
                Text(
                    last?.let { "$it ms" } ?: stringResource(R.string.server_unreachable),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = FontFamily.Monospace,
                    color = if (last == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            if (facts.isNotEmpty()) {
                Column(Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    facts.forEach { (label, value) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(label),
                                Modifier.width(FACT_LABEL_WIDTH),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                value,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val FACT_LABEL_WIDTH = 88.dp

/** Heartbeat made of dots: dim grid, bright dots along the latency line, newest on the right. */
@Composable
private fun PulseGraph(
    samples: List<Int?>,
    modifier: Modifier = Modifier,
) {
    val bright = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = DIM_ALPHA)
    val error = MaterialTheme.colorScheme.error
    Canvas(modifier) {
        val dx = size.width / COLS
        val dy = size.height / ROWS
        val r = minOf(dx, dy) * DOT_FRACTION
        val values = samples.takeLast(COLS)
        val known = values.filterNotNull()
        val lo = known.minOrNull() ?: 0
        val hi = (known.maxOrNull() ?: 1).coerceAtLeast(lo + 1)

        fun rowOf(v: Int) = ((ROWS - 1) - ((v - lo).toFloat() / (hi - lo)) * (ROWS - 1)).toInt().coerceIn(0, ROWS - 1)

        fun center(
            col: Int,
            row: Int,
        ) = Offset(col * dx + dx / 2, row * dy + dy / 2)
        for (c in 0 until COLS) for (rw in 0 until ROWS) drawCircle(dim, r * DIM_RADIUS, center(c, rw))
        var prev: Int? = null
        values.forEachIndexed { i, v ->
            val col = COLS - values.size + i
            if (v == null) {
                drawCircle(error, r, center(col, ROWS - 1))
                prev = null
            } else {
                val row = rowOf(v)
                val from = prev ?: row
                for (rw in minOf(from, row)..maxOf(from, row)) drawCircle(bright, r, center(col, rw))
                prev = row
            }
        }
    }
}

private const val COLS = 40
private const val ROWS = 9
private const val DOT_FRACTION = 0.34f
private const val DIM_RADIUS = 0.55f
private const val DIM_ALPHA = 0.12f

@Composable
private fun StatsCard(s: UsageStats) {
    Surface(
        Modifier.padding(top = 8.dp).fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Metric(stringResource(R.string.server_stat_sessions), s.sessions.toString(), Modifier.weight(1f))
                Metric(stringResource(R.string.server_stat_prompts), s.prompts.toString(), Modifier.weight(1f))
                Metric(stringResource(R.string.server_stat_steps), s.steps.toString(), Modifier.weight(1f))
                Metric(stringResource(R.string.server_stat_cost), String.format(java.util.Locale.US, "$%.2f", s.cost), Modifier.weight(1f))
            }
            if (s.activity.isNotEmpty()) {
                // Always 30 slots, newest on the right, so a few days of data do not stretch into wide bars.
                val days = s.activity.takeLast(ACTIVITY_DAYS)
                ActivityBars(List(ACTIVITY_DAYS - days.size) { 0 } + days, Modifier.fillMaxWidth().height(32.dp))
            }
        }
    }
}

@Composable
private fun Metric(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Monospace, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun ActivityBars(
    values: List<Int>,
    modifier: Modifier = Modifier,
) {
    val color = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier) {
        val top = (values.maxOrNull() ?: 1).coerceAtLeast(1)
        val slot = size.width / values.size
        val bar = minOf(slot * BAR_FRACTION, BAR_MAX_DP.dp.toPx())
        values.forEachIndexed { i, v ->
            val h = (v.toFloat() / top * size.height).coerceAtLeast(if (v > 0) bar else 0f)
            val x = i * slot + (slot - bar) / 2
            drawRoundRect(track, Offset(x, 0f), Size(bar, size.height), CornerRadius(bar / 2))
            if (v > 0) drawRoundRect(color, Offset(x, size.height - h), Size(bar, h), CornerRadius(bar / 2))
        }
    }
}

private const val ACTIVITY_DAYS = 30
private const val BAR_FRACTION = 0.6f
private const val BAR_MAX_DP = 10

@Composable
private fun ConfigCard(
    cfg: JsonObject,
    shells: List<String>,
    onShell: (String) -> Unit,
    onExperimental: (String, Boolean) -> Unit,
) {
    var picking by remember { mutableStateOf(false) }

    fun text(key: String) = (cfg[key] as? JsonPrimitive)?.contentOrNull
    val experimental = cfg["experimental"] as? JsonObject
    val shell = text("shell")
    val rows: List<@Composable () -> Unit> =
        buildList {
            add {
                OcSettingRow(
                    OcIcons.Terminal,
                    stringResource(R.string.server_cfg_shell),
                    shell ?: stringResource(R.string.server_cfg_default),
                    Modifier.clickable(enabled = shells.isNotEmpty(), role = Role.Button) { picking = true },
                )
            }
            text("model")?.let { add { OcSettingRow(OcIcons.SmartToy, stringResource(R.string.server_cfg_model), it) } }
            text("default_agent")?.let { add { OcSettingRow(OcIcons.Psychology, stringResource(R.string.server_cfg_agent), it) } }
            text("update")?.let { add { OcSettingRow(OcIcons.Download, stringResource(R.string.server_cfg_update), it) } }
            text("share")?.let { add { OcSettingRow(OcIcons.Cloud, stringResource(R.string.server_cfg_share), it) } }
            listOf("mcp_apps" to R.string.server_cfg_mcp_apps, "env_secrets" to R.string.server_cfg_env_secrets).forEach { (key, label) ->
                val on = (experimental?.get(key) as? JsonPrimitive)?.booleanOrNull ?: false
                add {
                    OcSettingRow(
                        OcIcons.Tune,
                        stringResource(label),
                        stringResource(R.string.server_cfg_experimental),
                        Modifier.toggleable(value = on, role = Role.Switch, onValueChange = { onExperimental(key, it) }),
                    ) { Switch(checked = on, onCheckedChange = null) }
                }
            }
        }
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, row ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = groupedShape(i, rows.size)) { row() }
        }
    }
    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.server_cfg_shell)) },
            text = {
                Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    shells.forEach { path ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(selected = path == shell, role = Role.RadioButton) {
                                    picking = false
                                    onShell(path)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = path == shell, onClick = null)
                            Text(
                                path,
                                Modifier.padding(start = 12.dp),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { picking = false }) { Text(stringResource(R.string.integration_dismiss)) } },
        )
    }
}
