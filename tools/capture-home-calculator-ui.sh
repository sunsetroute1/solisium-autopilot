#!/usr/bin/env bash
# Home name field + calculator hover tips for project media folder.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export SKIKO_RENDER_API=SOFTWARE
DISPLAY_NUM=97
export DISPLAY=:$DISPLAY_NUM
OUT_DIR="${1:-/cursor/stores/bc-fce6707a-e066-48f1-8564-a30f81beb64c/media}"
mkdir -p "$OUT_DIR"

pkill -f "Xvfb :$DISPLAY_NUM" 2>/dev/null || true
pkill -f com.solisium.desktop.MainKt 2>/dev/null || true
Xvfb "$DISPLAY" -screen 0 1280x900x24 -ac &
trap 'kill $XVFB_PID 2>/dev/null || true; pkill -f com.solisium.desktop.MainKt 2>/dev/null || true' EXIT
sleep 1

wait_for_window() {
  for _ in $(seq 1 90); do
    if xdotool search --name "Solisium Autopilot" >/tmp/solisium-win.txt 2>/dev/null && [[ -s /tmp/solisium-win.txt ]]; then
      return 0
    fi
    sleep 2
  done
  return 1
}

capture() {
  local env_extra=("$@")
  pkill -f com.solisium.desktop.MainKt 2>/dev/null || true
  sleep 1
  env "${env_extra[@]}" ./gradlew :desktopApp:run --quiet &
  local app_pid=$!
  if ! wait_for_window; then
    kill "$app_pid" 2>/dev/null || true
    echo "FAIL: no window"
    exit 1
  fi
  local wid
  wid=$(head -1 /tmp/solisium-win.txt)
  xdotool windowfocus "$wid" 2>/dev/null || true
  sleep 4
  kill "$app_pid" 2>/dev/null || true
  wait "$app_pid" 2>/dev/null || true
}

# Home with sample name in field
./gradlew :desktopApp:compileKotlin --quiet
SOLISIUM_OPEN_HOME=1 SOLISIUM_SHEET_OWNER_NAME="Alex" ./gradlew :desktopApp:run --quiet &
app_pid=$!
wait_for_window || exit 1
wid=$(head -1 /tmp/solisium-win.txt)
xdotool windowfocus "$wid"
sleep 4
scrot -o "$OUT_DIR/home-sheet-owner-name-field.png"
echo "Wrote $OUT_DIR/home-sheet-owner-name-field.png"
kill "$app_pid" 2>/dev/null || true
wait "$app_pid" 2>/dev/null || true
sleep 2

# Calculator with one forced hover tip overlay (layout unchanged)
SOLISIUM_OPEN_CALCULATOR=1 SOLISIUM_STATCALC_TAB=PvpProbability SOLISIUM_FORCE_HOVER_TIP=PvpProbability ./gradlew :desktopApp:run --quiet &
app_pid=$!
wait_for_window || exit 1
wid=$(head -1 /tmp/solisium-win.txt)
xdotool windowfocus "$wid"
sleep 5
scrot -o "$OUT_DIR/calculator-tab-hover-tips.png"
echo "Wrote $OUT_DIR/calculator-tab-hover-tips.png"
kill "$app_pid" 2>/dev/null || true
wait "$app_pid" 2>/dev/null || true

echo "OK"