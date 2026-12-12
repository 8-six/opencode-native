# Selection & input

## Checkbox

Select one or more items from a list, or a single on/off in a form; parent checkbox uses **indeterminate** for partial selection. Error state for required/invalid. Whole row is the target (label clickable).

- **Compose**: `Checkbox(checked, onCheckedChange = null)` inside `Row(Modifier.toggleable(value, role = Role.Checkbox, onValueChange))`; `TriStateCheckbox(state = ToggleableState.Indeterminate)`.
- **Views**: `MaterialCheckBox` (`checkedState = STATE_INDETERMINATE`, `errorShown`).

## Radio button

Exactly one choice from a visible set (≤ ~7; more → menu). Group semantics.

- **Compose**: `Column(Modifier.selectableGroup())` of `Row(Modifier.selectable(selected, role = Role.RadioButton, onClick))` with `RadioButton(selected, onClick = null)`.
- **Views**: `RadioGroup` of `MaterialRadioButton`.

## Switch

Independent on/off setting that takes effect immediately (settings). State visible at a glance; optional icon in handle (check when on). Don't use for actions needing confirmation/save.

- **Compose**: `Switch(checked, onCheckedChange, thumbContent = { if (checked) Icon(Icons.Filled.Check, null, Modifier.size(SwitchDefaults.IconSize)) })`; row-level `toggleable(role = Role.Switch)`.
- **Views**: `MaterialSwitch` (not legacy `SwitchMaterial`), `app:thumbIcon`.

## Chips

Compact elements to enter information, make selections, filter, or trigger actions. Expressive recommends **filter** and **input** chips; migrate assist and suggestion chips to buttons. 32dp tall, 8dp corners, in a horizontally scrolling row or wrapping group.
- **Filter**: toggle tags to filter content (check icon when selected); single or multi-select.
- **Input**: user-entered tokens (contacts, tags) with remove icon.
- **Assist** / **suggestion** (baseline): contextual smart actions / suggested responses.
Elevated variants only over imagery/busy backgrounds.

- **Compose**: `FilterChip(selected, onClick, label, leadingIcon)`, `InputChip(selected, onClick, label, trailingIcon = { Icon(Icons.Default.Close, "Remove ${name}") })`, `AssistChip`, `SuggestionChip`, `Elevated…` variants; layout with `FlowRow` or `LazyRow`. Expressive styles are the "vibrant" color defaults.
- **Views**: `Chip` styled `Widget.Material3.Chip.Filter|Input|Assist|Suggestion` (`.Elevated`), in `ChipGroup` (`app:singleSelection`, `app:selectionRequired`, `app:singleLine` in a `HorizontalScrollView`).

## Menus

Temporary list of choices on a surface, opened from an icon button, button, split button, text field (exposed dropdown) or as a context menu (long-press / secondary click). Keep items short (verb phrases); group with dividers or **gaps**; submenus for hierarchy; keyboard navigable. **Vertical menus** (Expressive) add rounded containers, vibrant selected color, gaps. Always-visible actions → toolbar instead.

- **Compose**: `DropdownMenu(expanded, onDismissRequest) { DropdownMenuItem(text, onClick, leadingIcon, trailingIcon) }`; expressive groups `DropdownMenuGroup`, selectable `DropdownMenuItem(selected/checked …)`; exposed: `ExposedDropdownMenuBox { OutlinedTextField(readOnly = true, modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)); ExposedDropdownMenu { … } }`.
- **Views**: `PopupMenu(context, anchor)` / `ListPopupWindow`; exposed dropdown: `TextInputLayout` (`…ExposedDropdownMenu` style) + `MaterialAutoCompleteTextView`; context menus via `registerForContextMenu`.

## Sliders

Select from a range; value applies immediately; show full range. **Standard**, **centered** (from a midpoint, e.g. ±), **range** (two handles). Sizes XS (default) – XL, horizontal or vertical, optional inset icon (standard), optional **stops** (discrete) with value label on drag. Provide a text alternative for precise entry where values matter.

- **Compose**: `Slider(value, onValueChange, valueRange, steps)`, `RangeSlider`, `VerticalSlider(state = rememberSliderState(), onValueChange = …)`; custom `track = { SliderDefaults.Track(...) }`.
- **Views**: `Slider` / `RangeSlider` (`android:stepSize`, `app:labelBehavior`); sizes `Widget.Material3Expressive.Slider.Xsmall|Small|Medium|Large|Xlarge`.

## Text fields

**Filled** (more emphasis, forms in sparse UIs) or **outlined** (less visual weight, dense forms) — don't mix in one form. Always a visible label (not placeholder-only); supporting text for hints/char counter; error state replaces supporting text with a specific fix ("Enter a date in the future"); leading/trailing icons (clear, visibility toggle). Use correct `KeyboardOptions`/`inputType` and autofill.

- **Compose**: `TextField(state = rememberTextFieldState(), label = { Text("Email") }, supportingText, isError, lineLimits)`, `OutlinedTextField`, passwords `SecureTextField`/`OutlinedSecureTextField`; `Modifier.semantics { if (isError) error("…") }`.
- **Views**: `TextInputLayout` (`Widget.Material3.TextInputLayout.FilledBox|OutlinedBox`, `.Dense`) + `TextInputEditText`; `error`, `helperText`, `app:counterEnabled`, `app:endIconMode="password_toggle|clear_text"`.

## Date pickers

**Docked** (dropdown under a field; medium+), **modal** (calendar dialog), **modal input** (text entry, keyboard-friendly). Single date or range (range is full-screen on compact). Mark today and selected date; limit selectable dates with validators.

- **Compose**: `DatePickerDialog(onDismissRequest, confirmButton) { DatePicker(state = rememberDatePickerState()) }`; `DateRangePicker`; docked: `DatePicker` in a `Popup` under the field; `selectableDates`.
- **Views**: `MaterialDatePicker.Builder.datePicker()` / `.dateRangePicker()` (`setInputMode(INPUT_MODE_TEXT)`, `CalendarConstraints` with `DateValidatorPointForward`).

## Time pickers

Hours and minutes only. **Dial** (in a modal), **input** (keyboard), **scroll** (inline in lists/sheets; Expressive). Follow 12/24-hour system setting; option to switch dial ↔ input.

- **Compose**: `TimePickerDialog(onDismissRequest, confirmButton, title) { TimePicker(state = rememberTimePickerState(is24Hour = DateFormat.is24HourFormat(ctx))) }`; `TimeInput`; scroll: `TimeScroll`. Expressive colors are "vibrant" (`VibrantTimePickerDialog`).
- **Views**: `MaterialTimePicker.Builder().setTimeFormat(if (is24h) CLOCK_24H else CLOCK_12H).setInputMode(INPUT_MODE_CLOCK)`.

## Scroll fields

Pick a unit value by scrolling (scroll mode) or typing (input mode); sizes small (1–2 digits), medium (3), large (4); finite or infinitely looping; combine several for compound values (hours + minutes, feet + inches).

- **Compose**: `ScrollField(state = rememberScrollFieldState(itemCount = 60), contentDescription = "Minutes")`.
- **Views**: none — host the Compose one in `ComposeView`.
