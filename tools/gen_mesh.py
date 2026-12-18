"""
Spear of Ares - smooth 3D mesh + 1024px painted atlas + glow map + inventory icon.

Proportions: the spear is 30.5 px long (about 1.9 blocks, a Minecraft
character is 1.8 blocks tall), axis along +Y, centred on x = z = 8.

Writes
  assets/ares_spear/meshes/spear.bin            rigid mesh (SpearMesh.java)
  assets/ares_spear/textures/entity/spear_of_ares.png       1024x1024 atlas
  assets/ares_spear/textures/entity/spear_of_ares_glow.png  emissive map (eyes layer)
The war banner is NOT in the .bin: the mod builds the cloth grid every frame
and waves it (SpearMesh.banner*). banner_points() below is the same formula,
used here only for previews and the icon.
"""
import math
import os
import sys
import numpy as np
import cv2

sys.path.insert(0, os.path.dirname(__file__))
from mesh import Mesh, lathe, loft, write_bin  # noqa: E402

RES = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "ares_spear")
TEX = 1024
rng = np.random.default_rng(7)

# ------------------------------------------------------------------ atlas layout (0..1)
def R(x0, y0, x1, y1):
    return (x0 / TEX, y0 / TEX, x1 / TEX, y1 / TEX)


REG = {
    "blade": R(0, 0, 256, 512),
    "wood": R(256, 0, 352, 1024),
    "leather": R(352, 0, 448, 512),
    "iron": R(352, 512, 448, 1024),
    "bronze": R(448, 0, 512, 512),
    "dbronze": R(448, 512, 512, 1024),
    "banner": R(512, 0, 1024, 512),
    "cord": R(512, 512, 640, 640),
    "gold": R(640, 512, 768, 640),
}

# ------------------------------------------------------------------ dimensions (px)
Y_BUTT = -7.0
Y_TIP = 23.5
BLADE_Y0 = 17.0
BLADE_HW = 1.2          # max half width used for the blade UV square
SHAFT_R = 0.36
GRIP_Y0, GRIP_Y1 = 5.05, 10.0   # leather wrap; the hand holds GRIP_Y
GRIP_Y = 7.4
# banner (must match SpearMesh.java)
BANNER_TOP = 14.3
BANNER_X0 = 8.0 + SHAFT_R + 0.02
BANNER_W = 9.5
BANNER_H = 5.3
BANNER_NU, BANNER_NV = 30, 14


def blade_half(t):
    pts = [(0.0, 0.34), (0.07, 0.72), (0.2, 1.05), (0.33, 1.12), (0.55, 0.94), (0.78, 0.55), (0.93, 0.18), (1.0, 0.0)]
    for (a, ha), (b, hb) in zip(pts, pts[1:]):
        if t <= b:
            k = (t - a) / (b - a)
            k = k * k * (3 - 2 * k)  # smoothstep between control points
            return ha + (hb - ha) * k
    return 0.0


def blade_thick(t):
    return 0.27 * (1 - t) ** 0.55 + 0.03


