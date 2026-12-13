"""Crops the downloaded paintings to a wide frame around the key figures and
saves them as WebP for the app. Usage: prepare_paintings.py <download dir> <drawable-nodpi dir>"""
import os, sys
from PIL import Image

# name: (vertical focus as a fraction of the height, border to trim as a fraction)
FOCUS = {
    "annunciation": (0.45, 0.02), "visitation": (0.33, 0), "nativity": (0.5, 0),
    "presentation": (0.45, 0.04), "finding": (0.45, 0),
    "agony": (0.34, 0), "scourging": (0.4, 0), "crowning": (0.45, 0),
    "carrying": (0.3, 0), "crucifixion": (0.28, 0),
    "resurrection": (0.3, 0), "ascension": (0.45, 0), "pentecost": (0.4, 0),
    "assumption": (0.33, 0), "coronation": (0.35, 0),
    "baptism": (0.55, 0), "cana": (0.45, 0), "proclamation": (0.4, 0),
    "transfiguration": (0.35, 0), "eucharist": (0.5, 0),
}
RATIO = 1.6  # width / height
src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)
files = {os.path.splitext(f)[0]: f for f in os.listdir(src)}
for name, (focus, trim) in FOCUS.items():
    im = Image.open(os.path.join(src, files[name])).convert("RGB")
    w, h = im.size
    im = im.crop((int(w * trim), int(h * trim), int(w * (1 - trim)), int(h * (1 - trim))))
    w, h = im.size
    if w / h < RATIO:  # tall: keep full width, choose a band of the height
        ch = int(w / RATIO)
        top = min(max(int(h * focus - ch / 2), 0), h - ch)
        im = im.crop((0, top, w, top + ch))
    else:  # wide: keep full height, centre horizontally
        cw = int(h * RATIO)
        left = (w - cw) // 2
        im = im.crop((left, 0, left + cw, h))
    im = im.resize((1200, 750), Image.LANCZOS)
    path = os.path.join(out, f"mystery_{name}.webp")
    im.save(path, "WEBP", quality=80, method=6)
    print(f"{name:15} {os.path.getsize(path)//1024:4} KB")
