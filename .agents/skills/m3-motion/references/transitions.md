# Transition patterns: guidance and code

Transitions use emphasized easing + durations (legacy system) on both toolkits. Keep their style simple; they happen often and cover large areas.

## Container transform

**When:** an element (card, list item, image, FAB, search bar, chip, sheet) becomes its detailed view; hero moments; shallow hierarchies (expand → collapse). Strongest relationship, most expressive. **Not** for deep hierarchies or utility navigation; not for every list tap in a productivity app.

**How it looks:** the start container morphs size/shape into the end container while contents swap (fade-through inside). Persistent elements: the container and optionally a hero image or icon (FAB icon).

Compose (`SharedTransitionLayout`, Compose 1.7+):
```kotlin
SharedTransitionLayout {
    AnimatedContent(targetState = selected, label = "container") { item ->
        if (item == null) Grid(onOpen = { selected = it }, scope = this@SharedTransitionLayout, anim = this)
        else Detail(item, scope = this@SharedTransitionLayout, anim = this)
    }
}
// in both: Modifier.sharedBounds(rememberSharedContentState("card-${id}"), animatedVisibilityScope = anim,
//            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds)   // clip with the container shape
```
With Navigation Compose / Navigation3, pass the `AnimatedContentScope` of the destination as `animatedVisibilityScope`.

Views (`com.google.android.material.transition`, AndroidX transitions; `.platform` for Activities):
```kotlin
// FragmentB
sharedElementEnterTransition = MaterialContainerTransform(requireContext(), /* entering= */ true).apply {
    drawingViewId = R.id.nav_host; scrimColor = Color.TRANSPARENT
    setAllContainerColors(MaterialColors.getColor(requireView(), com.google.android.material.R.attr.colorSurface))
}
// FragmentA: keep it visible underneath
exitTransition = Hold()          // or MaterialElevationScale(false) + reenterTransition = MaterialElevationScale(true), root android:transitionGroup="true"
// navigate
findNavController().navigate(R.id.toDetail, null, null, FragmentNavigatorExtras(card to "shared_element_container"))
```
Both views need a matching `android:transitionName` (1:1 mapping; for RecyclerView use per-item names and `postponeEnterTransition()` / `startPostponedEnterTransition()`). View → View within a screen: `TransitionManager.beginDelayedTransition(root, MaterialContainerTransform().apply { startView = fab; endView = sheet; addTarget(sheet) })` then swap visibility. Activities: `window.requestFeature(FEATURE_ACTIVITY_TRANSITIONS)`, `setExitSharedElementCallback(MaterialContainerTransformSharedElementCallback())`, `window.sharedElementsUseOverlay = false`.

## Forward and backward

