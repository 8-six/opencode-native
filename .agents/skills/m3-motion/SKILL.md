---
name: m3-motion
description: Material 3 motion for native Android (Jetpack Compose and XML Views/MDC). Use when animating anything, choosing a motion scheme or spring, picking a screen transition (container transform, forward/back, lateral, top level, enter/exit, skeleton loading), wiring predictive back, or honoring reduced-motion settings.
---

# M3 motion

Two systems coexist:

- **Motion physics** (M3 Expressive, current): every animation is a **spring** from a **motion scheme**. Use for component and custom animations.
- **Easing & duration** (legacy, unmaintained): still what the **transition patterns** use. Use for screen transitions and when a spring is impossible (e.g. `ObjectAnimator` on platform transitions).

## Motion physics

A scheme (expressive or standard) × 3 speeds × 2 types = 6 spring tokens.

- **Scheme.** *Expressive* (overshoots, bounces) is the default for most products and every hero moment. *Standard* (minimal bounce) for utilitarian products. Pick once at the theme; swap per element only for emphasis.
- **Type.** *Spatial*: position, size, rotation, corner radius, shape (may overshoot). *Effects*: color, opacity, blur (never overshoots).
- **Speed.** *Fast*: small components (switch, button). *Default*: partial-screen (sheet, expanded rail). *Slow*: full-screen.

| Token | Expressive (damping / stiffness) | Standard |
|---|---|---|
| fastSpatial | 0.6 / 800 | 0.9 / 1400 |
| defaultSpatial | 0.8 / 380 | 0.9 / 700 |
| slowSpatial | 0.8 / 200 | 0.9 / 300 |
| fastEffects | 1.0 / 3800 | 1.0 / 3800 |
| defaultEffects | 1.0 / 1600 | 1.0 / 1600 |
| slowEffects | 1.0 / 800 | 1.0 / 800 |

Springs retarget smoothly on interruption (keep velocity) and feel equally fast across form factors: prefer them over tweens for anything interactive. Component motion in Expressive runs on `fastSpatial` + `fastEffects`.

### Compose (primary)

```kotlin
MaterialExpressiveTheme(colorScheme = …, motionScheme = MotionScheme.expressive()) { … }  // or MotionScheme.standard()
// Custom component: animate with theme springs so it follows the scheme
val scale by animateFloatAsState(if (pressed) 0.95f else 1f, MaterialTheme.motionScheme.fastSpatialSpec())
val bg by animateColorAsState(if (selected) cs.secondaryContainer else cs.surface, MaterialTheme.motionScheme.fastEffectsSpec())
```
- Custom scheme: implement `MotionScheme` returning `spring(dampingRatio, stiffness)` from each of the six `…Spec()` functions.
- Per-element swap: wrap a subtree in `MaterialTheme(motionScheme = MotionScheme.standard()) { … }` (nested theme overrides only motion).
- ~21 Material components use the scheme automatically.

### Views (MDC)

Spring theme attrs exist but components don't use them; drive custom animations with `androidx.dynamicanimation`:
```kotlin
val s = MotionUtils.resolveThemeSpringForce(context, com.google.android.material.R.attr.motionSpringFastSpatial)
SpringAnimation(view, DynamicAnimation.SCALE_X, 1f).apply { spring.dampingRatio = s.dampingRatio; spring.stiffness = s.stiffness }.start()
```
Attrs: `?attr/motionSpring{Fast,Default,Slow}{Spatial,Effects}` (theme defaults are the **standard** values; override them in the theme with `MaterialSpring` styles to get expressive).

## Easing & duration (transitions, legacy)

| Use | Easing | Duration |
|---|---|---|
| Begin and end on screen | Emphasized | 500ms (long2) |
| Enter the screen | Emphasized decelerate `(0.05, 0.7, 0.1, 1)` | 400ms (medium4) |
| Exit permanently | Emphasized accelerate `(0.3, 0, 0.8, 0.15)` | 200ms (short4) |
| Exit temporarily (drawer, retrievable) | Emphasized | as enter |
| Small utility (selection controls, text field) | Standard `(0.2, 0, 0, 1)` / decel `(0, 0, 0, 1)` / accel `(0.3, 0, 1, 1)` | 300 / 250 / 200ms |

Emphasized is a two-segment path (`M 0,0 C 0.05,0 0.133333,0.06 0.166666,0.4 C 0.208333,0.82 0.25,1 1,1`); Compose's `EasingEmphasizedCubicBezier` is an approximation. Durations: short1–4 = 50–200, medium1–4 = 250–400, long1–4 = 450–600, extraLong1–4 = 700–1000 (ambient only). Scale duration with the area traversed; exits shorter than enters.

Views: `?attr/motionEasingEmphasizedInterpolator`, `?attr/motionDurationLong2`, resolved via `MotionUtils.resolveThemeInterpolator/Duration`.

## Transition patterns

Choose by relationship; full guidance and code: [`references/transitions.md`](references/transitions.md).

| Pattern | Relationship | Typical trigger |
|---|---|---|
| Container transform | Element expands into its detail; hero moments, shallow hierarchies | Card, list item, FAB, search bar, chip → full screen or sheet |
| Forward & backward | Consecutive hierarchy levels | Inbox → thread. Use the **platform default** |
| Lateral | Peers in one set; hints swipe | Tabs, carousel, photo pager |
| Top level | Unrelated top destinations; quick fade-through | Navigation bar / rail / drawer |
| Enter & exit | Component appears in context | Dialog, menu, snackbar, FAB, sheet, drawer, app bar on scroll |
| Skeleton loader | Loading → loaded | Initial content load |

## Rules every animation follows

- **Reduced motion.** When the user disables/reduces animations (`Settings.Global.ANIMATOR_DURATION_SCALE == 0`, Remove animations): replace slides/scales with subtle fades; drop parallax, shape morphs, decorative loops. Compose: read `LocalContext` + `Settings.Global` or `ValueAnimator.areAnimatorsEnabled()`; Views: `ValueAnimator.areAnimatorsEnabled()`.
- **Stable layout**: skeletons instead of content popping in and shifting.
- **No jump cuts** for common navigation (allowed only where pure efficiency wins, e.g. productivity menus).
- **Coherent spatial model**: things leave the way they came; a component enters from the edge it lives on (drawer from start edge, sheet and keyboard from bottom, notifications from top). Menus expand away from their anchor's screen edge.
- **Unified direction**: group elements and move them along one axis; only hero elements persist.
- **Clean fades**: fully fade out before fading in; if a cross-fade is unavoidable, make it short and hide it in the fastest part.
- **Simple style for transitions**: no bouncy springs on frequent screen transitions; save expressive bounce for components and hero moments.
- **Android enter/exit** expands/collapses along x or y; avoid scale/z-motion (implies elevation change).
- **Predictive back** on Android 14+: support it for every back-dismissable surface (see `references/transitions.md`).
