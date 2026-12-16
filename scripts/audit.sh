#!/usr/bin/env bash
# Component rules: things that must go through core/ui components. Run by scripts/check.sh and CI.
set -euo pipefail
if ! command -v rg >/dev/null 2>&1; then
  echo "audit: ripgrep (rg) not found" >&2
  exit 2
fi
root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
fail=0
ban() { # ban PATTERN MESSAGE
  local rc=0
  rg -n --type kotlin -g '!build' -g '!core/ui/**' "$1" . || rc=$?
  case "$rc" in
    0) echo "audit: $2" >&2; fail=1 ;;
    1) ;;
    *) echo "audit: rg failed (exit $rc) for pattern $1" >&2; exit 2 ;;
  esac
}
ban '\bTextButton\(' 'use OcButton (no ghost buttons)'
ban '\bListItem\(' 'use OcRow/OcSettingRow'
ban '\bTopAppBar\(' 'use OcTopBar'
ban '\bAlertDialog\(' 'use OcConfirmDialog'
ban '\b(Outlined|FilledTonal)?Button\(' 'use OcButton'
ban '\bAnimatedVisibility\(' 'use OcCollapsible or OcAnimatedVisibility'
ban 'FontFamily\.Monospace' 'use ocMonoFamily()'
ban '\bDropdownMenu\(' 'use OcMenu/OcMenuItem'
ban '\bDropdownMenuPopup\(' 'use OcMenu'
ban '\bDropdownMenuGroup\(' 'use OcMenuGroup'
ban '\bDropdownMenuItem\(' 'use OcMenuItem'
ban '\bSelectableDropdownMenuItem\(' 'use OcMenuItem'
ban '\bFilterChip\(' 'use OcButtonGroup for exclusive filters or OcToggleChip'
ban '\bSegmentedButton\(' 'use OcButtonGroup or OcToggleChip'
ban '\bToggleButton\(' 'use OcButtonGroup or OcToggleChip'
ban '\bButtonGroup\(' 'use OcButtonGroup'
ban '\bSearchBar\(' 'use OcSearchField'
ban '\bModalBottomSheet\(' 'use OcModalSheet'
ban 'RoundedCornerShape\(' 'use MaterialTheme.shapes, OcShapes or CircleShape'
ban '\bIcons\.' 'use OcIcons'
ban_feature() { # ban_feature PATTERN MESSAGE (feature/app screens only; tokens live in :core:designsystem/:core:ui)
  local rc=0
  rg -n --type kotlin -g '!build' "$1" app feature || rc=$?
  case "$rc" in
    0) echo "audit: $2" >&2; fail=1 ;;
    1) ;;
    *) echo "audit: rg failed (exit $rc) for pattern $1" >&2; exit 2 ;;
  esac
}
ban_feature 'Color\(0x' 'keep raw colours in :core:designsystem or :core:ui tokens'
ban_feature '[0-9]+\.sp\b' 'use typography styles instead of raw sp in screens'
exit "$fail"
