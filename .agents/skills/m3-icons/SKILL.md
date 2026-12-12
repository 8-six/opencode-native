---
name: m3-icons
description: Material 3 icons (Material Symbols) for native Android (Jetpack Compose and XML Views/MDC). Use when adding or styling icons, choosing outlined/rounded/sharp, setting fill/weight/grade/optical size, sizing icons and touch targets, pairing icons with text, labeling or localizing icons, or designing a custom icon.
---

# M3 icons

**Material Symbols** are the default icon set: one variable design with three **styles** (outlined, rounded, sharp) and four **axes** (fill 0–1, weight 100–700, grade −25–200, optical size 20–48dp). Legacy Material Icons still exist but lack the axes.

## Steps

1. **Pick one style for the whole app.** Completion: a single style used everywhere; never mixed.
   - Outlined: light, clean; best for dense UIs (default).
   - Rounded: pairs with heavy type, curved logos, round components.
   - Sharp: 0dp corners; pairs with rectangular brand details.
   Some glyphs stay filled in any style (full-body people, proprietary marks).

2. **Fix the axis defaults.** Completion: one weight for the app; fill/grade only change with state.
   - Weight 400 (≈2dp stroke). ≥200 at 24dp; avoid heavy weights at 24dp; match text optical weight.
   - Fill 0 → 1 to show **selected/active** state (e.g. navigation bar: outlined when inactive, filled when active).
   - Grade 0 for dark icon on light background; **−25** for light icon on dark (compensates visual bleed). Positive grade for emphasis/active. Match the text font's grade where available.
   - Optical size = rendered size: 20 (dense/desktop), 24 (standard), 40–48 (highlighted primary actions, large screens).

3. **Size and target.** 24dp icon → 48dp touch target (Compose `IconButton` and Views `Widget.Material3.Button.IconButton` already do this). 20dp icon → 40dp target only where mouse/keyboard is primary. Icons standalone below 20dp are fine only for simple glyphs (rating stars); complex or key-action icons need a text label.

4. **Label and describe.** Completion: every icon is either labeled visibly, described for TalkBack, or marked decorative.
   - Navigation destinations always have text labels.
   - Icon-only actions need an unambiguous meaning + `contentDescription` (Compose) / `android:contentDescription` (Views) + a tooltip (`TooltipBox`/`TooltipCompat.setTooltipText`).
   - Decorative icons next to text: `contentDescription = null` / `android:importantForAccessibility="no"`.

5. **Pair with text.** Same size and optical weight as the adjacent text; shift the symbol's baseline down ~11.5% of the text size. In buttons, chips and list items the components align it for you.

6. **Localize.** Mirror directional icons in RTL (back/forward arrows, send, undo, lists with leading bullets; **not** media play, clocks, checkmarks, or logos). Check cultural meaning (cart/bag/basket for checkout; owl, colors) and test abstract icons with users.

## Getting icons into the app

Download from fonts.google.com/icons (pick style + axes, export **Android** vector XML), or Android Studio › New › Vector Asset › Clip art (Material Symbols). Vector drawables are the default for both toolkits: they're pixel-crisp, tintable, and tree-shaken.

Compose:
```kotlin
Icon(
    painter = painterResource(if (selected) R.drawable.ic_home_filled else R.drawable.ic_home),
    contentDescription = stringResource(R.string.home),   // null if decorative
    modifier = Modifier.size(24.dp),
    tint = LocalContentColor.current,                      // default; components set it from color roles
)
```
`androidx.compose.material:material-icons-extended` (`Icons.Outlined.Home`) is legacy Material Icons, frozen at 1.7.x, and adds megabytes: prefer drawables. For animated axes (fill/weight transitions) ship the Material Symbols variable font and render with `Text` + `FontVariation.Settings(FontVariation.Setting("FILL", fill), FontVariation.weight(w), FontVariation.Setting("GRAD", g), FontVariation.Setting("opsz", 24f))` using the ligature name; animate the values.

Views:
```xml
<ImageView
    android:layout_width="24dp" android:layout_height="24dp"
    app:srcCompat="@drawable/ic_home"
    app:tint="?attr/colorOnSurfaceVariant"
    android:contentDescription="@string/home" />
```
Color icons with roles through `app:tint`/`app:iconTint` (e.g. `?attr/colorOnSurfaceVariant` inactive, `?attr/colorOnSecondaryContainer` active indicator). For state-based fill swaps use a `<selector>` drawable with `android:state_checked`/`state_selected` or `AnimatedStateListDrawable`; mirror with `android:autoMirrored="true"` on the vector.

## Designing a custom icon

Only when none of the 2,500+ symbols fit. Simple, bold, graphic; never literal, tilted, dimensional or with delicate organic lines.

- 24×24dp canvas, 20×20dp live area, 2dp padding (content may bleed into padding for weight, never past the trim).
- Keylines: square 18dp, circle 20dp diameter, vertical rect 16×20, horizontal rect 20×16. Position on whole pixels.
- Stroke 2dp (optical corrections down to 1.5dp for complex details), squared stroke terminals.
- Corners: 2dp exterior radius; outlined → square interior corners; rounded → rounded interior and exterior; sharp → 0dp. Shapes ≤2dp wide get no rounding.
- Produce the matching filled variant for state changes and keep it consistent with the chosen style.
