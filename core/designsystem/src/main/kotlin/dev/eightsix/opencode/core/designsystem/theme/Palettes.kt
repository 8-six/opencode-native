package dev.eightsix.opencode.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import dev.eightsix.opencode.core.model.ThemePalette

/** Six colours define a whole scheme; the surfaces and containers are mixed from them. */
class Swatches(
    val bg: Long,
    val fg: Long,
    val primary: Long,
    val secondary: Long,
    val tertiary: Long,
    val error: Long,
)

private class Pair2(
    val dark: Swatches,
    val light: Swatches,
)

private val PALETTES: Map<ThemePalette, Pair2> =
    mapOf(
        ThemePalette.Gruvbox to
            Pair2(
                Swatches(0xFF282828, 0xFFEBDBB2, 0xFFFABD2F, 0xFF83A598, 0xFFB8BB26, 0xFFFB4934),
                Swatches(0xFFFBF1C7, 0xFF3C3836, 0xFFB57614, 0xFF076678, 0xFF79740E, 0xFF9D0006),
            ),
        ThemePalette.Dracula to
            Pair2(
                Swatches(0xFF282A36, 0xFFF8F8F2, 0xFFBD93F9, 0xFFFF79C6, 0xFF50FA7B, 0xFFFF5555),
                Swatches(0xFFFFFBEB, 0xFF1F1F1F, 0xFF644AC9, 0xFFA3144D, 0xFF14710A, 0xFFCB3A2A),
            ),
        ThemePalette.Nord to
            Pair2(
                Swatches(0xFF2E3440, 0xFFECEFF4, 0xFF88C0D0, 0xFF81A1C1, 0xFFA3BE8C, 0xFFBF616A),
                Swatches(0xFFECEFF4, 0xFF2E3440, 0xFF5E81AC, 0xFF4C7A8F, 0xFF5E8A4A, 0xFFBF616A),
            ),
        ThemePalette.Solarized to
            Pair2(
                Swatches(0xFF002B36, 0xFF93A1A1, 0xFF268BD2, 0xFF2AA198, 0xFF859900, 0xFFDC322F),
                Swatches(0xFFFDF6E3, 0xFF586E75, 0xFF268BD2, 0xFF2AA198, 0xFF859900, 0xFFDC322F),
            ),
        ThemePalette.TokyoNight to
            Pair2(
                Swatches(0xFF1A1B26, 0xFFC0CAF5, 0xFF7AA2F7, 0xFFBB9AF7, 0xFF9ECE6A, 0xFFF7768E),
                Swatches(0xFFD5D6DB, 0xFF343B58, 0xFF34548A, 0xFF5A4A78, 0xFF485E30, 0xFF8C4351),
            ),
        ThemePalette.Catppuccin to
            Pair2(
                Swatches(0xFF1E1E2E, 0xFFCDD6F4, 0xFFCBA6F7, 0xFF89B4FA, 0xFFA6E3A1, 0xFFF38BA8),
                Swatches(0xFFEFF1F5, 0xFF4C4F69, 0xFF8839EF, 0xFF1E66F5, 0xFF40A02B, 0xFFD20F39),
            ),
        ThemePalette.OneDark to
            Pair2(
                Swatches(0xFF282C34, 0xFFABB2BF, 0xFF61AFEF, 0xFFC678DD, 0xFF98C379, 0xFFE06C75),
                Swatches(0xFFFAFAFA, 0xFF383A42, 0xFF4078F2, 0xFFA626A4, 0xFF50A14F, 0xFFE45649),
            ),
        ThemePalette.RosePine to
            Pair2(
                Swatches(0xFF191724, 0xFFE0DEF4, 0xFFC4A7E7, 0xFF9CCFD8, 0xFFF6C177, 0xFFEB6F92),
                Swatches(0xFFFAF4ED, 0xFF575279, 0xFF907AA9, 0xFF56949F, 0xFFEA9D34, 0xFFB4637A),
            ),
        ThemePalette.Monokai to
            Pair2(
                Swatches(0xFF272822, 0xFFF8F8F2, 0xFFA6E22E, 0xFF66D9EF, 0xFFFD971F, 0xFFF92672),
                Swatches(0xFFFAFAF8, 0xFF272822, 0xFF5E8A00, 0xFF00829B, 0xFFC25F00, 0xFFD6104F),
            ),
    )

/** Four colours for a preview card: background, then primary, secondary and tertiary. */
fun palettePreview(
    palette: ThemePalette,
    dark: Boolean,
): List<Color>? =
    PALETTES[palette]?.let { p ->
        val s = if (dark) p.dark else p.light
        listOf(Color(s.bg), Color(s.primary), Color(s.secondary), Color(s.tertiary))
    }

/** The colour scheme of a named palette, or null for [ThemePalette.Material]. */
fun paletteScheme(
    palette: ThemePalette,
    dark: Boolean,
): ColorScheme? {
    val p = PALETTES[palette] ?: return null
    val s = if (dark) p.dark else p.light
    val bg = Color(s.bg)
    val fg = Color(s.fg)
    val primary = Color(s.primary)
    val secondary = Color(s.secondary)
    val tertiary = Color(s.tertiary)
    val error = Color(s.error)

    fun mix(
        a: Color,
        b: Color,
        t: Float,
    ) = lerp(a, b, t)
    val onPrimary = if (dark) bg else Color.White
    val surface = bg
    val c = { t: Float -> mix(bg, fg, t) }
    val base =
        if (dark) {
            darkColorScheme()
        } else {
            lightColorScheme()
        }
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = mix(bg, primary, if (dark) 0.28f else 0.22f),
        onPrimaryContainer = if (dark) mix(primary, fg, 0.55f) else mix(primary, fg, 0.7f),
        secondary = secondary,
        onSecondary = onPrimary,
        secondaryContainer = mix(bg, secondary, if (dark) 0.26f else 0.2f),
        onSecondaryContainer = if (dark) mix(secondary, fg, 0.55f) else mix(secondary, fg, 0.7f),
        tertiary = tertiary,
        onTertiary = onPrimary,
        tertiaryContainer = mix(bg, tertiary, if (dark) 0.26f else 0.2f),
        onTertiaryContainer = if (dark) mix(tertiary, fg, 0.55f) else mix(tertiary, fg, 0.7f),
        error = error,
        onError = onPrimary,
        errorContainer = mix(bg, error, if (dark) 0.3f else 0.2f),
        onErrorContainer = if (dark) mix(error, fg, 0.6f) else mix(error, fg, 0.7f),
        background = bg,
        onBackground = fg,
        surface = surface,
        onSurface = fg,
        surfaceVariant = c(0.1f),
        onSurfaceVariant = mix(fg, bg, 0.3f),
        surfaceDim = mix(bg, Color.Black, 0.15f),
        surfaceBright = c(0.12f),
        surfaceContainerLowest = mix(bg, if (dark) Color.Black else Color.White, 0.4f),
        surfaceContainerLow = c(0.04f),
        surfaceContainer = c(0.07f),
        surfaceContainerHigh = c(0.1f),
        surfaceContainerHighest = c(0.14f),
        outline = c(0.5f),
        outlineVariant = c(0.2f),
        inverseSurface = fg,
        inverseOnSurface = bg,
        inversePrimary = mix(primary, bg, 0.3f),
        scrim = Color.Black,
    )
}
