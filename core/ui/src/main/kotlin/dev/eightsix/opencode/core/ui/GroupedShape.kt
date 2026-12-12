package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Corners for the index-th of size stacked cards: outer corners from the theme, inner corners tight. */
@Composable
fun groupedShape(
    index: Int,
    size: Int,
): Shape {
    val large = MaterialTheme.shapes.large
    val tight = CornerSize(4.dp)
    return when {
        size == 1 -> large
        index == 0 -> large.copy(bottomStart = tight, bottomEnd = tight)
        index == size - 1 -> large.copy(topStart = tight, topEnd = tight)
        else -> large.copy(all = tight)
    }
}
