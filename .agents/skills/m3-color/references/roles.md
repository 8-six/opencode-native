# M3 color roles: full table

Baseline values from the Compose token sources (`ColorLightTokens`/`ColorDarkTokens`, baseline source `#6750A4`). Use these only to reason about tone relationships or to recreate baseline; in code always reference the role.

Groups: **accent** (primary, secondary, tertiary × {X, onX, XContainer, onXContainer}), **error** (same four), **surface** (surface, onSurface, onSurfaceVariant, 5 containers, dim/bright, inverse*), **outline** (outline, outlineVariant), **add-on** (fixed, fixedDim, onFixed, onFixedVariant per accent; surfaceDim/Bright), **utility** (`scrim` for modal scrims, `surfaceTint` legacy elevation tint).

Tone pattern to remember (light / dark): `X` 40/80 · `onX` 100/20 · `XContainer` 90/30 · `onXContainer` 10/90 (since Aug 2024 dynamic schemes push light `onXContainer` to tone 30 for more colorful text; contrast still passes) · fixed 90 · fixedDim 80 · onFixed 10 · onFixedVariant 30.

Legacy: `background`/`onBackground` equal `surface`/`onSurface`; `surfaceVariant` is superseded by `surfaceContainerHighest`. Both remain in the APIs; don't build new UI on them.

