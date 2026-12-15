package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.eightsix.opencode.core.designsystem.icons.OcIcons

/** Standard, medium-flexible or large-flexible Material expressive top bar. */
enum class OcTopBarVariant { Standard, MediumFlexible, LargeFlexible }

/**
 * The app's top bar: one component so every screen gets the same bar (title, optional subtitle, navigation, actions
 * and scroll behaviour). Screens never build a Material TopAppBar directly.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OcTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
    variant: OcTopBarVariant = OcTopBarVariant.Standard,
    subtitle: String? = null,
) {
    val currentTitle by rememberUpdatedState(title)
    val currentNavigation by rememberUpdatedState(navigationIcon)
    val currentActions by rememberUpdatedState(actions)
    val titleSlot = remember { movableContentOf { currentTitle() } }
    val navigationSlot = remember { movableContentOf { currentNavigation() } }
    val actionsSlot = remember { movableContentOf<RowScope> { scope -> scope.currentActions() } }
    when (variant) {
        OcTopBarVariant.Standard -> {
            TopAppBar(
                title = {
                    if (subtitle != null) {
                        Column {
                            titleSlot()
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        titleSlot()
                    }
                },
                modifier = modifier,
                navigationIcon = navigationSlot,
                actions = { actionsSlot(this) },
                scrollBehavior = scrollBehavior,
            )
        }

        OcTopBarVariant.MediumFlexible -> {
            MediumFlexibleTopAppBar(
                title = titleSlot,
                subtitle = subtitle?.let { { Text(it) } },
                modifier = modifier,
                navigationIcon = navigationSlot,
                actions = { actionsSlot(this) },
                scrollBehavior = scrollBehavior,
            )
        }

        OcTopBarVariant.LargeFlexible -> {
            LargeFlexibleTopAppBar(
                title = titleSlot,
                subtitle = subtitle?.let { { Text(it) } },
                modifier = modifier,
                navigationIcon = navigationSlot,
                actions = { actionsSlot(this) },
                scrollBehavior = scrollBehavior,
            )
        }
    }
}

/** Shared navigation icon for a screen whose drawer is available. */
@Composable
fun OcDrawerMenu(onClick: () -> Unit) {
    OcIconAction(OcIcons.Menu, stringResource(R.string.action_open_navigation), onClick)
}
