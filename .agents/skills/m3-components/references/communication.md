# Communication

## Badges

Notifications, counts or status on navigation items and icons. **Small** (6dp dot, no text) or **large** (16dp high, up to 4 characters including "+", e.g. "999+"). `error` container, `onError` text. Anchor at the icon's upper trailing edge, inside the icon bounding box. Include the count in the item's accessibility label.

- **Compose**: `BadgedBox(badge = { Badge { Text("8") } }) { Icon(...) }`; with `Modifier.semantics { contentDescription = "8 new messages" }`.
- **Views**: `BadgeDrawable` via `bottomNav.getOrCreateBadge(id).number = 8` / `BadgeUtils.attachBadgeDrawable(badge, anchor)`; `maxCharacterCount`.

## Loading indicator

Short indeterminate waits (< 5 s); replaces most indeterminate circular progress; used for pull-to-refresh. Morphing shapes in a 48dp area (38dp indicator); **uncontained** (`primary`) or **contained** (`primaryContainer` circle, for over-content use). Never decorative; never for processes that become determinate.

- **Compose**: `LoadingIndicator()`, `ContainedLoadingIndicator()`; pull-to-refresh: `PullToRefreshBox(isRefreshing, onRefresh, indicator = { PullToRefreshDefaults.LoadingIndicator(state, isRefreshing, Modifier.align(Alignment.TopCenter)) })`.
- **Views**: `LoadingIndicator` (`Widget.Material3.LoadingIndicator`, `.Contained`).

## Progress indicators

Status of a process: **linear** or **circular**; determinate (known %) or indeterminate. Track + active indicator with gap and end stop indicator (accessibility). Configurations: thickness, **wavy** active track for expressive moments (long waits, media). Use one configuration for all instances of the same process.

- **Compose**: `LinearProgressIndicator(progress = { p })`, `CircularProgressIndicator`, `LinearWavyProgressIndicator`, `CircularWavyProgressIndicator`.
- **Views**: `LinearProgressIndicator`, `CircularProgressIndicator` (`setProgressCompat(p, true)`); wavy `Widget.Material3Expressive.LinearProgressIndicator.Wavy` / `CircularProgressIndicator.Wavy`.

## Snackbar

Short updates about app processes at the bottom (above nav bar/FAB); one at a time; `inverseSurface`. Text ≤ 2 lines, at most one action (text button, `inversePrimary`) plus optional close. Auto-dismiss 4–10 s; don't auto-dismiss a snackbar with an action users need — give it indefinite duration or ensure the action is reachable elsewhere (TalkBack users may miss it). Don't block or put critical info only in a snackbar.

- **Compose**: `val host = remember { SnackbarHostState() }`; `Scaffold(snackbarHost = { SnackbarHost(host) })`; `scope.launch { if (host.showSnackbar("Message archived", actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo() }`.
- **Views**: `Snackbar.make(coordinator, R.string.archived, Snackbar.LENGTH_LONG).setAction(R.string.undo) { undo() }.setAnchorView(fab).show()`.

## Tooltips

**Plain**: brief label for an icon button/element (hover, focus, long-press). **Rich**: optional title, body, link or buttons explaining a feature; persistent rich tooltips stay until dismissed. Don't put essential info only in tooltips.

- **Compose**: `TooltipBox(positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above), tooltip = { PlainTooltip { Text("Add to favorites") } }, state = rememberTooltipState()) { IconButton(...) }`; `RichTooltip(title = …, action = …)`.
- **Views**: `TooltipCompat.setTooltipText(view, text)` (or `android:tooltipText`); no MDC rich tooltip — host Compose `RichTooltip` in `ComposeView`.