| Compose `ColorScheme` | Views attr | Light (tone, hex) | Dark (tone, hex) |
|---|---|---|---|
| `background` | `android:colorBackground` | Neutral98 #FEF7FF | Neutral6 #141218 |
| `error` | `colorError` | Error40 #B3261E | Error80 #F2B8B5 |
| `errorContainer` | `colorErrorContainer` | Error90 #F9DEDC | Error30 #8C1D18 |
| `inverseOnSurface` | `colorOnSurfaceInverse` | Neutral95 #F5EFF7 | Neutral20 #322F35 |
| `inversePrimary` | `colorPrimaryInverse` | Primary80 #D0BCFF | Primary40 #6750A4 |
| `inverseSurface` | `colorSurfaceInverse` | Neutral20 #322F35 | Neutral90 #E6E0E9 |
| `onBackground` | `colorOnBackground` | Neutral10 #1D1B20 | Neutral90 #E6E0E9 |
| `onError` | `colorOnError` | Error100 #FFFFFF | Error20 #601410 |
| `onErrorContainer` | `colorOnErrorContainer` | Error10 #410E0B | Error90 #F9DEDC |
| `onPrimary` | `colorOnPrimary` | Primary100 #FFFFFF | Primary20 #381E72 |
| `onPrimaryContainer` | `colorOnPrimaryContainer` | Primary10 #21005D | Primary90 #EADDFF |
| `onPrimaryFixed` | `colorOnPrimaryFixed` | Primary10 #21005D | Primary10 #21005D |
| `onPrimaryFixedVariant` | `colorOnPrimaryFixedVariant` | Primary30 #4F378B | Primary30 #4F378B |
| `onSecondary` | `colorOnSecondary` | Secondary100 #FFFFFF | Secondary20 #332D41 |
| `onSecondaryContainer` | `colorOnSecondaryContainer` | Secondary10 #1D192B | Secondary90 #E8DEF8 |
| `onSecondaryFixed` | `colorOnSecondaryFixed` | Secondary10 #1D192B | Secondary10 #1D192B |
| `onSecondaryFixedVariant` | `colorOnSecondaryFixedVariant` | Secondary30 #4A4458 | Secondary30 #4A4458 |
| `onSurface` | `colorOnSurface` | Neutral10 #1D1B20 | Neutral90 #E6E0E9 |
| `onSurfaceVariant` | `colorOnSurfaceVariant` | NeutralVariant30 #49454F | NeutralVariant80 #CAC4D0 |
| `onTertiary` | `colorOnTertiary` | Tertiary100 #FFFFFF | Tertiary20 #492532 |
| `onTertiaryContainer` | `colorOnTertiaryContainer` | Tertiary10 #31111D | Tertiary90 #FFD8E4 |
| `onTertiaryFixed` | `colorOnTertiaryFixed` | Tertiary10 #31111D | Tertiary10 #31111D |
| `onTertiaryFixedVariant` | `colorOnTertiaryFixedVariant` | Tertiary30 #633B48 | Tertiary30 #633B48 |
| `outline` | `colorOutline` | NeutralVariant50 #79747E | NeutralVariant60 #938F99 |
| `outlineVariant` | `colorOutlineVariant` | NeutralVariant80 #CAC4D0 | NeutralVariant30 #49454F |
| `primary` | `colorPrimary` | Primary40 #6750A4 | Primary80 #D0BCFF |
| `primaryContainer` | `colorPrimaryContainer` | Primary90 #EADDFF | Primary30 #4F378B |
| `primaryFixed` | `colorPrimaryFixed` | Primary90 #EADDFF | Primary90 #EADDFF |
| `primaryFixedDim` | `colorPrimaryFixedDim` | Primary80 #D0BCFF | Primary80 #D0BCFF |
| `scrim` | `—` | Neutral0 #000000 | Neutral0 #000000 |
| `secondary` | `colorSecondary` | Secondary40 #625B71 | Secondary80 #CCC2DC |
| `secondaryContainer` | `colorSecondaryContainer` | Secondary90 #E8DEF8 | Secondary30 #4A4458 |
| `secondaryFixed` | `colorSecondaryFixed` | Secondary90 #E8DEF8 | Secondary90 #E8DEF8 |
| `secondaryFixedDim` | `colorSecondaryFixedDim` | Secondary80 #CCC2DC | Secondary80 #CCC2DC |
| `surface` | `colorSurface` | Neutral98 #FEF7FF | Neutral6 #141218 |
| `surfaceBright` | `colorSurfaceBright` | Neutral98 #FEF7FF | Neutral24 #3B383E |
| `surfaceContainer` | `colorSurfaceContainer` | Neutral94 #F3EDF7 | Neutral12 #211F26 |
| `surfaceContainerHigh` | `colorSurfaceContainerHigh` | Neutral92 #ECE6F0 | Neutral17 #2B2930 |
| `surfaceContainerHighest` | `colorSurfaceContainerHighest` | Neutral90 #E6E0E9 | Neutral22 #36343B |
| `surfaceContainerLow` | `colorSurfaceContainerLow` | Neutral96 #F7F2FA | Neutral10 #1D1B20 |
| `surfaceContainerLowest` | `colorSurfaceContainerLowest` | Neutral100 #FFFFFF | Neutral4 #0F0D13 |
| `surfaceDim` | `colorSurfaceDim` | Neutral87 #DED8E1 | Neutral6 #141218 |
| `surfaceTint` | `—` | Primary | Primary |
| `surfaceVariant` | `colorSurfaceVariant` | NeutralVariant90 #E7E0EC | NeutralVariant30 #49454F |
| `tertiary` | `colorTertiary` | Tertiary40 #7D5260 | Tertiary80 #EFB8C8 |
| `tertiaryContainer` | `colorTertiaryContainer` | Tertiary90 #FFD8E4 | Tertiary30 #633B48 |
| `tertiaryFixed` | `colorTertiaryFixed` | Tertiary90 #FFD8E4 | Tertiary90 #FFD8E4 |
| `tertiaryFixedDim` | `colorTertiaryFixedDim` | Tertiary80 #EFB8C8 | Tertiary80 #EFB8C8 |

## Default component mappings (surfaces)

| Role | Typical components (from Compose tokens) |
|---|---|
| `surface` | App background, top app bar at rest |
| `surfaceContainerLow` | Elevated card, bottom sheet, modal navigation drawer |
| `surfaceContainer` | Navigation bar, bottom app bar, menus, rich tooltip, standard floating/docked toolbar, top app bar when scrolled |
| `surfaceContainerHigh` | Dialogs, date/time pickers, search bar |
| `surfaceContainerHighest` | Filled card, filled text field, switch track (off) |
| `primaryContainer` | Vibrant floating toolbar, FAB (default) |
| `inverseSurface` | Snackbar, plain tooltip |

Per-component tokens live in `m3-components`.
