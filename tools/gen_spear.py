"""
Spear of Ares - 3D in-hand model + 64x64 texture atlas.

Model space: the spear stands along +Y, from the butt spike (y = -16) to the
blade tip (y = 32), centred on x = z = 8. That is the full 48-unit range the
game allows, the display transforms scale it down in the hand.

Run:  python3 tools/gen_spear.py   (writes into src/main/resources)
"""
import math
import os
import sys
import numpy as np
from PIL import Image
from scipy.interpolate import PchipInterpolator

sys.path.insert(0, os.path.dirname(__file__))
from mcmodel import Element, write_model, validate  # noqa: E402

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "ares_spear")
TEX_PATH = os.path.join(ROOT, "textures", "item", "spear_of_ares_model.png")
MODEL_PATH = os.path.join(ROOT, "models", "item", "spear_of_ares_in_hand.json")
PX = 4  # texture pixels per UV unit (64 px atlas / 16)
rng = np.random.default_rng(1337)

# ---------------------------------------------------------------- materials
# Design: a war-worn dory (Greek spear) carried into battle with a torn crimson
# war banner lashed under the head. Long dark-iron head, dark ash shaft, bronze
# fittings and a bronze sauroter (butt spike).
# UV regions in units (u0, v0, u1, v1) on the 64x64 atlas (4 px per unit)
MAT = {
    "blade": (0, 0, 4.5, 13.5),     # painted blade face, sampled by real x/y
    "edge": (4.5, 0, 5, 13.5),      # blade edges / slice steps
    "wood": (5, 0, 6.75, 16),       # dark ash shaft
    "leather": (6.75, 0, 8.5, 6),   # grip wrap
    "bronze": (6.75, 6, 8.5, 10),
    "dbronze": (6.75, 10, 8.5, 16), # darker, oxidised bronze
    "banner": (8.5, 0, 16, 8),      # war banner, both sides
    "lash": (8.5, 8, 10.5, 12),     # crimson cord lashing
    "iron": (10.5, 8, 12.5, 12),    # dark iron (socket)
    "ember": (12.5, 8, 13.5, 9),    # glowing inlay
}

# spear head outline: half-width as a function of y (y from 19.5 to 32)
BLADE_Y0, BLADE_Y1 = 19.5, 32.0
_ctrl_t = [0.0, 0.07, 0.2, 0.32, 0.55, 0.78, 0.93, 1.0]
_ctrl_h = [0.55, 1.25, 1.85, 1.9, 1.48, 0.9, 0.34, 0.0]
_half = PchipInterpolator(_ctrl_t, _ctrl_h)

# banner geometry (units): hangs from the lashing at BANNER_TOP, flows out to +x
BANNER_TOP = 15.4
BANNER_X0 = 8.75
BANNER_W = 13.0
BANNER_H = 10.0
# the painted banner (7.5 x 8 UV units) is stretched over the cloth
KU = 7.5 / BANNER_W
KV = 8.0 / BANNER_H


def blade_half(y):
    t = (y - BLADE_Y0) / (BLADE_Y1 - BLADE_Y0)
    return float(max(0.0, _half(min(max(t, 0.0), 1.0))))


def banner_bottom(u):
    """Ragged lower edge of the banner: distance from the top (units) at banner-x u (0..W)."""
    base = BANNER_H - 0.42 * u          # trails upward towards the free end
    tear = 0.0
    for (c, w, d) in ((3.4, 0.8, 1.8), (6.4, 0.6, 2.9), (8.6, 1.0, 1.6), (10.9, 0.55, 3.2), (12.4, 0.6, 1.6)):
        tear = max(tear, d * max(0.0, 1 - abs(u - c) / w))
    jag = 0.35 * math.sin(u * 4.3) + 0.2 * math.sin(u * 8.1)
    return max(1.6, base - tear + jag)


