#!/usr/bin/env bash
# Decodes the release keystore from secrets into $RUNNER_TEMP and exports ANDROID_KEYSTORE_PATH.
# Fails loudly when a secret is missing so an unsigned APK is never published.
set -euo pipefail
for name in ANDROID_KEYSTORE_BASE64 ANDROID_KEYSTORE_PASSWORD ANDROID_KEY_ALIAS ANDROID_KEY_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "::error::Repository secret $name is not set; see AGENTS.md (Releases)."
    exit 1
  fi
done
path="$RUNNER_TEMP/release.jks"
echo "$ANDROID_KEYSTORE_BASE64" | base64 --decode > "$path"
echo "ANDROID_KEYSTORE_PATH=$path" >> "$GITHUB_ENV"
