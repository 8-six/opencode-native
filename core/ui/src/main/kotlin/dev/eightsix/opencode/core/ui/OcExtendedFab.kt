package dev.eightsix.opencode.core.ui

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.eightsix.opencode.core.designsystem.icons.OcIcons

/** Extended FAB that always exposes its label to accessibility services (the M3 component does not by itself). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OcExtendedFab(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int = OcIcons.Add,
) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { OcIcon(icon, null) },
        text = { Text(text, Modifier.clearAndSetSemantics {}) },
        modifier = modifier.semantics { contentDescription = text },
    )
}
