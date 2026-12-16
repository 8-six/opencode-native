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
ban '\bFilterChip\(' 'use OcButtonGroup for exclusive filters or OcToggleChip'
exit "$fail"
