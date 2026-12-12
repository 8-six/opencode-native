# Default component shapes

Derived from the Compose Material 3 token sources (androidx-main, Dec 2026). MDC-Android styles use the same tokens.

| Component | Shape token |
|---|---|
| Top app bar, bottom app bar, navigation bar, navigation rail, tabs, docked toolbar | None |
| Menu, plain tooltip, snackbar, outlined text field | Extra small |
| Filled text field | Extra small **top** (bottom corners square) |
| Chips (assist, filter, input, suggestion) | Small |
| Cards (elevated, filled, outlined), rich tooltip, small FAB | Medium |
| FAB, small extended FAB, lists (Expressive), segmented menu, floating-toolbar FAB | Large |
| Medium FAB, medium extended FAB | Large increased |
| Large FAB, large extended FAB, dialogs, date/time pickers | Extra large |
| Bottom sheet | Extra large **top** |
| Navigation drawer (modal) | Large **end** (bottom variant: Large top) |
| Buttons, icon buttons, split buttons, search bar, floating toolbar, nav indicators, loading indicator | Full |

Buttons by size (Expressive): round = Full at every size; square variant = Medium (XS, S), Large (M), Extra large (L, XL). Pressed state morphs to a smaller step (XS/S → Small, M → Medium, L/XL → Large); a selected toggle swaps round ↔ square.
