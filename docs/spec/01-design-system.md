# 01 — Design system (M3 Expressive)

Module: `:core:designsystem`, package `dev.eightsix.opencode.core.designsystem`.
Skills to load: `material-expressive-skill`.

## 1. Theme root

```kotlin
@Composable
fun OpenCodeTheme(
    themeMode: ThemeMode = ThemeMode.System,          // System | Light | Dark
    colorSource: ColorSource = ColorSource.Dynamic,   // Dynamic | Brand | Seed(argb)
    contrast: ContrastLevel = ContrastLevel.Standard, // Standard | Medium | High
    pureBlack: Boolean = false,                       // AMOLED: dark surfaces → #000
    motion: MotionPreference = MotionPreference.Expressive, // Expressive | Standard | Reduced
    content: @Composable () -> Unit,
)
```

- Uses `MaterialExpressiveTheme(colorScheme, motionScheme, shapes = OcShapes, typography = OcTypography)`.
- Provides `LocalOcSpacing`, `LocalReduceMotion` (core/designsystem `theme/OcMotion.kt`; true when
  `Motion = Reduced` or the system `ANIMATOR_DURATION_SCALE == 0`, observed live), `LocalOcSizes`,
  `LocalDrawerController`, `LocalOcCodeColors` (syntax + diff palette), `LocalOcHaptics`.
- Preferences come from `AppearanceRepository` (DataStore), see 08 §2. `MainActivity` collects
  them before `setContent` returns its first frame (splash keeps until loaded, max 300 ms).
- Edge-to-edge always on (`enableEdgeToEdge()`), system bar icon contrast follows `isDark`.

## 2. Color

- **Dynamic** (default, API 31+): `dynamicLight/DarkColorScheme(context)`. Below 31 falls back to Brand.
- **Brand**: generated with Material Theme Builder from seed **`#4F46E5`** (indigo), scheme
  variant **TonalSpot**, stored as `OcBrandLight/Dark/…MediumContrast/…HighContrast` in
  `theme/BrandColors.kt` (all 49 roles, generated file; do not hand-edit).
- **Seed(argb)**: user picks one of 8 swatches (08 §2) → `rememberDynamicColorScheme(seed, isDark, style = PaletteStyle.Expressive)` via `com.materialkolor:material-kolor` (add to catalog).
- **Contrast**: on API 34+ read `UiModeManager.contrast`; user override wins.
- **Pure black**: copy scheme with `surface`, `background`, `surfaceContainerLowest..Highest`
  darkened: lowest = #000000, low = #0A0A0A, container = #121212, high = #1A1A1A, highest = #222222.
