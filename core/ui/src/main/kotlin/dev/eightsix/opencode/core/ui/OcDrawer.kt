package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.OcDimens

/** Opens the app's navigation drawer; null when the current screen has no drawer (onboarding, dialogs). */
val LocalDrawerController = compositionLocalOf<(() -> Unit)?> { null }

/** Top of the drawer: app name and a supporting line (server, build). */
@Composable
fun OcDrawerHeader(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.sizes.rowPadV)) {
        Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        supporting?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A titled group of drawer items, followed by a divider when it is not the last group. */
@Composable
fun OcDrawerSection(
    title: String,
    modifier: Modifier = Modifier,
    divider: Boolean = true,
    items: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Text(
            title,
            Modifier.padding(start = OcDimens.sizes.rowPadH, top = OcDimens.sizes.sectionTop, bottom = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp), content = items)
        if (divider) HorizontalDivider(Modifier.padding(top = OcDimens.seam, bottom = 0.dp))
    }
}

/** Selected rows use secondaryContainer over the raised surfaceContainer row on the drawer's low container. */
internal fun drawerItemBackground(
    selected: Boolean,
    scheme: ColorScheme,
): Color = if (selected) scheme.secondaryContainer else scheme.surfaceContainer

/** One drawer destination: a slim pill row, filled when [selected], with an optional trailing count [badge]. */
@Composable
fun OcDrawerItem(
    icon: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null,
) {
    val sizes = OcDimens.sizes
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = sizes.drawerItem)
            .clip(CircleShape)
            .background(drawerItemBackground(selected, scheme))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val tint = if (selected) scheme.onSecondaryContainer else scheme.onSurfaceVariant
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides tint) {
            OcIcon(icon, null, Modifier.size(20.dp))
        }
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onSecondaryContainer else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        badge?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}