# ------------------------------------------------------------------ geometry
def build_spear():
    m = Mesh()
    S = 22  # segments around for round parts
    # sauroter: faceted 8-sided bronze spike
    m.extend(lathe([(Y_BUTT, 0.0), (-6.75, 0.07), (-5.7, 0.2), (-4.95, 0.31), (-4.72, 0.35)], 8, REG["dbronze"], flat=True,
                   phase=math.pi / 8))
    m.extend(lathe([(-4.72, 0.35), (-4.68, 0.43), (-4.56, 0.47), (-4.42, 0.45), (-4.32, 0.38)], S, REG["bronze"]))
    # lower shaft
    m.extend(lathe([(-4.32, 0.37), (-0.6, 0.365)], S, REG["wood"], v_range=(0.72, 1.0)))
    m.extend(lathe([(-0.6, 0.37), (-0.55, 0.42), (-0.43, 0.44), (-0.31, 0.42), (-0.26, 0.37)], S, REG["bronze"]))
    m.extend(lathe([(-0.26, 0.365), (4.8, 0.36)], S, REG["wood"], v_range=(0.5, 0.72)))
    # grip (where the hand rests when the spear stands upright): wrapped leather with slight ridges
    m.extend(lathe([(4.8, 0.37), (4.85, 0.45), (5.0, 0.46), (5.05, 0.41)], S, REG["bronze"]))
    prof = []
    y = GRIP_Y0
    k = 0
    while y < GRIP_Y1:
        prof.append((y, 0.405 if k % 2 == 0 else 0.425))
        y += 0.17
        k += 1
    prof.append((GRIP_Y1, 0.41))
    m.extend(lathe(prof, S, REG["leather"]))
    m.extend(lathe([(GRIP_Y1, 0.41), (GRIP_Y1 + 0.05, 0.46), (GRIP_Y1 + 0.2, 0.45), (GRIP_Y1 + 0.25, 0.37)], S, REG["bronze"]))
    # upper shaft (banner side)
    m.extend(lathe([(GRIP_Y1 + 0.25, 0.36), (14.45, 0.34)], S, REG["wood"], v_range=(0.0, 0.5)))
    # crimson cords lashing the banner to the pole
    for yc in (BANNER_TOP - 0.1, BANNER_TOP - 2.6):
        m.extend(lathe([(yc - 0.22, 0.345), (yc - 0.18, 0.39), (yc, 0.41), (yc + 0.18, 0.39), (yc + 0.22, 0.345)], S,
                       REG["cord"]))
    # head ring + iron socket with a bronze binding
    m.extend(lathe([(14.45, 0.35), (14.5, 0.44), (14.65, 0.47), (14.8, 0.44), (14.85, 0.38)], S, REG["bronze"]))
    m.extend(lathe([(14.85, 0.38), (15.55, 0.36)], S, REG["iron"], v_range=(0.6, 1.0)))
    m.extend(lathe([(15.55, 0.37), (15.6, 0.41), (15.8, 0.41), (15.85, 0.36)], S, REG["bronze"]))
    m.extend(lathe([(15.85, 0.35), (16.6, 0.31), (17.25, 0.27)], S, REG["iron"], v_range=(0.0, 0.6)))

    # spear head: diamond section with a raised midrib and honed bevels
    stations = []
    n = 48
    for i in range(n + 1):
        t = i / n
        t = t ** 0.92
        y = BLADE_Y0 + (Y_TIP - BLADE_Y0) * t
        hw = blade_half(t)
        th = blade_thick(t) * (1.0 if t < 0.999 else 0.0)
        bev = min(0.24, hw * 0.35)
        rib = min(0.14, hw * 0.3)
        loop = [
            (hw, 0.0),
            (hw - bev, 0.06 * th / 0.3),
            (rib, th * 0.78),
            (0.0, th),
            (-rib, th * 0.78),
            (-(hw - bev), 0.06 * th / 0.3),
            (-hw, 0.0),
            (-(hw - bev), -0.06 * th / 0.3),
            (-rib, -th * 0.78),
            (0.0, -th),
            (rib, -th * 0.78),
            (hw - bev, -0.06 * th / 0.3),
        ]
        stations.append((y, loop))
    u0, v0, u1, v1 = REG["blade"]

    def blade_uv(x, y, z, side):
        u = 0.5 + (x - 8.0) / (2 * BLADE_HW + 0.2) * (1 if side >= 0 else -1)
        v = (Y_TIP - y) / (Y_TIP - BLADE_Y0)
        return u0 + (u1 - u0) * min(max(u, 0), 1), v0 + (v1 - v0) * min(max(v, 0), 1)

    m.extend(loft(stations, blade_uv))
    # two small barbs flaring back from the base of the head
    for sgn in (1, -1):
        bst = []
        for i in range(7):
            t = i / 6
            y = 17.55 - 1.05 * t
            cx = sgn * (0.55 + 0.5 * t)
            w = 0.16 * (1 - t) + 0.02
            th = 0.1 * (1 - t) + 0.015
            bst.append((y, [(cx + w, 0), (cx, th), (cx - w, 0), (cx, -th)]))
        bst.reverse()
        m.extend(loft(bst, blade_uv))
    return m


