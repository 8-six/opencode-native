---
name: m3-layout
description: Material 3 layout and adaptive design for native Android (Jetpack Compose and XML Views/MDC). Use when structuring a screen, adapting to breakpoints (window size classes), phones, foldables, tablets, desktop windows or multi-window, choosing panes or a canonical layout (feed, list-detail, supporting pane), picking navigation per size, applying spacing tokens, margins, grids, density, or right-to-left mirroring.
---

# M3 layout

A screen is a **scaffold**: **bars** (app bar top, navigation bar bottom) next to the **safety regions** (status/gesture bars), **rails** around the panes (navigation rail, toolbars, FAB, chat input), and **panes** holding all content (1–3). Breakpoints decide how many panes and which navigation. Design for breakpoints, never for devices: window size changes with rotation, folding, split-screen and free-form resizing.

## Breakpoints

| Breakpoint | Width (dp) | Panes (recommended) | Navigation | Margins / spacer | Fixed pane |
|---|---|---|---|---|---|
| Compact | < 600 | 1 | Navigation bar or modal expanded rail | 16 / – | – |
| Medium | 600–839 | 1 (2 only for low-density, e.g. settings, at 50/50) | Collapsed rail (1 pane) · nav bar (2 panes) | 24 / 24 | – |
| Expanded | 840–1199 | 2 (1 for dense media) | Collapsed or expanded rail | 24 / 24 | 360 |
| Large | 1200–1599 | 2 | Rail, collapsed or expanded | 24 / 24 | 412 |
| Extra-large | ≥ 1600 | 2 (3 with a standard side sheet ≤400dp) | Expanded rail | 24 / 24 | 412 |

Height breakpoints (compact < 480, medium 480–899, expanded ≥ 900) exist; use them only for unusually short windows (landscape phones: hide app bar on scroll, use rail). Swappable components across sizes: navigation bar → collapsed rail → expanded rail; full-screen dialog → basic dialog; bottom sheet → menu (supplemental selection).

## Steps

1. **Pick a canonical layout** per screen. Completion: each screen mapped to one of these (or a documented custom layering).
   - **Feed**: grid of cards for browsing (news, photos, social). Single column in compact, more columns as width grows; items reflow, size expresses grouping.
   - **List-detail**: parent-child (inbox/email, files/folder, settings/category). Compact: one pane at a time with back button in detail. Expanded+: both panes, **selected state** in list, no back button. Empty detail placeholder when nothing selected. On fold/unfold keep the selected item visible; preserve detail scroll position.
   - **Supporting pane**: secondary content meaningful only next to the primary (doc + comments, media + related). Compact/medium: below the focus pane or in a bottom sheet. Expanded: beside it, fixed 360dp.
   - **Layering**: a levitated pane for a focused task (basket review, compose event).

2. **Lay out panes.** Every layout has ≥1 flexible pane. Two-pane options: **split-pane** (two flexible, spacer visually centered: navigation shrinks only the first pane) or **fixed-and-flexible** (fixed 360dp at expanded, 412dp at large+). Drag handles resize panes, snap to 360/412dp, collapse a fixed pane; **persist** user pane widths (except supporting-pane layouts, which reset). Multiple panes display **co-planar** (persistent tools), **floating** (temporary tasks, dialogs; scrim optional on large screens) or **docked** (bottom sheet). Adapt with **show/hide**, **levitate** (docked → floating or co-planar on larger screens), **reflow** (stack vertically when narrow or portrait).

3. **Place navigation** near reachable edges. Compact/medium: bottom. Medium+ landscape/tablets: leading rail; keep interactions out of the top 25% on large hand-held screens and away from the very bottom edge. Rail may hide on secondary destinations if back reaches the primary. Tabs/filters inside panes for secondary navigation.

4. **Apply spacing tokens** (8dp scale, below). Completion: no hardcoded paddings outside the token set; margins per breakpoint table.

5. **Verify adaptivity.** Completion: tested in compact portrait, landscape phone, unfolded foldable (both postures), tablet landscape, split-screen 50/50 and a free-form window resized through every breakpoint; state survives each change; text lines stay 40–60 characters (cap pane/text width).

Implementation for Compose (`currentWindowAdaptiveInfo`, `NavigationSuiteScaffold`, `ListDetailPaneScaffold`, `SupportingPaneScaffold`, Navigation3 scenes, rulers) and Views (`WindowSizeClass`, `SlidingPaneLayout`, `NavigationRailView`, resource qualifiers): [`references/implementation.md`](references/implementation.md).

## Spacing

Tokens: `space0` 0 · `25` 2 · `50` 4 · `75` 6 · `100` **8** · `125` 10 · `150` 12 · `175` 14 · `200` 16 · `250` 20 · `300` 24 · `400` 32 · `450` 36 · `500` 40 · `600` 48 · `700` 56 · `800` 64 · `900` 72 (dp). Extend with the multiplier rule (`space225` = 18dp). Compose has no public spacing API: define your own `object Spacing` / `CompositionLocal` with these names; Views: `dimens.xml` (`space_100`=8dp…).

- **Padding** (inside), **gap** (between siblings), **margin** (outside). Prefer padding and gaps on the parent; margins only beyond the parent's padding or at layout level. Name complex gaps by their neighbors (icon-label gap).
- Leading/trailing, never left/right (mirrors in RTL).
- Keep spacing unchanged when text scales to 200%.
- Group with spacing: **implicit** (proximity, whitespace: carousels, image + caption) vs **explicit** (outlines, dividers, cards: also signals interactivity). Use rhythm (consistent gaps), similarity (aligned leading thumbnails/avatars of identical size), proximity (buttons next to what they affect), continuity (chips in one row = one control).
- Expression: important content gets generous space and the brightest surface; consistent focal points across pages; negative space for emphasis. Denser feels focused, airier feels calm; desktop may be more generous than mobile.
- **Rulers** (global alignment lines): bar/safety rulers keep content clear of system UI; a title ruler aligns app bar titles; content rulers anchor headlines/hero/carousels. Media may go full-bleed while search keeps wider margins.

## Density

- Information density (layout spacing) is preferred over shrinking components. Don't change density automatically across breakpoints.
- Component density scale 0, −1, −2, −3: each step removes ~4dp height/vertical padding, centered, text size unchanged. **Opt-in only** via an accessible setting; never on menus/focused tasks, snackbars or dialogs.
- Touch targets stay ≥ **48×48dp** even when the visual is smaller (40dp only where pointer input is primary).
- Units: `dp = px × 160 / dpi`; type in `sp`.

## Right-to-left

Components already use leading/trailing. Mirror the layout, navigation rail side (leading = right in RTL), app bar, toolbars (FAB moves left), badges (top-left), text field icons, chip trailing icons, swipe-to-reveal directions and predictive back. Mirror directional icons (back/forward, send; help in Urdu/Persian). **Don't** mirror: media controls and their progress (always LTR), clocks and circular progress (clockwise), charts/graphs in Persian/Urdu, email addresses (`user@domain` order), phone numbers/URLs. Linear progress fills right-to-left except in Hebrew. Text needs RTL alignment **and** directionality.

Enable with `android:supportsRtl="true"`; test with *Developer options › Force RTL layout direction* and a pseudo-locale (`ar-XB`).

## Other form factors

Desktop windows, watches (Wear OS) and XR follow their own adaptations of this scaffold: [`references/form-factors.md`](references/form-factors.md).
