---
name: m3-interaction
description: Material 3 interaction for native Android (Jetpack Compose and XML Views/MDC). Use when styling interaction states (hover, focus, pressed, dragged, disabled, selected), building state layers or ripples for custom components, implementing gestures, selection mode, or mouse, trackpad, stylus and keyboard support.
---

# M3 interaction

## States

Six states: **enabled, disabled, hover, focused, pressed, dragged** (plus selected/activated, which combine with them). Show each with two cues (e.g. state layer + elevation/outline) so it's perceivable without color alone. Only one hover, one focus, one press, one drag at a time per layout.

### State layers

A **state layer** is a translucent overlay between container and content, colored with the **content color** (the `on*` role of the container, or the icon/label color), at a fixed opacity:

| State | Opacity | Notes |
|---|---|---|
| Hover | 8% | Low emphasis; fades in/out |
| Focus | 10% | Plus a keyboard **focus ring** (3dp `secondary` indicator, offset 2dp, from tokens `FocusIndicatorColor = Secondary`) |
| Pressed | 10% | Ripple; may add elevation (+1 level) |
| Dragged | 16% | Low emphasis; usually adds elevation (level 4–5) |
| Disabled | content 38%, container 10–12% of `onSurface` | No state layers, can't be focused/pressed/dragged |

Examples: container `secondaryContainer`, content `onSecondaryContainer` → layer `onSecondaryContainer`; container `surface`, content `primary` → layer `primary`. The state layer is 40dp inside a 48dp target for small controls (checkbox, radio, icon button); applied circularly or to the whole component.

### Which components get which state

| State | Inherited by | Never on |
|---|---|---|
| Disabled | Buttons, cards, checkbox, chips, list items, radio, switch, text fields, icon/segmented buttons | App bars, badges, dialogs, **FABs** (hide the FAB instead), menus, nav bar/drawer/rail, sheets, tabs, tooltips |
| Hover / focus / pressed | Buttons, cards, checkbox, chips, pickers, list items, slider, switch, text fields, FAB, icon buttons | Containers like app bars, dialogs, sheets, nav containers: the actionable children get the state, not the container |
| Dragged | Cards, chips, list items, sliders | Buttons, app bars, dialogs, menus, navigation |

Disabled content doesn't need to meet contrast requirements.

## Implementation

**Compose.** Material components handle all of this. For custom components:
```kotlin
val interaction = remember { MutableInteractionSource() }
Box(
    Modifier
        .clip(shape)
        .background(container)
        .clickable(interactionSource = interaction, indication = ripple(color = contentColor), enabled = enabled, role = Role.Button, onClick = onClick)
        .focusable(interactionSource = interaction)
        .hoverable(interaction)
        .pointerHoverIcon(PointerIcon.Hand)            // links/clickable images
)
val pressed by interaction.collectIsPressedAsState()   // drive elevation/shape morph with MaterialTheme.motionScheme
val focused by interaction.collectIsFocusedAsState()   // draw focus ring with Modifier.border when focused
```
`ripple()` reads `LocalRippleConfiguration`; state-layer alphas come from `RippleDefaults`. Disabled: `contentColor.copy(alpha = 0.38f)`, container `onSurface.copy(alpha = 0.12f)`. Dragging: `Modifier.draggable`/`detectDragGesturesAfterLongPress` + elevation 8–12dp.

**Views.** `Widget.Material3.*` styles ship ripples (`app:rippleColor` = content color state list), state-list elevation (`android:stateListAnimator`) and focus. Custom views: background `RippleDrawable(ColorStateList, content, mask)` with ripple color from `MaterialColors.getColor(view, R.attr.colorOnSurface)` and per-state alpha via a `<selector>` color using `android:alpha="0.10"` for `state_pressed`/`state_focused`, `0.08` for `state_hovered`; `MaterialCardView.setDragged(true)` for cards; `android:enabled="false"` + `@color/m3_*_disabled` style selectors. Keep `android:focusable="true"`, `android:defaultFocusHighlightEnabled` on API 26+ for keyboard focus visibility.

## Gestures

Tap · double tap (zoom) · long press (select, more options) · scroll/pan · swipe (peers, reveal list actions) · drag · long-press + drag (pick up & move) · pinch (scale, open full screen) · compound (pan + pinch on maps) · **predictive back** (sheets, nav bar/rail, search, side sheet; see `m3-motion`). UI responds in real time: content tracks the finger; never wait for gesture end to give feedback. Provide a visible, accessible alternative for every gesture-only action (menu item, button, accessibility action: Compose `Modifier.semantics { customActions = … }`, Views `ViewCompat.addAccessibilityAction`).

## Selection

- Indicators: check icon, checkbox, surface color change, or combinations (cards, chips, lists, menus, segmented buttons, pickers). Navigation components (bar, rail, drawer, tabs) use an **active indicator** and allow exactly one selected item.
- Touch: long-press (or tap avatar/leading element) enters **selection mode**; further taps toggle; exit by deselecting all or via the contextual top app bar/toolbar action. Long-press + drag selects batches, unless long-press-drag already moves items.
- Pointer: when selection is the primary task, checkboxes always visible; otherwise reveal a checkbox on hover and for all items once one is selected.
- Announce selection state (Compose `Modifier.selectable/toggleable` or `semantics { selected = … }`; Views `isChecked`/`isSelected` + `CheckableImageButton`/`MaterialCardView.isCheckable`).

## External inputs (mouse, trackpad, stylus, keyboard)

| Input | Expected behavior | Compose | Views |
|---|---|---|---|
| Mouse move | Visible cursor; hover states | automatic + `hoverable` | automatic; `onHoverEvent` |
| Primary click | Same feedback as touch (ripple) | `clickable` | `OnClickListener` |
| Secondary click | Context menu | `Modifier.pointerInput { awaitPointerEventScope { … isSecondaryPressed } }` or `ContextMenuArea` | `registerForContextMenu`, `View.setOnContextClickListener` |
| Hover on links / text / resize edges | Hand / I-beam / resize cursor; tooltips on hover | `pointerHoverIcon(PointerIcon.Hand/Text)` | `PointerIcon.getSystemIcon(ctx, TYPE_HAND)` |
| Wheel / two-finger drag | Scroll only the pane under the cursor; horizontal scroll for carousels | automatic in `LazyRow`/`Pager` | automatic in RecyclerView |
| Pinch (trackpad) | Zoom | `transformable` | `ScaleGestureDetector` |
| Text drag | Mouse drag **selects**, touch drag **scrolls**; mouse shows I-beam + right-click menu, touch shows handles | `SelectionContainer` | `textIsSelectable` |
| Physical keyboard | Hide IME when attached; Tab order left→right, top→bottom with visible focus ring; Enter sends/submits; Space plays/pauses media; Esc dismisses modals, clears focus/selection (never typed text) | `Modifier.onPreviewKeyEvent`, `focusProperties { next = … }`, `FocusRequester` | `android:nextFocusForward`, `onKeyDown`, `KeyboardShortcutGroup` via `onProvideKeyboardShortcuts` |
| Stylus | No cursor unless it shows tool size; handwriting in text fields | `Modifier.stylusHoverIcon`, `handwritingDetector` | `setAutoHandwritingEnabled` |

Use 40dp targets / 20dp icons only where pointer input is primary (desktop, see `m3-layout`).
