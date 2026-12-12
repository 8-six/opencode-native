---
name: m3-components
description: Choose and implement Material 3 (incl. M3 Expressive) components in native Android apps, Jetpack Compose and XML Views/MDC side by side. Use when picking a component for a job (button vs FAB vs toolbar, chips vs button group, menu vs sheet vs dialog, nav bar vs rail), mapping an M3 component to its Compose composable or MDC View class, or replacing components M3 Expressive no longer recommends.
---

# M3 components

Pick by job, then use the platform implementation with its default tokens. Restyle through the theme (`m3-theming`), not per-instance literals. Per-family usage rules, sizes and code are in the references.

## Choose

| Job | Use | Not |
|---|---|---|
| The one primary action on a screen | FAB (icon) or extended FAB (needs a label) | a large filled button competing with it |
| 2–6 related primary actions | FAB menu | stacked small FABs / speed dial |
| Prompt an action inline | Button: filled (highest emphasis) › tonal › elevated › outlined › text | — |
| Icon-only action | Icon button (+ tooltip) | — |
| Action + related alternatives | Split button | a button next to an overflow |
| Several related actions / single- or multi-select among 2–5 options | Button group (standard / connected) | segmented button (no longer recommended) |
| Page actions always visible | Docked or floating toolbar | bottom app bar (no longer recommended) |
| Temporary set of choices | Menu (vertical menu for new designs) | a dialog |
| Filter, enter tokens | Filter / input chips | assist & suggestion chips → migrate to buttons |
| Page title + nav + 1–2 actions | App bar: small, medium flexible, large flexible, search app bar | medium/large app bar (no longer recommended) |
| 3–5 top destinations, compact/medium | Navigation bar (flexible / short) | baseline navigation bar |
| 3–7 destinations, medium+ | Navigation rail collapsed; expanded rail instead of drawer | navigation drawer (no longer recommended) |
| Peer views within a screen | Tabs (primary / secondary) | — |
| Search | Search bar → search view (contained style) | — |
| Brief, non-blocking status | Snackbar | toast for in-app status |
| Must-act prompt, single task | Dialog (basic / full-screen) | — |
| Secondary content beside main | Bottom sheet (compact/medium), side sheet (expanded+) | — |
| Wait < 5 s, indeterminate | Loading indicator (contained / uncontained; pull-to-refresh) | indeterminate circular progress |
| Known progress or long wait | Linear / circular progress (optionally wavy) | — |
| Pick one of a list | Radio buttons | switches |
| Pick many / on-off in list | Checkboxes | — |
| Independent setting on/off | Switch | checkbox |
| Value from a range | Slider (standard, centered, range; XS–XL; vertical) | — |
| Number/unit by scrolling | Scroll field | free text |
| Text entry | Text field (filled / outlined) | — |
| Date / time | Date picker (docked, modal, modal input); time picker (dial, input, scroll) | text field alone |
| Grouped content about one subject | Card (elevated, filled, outlined) | — |
| Scannable index of items | List (standard / segmented) | cards for dense data |
| Browse visual items | Carousel (multi-browse, uncontained, hero, center hero, full-screen) | — |
| Count/status on an icon | Badge (≤ 4 chars incl. "+") | — |
| Label for an element | Plain tooltip; rich tooltip for feature detail | — |
| Group content when space can't | Divider (horizontal / vertical) | dividers between every item |

## Implement

1. Find the family in the references and read its rules:
   - [actions.md](references/actions.md) — buttons, icon buttons, button groups, split button, FAB, extended FAB, FAB menu, toolbars
   - [navigation.md](references/navigation.md) — app bars, navigation bar, rail, drawer, tabs, search
   - [containment.md](references/containment.md) — cards, lists, carousel, dialogs, sheets, dividers
   - [communication.md](references/communication.md) — badges, loading & progress indicators, snackbar, tooltips
   - [selection-input.md](references/selection-input.md) — checkbox, radio, switch, chips, menus, sliders, text fields, pickers, scroll fields
2. Use the listed Compose composable or MDC class/style. Where no Views component exists (FAB menu, scroll field), host the Compose one in a `ComposeView`.
3. Done when: default component colors/shape/elevation untouched (or changed via theme), 48dp targets, labels/`contentDescription` set (`m3-accessibility`), sentence-case text (`m3-content-design`), and the screen reflows across window sizes (`m3-layout`).

Expressive variants need `MaterialExpressiveTheme` (Compose) or `Theme.Material3Expressive.*` (Views). Compose calls the expressive color style "vibrant" in some APIs (chips, time pickers, toolbars).
