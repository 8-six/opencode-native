package dev.eightsix.opencode.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Neutral light and dark preview surfaces used by the theme tiles in Appearance (08 §2). */
val ThemeTileLight = Color(0xFFF6F2FA)
val ThemeTileDark = Color(0xFF141218)

/** The accent seeds offered in Appearance (01 §2); labels stay in feature/settings. */
val AccentIndigo = Color(0xFF4F46E5)
val AccentBlue = Color(0xFF1E6FD9)
val AccentTeal = Color(0xFF00796B)
val AccentGreen = Color(0xFF2E7D32)
val AccentOrange = Color(0xFFEF6C00)
val AccentRed = Color(0xFFC62828)
val AccentPink = Color(0xFFC2185B)
val AccentPurple = Color(0xFF7B1FA2)

/** Online/success green readable on [scheme]'s surface (at least 4.5:1 contrast). */
fun successColor(scheme: ColorScheme): Color = if (scheme.surface.luminance() < 0.5f) Color(0xFF6DD58C) else Color(0xFF1B6E3A)

/** VCS status letter colour: added, deleted, renamed or modified (dark or light syntax theme). */
fun changeStatusColor(
    status: String,
    dark: Boolean,
): Color =
    when (status.lowercase()) {
        "added", "new", "untracked" -> {
            if (dark) Color(0xFF7FD48B) else Color(0xFF1B7F3A)
        }

        "deleted", "removed" -> {
            if (dark) Color(0xFFFF8A80) else Color(0xFFC62828)
        }

        "renamed" -> {
            if (dark) Color(0xFF8AB4F8) else Color(0xFF1A5FB4)
        }

        else -> {
            if (dark) Color(0xFFE5C07B) else Color(0xFF9A6700)
        }
    }
