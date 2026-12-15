package dev.eightsix.opencode.feature.session

import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.designsystem.theme.OpenCodeTheme
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.core.model.MotionPreference
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReducedMotionTest {
    @get:Rule
    val compose = createComposeRule()

    @After
    fun resetScale() {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    private fun reduceMotion(prefs: AppPrefs): Boolean {
        var seen = false
        compose.setContent {
            OpenCodeTheme(prefs) { seen = LocalReduceMotion.current }
        }
        compose.waitForIdle()
        return seen
    }

    @Test
    fun `motion reduced preference forces reduce motion`() {
        assertTrue(reduceMotion(AppPrefs(motion = MotionPreference.Reduced)))
    }

    @Test
    fun `system animator scale zero forces reduce motion`() {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertTrue(reduceMotion(AppPrefs(motion = MotionPreference.Expressive)))
    }

    @Test
    fun `system animator scale change is observed live`() {
        val resolver = RuntimeEnvironment.getApplication().contentResolver
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        var seen = false
        compose.setContent {
            OpenCodeTheme(AppPrefs(motion = MotionPreference.Expressive)) { seen = LocalReduceMotion.current }
        }
        compose.waitForIdle()
        assertFalse(seen)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        resolver.notifyChange(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), null)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        compose.waitForIdle()
        assertTrue(seen)
    }

    @Test
    fun `default motion keeps animations on`() {
        assertFalse(reduceMotion(AppPrefs(motion = MotionPreference.Expressive)))
    }
}
