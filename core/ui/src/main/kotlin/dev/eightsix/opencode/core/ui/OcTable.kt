package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One row of [OcTable]; [header] rows use the header weight and background. */
data class OcTableRow(
    val cells: List<AnnotatedString>,
    val header: Boolean = false,
)

/**
 * A full-width table with weighted columns and alternating row tint. When [scrollWide] is true and the columns would
 * be narrower than [minCellWidth], the table scrolls sideways instead of squeezing them.
 */
@Composable
fun OcTable(
    rows: List<OcTableRow>,
    modifier: Modifier = Modifier,
    scrollWide: Boolean = true,
    minCellWidth: Dp = 80.dp,
    scrollState: ScrollState? = null,
) {
    val columns = rows.maxOfOrNull { it.cells.size }?.coerceAtLeast(1) ?: 1
    val stripe = MaterialTheme.colorScheme.surfaceContainerHigh
    val state = scrollState ?: rememberScrollState()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val needed = minCellWidth * columns
        val scroll = scrollWide && needed > maxWidth
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(12.dp),
            modifier = if (scroll) Modifier.horizontalScroll(state).width(needed) else Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                var index = 0
                rows.forEach { row ->
                    val bg =
                        if (row.header) {
                            stripe
                        } else if (index % 2 == 1) {
                            stripe
                        } else {
                            Color.Transparent
                        }
                    if (!row.header) index++
                    Row(Modifier.background(bg)) {
                        row.cells.forEach { cell ->
                            Text(
                                cell,
                                Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (row.header) FontWeight.SemiBold else null,
                            )
                        }
                    }
                }
            }
        }
    }
}