# ---------------------------------------------------------------- texture
def make_texture():
    T = np.zeros((64, 64, 4), np.float32)

    def region(name):
        u0, v0, u1, v1 = MAT[name]
        return int(round(u0 * PX)), int(round(v0 * PX)), int(round(u1 * PX)), int(round(v1 * PX))

    def put(name, fn):
        x0, y0, x1, y1 = region(name)
        for py in range(y0, y1):
            for px in range(x0, x1):
                T[py, px] = fn(px - x0, py - y0, x1 - x0, y1 - y0)

    def hexc(h, a=255):
        h = h.lstrip("#")
        return np.array([int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a], np.float32)

    def mix(a, b, t):
        t = min(1.0, max(0.0, t))
        return a * (1 - t) + b * t

    noise = rng.random((64, 64))
    noise2 = rng.random((64, 64))

    # --- spear head: dark battle-worn iron, bright honed edges, raised midrib, old blood
    edge_hi = hexc("#e6e4ea")
    edge_lo = hexc("#a9a6b0")
    iron_lt = hexc("#77737f")
    iron_dk = hexc("#3e3b44")
    rib = hexc("#8d8995")
    blood = hexc("#5e0f12")

    def blade(px, py, w, h):
        x = 5.75 + (px + 0.5) / PX
        y = 32.0 - (py + 0.5) / PX
        hw = blade_half(y)
        dx = abs(x - 8.0)
        if hw <= 0.01 or dx > hw + 0.3:
            return edge_lo
        d = hw - dx
        t = (y - BLADE_Y0) / (BLADE_Y1 - BLADE_Y0)
        if d < 0.3:
            c = mix(edge_hi, edge_lo, d / 0.3)
        elif dx < 0.2:
            c = rib.copy() if (x - 8.0) < 0 else mix(rib, iron_dk, 0.35)
        else:
            # flat of the blade: lit on the left of the rib, shadowed on the right (diamond section)
            k = (dx - 0.2) / max(0.3, hw - 0.5)
            c = mix(iron_dk, iron_lt, k) if x < 8 else mix(iron_dk, iron_lt, k * 0.55)
        # forge scale / pitting
        c = c.copy()
        c[:3] *= 0.9 + noise[py, px] * 0.18
        # old blood creeping from the edges on the lower half
        stain = (0.55 - t) * 2.2 - d * 0.9 + noise2[py, px] * 0.6
        if stain > 0.55:
            c = mix(c, blood, min(0.75, (stain - 0.55) * 2.5))
        if t < 0.04:
            c = mix(c, hexc("#2b2930"), 0.6)
        return c

    put("blade", blade)

    def edge(px, py, w, h):
        c = mix(edge_hi, edge_lo, 0.3 + 0.4 * noise[py, px + 20])
        return c

    put("edge", edge)

    # --- shaft: dark ash wood with long grain
    def wood(px, py, w, h):
        g = 0.5 + 0.5 * math.sin(px * 2.3 + math.sin(py * 0.21) * 1.5)
        c = mix(hexc("#2c1a12"), hexc("#4a2e1e"), g)
        c = c.copy()
        c[:3] *= 0.88 + noise[py, (px * 5 + 7) % 64] * 0.2
        if noise2[py, px] > 0.96:
            c = mix(c, hexc("#1a0f0a"), 0.8)   # knots / nicks
        if px == 0 or px == w - 1:
            c[:3] *= 0.78
        return c

    put("wood", wood)

    def leather(px, py, w, h):
        band = ((py * 2 + px) // 3) % 2
        c = hexc("#3b2216") if band else hexc("#5a3522")
        if (py * 2 + px) % 3 == 0:
            c = mix(c, hexc("#1d0f09"), 0.55)
        c = c.copy(); c[:3] *= 0.9 + noise[py, px + 30] * 0.2
        return c

    put("leather", leather)

    def bronze(px, py, w, h):
        c = mix(hexc("#7a4f1f"), hexc("#d39a4a"), 0.5 + 0.5 * math.sin(py * 1.1 + px * 0.6))
        if py % 4 == 0:
            c = hexc("#5a3816")
        if (px * 3 + py * 5) % 13 == 0:
            c = hexc("#f4cf86")
        c = c.copy(); c[:3] *= 0.92 + noise[py, px + 40] * 0.14
        return c

    put("bronze", bronze)

    def dbronze(px, py, w, h):
        c = mix(hexc("#4a3218"), hexc("#946530"), 0.5 + 0.5 * math.sin(py * 0.9))
        if noise2[py + 16, px] > 0.82:
            c = mix(c, hexc("#3f6b5a"), 0.55)  # verdigris
        if px == 0:
            c = mix(c, hexc("#e0ad62"), 0.5)
        return c

    put("dbronze", dbronze)

    # --- war banner: crimson wool, gold trim along the top, gold Ares helm + spear emblem,
    #     ragged transparent lower edge, worn holes and dark folds
    x0b, y0b, x1b, y1b = region("banner")
    bw = x1b - x0b

    def helm_mask(u, v):
        # emblem centre on the banner (units)
        cu, cv = 4.6, 4.3
        a, b = (u - cu) / 1.55, (v - cv) / 1.55
        dome = (a / 1.15) ** 2 + ((b + 0.15) / 1.05) ** 2 < 1.0 and b < 0.55
        cheek = abs(a) < 1.05 and 0.3 < b < 1.35 and abs(a) > 0.32
        eye = abs(a) < 0.55 and -0.05 < b < 0.3
        crest = -1.75 < b < -0.75 and abs(a + 0.15 * b) < 0.28 + 0.12 * (b + 1.75)
        spear = abs(a - 1.65) < 0.1 and -2.0 < b < 1.9
        spear_tip = abs(a - 1.65) < (0.3 * (b + 2.6)) and -2.6 < b < -2.0
        return (dome or cheek or crest or spear or spear_tip) and not eye

    def banner(px, py, w, h):
        u = (px + 0.5) / PX / KU   # cloth units
        v = (py + 0.5) / PX / KV
        bottom = banner_bottom(u)
        if v > bottom:
            return np.array([0, 0, 0, 0], np.float32)
        fold = 0.5 + 0.5 * math.sin(u * 2.4 + v * 0.35)
        c = mix(hexc("#5e0a12"), hexc("#a8141f"), fold)
        c = c.copy(); c[:3] *= 0.9 + noise[py, px] * 0.16
        if v > bottom - 0.55:
            c = mix(c, hexc("#2d0508"), 0.55)          # frayed, darker edge
        if v < 0.75:
            c = hexc("#c9952f") if v > 0.28 else hexc("#7a5415")  # gold trim
        elif v < 1.0 and (int(u * 2.2) % 3 == 0):
            c = hexc("#c9952f")                        # meander dots under the trim
        if helm_mask(u, v):
            c = mix(hexc("#d6a23c"), hexc("#f3d27a"), noise2[py, px])
        # holes
        for (hu, hv, r) in ((9.7, 2.6, 0.45), (2.2, 6.6, 0.36), (7.6, 5.4, 0.3), (11.6, 1.9, 0.3)):
            if (u - hu) ** 2 + (v - hv) ** 2 < r * r:
                return np.array([0, 0, 0, 0], np.float32)
        return c

    put("banner", banner)

    def lash(px, py, w, h):
        c = mix(hexc("#6a0b14"), hexc("#a3161f"), 0.5 + 0.5 * math.sin(px * 1.9))
        c = c.copy(); c[:3] *= 0.9 + noise[py + 32, px] * 0.14
        if py % 8 == 0:
            c = mix(c, hexc("#3a050a"), 0.6)   # wrap seams
        return c

    put("lash", lash)

    def iron(px, py, w, h):
        c = mix(hexc("#2a282e"), hexc("#5b5763"), 0.5 + 0.5 * math.sin(px * 1.4))
        c = c.copy(); c[:3] *= 0.88 + noise[py + 20, px] * 0.2
        return c

    put("iron", iron)
    put("ember", lambda px, py, w, h: mix(hexc("#ffb36b"), hexc("#ff3b1e"), (px + py) / 6))
    return np.clip(T, 0, 255).astype(np.uint8)


# ---------------------------------------------------------------- elements
def uv_sub(mat, w, h, ox=0.0, oy=0.0):
    """Sub-rectangle of a material region with the face's own size (1:1 texel density)."""
    u0, v0, u1, v1 = MAT[mat]
    rw, rh = u1 - u0, v1 - v0
    w = min(abs(w), rw)
    h = min(abs(h), rh)
    ox = (ox % max(1e-6, rw - w + 1e-6)) if rw > w else 0
    oy = (oy % max(1e-6, rh - h + 1e-6)) if rh > h else 0
    w = max(w, 0.25)
    h = max(h, 0.25)
    a, b = u0 + ox, v0 + oy
    return [round(a, 3), round(b, 3), round(min(a + w, u1), 3), round(min(b + h, v1), 3)]


def box(frm, to, mat, rot=None, name=None, faces=None, side_mat=None, ox=0.0, oy=0.0, cap_mat=None):
    x1, y1, z1 = frm
    x2, y2, z2 = to
    sx, sy, sz = x2 - x1, y2 - y1, z2 - z1
    f = {}
    sm = side_mat or mat
    cm = cap_mat or sm
    spec = {
        "north": (mat, sx, sy), "south": (mat, sx, sy),
        "east": (sm, sz, sy), "west": (sm, sz, sy),
        "up": (cm, sx, sz), "down": (cm, sx, sz),
    }
    for k, (m, w, h) in spec.items():
        if faces is not None and k not in faces:
            continue
        f[k] = {"uv": uv_sub(m, w, h, ox, oy), "texture": "#0"}
    return Element(frm, to, f, rot, name)


def rot(axis, angle, origin):
    return {"axis": axis, "angle": angle, "origin": list(origin)}


def octo(y0, y1, half, mat, name, cap=None, oy=0.0):
    """Octagonal prism = square + same square turned 45 degrees about Y."""
    a = box((8 - half, y0, 8 - half), (8 + half, y1, 8 + half), mat, None, name, ox=0, oy=oy, cap_mat=cap)
    b = box((8 - half, y0, 8 - half), (8 + half, y1, 8 + half), mat, rot("y", 45, (8, y0, 8)),
            name + "_45", ox=0.3, oy=oy + 0.5, cap_mat=cap)
    return [a, b]


def build_elements():
    E = []
    # ---- sauroter: the bronze butt spike of a Greek dory
    E += [box((7.75, -16, 7.75), (8.25, -15.0, 8.25), "dbronze", rot("y", 45, (8, -16, 8)), "butt_tip")]
    E += octo(-15.0, -14.0, 0.42, "dbronze", "butt_a")
    E += octo(-14.0, -12.8, 0.62, "dbronze", "butt_b", oy=1.5)
    E += octo(-12.8, -11.6, 0.82, "dbronze", "butt_c", oy=3.0)
    E += octo(-11.6, -11.0, 1.0, "bronze", "butt_collar")
    # ---- shaft (dark ash)
    E += octo(-11.0, -8.0, 0.8, "wood", "shaft0")
    E += octo(-8.0, -7.5, 0.93, "bronze", "ring_low")
    E += octo(-7.5, -4.0, 0.8, "wood", "shaft1", oy=3.5)
    E += octo(-4.0, -3.6, 0.96, "bronze", "grip_cap_low")
    E += octo(-3.6, 0.3, 0.88, "leather", "grip_a")
    E += octo(0.3, 4.2, 0.88, "leather", "grip_b", oy=1.0)
    E += octo(4.2, 4.6, 0.96, "bronze", "grip_cap_high")
    E += octo(4.6, 9.4, 0.8, "wood", "shaft2", oy=7.0)
    # ---- banner sleeve (the cloth wraps the pole) + lashing
    E += octo(9.2, 15.6, 0.9, "lash", "sleeve")
    E += octo(11.6, 12.1, 1.0, "bronze", "sleeve_ring")
    E += octo(15.6, 16.2, 1.02, "bronze", "head_ring")
    # ---- iron socket of the head
    E += octo(16.2, 17.4, 0.86, "iron", "socket_a")
    E += octo(17.4, 17.8, 0.96, "bronze", "socket_bind")
    E += octo(17.8, 18.8, 0.74, "iron", "socket_b")
    E += octo(18.8, 19.7, 0.62, "iron", "socket_c")

    # ---- spear head: 0.5-unit slices following the long leaf profile (diamond section)
    y = BLADE_Y0
    i = 0
    while y < BLADE_Y1 - 0.75:
        y2 = y + 0.5
        h = blade_half((y + y2) / 2)

        def front_uv(xa, xb, ya, yb):
            return [round(xa - 5.75, 3), round(32 - yb, 3), round(xb - 5.75, 3), round(32 - ya, 3)]

        def back_uv(xa, xb, ya, yb):
            u = front_uv(xa, xb, ya, yb)
            return [u[2], u[1], u[0], u[3]]

        for (hw, zt, nm) in ((h, 0.24, "blade"), (h * 0.55, 0.4, "bevel")):
            if hw < 0.12:
                continue
            xa, xb = 8 - hw, 8 + hw
            faces = {
                "south": {"uv": front_uv(xa, xb, y, y2), "texture": "#0"},
                "north": {"uv": back_uv(xa, xb, y, y2), "texture": "#0"},
                "east": {"uv": uv_sub("edge", 2 * zt, 0.5, 0, i * 0.5), "texture": "#0"},
                "west": {"uv": uv_sub("edge", 2 * zt, 0.5, 0, i * 0.5), "texture": "#0"},
                "up": {"uv": uv_sub("edge", 2 * hw, 2 * zt, 0, i * 0.5), "texture": "#0"},
                "down": {"uv": uv_sub("edge", 2 * hw, 2 * zt, 0, i * 0.5), "texture": "#0"},
            }
            E.append(Element((xa, y, 8 - zt), (xb, y2, 8 + zt), faces, None, f"{nm}{i}"))
        y = y2
        i += 1
    tipc = BLADE_Y1 - 0.62
    E.append(box((7.66, tipc - 0.34, 7.8), (8.34, tipc + 0.34, 8.2), "edge", rot("z", 45, (8, tipc, 8)), "tip"))
    # raised midrib, both faces
    E.append(box((7.82, 19.6, 7.45), (8.18, 30.4, 8.55), "edge", None, "midrib", side_mat="edge", cap_mat="edge"))
    # barbs flaring back from the base of the head
    barb = box((9.0, 19.0, 7.82), (9.42, 20.5, 8.18), "edge", rot("z", 22.5, (9.21, 20.5, 8)), "barb")
    E += [barb, barb.mirrored_x()]

    # ---- the war banner: four cloth panels folded in a zig-zag so it reads as a waving flag.
    #      Both faces use the same painted banner (mirrored on the back); the ragged edge is alpha.
    angles = [22.5, -22.5, 22.5, 0.0, -22.5, 22.5]
    L = BANNER_W / len(angles)
    sx, sz = BANNER_X0, 8.0
    u0, v0 = MAT["banner"][0], MAT["banner"][1]
    top = BANNER_TOP
    for k, a in enumerate(angles):
        ua, ub = k * L, (k + 1) * L
        frm = (sx, top - BANNER_H, sz - 0.06)
        to = (sx + L + (0.12 if k < len(angles) - 1 else 0), top, sz + 0.06)
        front = [round(u0 + ua * KU, 3), round(v0, 3), round(u0 + ub * KU, 3), round(v0 + BANNER_H * KV - 0.1, 3)]
        back = [front[2], front[1], front[0], front[3]]
        faces = {
            "south": {"uv": front, "texture": "#0"},
            "north": {"uv": back, "texture": "#0"},
            "up": {"uv": [round(u0 + ua * KU, 3), v0, round(u0 + ub * KU, 3), v0 + 0.25], "texture": "#0"},
        }
        E.append(Element(frm, to, faces, rot("y", a, (sx, top, sz)), f"banner{k}", shade=True))
        r = math.radians(a)
        sx, sz = sx + L * math.cos(r), sz - L * math.sin(r)
    # tie cords at the top corner of the banner
    E.append(box((8.7, 14.9, 7.7), (9.5, 15.7, 8.3), "lash", None, "knot"))
    E.append(box((9.15, 12.2, 7.88), (9.45, 14.95, 8.06), "lash", rot("z", 22.5, (9.3, 14.95, 8)), "cord"))
    return E


# ---------------------------------------------------------------- display transforms
# Item frame conventions (see tools/rig.py): in third person +Y of the display
# space points out of the fist ("forward" when the arm hangs), -Z points up.
# The grip centre is model point (8, 1.5, 8).
GRIP = np.array([8.0, 0.3, 8.0])


def grip_translation(rot_deg, scale, target):
    """Display translation so that model point GRIP lands on `target` (px, display space)."""
    from mcmodel import rot_matrix
    rx, ry, rz = rot_deg
    R = rot_matrix("x", rx) @ rot_matrix("y", ry) @ rot_matrix("z", rz)
    v = (GRIP - 8.0) * scale
    t = np.array(target) - R @ v
    return [round(float(t[0]), 2), round(float(t[1]), 2), round(float(t[2]), 2)]


DISPLAY_PARAMS = {
    # rotation, scale, where the grip should sit (px in display space)
    "thirdperson_righthand": ((0, 0, 0), 0.78, (0.0, -1.1, 1.3)),
    "thirdperson_lefthand": ((0, 0, 0), 0.78, (0.0, -1.1, 1.3)),
    "firstperson_righthand": ((-48, -14, 12), 0.62, (0.6, 2.4, -0.8)),
    "firstperson_lefthand": ((-48, -14, 12), 0.62, (0.6, 2.4, -0.8)),
}


def display_block():
    d = {}
    for k, (r, s, tgt) in DISPLAY_PARAMS.items():
        d[k] = {"rotation": list(r), "translation": grip_translation(r, s, tgt), "scale": [s, s, s]}
    # GUI/ground/fixed use the 2D icon (swapped in code); keep sane values anyway
    d["gui"] = {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.32, 0.32, 0.32]}
    d["ground"] = {"rotation": [90, 0, 0], "translation": [0, 2, 0], "scale": [0.35, 0.35, 0.35]}
    d["fixed"] = {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}
    d["head"] = {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]}
    return d


def main():
    os.makedirs(os.path.dirname(TEX_PATH), exist_ok=True)
    os.makedirs(os.path.dirname(MODEL_PATH), exist_ok=True)
    tex = make_texture()
    Image.fromarray(tex, "RGBA").save(TEX_PATH)
    E = build_elements()
    validate(E, "spear")
    write_model(MODEL_PATH, E, {"0": "ares_spear:item/spear_of_ares_model",
                                "particle": "ares_spear:item/spear_of_ares_model"}, display_block())
    print(f"spear: {len(E)} elements -> {MODEL_PATH}")
    return E, tex


if __name__ == "__main__":
    main()
