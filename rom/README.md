# empty-os ROM (beyond0lte)

Target: Galaxy S10e Exynos SM-G970N / SM-G970F / SM-G970F/DS.
Base: LineageOS lineage-23.2 (Android 16), userdebug development build.
This is ROM build integration source, not an already compiled or tested ROM.

Use Ubuntu x86_64 (native or WSL2, Linux filesystem under the home directory, not /mnt/c). Official guide recommends 64 GB RAM and 400 GB storage for LineageOS 21+. More disk may be required. Set git user.name/user.email and install Git LFS. Follow the official dependency/SDK instructions:
https://lineageos.github.io/lineage_wiki/devices/beyond0lte/build/

The local machine needs repo, git, git-lfs, Python 3, ImageMagick, JDK 17, Gradle 8.9 and Android SDK 35 to compile the HOME component from this repository. The full OS toolchain comes from upstream.

## Build sequence

From this repository:
```bash
bash rom/scripts/sync.sh "$HOME/android/empty-os"
```
This initializes and syncs LineageOS and attempts device dependency setup. If breakfast cannot finish because proprietary vendor files are missing, follow the official extraction guide (from an official matching installation ZIP or device); then retry breakfast. Do not flash any generated image until all checks and device-specific installation requirements are met.

```bash
bash rom/scripts/build.sh "$HOME/android/empty-os"
```

The script compiles the existing HOME source, stages its APK as a normal preinstalled product app via Soong, creates a minimal empty-os boot animation and hooks the device product into the build. It then invokes the actual LineageOS brunch target and copies the generated installer ZIP, recovery image (if present), checksum and source manifest to a new local output directory. No flashing is performed. This first integration keeps the upstream launcher, Settings and hardware stack as fallback; default HOME selection may be required on first boot. No privileged permissions, bootloader logo changes, kernel security changes or signing keys are included. The build uses upstream development signing; final releases need proper signing. The reference UI is still under development. Boot animation orientation and actual boot are not validated.

The script edits only explicitly marked product include and the bootanimation source line in the dedicated LineageOS worktree. Review git diffs; re-run after upstream sync. Do not use a worktree with unrelated modifications. Upstream device identity stays unchanged for compatibility; the output filename and boot animation identify empty-os. Existing Android application ID is retained. This is not an emulator image; an emulator-specific product will be a separate target.
