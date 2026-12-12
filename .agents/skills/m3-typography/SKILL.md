---
name: m3-typography
description: Material 3 typography for native Android (Jetpack Compose and XML Views/MDC). Use when choosing a text style, building or customizing the type scale, swapping fonts (brand/plain, variable fonts, Google Fonts), using M3 Expressive emphasized styles, or fixing line height, tracking, tabular numbers, text contrast, or script/language height issues.
---

# M3 typography

Text uses a **role**, never a raw size: five roles (display, headline, title, body, label) × three sizes (large, medium, small) = 15 **baseline** styles, plus 15 **emphasized** twins (M3 Expressive, higher weight). Pick the role by purpose, then the size by hierarchy.

## Type scale

| Style | Typeface token | Weight (base → emph.) | Size / line height (sp) | Tracking (sp) |
|---|---|---|---|---|
| displayLarge | Brand | 400 → 500 | 57 / 64 | -0.25 |
| displayMedium | Brand | 400 → 500 | 45 / 52 | 0 |
| displaySmall | Brand | 400 → 500 | 36 / 44 | 0 |
| headlineLarge | Brand | 400 → 500 | 32 / 40 | 0 |
| headlineMedium | Brand | 400 → 500 | 28 / 36 | 0 |
| headlineSmall | Brand | 400 → 500 | 24 / 32 | 0 |
| titleLarge | Brand | 400 → 500 | 22 / 28 | 0 |
| titleMedium | Plain | 500 → 700 | 16 / 24 | 0.15 |
| titleSmall | Plain | 500 → 700 | 14 / 20 | 0.1 |
| bodyLarge | Plain | 400 → 500 | 16 / 24 | 0.5 |
| bodyMedium | Plain | 400 → 500 | 14 / 20 | 0.25 |
| bodySmall | Plain | 400 → 500 | 12 / 16 | 0.4 |
| labelLarge | Plain | 500 → 700 | 14 / 20 | 0.1 |
| labelMedium | Plain | 500 → 700 | 12 / 16 | 0.5 |
| labelSmall | Plain | 500 → 700 | 11 / 16 | 0.5 |

Brand and Plain both default to Roboto. Scale is Major Second (1.125) anchored at 14sp body.

## Choosing a role

- **Display**: the largest text, short and important (numerals, hero). Best on large screens; may use an expressive typeface.
- **Headline**: short, high-emphasis text on smaller screens; marks primary passages/regions (dialog headline = headlineSmall).
- **Title**: medium-emphasis, relatively short; secondary regions (top app bar = titleLarge, list headers, card titles). Caution with expressive fonts.
- **Body**: long passages. Readable typefaces only; no decorative fonts.
- **Label**: utilitarian text inside components and captions (buttons = labelLarge, nav labels = labelMedium, timecodes).
- **Emphasized**: selection and emphasis: selected list/menu items, primary-action buttons, badges, extended FAB, unread messages, editorial headlines. Components do **not** use them by default; swap the token yourself.

No product needs all 15; pick a reduced set and keep visible contrast between steps.

## Steps

