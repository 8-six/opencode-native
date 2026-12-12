---
name: m3-elevation
description: Material 3 elevation for native Android (Jetpack Compose and XML Views/MDC). Use when choosing a component's z-level, separating overlapping surfaces, deciding between tonal surface color, shadow, or scrim, or animating elevation on hover/drag.
---

# M3 elevation

Elevation is **distance on the z-axis**, expressed as one of six levels. A level has no look of its own: you depict it with **tonal difference** (default in M3), a **shadow** (only when needed), or a **scrim** (behind modals).

| Level | dp | Resting components |
|---|---|---|
| 0 | 0 | Top app bar (not scrolled), filled/tonal/outlined buttons, button groups, filled & outlined cards, carousel, chips, full-screen dialog, FAB/extended FAB inside a rail, icon buttons, lists, navigation rail, segmented button, docked side sheet, slider, split button, tabs |
| 1 | 1 | Banner, modal bottom sheet, elevated button, elevated card, elevated chip, modal navigation drawer, modal side sheet |
| 2 | 3 | Top app bar (scrolled), menu, navigation bar, rich tooltip, toolbar |
| 3 | 6 | Date/time pickers, modal dialog, FAB, extended FAB, FAB menu close button, search |
| 4 | 8 | Never at rest: hover/focus raise |
| 5 | 12 | Never at rest: drag raise |

Resting levels are 0–3; 4 and 5 are reserved for interaction.

## Rules

- **Keep component defaults.** Change elevation only in response to interaction or system events, and the same way for all similar elements: hover/focus raises **one level** (FAB 3 → 4; every button +1); drag raises to level 5 (e.g. dragged card, list item reorder).
- **Separate with tone first.** Overlapping regions must use *different* surface roles (`surface` body, `surfaceContainer` nav, `surfaceContainerHigh` dialog…; see `m3-color`). Surface tint (`surfaceTint`, Compose `tonalElevation`, MDC elevation overlays) is deprecated: use surface container roles.
- **Shadows only to**: protect elements over busy/patterned backgrounds or imagery, or encourage interaction (lift on press/drag/focus; lower when a higher element appears). Fewer levels in a UI = more meaning per level. Small/sharp shadow = close; large/soft = far.
- **Scrims** sit beneath modals and expanded navigation: `scrim` role at **32%** opacity.
- A surface reads as elevated only with visible edges (contrast), overlap, and distance. Interactive floating elements need accessible contrast against what's beneath.

## Compose

```kotlin
Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,   // separation via tone
    shadowElevation = 0.dp,                                   // add only for protection/interaction
    tonalElevation = 0.dp,                                    // legacy tint; leave at 0 with container roles
) { … }
// component defaults: CardDefaults.elevatedCardElevation(), FloatingActionButtonDefaults.elevation(),
// ButtonDefaults.elevatedButtonElevation(defaultElevation, pressedElevation, focusedElevation, hoveredElevation, draggedElevation)
```
Levels as values: 0, 1, 3, 6, 8, 12 dp. Scrim: `MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f)` (ModalBottomSheet/ModalNavigationDrawer apply it via `scrimColor`, default `BottomSheetDefaults.ScrimColor` / `DrawerDefaults.scrimColor`). Top app bar elevation change on scroll: pass `scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()` and `Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)`; its container switches to `surfaceContainer`.

## Views (MDC)

- Components ship correct resting elevation and state raises via their `Widget.Material3.*` styles; override `app:elevation`/`android:elevation` only for interaction-driven custom behavior.
- Scrolled app bar: `AppBarLayout` with `app:liftOnScroll="true"` (+ `app:liftOnScrollTargetViewId`). It lifts to `surfaceContainer` color, not a shadow, in M3.
- Custom surfaces: background `MaterialShapeDrawable` with `fillColor = ?attr/colorSurfaceContainer…`; forward `setElevation` to it if you need a shadow. `ElevationOverlayProvider` / `elevationOverlayEnabled` are legacy (pre-1.11) and unmaintained.
- Scrim: the `scrim` role is neutral tone 0 (black); draw it at 32% alpha (`#52000000`). Modal sheets and drawers already do.
- Dragging: raise with `ViewCompat.setElevation(view, 12dp)` / `MaterialCardView.setDragged(true)` (cards also show the dragged state layer).
