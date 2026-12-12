package dev.eightsix.opencode.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import kotlinx.serialization.Serializable

/** Navigation 3 keys. The full route table lives in docs/spec/03-navigation.md. */
@Serializable
data object HomeRoute : NavKey

@Composable
fun OpenCodeApp(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(HomeRoute)
    val provider =
        remember {
            entryProvider<NavKey> {
                entry<HomeRoute> { HomeScreen() }
            }
        }
    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = provider,
        modifier = modifier,
    )
}
