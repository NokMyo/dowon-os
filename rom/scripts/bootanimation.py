#!/usr/bin/env python3
"""Generate a simple stored Android bootanimation ZIP without external assets."""
import pathlib
import subprocess
import sys
import tempfile
import zipfile

out = pathlib.Path(sys.argv[1]).resolve()
out.parent.mkdir(parents=True, exist_ok=True)
with tempfile.TemporaryDirectory() as tmp:
    tmp = pathlib.Path(tmp)
    frames = []
    for i in range(24):
        # Pulse a small line beneath a fixed monochrome wordmark.
        shade = int(95 + 140 * (1 - abs(i - 12) / 12))
        frame = tmp / f"{i:05}.png"
        subprocess.run(["convert", "-size", "1140x540", "xc:#08090b",
                        "-gravity", "center", "-font", "DejaVu-Sans",
                        "-pointsize", "64", "-fill", "#eeeeee",
                        "-annotate", "+0-14", "empty-os",
                        "-gravity", "northwest", "-fill", f"rgb({shade},{shade},{shade})",
                        "-draw", "roundrectangle 520,330 620,334 2,2",
                        "-rotate", "90", "-strip", "PNG24:" + str(frame)], check=True)
        frames.append(frame)
    with zipfile.ZipFile(out, "w", compression=zipfile.ZIP_STORED) as z:
        z.writestr("desc.txt", "540 1140 24\np 0 0 part0\n")
        for frame in frames:
            z.write(frame, "part0/" + frame.name)
    with zipfile.ZipFile(out) as z:
        assert z.testzip() is None
