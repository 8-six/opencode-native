package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.theme.OcDimens

/** A row's leading icon: plain 24dp, onSurfaceVariant, as in system settings. */
@Composable
fun OcIconBadge(
    icon: Int,
    modifier: Modifier = Modifier,
) {
    Box(modifier.size(OcDimens.icon), contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) { OcIcon(icon, null) }
    }
}

/** Icon badge, title, optional supporting text and optional trailing content. Put click or toggle behavior in [modifier]. */
@Composable
fun OcSettingRow(
    icon: Int,
    title: String,
    supporting: String?,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = OcDimens.row)
            .padding(horizontal = OcDimens.l, vertical = OcDimens.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OcDimens.l),
    ) {
        OcIconBadge(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

/** Section title above a stack of grouped cards. */
@Composable
fun OcGroupTitle(
    title: Int,
    modifier: Modifier = Modifier,
) {
    Text(
        stringResource(title),
        modifier.padding(start = OcDimens.l, bottom = OcDimens.s),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

/** A lazy section: a title, then one grouped card per item. Draws nothing for an empty list. */
fun <T> LazyListScope.groupSection(
    title: Int,
    items: List<T>,
    key: (T) -> Any,
    content: @Composable (T) -> Unit,
) {
    if (items.isEmpty()) return
    item(key = "title-$title") { OcGroupTitle(title, Modifier.padding(top = OcDimens.xl)) }
    items(items.size, key = { key(items[it]) }) { i ->
        Surface(
            Modifier.padding(top = if (i == 0) 0.dp else OcDimens.seam),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = groupedShape(i, items.size),
        ) { content(items[i]) }
    }
}

/** Centered empty state: icon badge, one line of text and an optional action. */
@Composable
fun OcEmptyState(
    icon: Int,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = OcDimens.xxl, vertical = OcDimens.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(OcDimens.l),
    ) {
        Box(
            Modifier.size(EMPTY_BADGE).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSecondaryContainer) { OcIcon(icon, null) }
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            androidx.compose.material3.FilledTonalButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}

private val EMPTY_BADGE = 56.dp
