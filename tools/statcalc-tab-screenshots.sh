#!/usr/bin/env bash
# Capture distinct StatCalc tab screenshots on Xvfb (1280x900).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
chmod +x gradlew
export SKIKO_RENDER_API=SOFTWARE
DISPLAY_NUM=98
export DISPLAY=:$DISPLAY_NUM
pkill -f "Xvfb :$DISPLAY_NUM" 2>/dev/null || true
Xvfb "$DISPLAY" -screen 0 1280x900x24 -ac &
XVFB_PID=$!
trap 'kill $XVFB_PID 2>/dev/null || true; pkill -f com.solisium.desktop.MainKt 2>/dev/null || true' EXIT
sleep 1

OUT_DIR="${1:-/cursor/stores/bc-fce6707a-e066-48f1-8564-a30f81beb64c/media}"
mkdir -p "$OUT_DIR"

./gradlew :desktopApp:run --quiet &
APP_PID=$!
for i in $(seq 1 120); do
  if xdotool search --name "Solisium Autopilot" >/tmp/solisium-win.txt 2>/dev/null && [[ -s /tmp/solisium-win.txt ]]; then
    break
  fi
  sleep 2
done
WID=$(head -1 /tmp/solisium-win.txt)
if [[ -z "${WID:-}" ]]; then
  echo "FAIL: no Solisium window"
  exit 1
fi
xdotool windowfocus "$WID" 2>/dev/null || true
sleep 2

click_win() {
  xdotool mousemove --window "$WID" "$1" "$2"
  sleep 0.15
  xdotool click 1
  sleep 0.2
}

# Left nav → Calculator (verified on 1280x900)
click_win 55 488
sleep 2

# Tab strip client coords on 1280x900 (calibrated on Xvfb)
TAB_Y=278
declare -a CAPTURES=(
  "tab-equipment.png:405"
  "tab-attributes.png:498"
  "tab-combat-probability.png:608"
  "tab-diminishing-returns.png:748"
  "tab-opponent-profile.png:888"
  "tab-build-comparison.png:1040"
  "tab-formula-reference.png:1160"
)

for entry in "${CAPTURES[@]}"; do
  IFS=: read -r file x <<<"$entry"
  click_win "$x" "$TAB_Y"
  sleep 2
  scrot -o "$OUT_DIR/statcalc-$file"
  echo "Wrote $OUT_DIR/statcalc-$file"
done

kill "$APP_PID" 2>/dev/null || true
wait "$APP_PID" 2>/dev/null || true
echo "OK"