def banner_points(time_s, nu=BANNER_NU, nv=BANNER_NV):
    """Same waving cloth formula as SpearMesh.java. Returns (nu+1, nv+1, 3) positions."""
    P = np.zeros((nu + 1, nv + 1, 3))
    for i in range(nu + 1):
        s = i / nu
        amp = 1.55 * s ** 1.3
        ph = 2 * math.pi * (1.3 * s - 0.85 * time_s)
        for j in range(nv + 1):
            t = j / nv
            w = math.sin(ph) * 0.75 + 0.25 * math.sin(2 * math.pi * (2.6 * s + 0.35 * t - 1.6 * time_s) + 0.4)
            x = BANNER_X0 + BANNER_W * s * (1 - 0.05 * s) - 0.18 * amp * abs(math.cos(ph))
            y = BANNER_TOP - BANNER_H * t * (1 - 0.12 * s) - 0.85 * s * s + 0.22 * amp * math.sin(ph + 1.1)
            z = 8.0 + amp * w
            P[i, j] = (x, y, z)
    return P


def banner_mesh(time_s):
    P = banner_points(time_s)
    nu, nv = P.shape[0] - 1, P.shape[1] - 1
    N = np.zeros_like(P)
    for i in range(nu + 1):
        for j in range(nv + 1):
            du = P[min(i + 1, nu), j] - P[max(i - 1, 0), j]
            dv = P[i, min(j + 1, nv)] - P[i, max(j - 1, 0)]
            n = np.cross(dv, du)
            N[i, j] = n / (np.linalg.norm(n) + 1e-9)
    u0, v0, u1, v1 = REG["banner"]
    front, back = Mesh(), Mesh()
    for i in range(nu):
        for j in range(nv):
            q = []
            for (a, b) in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1)):
                uu = u0 + (u1 - u0) * a / nu
                vv = v0 + (v1 - v0) * b / nv
                p = P[a, b] + N[a, b] * 0.025
                q.append((*p, uu, vv, *N[a, b]))
            front.add(q)
            qb = []
            for (a, b) in ((i, j + 1), (i + 1, j + 1), (i + 1, j), (i, j)):
                uu = u0 + (u1 - u0) * a / nu
                vv = v0 + (v1 - v0) * b / nv
                p = P[a, b] - N[a, b] * 0.025
                qb.append((*p, uu, vv, *(-N[a, b])))
            back.add(qb)
    front.extend(back)
    return front


# ------------------------------------------------------------------ texture painting
def fbm(h, w, scale, octaves=4, seed=0):
    r = np.random.default_rng(seed)
    out = np.zeros((h, w), np.float32)
    amp = 1.0
    tot = 0
    for o in range(octaves):
        sh = max(2, int(h / scale * 2 ** o)); sw = max(2, int(w / scale * 2 ** o))
        n = r.random((sh, sw)).astype(np.float32)
        out += cv2.resize(n, (w, h), interpolation=cv2.INTER_CUBIC) * amp
        tot += amp
        amp *= 0.5
    return out / tot


def hexc(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], np.float32)


