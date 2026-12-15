package dev.eightsix.opencode.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.model.UiDensity

/**
 * Sizes that follow the density setting (Settings → Appearance → Density). Every list row, grouped card and section
 * title reads them, so one choice changes the whole app the same way (01 §9).
 */
@Immutable
data class OcSizes(
    /** Minimum height of a list row with one line of text. */
    val rowMin: Dp,
    /** Vertical padding inside a list row; a row with a subtitle grows from it. */
    val rowPadV: Dp,
    /** Horizontal padding inside a row and the screen-edge inset of grouped cards. */
    val rowPadH: Dp,
    /** Gap between a row's leading icon and its text. */
    val iconGap: Dp,
    /** Space above a section title. */
    val sectionTop: Dp,
    /** Height of one navigation drawer item; the drawer is slimmer than the Material default (56dp). */
    val drawerItem: Dp,
)

fun sizesFor(density: UiDensity): OcSizes =
    when (density) {
        UiDensity.Compact -> {
            OcSizes(
                rowMin = 48.dp,
                rowPadV = 6.dp,
                rowPadH = 16.dp,
                iconGap = 16.dp,
                sectionTop = 16.dp,
                drawerItem = 48.dp,
            )
        }

        UiDensity.Comfortable -> {
            OcSizes(
                rowMin = 56.dp,
                rowPadV = 10.dp,
                rowPadH = 16.dp,
                iconGap = 16.dp,
                sectionTop = 20.dp,
                drawerItem = 48.dp,
            )
        }

        UiDensity.Spacious -> {
            OcSizes(
                rowMin = 64.dp,
                rowPadV = 14.dp,
                rowPadH = 20.dp,
                iconGap = 20.dp,
                sectionTop = 24.dp,
                drawerItem = 56.dp,
            )
        }
    }

val LocalOcSizes = staticCompositionLocalOf { sizesFor(UiDensity.Comfortable) }
