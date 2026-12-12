# Actions

## Buttons

Variants: default and toggle. Color configurations by emphasis: **filled** (primary/final action, e.g. "Save") › **tonal** (secondary-container; important but not primary) › **elevated** (needs separation from patterned background) › **outlined** (medium, alternative actions) › **text** (lowest; dialogs, inline). One filled button per area. Shape round (default) or square; pressed/selected morphs between them. Labels sentence case, concise verbs; leading icon optional.

| Size | Height | Icon | Side padding | Round/square shape |
|---|---|---|---|---|
| XS | 32 | 20 | 12 | full / 12 (medium) |
| S (default) | 40 | 20 | 16 | full / 12 |
| M | 56 | 24 | 24 | full / 16 (large) |
| L | 96 | 32 | 48 | full / 28 (extra-large) |
| XL | 136 | 40 | 64 | full / 28 |

Use bigger sizes for the most important action on a sparse screen (usability: largest = most important). Keep 48dp targets for XS.

- **Compose**: `Button`, `FilledTonalButton`, `ElevatedButton`, `OutlinedButton`, `TextButton`; toggles `ToggleButton`, `ElevatedToggleButton`, `FilledTonalToggleButton`, `OutlinedToggleButton`. Size: `Modifier.heightIn(ButtonDefaults.MediumContainerHeight)`, `contentPadding = ButtonDefaults.contentPaddingFor(h)`, `shapes = ButtonDefaults.shapesFor(h)`, `Icon(Modifier.size(ButtonDefaults.iconSizeFor(h)))`, `style = ButtonDefaults.textStyleFor(h)`.
- **Views**: `MaterialButton` with `Widget.Material3.Button` (filled), `.TonalButton`, `.ElevatedButton`, `.OutlinedButton`, `.TextButton` (`.Icon` variants for leading icon); `android:checkable="true"` for toggle; size via `app:materialSizeOverlay="@style/SizeOverlay.Material3Expressive.Button.Medium"` (`Xsmall|Small|Medium|Large|Xlarge`, `.Square`).

## Icon buttons

Must use a system icon with clear meaning; label via `contentDescription` and show a tooltip on hover/long-press. Configurations: standard (default), filled, tonal, outlined; sizes XS–XL (heights as buttons: 32/40/56/96/136, icons 20/24/24/32/40); widths narrow, default, wide; shapes round/square. Toggle icon buttons: outlined icon unselected, filled icon selected.

- **Compose**: `IconButton`, `FilledIconButton`, `FilledTonalIconButton`, `OutlinedIconButton` (+ `…IconToggleButton`); sizes `IconButtonDefaults.smallContainerSize(widthOption = IconButtonDefaults.IconButtonWidthOption.Wide)` etc., `shapes = IconButtonDefaults.shapes()`.
- **Views**: `MaterialButton` with `Widget.Material3.Button.IconButton` (`.Filled`, `.Filled.Tonal`, `.Outlined`, `.Standard`); size `SizeOverlay.Material3Expressive.Button.IconButton.{Size}[.Square|.Narrow|.Wide]`.

## Button groups

Standard group: buttons/icon buttons that react to each other's press (neighbors squeeze, pressed one widens). Connected group: replaces segmented buttons — single-select, multi-select or selection-required, 2–5 options, inner corners small, selected item morphs to round. Same size for all items in a group.

- **Compose**: `ButtonGroup(overflowIndicator = …) { clickableItem(...) / toggleableItem(...) / customItem(...) }`; connected: `Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween))` of `ToggleButton`s with `shapes = ButtonGroupDefaults.connectedLeadingButtonShapes()` / `connectedMiddleButtonShapes()` / `connectedTrailingButtonShapes()` and `Modifier.semantics { role = Role.RadioButton }` for single-select.
- **Views**: `MaterialButtonGroup` (`Widget.Material3Expressive.MaterialButtonGroup`, `.Connected`); selectable: `MaterialButtonToggleGroup` (`app:singleSelection`, `app:selectionRequired`).

## Split button

Leading button (action) + trailing menu icon button that rotates/morphs when its menu opens. Sizes XS–XL; use with buttons of the same size; color like filled/tonal/elevated/outlined.

- **Compose**: `SplitButtonLayout(leadingButton = { SplitButtonDefaults.LeadingButton(...) }, trailingButton = { SplitButtonDefaults.TrailingButton(checked = expanded, ...) })` + `DropdownMenu`.
- **Views**: `MaterialSplitButton` containing two `MaterialButton`s; attach a `PopupMenu` to the trailing one.

## FAB

The single most common action on a screen; clear icon; persists while scrolling. Sizes: FAB 56dp (16dp corners, 24 icon), medium 80dp (20dp, 28), large 96dp (28dp, 36). Small FAB and surface-colored FABs are no longer recommended. Colors: primary-container (default), secondary-container, tertiary-container, or primary/secondary/tertiary for higher contrast. Level 3 elevation; place bottom-end, 16dp from edges (or in the navigation rail).

- **Compose**: `FloatingActionButton`, `MediumFloatingActionButton`, `LargeFloatingActionButton`; Scaffold `floatingActionButton` slot. Animate in/out with `Modifier.animateFloatingActionButton(visible, alignment)`.
- **Views**: `FloatingActionButton` (`app:fabSize`, or `app:fabCustomSize`), color via `materialThemeOverlay = ThemeOverlay.Material3Expressive.FloatingActionButton.{Primary|PrimaryContainer|Secondary…}`; hide on scroll with `HideViewOnScrollBehavior`.

## Extended FAB

FAB with label when the icon alone is unclear. Small 56dp, medium 80dp, large 96dp (same heights/shapes as FABs; larger type). Collapse to icon on scroll, expand at top.

- **Compose**: `SmallExtendedFloatingActionButton`, `MediumExtendedFloatingActionButton`, `LargeExtendedFloatingActionButton`(`text`, `icon`, `expanded`).
- **Views**: `ExtendedFloatingActionButton` (`Widget.Material3.ExtendedFloatingActionButton.Icon.Primary`), `extend()`/`shrink()`.

## FAB menu

Opens from a FAB to 2–6 related actions; FAB morphs into a close button; items are large pills in contrasting colors (primary, secondary, tertiary sets). Not with extended FABs. Replaces speed dials.

- **Compose**: `FloatingActionButtonMenu(expanded, button = { ToggleFloatingActionButton(checked = expanded, onCheckedChange) { … } }) { FloatingActionButtonMenuItem(onClick, text, icon) }`; `BackHandler(expanded)` to close.
- **Views**: no native component — host the Compose version in `ComposeView`.

## Toolbars

Show frequently used page actions (buttons, icon buttons, text fields). Not with a navigation bar at the same time.
- **Docked toolbar** (replaces bottom app bar): full width, 64dp, bottom; 2–5 actions; can hide on scroll.
- **Floating toolbar**: 64dp pill, horizontal or vertical, floats over content 16dp from edge; standard (surface-container) or **vibrant** (primary-container) color; can pair with a FAB; collapses on scroll.

- **Compose**: `FlexibleBottomAppBar` (docked), `HorizontalFloatingToolbar(expanded, floatingActionButton = { FloatingToolbarDefaults.VibrantFloatingActionButton {…} }, colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors())`, `VerticalFloatingToolbar`; scroll behavior `FloatingToolbarDefaults.exitAlwaysScrollBehavior(FloatingToolbarExitDirection.Bottom)`.
- **Views**: `DockedToolbarLayout`, `FloatingToolbarLayout` with `OverflowLinearLayout` for overflow; `HideViewOnScrollBehavior`.
