#!/usr/bin/env bash
set -eo pipefail
root="${1:-$HOME/android/empty-os}"
mkdir -p "$root"
cd "$root"
case "$PWD" in /mnt/[a-z]/*) echo "Use the Linux filesystem, not a Windows drive mount." >&2; exit 1;; esac
for tool in git repo; do command -v "$tool" >/dev/null || { echo "Missing: $tool" >&2; exit 1; }; done
git lfs version
repo init -u https://github.com/LineageOS/android.git -b lineage-23.2 --git-lfs --no-clone-bundle
repo sync
source build/envsetup.sh
breakfast beyond0lte || { echo "Device setup failed. Follow the official beyond0lte guide, including proprietary blob extraction, then retry breakfast." >&2; exit 1; }
