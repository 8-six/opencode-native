---
name: m3-color
description: Material 3 color for native Android (Jetpack Compose and XML Views/MDC). Use when picking or wiring a color scheme, mapping color roles to UI, adding dynamic color (wallpaper or content-based), brand/static colors, dark theme, contrast levels, harmonization, or custom/semantic color roles.
---

# M3 color

Every color in the UI is a **role**, never a hex value. A role is a slot in the paint-by-number canvas (`primary`, `onPrimaryContainer`, `surfaceContainerHigh`…); the scheme fills the slot per theme (light/dark), contrast level (standard/medium/high) and source (baseline, brand, wallpaper, content). Hardcoded hex or raw tonal-palette values break dark theme, dynamic color and contrast control at once.

## Steps

1. **Choose the scheme kind.** Completion: one of the rows below is written down with its reason.

   | Kind | When | Gives up |
   |---|---|---|
   | Static baseline | Not ready for dynamic, M2 migration, enterprise | Personalization, user contrast |
   | Static brand | Product must "look like its brand" everywhere | Personalization (contrast still possible via overlays) |
   | Dynamic, user-generated (wallpaper) | Default for consumer apps on Android 12+ | Identical colors across devices |
   | Dynamic, content-based | Content is front-and-center (media, books, photos) | Needs more custom work |
   | Multiple sources | Wallpaper scheme for the app + content scheme for a contained region | Max **two** source types per screen |

   Design against baseline first even when shipping dynamic; role mappings are identical across schemes.

2. **Generate the scheme.** Brand or baseline: Material Theme Builder (Figma plugin or web) → export for Compose (`Color.kt`/`Theme.kt`) or Views (`colors.xml`/`themes.xml`). Feed the brand color as *primary*; optionally set secondary, tertiary, neutral, neutral variant, error. Keep fidelity ("match color") on when the output drifts from the brand input. Completion: light **and** dark schemes, plus medium/high-contrast variants if not using dynamic color.

3. **Wire the theme** — [`references/implementation.md`](references/implementation.md) holds the Compose and Views code for baseline, brand, dynamic, content-based, contrast and harmonization. Completion: the app falls back to the static scheme below API 31 and follows system dark mode.

4. **Map roles to every element** using the role rules below. For custom components pick the role by *function*, then pair it with its `on*` role. Completion: zero literal colors in UI code (`Color(0x…)`, `#…` in layouts/drawables) outside the theme files; every fill has its matching `on*` content color.

5. **Test across sources.** Run with ≥4 wallpapers (red, yellow, green, blue), light/dark, and medium/high contrast (Settings › Accessibility › Color and motion › Contrast, Android 14+). Completion: every screen legible in each combination.

## Role rules

Full role table with baseline tones and Views attributes: [`references/roles.md`](references/roles.md).

- **Pairs are law.** Content on `X` uses `onX`; content on `XContainer` uses `onXContainer`. Text/icons on any `surface*` use `onSurface` (default) or `onSurfaceVariant` (lower emphasis). Only `on*` pairs are guaranteed to meet 4.5:1 / 3:1 at every contrast level.
- **Container** roles are fills, never text or icon colors.
- **Accent emphasis.** `primary`: the most important action (FAB, filled button, active state). `secondary`: less prominent (tonal buttons, filter chips, selected nav indicator). `tertiary`: contrasting accents that balance primary/secondary (badges, highlighted input fields), at the designer's discretion.
- **Error** roles stay static under dynamic color (still adapt to light/dark). Use them for errors instead of defining a red.
- **Surfaces.** `surface` = default background. Five containers by emphasis: `surfaceContainerLowest`, `Low`, `surfaceContainer` (default), `High`, `Highest`. Typical: body on `surface`, navigation on `surfaceContainer`. Keep a region's role identical across breakpoints; add other containers only at larger window sizes. Elevation no longer tints surfaces: use these roles instead (see `m3-elevation`).
- `surfaceDim` / `surfaceBright` keep their *relative* brightness in both themes (bright is brightest in light and dark).
- **Inverse** (`inverseSurface`, `inverseOnSurface`, `inversePrimary`): elements that contrast with surrounding UI — snackbars, tooltips.
- **Outline** (3:1, meaningful boundaries: text field border, focus) vs **outline variant** (decorative: dividers, card borders, or borders of targets whose inner content already gives 4.5:1). Never use outline variant to define a target's hit boundary.
- **Fixed** roles (`primaryFixed`, `primaryFixedDim`, `onPrimaryFixed`, `onPrimaryFixedVariant`, same for secondary/tertiary) keep the same tone in light and dark. Use only where theme-invariant color is wanted; they risk contrast issues. Most apps never need add-on roles.
- `surfaceVariant` and `background` are legacy; prefer `surfaceContainerHighest` and `surface`.

## Extending the scheme

Pick the lightest tool that works, in this order:

1. **Remap** an existing role on a component (e.g. button container → `secondary`).
2. **Static color** (formerly "custom color"): a semantic color such as *success* defined from a source hex; MTB returns 4 roles (`success`, `onSuccess`, `successContainer`, `onSuccessContainer`) used like accent roles. Harmonize it toward primary unless its value is tied to a literal source (brand, signage).
3. **Harmonize**: shifts a static color's hue toward primary within its hue family (red stays red). Never harmonize brand colors.
4. **Custom dynamic scheme / custom role**: define hue/chroma per palette or a role as (palette, light tone, dark tone, contrast pairing) and generate via Material Color Utilities. Last resort.

## Content-based color rules

Apply content color only to a contained region adjacent to (and ideally showing) its source image; base the rest of the app on the user/baseline scheme. Use it to build hierarchy, associate list items with their actions, or for full-screen immersive moments (media player). Keep semantic colors (error red, success green) out of it.

## How the system works (for reasoning about output)

Source color → 5 key colors (primary, secondary, tertiary, neutral, neutral variant) → tonal palettes (tones 0–100; 0 black, 100 white) → tones assigned to roles per theme. Color space is **HCT** (hue 0–360, chroma 0–~120, tone 0–100). Tone alone drives contrast: tone delta ~50 ≈ 3:1, larger ≈ 7:1. HCT tone ≠ HSL lightness; never mix color spaces when adjusting. Contrast levels: standard (default), medium (≥3:1 for everything), high (7:1 for essential content).
