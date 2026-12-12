---
name: m3-accessibility
description: Material 3 accessibility and usability for native Android (Jetpack Compose and XML Views/MDC). Use when labeling icons/images for TalkBack, setting roles, headings, focus order or keyboard traversal, sizing touch targets, checking contrast, adding keyboard shortcuts, or reviewing a screen for accessibility or visual hierarchy.
---

# M3 accessibility & usability

Accessibility makes a UI perceivable, operable, understandable and robust for people with disabilities and assistive tech (TalkBack, Switch Access, keyboard/D-pad, braille, voice). Usability makes it intuitive for everyone. Material components ship accessible defaults: **use standard components first**; custom ones need extra semantics and testing.

## Review a screen

Work through each step; a step is done when every element on the screen passes it.

1. **Labels.** Label every element whose meaning isn't in visible text: icon-only buttons, interactive images, progress/error cues, status icons, meaningful images. Describe *purpose*, not appearance ("Voice search", not "Microphone"). Never put the role in the label ("Save button" reads "Save button button"). Disambiguate generic text ("Learn more", repeated "Save"). Hide decorative visuals. Visible-text buttons need no extra label.
2. **Roles & state.** Every interactive element exposes its role (button, switch, checkbox, tab, slider…) and its state (checked, selected, expanded, disabled).
3. **Structure.** Reading order follows logical hierarchy (top→bottom, start→end). Mark section titles as headings by content hierarchy, not visual size. Group a compound item (list row, card) into one focusable node with merged description when it acts as a unit.
4. **Focus & keys.** Keep default traversal unless a pattern needs tailoring. Define initial focus per screen and for dialogs/complex cards; when a dialog closes, return focus to its trigger. Tab/Shift+Tab moves between elements; arrows move within a component; Enter/Space activates. Collapse a dense group into one tab stop with arrow traversal inside. Focus is always visible (see `m3-interaction`).
5. **Targets.** Touch targets ≥ **48×48dp** (≈9mm) even when the visual is smaller (24dp icon, 40dp icon button); pointer targets ≥ 44dp; ≥ 8dp between targets.
6. **Contrast.** Text ≥ 4.5:1; large text (18pt regular / 14pt bold) and meaningful graphics ≥ 3:1. Clustered elements (button groups, chips) need container ≥ 3:1 against background; standalone prominent ones (FAB) are exempt. Disabled states are exempt. Never rely on color alone. Correct color-role pairs meet this by default (see `m3-color`); support the system contrast setting.
7. **Text scaling & motion.** Use `sp`, let text wrap/grow to 200% without clipping (see `m3-typography`); respect reduced-motion / animator-scale off (see `m3-motion`).
8. **Shortcuts.** Custom keyboard shortcuts use ≥2 keys and are listed in help (and in the system shortcut helper via `Activity.onProvideKeyboardShortcuts`). A single-key shortcut must be remappable, or active only while its component is focused, or disableable.

## Compose

```kotlin
// Icon-only action: label on the clickable, icon itself unlabeled
IconButton(onClick = onSearch) { Icon(Icons.Rounded.Mic, contentDescription = "Voice search") }
Image(painter, contentDescription = null)                 // decorative
Text("Settings", Modifier.semantics { heading() })
Row(Modifier.toggleable(value = on, onValueChange = onToggle, role = Role.Switch)) {   // whole row = one node
    Text("Wi-Fi"); Switch(checked = on, onCheckedChange = null)
}
Card(Modifier.semantics(mergeDescendants = true) {}) { … }
Modifier.clickable(onClickLabel = "Open details", role = Role.Button) { … }
Modifier.semantics {
    stateDescription = if (expanded) "Expanded" else "Collapsed"
    customActions = listOf(CustomAccessibilityAction("Archive") { archive(); true })  // replaces swipe gestures
    liveRegion = LiveRegionMode.Polite                    // announce changes (errors, counters)
    traversalIndex = 1f                                   // with isTraversalGroup = true on parent
}
Modifier.focusRequester(req).onPreviewKeyEvent { … }      // initial focus: LaunchedEffect(Unit) { req.requestFocus() }
Modifier.minimumInteractiveComponentSize()                // 48dp target for custom controls
```

Material components already apply `minimumInteractiveComponentSize`; don't disable it via `LocalMinimumInteractiveComponentSize` except for justified dense desktop UIs. Handle shortcuts with `Modifier.onKeyEvent` (`isCtrlPressed`, `key == Key.Z`).

## Views

```xml
<ImageButton android:contentDescription="@string/voice_search" android:minWidth="48dp" android:minHeight="48dp" … />
<ImageView android:importantForAccessibility="no" … />          <!-- decorative -->
<TextView android:accessibilityHeading="true" … />
<LinearLayout android:focusable="true" android:screenReaderFocusable="true" …>  <!-- group row -->
<View android:accessibilityTraversalAfter="@id/title" android:nextFocusDownId="@id/next" … />
<TextView android:accessibilityLiveRegion="polite" … />
```

```kotlin
ViewCompat.setStateDescription(view, getString(R.string.expanded))
ViewCompat.addAccessibilityAction(row, getString(R.string.archive)) { _, _ -> archive(); true }
ViewCompat.replaceAccessibilityAction(view, ACTION_CLICK, getString(R.string.open_details), null)
ViewCompat.setAccessibilityPaneTitle(sheet, getString(R.string.filters))   // announce pane changes
```

MDC components (MaterialButton, Chip, Slider…) set roles and 48dp touch targets (`app:ensureMinTouchTargetSize`, `minTouchTargetSize`) already.

## Verify

- Turn on TalkBack and complete the primary journey eyes-free; repeat with a keyboard only and with Switch Access.
- Run Accessibility Scanner; in tests use Compose `onNodeWithContentDescription`/`assertHasClickAction` and Espresso `AccessibilityChecks.enable()`.
- Set font size and display size to max; set "Remove animations" on.

## Usability (M3 Expressive)

Aim for efficiency, few errors, learnability, memorability, satisfaction. Rank goals primary/secondary/tertiary; give the primary goal the strongest emphasis — largest element, strongest color (`primary` container), prominent position — and one primary task per screen with empty space around it. Build hierarchy with color, size, containment/grouping, type, then add shape, shape morph and motion for key moments only; stacking many expressive tactics distracts. Test with diverse users early and often; involve overlooked communities (co-design).
