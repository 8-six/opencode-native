# Containment

## Cards

Content and actions about one subject; flexible size. **Filled** (`surfaceContainerHighest`, subtle), **elevated** (`surfaceContainerLow`, level 1 — use to separate from busy background), **outlined** (`surface` + `outlineVariant`, strongest boundary). 12dp corners, 16dp padding. Whole card can be one click target (primary action), with at most a few secondary actions inside. Don't use cards for dense lists — use lists.

- **Compose**: `Card`, `ElevatedCard`, `OutlinedCard` (clickable overloads take `onClick`).
- **Views**: `MaterialCardView` with `Widget.Material3.CardView.Filled|Elevated|Outlined`; `android:checkable` for selection; images via `ShapeableImageView`.

## Lists

Continuous vertical index of items: leading (icon, avatar, image, checkbox), headline, up to 2 lines of supporting text, trailing (text, icon, switch). Order logically; keep items short and consistent. **Standard** style (flat) or **segmented** style (each item its own rounded container with gaps; improved selection treatment). Item heights 56/72/88dp for 1/2/3 lines. Swipe actions need an accessibility custom action.

- **Compose**: `ListItem(headlineContent, supportingContent, leadingContent, trailingContent)`; segmented: `SegmentedListItem`; in `LazyColumn`; swipe: `SwipeToDismissBox`; reorder via drag handles.
- **Views**: `RecyclerView` rows using `ListItemLayout` / `ListItemCardView` (segmented) / `ListItemRevealLayout` (swipe reveal) from MDC.

## Carousel

Collection of visual items (images, video) with optional label; items resize and parallax as they scroll, then snap. Layouts: **multi-browse** (large+medium+small visible; browse many), **uncontained** (same-size items, edge flows off), **uncontained multi-aspect**, **hero** (one large item + preview; one at a time), **center-aligned hero**, **full-screen** (vertical, one item fills). 28dp corners on items; ensure each item is focusable with alt text; provide a "show all" action for long sets.

- **Compose**: `HorizontalMultiBrowseCarousel(state = rememberCarouselState { items.size }, preferredItemWidth = 186.dp, itemSpacing = 8.dp) { i -> Image(..., Modifier.maskClip(MaterialTheme.shapes.extraLarge)) }`; `HorizontalUncontainedCarousel(itemWidth)`, `HorizontalCenteredHeroCarousel`.
- **Views**: `RecyclerView` + `CarouselLayoutManager(MultiBrowseCarouselStrategy() | HeroCarouselStrategy() | UncontainedCarouselStrategy() | FullScreenCarouselStrategy())`, item root `MaskableFrameLayout`; `CarouselSnapHelper`.

## Dialogs

Interrupt for one task the user must act on (confirm high-risk actions, critical info, short choices). **Basic**: 28dp corners, `surfaceContainerHigh`, level 3, scrim; optional icon, headline (sentence, no period if single), supporting text, 1–2 text buttons end-aligned (confirming on the end; "Cancel"/specific verb, never "OK/Cancel" when a verb fits). **Full-screen** (compact only): complex tasks with a top bar "Save" action and close icon; becomes a basic dialog on larger windows. Don't stack dialogs or put scrolling forms in basic dialogs.

- **Compose**: `AlertDialog(onDismissRequest, confirmButton, dismissButton, icon, title, text)`; custom: `BasicAlertDialog`; full-screen: `Dialog(properties = DialogProperties(usePlatformDefaultWidth = false))` with a `Scaffold`.
- **Views**: `MaterialAlertDialogBuilder(context).setTitle(…).setPositiveButton(…).show()`; full-screen: `DialogFragment` with `Theme.Material3.*` full-screen style.

## Bottom sheets

Secondary content anchored to the bottom (compact/medium). **Standard**: coexists with main content (e.g. audio player). **Modal**: blocks with scrim; dismiss by swipe down, scrim tap, back. 28dp top corners, max width 640dp, optional drag handle (48dp target), `surfaceContainerLow`, level 1. On expanded windows, prefer a side sheet or dialog.

- **Compose**: `ModalBottomSheet(onDismissRequest, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = …))`; standard: `BottomSheetScaffold`. Drag handle `BottomSheetDefaults.DragHandle()`.
- **Views**: `BottomSheetDialogFragment` (modal) or `BottomSheetBehavior` on a child of `CoordinatorLayout` (standard); `BottomSheetDragHandleView`.

## Side sheets

Secondary content/actions anchored to the side (end; start in RTL) on medium+ windows. **Standard**: docked beside content, no corners. **Modal**: over scrim, 16dp corners on the inner edge; can include back icon and close. Width 256–400dp-ish (fits content).

- **Compose**: no dedicated component — use a pane via `SupportingPaneScaffold` (see `m3-layout`) or a `Surface` in a `Row`; for modal, a full-height `Surface` aligned to the end edge inside a `Dialog` with a scrim.
- **Views**: `SideSheetBehavior` (standard, in `CoordinatorLayout`), `SideSheetDialog` (modal); styles `Widget.Material3.SideSheet(.Modal)`.

## Dividers

Thin `outlineVariant` lines grouping content in lists/containers when open space can't. Full-width (between sections), inset (between related items, aligned to text), vertical. Visible but not bold; don't divide every item.

- **Compose**: `HorizontalDivider()`, `VerticalDivider()`.
- **Views**: `MaterialDivider` (`app:dividerInsetStart`), or `MaterialDividerItemDecoration` for `RecyclerView`.
