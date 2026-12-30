"""Renders Arc Turrets' icons directly from its own 3D JSON models in the Arc Driller studio style:
high-detail isometric render with shading, dark silhouette rim, and the stepped-corner night tile with cyan glow.

Run from anywhere: python branding/source/make_icon.py
"""
import json
import math
from pathlib import Path

from PIL import Image, ImageChops, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "common/src/main/resources/assets/arcturrets"
OUT = ROOT / "branding/icon"

# Corners of each face as (top left, top right, bottom left), picking low (0) or high (1) end of x, y, z.
FACES = {
    "north": ((1, 1, 0), (0, 1, 0), (1, 0, 0)),
    "south": ((0, 1, 1), (1, 1, 1), (0, 0, 1)),
    "west": ((0, 1, 0), (0, 1, 1), (0, 0, 0)),
    "east": ((1, 1, 1), (1, 1, 0), (1, 0, 1)),
    "up": ((0, 1, 0), (1, 1, 0), (0, 1, 1)),
    "down": ((0, 0, 1), (1, 0, 1), (0, 0, 0)),
}
LIGHT = (-0.35, 0.75, 0.56)


def turn(point, axis, degrees):
    c, s = math.cos(math.radians(degrees)), math.sin(math.radians(degrees))
    p = list(point)
    i, j = [(1, 2), (2, 0), (0, 1)][axis]
    p[i], p[j] = c * point[i] - s * point[j], s * point[i] + c * point[j]
    return p


def load_part(model_rel, y_offset=0.0):
    model = json.loads((ASSETS / model_rel).read_text(encoding="utf-8"))
    tex_ref = model["textures"]["all"].split(":", 1)[-1]
    atlas = Image.open(ASSETS / f"textures/{tex_ref}.png").convert("RGBA")
    return model["elements"], atlas, y_offset


def render_parts(size, parts, rotation=(24, 140, 0), glow_tint=None):
    """parts: list of (elements, atlas, y_offset)"""
    rx, ry, rz = rotation

    def view(p):
        return turn(turn(turn(p, 2, rz), 1, ry), 0, rx)

    quads = []
    for elements, atlas, y_off in parts:
        texels = atlas.load()
        aw, ah = atlas.size
        for element in elements:
            ends = (element["from"], element["to"])
            own = element.get("rotation")
            for name, face in element["faces"].items():
                points = []
                for corner in FACES[name]:
                    p = [ends[corner[k]][k] for k in range(3)]
                    if own:
                        o = own["origin"]
                        p = turn([p[k] - o[k] for k in range(3)], "xyz".index(own["axis"]), own["angle"])
                        p = [p[k] + o[k] for k in range(3)]
                    p[1] += y_off
                    points.append(view([v - 8 for v in p]))
                tl, tr, bl = points
                across = [tr[k] - tl[k] for k in range(3)]
                down = [bl[k] - tl[k] for k in range(3)]
                normal = [
                    down[1] * across[2] - down[2] * across[1],
                    down[2] * across[0] - down[0] * across[2],
                    down[0] * across[1] - down[1] * across[0],
                ]
                length = math.sqrt(sum(v * v for v in normal)) or 1.0
                normal = [v / length for v in normal]
                if normal[2] > 1e-6:
                    shade = 0.62 + 0.46 * max(0.0, sum(normal[k] * LIGHT[k] for k in range(3)))
                    quads.append((tl, across, down, face["uv"], shade, texels, aw, ah))

    corners = [
        (tl[0] + a * across[0] + b * down[0], tl[1] + a * across[1] + b * down[1])
        for tl, across, down, *_ in quads
        for a in (0, 1)
        for b in (0, 1)
    ]
    xs, ys = [c[0] for c in corners], [c[1] for c in corners]
    scale = (size * 0.94) / max(max(xs) - min(xs), max(ys) - min(ys))
    left = size / 2 - scale * (max(xs) + min(xs)) / 2
    top = size / 2 + scale * (max(ys) + min(ys)) / 2

    image = Image.new("RGBA", (size, size))
    out = image.load()
    depth = [[-1e9] * size for _ in range(size)]
    glass = []
    for tl, across, down, uv, shade, texels, aw, ah in quads:
        ox, oy = left + scale * tl[0], top - scale * tl[1]
        ax, ay = scale * across[0], -scale * across[1]
        bx, by = scale * down[0], -scale * down[1]
        det = ax * by - ay * bx
        if abs(det) < 1e-9:
            continue
        px = [ox, ox + ax, ox + bx, ox + ax + bx]
        py = [oy, oy + ay, oy + by, oy + ay + bx]
        py = [oy, oy + ay, oy + by, oy + ay + by]
        y0, y1 = max(0, int(min(py))), min(size, int(max(py)) + 2)
        x0, x1 = max(0, int(min(px))), min(size, int(max(px)) + 2)
        u0, v0, u1, v1 = uv
        du, dv = u1 - u0, v1 - v0
        for y in range(y0, y1):
            dy_base = y + 0.5 - oy
            row_depth = depth[y]
            for x in range(x0, x1):
                dx = x + 0.5 - ox
                a = (dx * by - dy_base * bx) / det
                b = (dy_base * ax - dx * ay) / det
                if not (-0.001 <= a <= 1.001 and -0.001 <= b <= 1.001):
                    continue
                z = tl[2] + a * across[2] + b * down[2]
                if z <= row_depth[x]:
                    continue
                u = (u0 + du * min(max(a, 0.001), 0.999)) / 16.0 * aw
                v = (v0 + dv * min(max(b, 0.001), 0.999)) / 16.0 * ah
                r, g, bl_, alpha = texels[min(aw - 1, int(u)), min(ah - 1, int(v))]
                color = (min(255, int(r * shade)), min(255, int(g * shade)), min(255, int(bl_ * shade)))
                if alpha == 255:
                    row_depth[x] = z
                    out[x, y] = color + (255,)
                elif alpha:
                    glass.append((z, x, y, color, alpha / 255.0))
    for z, x, y, color, share in sorted(glass):
        if z > depth[y][x]:
            under = out[x, y]
            out[x, y] = tuple(int(color[k] * share + under[k] * (1 - share)) for k in range(3)) + (
                int(255 * share + under[3] * (1 - share)),
            )
    return image