def lerp(a, b, t):
    t = np.clip(t, 0, 1)[..., None] if np.ndim(t) else np.clip(t, 0, 1)
    return a * (1 - t) + b * t


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)
    glow = np.zeros((TEX, TEX, 3), np.float32)

    def px(name):
        u0, v0, u1, v1 = REG[name]
        return int(u0 * TEX), int(v0 * TEX), int(u1 * TEX), int(v1 * TEX)

    # ---------------- blade (256 x 512): u across the width, v from tip (0) to base (1)
    x0, y0, x1, y1 = px("blade")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    v = (gy + 0.5) / h
    t = 1 - v                        # 0 base .. 1 tip
    xmod = ((gx + 0.5) / w - 0.5) * (2 * BLADE_HW + 0.2)   # model x offset from the axis
    hw = np.vectorize(blade_half)(t ** (1 / 0.92))
    dx = np.abs(xmod)
    d_edge = hw - dx
    brushed = fbm(h, w, 24, 3, 11)
    streak = cv2.GaussianBlur(rng.random((h, w)).astype(np.float32), (1, 41), 0)  # long brushing marks
    base = lerp(hexc("#3a3842"), hexc("#9a97a5"), np.clip(dx / np.maximum(hw, 0.05), 0, 1) * 0.9 + 0.1)
    # left flat catches light, right flat slightly darker (diamond section reads in the texture too)
    base = base * np.where(xmod < 0, 1.06, 0.9)[..., None]
    base = base * (0.86 + 0.28 * brushed[..., None]) * (0.92 + 0.16 * streak[..., None] * 3)
    edge = lerp(hexc("#f4f3f8"), hexc("#b4b1bd"), np.clip(d_edge / 0.22, 0, 1))
    col = np.where((d_edge < 0.22)[..., None], edge, base)
    rib = (dx < 0.05)
    col = np.where(rib[..., None], lerp(col, hexc("#d8d6df"), 0.6), col)
    # fuller rune groove (glows)
    groove = (dx > 0.075) & (dx < 0.125) & (t > 0.1) & (t < 0.62)
    # thin ember line in the fuller, brighter where the forge-runes are cut
    pulse = 0.55 + 0.45 * np.clip(np.sin(t * 60) * 3, -1, 1)
    col = np.where(groove[..., None], lerp(hexc("#5a0c0a"), hexc("#ff5a32"), pulse * 0.8), col)
    glow_blade = np.where(groove[..., None], hexc("#ff3a1c")[None, None, :] * (0.35 + 0.6 * pulse)[..., None], 0)
    # dried blood creeping up from the base and along the edges
    stain = fbm(h, w, 40, 4, 3)
    blood_amt = np.clip((0.25 - t) * 2.5 + (stain - 0.6) * 2.0, 0, 1) * 0.45
    col = lerp(col, hexc("#4a0b0e"), blood_amt)
    # darken the very base where it enters the socket
    col = lerp(col, hexc("#26242b"), np.clip((0.05 - t) * 20, 0, 1))
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255
    glow[y0:y1, x0:x1] = glow_blade

    # ---------------- wood (96 x 1024): u around, v along the shaft
    x0, y0, x1, y1 = px("wood")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    grain = np.sin(gx / w * 2 * math.pi * 9 + fbm(h, w, 60, 3, 5) * 9 + gy * 0.004)
    fine = cv2.GaussianBlur(rng.random((h, w)).astype(np.float32), (1, 61), 0)
    col = lerp(hexc("#2a1810"), hexc("#5a3824"), 0.5 + 0.35 * grain + (fine - 0.5) * 3)
    knots = fbm(h, w, 90, 2, 9)
    col = lerp(col, hexc("#1a0e08"), np.clip((knots - 0.72) * 6, 0, 1))
    nicks = rng.random((h, w)) > 0.9985
    nicks = cv2.dilate(nicks.astype(np.uint8), np.ones((3, 9), np.uint8)) > 0
    col = np.where(nicks[..., None], hexc("#7a5a3c"), col)  # pale fresh cuts in the wood
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255

    # ---------------- leather wrap
    x0, y0, x1, y1 = px("leather")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    band = np.mod(gy * 0.33 + gx * 0.55, 18) / 18
    shade = 0.55 + 0.45 * np.sin(band * math.pi)
    col = lerp(hexc("#24130b"), hexc("#6b3f25"), shade * (0.8 + 0.4 * fbm(h, w, 16, 3, 21)))
    seam = np.abs(band - 0.02) < 0.03
    col = np.where(seam[..., None], hexc("#140a05"), col)
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255

    # ---------------- bronze / dark bronze / iron
    for name, a, b, seed, verd in (("bronze", "#6e4317", "#e0a95a", 31, 0.0), ("dbronze", "#3f2a14", "#a4723a", 32, 0.45),
                                   ("iron", "#26252b", "#66626f", 33, 0.0), ("gold", "#8a5c14", "#f6d27a", 34, 0.0)):
        x0, y0, x1, y1 = px(name)
        w, h = x1 - x0, y1 - y0
        gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
        n1 = fbm(h, w, 20, 4, seed)
        sheen = 0.5 + 0.5 * np.sin(gx / w * 2 * math.pi * 2 + n1 * 2)
        col = lerp(hexc(a), hexc(b), 0.25 + 0.65 * sheen)
        if verd > 0:
            vmask = np.clip((fbm(h, w, 30, 4, seed + 7) - 0.58) * 5, 0, 1) * verd
            col = lerp(col, hexc("#3e7563"), vmask)
        img[y0:y1, x0:x1, :3] = col
        img[y0:y1, x0:x1, 3] = 255

    # ---------------- cord
    x0, y0, x1, y1 = px("cord")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    tw = 0.5 + 0.5 * np.sin((gx * 0.35 + gy * 0.9))
    img[y0:y1, x0:x1, :3] = lerp(hexc("#4d0710"), hexc("#b11a26"), tw)
    img[y0:y1, x0:x1, 3] = 255

    # ---------------- war banner (512 x 512): s along (0 at the pole), t down
    x0, y0, x1, y1 = px("banner")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    s = (gx + 0.5) / w
    t = (gy + 0.5) / h
    weave = (np.sin(gx * 1.9) * np.sin(gy * 1.9)) * 0.5 + 0.5
    folds = fbm(h, w, 120, 3, 41)
    col = lerp(hexc("#5a0710"), hexc("#b3141f"), 0.35 + 0.5 * folds + 0.08 * weave)
    # sun-bleached / soot near the free end and bottom
    soot = np.clip((s - 0.55) * 1.2 + (t - 0.6) * 0.8 + (fbm(h, w, 50, 4, 42) - 0.5), 0, 1)
    col = lerp(col, hexc("#2a0508"), soot * 0.65)
    # gold borders: along the top and the pole edge, with a meander (Greek key) band
    top_band = t < 0.07
    pole_band = s < 0.045
    gold = lerp(hexc("#a0701e"), hexc("#f5d27a"), 0.4 + 0.6 * fbm(h, w, 12, 2, 43))
    border = top_band | pole_band
    lines = (((t > 0.012) & (t < 0.026)) | ((t > 0.048) & (t < 0.06))) & ~(s < 0.0) | \
            ((((s > 0.008) & (s < 0.016)) | ((s > 0.03) & (s < 0.037))) & (t > 0.012))
    col = np.where(border[..., None], lerp(col, hexc("#3a0408"), 0.5), col)
    col = np.where(lines[..., None], gold, col)
    # emblem: Corinthian helmet over a spear, embroidered in gold (in cloth units: 9.5 x 6.2)
    U = s * BANNER_W
    V = t * BANNER_H
    # emblem: the sign of Ares - a hoplite shield (aspis) with the spear thrust through it
    cu, cv = 3.7, 3.25
    a = (U - cu)
    b = (V - cv)
    r = np.hypot(a, b)
    ring = (r > 1.05) & (r < 1.32)
    boss = r < 0.34
    lam = (np.abs(np.abs(a) * 1.6 - b * 0.9 - 0.2) < 0.11) & (b < 0.62) & (b > -0.7) & (r < 0.95)  # Lambda
    ang = math.radians(42)
    ax, ay = math.cos(ang), -math.sin(ang)          # spear axis (to the upper right)
    along = a * ax + b * ay
    across = -a * ay + b * ax
    shaft = (np.abs(across) < 0.075) & (along > -2.3) & (along < 1.9) & ~((r < 1.36) & (r > 0.0) & (along < 1.0) & (along > -1.0))
    head = (along >= 1.85) & (along < 3.0) & (np.abs(across) < 0.2 * np.maximum(np.sin(np.clip((along - 1.85) / 1.15, 0, 1) * math.pi), 0) ** 0.8 + 0.015)
    emblem = ring | lam | shaft | head | (boss & False)
    emb_col = lerp(hexc("#c68f2a"), hexc("#ffe08f"), np.clip(0.5 + 0.5 * np.sin(gx * 2.2) * np.sin(gy * 2.2) + 0.2, 0, 1))
    col = np.where(emblem[..., None], emb_col, col)
    outline = cv2.dilate(emblem.astype(np.uint8), np.ones((5, 5), np.uint8)).astype(bool) & ~emblem
    col = np.where(outline[..., None], hexc("#2a0306"), col)
    # alpha: ragged bottom, torn swallowtail at the free end, holes
    bottom = 1.0 - 0.32 * s ** 1.2
    tear = np.zeros_like(s)
    for (c, wd, dpt) in ((0.3, 0.05, 0.16), (0.52, 0.035, 0.3), (0.66, 0.06, 0.14), (0.83, 0.04, 0.34)):
        tear = np.maximum(tear, dpt * np.clip(1 - np.abs(s - c) / wd, 0, 1))
    fray = (fbm(h, w, 8, 3, 44) - 0.5) * 0.06 + 0.02 * np.sin(s * 80)
    cut = bottom - tear + fray
    # swallowtail: V-notch from the free end
    notch = (s > 0.86) & (np.abs(t - 0.42) < (s - 0.86) * 1.6)
    alpha = (t < cut) & ~notch
    holes = np.zeros_like(alpha)
    for (hs, ht, r) in ((0.72, 0.3, 0.025), (0.24, 0.74, 0.02), (0.6, 0.6, 0.016), (0.91, 0.15, 0.015)):
        holes |= ((s - hs) * 1.0) ** 2 + ((t - ht) * 0.65) ** 2 < r * r
    holes = holes & ~border
    alpha &= ~holes
    # burnt dark rim around tears and holes
    rim = cv2.dilate((~alpha).astype(np.uint8), np.ones((7, 7), np.uint8)).astype(bool) & alpha
    col = np.where(rim[..., None], lerp(col, hexc("#1a0203"), 0.7), col)
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = np.where(alpha, 255, 0)
    glow[y0:y1, x0:x1] = np.where(emblem[..., None], hexc("#ff9a2a") * 0.16, 0)

    return np.clip(img, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8)


def main():
    os.makedirs(os.path.join(RES, "meshes"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "entity"), exist_ok=True)
    spear = build_spear()
    write_bin(os.path.join(RES, "meshes", "spear.bin"), [("spear", 0, spear)])
    tex, glow = paint()
    cv2.imwrite(os.path.join(RES, "textures", "entity", "spear_of_ares.png"), cv2.cvtColor(tex, cv2.COLOR_RGBA2BGRA))
    ga = np.concatenate([glow, np.full(glow.shape[:2] + (1,), 255, np.uint8)], axis=2)
    cv2.imwrite(os.path.join(RES, "textures", "entity", "spear_of_ares_glow.png"), cv2.cvtColor(ga, cv2.COLOR_RGBA2BGRA))
    print("spear quads:", len(spear.quads))
    return spear, tex, glow


if __name__ == "__main__":
    main()
