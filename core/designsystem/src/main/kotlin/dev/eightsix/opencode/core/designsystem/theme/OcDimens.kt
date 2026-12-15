package dev.eightsix.opencode.core.designsystem.theme

import androidx.compose.ui.unit.dp

/**
 * The only sizes screens use (01 §9). Spacing follows a 4dp grid; pick the nearest step instead of a new value.
 */
object OcDimens {
    /** Gap inside a chip or between an icon and its label. */
    val xs = 4.dp

    /** Gap between related items: chips in a row, lines in a card. */
    val s = 8.dp

    /** Vertical padding of a list row; gap between cards in a list. */
    val m = 12.dp

    /** Screen edge inset and horizontal padding of rows and cards. */
    val l = 16.dp

    /** Padding inside dialogs and sheets; gap above a section title. */
    val xl = 24.dp

    /** Empty states and other wide margins. */
    val xxl = 32.dp

    /** Gap between cards of one group (the grouped-list seam). */
    val seam = 2.dp

    /** Minimum height of a list row at the default density; rows read [sizes] instead. */
    val row = 56.dp

    /** Row sizes for the current density setting. */
    val sizes: OcSizes
        @androidx.compose.runtime.Composable
        @androidx.compose.runtime.ReadOnlyComposable
        get() = LocalOcSizes.current

    /** Row and app bar icons. */
    val icon = 24.dp

    /** Icons inside chips and dense rows. */
    val iconSmall = 18.dp
}