- **Semantic extras** (`OcExtendedColors`, harmonized to primary with `MaterialColors.harmonize`):
  `success` (#2E7D32 base), `onSuccess`, `successContainer`, `onSuccessContainer`;
  `warning` (#B26A00), …; `diffAdded` (container green), `diffRemoved` (container red),
  `diffAddedEmphasis`, `diffRemovedEmphasis`, `diffGutter`; `agentColor(Agent.Color)` maps the
  server's agent color names to harmonized tones.
- **Role usage rules** (enforced in review):
  - Screen background: `surface`; grouped lists: `surfaceContainerLow` cards on `surface`.
  - User message bubble: `primaryContainer`/`onPrimaryContainer`. Assistant text: no container.
  - Tool rows: `surfaceContainer`; failed tool: `errorContainer` 12% overlay + `error` icon.
  - Permission request dock: `tertiaryContainer`; form/question dock: `secondaryContainer`.
  - Working indicator: `primary`. Destructive: `error`. Never use raw `Color(...)` in features.

## 3. Typography

- Brand/UI family: **Google Sans Flex** (downloadable via `ui-text-google-fonts`, fallback
  Roboto Flex → Roboto). Code family: **JetBrains Mono** (bundled `res/font/jetbrains_mono_*.ttf`,
  OFL licence in `assets/licenses/`).
- `OcTypography` = M3 baseline scale with brand family + all 15 emphasized styles.
- Usage map:

| Use | Style |
| --- | --- |
| Large top app bar title (Home, Settings) | `displaySmallEmphasized` collapsed→ `titleLargeEmphasized` (handled by `LargeFlexibleTopAppBar`) |
| Session title (top bar) | `titleMediumEmphasized`, 1 line, ellipsis end |
| Section headers in lists | `labelLargeEmphasized`, `primary` |
| Assistant markdown body | `bodyLarge` (line height 24sp) |
| User bubble text | `bodyLarge` |
| Tool row title | `labelLarge` ; tool row subtitle `bodySmall` `onSurfaceVariant` |
| Code blocks, diffs, terminal | `OcCode.body` = JetBrains Mono 13sp/20sp; small = 12sp/18sp |
| Numbers (tokens, cost, counts) | any style + `fontFeatureSettings = "tnum"` |
| Empty state title | `headlineSmallEmphasized`; body `bodyMedium` |
| Hero (onboarding) | `displayMediumEmphasized` |

- Markdown headings: h1 `titleLargeEmphasized`, h2 `titleMediumEmphasized`, h3 `titleSmallEmphasized`, h4–h6 `labelLargeEmphasized`.
- Respect font scale up to 200%: no fixed heights on text containers; use `heightIn(min=)`.

## 4. Shape

`OcShapes = Shapes(extraSmall=4, small=8, medium=12, large=16, extraLarge=28)` dp, plus
`largeIncreased=20`, `extraLargeIncreased=32`, `extraExtraLarge=48` (Expressive scale).

| Element | Shape |
| --- | --- |
| User bubble | 24dp all corners except bottom-end 6dp (sender tail side) |
| Tool row / card | `large` (16dp); grouped consecutive tool rows: segmented list (outer 16, inner 4) |
| Code block | `medium` (12dp) |
| Composer surface | `extraLargeIncreased` (32dp) top corners when docked; 28dp all corners when floating (expanded windows) |
| Bottom sheets | `extraLarge` top corners |
| Request docks | `extraLarge` |
| Avatar: project icon | `MaterialShapes.Cookie9Sided` (fallback letter tile) |
| Avatar: agent | `MaterialShapes.Clover4Leaf` tinted `agentColor` |
| Working indicator | `LoadingIndicator` (shape-morphing polygons: default sequence) |
| Send button | `MaterialShapes.Cookie4Sided` ↔ `Circle` morph on press (see §5.4) |
| Goal badge | `MaterialShapes.Sunny`; reached → morph to `VerySunny` + confetti-free scale 1→1.15→1 |
| Selected nav item indicator | component default (pill) |

## 5. Motion

### 5.1 Scheme
`MotionScheme.expressive()` by default. Settings › Appearance › Motion: *Expressive* | *Standard*
(`MotionScheme.standard()`) | *Reduced*. Reduced also auto-activates when
`Settings.Global.ANIMATOR_DURATION_SCALE == 0f` (observe via `ContentObserver`).
`LocalReduceMotion.current == true` ⇒ `MotionScheme.standard()` and replace slides/scales/morphs
with fades using `fastEffectsSpec()`, drop shape morphs, stop decorative loops (working orb shows
static shape).

### 5.2 Tokens (copy from skill; do not invent springs)
| Token | Expressive (damping/stiffness) | Use in app |
| --- | --- | --- |
| fastSpatial | 0.6 / 800 | button press scale, send morph, chip select, toggle thumbs |
| defaultSpatial | 0.8 / 380 | sheets, docks expand/collapse, composer height, panels |
| slowSpatial | 0.8 / 200 | container transforms (session row → session), hero onboarding |
| fastEffects | 1.0 / 3800 | ripples/state layers, icon swaps |
| defaultEffects | 1.0 / 1600 | color changes (status), fades of rows |
| slowEffects | 1.0 / 800 | screen-level fades, skeleton → content |

Screen transitions use **easing/duration** (not springs): forward/back = platform default via
Nav3 `NavDisplay` transitionSpec = `slideInHorizontally(initialOffsetX = { it / 10 }) +
fadeIn(tween(300, easing = EmphasizedDecelerate))` / pop mirrors; top-level = fade-through
(`fadeIn(tween(210, 90)) togetherWith fadeOut(tween(90))`).

### 5.3 Named motions (implement in `motion/OcMotions.kt`; each has a `@Preview` playground in the debug "Motion lab", 08 §22)
| ID | Trigger | Spec |
| --- | --- | --- |
| M1 SessionOpen | tap session row | `SharedTransitionLayout` container transform: row card → session screen background (`sharedBounds`, `slowSpatial`, `resizeMode = RemeasureToBounds`), title text `sharedElement`. Back (incl. predictive) reverses. |
| M2 Send | send tapped | Send button: scale 1→0.85→1 (`fastSpatial`) + Cookie4Sided→Circle morph; composer text collapses to height of 1 line (`defaultSpatial`); new user bubble enters with `slideInVertically { it/3 } + fadeIn` (`defaultSpatial`/`defaultEffects`), anchored bottom; list stays pinned to bottom. Haptic `CONFIRM`. |
| M3 Streaming text | text.delta | Append text; new characters fade in per **word chunk** over 120 ms (`defaultEffects`), no layout jump: the row grows with `animateContentSize(defaultSpatial)` throttled to 1 layout per frame. Reduced: no fade. |
| M4 Working | execution.started → ended | Header shows `LoadingIndicator` (contained, 24dp) morphing; composer send button turns into Stop button (icon cross-fade `fastEffects`, container color `errorContainer` via `defaultEffects`). On end: indicator shrinks out (`scaleOut + fadeOut`, `fastSpatial`). |
| M5 Request arrives | permission.asked / form.created | Dock slides up from composer top edge (`slideInVertically { it }`, `defaultSpatial`) with tertiary container; composer dims to 38% alpha and is not focusable; haptic `GESTURE_START` (API 30+) / `LONG_PRESS` fallback. |
| M6 Request answered | reply sent | Dock content cross-fades to "Allowed once"/"Rejected" chip for 600 ms then collapses (`defaultSpatial`), composer un-dims. |
| M7 Tool row expand | tap tool row | `AnimatedContent` with `SizeTransform(clip=false)` (`defaultSpatial`), chevron rotates 0→180 (`fastSpatial`). |
| M8 New messages pill | scrolled up + new content | Pill enters from bottom above composer (`slideInVertically + fadeIn`, `fastSpatial`), shows count with `AnimatedContent` rolling digits (slide up). |
| M9 Panel open | panel trigger | Compact: `ModalBottomSheet` default motion. Medium/Expanded: supporting pane via `ThreePaneScaffold` default pane motion (`defaultSpatial`). |
| M10 FAB menu | Home FAB | `FloatingActionButtonMenu` default expressive motion; FAB icon `+` rotates 45° to `×`. |
| M11 Pull to refresh | lists | `PullToRefreshBox` with `LoadingIndicator` (expressive indicator). |
| M12 Goal reached | goal.status → complete | Sunny→VerySunny morph + rotation 0→30° (`slowSpatial`), success container tint (`defaultEffects`), haptic `CONFIRM`. |
| M13 Connection state | connection changes | Top status chip morphs width (`animateContentSize(fastSpatial)`) and color (`defaultEffects`); offline banner slides from top. |
| M14 List item enter/exit | lists | `Modifier.animateItem(fadeInSpec = defaultEffects, placementSpec = defaultSpatial, fadeOutSpec = fastEffects)` on all LazyColumn items with stable keys. |
| M15 Skeleton | initial load | Shimmer-free skeleton: `surfaceContainerHigh` blocks with alpha pulse 0.6↔1.0 (`slowEffects`, infinite), replaced via `Crossfade(slowEffects)`. Reduced: static. |

### 5.4 Press feedback
All custom clickables use `Modifier.ocPressScale()` = scale to 0.96 while pressed (`fastSpatial`),
plus default ripple. Buttons/FABs use component built-in shape morph (Expressive buttons morph
corners on press — keep defaults).

### 5.5 Predictive back
Every back-dismissable surface supports it: Nav3 scenes (built-in), `ModalBottomSheet`
(built-in), search view (built-in), docks/panels (custom `PredictiveBackHandler`: scale
1→0.9 and translate toward the edge by progress × 24dp, commit collapses).

## 6. Elevation
Tonal surfaces only; shadows only on FAB, floating toolbar, floating composer (expanded), menus
(component defaults). Scrims: component defaults. Top app bars use `scrolledContainerColor`
(`surfaceContainer`) on scroll.

## 7. Icons
Material Symbols **Rounded**, weight 400, grade 0, optical size 24, unfilled; filled variant for
selected nav items. Stored as vector drawables `ic_<name>_24.xml` / `ic_<name>_fill_24.xml` in
`:core:designsystem/res/drawable`, generated by `scripts/fetch-symbols.py` from
`scripts/symbols.txt` (one name per line). Exposed via `object OcIcons { val Add = R.drawable.ic_add_24 … }`.
Initial set (symbols.txt): add, arrow_back, arrow_upward, stop, close, check, done_all, more_vert,
search, settings, folder, folder_open, description, code, terminal, difference, history, undo,
redo, fork_right, call_split, account_tree, commit, merge, sync, cloud, cloud_off, wifi_off, lan,
qr_code_scanner, link, content_copy, share, download, upload, attach_file, image, mic, mic_off,
graphic_eq, smart_toy, psychology, build, extension, hub, key, lock, lock_open, visibility,
visibility_off, edit, delete, archive, unarchive, inventory_2, push_pin, keep, notifications,
notifications_off, schedule, bolt, auto_awesome, flag, target, pause, play_arrow, replay,
open_in_new, expand_more, expand_less, chevron_right, filter_list, sort, tune, info, warning,
error, help, language, dns, computer, devices, palette, dark_mode, light_mode, contrast,
format_size, translate, speed, data_usage, payments, receipt_long, bug_report, science, apps,
widgets, home, chat, forum, send, keyboard, keyboard_hide, wrap_text, find_in_page, travel_explore,
public, policy, shield, vpn_key, password, badge, person, group, terminal, task_alt, cancel,
pending, hourglass_top, timer, event_repeat, alarm, compress, summarize, account_circle.

Agent/tool icon mapping (in `ToolIcons.kt`): `bash`/shell → terminal; `read` → description;
`write`/`edit`/`patch` → edit; `glob`/`grep`/`list` → find_in_page; `webfetch` → public;
`websearch` → travel_explore; `task`/subagent → smart_toy; `todowrite`/`todoread` → task_alt;
`skill` → auto_awesome; MCP tool (`<server>_<tool>`) → hub; unknown → build.

## 8. Spacing, layout tokens, haptics
- `OcDimens` (`:core:designsystem`, the only sizes screens use): xs 4, s 8, m 12, l 16, xl 24, xxl 32,
  seam 2 (gap between rows of one group), row 56 (min row height), icon 24, iconSmall 18 (dp).
- Density (Mihon / Android 16 settings): setting rows have a plain 24dp `onSurfaceVariant` icon (no tonal
  badge), title `bodyLarge`, subtitle `bodyMedium` `onSurfaceVariant`; group titles `labelLarge` `primary`;
  single-choice settings are a row showing the current value that expands into tinted choice cards
  inline (`OcChoiceDropdown` + `OcChoiceCards`), not a separate dialog.
- Screen horizontal margin: compact 16, medium 24, expanded 24 (pane padding 24, pane gap 24).
- Transcript max line length: content width capped at 720dp, centered on wide panes.
- One density for every list. `OcSizes` (`OcDimens.sizes`, from `LocalOcSizes`) is chosen by the user in
  Settings → Appearance → Density (08 §2):

  | Density | rowMin | rowPadV | rowPadH | iconGap | sectionTop |
  | --- | --- | --- | --- | --- | --- |
  | Compact | 48 | 6 | 16 | 16 | 16 |
  | Comfortable (default) | 56 | 10 | 16 | 16 | 20 |
  | Spacious | 64 | 14 | 20 | 20 | 24 |

  Drawer items use the same scale: `OcSizes.drawerItem` = Compact 40 / Comfortable 48 / Spacious 56 dp.

- Every list row is `OcRow` (`:core:ui`): min height `rowMin`, side padding `rowPadH`, vertical padding
  `rowPadV` around the text only (a 48dp trailing switch or button does not make the row taller).
  Lists are Mihon-style groups: one `surfaceContainer` card per row, `groupedShape` corners, `seam` gap,
  `OcGroupTitle` (`labelLarge` `primary`, aligned with the row text) `sectionTop` above each group.
  Used by Settings, Servers, Home sessions, project picker, Server settings, MCP, Integrations.
  No `ListItem` and no fixed row heights in screens.
- Edge-to-edge insets and truncation: every scrolling screen keeps its content above the navigation bar
  (`Scaffold` padding or explicit `navigationBarsPadding`; scroll `contentPadding` includes the inset plus
  FAB/sheet clearance) and text-entry screens add `imePadding`. `OcModalSheet` respects only top/horizontal
  safe drawing, so every sheet body applies `navigationBarsPadding()` (once) and sheets with fields add
  `imePadding()`; scrollable sheet bodies keep the header fixed. Dynamic labels truncate instead of overflowing: paths use
  `MiddleEllipsis` in mono (project picker, file tree/preview, session info facts, tool rows), names and
  commands use end ellipsis (`OcRow(titleMaxLines = …)`, `maxLines = 1`); row supporting lines that carry a
  path/command pass `supportingMaxLines = 1` (`OcRow`/`OcSettingRow`, end ellipsis).
- Haptics via `OcHaptics` (wraps `View.performHapticFeedback` constants): `confirm` (CONFIRM),
  `reject` (REJECT), `tick` (CLOCK_TICK on scrubbing), `toggle` (TOGGLE_ON/OFF), `gestureStart`,
  `longPress`. Rules: answer user presses only; no haptic on navigation; one per action.

## 9. `Oc*` component catalog
Each lives in `components/`, has a `@Preview` (light, dark, font 2.0, RTL) and a screenshot test
(11 §2.4). Built on M3 components; never re-implement M3 primitives.

| Component | Built on | Spec |
| --- | --- | --- |
| `OcTopBar` | `TopAppBar` / `MediumFlexibleTopAppBar` / `LargeFlexibleTopAppBar` | variants Standard/MediumFlexible/LargeFlexible; params: title slot, subtitle?, navigationIcon slot, actions slot, scrollBehavior. Subtitle uses `titleSmall`/`onSurfaceVariant`. |
| `OcRow` / `OcSettingRow` | Row + optional leading/trailing | the row used by every list: title, supporting, leading icon/badge/avatar, trailing control, `titleColor`/`titleFont` for status rows, `titleMaxLines` and `supportingMaxLines` end-ellipsized; density tokens (01 §8). `ListItem` is banned outside core/ui. |
| `OcButton` | `Button` (tonal/filled/outlined) | every action button; no `TextButton` ghost buttons (banned by `scripts/audit.sh`). Icon actions use tonal `IconButton` containers. |
| `OcChoiceCards` / `OcChoiceCardsMultiple` / `OcChoiceRow` / `OcChoiceDropdown` | `Surface` + `selectable`/`toggleable` | one connected group (2dp seam, `groupedShape`): unselected `surfaceContainerHigh`, selected `secondaryContainer`, leading radio/checkbox indicator, no outline; `(Recommended)` suffix rendered as a tonal pill badge; `OcChoiceRow` adds a row with the same shape and indicator plus optional revealed content (custom answer); `OcChoiceDropdown` folds the cards open below the current-value row. |
| `OcSectionHeader` | `Text` | labelLargeEmphasized, primary, 16dp start, 8dp bottom, semantics heading |
| `OcEmptyState` | Column | 96dp `MaterialShapes.Cookie9Sided` container (primaryContainer) with 40dp icon, title, body, optional filled `OcButton` + `TextButton` actions |
| `OcErrorState` | Column | same layout with `errorContainer` shape `SoftBurst`; optional filled `OcButton` retry and text Details action |
| `OcSkeleton` | Box | §5.3 M15; variants: ListRow, Message, Paragraph(lines) |
| `OcStatusChip` | `AssistChip`-like `Surface` | states: Connected (success), Connecting (LoadingIndicator 16dp), Offline (error), Reconnecting; M13 |
| `OcAvatar` | Box + shape | kinds: Project(icon url/letter), Agent(color), Provider(icon), Model(provider icon); sizes 24/32/40/56 |
| `OcCodeBlock` | `SelectionContainer` + horizontal scroll | single mono style (`ocCodeStyle()`/`ocMonoFamily()`), syntax highlight (10 §8), optional line-number gutter, header with language label and copy action, optional `collapseAfter` with "Show all", `maxHeight` and `wrapToggle`. Used by markdown code blocks, file viewer, tool cards. |
| `OcDiffView` | unified diff view | single mono style, old/new gutter, added/removed tints, header with file label, scrolls both ways; used by ChangesSheet and tool diffs. |
| `OcMarkdown` | custom renderer (10 §8) | CommonMark + GFM tables (full width, weighted columns, side scroll only below 80dp per column), task lists, strikethrough, autolinks; headings expose `heading()` semantics; code → OcCodeBlock; https links open directly, other schemes confirm via OcConfirmDialog; images via Coil; math (KaTeX-subset via `jlatexmath`), mermaid shown as code with "Render" action (WebView, offline bundle) |
| `OcToolRow` | `Surface` + `AnimatedContent` | 06 §3.5 |
| `OcRequestDock` | `Surface` | 06 §5 |
| `OcComposer` | custom | 06 §4 |
| `OcModelChip` / `OcAgentChip` | `Button` (tonal, small) | 06 §4.4; connected 36dp pair in the composer with `ButtonGroupDefaults.connectedLeadingButtonShape` / `connectedTrailingButtonShape` |
| `OcSearchField` | `TextField` (borderless tonal) | `surfaceContainerHigh` pill (`CircleShape`), leading search icon, placeholder, trailing clear with content description; used by Home, Files, Model sheet. `SearchBar` is banned by audit. |
| `OcConfirmDialog` | `AlertDialog` | title (nullable), body text or custom `content` slot, `confirmEnabled`, `dismissLabel`, destructive confirm (`error` colors), dismiss; confirm/dismiss labels nullable to show one button. The only AlertDialog allowed outside core/ui (banned by `scripts/audit.sh`). |
| `OcModalSheet` | `ModalBottomSheet` | the one bottom sheet: max 78% screen height, max width 640dp, `skipPartiallyExpanded`, `contentWindowInsets` = top/horizontal safe drawing only so each body applies `navigationBarsPadding()`; sheets with fields add `imePadding()`. `ModalBottomSheet(` is banned outside core/ui. |
| `OcSnackbarHost` | `SnackbarHost` | app-scaffold snackbar host with optional action label; Undo pattern (unarchive shows "Session unarchived" + Undo → re-archive). |
| `OcDrawerHeader` / `OcDrawerSection` / `OcDrawerItem` | `ModalDrawerSheet` / `PermanentDrawerSheet` | navigation drawer content: header, section label, destination row with pill selection: unselected `surfaceContainer` over the drawer's `surfaceContainerLow`, selected `secondaryContainer`, icons 20dp `onSurfaceVariant`/`onSecondaryContainer`, labelLarge, uniform `OcSizes.drawerItem` height and 12dp row padding inside 12dp section insets; `LocalDrawerController` opens it from top-bar Menu. |
| `OcSplitButton` | `SplitButtonLayout` | used for Send (send / queue / steer) 06 §4.8 |
| `OcButtonGroup` / `OcToggleChip` | `ButtonGroup` / `FilterChip` (tonal) | single-select group (`OcButtonGroupOption`) with connected leading/middle/trailing shapes, 48dp minimum and radio role; `OcToggleChip` for one standalone toggle (terminal Ctrl). `ToggleButton(`, `SegmentedButton(`, `ButtonGroup(`, `FilterChip(` are banned outside core/ui. |
| `OcMenu` / `OcMenuGroup` / `OcMenuItem` / `OcMenuDivider` | `DropdownMenuPopup` + `DropdownMenuGroup` | expressive menu: 28dp `extraLarge` container, 12dp item shapes, selected-item `large` shape, destructive `error` tone, split groups. `DropdownMenu(` / `DropdownMenuPopup(` / `DropdownMenuItem(` / `SelectableDropdownMenuItem(` are banned outside core/ui. |
| `OcAnimatedVisibility` / `OcCollapsible` | `AnimatedVisibility` / custom | reduce-motion aware show/hide; `AnimatedVisibility(` is banned outside core/ui. |
| `OcPageHost` / `OcPageTransition` | `AnimatedContent` | in-screen page swaps (Settings pages, Files preview) and `NavDisplay` push/pop/predictive spec; use `OcPageHost` instead of a local `AnimatedContent` for page swaps. |
| `OcFloatingToolbar` | `HorizontalFloatingToolbar` | session actions on compact when composer collapsed (06 §2.4) |
| `OcProgress` | `LinearWavyProgressIndicator` / `CircularWavyProgressIndicator` | known progress (uploads, context usage ring) |
| `OcLoading` | `LoadingIndicator` / `ContainedLoadingIndicator` | < 5s indeterminate waits |
| `OcKeyValueRow` | Row | label (bodyMedium, onSurfaceVariant) / value (bodyMedium tnum, end), copy on long-press |
| `OcTokenRing` | `CircularWavyProgressIndicator` | context usage % with center label |
| `OcTerminalView` | custom Canvas | 07 §5 |

## 10. M3 Expressive rules (G-R1…G-R5, normative)

These rules apply to every screen, sheet and shared component. `scripts/audit.sh` enforces the bannable ones.

### G-R1 — Edge-to-edge insets
- The app is always edge-to-edge (`enableEdgeToEdge()`). Every scrolling screen keeps its content above the
  navigation bar: a `Scaffold`'s padding, or explicit `navigationBarsPadding()` with `contentWindowInsets =
  WindowInsets(0)`, and scroll `contentPadding` adds the inset plus FAB/sheet clearance (96dp extra for FAB lists).
- Text-entry screens and sheets with fields add `imePadding()` so the keyboard never covers the field or action.
  `OcModalSheet` keeps only top/horizontal safe drawing; every sheet body applies `navigationBarsPadding()` once.
- Scrolling sheet bodies keep the header fixed and scroll the content; pump-up docks (`FormDock`, `QuestionCard`)
  stay inside the composer's `imePadding`/navigation-bar clearance.

### G-R2 — Touch targets and expressive sizes
- Every interactive target is at least 48dp in both axes, even when the visual control is smaller: composer
  attach/send/agent/model 36dp, assistant footer icon buttons 32dp visual (48dp touch, 18dp icons), rows at
  least `OcSizes.rowMin`, icon actions 48dp, goal Pause/Resume 56dp `MediumContainerHeight`.
- No fixed text-container heights; text grows with font scale up to 200% without clipping. Shape morphs and
  press scale use the `MotionScheme` tokens (`fastSpatial`, `defaultSpatial`, `fastEffects`, `defaultEffects`).

### G-R3 — Tokens only, no M2 or hardcoded values in screens
- Screens read `MaterialTheme.colorScheme`, `MaterialTheme.shapes`, `MaterialTheme.typography`, `OcDimens` and
  `OcSizes`; mono text uses `ocMonoFamily()` / `ocCodeStyle()` / `ocTerminalStyle()`. No raw `Color(0x…)`,
  `RoundedCornerShape(n.dp)` or numeric `.sp` in `app/` or `feature/`: tokens live only in `:core:designsystem`
  and `:core:ui` (`ThemeTileLight/Dark`, `successColor`, `changeStatusColor`, `oc*` helpers).
- Use Material3 1.5 Expressive APIs through the shared wrappers: `MaterialExpressiveTheme` with `MotionScheme`,
  `ButtonGroup`, `ToggleButton`, `DropdownMenuPopup`/`DropdownMenuGroup`, `LoadingIndicator`, `MaterialShapes`.
  Material2/stock M3 primitives covered by an `Oc*` component are banned (see audit table below).
- Reduced motion (`LocalReduceMotion`) switches to fades/static shapes and the standard motion scheme; never
  animate a decorative loop or slide when reduced motion is on.

### G-R4 — Shared components and banned APIs
- Lists and groups: every row is `OcRow`/`OcSettingRow`; grouped lists use `groupedShape` with the 2dp `seam`
  and `surfaceContainer` cards (`surfaceContainerHigh` for picker/choice cards). Never `ListItem`, `Card` or fixed
  row heights. Buttons: `OcButton` (Filled/Tonal/Outlined) or `OcIconAction`; never `TextButton`, `Button`,
  `OutlinedButton`, `FilledTonalButton` directly. Menus: only `OcMenu`/`OcMenuGroup`/`OcMenuItem`/`OcMenuDivider`.
  Dialogs: only `OcConfirmDialog`. Top bars: only `OcTopBar` (plus `OcDrawerMenu` and tonal `RefreshButton`).
  Sheets: only `OcModalSheet`; drawers: `OcDrawerHeader`/`OcDrawerSection`/`OcDrawerItem`.
- Button groups and filters: exclusive choices use `OcButtonGroup` (connected `ToggleButton`s with radio role);
  a single on/off filter uses `OcToggleChip`; never `FilterChip`, `SegmentedButton`, `ToggleButton` or `ButtonGroup`
  directly. Search fields use `OcSearchField` (borderless tonal pill, leading search, trailing clear).
- Choice cards (`OcChoiceCards`, `OcChoiceCardsMultiple`, `OcChoiceRow`, `OcChoiceDropdown`): one connected
  `groupedShape` stack (2dp seam), unselected `surfaceContainerHigh`, selected `secondaryContainer` for both
  single and multi modes, leading radio/checkbox indicator, no outline; a `(Recommended)` suffix is parsed into a
  `tertiaryContainer` pill badge; `OcChoiceRow` adds a row with the same surface/indicator and optional revealed
  content (custom answer). Agent and model pickers use the same language (`ModelRow` uses `choiceCardBackground`).
- Search: `OcSearchField` on `surfaceContainerHigh`; never `SearchBar`. Icons: `OcIcons` only; never `Icons.*`.
  Text: every user-visible string is in `strings.xml` (module-prefixed names).
- Audit bans outside `:core:ui`: `TextButton(`, `ListItem(`, `TopAppBar(`, `AlertDialog(`, `Button(`,
  `OutlinedButton(`, `FilledTonalButton(`, `AnimatedVisibility(`, `FontFamily.Monospace`,
  `DropdownMenu(`, `DropdownMenuPopup(`, `DropdownMenuGroup(`, `DropdownMenuItem(`, `SelectableDropdownMenuItem(`,
  `FilterChip(`, `SegmentedButton(`, `ToggleButton(`, `ButtonGroup(`, `SearchBar(`, `ModalBottomSheet(`,
  `RoundedCornerShape(`, `Icons.`; in `app/` and `feature/`: `Color(0x` and numeric `.sp`.

### G-R5 — Typography, truncation and density
- Use the `OcTypography` scale and `LocalOcSizes` density (Compact/Comfortable/Spacious); list rows, grouped cards
  and section titles read the shared tokens. Headings expose `heading()` semantics; numbers use tabular figures.
- Truncate instead of overflowing: dynamic paths use monospace `MiddleEllipsis` in one line (project picker, file
  tree/preview title and directory, session info facts, tool rows, diff paths); names, titles and commands use
  end `${'`'}Ellipsis` with `maxLines` (session title 1, row titles `titleMaxLines`, sheet titles 1–3); list
  supporting lines that carry a path or command pass `supportingMaxLines = 1` (end ellipsis). Tool rows use
  `labelLarge` titles and `bodySmall` `onSurfaceVariant` subtitles; transcript content is capped at 720dp.
- Tool `bash` lines keep one-line mono commands with ellipsis; goal/status text wraps or reads through
  `OcMarkdown`; metadata (`SessionInfo` facts) is mono/middle-ellipsized; accessibility labels and `stateDescription`
  are present on collapsibles, toggles and swaps.
