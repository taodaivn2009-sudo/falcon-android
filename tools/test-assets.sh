#!/usr/bin/env bash
# Run on Android ARM64 with clang++, zip, and the already verified Falcon and stb sources.
set -euo pipefail
cd "$(dirname "$0")/.."
src="${1:?Pass the upstream Falcon source directory}"
inc="${2:?Pass the directory containing stb_image.h and stb_image_write.h}"
out="$(mktemp -d "${TMPDIR:?}/falcon-assets.XXXXXXXX")"
trap 'rm -rf "$out"' EXIT
(cd examples && zip -q -X "$out/snow.zip" falcon.json)
clang++ -std=c++20 -I"$src/include" -I"$inc" -ffunction-sections -fdata-sections \
  tests/upstream_assets.cpp "$src/src/assets/zip_archive.cpp" "$src/src/assets/nbt.cpp" \
  "$src/src/assets/image.cpp" "$src/src/platform/mapped_file.cpp" \
  -Wl,--gc-sections -o "$out/test"
"$out/test" "$out/snow.zip"
