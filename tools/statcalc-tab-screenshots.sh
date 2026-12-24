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
xdotool windowactivate --sync "$WID"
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

# Tab strip (client coords): row ~y=278; scroll right for last tabs
scroll_tabs_right() {
  xdotool mousemove --window "$WID" 900 278
  for _ in $(seq 1 6); do
    xdotool click --repeat 2 5
    sleep 0.1
  done
}

declare -a CAPTURES=(
  "tab-equipment.png:405:278"
  "tab-attributes.png:505:278"
  "tab-combat-probability.png:620:278"
  "tab-diminishing-returns.png:770:278"
  "tab-opponent-profile.png:920:278"
)

for entry in "${CAPTURES[@]}"; do
  IFS=: read -r file x y <<<"$entry"
  click_win "$x" "$y"
  sleep 1.8
  scrot -o "$OUT_DIR/statcalc-$file"
  echo "Wrote $OUT_DIR/statcalc-$file"
done

scroll_tabs_right
click_win 1080 278
sleep 1.8
scrot -o "$OUT_DIR/statcalc-tab-build-comparison.png"
echo "Wrote $OUT_DIR/statcalc-tab-build-comparison.png"

scroll_tabs_right
click_win 1180 278
sleep 1.8
scrot -o "$OUT_DIR/statcalc-tab-formula-reference.png"
echo "Wrote $OUT_DIR/statcalc-tab-formula-reference.png"

kill "$APP_PID" 2>/dev/null || true
wait "$APP_PID" 2>/dev/null || true
echo "OK"