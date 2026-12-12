package dev.eightsix.opencode

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import dev.eightsix.opencode.core.data.connection.ConnectionManager
import dev.eightsix.opencode.core.data.notify.NotificationWatcher
import dev.eightsix.opencode.core.datastore.AppPrefsStore
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.core.model.BackgroundSync
import dev.eightsix.opencode.feature.settings.UpdatePrompt
import dev.eightsix.opencode.ui.OpenCodeApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var prefsStore: AppPrefsStore

    @Inject lateinit var connections: ConnectionManager

    @Inject lateinit var watcher: NotificationWatcher

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        watcher.start()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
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
        stopService(Intent(this, SyncService::class.java))
        connections.setForeground(true)
    }

    override fun onStop() {
        connections.setForeground(false)
        lifecycleScope.launch {
            val mode = prefsStore.prefs.first().backgroundSync
            val wanted = mode == BackgroundSync.Always || (mode == BackgroundSync.WhileRunning && connections.anyBusy())
            if (wanted) {
                runCatching {
                    ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, SyncService::class.java))
                }
            }
        }
        super.onStop()
    }
}
