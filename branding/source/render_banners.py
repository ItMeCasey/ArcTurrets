"""Screenshots banner.png and h_*.png section headers from banners.html with headless Chrome."""
import subprocess
import tempfile
from pathlib import Path
from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE.parent / "banners"
CHROME = r"C:\Program Files\Google\Chrome\Application\chrome.exe"
PROFILE = tempfile.mkdtemp(prefix="arcturrets-chrome-")

ASSETS = {
    "banner": (800, 150, 2),
    **{f"h_{k}": (800, 46, 2) for k in ("features", "barrels", "upgrades", "faq")},
}

OUT.mkdir(parents=True, exist_ok=True)
page = (HERE / "banners.html").as_uri()
for name, (w, h, scale) in ASSETS.items():
    target = OUT / f"{name}.png"
    win_h = max(h, 400)
    subprocess.run([
        CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars",
        f"--force-device-scale-factor={scale}",
        "--allow-file-access-from-files", f"--user-data-dir={PROFILE}",
        "--virtual-time-budget=2000",
        f"--window-size={w},{win_h}", f"--screenshot={target}", f"{page}#{name}",
    ], check=True, capture_output=True, timeout=60)
    if win_h != h:
        with Image.open(target) as im:
            cropped = im.crop((0, 0, w * scale, h * scale))
            cropped.load()
        cropped.save(target, optimize=True)
    print("wrote", target.name)
