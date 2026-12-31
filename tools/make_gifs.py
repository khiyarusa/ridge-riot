#!/usr/bin/env python3
"""Assemble GIF evidence from PNG frames rendered by ScreenshotSmokeTest.

Usage: python3 tools/make_gifs.py [frames_dir] [out_dir]
"""
import sys
from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parent.parent
frames_root = Path(sys.argv[1]) if len(sys.argv) > 1 else root / "app" / "build" / "gif-frames"
out_dir = Path(sys.argv[2]) if len(sys.argv) > 2 else root / "docs" / "rebuild" / "screenshots"
out_dir.mkdir(parents=True, exist_ok=True)

for folder in sorted(p for p in frames_root.iterdir() if p.is_dir()):
    frames = sorted(folder.glob("*.png"))
    if not frames:
        continue
    images = [Image.open(f).convert("P", palette=Image.ADAPTIVE, colors=192) for f in frames]
    out = out_dir / f"{folder.name}.gif"
    images[0].save(
        out,
        save_all=True,
        append_images=images[1:],
        duration=100,
        loop=0,
        optimize=True,
        disposal=2,
    )
    print(f"{out.relative_to(root)}: {len(images)} frames, {out.stat().st_size} B")
