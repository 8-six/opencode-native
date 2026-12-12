# M3 color: implementation (Compose and Views)

Versions checked Dec 2026: Compose BOM `2026.12.00` → `androidx.compose.material3:material3:1.5.0`; MDC-Android `com.google.android.material:material:1.14.0`. Expressive APIs may still carry `@ExperimentalMaterial3ExpressiveApi` in your version: check the annotation and opt in where needed.

## Theme with dynamic color + static fallback

### Compose

```kotlin
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkColors   // darkColorScheme(primary = …, …) exported from Material Theme Builder
        else -> LightColors       // lightColorScheme(…)
    }
    MaterialTheme(colorScheme = colorScheme, typography = AppTypography, shapes = AppShapes, content = content)
    // Expressive: MaterialExpressiveTheme(colorScheme, motionScheme = MotionScheme.expressive(), …)
}
```

Read roles with `MaterialTheme.colorScheme.primary`. Components set content color automatically through `contentColorFor(containerColor)`; inside a custom container provide it with `Surface(color = …, contentColor = …)` or `CompositionLocalProvider(LocalContentColor provides …)`. Edge-to-edge: call `enableEdgeToEdge()` in the activity so system bars show the app's surface.

`expressiveLightColorScheme()` exists for Expressive baseline. `surfaceColorAtElevation()` is legacy tint-based; use surface container roles instead.

### Views (MDC)

```xml
<!-- res/values/themes.xml -->
<style name="Theme.App" parent="Theme.Material3.DayNight.NoActionBar">
    <item name="colorPrimary">@color/md_theme_primary</item>
    <item name="colorOnPrimary">@color/md_theme_onPrimary</item>
    <!-- … every role exported by Material Theme Builder, incl. surface containers … -->
</style>
```

Put dark values in `res/values-night/colors.xml` with the same names, or in a separate `values-night/themes.xml`. Name raw colors by what they are (`brand_blue`, `md_theme_primary`), never by slot (`color_primary`).

```kotlin
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(
            this,
            DynamicColorsOptions.Builder()
                .setPrecondition { _, _ -> prefs.useDynamicColor }
                .setOnAppliedCallback { HarmonizedColors.applyToContextIfAvailable(it, HarmonizedColorsOptions.createMaterialDefaults()) }
                .build(),
        )
    }
}
```

- One activity: `DynamicColors.applyToActivityIfAvailable(activity)` before `setContentView`.
- One fragment/view: `DynamicColors.wrapContextIfAvailable(context)` and inflate with that context.
- Overlays: `ThemeOverlay.Material3.DynamicColors.{Light,Dark,DayNight}`; requires a `Theme.Material3.*` base. Your own theme overlays applied later override dynamic colors.
- Resolve roles in code with `MaterialColors.getColor(view, com.google.android.material.R.attr.colorSurfaceContainerHigh)`.
- Per-instance remap: a style extending `Widget.Material3.Button` with `<item name="backgroundTint">?attr/colorSecondary</item>`. All instances: set the theme's default-style attr (`materialButtonStyle`, `chipStyle`, `textInputStyle`, `tabStyle`…).
- Tonal surface colors replaced elevation overlays from MDC 1.11; do not rely on `elevationOverlayColor` in new code.

## Content-based color

**Views**
```kotlin
DynamicColors.applyToActivityIfAvailable(this,
    DynamicColorsOptions.Builder().setContentBasedSource(bitmap /* or @ColorInt seed */).build())
// region only:
val ctx = DynamicColors.wrapContextIfAvailable(requireContext(),
    DynamicColorsOptions.Builder().setContentBasedSource(seed).build())
inflater.cloneInContext(ctx).inflate(R.layout.player, parent, false)
```
API 31+ only.

**Compose**: no built-in content-scheme API. Extract a seed (`androidx.palette` `Palette.from(bitmap).generate().vibrantSwatch?.rgb`, or MCU `QuantizerCelebi` + `Score`), build a scheme with Material Color Utilities (MCU, `github.com/material-foundation/material-color-utilities`, Java source: `SchemeContent(Hct.fromInt(seed), isDark, contrastLevel)` + `MaterialDynamicColors().primary().getArgb(scheme)` …; MDC bundles a copy under `com.google.android.material.color.utilities` but marks it library-restricted), map each role into `ColorScheme(...)`, and wrap only the region:

```kotlin
MaterialTheme(colorScheme = contentScheme) { NowPlaying() }   // nested theme scopes the scheme
```

## Contrast control

- Dynamic color on Android 14+: free.
- Static/brand schemes: export medium and high contrast schemes from Material Theme Builder.
  - Views: `ColorContrast.applyToActivitiesIfAvailable(app, ColorContrastOptions.Builder().setMediumContrastThemeOverlay(R.style.ThemeOverlay_App_MediumContrast).setHighContrastThemeOverlay(R.style.ThemeOverlay_App_HighContrast).build())`. Use DayNight overlays so both themes get contrast.
  - Compose: read `UiModeManager.getContrast()` (API 34+; `-1f..1f`, ≥0.33 medium, ≥0.66 high) and pick the matching exported scheme.
- Static colors you add must have medium/high variants too, or they will ignore the user's setting.

## Harmonization and semantic colors

- Views: `MaterialColors.harmonizeWithPrimary(context, color)`; resources: `HarmonizedColors.applyToContextIfAvailable(context, HarmonizedColorsOptions.Builder().setColorResourceIds(intArrayOf(R.color.success)).build())` (API 30+). Four roles from one color: `MaterialColors.getColorRoles(context, color)` → `accent`, `onAccent`, `accentContainer`, `onAccentContainer`.
- Compose: `Color(Blend.harmonize(semantic.toArgb(), colorScheme.primary.toArgb()))` (MCU `Blend`). Store semantic roles in your own `@Immutable data class ExtendedColors(val success: Color, val onSuccess: Color, …)` exposed through a `staticCompositionLocalOf` provided next to `MaterialTheme`.

## Custom components

Map by function: fill = a container/surface role, content = its `on*` pair, border = `outline` (meaningful) or `outlineVariant` (decorative), disabled content = `onSurface` @ 38%, disabled container = `onSurface` @ 10–12% (see `m3-interaction` for states).
