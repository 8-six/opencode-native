# Navigation

Pick the navigation component by window size class — let `NavigationSuiteScaffold` (Compose) do it (see `m3-layout`). Destinations stay identical across screens and sizes.

## App bars

Top of screen: current page title, navigation icon, 1–2 essential actions (more page actions → toolbar). Variants:
- **Small** (64dp): default; title left or centered.
- **Medium flexible** / **large flexible**: bigger, left- or center-aligned title, optional subtitle, collapse to small on scroll. Replace the old medium/large app bars.
- **Search app bar**: emphasized global search entry, opens the search view.
On scroll the bar fills with `surfaceContainer` to separate from content; it can hide with a related bar (chips) above content.

- **Compose**: `TopAppBar(title, subtitle?, titleHorizontalAlignment = Alignment.CenterHorizontally)`, `MediumFlexibleTopAppBar`, `LargeFlexibleTopAppBar`; `scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()` (flexible), `pinnedScrollBehavior()` or `enterAlwaysScrollBehavior()`, wired with `Modifier.nestedScroll(sb.nestedScrollConnection)`. Search: `AppBarWithSearch` + `ExpandedFullScreenContainedSearchBar`. Actions overflow: `AppBarRow { clickableItem(...) }`.
- **Views**: `AppBarLayout` + `MaterialToolbar` (`app:liftOnScroll="true"`, `app:titleCentered`); medium/large: `CollapsingToolbarLayout` (`Widget.Material3.CollapsingToolbar.Medium|Large`); search: `SearchBar` with `Widget.Material3Expressive.SearchBar.AppBarWithSearch`.

## Navigation bar

Compact and medium windows; 3–5 equal-importance destinations; bottom. The flexible (short) bar is 64dp, active indicator a pill in `secondaryContainer`, active label `secondary`; at medium width items go horizontal (icon beside label). Always show labels. Badges on icons for counts. Hide on scroll optional; never alongside a toolbar.

- **Compose**: `ShortNavigationBar { ShortNavigationBarItem(selected, onClick, icon, label) }` (`arrangement = ShortNavigationBarArrangement.Centered` at medium). Baseline `NavigationBar` (80dp) no longer recommended.
- **Views**: `BottomNavigationView` with `Widget.Material3Expressive.BottomNavigationView`; menu resource; `getOrCreateBadge(id)`.

## Navigation rail

Medium window and up; 3–7 destinations + optional FAB/menu button at top; same place on every screen.
- **Collapsed** (96dp): replaces baseline rail; icon above label.
- **Expanded** (220–360dp): icon beside label, replaces the navigation drawer; can be **modal** (over content with scrim) on compact/medium.
Rail and expanded rail morph into each other via a menu button.

- **Compose**: `WideNavigationRail(state = rememberWideNavigationRailState(), header = { … }) { WideNavigationRailItem(railExpanded, selected, onClick, icon, label) }`; modal: `ModalWideNavigationRail`.
- **Views**: `NavigationRailView` with `Widget.Material3Expressive.NavigationRailView` (`expand()`/`collapse()`; `app:headerLayout` for FAB).

## Navigation drawer (no longer recommended)

Use the expanded rail instead. Legacy: standard drawer (expanded+), modal drawer (compact/medium); frequent destinations top, group with headers/dividers.
- **Compose**: `ModalNavigationDrawer`/`PermanentNavigationDrawer` + `ModalDrawerSheet { NavigationDrawerItem(...) }`.
- **Views**: `DrawerLayout` + `NavigationView` (`Widget.Material3.NavigationView`).

## Tabs

Organize peer content views within one screen. **Primary** tabs under the app bar (top-level content sections; icon+label optional; indicator matches content width); **secondary** tabs inside a content area (subsections). Scrollable when they don't fit; swipe between content with a pager. Labels short, single line.

- **Compose**: `PrimaryTabRow(selectedTabIndex) { Tab(selected, onClick, text, icon) }`, `SecondaryTabRow`, `PrimaryScrollableTabRow`; with `HorizontalPager`.
- **Views**: `TabLayout` (`Widget.Material3.TabLayout`, secondary `.Secondary`) + `ViewPager2` via `TabLayoutMediator`.

## Search

Search bar (entry; leading search icon, hint text, trailing icons such as avatar or voice) expands into a search view showing suggestions/results; **contained** style recommended (results in grouped containers with gaps), divided style legacy. The bar widens when focused. Full-screen view on compact, docked on larger.

- **Compose**: `val state = rememberSearchBarState(); val text = rememberTextFieldState()`; `SearchBar(state, inputField = { SearchBarDefaults.InputField(textFieldState = text, searchBarState = state, onSearch = …) })` + `ExpandedFullScreenContainedSearchBar(state, inputField) { results }` (compact) or `ExpandedDockedSearchBar` (larger); or `AppBarWithSearch` as the top bar.
- **Views**: `SearchBar` + `SearchView` (`app:layout_anchor="@id/search_bar"`) with `Widget.Material3Expressive.SearchBar` / `.SearchView`.
