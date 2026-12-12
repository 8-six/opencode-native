# M3 layout: implementation

Versions checked Dec 2026: `androidx.compose.material3.adaptive:adaptive*:1.3.0` (stable; scene strategies may still carry `@ExperimentalMaterial3AdaptiveApi`), `androidx.compose.material3:material3-adaptive-navigation-suite` (ships with material3 1.5.0), `androidx.navigation3:navigation3-*:1.2.x`, `androidx.window:window-core:1.5.x`. Views: MDC 1.14.0 + `androidx.window:window` + `androidx.slidingpanelayout`.

## Read the breakpoint

Compose:
```kotlin
val info = currentWindowAdaptiveInfoV2()          // V2 reports LARGE/EXTRA_LARGE widths too
val wsc = info.windowSizeClass
val expanded = wsc.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)   // ≥ 840
val large = wsc.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND)         // ≥ 1200
val posture = info.windowPosture                  // isTabletop, hingeList (avoid placing content under a separating hinge)
```
Never branch on `Configuration.orientation` or device type; never lock orientation; derive everything from window size so split-screen and free-form windows work.

Views:
```kotlin
val metrics = WindowMetricsCalculator.getOrCreate().computeCurrentWindowMetrics(activity)
val dm = resources.displayMetrics.density
val wsc = WindowSizeClass.BREAKPOINTS_V2.computeWindowSizeClass(metrics.bounds.width() / dm, metrics.bounds.height() / dm)
```
Recompute in `onConfigurationChanged` / on every inflate (window changes recreate unless you handle config changes). Static choices: resource qualifiers `layout-w600dp`, `layout-w840dp`, `values-w1200dp/dimens.xml` for margins.

## Navigation per breakpoint

Compose: `NavigationSuiteScaffold` picks bar / rail / drawer automatically:
```kotlin
NavigationSuiteScaffold(
    navigationSuiteItems = {
        destinations.forEach { d ->
            item(selected = d == current, onClick = { current = d },
                 icon = { Icon(painterResource(if (d == current) d.iconFilled else d.icon), null) },
                 label = { Text(stringResource(d.label)) })
        }
    },
    // override: layoutType = if (large) NavigationSuiteType.WideNavigationRailExpanded else NavigationSuiteScaffoldDefaults.navigationSuiteType(info)
) { /* panes */ }
```
Expressive components: `ShortNavigationBar` (compact), `WideNavigationRail` (collapsed/expanded, `ModalWideNavigationRail` for modal expanded in compact/medium). Put the FAB in the rail header at medium+.

Views: `BottomNavigationView` (compact) ↔ `NavigationRailView` (medium+; `app:headerLayout` for the FAB, expanded via `Widget.Material3.NavigationRailView` expanded styles in 1.14) ↔ `NavigationView` in `DrawerLayout` (modal). Swap with `layout-w600dp` variants sharing one `menu` resource, or toggle visibility from the computed size class.

## Canonical layouts

**List-detail (Compose, Navigation3):**
```kotlin
val strategy = rememberListDetailSceneStrategy<NavKey>()
NavDisplay(
    backStack = backStack, onBack = { backStack.removeLastOrNull() }, sceneStrategy = strategy,
    entryProvider = entryProvider {
        entry<Inbox>(metadata = ListDetailSceneStrategy.listPane(detailPlaceholder = { EmptyDetail() })) { InboxList(onOpen = { backStack.add(Thread(it)) }) }
        entry<Thread>(metadata = ListDetailSceneStrategy.detailPane()) { ThreadScreen(it.id) }
        entry<Info>(metadata = ListDetailSceneStrategy.extraPane()) { InfoPane(it.id) }
    },
)
```
Without Navigation3: `NavigableListDetailPaneScaffold(navigator = rememberListDetailPaneScaffoldNavigator<Long>(), listPane = { AnimatedPane { … } }, detailPane = { AnimatedPane { … } })` and `navigator.navigateTo(ListDetailPaneScaffoldRole.Detail, id)`; it handles back and predictive back. Two panes on medium: `calculatePaneScaffoldDirectiveWithTwoPanesOnMediumWidth(info)`. Drag handle: `paneExpansionDragHandle = { state -> VerticalDragHandle(Modifier.paneExpansionDraggable(state, …)) }` with `rememberPaneExpansionState(keyProvider = …)` saved for persistence.

**Supporting pane:** `rememberSupportingPaneSceneStrategy()` with `SupportingPaneSceneStrategy.mainPane()/supportingPane()/extraPane()` metadata, or `NavigableSupportingPaneScaffold`. Levitate on small sizes: `adaptStrategies = SupportingPaneScaffoldDefaults.adaptStrategies(supportingPaneAdaptStrategy = AdaptStrategy.Levitate(...))`.

**Feed:** `LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 300.dp), contentPadding = PaddingValues(horizontal = margin), horizontalArrangement = spacedBy(gap), verticalArrangement = spacedBy(gap))`; `LazyVerticalStaggeredGrid` for mixed heights; `GridItemSpan(maxLineSpan)` for hero items.

**Views:** list-detail with `SlidingPaneLayout` (two panes when the width allows both `layout_width`s, else overlay; `open()`/`close()`; integrates with `OnBackPressedCallback`), or `ConstraintLayout` + `layout-w840dp` two-pane file; fold-aware via `WindowInfoTracker.getOrCreate(ctx).windowLayoutInfo(activity)` → `FoldingFeature` (`isSeparating`, `orientation`, `bounds`) to align panes to the hinge. Feed: `RecyclerView` + `GridLayoutManager(spanCount from width / minItemWidth)` or `StaggeredGridLayoutManager`. Supporting pane: `BottomSheetBehavior` (compact) ↔ coplanar `SideSheetBehavior` / static pane (expanded). MDC catalog `catalog/adaptive` has Activity/Fragment reference implementations.

## Margins, insets, rulers

- Edge-to-edge always (`enableEdgeToEdge()`; mandatory at targetSdk 35+). Compose: `Scaffold` passes `innerPadding`; use `WindowInsets.safeDrawing`/`systemBars`/`displayCutout` and `Modifier.windowInsetsPadding`. Views: `ViewCompat.setOnApplyWindowInsetsListener` or MDC's automatic inset handling (`app:paddingTopSystemWindowInsets`, `fitsSystemWindows` on `AppBarLayout`).
- Breakpoint margins: 16dp compact, 24dp otherwise. Cap readable width: `Modifier.widthIn(max = 840.dp)` (or ~60 characters) for text panes.
- Compose rulers: `Modifier.fitInside(WindowInsetsRulers.SafeDrawing.current)` / `fitOutside`, and alignment via `Ruler`/`VerticalRuler` provided in a custom `Layout` (`placementScope.provides(ruler, x)`), consumed with `Modifier.layout { … ruler.current(default) }`.

## Density

Compose: wrap a subtree in `CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 48.dp)` (keep 48dp); scale visuals by passing smaller `contentPadding`/heights to components (e.g. `ListItem` with reduced vertical padding) behind a user setting. Views: denser variants exist for some components (`Widget.Material3.TextInputLayout.*.Dense`, `Widget.Material3.Chip.*` with `app:chipMinHeight`); keep `minHeight`/`minWidth` 48dp touch areas with `TouchDelegate` or `MaterialButton` inset attributes.
