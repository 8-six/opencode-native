package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/** The three filled/outlined styles every action button uses. */
enum class OcButtonVariant { Filled, Tonal, Outlined }

/**
 * The app's action button: filled, tonal (default) or outlined, never a bare text button. Same leading parameters as
 * the Material buttons so call sites read the same.
 */
@Composable
fun OcButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    variant: OcButtonVariant = OcButtonVariant.Tonal,
    content: @Composable RowScope.() -> Unit,
) {
    when (variant) {
        OcButtonVariant.Filled -> {
            Button(onClick, modifier, enabled, shape, colors, contentPadding = contentPadding, content = content)
        }

        OcButtonVariant.Tonal -> {
            FilledTonalButton(
                onClick,
                modifier,
                enabled,
                shape,
                colors,
                contentPadding = contentPadding,
                content = content,
            )
        }

        OcButtonVariant.Outlined -> {
            OutlinedButton(
                onClick,
                modifier,
                enabled,
                shape,
                colors,
                contentPadding = contentPadding,
                content = content,
            )
        }
    }
}

/** A tonal icon button container for standalone icon actions (never a bare IconButton in feature code). */
@Composable
fun OcIconAction(
    icon: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    androidx.compose.material3.FilledTonalIconButton(onClick = onClick, modifier = modifier, enabled = enabled) {
        OcIcon(icon, contentDescription)
    }
}
