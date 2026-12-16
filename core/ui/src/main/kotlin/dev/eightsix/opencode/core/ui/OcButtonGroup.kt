package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** One option of [OcButtonGroup]. */
data class OcButtonGroupOption<T>(
    val value: T,
    val label: String,
    val icon: Int? = null,
)

/**
 * Connected single-select toggle group (M3 Expressive): connected leading/middle/trailing shapes, shape morph on
 * press/selection, radio semantics and 48dp touch targets. Referenced by C4 as the replacement for exclusive filters.
 */
@Composable
fun <T> OcButtonGroup(
    options: List<OcButtonGroupOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        options.forEachIndexed { index, option ->
            val checked = option.value == selected
            val shapes =
                when {
                    options.size == 1 -> ToggleButtonDefaults.shapesFor(ToggleButtonDefaults.size)
                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelect(option.value) },
                modifier = Modifier.minimumInteractiveComponentSize().semantics { role = Role.RadioButton },
                shapes = shapes,
                icon =
                    option.icon?.let {
                        { OcIcon(it, null, Modifier.size(18.dp)) }
                    },
                content = {
                    Text(
                        option.label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}
