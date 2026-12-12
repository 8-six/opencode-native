---
name: m3-content-design
description: Material 3 content design and UX writing for native Android apps. Use when writing or reviewing UI strings (buttons, dialogs, errors, empty states, menus), alt text or contentDescription, notification copy, translatable/localized strings, or when making text survive resizing, truncation and translation in Compose or XML Views.
---

# M3 content design

UI text must be understandable by anyone, anywhere. English copy follows AP style unless noted below.

## Write a string

Each string passes all of these:

- **Sentence case** everywhere: titles, buttons, tabs, menu items, app bars, nav labels ("Add to playlist", not "Add To Playlist"). Never all-caps blocks; capitalize only product/brand names. (M3 buttons are sentence case — don't set `textAllCaps`.)
- **User's point of view**: "you/your". Don't mix "my" and "your" on one screen. Avoid "we/I"; first person only for consent ("I agree to the terms of service").
- **Front-load meaning**; people skim in an F shape. Specific headings, short sentences, bullets for lists.
- **Explain consequences neutrally**: what happens and how to undo ("Deleted items can be restored for 30 days"), not alarming or manipulative copy.
- **Actions are verbs**, concise and specific ("Save draft"); no ellipsis on buttons/menu items that open dialogs.
- **Punctuation**: no period on single sentences in labels, tooltips, list items, dialog body, links; periods when there are several sentences. Use contractions ("don't"; "do not" only for strong caution). Serial comma. Colons for in-body lists, not headings. Exclamation points only for real celebration. Ellipsis (no leading space) only for in-progress ("Uploading…"). En dash without spaces for ranges (9 AM–5 PM); avoid em dashes. Commas in 1,000–999,999; "2.5M" for rough volume. "&" only in tight headings/tabs/buttons, never in sentences. Bold for emphasis; italics only for a single word/title. Parentheses only to define terms.
- **Plain words**: no jargon, Latin abbreviations (write "for example", "and more"), or idioms. Avoid "please/sorry/thank you" in errors ("please" only for an inconvenient ask).

## Localize

- Expect translations ~1.5× longer (German more). Never size containers to English text.
- Avoid abbreviations (time units fine), ambiguous pronouns ("it", "this", "that" without a noun), words usable as noun and verb in the same string ("filter", "change"), local references (holidays, names, currencies, temperatures, date formats, providers) — or explain them for translators.
- Give translators context: `<!-- description -->` comments / `tools:` notes beside `strings.xml` entries; use `<plurals>`, `%1$s` positional args and `<xliff:g>` for untranslatable spans; format dates, numbers, currency with locale-aware APIs (`DateTimeFormatter.ofLocalizedDate`, `NumberFormat`), never string concatenation. Mirror layouts for RTL (see `m3-layout`).

## Alt text & accessibility text

Alt text maps to `contentDescription` (Compose `Image`/`Icon`, Views `android:contentDescription`).

- Decorative if removing the image loses nothing → `contentDescription = null` / `importantForAccessibility="no"`.
- Describe meaning in context, not every detail; ≤ ~125–140 characters. Never start with "Image of" (the reader announces "image").
- Match nearby text and caption wording; don't repeat the caption. Same image can need different alt text in different contexts.
- Name the type only when it matters: chart, map, diagram, screenshot, headshot.
- Charts: "Summary of [data] + [why shown]" with key takeaways, not every point; analysis charts state structure and point to the data. Prefer interactive charts for complex data.
- Informative animations/GIFs get a title-like summary; long video uses audio description instead.
- Text embedded in images is invisible to screen readers: repeat essential text in alt text. Essential image text meets 4.5:1 (3:1 large).

## Resizing & truncation

- Support **200%** text scale: text and line height scale; padding and spacing stay 1×; text-free components (checkbox, progress) don't scale.
- Fix overflow in this order: grow the container (`wrapContentHeight`, no fixed heights), reflow (stack side-by-side buttons — `FlowRow`, `ConstraintLayout`/`Flow`), scroll vertically only, then for space-locked bars (top app bar, navigation bar/rail, fixed tabs) show the full label in a touch-and-hold tooltip.
- Wrap critical text. Truncate with ellipsis (`maxLines` + `overflow = TextOverflow.Ellipsis` / `android:ellipsize="end"`) only when the full text is reachable via tooltip, expansion, or a detail view.
- Test: font scale 2.0 (`adb shell settings put system font_scale 2.0`), Compose `@Preview(fontScale = 2f)`, pseudo-locales `en-XA`/`ar-XB` (`pseudoLocalesEnabled true`).

## Notifications

- About the user, timely, actionable, relevant; easy opt-out in context; never ads.
- Title < 29 chars, collapsed body < 40, expanded body < 80 (extend the collapsed text), 1–2 action buttons of 1–2 words.
- Don't repeat the app name (the system shows it). Keep dynamic text (names, counts) out of titles or pair with ≤ 1 word; provide a fallback that fits.
- Use weekdays, not "today/tomorrow", unless the notification auto-dismisses (`setTimeoutAfter`). No jokes; emoji rarely, never for bad news. Don't fire during onboarding.
- SMS: < 160 chars Latin, < 134 non-Latin.
