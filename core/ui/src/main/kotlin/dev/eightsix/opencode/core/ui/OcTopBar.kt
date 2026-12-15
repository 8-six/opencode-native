package dev.eightsix.opencode.core.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The app's top bar: one component so every screen gets the same bar (title slot, back/menu navigation, actions and
 * scroll behaviour). Screens never build a Material TopAppBar directly.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    TopAppBar(title, modifier, navigationIcon, actions, scrollBehavior = scrollBehavior)
}
