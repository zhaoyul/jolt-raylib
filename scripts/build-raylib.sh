#!/usr/bin/env bash
# Rebuild native/libraylib.so (Linux) or libraylib.dylib (macOS) from the
# pinned upstream source.
set -euo pipefail

VERSION=6.0
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$ROOT/vendor/raylib-$VERSION"
case "$(uname -s)" in
  Darwin*) SHARED_LIB=libraylib.dylib; JOBS="$(sysctl -n hw.ncpu)" ;;
  *)       SHARED_LIB=libraylib.so;    JOBS="$(nproc)" ;;
esac

if [[ ! -f "$SRC/CMakeLists.txt" ]]; then
  mkdir -p "$ROOT/vendor"
  echo "downloading raylib $VERSION ..."
  curl -fsSL --retry 5 --retry-all-errors \
    "https://codeload.github.com/raysan5/raylib/tar.gz/refs/tags/$VERSION" \
    -o "$ROOT/vendor/raylib-$VERSION.tar.gz"
  tar -xzf "$ROOT/vendor/raylib-$VERSION.tar.gz" -C "$ROOT/vendor"
fi

# Shared copy for `jolt run` / nREPL.
cmake -S "$SRC" -B "$SRC/build" \
  -DCMAKE_BUILD_TYPE=Release \
  -DBUILD_SHARED_LIBS=ON \
  -DCMAKE_POSITION_INDEPENDENT_CODE=ON
cmake --build "$SRC/build" --target raylib -j"$JOBS"

# Static copy for `jolt build` (baked into the released binary).
cmake -S "$SRC" -B "$SRC/build-static" \
  -DCMAKE_BUILD_TYPE=Release \
  -DBUILD_SHARED_LIBS=OFF \
  -DCMAKE_POSITION_INDEPENDENT_CODE=ON \
  -DBUILD_EXAMPLES=OFF
cmake --build "$SRC/build-static" --target raylib -j"$JOBS"

mkdir -p "$ROOT/native"
cp -L "$SRC/build/raylib/$SHARED_LIB" "$ROOT/native/$SHARED_LIB"
cp -L "$SRC/build-static/raylib/libraylib.a" "$ROOT/native/libraylib.a"
echo "built $ROOT/native/$SHARED_LIB and $ROOT/native/libraylib.a"
