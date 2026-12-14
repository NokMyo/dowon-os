#!/usr/bin/env python3
"""Stage integration into a dedicated LineageOS source checkout; fail on unexpected upstream layout."""
from pathlib import Path
import shutil
import subprocess
import sys

root = Path(sys.argv[1]).resolve()
project = Path(__file__).resolve().parents[2]
apk = Path(sys.argv[2]).resolve()
product = root / "device/samsung/beyond0lte/lineage_beyond0lte.mk"
bootbp = root / "vendor/lineage/bootanimation/Android.bp"
dest = root / "vendor/emptyos"
assert (root / ".repo").is_dir(), "Not a repo source checkout"
assert apk.is_file(), "HOME component APK missing"
text = product.read_text()
assert "PRODUCT_DEVICE := beyond0lte" in text, "Unexpected device product"
old = 'src: ":gen-bootanimation.zip",'
new = 'src: "empty-os-bootanimation.zip",'
bp = bootbp.read_text()
assert bp.count(old) + bp.count(new) == 1, "Unexpected upstream boot animation module"
dest.mkdir(parents=True, exist_ok=True)
for name in ["Android.bp", "empty-os.mk"]:
    shutil.copy2(project / "rom/product" / name, dest / name)
shutil.copy2(apk, dest / "EmptyOsHome.apk")
subprocess.run([sys.executable, str(project / "rom/scripts/bootanimation.py"), str(bootbp.parent / "empty-os-bootanimation.zip")], check=True)
hook = "$(call inherit-product, vendor/emptyos/empty-os.mk)"
if hook not in text:
    product.write_text(text.rstrip() + "\n\n# empty-os integration\n" + hook + "\n")
if old in bp:
    bootbp.write_text(bp.replace(old, new))
print("Staged empty-os HOME and boot animation in " + str(root))
