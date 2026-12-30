"""Procedural Arc Driller-style 3D models, beveled 64px/block atlas, items, blockstates, and lang for Arc Turrets."""
import json
import math
import os
import random
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "common" / "src" / "main" / "resources"
ASSETS = RES / "assets" / "arcturrets"
DATA = RES / "data" / "arcturrets"

PPU = 4  # 4 texture px per model unit = 64 px per block

MATERIALS = {
    "metal":   ((58, 61, 70), False),
    "flat":    ((64, 67, 77), False),
    "trim":    ((104, 109, 122), False),
    "dark":    ((34, 36, 42), False),
    "black":   ((20, 22, 27), False),
    "steel":   ((134, 140, 152), False),
    "copper":  ((184, 108, 62), False),
    "bronze":  ((138, 92, 54), False),
    "gold":    ((214, 174, 72), False),
    "hazard":  ((212, 168, 34), False),
    "cyan":    ((53, 214, 240), True),
    "cryo":    ((124, 232, 255), True),
    "violet":  ((166, 98, 255), True),
    "emerald": ((64, 232, 144), True),
    "amber":   ((255, 184, 64), True),
    "red":     ((240, 72, 72), True),
}

def clamp(v):
    return max(0, min(255, int(v)))

def paint_patch(mat, w, h):
    """Paint a beveled square-texel patch deterministically from material + dimensions."""
    base, glows = MATERIALS[mat]
    rng = random.Random(f"{mat}:{w}:{h}")
    img = Image.new("RGBA", (max(1, w), max(1, h)))
    px = img.load()
    for y in range(h):
        for x in range(w):
            r, g, b = base
            if mat == "hazard":
                if ((x + y) // 3) % 2 == 0:
                    r, g, b = (28, 30, 34)
            grain = rng.randint(-5, 5) if not glows else rng.randint(-4, 4)
            r, g, b = r + grain, g + grain, b + grain
            if glows:
                # Brighter inset core glow
                dx = min(x, w - 1 - x)
                dy = min(y, h - 1 - y)
                if dx >= 1 and dy >= 1:
                    r, g, b = r + 35, g + 35, b + 35
            else:
                # Bevel top-left highlight, bottom-right shadow
                if x == 0 or y == 0:
                    r, g, b = r + 18, g + 18, b + 18
                elif x == w - 1 or y == h - 1:
                    r, g, b = r - 20, g - 20, b - 20
            px[x, y] = (clamp(r), clamp(g), clamp(b), 255)
    # Corner rivets on larger plates
    if not glows and mat in ("metal", "trim", "bronze", "steel") and w >= 12 and h >= 12:
        for rx, ry in [(2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)]:
            px[rx, ry] = (clamp(base[0] + 38), clamp(base[1] + 38), clamp(base[2] + 38), 255)
    return img

def box(x0, y0, z0, x1, y1, z1, mat, rot=None):
    el = {"from": [round(x0, 3), round(y0, 3), round(z0, 3)],
          "to": [round(x1, 3), round(y1, 3), round(z1, 3)],
          "_mat": mat}
    if rot:
        el["rotation"] = rot
    return el

def bake_models(atlas_name, models_dict, out_dir):
    """Pack all face patches into one deterministic atlas PNG and emit vanilla model JSONs."""
    # Collect unique (mat, w, h)
    needed = {}
    for elems in models_dict.values():
        for el in elems:
            fx, fy, fz = el["from"]
            tx, ty, tz = el["to"]
            dx, dy, dz = max(1, round((tx - fx) * PPU)), max(1, round((ty - fy) * PPU)), max(1, round((tz - fz) * PPU))
            m = el["_mat"]
            for dims in [(dx, dz), (dx, dy), (dz, dy)]:
                needed[(m, dims[0], dims[1])] = True

    # Simple shelf pack
    keys = sorted(needed.keys(), key=lambda k: (-k[2], -k[1], k[0]))
    atlas_w = 256
    cx, cy, shelf_h = 1, 1, 0
    placements = {}
    for k in keys:
        _, pw, ph = k
        if cx + pw + 1 > atlas_w:
            cx = 1
            cy += shelf_h + 1
            shelf_h = 0
        placements[k] = (cx, cy, pw, ph)
        cx += pw + 1
        shelf_h = max(shelf_h, ph)
    atlas_h = 1
    while atlas_h < cy + shelf_h + 1:
        atlas_h *= 2

    atlas = Image.new("RGBA", (atlas_w, atlas_h), (0, 0, 0, 0))
    for k, (px, py, pw, ph) in placements.items():
        atlas.paste(paint_patch(k[0], pw, ph), (px, py))

    tex_dir = ASSETS / "textures" / "block"
    tex_dir.mkdir(parents=True, exist_ok=True)
    atlas.save(tex_dir / f"{atlas_name}.png")

    out_dir.mkdir(parents=True, exist_ok=True)
    su, sv = 16.0 / atlas_w, 16.0 / atlas_h

    for name, elems in models_dict.items():
        json_elems = []
        for el in elems:
            fx, fy, fz = el["from"]
            tx, ty, tz = el["to"]
            dx, dy, dz = max(1, round((tx - fx) * PPU)), max(1, round((ty - fy) * PPU)), max(1, round((tz - fz) * PPU))
            m = el["_mat"]
            glows = MATERIALS[m][1]
            def uv_for(w, h):
                u0, v0, pw, ph = placements[(m, w, h)]
                return [round(u0 * su, 4), round(v0 * sv, 4), round((u0 + pw) * su, 4), round((v0 + ph) * sv, 4)]
            faces = {
                "north": {"uv": uv_for(dx, dy), "texture": "#all"},
                "south": {"uv": uv_for(dx, dy), "texture": "#all"},
                "east":  {"uv": uv_for(dz, dy), "texture": "#all"},
                "west":  {"uv": uv_for(dz, dy), "texture": "#all"},
                "up":    {"uv": uv_for(dx, dz), "texture": "#all"},
                "down":  {"uv": uv_for(dx, dz), "texture": "#all"},
            }
            je = {
                "from": el["from"],
                "to": el["to"],
                "faces": faces,
            }
            if glows:
                je["light_emission"] = 15
                je["shade"] = False
            if "rotation" in el:
                je["rotation"] = el["rotation"]
            json_elems.append(je)

        data = {
            "textures": {
                "all": f"arcturrets:block/{atlas_name}",
                "particle": f"arcturrets:block/{atlas_name}",
            },
            "elements": json_elems,
            "display": (
                {
                    "gui": {"rotation": [30, 225, 0], "translation": [0, -1, 0], "scale": [0.36, 0.36, 0.36]},
                    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.24, 0.24, 0.24]},
                    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.32, 0.32, 0.32]},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1.5, 0], "scale": [0.25, 0.25, 0.25]},
                    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1, 0], "scale": [0.28, 0.28, 0.28]},
                }
                if name == "siege_cannon"
                else {
                    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.75, 0.75, 0.75]},
                    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.45, 0.45, 0.45]},
                    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.7, 0.7, 0.7]},
                    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.45, 0.45, 0.45]},
                    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 1, 0], "scale": [0.5, 0.5, 0.5]},
                }
            ),
        }
        with open(out_dir / f"{name}.json", "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2)

def make_turret_mount():
    """Stepped Arc Driller plinth + heavy riveted gunmetal mount pedestal + copper coil ring + cyan status strip."""
    e = []
    # Plinth (3 stacked slabs + 4 corner feet, slightly inset/proud to avoid coplanar z-fighting)
    e.append(box(1.5, 0.0, 1.5, 14.5, 0.6, 14.5, "black"))
    e.append(box(1.0, 0.6, 1.0, 15.0, 1.8, 15.0, "metal"))
    e.append(box(2.0, 1.8, 2.0, 14.0, 2.4, 14.0, "dark"))
    for fx, fz in [(0.6, 0.6), (13.4, 0.6), (0.6, 13.4), (13.4, 13.4)]:
        e.append(box(fx, 0.04, fz, fx + 2.0, 2.44, fz + 2.0, "trim"))
        e.append(box(fx + 0.4, 2.44, fz + 0.4, fx + 1.6, 3.04, fz + 1.6, "steel"))
    # Hazard band collar
    e.append(box(2.8, 2.4, 2.8, 13.2, 3.2, 13.2, "hazard"))
    # Main pedestal body
    e.append(box(3.2, 3.2, 3.2, 12.8, 5.4, 12.8, "metal"))
    # Copper coil rings stacked around pedestal
    for y in (3.5, 4.3, 5.1):
        e.append(box(2.9, y, 2.9, 13.1, y + 0.45, 13.1, "copper"))
    # Corner trim ribs (sit proud of the pedestal and start above the hazard collar)
    for rx, rz in [(2.75, 2.75), (12.05, 2.75), (2.75, 12.05), (12.05, 12.05)]:
        e.append(box(rx, 3.22, rz, rx + 1.2, 5.8, rz + 1.2, "trim"))
    # Side brass terminal contacts
    e.append(box(2.2, 3.7, 6.2, 3.2, 4.9, 9.8, "bronze"))
    e.append(box(12.8, 3.7, 6.2, 13.8, 4.9, 9.8, "bronze"))
    e.append(box(2.0, 4.0, 7.0, 2.2, 4.6, 9.0, "gold"))
    e.append(box(13.8, 4.0, 7.0, 14.0, 4.6, 9.0, "gold"))
    # Front/back cyan status strips inside dark frame
    e.append(box(5.0, 3.6, 2.95, 11.0, 4.8, 3.25, "dark"))
    e.append(box(5.5, 3.9, 2.82, 10.5, 4.5, 3.05, "cyan"))
    e.append(box(5.0, 3.6, 12.75, 11.0, 4.8, 13.05, "dark"))
    e.append(box(5.5, 3.9, 12.95, 10.5, 4.5, 13.18, "cyan"))
    # Top bearing turntable cap
    e.append(box(2.6, 5.4, 2.6, 13.4, 6.2, 13.4, "trim"))
    e.append(box(4.2, 6.2, 4.2, 11.8, 7.0, 11.8, "dark"))
    e.append(box(5.0, 7.0, 5.0, 11.0, 7.6, 11.0, "steel"))
    return e

def make_tracking_servo():
    """Articulated rotating yaw yoke with brass pivot ears and glowing core."""
    e = []
    # Base yoke plate
    e.append(box(4.0, 4.0, 4.0, 12.0, 5.6, 12.0, "metal"))
    e.append(box(3.6, 5.6, 3.6, 12.4, 6.3, 12.4, "trim"))
    # Left and right yoke arms
    e.append(box(3.0, 6.3, 5.5, 5.0, 12.2, 10.5, "metal"))
    e.append(box(11.0, 6.3, 5.5, 13.0, 12.2, 10.5, "metal"))
    # Trim caps and bronze bearings on arms
    e.append(box(2.6, 8.6, 6.4, 3.2, 11.0, 9.6, "bronze"))
    e.append(box(12.8, 8.6, 6.4, 13.4, 11.0, 9.6, "bronze"))
    e.append(box(2.2, 9.2, 7.2, 2.6, 10.4, 8.8, "gold"))
    e.append(box(13.4, 9.2, 7.2, 13.8, 10.4, 8.8, "gold"))
    # Copper azimuth coils inside yoke
    e.append(box(5.0, 6.5, 6.2, 11.0, 8.0, 9.8, "dark"))
    e.append(box(5.4, 6.8, 5.8, 10.6, 7.6, 10.2, "copper"))
    # Glowing core strip on rear & front
    e.append(box(6.0, 5.9, 3.4, 10.0, 6.6, 3.7, "cyan"))
    e.append(box(6.0, 5.9, 12.3, 10.0, 6.6, 12.6, "cyan"))
    return e

def make_railgun_barrel():
    """Long twin-rail electromagnetic accelerator pointing along +Z."""
    e = []
    # Breech housing
    e.append(box(5.2, 5.6, 1.5, 10.8, 10.4, 6.5, "metal"))
    e.append(box(4.8, 5.2, 2.0, 11.2, 10.8, 3.2, "trim"))
    e.append(box(5.0, 5.4, 5.8, 11.0, 10.6, 6.8, "hazard"))
    # Twin parallel rails extending forward (+Z)
    e.append(box(5.4, 6.8, 6.5, 6.8, 9.2, 15.8, "dark"))
    e.append(box(9.2, 6.8, 6.5, 10.6, 9.2, 15.8, "dark"))
    e.append(box(5.2, 7.2, 6.5, 6.4, 8.8, 16.0, "steel"))
    e.append(box(9.6, 7.2, 6.5, 10.8, 8.8, 16.0, "steel"))
    # Glowing cyan plasma accelerator core between rails
    e.append(box(7.1, 7.5, 6.4, 8.9, 8.5, 15.4, "cyan"))
    # Stacked copper coil collars
    for z in (7.4, 9.2, 11.0, 12.8, 14.4):
        e.append(box(4.9, 6.3, z, 11.1, 9.7, z + 0.75, "copper"))
    # Top scope/rail bar
    e.append(box(7.2, 10.2, 3.0, 8.8, 11.0, 13.0, "trim"))
    e.append(box(7.5, 10.8, 12.0, 8.5, 11.4, 13.2, "cyan"))
    return e

def make_tesla_barrel():
    """Wide copper coil discharge head with caged corona emitter."""
    e = []
    e.append(box(5.0, 5.4, 2.0, 11.0, 10.6, 6.8, "metal"))
    e.append(box(4.6, 5.0, 2.2, 11.4, 11.0, 3.4, "bronze"))
    # Central insulated core
    e.append(box(6.4, 6.4, 6.8, 9.6, 9.6, 13.2, "dark"))
    # Thick stacked Tesla copper rings
    for z in (7.2, 8.6, 10.0, 11.4):
        e.append(box(4.6, 4.6, z, 11.4, 11.4, z + 0.7, "copper"))
    # Brass prong cage (offset inward/outward so no coplanar faces with coils)
    for px, py in [(5.45, 5.45), (9.55, 5.45), (5.45, 9.55), (9.55, 9.55)]:
        e.append(box(px, py, 12.15, px + 1.0, py + 1.0, 14.8, "gold"))
    # Glowing cyan corona orb
    e.append(box(6.4, 6.4, 13.25, 9.6, 9.6, 15.6, "cyan"))
    return e

def make_pulse_barrel():
    """Compact twin-barrel rapid-fire pulse repeater with cooling fins."""
    e = []
    e.append(box(4.8, 5.8, 2.0, 11.2, 10.2, 7.2, "metal"))
    e.append(box(4.5, 5.5, 2.4, 11.5, 10.5, 3.6, "trim"))
    e.append(box(5.0, 6.0, 6.2, 11.0, 10.0, 7.25, "bronze"))
    # Twin stubby rapid barrels
    e.append(box(5.2, 7.0, 7.25, 7.0, 9.0, 14.6, "steel"))
    e.append(box(9.0, 7.0, 7.25, 10.8, 9.0, 14.6, "steel"))
    e.append(box(5.5, 7.3, 14.6, 6.7, 8.7, 15.3, "emerald"))
    e.append(box(9.3, 7.3, 14.6, 10.5, 8.7, 15.3, "emerald"))
    # Copper heat-sink fins
    for z in (8.2, 9.6, 11.0, 12.4):
        e.append(box(4.8, 6.6, z, 11.2, 9.4, z + 0.5, "copper"))
    # Top glowing capacitor strip
    e.append(box(6.6, 10.0, 3.4, 9.4, 10.6, 6.2, "emerald"))
    return e

def make_cryo_barrel():
    """Pressurized cryo canister head with condenser coils and frost-blue nozzle."""
    e = []
    e.append(box(5.0, 5.5, 2.0, 11.0, 10.5, 7.0, "metal"))
    # Side cryo canisters
    e.append(box(3.4, 6.2, 3.0, 5.2, 9.8, 8.8, "steel"))
    e.append(box(10.8, 6.2, 3.0, 12.6, 9.8, 8.8, "steel"))
    e.append(box(3.6, 6.6, 4.0, 5.0, 9.4, 7.8, "cryo"))
    e.append(box(11.0, 6.6, 4.0, 12.4, 9.4, 7.8, "cryo"))
    # Main nozzle body
    e.append(box(5.8, 6.3, 7.0, 10.2, 9.7, 13.8, "dark"))
    for z in (7.8, 9.6, 11.4):
        e.append(box(5.4, 5.9, z, 10.6, 10.1, z + 0.65, "copper"))
    e.append(box(6.0, 6.5, 13.6, 10.0, 9.5, 15.0, "trim"))
    e.append(box(6.6, 7.1, 14.6, 9.4, 8.9, 15.5, "cryo"))
    return e

def make_missile_barrel():
    """Quad-tube seeking energy missile pod with hazard collar and glowing amber warhead tips."""
    e = []
    e.append(box(3.8, 4.6, 2.4, 12.2, 11.4, 12.4, "metal"))
    e.append(box(3.4, 4.2, 3.0, 12.6, 11.8, 4.2, "trim"))
    e.append(box(3.5, 4.3, 9.8, 12.5, 11.7, 10.9, "hazard"))
    e.append(box(3.6, 4.4, 6.2, 12.4, 11.6, 7.2, "copper"))
    # 4 launch tubes with glowing amber warheads inside
    for tx, ty in [(4.6, 5.4), (8.4, 5.4), (4.6, 8.6), (8.4, 8.6)]:
        e.append(box(tx, ty, 12.4, tx + 3.0, ty + 2.4, 14.6, "dark"))
        e.append(box(tx + 0.6, ty + 0.5, 14.2, tx + 2.4, ty + 1.9, 15.4, "amber"))
    # Top radar dish fin
    e.append(box(6.4, 11.4, 5.0, 9.6, 12.8, 8.6, "steel"))
    e.append(box(7.0, 12.6, 5.8, 9.0, 13.4, 7.8, "amber"))
    return e

def make_flamethrower_barrel():
    """Close-range industrial flamethrower nozzle with pressurized fuel tanks and glowing pilot emitter."""
    e = []
    e.append(box(4.6, 5.0, 2.0, 11.4, 10.6, 7.6, "metal"))
    # Twin side fuel canisters
    e.append(box(2.8, 5.4, 2.6, 4.7, 9.8, 8.8, "bronze"))
    e.append(box(11.3, 5.4, 2.6, 13.2, 9.8, 8.8, "bronze"))
    e.append(box(3.0, 6.0, 3.8, 4.5, 9.2, 7.6, "amber"))
    e.append(box(11.5, 6.0, 3.8, 13.0, 9.2, 7.6, "amber"))
    # Wide projector shroud & heat guard
    e.append(box(5.4, 5.8, 7.6, 10.6, 10.2, 13.6, "dark"))
    e.append(box(5.0, 5.4, 8.4, 11.0, 10.6, 9.4, "hazard"))
    e.append(box(5.1, 5.5, 11.0, 10.9, 10.5, 11.8, "copper"))
    # Glowing igniter nozzle
    e.append(box(6.0, 6.4, 13.6, 10.0, 9.6, 15.0, "steel"))
    e.append(box(6.6, 7.0, 14.8, 9.4, 9.0, 15.6, "red"))
    return e

def make_siege_cannon():
    """Massive oversized dreadnought Siege Cannon pedestal extending well beyond 1 block."""
    e = []
    e.append(box(-5.0, 0.0, -5.0, 21.0, 2.2, 21.0, "black"))
    e.append(box(-4.0, 2.2, -4.0, 20.0, 5.5, 20.0, "metal"))
    e.append(box(-2.5, 5.5, -2.5, 18.5, 9.0, 18.5, "dark"))
    # Heavy diagonal armored buttress feet
    for fx, fz in [(-6.0, -6.0), (17.0, -6.0), (-6.0, 17.0), (17.0, 17.0)]:
        e.append(box(fx, 0.1, fz, fx + 5.0, 6.5, fz + 5.0, "trim"))
        e.append(box(fx + 1.0, 6.5, fz + 1.0, fx + 4.0, 8.5, fz + 4.0, "hazard"))
    # Giant copper reactor collar
    e.append(box(-1.5, 9.0, -1.5, 17.5, 12.0, 17.5, "copper"))
    e.append(box(0.5, 12.0, 0.5, 15.5, 15.5, 15.5, "trim"))
    e.append(box(2.5, 15.5, 2.5, 13.5, 18.0, 13.5, "cyan"))
    return e

def make_mount_frame():
    e = [
        box(2.0, 2.0, 2.0, 14.0, 4.0, 14.0, "metal"),
        box(1.9, 1.9, 1.9, 4.0, 10.0, 4.0, "trim"),
        box(12.0, 1.9, 1.9, 14.1, 10.0, 4.0, "trim"),
        box(1.9, 1.9, 12.0, 4.0, 10.0, 14.1, "trim"),
        box(12.0, 1.9, 12.0, 14.1, 10.0, 14.1, "trim"),
        box(4.0, 8.0, 4.0, 12.0, 9.5, 12.0, "hazard"),
        box(5.0, 4.0, 5.0, 11.0, 8.0, 11.0, "dark"),
    ]
    return e

def make_coil_housing():
    e = [
        box(4, 3, 4, 12, 13, 12, "metal"),
        box(3.5, 4.5, 3.5, 12.5, 6.0, 12.5, "copper"),
        box(3.5, 7.2, 3.5, 12.5, 8.7, 12.5, "copper"),
        box(3.5, 9.9, 3.5, 12.5, 11.4, 12.5, "copper"),
        box(5.5, 2.0, 5.5, 10.5, 14.0, 10.5, "trim"),
        box(6.5, 6.0, 3.2, 9.5, 10.0, 3.6, "cyan"),
    ]
    return e

def make_chip(glow_mat):
    return [
        box(3, 5, 6, 13, 11, 10, "dark"),
        box(3.4, 5.4, 5.6, 12.6, 10.6, 6.0, "metal"),
        box(4.5, 6.5, 5.2, 11.5, 9.5, 5.6, glow_mat),
        box(4, 4, 6.6, 5.4, 5.2, 9.4, "gold"),
        box(7.3, 4, 6.6, 8.7, 5.2, 9.4, "gold"),
        box(10.6, 4, 6.6, 12.0, 5.2, 9.4, "gold"),
    ]

def make_field_manual_texture():
    """Restyle the real extracted vanilla Minecraft book.png into Arc Turrets gunmetal, copper, and glowing cyan."""
    tex_dir = ASSETS / "textures" / "item"
    tex_dir.mkdir(parents=True, exist_ok=True)
    vanilla_path = Path(r"C:\Users\casey\.gemini\antigravity\brain\9883e359-8495-4dbb-9752-56cf667ceead\scratch\vanilla_book.png")
    img = Image.open(vanilla_path).convert("RGBA")
    px = img.load()
    w, h = img.size
    for y in range(h):
        for x in range(w):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            # Keep parchment pages (bright low-saturation pixels)
            if r > 170 and g > 155 and b > 120:
                continue
            # Recolor brown leather cover -> dark gunmetal + copper trim
            lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            if x <= 5 and y >= 7:
                # Warm copper spine accent
                px[x, y] = (clamp(90 + lum * 140), clamp(52 + lum * 80), clamp(30 + lum * 45), a)
            else:
                # Cool dark gunmetal cover preserving vanilla shading & outline
                px[x, y] = (clamp(26 + lum * 68), clamp(30 + lum * 72), clamp(40 + lum * 88), a)
    # Subtle glowing cyan Arc emblem on the cover
    if w == 16 and h == 16:
        px[8, 6] = (53, 214, 240, 255)
        px[9, 6] = (140, 240, 255, 255)
        px[8, 7] = (32, 165, 200, 255)
        px[9, 7] = (53, 214, 240, 255)
    img.save(tex_dir / "field_manual.png")

    item_model_dir = ASSETS / "models" / "item"
    item_model_dir.mkdir(parents=True, exist_ok=True)
    with open(item_model_dir / "field_manual.json", "w", encoding="utf-8") as f:
        json.dump({
            "parent": "minecraft:item/generated",
            "textures": {"layer0": "arcturrets:item/field_manual"}
        }, f, indent=2)

def make_icons_and_banner():
    """Create crisp Arc-styled icon.png (128x128) and banner.png (1600x300) for neoforge.mods.toml."""
    # Icon
    icon = Image.new("RGBA", (128, 128), (18, 19, 28, 255))
    d = ImageDraw.Draw(icon)
    d.rectangle([4, 4, 123, 123], outline=(53, 214, 240, 255), width=4)
    # Minimal geometric turret silhouette
    d.rectangle([28, 92, 100, 108], fill=(58, 61, 70, 255))
    d.rectangle([38, 72, 90, 92], fill=(104, 109, 122, 255))
    d.rectangle([44, 78, 84, 86], fill=(184, 108, 62, 255))
    d.rectangle([48, 42, 80, 72], fill=(58, 61, 70, 255))
    d.rectangle([62, 46, 108, 62], fill=(134, 140, 152, 255))
    d.rectangle([72, 51, 104, 57], fill=(53, 214, 240, 255))
    d.rectangle([54, 48, 66, 60], fill=(53, 214, 240, 255))
    icon.save(RES / "icon.png")

    # Banner
    banner = Image.new("RGBA", (1600, 300), (15, 14, 26, 255))
    bd = ImageDraw.Draw(banner)
    for x in range(0, 1600, 32):
        bd.line([(x, 0), (x, 300)], fill=(26, 24, 48, 255), width=1)
    for y in range(0, 300, 32):
        bd.line([(0, y), (1600, y)], fill=(26, 24, 48, 255), width=1)
    bd.rectangle([0, 290, 1600, 300], fill=(53, 214, 240, 255))
    banner.save(RES / "banner.png")

def write_blockstate_and_item_defs(all_items):
    bs_dir = ASSETS / "blockstates"
    bs_dir.mkdir(parents=True, exist_ok=True)
    with open(bs_dir / "turret_mount.json", "w", encoding="utf-8") as f:
        json.dump({
            "variants": {
                "facing=up":    {"model": "arcturrets:block/turret_mount"},
                "facing=down":  {"model": "arcturrets:block/turret_mount", "x": 180},
                "facing=south": {"model": "arcturrets:block/turret_mount", "x": 90, "y": 180},
                "facing=north": {"model": "arcturrets:block/turret_mount", "x": 90},
                "facing=east":  {"model": "arcturrets:block/turret_mount", "x": 90, "y": 90},
                "facing=west":  {"model": "arcturrets:block/turret_mount", "x": 90, "y": 270},
            }
        }, f, indent=2)

    with open(bs_dir / "siege_cannon.json", "w", encoding="utf-8") as f:
        json.dump({"variants": {"": {"model": "arcturrets:block/siege_cannon"}}}, f, indent=2)

    items_dir = ASSETS / "items"
    items_dir.mkdir(parents=True, exist_ok=True)
    for item_name, model_ref in all_items.items():
        with open(items_dir / f"{item_name}.json", "w", encoding="utf-8") as f:
            json.dump({
                "model": {
                    "type": "minecraft:model",
                    "model": model_ref,
                }
            }, f, indent=2)

def write_lang():
    lang_dir = ASSETS / "lang"
    lang_dir.mkdir(parents=True, exist_ok=True)
    lang = {
        "itemGroup.arcturrets": "Arc Turrets",
        "block.arcturrets.turret_mount": "Arc Turret Mount",
        "block.arcturrets.siege_cannon": "Arc Siege Cannon",
        "item.arcturrets.railgun_barrel": "Railgun Barrel Head",
        "item.arcturrets.tesla_barrel": "Chain-Tesla Barrel Head",
        "item.arcturrets.pulse_barrel": "Pulse Repeater Barrel Head",
        "item.arcturrets.cryo_barrel": "Cryo-Beam Barrel Head",
        "item.arcturrets.missile_barrel": "Missile Pod Barrel Head",
        "item.arcturrets.flamethrower_barrel": "Flamethrower Barrel Head",
        "item.arcturrets.mount_frame": "Turret Mount Frame",
        "item.arcturrets.tracking_servo": "Tracking Servo",
        "item.arcturrets.coil_housing": "Turret Coil Housing",
        "item.arcturrets.targeting_upgrade": "Targeting Upgrade Chip",
        "item.arcturrets.looting_upgrade": "Looting Upgrade Chip",
        "item.arcturrets.collector_upgrade": "Collector Upgrade Chip",
        "item.arcturrets.static_stun_upgrade": "Static Stun Upgrade Chip",
        "item.arcturrets.muffler_upgrade": "Muffler Upgrade Chip",
        "item.arcturrets.field_manual": "Arc Turrets Field Manual",

        "tooltip.arcturrets.barrel.railgun": "Instant single-target piercing plasma beam.",
        "tooltip.arcturrets.barrel.tesla": "Crackling arc that jumps between nearby mobs.",
        "tooltip.arcturrets.barrel.pulse": "Rapid-fire bolts that ramp up with Overdrive.",
        "tooltip.arcturrets.barrel.cryo": "Freezing stream that slows incoming raids.",
        "tooltip.arcturrets.barrel.missile": "Launches seeking energy missiles with shockwave splash.",
        "tooltip.arcturrets.barrel.flamethrower": "Close-range inferno jet. Ignites mobs, blocks, and even players.",
        "tooltip.arcturrets.barrel.stats": "Damage: %s  |  Range: %s blocks",
        "tooltip.arcturrets.mount.barrel": "Installed: %s",
        "tooltip.arcturrets.mount.empty": "No barrel head installed",
        "tooltip.arcturrets.mount.energy": "Stored: %s FE",
        "tooltip.arcturrets.mount.chips": "%s Upgrade Chip(s) fitted",
        "tooltip.arcturrets.smwti.barrel": "%s (%s block range)",
        "tooltip.arcturrets.field_manual": "Right-click to read the Arc Turrets field guide.",

        "gui.arcturrets.energy": "Energy",
        "gui.arcturrets.enabled": "Power",
        "gui.arcturrets.volume": "Volume",
        "gui.arcturrets.color": "Core Glow",
        "gui.arcturrets.filter.hostiles": "Hostiles Only",
        "gui.arcturrets.filter.all_mobs": "All Mobs",
        "gui.arcturrets.filter.raiders_and_bosses": "Raiders & Bosses",
        "gui.arcturrets.status.no_barrel": "No Barrel",
        "gui.arcturrets.status.off": "Offline",
        "gui.arcturrets.status.no_power": "No Power",
        "gui.arcturrets.status.locked": "Locked On",
        "gui.arcturrets.status.ready": "Scanning",

        "book.arcturrets.prev": "Prev",
        "book.arcturrets.next": "Next",
        "book.arcturrets.chapter.start": "Start",
        "book.arcturrets.chapter.barrels": "Barrels",
        "book.arcturrets.chapter.power": "Power",
        "book.arcturrets.chapter.settings": "Settings",
        "book.arcturrets.chapter.upgrades": "Upgrades",
        "book.arcturrets.chapter.recipes": "Recipes",

        "book.arcturrets.start.1.title": "Arc Turrets",
        "book.arcturrets.start.1": "Automated modular defense turrets built in the Arc Driller style. Place a Turret Mount on any floor, wall, or ceiling, fit a barrel head, supply Forge Energy, and let it guard your base.",
        "book.arcturrets.start.2.title": "Mounting & Swapping",
        "book.arcturrets.start.2": "Turrets track smoothly across a full 360-degree yaw and pitch oriented to the mounted face. Sneak-right-click with a barrel head to swap it in-world, or with an empty hand to pick up the turret safely.",

        "book.arcturrets.barrels.railgun.title": "Railgun Barrel",
        "book.arcturrets.barrels.railgun": "Fires an instant piercing plasma beam. Damage: 18.0 | Base Range: 18 blocks | Cooldown: 34 ticks | Energy: 14,000 FE per shot.",
        "book.arcturrets.barrels.tesla.title": "Chain-Tesla Barrel",
        "book.arcturrets.barrels.tesla": "Fires a crackling arc that jumps up to 4 times between nearby mobs. Damage: 7.5 (20% falloff per hop) | Base Range: 12 blocks | Cooldown: 22 ticks | Energy: 9,500 FE.",
        "book.arcturrets.barrels.pulse.title": "Pulse Repeater Barrel",
        "book.arcturrets.barrels.pulse": "Fires rapid energy bolts that ramp up fire rate with Overdrive. Damage: 5.5 | Base Range: 14 blocks | Cooldown: 9 ticks | Energy: 4,200 FE.",
        "book.arcturrets.barrels.cryo.title": "Cryo-Beam Barrel",
        "book.arcturrets.barrels.cryo": "Projects a freezing stream that chills and slows incoming raids for 4 seconds. Damage: 3.0 | Base Range: 13 blocks | Cooldown: 10 ticks | Energy: 5,000 FE.",
        "book.arcturrets.barrels.missile.title": "Missile Pod Barrel",
        "book.arcturrets.barrels.missile": "Launches curved seeking energy missiles with glowing trails and shockwave splash damage. Damage: 14.0 | Base Range: 26 blocks | Cooldown: 42 ticks | Energy: 16,000 FE.",
        "book.arcturrets.barrels.flamethrower.title": "Flamethrower Barrel",
        "book.arcturrets.barrels.flamethrower": "Close-range roaring inferno jet that ignites mobs, flammable blocks, and even players. Damage: 4.5 | Base Range: 9 blocks | Cooldown: 6 ticks | Energy: 3,200 FE.",

        "book.arcturrets.power.1.title": "Power & Wireless",
        "book.arcturrets.power.1": "Connect Forge Energy pipes, cables, or translocators to any face of the turret mount. Base storage is 500,000 FE with up to 100,000 FE/t input.",
        "book.arcturrets.power.2.title": "Wireless & Pickup",
        "book.arcturrets.power.2": "Place an Arc Driller Wireless Charger within range to top up turrets automatically. Breaking or sneak-picking up a turret keeps its stored energy, barrel, chips, and settings intact.",

        "book.arcturrets.settings.1.title": "Controls & Filters",
        "book.arcturrets.settings.1": "Right-click a turret to open its panel. Toggle power, choose a redstone mode (Ignored, High, Low), adjust firing volume, and pick a targeting filter: Hostiles Only, All Mobs, or Raiders & Bosses.",
        "book.arcturrets.settings.2.title": "Glow Color & Safety",
        "book.arcturrets.settings.2": "Use the Color Wheel to customize the turret plasma and beam glow color. Turrets never damage blocks and always spare players, tame pets, villagers, golems, and named mobs.",

        "book.arcturrets.upgrades.1.title": "Upgrade Chips",
        "book.arcturrets.upgrades.1": "Insert Arc Driller upgrade chips in the right-side Upgrade tab. Every fitted chip renders as a visible 3D module around the turret collar.",
        "book.arcturrets.upgrades.stats.title": "Performance Tiers (I-V)",
        "book.arcturrets.upgrades.stats": "Range: +4 to +26 blocks. Speed: 0.84x to 0.36x cooldown (adds turn speed and Pulse ramp). Capacity: 1.5M to 25M FE. Efficiency: 0.88x to 0.40x shot energy.",
        "book.arcturrets.upgrades.special.title": "Tactical Chips",
        "book.arcturrets.upgrades.special": "Targeting (1): prioritizes lowest-HP enemies. Looting (I-V): bonus XP orb drops. Collector (1): pulls nearby drops even when idle. Static Stun (I-V): +0.75 dmg/tier and electric slow stun.",
    }
    with open(lang_dir / "en_us.json", "w", encoding="utf-8") as f:
        json.dump(lang, f, indent=2)

def write_recipes():
    rec_dir = DATA / "recipe"
    rec_dir.mkdir(parents=True, exist_ok=True)
    # Assembly Table recipes (arcdriller:assembly)
    assembly_recipes = {
        "mount_frame": ("part", [
            ("minecraft:iron_ingot", 4), ("minecraft:copper_ingot", 2), ("minecraft:obsidian", 1)
        ], "arcturrets:mount_frame"),
        "tracking_servo": ("part", [
            ("minecraft:iron_ingot", 2), ("minecraft:redstone", 4), ("arcdriller:copper_coil", 1)
        ], "arcturrets:tracking_servo"),
        "coil_housing": ("part", [
            ("arcdriller:copper_coil", 2), ("minecraft:copper_ingot", 4), ("minecraft:quartz", 2)
        ], "arcturrets:coil_housing"),
        "turret_mount": ("assembly", [
            ("arcturrets:mount_frame", 1), ("arcturrets:tracking_servo", 1), ("arcturrets:coil_housing", 1)
        ], "arcturrets:turret_mount"),
        "railgun_barrel": ("assembly", [
            ("arcturrets:coil_housing", 1), ("minecraft:iron_ingot", 4), ("minecraft:diamond", 1)
        ], "arcturrets:railgun_barrel"),
        "tesla_barrel": ("assembly", [
            ("arcturrets:coil_housing", 2), ("minecraft:copper_block", 1), ("minecraft:redstone", 4)
        ], "arcturrets:tesla_barrel"),
        "pulse_barrel": ("assembly", [
            ("arcturrets:coil_housing", 1), ("minecraft:gold_ingot", 2), ("minecraft:emerald", 1)
        ], "arcturrets:pulse_barrel"),
        "cryo_barrel": ("assembly", [
            ("arcturrets:coil_housing", 1), ("minecraft:packed_ice", 4), ("minecraft:iron_ingot", 2)
        ], "arcturrets:cryo_barrel"),
        "missile_barrel": ("assembly", [
            ("arcturrets:coil_housing", 2), ("minecraft:firework_rocket", 4), ("minecraft:gold_ingot", 2)
        ], "arcturrets:missile_barrel"),
        "flamethrower_barrel": ("assembly", [
            ("arcturrets:coil_housing", 1), ("minecraft:blaze_rod", 3), ("minecraft:copper_ingot", 4)
        ], "arcturrets:flamethrower_barrel"),
        "siege_cannon": ("assembly", [
            ("arcturrets:turret_mount", 2), ("arcturrets:railgun_barrel", 2), ("minecraft:netherite_ingot", 1), ("minecraft:diamond_block", 1)
        ], "arcturrets:siege_cannon"),
        "targeting_upgrade": ("upgrade", [
            ("minecraft:redstone", 2), ("minecraft:ender_pearl", 1), ("minecraft:gold_nugget", 4)
        ], "arcturrets:targeting_upgrade"),
        "looting_upgrade": ("upgrade", [
            ("minecraft:redstone", 2), ("minecraft:lapis_lazuli", 4), ("minecraft:gold_ingot", 1)
        ], "arcturrets:looting_upgrade"),
        "collector_upgrade": ("upgrade", [
            ("minecraft:redstone", 2), ("minecraft:hopper", 1), ("minecraft:ender_pearl", 1)
        ], "arcturrets:collector_upgrade"),
        "static_stun_upgrade": ("upgrade", [
            ("minecraft:redstone", 2), ("minecraft:copper_ingot", 4), ("minecraft:amethyst_shard", 2)
        ], "arcturrets:static_stun_upgrade"),
        "muffler_upgrade": ("upgrade", [
            ("minecraft:redstone", 2), ("minecraft:white_wool", 4), ("minecraft:iron_ingot", 1)
        ], "arcturrets:muffler_upgrade"),
    }
    for name, (cat, ings, result) in assembly_recipes.items():
        obj = {
            "type": "arcdriller:assembly",
            "category": cat,
            "ingredients": [{"ingredient": item, "count": cnt} for item, cnt in ings],
            "result": {"id": result, "count": 1},
        }
        with open(rec_dir / f"{name}.json", "w", encoding="utf-8") as f:
            json.dump(obj, f, indent=2)

    # Shapeless crafting recipe for Field Manual (book + copper ingot)
    with open(rec_dir / "field_manual.json", "w", encoding="utf-8") as f:
        json.dump({
            "type": "minecraft:crafting_shapeless",
            "category": "misc",
            "ingredients": ["minecraft:book", "minecraft:copper_ingot"],
            "result": {"id": "arcturrets:field_manual", "count": 1},
        }, f, indent=2)

def main():
    block_models = {
        "turret_mount": make_turret_mount(),
        "siege_cannon": make_siege_cannon(),
    }
    bake_models("turret_atlas", block_models, ASSETS / "models" / "block")

    item_models = {
        "tracking_servo": make_tracking_servo(),
        "railgun_barrel": make_railgun_barrel(),
        "tesla_barrel": make_tesla_barrel(),
        "pulse_barrel": make_pulse_barrel(),
        "cryo_barrel": make_cryo_barrel(),
        "missile_barrel": make_missile_barrel(),
        "flamethrower_barrel": make_flamethrower_barrel(),
        "mount_frame": make_mount_frame(),
        "coil_housing": make_coil_housing(),
        "targeting_upgrade": make_chip("red"),
        "looting_upgrade": make_chip("amber"),
        "collector_upgrade": make_chip("emerald"),
        "static_stun_upgrade": make_chip("violet"),
        "muffler_upgrade": make_chip("steel"),
    }
    bake_models("turret_parts_atlas", item_models, ASSETS / "models" / "item")

    make_field_manual_texture()
    make_icons_and_banner()

    all_items = {
        "turret_mount": "arcturrets:block/turret_mount",
        "siege_cannon": "arcturrets:block/siege_cannon",
        "field_manual": "arcturrets:item/field_manual",
    }
    for name in item_models:
        all_items[name] = f"arcturrets:item/{name}"
    write_blockstate_and_item_defs(all_items)
    write_lang()
    write_recipes()
    print("Generated Arc Turrets models, textures, blockstates, item defs, lang, and recipes.")

if __name__ == "__main__":
    main()
