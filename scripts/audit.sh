#!/usr/bin/env bash
# Component rules: things that must go through core/ui components. Run by scripts/check.sh and CI.
set -euo pipefail
cd "$(dirname "$0")/.."
fail=0
ban() { # ban PATTERN MESSAGE
  if rg -n --type kotlin -g '!build' -g '!core/ui/**' "$1" . ; then echo "audit: $2" >&2; fail=1; fi
}
ban '\bTextButton\(' 'use OcButton (no ghost buttons)'
ban '\bListItem\(' 'use OcRow/OcSettingRow'
ban '\bTopAppBar\(' 'use OcTopBar'
ban '\bAlertDialog\(' 'use OcConfirmDialog'
exit "$fail"