def tile(size, glow_pos=(22, 9), glow_rgb=(34, 74, 104)):
    """The ItMeCasey studio night tile with stepped corners and a muzzle glow (exact Arc Driller match)."""
    n = 32
    small = Image.new("RGBA", (n, n))
    for y in range(n):
        for x in range(n):
            cx, cy = min(max(x, 3.5), n - 4.5), min(max(y, 3.5), n - 4.5)
            if math.hypot(x - cx, y - cy) > 4:
                continue
            glow = max(0.0, 1.0 - math.hypot(x - glow_pos[0], y - glow_pos[1]) / 17.0)
            small.putpixel(
                (x, y),
                tuple(int(a + (b - a) * glow) for a, b in zip((24, 22, 38), glow_rgb)) + (255,),
            )
    edge = small.copy()
    for y in range(n):
        for x in range(n):
            if small.getpixel((x, y))[3] and any(
                not (0 <= x + dx < n and 0 <= y + dy < n) or not small.getpixel((x + dx, y + dy))[3]
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
            ):
                edge.putpixel((x, y), (58, 54, 88, 255) if y < n // 2 else (46, 42, 70, 255))
    return edge.resize((size, size), Image.NEAREST)


def compose_icon(art, glow_pos=(22, 9), glow_rgb=(34, 74, 104), max_art=880):
    art = art.crop(art.getbbox())
    art.thumbnail((max_art, max_art), Image.LANCZOS)
    icon = tile(1024, glow_pos=glow_pos, glow_rgb=glow_rgb)
    at = ((1024 - art.width) // 2, (1024 - art.height) // 2)
    mask = Image.new("L", (1024, 1024))
    mask.paste(art.getchannel("A"), at)
    # Bold dark rim so the 3D turret pops off the night tile (matches Arc Driller)
    rim = mask.filter(ImageFilter.MaxFilter(17))
    icon.paste(Image.new("RGBA", icon.size, (8, 7, 14, 255)), (0, 0), ImageChops.multiply(rim, icon.getchannel("A")))
    icon.alpha_composite(art, at)
    return icon


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    mount = load_part("models/block/turret_mount.json", y_offset=0.0)
    railgun = load_part("models/item/railgun_barrel.json", y_offset=4.2)
    missile = load_part("models/item/missile_barrel.json", y_offset=4.2)
    tesla = load_part("models/item/tesla_barrel.json", y_offset=4.2)

    # Rotate so the glowing muzzle aims toward the front-right viewer corner (matching Arc Driller).
    cam = (22, -38, 0)

    print("Rendering option_1 (Railgun Turret)...")
    opt1_raw = render_parts(1024, [mount, railgun], rotation=cam)
    opt1 = compose_icon(opt1_raw, glow_pos=(23, 11), glow_rgb=(34, 82, 114), max_art=890)
    opt1.resize((512, 512), Image.LANCZOS).save(OUT / "option_1.png", optimize=True)

    print("Rendering option_2 (Missile Pod Turret)...")
    opt2_raw = render_parts(1024, [mount, missile], rotation=cam)
    opt2 = compose_icon(opt2_raw, glow_pos=(23, 11), glow_rgb=(98, 62, 34), max_art=890)
    opt2.resize((512, 512), Image.LANCZOS).save(OUT / "option_2.png", optimize=True)

    print("Rendering option_3 (Chain-Tesla Turret)...")
    opt3_raw = render_parts(1024, [mount, tesla], rotation=cam)
    opt3 = compose_icon(opt3_raw, glow_pos=(23, 10), glow_rgb=(32, 92, 124), max_art=890)
    opt3.resize((512, 512), Image.LANCZOS).save(OUT / "option_3.png", optimize=True)

    # Save standalone turret cutout for banners too
    cut = opt1_raw.crop(opt1_raw.getbbox())
    sq = Image.new("RGBA", (max(cut.size),) * 2)
    sq.paste(cut, ((sq.width - cut.width) // 2, (sq.height - cut.height) // 2))
    sq.save(OUT / "turret_cutout.png", optimize=True)

    # Export primary set from option_1 (swap anytime)
    for size in (32, 64, 128, 256, 512, 1024):
        opt1.resize((size, size), Image.LANCZOS).save(OUT / f"icon_{size}.png", optimize=True)
    opt1.resize((512, 512), Image.LANCZOS).save(OUT / "icon.png", optimize=True)
    opt1.resize((128, 128), Image.LANCZOS).save(ROOT / "common/src/main/resources/icon.png", optimize=True)
    print("Wrote 3 Arc Driller-style 3D icons + export sizes to", OUT)


if __name__ == "__main__":
    main()
