---
name: m3-theming
description: Set up and customize a Material 3 theme in a native Android app (Jetpack Compose and XML Views/MDC) using design tokens. Use when adding Material 3 dependencies, creating the app theme, choosing MaterialTheme vs MaterialExpressiveTheme or Theme.Material3 vs Theme.Material3Expressive, wiring brand colors/type/shape/motion, exporting from Material Theme Builder, or migrating from M2/MaterialComponents or from Views to Compose.
---

# M3 theming & tokens

## Tokens

A token is a named design decision: `md.<class>.<role>` → value.

| Class | Prefix | Example | Points to |
|---|---|---|---|
| Reference | `md.ref` | `md.ref.palette.secondary90` | static value (all options) |
| System | `md.sys` | `md.sys.color.secondary-container` | reference token, per context (light/dark, contrast, density, RTL, form factor) — **theming happens here** |
| Component | `md.comp` | `md.comp.fab.primary.container.color` | system token |

In code, consume **system tokens only** — Compose `MaterialTheme.colorScheme/typography/shapes/motionScheme`, Views `?attr/colorPrimary`, `?attr/textAppearance…`, `?attr/shapeAppearance…` — never hex, sp or dp literals for themed values. Customize by changing system values (whole app) or one component's parameters/style (local). Material Theme Builder (web or Figma plugin) exports colors + type as Compose (`Color.kt`, `Theme.kt`, `Type.kt`) or Views (`colors.xml`, `themes.xml`) and DSP JSON.

## Set up a project

1. Add dependencies (versions current as of Dec 2026; check for newer):
   ```kotlin
   // Compose
   implementation(platform("androidx.compose:compose-bom:2026.12.00"))
   implementation("androidx.compose.material3:material3")          // 1.5.x, Expressive APIs stable
   implementation("androidx.compose.material3:material3-adaptive-navigation-suite")
   implementation("androidx.compose.material3.adaptive:adaptive")   // see m3-layout
   // Views
   implementation("com.google.android.material:material:1.14.0")
   ```
   MDC-Android (Views) is in maintenance mode: Material Android is Compose-first, new components and Expressive features land in Compose. Choose Views only for existing Views apps; mix via `ComposeView`/`AndroidView` during migration.
2. Create the theme (below). Done when the app launches with your scheme in light and dark, and dynamic color on Android 12+ if wanted.
3. Fill each subsystem from its skill: color `m3-color`, type `m3-typography`, shape `m3-shape`, motion `m3-motion`, icons `m3-icons`.
4. Edge-to-edge: `enableEdgeToEdge()` in `onCreate`; handle insets via `Scaffold`/`WindowInsets` (Compose) or `ViewCompat.setOnApplyWindowInsetsListener` (Views). Mandatory when targeting SDK 35+.

### Compose

```kotlin
@Composable
fun AppTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= 31 -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors      // from Theme Builder
        else -> LightColors
    }
    MaterialExpressiveTheme(          // or MaterialTheme(...) for baseline M3
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
```

`MaterialExpressiveTheme` defaults to the expressive motion scheme and expressive component defaults; `MaterialTheme` defaults to `MotionScheme.standard()`. Provide app-specific tokens (extra brand colors, spacing) with your own `CompositionLocal` + `@Immutable` data class exposed from an `AppTheme` object, not by abusing Material roles. Override locally by nesting `MaterialTheme(colorScheme = …)` around a subtree.

### Views

```xml
<!-- res/values/themes.xml (values-night not needed with DayNight + night color resources) -->
<style name="Theme.App" parent="Theme.Material3Expressive.DayNight.NoActionBar">
    <item name="colorPrimary">@color/md_theme_primary</item>
    <!-- … every role exported by Theme Builder … -->
    <item name="textAppearanceBodyLarge">@style/TextAppearance.App.BodyLarge</item>
    <item name="shapeAppearanceCornerMedium">@style/ShapeAppearance.App.Medium</item>
    <item name="materialButtonStyle">@style/Widget.App.Button</item>   <!-- per-component default -->
</style>
```

`Theme.Material3Expressive.*` (MDC ≥ 1.14) enables `Widget.Material3Expressive.*` styles; otherwise `Theme.Material3.*`. `DynamicColors` variants apply wallpaper color automatically; or call `DynamicColors.applyToActivitiesIfAvailable(application)`. Use theme overlays (`materialThemeOverlay`, `ThemeOverlay.Material3.*`) to restyle a subtree. Always reference `?attr/…` in layouts and drawables.

## Migrate

- **M2/MaterialComponents → M3 (Views)**: parent `Theme.MaterialComponents.*` → `Theme.Material3.*`; `colorPrimaryVariant`/`colorSecondaryVariant` → container roles; `textAppearanceHeadline1…` → `displayLarge…labelSmall`; `Widget.MaterialComponents.*` → `Widget.Material3.*`; remove elevation overlays (tonal surfaces replace them). Migrate screen by screen by giving individual activities the new theme.
- **Compose M2 → M3**: `androidx.compose.material` → `material3`; `Colors` → `ColorScheme` (`primaryVariant` → `primaryContainer`, `background`/`surface` → surface roles); `h1…overline` → M3 type scale; `BottomNavigation` → `NavigationBar`/`ShortNavigationBar`, `Scaffold(scaffoldState)` → `SnackbarHostState`; `ModalBottomSheetLayout` → `ModalBottomSheet`; swipe/pull-refresh via `material3` equivalents.
- **Views → Compose**: mirror the Views theme in a Compose theme (Theme Builder exports both from one source; `accompanist-themeadapter` is deprecated), then migrate screen by screen with `ComposeView` and `AndroidView`.

Done when no `MaterialComponents`/`androidx.compose.material.` (M2) imports remain and screenshots match in light, dark, and high contrast.
