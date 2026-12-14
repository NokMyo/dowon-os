#!/usr/bin/env bash
set -eo pipefail
project="$(cd "$(dirname "$0")/../.." && pwd)"
root="$(realpath "${1:-$HOME/android/empty-os}")"
test -f "$root/build/envsetup.sh"
test -f "$root/device/samsung/beyond0lte/lineage_beyond0lte.mk"
test -f "$root/vendor/samsung/beyond0lte/beyond0lte-vendor.mk" || { echo "Missing proprietary blobs; see rom/README.md" >&2; exit 1; }
cd "$project"
gradle --no-daemon :app:assembleDebug
python3 rom/scripts/integrate.py "$root" "$project/app/build/outputs/apk/debug/app-debug.apk"
cd "$root"
source build/envsetup.sh
# Avoid selecting a generic emulator or another Samsung variant.
breakfast beyond0lte
brunch beyond0lte
out="$root/out/target/product/beyond0lte"
# Use the exact package produced by upstream bacon.mk.
version="$(get_build_var LINEAGE_VERSION)"
test -n "$version"
zip="$out/lineage-$version.zip"
if [[ ! -f "$zip" ]]; then
    echo "Expected Lineage OTA package not present; inspect successful brunch output in $out." >&2
    exit 1
fi
stamp="$(date -u +%Y%m%d-%H%M%S)"
dist="$project/rom-dist/$stamp"
mkdir -p "$dist"
cp -L "$zip" "$dist/empty-os-0.0.1-beyond0lte.zip"
if [[ -f "$out/recovery.img" ]]; then cp "$out/recovery.img" "$dist/"; fi
repo manifest -r -o "$dist/lineage-manifest.xml"
git -C "$project" rev-parse HEAD > "$dist/empty-os-source-commit.txt"
(cd "$dist" && sha256sum *.zip *.xml *.txt $(test -f recovery.img && echo recovery.img || true) > SHA256SUMS)
echo "Development ROM output: $dist"
