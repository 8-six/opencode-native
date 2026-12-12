#!/usr/bin/env bash
# Safe Android emulator helper for this repo. Usage: scripts/emulator.sh <command>
#   status | start | install | launch | shot <file.png> | logcat | stop
# Safeguards: refuses to start when memory is low, caps the emulator with a cgroup memory limit
# (the kernel kills only the emulator, never the machine), headless, 2 cores, 2 GB guest RAM.
set -euo pipefail

readonly AVD="${EMULATOR_AVD:-oc-test}" # own AVD, so it never collides with another session's emulator
readonly PORT="${EMULATOR_PORT:-5556}"
readonly SERIAL="emulator-${PORT}"
readonly PKG="dev.eightsix.opencode.debug"
readonly MIN_AVAILABLE_MB=6000 # refuse to start below this
readonly STOP_AVAILABLE_MB=3000 # kill the emulator during boot below this
readonly CGROUP_LIMIT="5G"     # 3.5G is too small for a 2 GB guest with software rendering
readonly LOG="/tmp/emulator-${AVD}.log"

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
ANDROID_HOME="$(mise where android-sdk)"
export ANDROID_HOME
export ANDROID_AVD_HOME="${ANDROID_AVD_HOME:-$HOME/.config/.android/avd}"
adb() { mise exec -- adb -s "$SERIAL" "$@"; }
adb_server() { mise exec -- adb "$@"; }

available_mb() { awk '/MemAvailable/ { print int($2 / 1024) }' /proc/meminfo; }
emulator_running() { pgrep -f "[q]emu-system-x86_64.* -avd $AVD" > /dev/null; }

cmd_status() {
  echo "available memory: $(available_mb) MB"
  if emulator_running; then echo "emulator: running"; else echo "emulator: stopped"; fi
  adb_server devices | tail -n +2
}

cmd_start() {
  if emulator_running; then echo "emulator already running"; return 0; fi
  local avail
  avail="$(available_mb)"
  if (( avail < MIN_AVAILABLE_MB )); then
    echo "refusing to start: only ${avail} MB available (need ${MIN_AVAILABLE_MB})." >&2
    echo "Stop Gradle/Kotlin daemons first: ./gradlew --stop" >&2
    return 1
  fi
  adb_server start-server > /dev/null 2>&1 # the emulator must find the adb server when it starts
  : > "$LOG"
  setsid nohup systemd-run --user --scope -p "MemoryMax=${CGROUP_LIMIT}" -p MemorySwapMax=0 \
    nice -n 10 "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -port "$PORT" -no-window -no-audio -no-boot-anim \
    -gpu swiftshader_indirect -no-snapshot -memory 2048 -cores 2 > "$LOG" 2>&1 &
  local i
  for i in $(seq 1 60); do
    if (( $(available_mb) < STOP_AVAILABLE_MB )); then
      echo "low memory during boot, stopping the emulator" >&2
      cmd_stop
      return 1
    fi
    if ! emulator_running && (( i > 3 )); then
      echo "emulator exited; see $LOG" >&2
      return 1
    fi
    if [[ "$(adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" == "1" ]]; then
      echo "booted after about $((i * 6)) s"
      return 0
    fi
    sleep 6
  done
  echo "boot timed out; see $LOG" >&2
  return 1
}

cmd_install() {
  local apk="app/build/outputs/apk/debug/app-debug.apk"
  [[ -f "$apk" ]] || { echo "build it first: ./gradlew :app:assembleDebug" >&2; return 1; }
  adb install -r "$apk"
}

cmd_launch() {
  adb logcat -c
  adb shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 > /dev/null 2>&1
  sleep 8
  adb logcat -d | grep -E 'FATAL EXCEPTION|ANR in' -A8 || echo "no crash in logcat"
  echo "pid: $(adb shell pidof "$PKG" || echo none)"
}

cmd_shot() { adb exec-out screencap -p > "${1:?usage: shot <file.png>}"; }

cmd_stop() {
  adb emu kill > /dev/null 2>&1 || true
  sleep 5
  # Only this script's AVD; the adb server stays up because other sessions may use it.
  if emulator_running; then pkill -f "[q]emu-system-x86_64.* -avd $AVD" || true; fi
  echo "emulator stopped"
}

case "${1:-}" in
  status) cmd_status ;;
  start) cmd_start ;;
  install) cmd_install ;;
  launch) cmd_launch ;;
  shot) shift; cmd_shot "$@" ;;
  logcat) adb logcat -d ;;
  stop) cmd_stop ;;
  *) echo "usage: $0 status|start|install|launch|shot <file.png>|logcat|stop" >&2; exit 2 ;;
esac
