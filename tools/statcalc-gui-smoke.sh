#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
chmod +x gradlew
export SKIKO_RENDER_API=SOFTWARE
DISPLAY_NUM=99
export DISPLAY=:$DISPLAY_NUM
Xvfb "$DISPLAY" -screen 0 1280x900x24 -ac &
XVFB_PID=$!
trap 'kill $XVFB_PID 2>/dev/null || true; pkill -f com.solisium.desktop.MainKt 2>/dev/null || true' EXIT
sleep 1
./gradlew :desktopApp:run --quiet &
APP_PID=$!
for i in $(seq 1 90); do
  if xdotool search --name "Solisium" >/tmp/win.txt 2>/dev/null && [[ -s /tmp/win.txt ]]; then
    break
  fi
  sleep 2
done
WID=$(head -1 /tmp/win.txt)
if [[ -z "${WID:-}" ]]; then
  echo "FAIL: no Solisium window"
  exit 1
fi
xdotool windowactivate "$WID"
sleep 2
OUT_DIR="/opt/cursor/artifacts"
mkdir -p "$OUT_DIR"
scrot -o "$OUT_DIR/statcalc-01-home.png"
# Nav rail "Calculator" is roughly lower-left; click at 60,420
xdotool mousemove --window "$WID" 60 420 click 1
sleep 2
scrot -o "$OUT_DIR/statcalc-02-calculator.png"
# Equipment tab ~ x 450 y 180
xdotool mousemove --window "$WID" 500 195 click 1
sleep 1
scrot -o "$OUT_DIR/statcalc-03-equipment.png"
# Attributes tab
xdotool mousemove --window "$WID" 620 195 click 1
sleep 1
scrot -o "$OUT_DIR/statcalc-04-attributes.png"
# Diminishing returns tab
xdotool mousemove --window "$WID" 900 195 click 1
sleep 1
scrot -o "$OUT_DIR/statcalc-05-diminishing.png"
echo "OK window=$WID"
kill $APP_PID 2>/dev/null || true
wait $APP_PID 2>/dev/null || true