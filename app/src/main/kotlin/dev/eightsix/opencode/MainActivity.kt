package dev.eightsix.opencode

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.feature.settings.UpdatePrompt
import dev.eightsix.opencode.ui.OpenCodeApp
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var prefsStore: AppPrefsStore

    @Inject lateinit var connections: ConnectionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
        setContent {
            val prefs by prefsStore.prefs.collectAsState(initial = AppPrefs())
            OpenCodeTheme(prefs) {
                OpenCodeApp(version)
                UpdatePrompt(autoCheck = prefs.autoUpdateCheck)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        connections.setForeground(true)
    }

    override fun onStop() {
        connections.setForeground(false)
        super.onStop()
    }
}
