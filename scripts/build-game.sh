#!/usr/bin/env bash
# Build a standalone release binary. Usage:
#   bash scripts/build-game.sh                 # -> dist/jolt-raylib
#   ENTRY=l03-game OUT=dist/my-game bash scripts/build-game.sh --opt
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"

if [[ ! -f native/libraylib.so || ! -f native/libraylib.a ]]; then
  bash scripts/build-raylib.sh
fi

mkdir -p dist
exec env JOLT_CC="$ROOT/scripts/cc-raylib" \
  jolt build -m "${ENTRY:-l02-input}" -o "${OUT:-dist/jolt-raylib}" "$@"
