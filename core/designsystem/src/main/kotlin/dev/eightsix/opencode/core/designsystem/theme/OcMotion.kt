package dev.eightsix.opencode.core.designsystem.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * True when motion should be reduced: the user's Motion setting is Reduced or animations are turned off system-wide
 * (Developer options / Remove animations). Every animated component reads this instead of its own preference.
 */
val LocalReduceMotion = compositionLocalOf { false }

/** Whether the system animator duration scale is zero, observed while the activity lives. */
@Composable
internal fun systemAnimationsOff(): Boolean {
    val resolver = LocalContext.current.contentResolver
    var off by remember(resolver) { mutableStateOf(isAnimationsOff(resolver)) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    off = isAnimationsOff(resolver)
                }
            }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return off
}

private fun isAnimationsOff(resolver: ContentResolver): Boolean =
    runCatching { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
