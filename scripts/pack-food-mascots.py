"""Pack authored page-mascot frames without moving or recoloring their shared body."""
from pathlib import Path
import os
import sys
import tempfile
import time

from PIL import Image

TILE = 360
SUPPORTED = {"toast", "baguette", "croissant", "bagel"}


def pack(name):
    if name not in SUPPORTED:
        raise ValueError("Unknown food mascot")
    sheets = {}
    bounds = []
    for kind in ("directions", "reactions"):
        with Image.open(Path("characters") / name / f"{kind}.png") as source:
            source = source.convert("RGBA")
            if source.size != (TILE * 3, TILE * 3):
                raise ValueError("Expected a 3 by 3 atlas of 360 pixel cells")
            cells = [source.crop((x * TILE, y * TILE, (x + 1) * TILE, (y + 1) * TILE))
                     for y in range(3) for x in range(3)]
        if any(cell.getbbox() is None for cell in cells):
            raise ValueError("A mascot frame is empty")
        sheets[kind] = cells
        bounds.extend(cell.getbbox() for cell in cells)

    # Every frame shares exactly one crop and one resampling grid. Floating
    # expression marks count as content but never resize individual frames.
    left = min(b[0] for b in bounds)
    top = min(b[1] for b in bounds) - 8
    right = max(b[2] for b in bounds)
    bottom = max(b[3] for b in bounds)
    side = max(right - left + 16, round((bottom - top) / .93))
    crop_left = round((left + right - side) / 2)
    crop_top = bottom - round(.93 * side)
    crop = (crop_left, crop_top, crop_left + side, crop_top + side)
    dest = Path(os.environ.get("MASCOT_DEST", "public/mascots"))
    dest.mkdir(parents=True, exist_ok=True)
    staged = []
    try:
        for kind, cells in sheets.items():
            atlas = Image.new("RGBA", (TILE * 3, TILE * 3))
            for i, cell in enumerate(cells):
                frame = cell.crop(crop).resize((TILE, TILE), Image.Resampling.LANCZOS)
                atlas.paste(frame, ((i % 3) * TILE, (i // 3) * TILE))
            fd, tmp = tempfile.mkstemp(suffix=".webp", dir=dest)
            os.close(fd)
            staged.append((Path(tmp), dest / f"{name}-{kind}.webp"))
            # Lossy WebP gives identical bread colors different values per cell.
            atlas.save(tmp, "WEBP", lossless=True, exact=True, method=6)
            os.chmod(tmp, 0o644)
        for tmp, final in staged:
            # A browser or Windows scanner can briefly hold a served atlas open.
            for attempt in range(8):
                try:
                    os.replace(tmp, final)
                    break
                except PermissionError:
                    if attempt == 7:
                        raise
                    time.sleep(.1 * (attempt + 1))
            print(f"  {final.name}: {final.stat().st_size // 1024} KB, lossless, shared crop {crop}")
    finally:
        for tmp, _ in staged:
            tmp.unlink(missing_ok=True)


if __name__ == "__main__":
    pack(sys.argv[1])
