# Form factors: desktop, watch, XR

## Desktop (Chromebook/Googlebook, tablet with keyboard folio, phone on external monitor)

Apps open at medium or large and grow to extra-large; quality bar and density expectations are higher. Don't ship a stretched phone UI.

- **Layout:** multi-pane canonical layouts at medium+; a single pane must be **capped and centered**. Denser information (not bigger elements). Support in-app multitasking (panels, multiple windows).
- **Components:** keep default widths and padding (no full-width buttons/text fields). Navigation bar → rail at medium+, expanded rail by default at extra-large. Replace bottom sheets: long-press/overflow sheets → **right-click context menus**; tool/config panels → **side sheets without scrim**; decision sheets → **dialogs** (attention sits higher). A bottom sheet kept on desktop must detach from the bottom edge. Carousels show prev/next buttons on hover/focus (built-in only for hero), dot pagination for hero/full-screen, a "Show all" button, mouse-wheel (Shift for horizontal) and a single-pointer alternative.
- **Motion:** faster for small elements/short distances; slower or simpler for large elements traveling far.
- **Interaction:** every input equal (touch, pointer, keyboard). Single-click alternatives for every drag/gesture; keyboard shortcuts (Ctrl/Cmd+A select all, Ctrl/Cmd+R refresh, Ctrl/Cmd-click toggle, Shift-click range, click-drag group); clear hover and focus states.
  - Drag & drop: pointer drag starts instantly (no long press); dragged state + elevation; item translucent so drop targets show; highlight valid targets (border/insertion point); prohibitive cursor over invalid ones; failed drop returns or dissolves. Compose: `Modifier.dragAndDropSource/Target`; Views: `View.startDragAndDrop`, `DropHelper`.
  - Zoom/pan: zoom-first content (maps) scroll-to-zoom and click-drag pan; pan-first content (canvas) Ctrl/Cmd+scroll to zoom, scroll/Shift+scroll to pan; always +/− buttons; trackpad pinch.
  - Secondary actions: context menus (secondary click, long press, overflow) and reveal-on-hover, never hover-only.
  - Refresh: a visible refresh button in addition to Ctrl/Cmd+R and pull-to-refresh.

## Watches (Wear OS, Compose for Wear OS Material 3: `androidx.wear.compose:compose-material3`)

Watch UI uses its own component set (not phone M3 components).

- **Principles:** one or two tasks, seconds-long interactions; glanceable; contextual (time, place, activity); works offline (offline icon or dialog); complements the phone.
- **Anatomy:** watch face with complications and ongoing activities; tiles (fixed-height, non-scrolling glance surfaces); expandable notifications (templates for messaging/calendar); rotating side button for scroll/volume, multifunction buttons for app actions.
- **Layout:** most important content at the top; few choices; shallow hierarchy. Standard screens show **time text**, page title, scroll indicator and an **edge-hugging button** on round screens. Non-scrolling layouts for focused tasks (media, pickers, fitness, confirmations); scrolling layouts (`TransformingLazyColumn` + `ScreenScaffold`) for lists/threads. Design for 192dp first, add content above 225dp; margins/padding in **percentages**; test all font sizes and bold text.
- **Style:** black background (battery); Wear color roles tuned for dark low-light and light daylight themes, including `primaryDim`/`tertiaryDim`; keep `on*` pairings; type adds **Arc** (curved titles) and **Numeral** styles; expressive springs and shape morphing on selection; haptics strong for key actions (payment), subtle for precision (list scroll), synced with motion and sound; always-on displays: minimize lit pixels.

## XR (Android XR, Jetpack XR SDK; Compose `androidx.xr.compose.material3`)

- **Spaces:** *home space* runs apps side by side as 2D panels (use regular M3 components on the panel plane); *full space* enables spatial panels, orbiters, spatial elevation and 3D models.
- **Spatial panels:** default 1024×720dp at 1.75m, 32dp corners, max 2560×1800dp; vertical center 5° below eye level; primary content in the central 41° of the field of view; depth range 0.75–5m. Group panels flat (compare), curved (immersive dashboards/media) or arbitrary (multitasking). World-lock in passthrough; never head-lock, use lazy follow.
- **Orbiters:** navigation rail, navigation bar, app bar and toolbar become orbiters. Offset 20dp from the panel (global actions) or inset/overlap max 12dp (panel-local actions); never wider/taller than adjacent panels; stay in the field of view. App bar orbiter: top center, global context, usually one. Nav bar orbiter: bottom center, never at the panel top. Nav rail orbiter: leading/trailing edge, global only, never between panels; FAB contained or spatialized (own orbiter, 20dp away). Toolbar orbiter: local context by default, bottom center of its panel, expands within panel bounds beyond 5 items.
- **Color/elevation:** depth replaces shadows; elevated orbiters use `surfaceContainer`/`High`/`Highest` (or `tertiaryContainer`); dialogs use `surfaceContainerHigh`/`Highest` and must be the highest surface, with a scrim left at app depth. Standard surface roles dim automatically against bright passthrough.
- **Dialogs:** basic dialogs only (no full-screen); spatial dialogs rise to the highest resting level, scale uniformly + fade; centered in view (lazy follow if head-tracked).
- **Motion comfort:** standard easing + long durations, stable horizon, teleport/instant jumps instead of continuous travel, vignette during motion.
- **Input & a11y:** hands (direct touch, ray + pinch), eyes (gaze = hover, dwell), voice, keyboard/mouse, 6DoF controllers; one-handed essentials, no two-handed requirements, seated/standing/reclined, recenter and pull UI closer. Targets **56×56dp** with ≥48dp visual and 4dp offset; body text ≥14dp; feedback via hover/focus states, spatial elevation, spatial audio, optional controller haptics. Works with TalkBack, captions, dwell, magnification.
