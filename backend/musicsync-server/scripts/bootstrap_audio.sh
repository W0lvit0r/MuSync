#!/usr/bin/env bash
set -euo pipefail

BASE="/app/data"
BUCKET="https://cdn.example.com"

for DIR in music ambience soundboard; do
  if [ ! -d "$BASE/$DIR" ]; then
    echo "Downloading $DIR..."
    mkdir -p "$BASE/$DIR"

    wget -r -nH --cut-dirs=1 \
      --no-parent \
      --reject "index.html*" \
      "$BUCKET/$DIR/"
  else
    echo "$DIR already present, skipping"
  fi
done