**When:** consecutive hierarchy levels (inbox → message). **Use the platform default**: on Android a short horizontal slide combined with fade (the screens don't travel full width). It stays current with OS updates and pairs with predictive back.

Compose: Navigation Compose / Navigation3 defaults already match; if customizing:
```kotlin
enterTransition = { slideInHorizontally { it / 10 } + fadeIn(tween(400, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))) }
popExitTransition = { slideOutHorizontally { it / 10 } + fadeOut(tween(200, easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f))) }
```
Views: `MaterialSharedAxis(MaterialSharedAxis.X, /* forward= */ true)` as `enterTransition`/`exitTransition` on fragments (forward = true for enter/exit, false for reenter/return). `Z` axis suits parent/child with no spatial direction (settings → sub-settings); `Y` for vertical steppers/onboarding.

## Lateral

**When:** peers in the same set (tabs, carousel, photo album). Elements slide together with **no fade or parallax**, hinting swipe. **Not** for hierarchical or top-level navigation (gesture conflicts with carousels and swipeable list items).

Compose: `HorizontalPager` + `PrimaryTabRow` synced via `pagerState.animateScrollToPage`. Views: `ViewPager2` + `TabLayoutMediator`.

## Top level

**When:** switching navigation bar / rail / drawer destinations. Quick **fade-through**: outgoing fades out fully, then incoming fades in (+ subtle scale 0.92 → 1 in MDC). No shared elements: destinations are unrelated.

Compose: `AnimatedContent(dest, transitionSpec = { fadeIn(tween(210, delayMillis = 90)) togetherWith fadeOut(tween(90)) })`, or set the same in the NavHost `enterTransition`/`exitTransition` for top-level routes. Views: `MaterialFadeThrough()` as fragment `enterTransition`/`exitTransition`.

## Enter and exit

**When:** introducing a component in the context of the current screen. Within bounds (FAB, dialog, menu, snackbar, time picker, tooltip): expand/collapse along x or y away from the nearest edge; dialogs may fade but quickly. Beyond bounds (app bars, banners, nav bar/rail/drawer, sheets): slide on/off while expanding along the axis; can follow scroll (app bar, nav bar hide on scroll). Coplanar side sheets shrink the content area instead of overlaying. Exits that are permanent accelerate out; temporary (drawer) use emphasized and stop just off-screen. **Not** for navigating between hierarchical screens.

Compose: Material components animate themselves (`ModalBottomSheet`, `DropdownMenu`, `SnackbarHost`, `AlertDialog`). Custom: `AnimatedVisibility(visible, enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(), exit = shrinkVertically() + fadeOut())`. Hide-on-scroll: `BottomAppBarDefaults.exitAlwaysScrollBehavior()`, `TopAppBarDefaults.enterAlwaysScrollBehavior()`, `FloatingToolbarDefaults.exitAlwaysScrollBehavior(...)`.

Views: `MaterialFade()` for within-bounds elements (`TransitionManager.beginDelayedTransition(parent, MaterialFade())` then toggle visibility); `HideBottomViewOnScrollBehavior` / `app:layout_behavior="@string/hide_bottom_view_on_scroll_behavior"`; `AppBarLayout` `scrollFlags="scroll|enterAlways|snap"`.

## Skeleton loaders

Placeholder shapes matching final layout, filled with `surfaceContainerHighest`, subtle pulse moving top-start → bottom-end; once loaded, content fades in quickly over the skeleton. Compose: a `Modifier.drawWithContent` shimmer or alpha pulse via `rememberInfiniteTransition`; Views: `ShimmerFrameLayout`-style custom drawable or alpha `ObjectAnimator`. Under reduced motion, show static placeholders.

## Predictive back (Android 14+)

Opt in: `android:enableOnBackInvokedCallback="true"` on `<application>` (default on for targetSdk 36+). Never intercept back with `onBackPressed` / `KEYCODE_BACK`.

- Back-to-home and cross-activity animations come from the system.
- Compose: Navigation Compose 2.8+ / Navigation3 animate the pop with predictive progress. Material components (`ModalBottomSheet`, `ModalNavigationDrawer`, `SearchBar` expanded, `ModalWideNavigationRail`) handle it. Custom surfaces: `PredictiveBackHandler { progress: Flow<BackEventCompat> -> try { progress.collect { e -> scale = 1f - 0.1f * e.progress } ; close() } catch (e: CancellationException) { reset() } }`.
- Views (MDC ≥ 1.10): automatic for modal `BottomSheetDialog`, modal `SideSheetDialog`, `NavigationView` in `DrawerLayout`, `SearchView` with `SearchBar`. Standard/coplanar sheets need `OnBackPressedCallback` forwarding `handleBackStarted/Progressed/Invoked/Cancelled` to the behavior. Fragments animate with AndroidX Transition 1.5+ / Fragment 1.7+ `MaterialSharedAxis` etc. automatically seeking with the gesture.
- Expected look: the surface scales down (to ~90%), shifts toward the swipe edge, and its corners round as the user drags; releasing completes the exit, cancelling springs it back.