1. **Define the scale in the theme.** Completion: every text in the UI references a theme style; no inline `fontSize`/`textSize`.

   Compose:
   ```kotlin
   val Brand = FontFamily(Font(R.font.brand_regular), Font(R.font.brand_medium, FontWeight.Medium))
   val Plain = FontFamily.Default   // or a Google Font
   val base = Typography()
   val AppTypography = Typography(
       displayLarge = base.displayLarge.copy(fontFamily = Brand), /* … headline*, titleLarge → Brand … */
       bodyLarge = base.bodyLarge.copy(fontFamily = Plain),       /* … titleMedium/Small, body*, label* → Plain … */
       // Expressive: displayLargeEmphasized = base.displayLargeEmphasized.copy(fontFamily = Brand), …
   )
   Text("Inbox", style = MaterialTheme.typography.titleLarge)
   ```
   Downloadable Google Fonts: `androidx.compose.ui:ui-text-google-fonts` → `GoogleFont.Provider(...)`, `Font(googleFont = GoogleFont("Roboto Flex"), fontProvider = provider)`.

   Views:
   ```xml
   <style name="TextAppearance.App.TitleLarge" parent="TextAppearance.Material3.TitleLarge">
       <item name="fontFamily">@font/brand</item>
       <item name="android:fontFamily">@font/brand</item>
   </style>
   <style name="Theme.App" parent="Theme.Material3.DayNight.NoActionBar">
       <item name="textAppearanceTitleLarge">@style/TextAppearance.App.TitleLarge</item>
       <!-- textAppearance{Display,Headline,Title,Body,Label}{Large,Medium,Small}[Emphasized] -->
   </style>
   ```
   `<TextView android:textAppearance="?attr/textAppearanceBodyLarge"/>`. Downloadable fonts: `res/font/*.xml` with the Google Fonts provider; use `AppCompatTextView`/`MaterialTextView`.

2. **Customize with restraint.** Change the brand/plain typeface tokens first; then tune line height and letter spacing. **Keep sizes**: component layouts depend on them. Heavier fonts need more tracking; long ascenders/descenders need more line height. Customize emphasized styles consistently with baseline.

3. **Color text by role.** Default `onSurface`; secondary `onSurfaceVariant`. Contrast ≥ 4.5:1 small text, ≥ 3:1 large text. Links: `primary` (or `tertiary` for less prominence) **and underlined**.

4. **Verify readability.** Completion: checked at 200% font scale, in a medium-height script (e.g. Japanese/Hindi) and dark theme.
   - Line height ≈ 1.2× size for title/headline/display, ≈ 1.5× for body/label.
   - Tabular (monospaced) figures for tables, timers, clocks: Compose `fontFeatureSettings = "tnum"`; Views `android:fontFeatureSettings="tnum"`.
   - Android measures vertical spacing to the **baseline** (Compose `Modifier.paddingFromBaseline`, Views `app:firstBaselineToTopHeight`/`lastBaselineToBottomHeight`).
   - Use `sp` for type; never fixed-height text containers (see `m3-content-design` for resizing/truncation).
   - Dark theme makes text look heavier: with variable fonts, a negative **grade** compensates without reflow.

## Language height

Line heights adapt to script height: **small** (Latin except Vietnamese, Cyrillic, Greek, Hebrew), **medium** (~7% taller: Arabic, CJK, Indic, Thai, Vietnamese, most others), **large** (~30%: Burmese, Telugu), **extra large** (~100%: Nastaliq). Default to medium; switch by detected locale. Components with fixed heights are built for small and may clip: give them `wrapContent`/min-height. Compose: avoid `includeFontPadding=false` + fixed heights for tall scripts; keep `LineHeightStyle` trimming off for multi-script text.

## Fonts and variable axes

Defaults: Roboto (components), Roboto Flex (variable: wght, wdth, opsz, GRAD, slnt + parametric axes), Roboto Serif, Roboto Mono (code, numbers), Noto Sans (fallback for 150+ scripts). Fallback order for Roboto Flex: Roboto Flex → Roboto → Noto. Google Sans Flex is the Expressive showcase family.

Compose variable fonts: `Font(R.font.roboto_flex, variationSettings = FontVariation.Settings(FontVariation.weight(650), FontVariation.width(90f), FontVariation.grade(-25)))` (API 26+). Views: `android:fontVariationSettings="'wght' 650, 'wdth' 90"`.

## Editorial treatments (Expressive)

Standalone type-driven hero moments with custom sizes: celebrate content, voice of the user, bespoke functionality. Guardrails: make a token per treatment and reuse it; match emotional tone to the task; never mix clashing treatments in one layout; never in labels or plain information; don't mimic personalization theming. Tune weight (avoid thin weights at small sizes), grade (emphasis without reflow), width (narrow fits more; avoid wide in top app bars), optical size (match type size).
