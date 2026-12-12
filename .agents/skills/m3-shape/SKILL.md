---
name: m3-shape
description: Material 3 shape for native Android (Jetpack Compose and XML Views/MDC). Use when setting corner radii, theming component shapes, nesting rounded containers, cutting corners, or using M3 Expressive shapes and shape morphing (MaterialShapes, RoundedPolygon, Morph).
---

# M3 shape

Shape is a **scale**, not a set of pixel values: components map to a corner style token, and the theme decides each token's size. Change the token to restyle every component that uses it; remap one component to a different token to restyle only it.

## Corner radius scale

| Token | dp | Compose `MaterialTheme.shapes.` / `ShapeDefaults.` | Views theme attr |
|---|---|---|---|
| None | 0 | `RectangleShape` / `ShapeDefaults.None` | `?attr/shapeAppearanceCornerNone`* |
| Extra small | 4 | `extraSmall` | `?attr/shapeAppearanceCornerExtraSmall` |
| Small | 8 | `small` | `?attr/shapeAppearanceCornerSmall` |
| Medium | 12 | `medium` | `?attr/shapeAppearanceCornerMedium` |
| Large | 16 | `large` | `?attr/shapeAppearanceCornerLarge` |
| Large increased | 20 | `largeIncreased` | `?attr/shapeAppearanceCornerLargeIncreased` |
| Extra large | 28 | `extraLarge` | `?attr/shapeAppearanceCornerExtraLarge` |
| Extra large increased | 32 | `extraLargeIncreased` | `?attr/shapeAppearanceCornerExtraLargeIncreased` |
| Extra extra large | 48 | `extraExtraLarge` | `?attr/shapeAppearanceCornerExtraExtraLarge` |
| Full | pill/circle | `full` / `CircleShape` | `ShapeAppearance.Material3.Corner.Full` (50%) |

\*Views uses style `ShapeAppearance.Material3.Corner.None`. The three newest steps (20/32/48) and `full` came with M3 Expressive (May 2025); `largeIncreased`, `extraLargeIncreased`, `extraExtraLarge` and `full` on Compose `Shapes` may need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` depending on version. Partial-corner variants (`ExtraSmallTop`, `LargeEnd`, `ExtraLargeTop`…) exist as tokens: in Compose build them with `.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)` (or the `top()`/`end()` helpers); in Views use overlays setting per-corner sizes.

Default component mapping (from Compose tokens): [`references/component-shapes.md`](references/component-shapes.md).

## Steps

1. **Theme the scale once.** Completion: shapes defined in the theme, no literal `RoundedCornerShape(12.dp)` / `cornerRadius` in component code.

   Compose:
   ```kotlin
   val AppShapes = Shapes(
       extraSmall = RoundedCornerShape(4.dp), small = RoundedCornerShape(8.dp),
       medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(16.dp),
       extraLarge = RoundedCornerShape(28.dp),
   )
   MaterialTheme(shapes = AppShapes) { … }
   // use: Card(shape = MaterialTheme.shapes.medium)
   ```
   Views:
   ```xml
   <style name="Theme.App" parent="Theme.Material3.DayNight.NoActionBar">
       <item name="shapeCornerFamily">rounded</item>          <!-- or cut, for every style -->
       <item name="shapeAppearanceCornerMedium">@style/ShapeAppearance.App.Corner.Medium</item>
   </style>
   <style name="ShapeAppearance.App.Corner.Medium" parent="ShapeAppearance.Material3.Corner.Medium">
       <item name="cornerSize">12dp</item>
   </style>
   ```
   Keep the scale monotonic (MDC does not check that medium < large).

2. **Remap a single component** only when the product needs it (e.g. less-rounded buttons → `small`).
   - Compose: pass `shape =` on the component, or wrap a design-system component that does.
   - Views: `app:shapeAppearanceOverlay="@style/ShapeAppearanceOverlay.App.Button"` where the overlay has `parent=""` and only the changed items. `shapeAppearance` styles need both `cornerFamily` and `cornerSize`; overlays don't.

3. **Nest with optical roundness.** Inner radius = outer radius − padding (48dp outer, 14dp padding → 34dp inner). Never repeat the outer radius inside. Completion: every nested rounded container checked.

4. **Cut corners** (`CutCornerShape` / `cornerFamily=cut`) clip more content than rounded ones of the same size: add padding in dense containers. Keep large/full corners off information-dense components (cards with text, lists).

## Asymmetric and inner corners

Closely grouped items (connected button groups, split buttons, segmented menus, list items in Expressive lists) use asymmetric shapes: the outer corners follow the group's style, inner corners use a smaller step. Inner corner tokens always map to individual-corner values. In Compose the Expressive components handle this (`ButtonGroupDefaults.connectedLeadingButtonShapes()` etc.); in Views `MaterialButtonGroup` / `MaterialSplitButton` set `innerCornerSize`.

## Expressive shape library and morphing

35 abstract shapes for **decorative and visual** elements: avatar masks, image crops, empty-state art, loading indicators, selected states. Rules:

- Shape is versatile, not semantic: never give one shape a fixed meaning.
- Use sparingly; keep text-heavy containers rectangular. Every unusual shape needs a "why".
- Tension (square next to fully round, sharp next to soft) draws attention; use it deliberately.
- Morph to communicate state change (selection, press), progress (loading, typing), or environment (sound, time). Morphs default to the expressive motion scheme.

Compose (`androidx.graphics:graphics-shapes`, opt-in Expressive):
```kotlin
Box(Modifier.size(96.dp).clip(MaterialShapes.Cookie9Sided.toShape()))
// morph: RoundedPolygon/Morph paths are normalized to a 0..1 box, so scale them to the layout size
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = morph.toPath(progress)                       // material3 extension, returns a Compose Path
        path.transform(Matrix().apply { scale(size.width, size.height) })
        return Outline.Generic(path)
    }
}
val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
val progress by animateFloatAsState(if (selected) 1f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec())
Box(Modifier.size(48.dp).clip(MorphShape(morph, progress)).background(MaterialTheme.colorScheme.primaryContainer))
```
Shapes: Arch, Arrow, Boom, Bun, Burst, Circle, ClamShell, Clover4Leaf, Clover8Leaf, Cookie4/6/7/9/12Sided, Diamond, Fan, Flower, Gem, Ghostish, Heart, Oval, Pentagon, Pill, PixelCircle, PixelTriangle, Puffy, PuffyDiamond, SemiCircle, Slanted, SoftBoom, SoftBurst, Square, Sunny, Triangle, VerySunny.

Views: no MaterialShapes API. Use `MaterialShapeDrawable(ShapeAppearanceModel.builder()…)` with `CutCornerTreatment`/`RoundedCornerTreatment`/`TriangleEdgeTreatment` (subclasses must implement `Cloneable`), or an `androidx.graphics.shapes.RoundedPolygon` drawn via `toPath()` in a custom `Drawable`. Morph with `ValueAnimator` driving `Morph.toPath(progress)`.
