"""Generates 3 pixel-art 32x32 icon options + all export sizes for Arc Turrets in the ItMeCasey studio frame."""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent.parent / "icon"
OUT.mkdir(parents=True, exist_ok=True)

BG = (15, 14, 26, 255)
FRAME = (24, 22, 38, 255)
TOP_BEVEL = (58, 54, 88, 255)
BOT_BEVEL = (46, 42, 70, 255)
METAL = (66, 70, 82, 255)
TRIM = (112, 118, 134, 255)
DARK = (32, 34, 44, 255)
COPPER = (186, 108, 60, 255)
CYAN = (46, 196, 214, 255)
CYAN_HI = (180, 246, 255, 255)
AMBER = (255, 162, 31, 255)
GOLD = (214, 174, 72, 255)
RED = (240, 84, 62, 255)

def base_frame():
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # Stepped rounded square
    d.rectangle([2, 0, 29, 31], fill=FRAME)
    d.rectangle([0, 2, 31, 29], fill=FRAME)
    d.rectangle([1, 1, 30, 30], fill=FRAME)
    # Top/left & bottom/right bevel
    d.line([(2, 0), (29, 0)], fill=TOP_BEVEL)
    d.line([(0, 2), (0, 29)], fill=TOP_BEVEL)
    d.line([(2, 31), (29, 31)], fill=BOT_BEVEL)
    d.line([(31, 2), (31, 29)], fill=BOT_BEVEL)
    d.rectangle([3, 3, 28, 28], fill=BG)
    return img, d

def option_1_railgun():
    """Iconic side-profile Arc Railgun turret with glowing cyan core and beam tip."""
    img, d = base_frame()
    # Plinth
    d.rectangle([6, 23, 25, 26], fill=DARK)
    d.rectangle([7, 21, 24, 24], fill=METAL)
    d.rectangle([9, 19, 22, 21], fill=TRIM)
    d.rectangle([10, 17, 21, 19], fill=COPPER)
    # Yoke + head
    d.rectangle([11, 11, 18, 17], fill=METAL)
    d.rectangle([13, 12, 16, 15], fill=CYAN)
    d.point([(14, 13)], fill=CYAN_HI)
    # Twin long rail barrels extending right
    d.rectangle([18, 10, 27, 12], fill=TRIM)
    d.rectangle([18, 14, 27, 16], fill=TRIM)
    d.rectangle([18, 13, 26, 13], fill=CYAN)
    d.rectangle([26, 12, 28, 14], fill=CYAN_HI)
    # Copper coil rings
    d.rectangle([20, 10, 21, 16], fill=COPPER)
    d.rectangle([24, 10, 25, 16], fill=COPPER)
    return img

def option_2_siege():
    """Heavy Siege Cannon silhouette with huge amber/cyan blast core."""
    img, d = base_frame()
    d.rectangle([5, 22, 26, 26], fill=METAL)
    d.rectangle([6, 20, 25, 22], fill=GOLD)
    d.rectangle([8, 14, 19, 20], fill=DARK)
    d.rectangle([9, 12, 18, 19], fill=METAL)
    d.rectangle([10, 14, 16, 17], fill=COPPER)
    # Oversized barrel angled up-right
    d.rectangle([16, 9, 25, 14], fill=TRIM)
    d.rectangle([18, 10, 24, 13], fill=DARK)
    d.rectangle([19, 11, 26, 12], fill=CYAN)
    d.rectangle([25, 9, 28, 14], fill=CYAN_HI)
    d.rectangle([26, 10, 27, 13], fill=CYAN)
    return img

def option_3_crosshair():
    """Glowing cyan tactical reticle framing a turret core."""
    img, d = base_frame()
    # Reticle ring
    d.ellipse([6, 6, 25, 25], outline=CYAN, width=2)
    # Crosshair ticks
    d.line([(15, 4), (16, 4)], fill=CYAN_HI)
    d.line([(15, 5), (16, 7)], fill=CYAN_HI)
    d.line([(15, 24), (16, 27)], fill=CYAN_HI)
    d.line([(4, 15), (7, 16)], fill=CYAN_HI)
    d.line([(24, 15), (27, 16)], fill=CYAN_HI)
    # Center turret hub
    d.rectangle([11, 17, 20, 21], fill=METAL)
    d.rectangle([13, 13, 18, 17], fill=COPPER)
    d.rectangle([14, 14, 17, 17], fill=CYAN_HI)
    return img

def main():
    opts = {
        "option_1": option_1_railgun(),
        "option_2": option_2_siege(),
        "option_3": option_3_crosshair(),
    }
    for name, img in opts.items():
        img.resize((256, 256), Image.NEAREST).save(OUT / f"{name}.png")

    # Export primary set from option_1 (Casey can swap to option_2 or option_3 anytime)
    primary = opts["option_1"]
    for size in (32, 128, 256, 512, 1024):
        primary.resize((size, size), Image.NEAREST).save(OUT / f"icon_{size}.png")
    primary.save(OUT / "icon.png")

    # Also update mod root icon.png (128x128)
    primary.resize((128, 128), Image.NEAREST).save(
        Path(__file__).resolve().parent.parent.parent / "common/src/main/resources/icon.png"
    )

    # Crisp SVG export
    svg_lines = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 32 32" shape-rendering="crispEdges">']
    px = primary.load()
    for y in range(32):
        for x in range(32):
            r, g, b, a = px[x, y]
            if a > 0:
                svg_lines.append(f'<rect x="{x}" y="{y}" width="1" height="1" fill="#{r:02x}{g:02x}{b:02x}"/>')
    svg_lines.append("</svg>")
    (OUT / "icon.svg").write_text("\n".join(svg_lines), encoding="utf-8")
    print("Generated 3 icon options + 32/128/256/512/1024/svg in", OUT)

if __name__ == "__main__":
    main()
