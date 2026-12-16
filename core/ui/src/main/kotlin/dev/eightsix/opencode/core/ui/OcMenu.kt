package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons

/**
 * Material 3 Expressive menu popup: 28dp tonal container per [OcMenuGroup], rounded items and error tone for
 * destructive actions. Put one [OcMenuGroup] for a simple menu, or several for an optional group split.
 */
@Composable
fun OcMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MenuDefaults.GroupSpacing), content = content)
    }
}

/** One tonal container inside [OcMenu]; stack several with the group gap for a split menu. */
@Composable
fun OcMenuGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenuGroup(
        shapes =
            MenuDefaults.groupShapes(
                shape = MaterialTheme.shapes.extraLarge,
                inactiveShape = MaterialTheme.shapes.extraLarge,
            ),
        modifier = modifier,
        containerColor = MenuDefaults.groupStandardContainerColor,
        shadowElevation = MenuDefaults.ShadowElevation,
        contentPadding = PaddingValues(vertical = 8.dp),
        content = content,
    )
}

@Composable
internal fun ocMenuItemColors(destructive: Boolean): MenuItemColors {
    val scheme = MaterialTheme.colorScheme
    return if (destructive) {
        MenuDefaults.itemColors(
            textColor = scheme.error,
            leadingIconColor = scheme.error,
            trailingIconColor = scheme.error,
        )
    } else {
        MenuDefaults.itemColors()
    }
}

/**
 * Action row inside an [OcMenuGroup]. Clicking dismisses the menu. [destructive] uses the error tone; when [selected] is
 * non-null the row uses radio semantics, the selected-item shape and a trailing check when selected.
 */
@Composable
fun OcMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    trailingIcon: Int? = null,
    supporting: String? = null,
    enabled: Boolean = true,
    destructive: Boolean = false,
    selected: Boolean? = null,
    shape: Shape = MaterialTheme.shapes.medium,
) {
    val scheme = MaterialTheme.colorScheme
    val label: @Composable () -> Unit = {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
    val supportingSlot: (@Composable () -> Unit)? =
        supporting?.let {
            { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    val leading: (@Composable () -> Unit)? =
        icon?.let {
            { OcIcon(it, null, Modifier.size(MenuDefaults.LeadingIconSize)) }
        }
    val trailing: (@Composable () -> Unit)? =
        when {
            trailingIcon != null -> {
                { OcIcon(trailingIcon, null, Modifier.size(MenuDefaults.TrailingIconSize)) }
            }

            selected == true -> {
                { OcIcon(OcIcons.Check, null, Modifier.size(MenuDefaults.TrailingIconSize)) }
            }

            else -> {
                null
            }
        }
    if (selected != null) {
        SelectableDropdownMenuItem(
            selected = selected,
            onClick = onClick,
            text = label,
            shapes = MenuDefaults.itemShapes(shape = shape, selectedShape = MaterialTheme.shapes.large),
            modifier = modifier,
            leadingIcon = leading,
            trailingContent = trailing,
            supportingText = supportingSlot,
            enabled = enabled,
            colors =
                if (destructive) {
                    MenuDefaults.selectableItemColors(
                        textColor = scheme.error,
                        leadingIconColor = scheme.error,
                        trailingContentColor = scheme.error,
                    )
                } else {
                    MenuDefaults.selectableItemColors()
                },
        )
    } else {
        DropdownMenuItem(
            onClick = onClick,
            text = label,
            shape = shape,
            modifier = modifier,
            leadingIcon = leading,
            trailingContent = trailing,
            supportingText = supportingSlot,
            enabled = enabled,
            colors = ocMenuItemColors(destructive),
        )
    }
}

/** Thin divider with Material's menu divider padding. */
@Composable
fun OcMenuDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier.padding(MenuDefaults.HorizontalDividerPadding))
}
