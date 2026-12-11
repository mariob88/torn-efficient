#!/usr/bin/env bash
# Optimizes raw screenshots: crop status bar, resize to max 900px width, convert to WebP quality 82, strip metadata.
set -euo pipefail

RAW_DIR="${1:-raw}"
OUT_DIR="${2:-../src/assets/screenshots}"

if [[ ! -d "$RAW_DIR" ]]; then
  echo "Usage: $0 <raw-dir> [out-dir]"
  echo "Default raw-dir: raw, out-dir: ../src/assets/screenshots"
  exit 1
fi

mkdir -p "$OUT_DIR"

command -v magick >/dev/null 2>&1 || command -v convert >/dev/null 2>&1 || {
  echo "Error: ImageMagick (magick or convert) not found." >&2
  exit 1
}

IM_CMD="magick"
command -v magick >/dev/null 2>&1 || IM_CMD="convert"

for img in "$RAW_DIR"/*.png; do
  [[ -f "$img" ]] || continue
  base=$(basename "$img" .png)
  out="$OUT_DIR/${base}.webp"
  echo "Processing $img -> $out"
  # Crop status bar (approx 72px on Android), resize to max 900px width, WebP q82, strip metadata
  $IM_CMD "$img" -gravity North -chop 0x72 -resize '900x>' -quality 82 -strip "$out"
done

echo "✅ Optimized screenshots saved to $OUT_DIR"