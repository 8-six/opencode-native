package dev.eightsix.opencode.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.dynamicColorScheme
import dev.eightsix.opencode.core.model.AppPrefs
import dev.eightsix.opencode.core.model.ColorSourceKind
import dev.eightsix.opencode.core.model.MotionPreference
import dev.eightsix.opencode.core.model.ThemeMode

/** Brand seed used when dynamic colour is off or unavailable (01 §2). */
val BrandSeed = Color(0xFF4F46E5)

/** The 8 accent swatches offered in Appearance (01 §2). */
val AccentSwatches: List<Color> =
    listOf(0xFF4F46E5, 0xFF0B7285, 0xFF2F9E44, 0xFFF08C00, 0xFFD6336C, 0xFFC92A2A, 0xFF7048E8, 0xFF495057).map(::Color)

/** Root theme: M3 Expressive, driven by the user's [AppPrefs] (01 §2–§5). */
@Composable
fun OpenCodeTheme(
    prefs: AppPrefs = AppPrefs(),
    content: @Composable () -> Unit,
) {
    val dark =
        when (prefs.themeMode) {
            ThemeMode.System -> isSystemInDarkTheme()
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
    val context = LocalContext.current
    val scheme: ColorScheme =
        remember(prefs.palette, prefs.colorSource, prefs.seedColor, prefs.pureBlack, dark) {
            val base =
                when {
                    paletteScheme(prefs.palette, dark) != null -> {
                        paletteScheme(prefs.palette, dark)!!
                    }

                    prefs.colorSource == ColorSourceKind.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                    }

                    else -> {
                        val seed = if (prefs.colorSource == ColorSourceKind.Seed) Color(prefs.seedColor) else BrandSeed
                        dynamicColorScheme(seed, dark, isAmoled = false)
                    }
                }
            if (dark && prefs.pureBlack) base.copy(background = Color.Black, surface = Color.Black) else base
        }
    val reduceMotion = prefs.motion == MotionPreference.Reduced || systemAnimationsOff()
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = if (reduceMotion) MotionScheme.standard() else MotionScheme.expressive(),
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalOcSizes provides sizesFor(prefs.density),
            LocalReduceMotion provides reduceMotion,
            content = content,
        )
    }
}
