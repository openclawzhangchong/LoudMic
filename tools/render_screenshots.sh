#!/usr/bin/env bash
# 生成 docs/preview/*.html 并用 Edge 无头模式渲染为 PNG。
# 需要：Python 3、Microsoft Edge（或改用 Chrome，修改 EDGE 变量即可）。
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
ROOT_WIN="$(cygpath -m "$ROOT" 2>/dev/null || echo "$ROOT")"
EDGE="${EDGE:-C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe}"

mkdir -p "$ROOT/docs/screenshots" "$ROOT/build/edge-profile"
python "$ROOT/tools/make_previews.py"

shot() { # <html> <png> <scale> <w> <h>
  "$EDGE" --headless=new --disable-gpu --hide-scrollbars --no-first-run --no-default-browser-check \
    --user-data-dir="$ROOT_WIN/build/edge-profile" \
    --force-device-scale-factor="$3" --window-size="$4,$5" \
    --screenshot="$ROOT_WIN/$2" "file:///$ROOT_WIN/$1" >/dev/null 2>&1
}

shot docs/preview/01-connected-stopped.html docs/screenshots/01-connected-stopped.png 3 390 844
shot docs/preview/02-running.html           docs/screenshots/02-running.png           3 390 844
shot docs/preview/03-no-bluetooth.html      docs/screenshots/03-no-bluetooth.png      3 390 844
shot docs/preview/banner.html               docs/banner.png                           1.5 1280 560

ls -la "$ROOT/docs/screenshots" "$ROOT/docs/banner.png"
