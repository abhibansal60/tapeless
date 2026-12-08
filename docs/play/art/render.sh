#!/usr/bin/env bash
# Render the Play icon and feature graphic from the SVGs next to this script: docs/play/art/render.sh
set -euo pipefail
cd "$(dirname "$0")"
for f in icon-512:512,512 feature-1024x500:1024,500; do
  name=${f%%:*}; size=${f#*:}
  google-chrome --headless=new --disable-gpu --hide-scrollbars --force-device-scale-factor=1 \
    --default-background-color=00000000 --window-size="$size" --screenshot="$PWD/$name.png" "file://$PWD/$name.svg" 2>/dev/null
done
ls -l ./*.png
