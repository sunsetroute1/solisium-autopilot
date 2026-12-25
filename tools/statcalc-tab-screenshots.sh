#!/usr/bin/env bash
# Capture distinct StatCalc tab screenshots on Xvfb (1280x900).
# Uses SOLISIUM_OPEN_CALCULATOR and SOLISIUM_STATCALC_TAB (StatCalcTab enum names).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
export SKIKO_RENDER_API=SOFTWARE
DISPLAY_NUM=98
export DISPLAY=:$DISPLAY_NUM
OUT_DIR="${1:-/cursor/stores/bc-fce6707a-e066-48f1-8564-a30f81beb64c/media}"
mkdir -p "$OUT_DIR"

pkill -f "Xvfb :$DISPLAY_NUM" 2>/dev/null || true
pkill -f com.solisium.desktop.MainKt 2>/dev/null || true
Xvfb "$DISPLAY" -screen 0 1280x900x24 -ac &
XVFB_PID=$!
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

capture_tab() {
  local enum_name="$1"
  local file="$2"
  pkill -f com.solisium.desktop.MainKt 2>/dev/null || true
  sleep 1
  SOLISIUM_OPEN_CALCULATOR=1 SOLISIUM_STATCALC_TAB="$enum_name" ./gradlew :desktopApp:run --quiet &
  local app_pid=$!
  if ! wait_for_window; then
    kill "$app_pid" 2>/dev/null || true
    echo "FAIL: no window for tab $enum_name"
    exit 1
  fi
  local wid
  wid=$(head -1 /tmp/solisium-win.txt)
  xdotool windowfocus "$wid" 2>/dev/null || true
  sleep 4
  scrot -o "$OUT_DIR/statcalc-$file"
  echo "Wrote $OUT_DIR/statcalc-$file"
  md5sum "$OUT_DIR/statcalc-$file"
  kill "$app_pid" 2>/dev/null || true
  wait "$app_pid" 2>/dev/null || true
  sleep 2
}

if [[ "${SOLISIUM_ENGINE_TABS_ONLY:-}" == "1" ]]; then
  declare -a TABS=(
    "DamageSimulator:engine-tab-damage-simulator.png"
    "PvpMatchups:engine-tab-pvp-matchups.png"
    "BuildOptimizer:engine-tab-build-optimizer.png"
    "CombatHistory:engine-tab-combat-history.png"
    "PatchRuleset:engine-tab-patch-ruleset.png"
  )
else
  declare -a TABS=(
    "CharacterStats:refactor-tab-character-statistics.png"
    "Equipment:refactor-tab-equipment-breakdown.png"
    "DummyTesting:refactor-tab-dummy-testing.png"
    "PvpProbability:refactor-tab-pvp-probability.png"
    "OpponentProfiles:refactor-tab-opponent-profiles.png"
    "BuildComparison:refactor-tab-build-comparison.png"
    "Formulas:refactor-tab-formula-documentation.png"
    "DamageSimulator:engine-tab-damage-simulator.png"
    "PvpMatchups:engine-tab-pvp-matchups.png"
    "BuildOptimizer:engine-tab-build-optimizer.png"
    "CombatHistory:engine-tab-combat-history.png"
    "PatchRuleset:engine-tab-patch-ruleset.png"
  )
fi

for entry in "${TABS[@]}"; do
  IFS=: read -r enum_name file <<<"$entry"
  capture_tab "$enum_name" "$file"
done

echo "OK — distinct tab captures via SOLISIUM_STATCALC_TAB"