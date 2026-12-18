"""
Everything else that is drawn: the ancient altar mesh + texture, the inventory icons
(rendered from the 3D spear, painted medallion for the Mark of War) and the VFX textures.
"""
import math
import os
import sys
import numpy as np
import cv2

sys.path.insert(0, os.path.dirname(__file__))
import gen_mesh as G  # noqa: E402
from mesh import Mesh, lathe, write_bin, Raster, _norm  # noqa: E402
from rig import Rx, Ry, Rz, T  # noqa: E402

RES = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "ares_spear")
PREV = os.path.join(os.path.dirname(__file__), "..", "preview")
rng = np.random.default_rng(99)
fbm, hexc, lerp = G.fbm, G.hexc, G.lerp

# ------------------------------------------------------------------ altar
AT = 512
AREG = {"stone": (0, 0, 0.5, 1.0), "band": (0.5, 0, 1.0, 0.25), "top": (0.5, 0.5, 1.0, 1.0), "bronze": (0.5, 0.25, 1.0, 0.5)}
ALTAR_TOP = 13.4


def altar_mesh():
    m = Mesh()
    oct8 = dict(flat=True, phase=math.pi / 8)
    m.extend(lathe([(0.0, 7.7), (1.4, 7.7), (1.6, 7.25), (2.5, 7.25), (2.7, 6.4), (3.0, 6.3)], 8, AREG["stone"], v_range=(0.75, 1.0), **oct8))
    m.extend(lathe([(3.0, 5.7), (5.0, 5.55)], 8, AREG["stone"], v_range=(0.55, 0.75), **oct8))
    m.extend(lathe([(5.0, 5.6), (8.6, 5.4)], 8, AREG["band"], **oct8))       # carved rune band (glows)
    m.extend(lathe([(8.6, 5.4), (10.4, 5.25)], 8, AREG["stone"], v_range=(0.35, 0.55), **oct8))
    m.extend(lathe([(10.4, 5.3), (10.6, 5.9), (11.5, 6.6), (12.6, 6.9), (13.2, 6.8), (ALTAR_TOP, 6.5)], 8, AREG["stone"],
                   v_range=(0.0, 0.35), **oct8))
    # bronze ring under the capital
    m.extend(lathe([(10.0, 5.32), (10.1, 5.6), (10.4, 5.62), (10.5, 5.32)], 8, AREG["bronze"], **oct8))
    # flat top with the rune circle (planar UV)
    u0, v0, u1, v1 = AREG["top"]
    n = 8
    for k in range(n):
        a0 = 2 * math.pi * k / n + math.pi / 8
        a1 = 2 * math.pi * (k + 1) / n + math.pi / 8
        pts = [(8, 8), (8 + 6.5 * math.cos(a1), 8 + 6.5 * math.sin(a1)), (8 + 6.5 * math.cos(a0), 8 + 6.5 * math.sin(a0)), (8, 8)]
        q = []
        for (x, z) in pts:
            q.append((x, ALTAR_TOP, z, u0 + (u1 - u0) * (x - 1.5) / 13, v0 + (v1 - v0) * (z - 1.5) / 13, 0, 1, 0))
        m.add(q)
    # four bronze horns on the capital corners (curving up and out)
    for k in range(4):
        ang = math.pi / 4 + k * math.pi / 2
        cx, cz = 8 + 6.2 * math.cos(ang), 8 + 6.2 * math.sin(ang)
        prof = []
        for i in range(7):
            t = i / 6
            prof.append((12.2 + 3.2 * t, 0.55 * (1 - t) + 0.02))
        horn = lathe(prof, 8, AREG["bronze"], cx=cx, cz=cz)
        # bend outward: shear x/z with height
        arr = horn.quads
        for q in arr:
            for v in q:
                t = max(0.0, (v[1] - 12.2) / 3.2)
                v[0] += math.cos(ang) * 1.1 * t * t
                v[2] += math.sin(ang) * 1.1 * t * t
        m.extend(horn)
    return m


def altar_texture():
    img = np.zeros((AT, AT, 4), np.float32)
    glow = np.zeros((AT, AT, 3), np.float32)

    def reg(name):
        u0, v0, u1, v1 = AREG[name]
        return int(u0 * AT), int(v0 * AT), int(u1 * AT), int(v1 * AT)

    # stone: dark basalt / blackstone with gold veins and chipped edges
    x0, y0, x1, y1 = reg("stone")
    w, h = x1 - x0, y1 - y0
    n1 = fbm(h, w, 40, 5, 1)
    n2 = fbm(h, w, 12, 3, 2)
    col = lerp(hexc("#17141a"), hexc("#3d3640"), n1 * 0.8 + n2 * 0.3)
    vein = np.abs(np.sin(n1 * 22 + n2 * 4)) < 0.05
    col = np.where(vein[..., None], lerp(col, hexc("#c9953a"), 0.75), col)
    cracks = (cv2.Canny((n2 * 255).astype(np.uint8), 60, 120) > 0)
    col = np.where(cracks[..., None], col * 0.6, col)
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255
    glow[y0:y1, x0:x1] = np.where(vein[..., None], hexc("#ff7a2a") * 0.08, 0)

    # rune band: deeply carved glyphs glowing crimson
    x0, y0, x1, y1 = reg("band")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    col = lerp(hexc("#141116"), hexc("#2e2830"), fbm(h, w, 20, 4, 3))
    rune = np.zeros((h, w), np.uint8)
    cell = w // 16
    for k in range(16):
        cx = k * cell + cell // 2
        r2 = np.random.default_rng(k + 5)
        for _ in range(3):
            pa = (int(cx + r2.integers(-cell // 3, cell // 3)), int(h * r2.uniform(0.25, 0.75)))
            pb = (int(cx + r2.integers(-cell // 3, cell // 3)), int(h * r2.uniform(0.2, 0.8)))
            cv2.line(rune, pa, pb, 255, 3, cv2.LINE_AA)
        cv2.circle(rune, (cx, int(h * 0.5)), int(cell * 0.12), 255, 2, cv2.LINE_AA)
    cv2.line(rune, (0, int(h * 0.1)), (w, int(h * 0.1)), 255, 2, cv2.LINE_AA)
    cv2.line(rune, (0, int(h * 0.9)), (w, int(h * 0.9)), 255, 2, cv2.LINE_AA)
    rf = rune.astype(np.float32) / 255
    col = lerp(col, hexc("#ff3b22"), rf)
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255
    blur = cv2.GaussianBlur(rf, (0, 0), 3)
    glow[y0:y1, x0:x1] = hexc("#ff2a10")[None, None] * np.clip(rf * 0.9 + blur * 0.5, 0, 1)[..., None]

    # bronze
    x0, y0, x1, y1 = reg("bronze")
    w, h = x1 - x0, y1 - y0
    n = fbm(h, w, 16, 4, 7)
    col = lerp(hexc("#5a3815"), hexc("#d49a4c"), n)
    vm = np.clip((fbm(h, w, 24, 4, 8) - 0.6) * 4, 0, 1)
    col = lerp(col, hexc("#3e7563"), vm * 0.6)
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255

    # top: polished slab with a carved rune circle and a crack where the spear is planted
    x0, y0, x1, y1 = reg("top")
    w, h = x1 - x0, y1 - y0
    gy, gx = np.mgrid[0:h, 0:w].astype(np.float32)
    u = (gx + 0.5) / w * 13 + 1.5 - 8
    v = (gy + 0.5) / h * 13 + 1.5 - 8
    r = np.hypot(u, v)
    a = np.arctan2(v, u)
    col = lerp(hexc("#1c181e"), hexc("#3a3239"), fbm(h, w, 30, 4, 11))
    ring = ((np.abs(r - 5.4) < 0.12) | (np.abs(r - 4.4) < 0.08))
    ticks = (r > 4.5) & (r < 5.3) & (np.abs(np.sin(a * 12)) < 0.12)
    glyph = (r > 4.55) & (r < 5.25) & (np.abs(np.sin(a * 24 + r * 3)) < 0.08)
    inner = (np.abs(r - 2.2) < 0.08) | ((r < 2.2) & (np.abs(np.sin(a * 4)) < 0.03))
    crack = np.zeros((h, w), np.uint8)
    cxp, cyp = w // 2, h // 2
    r3 = np.random.default_rng(3)
    for k in range(7):
        ang = k * 2 * math.pi / 7 + r3.uniform(-0.3, 0.3)
        px, py = cxp, cyp
        for s in range(6):
            ang += r3.uniform(-0.5, 0.5)
            nx, ny = int(px + math.cos(ang) * r3.uniform(10, 22)), int(py + math.sin(ang) * r3.uniform(10, 22))
            cv2.line(crack, (px, py), (nx, ny), 255, max(1, 3 - s // 2), cv2.LINE_AA)
            px, py = nx, ny
    cf = crack.astype(np.float32) / 255
    carve = (ring | ticks | glyph | inner).astype(np.float32)
    col = lerp(col, hexc("#ff4a2a"), carve * 0.9)
    col = lerp(col, hexc("#0a0406"), cf)
    img[y0:y1, x0:x1, :3] = col
    img[y0:y1, x0:x1, 3] = 255
    glow[y0:y1, x0:x1] = hexc("#ff2a10")[None, None] * np.clip(carve * 0.8 + cf * 0.55, 0, 1)[..., None]
    return np.clip(img, 0, 255).astype(np.uint8), np.clip(glow, 0, 255).astype(np.uint8)


# ------------------------------------------------------------------ icons
def spear_icon(size=128):
    spear = G.build_spear().array()
    tex, glow = G.paint()
    banner = G.banner_mesh(0.15).array()
    r = Raster(size, size, bg=(0, 0, 0), ss=4)
    # lay the spear diagonally (tip to the upper right), slightly turned so the banner shows
    M = Rz(math.radians(-45)) @ Ry(math.radians(-18)) @ Rx(math.radians(8)) @ T(-8, -8.6, -8)
    r.draw(spear, tex, M, ("ortho", size / 33.5), glow=glow)
    r.draw(banner, tex, M, ("ortho", size / 33.5), glow=glow)
    rgb = r.image().astype(np.float32)
    a = r.alpha().astype(np.float32)
    # soft dark outline so it reads on any slot background
    halo = cv2.dilate(a, np.ones((3, 3), np.uint8))
    halo = cv2.GaussianBlur(halo, (0, 0), 1.0)
    out = np.zeros((size, size, 4), np.float32)
    out[..., :3] = rgb
    out[..., 3] = np.maximum(a, halo * 0.75)
    edge = (halo > a)
    out[..., :3] = np.where(edge[..., None], rgb * (a / 255.0)[..., None] + hexc("#140306") * (1 - a / 255.0)[..., None], rgb)
    return np.clip(out, 0, 255).astype(np.uint8)


def mark_icon(size=128):
    s = 4
    S = size * s
    img = np.zeros((S, S, 4), np.float32)
    gy, gx = np.mgrid[0:S, 0:S].astype(np.float32)
    c = S / 2
    u = (gx - c) / (S / 2)
    v = (gy - c) / (S / 2)
    r = np.hypot(u, v)
    a = np.arctan2(v, u)
    n = fbm(S, S, 60, 4, 77)
    # bronze rim with notches (a war seal)
    rim = (r < 0.94) & (r > 0.74)
    notches = (r > 0.86) & (np.abs(np.sin(a * 16)) > 0.93)
    bronze = lerp(hexc("#6a4318"), hexc("#f0c070"), np.clip(0.55 - v * 0.45 + (n - 0.5) * 0.6, 0, 1))
    enamel = lerp(hexc("#4a0610"), hexc("#c51c27"), np.clip(0.75 - r * 0.7 + (n - 0.5) * 0.4, 0, 1))
    col = np.zeros((S, S, 3), np.float32)
    col[:] = enamel
    col = np.where(rim[..., None], bronze, col)
    runes = (r > 0.78) & (r < 0.84) & (np.abs(np.sin(a * 30 + np.sin(a * 7) * 2)) < 0.25)
    col = np.where(runes[..., None], hexc("#ff5a30"), col)
    # emblem: aspis ring + lambda + spear (same as the banner)
    ring = (np.abs(r - 0.5) < 0.055)
    lam = (np.abs(np.abs(u) * 1.6 - v * 0.9 - 0.12) < 0.06) & (v < 0.36) & (v > -0.4) & (r < 0.42)
    ang = math.radians(42)
    ax, ay = math.cos(ang), -math.sin(ang)
    along = u * ax + v * ay
    across = -u * ay + v * ax
    shaft = (np.abs(across) < 0.035) & (along > -0.95) & (along < 0.55) & ~((r < 0.56) & (r > 0.44))
    head = (along >= 0.55) & (along < 0.88) & (np.abs(across) < 0.1 * np.maximum(np.sin(np.clip((along - 0.55) / 0.33, 0, 1) * math.pi), 0) ** 0.8 + 0.01)
    emb = ring | lam | shaft | head
    gold = lerp(hexc("#b07a22"), hexc("#ffe7a0"), np.clip(0.6 - v * 0.5, 0, 1))
    col = np.where(emb[..., None], gold, col)
    # bevel light + shadow
    col *= (1.0 + 0.15 * (-v - u * 0.3))[..., None]
    alpha = (r < 0.94) | ((r < 0.99) & ~notches & (r > 0.9))
    alpha = (r < 0.95) & ~((r > 0.88) & notches)
    out = np.concatenate([np.clip(col, 0, 255), alpha[..., None] * 255.0], axis=2)
    # outer glow
    g = cv2.GaussianBlur(alpha.astype(np.float32), (0, 0), S * 0.02)
    glowc = hexc("#ff3a20")
    out[..., :3] = np.where(alpha[..., None], out[..., :3], glowc)
    out[..., 3] = np.maximum(out[..., 3], g * 120)
    return cv2.resize(np.clip(out, 0, 255).astype(np.uint8), (size, size), interpolation=cv2.INTER_AREA)


# ------------------------------------------------------------------ VFX textures (white/greyscale, tinted in code)
def vfx():
    out = {}
    S = 512
    gy, gx = np.mgrid[0:S, 0:S].astype(np.float32)
    u = (gx - S / 2) / (S / 2)
    v = (gy - S / 2) / (S / 2)
    r = np.hypot(u, v)
    a = np.arctan2(v, u)
    # rune circle (ritual)
    m = np.zeros((S, S), np.float32)
    for rr, wd in ((0.96, 0.012), (0.88, 0.008), (0.62, 0.01), (0.56, 0.006), (0.3, 0.008)):
        m = np.maximum(m, np.clip(1 - np.abs(r - rr) / wd, 0, 1))
    band = (r > 0.89) & (r < 0.955)
    glyph = band & (np.abs(np.sin(a * 36 + np.sin(a * 5) * 3)) < 0.18)
    m = np.maximum(m, glyph.astype(np.float32))
    tri = np.zeros((S, S), np.uint8)
    for k in range(2):
        pts = [(int(S / 2 + 0.6 * S / 2 * math.cos(a0)), int(S / 2 + 0.6 * S / 2 * math.sin(a0)))
               for a0 in [k * math.pi / 3 + i * 2 * math.pi / 3 - math.pi / 2 for i in range(3)]]
        cv2.polylines(tri, [np.array(pts)], True, 255, 3, cv2.LINE_AA)
    m = np.maximum(m, tri.astype(np.float32) / 255)
    spokes = (r > 0.62) & (r < 0.88) & (np.abs(np.sin(a * 8)) < 0.02)
    m = np.maximum(m, spokes.astype(np.float32))
    soft = cv2.GaussianBlur(m, (0, 0), 4) * 0.6
    out["rune_circle"] = np.clip(m + soft, 0, 1)
    # Ares emblem ring (war's roar): shield ring + lambda + spear inside a laurel of spikes
    m = np.zeros((S, S), np.float32)
    m = np.maximum(m, np.clip(1 - np.abs(r - 0.92) / 0.03, 0, 1))
    m = np.maximum(m, ((r > 0.72) & (r < 0.9) & (np.abs(np.sin(a * 18)) > 0.9)).astype(np.float32) * np.clip(1 - (r - 0.72) / 0.18, 0, 1))
    lam = (np.abs(np.abs(u) * 1.6 - v * 0.9 - 0.1) < 0.045) & (v < 0.35) & (v > -0.42)
    ring = np.abs(r - 0.5) < 0.035
    m = np.maximum(m, (lam | ring).astype(np.float32))
    out["ares_emblem"] = np.clip(m + cv2.GaussianBlur(m, (0, 0), 5) * 0.7, 0, 1)
    # shockwave: soft ring with a bright leading edge
    S2 = 256
    gy2, gx2 = np.mgrid[0:S2, 0:S2].astype(np.float32)
    r2 = np.hypot((gx2 - S2 / 2) / (S2 / 2), (gy2 - S2 / 2) / (S2 / 2))
    ring = np.clip(1 - np.abs(r2 - 0.9) / 0.08, 0, 1) ** 1.5 + np.clip((r2 - 0.55) / 0.35, 0, 1) ** 3 * (r2 < 0.98) * 0.5
    noise = fbm(S2, S2, 16, 3, 5)
    out["shockwave"] = np.clip(ring * (0.75 + 0.5 * noise), 0, 1)
    # beam: soft horizontal gradient (u across), for slash trails and the crimson bolt
    bx = np.linspace(-1, 1, 64)
    beam = np.exp(-(bx * 2.6) ** 2)[None, :].repeat(64, 0)
    out["beam"] = np.clip(beam + np.exp(-(bx * 9) ** 2)[None, :] * 0.6, 0, 1)
    # soft glow sprite
    out["glow"] = np.clip(np.exp(-(r2 * 2.2) ** 2), 0, 1)
    return out


def main():
    os.makedirs(os.path.join(RES, "meshes"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "entity"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "item"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "vfx"), exist_ok=True)
    os.makedirs(os.path.join(RES, "textures", "block"), exist_ok=True)
    am = altar_mesh()
    write_bin(os.path.join(RES, "meshes", "altar.bin"), [("altar", 0, am)])
    tex, glow = altar_texture()
    cv2.imwrite(os.path.join(RES, "textures", "entity", "ares_altar.png"), cv2.cvtColor(tex, cv2.COLOR_RGBA2BGRA))
    cv2.imwrite(os.path.join(RES, "textures", "entity", "ares_altar_glow.png"),
                cv2.cvtColor(np.concatenate([glow, np.full(glow.shape[:2] + (1,), 255, np.uint8)], 2), cv2.COLOR_RGBA2BGRA))
    # block particle texture (breaking particles) = a crop of the stone
    cv2.imwrite(os.path.join(RES, "textures", "block", "ares_altar_particle.png"),
                cv2.cvtColor(cv2.resize(tex[0:128, 0:128], (32, 32), interpolation=cv2.INTER_AREA), cv2.COLOR_RGBA2BGRA))
    si = spear_icon()
    cv2.imwrite(os.path.join(RES, "textures", "item", "spear_of_ares.png"), cv2.cvtColor(si, cv2.COLOR_RGBA2BGRA))
    mi = mark_icon()
    cv2.imwrite(os.path.join(RES, "icon.png"), cv2.cvtColor(mark_icon(256), cv2.COLOR_RGBA2BGRA))
    cv2.imwrite(os.path.join(RES, "textures", "item", "mark_of_war.png"), cv2.cvtColor(mi, cv2.COLOR_RGBA2BGRA))
    for k, m in vfx().items():
        # additive "eyes" layer: brightness is the intensity, alpha stays opaque
        a = (m * 255).astype(np.uint8)
        rgba = np.stack([a, a, a, np.full_like(a, 255)], axis=2)
        cv2.imwrite(os.path.join(RES, "textures", "vfx", k + ".png"), cv2.cvtColor(rgba, cv2.COLOR_RGBA2BGRA))
    print("altar quads", len(am.quads))
    # previews
    spear = G.build_spear().array()
    stex, sglow = G.paint()
    r = Raster(420, 420, bg=(34, 34, 42), ss=2)
    M = Rx(math.radians(16)) @ Ry(math.radians(25)) @ T(-8, -16, -8)
    r.draw(am.array(), tex, M, ("ortho", 11), glow=glow)
    SM = T(0, ALTAR_TOP + 7.0 - 2.8, 0)   # butt sunk into the slab
    from posekit import transform
    r.draw(transform(spear, M @ SM), stex, np.eye(4), ("ortho", 11), glow=sglow)
    r.draw(transform(G.banner_mesh(0.3).array(), M @ SM), stex, np.eye(4), ("ortho", 11), glow=sglow)
    alt = r.image()

    def on_slot(icon):
        bg = np.full((128, 128, 3), 139, np.float32)
        a = icon[..., 3:4] / 255.0
        return (icon[..., :3] * a + bg * (1 - a)).astype(np.uint8)
    icons = np.concatenate([on_slot(si), on_slot(mi)], 1)
    icons = cv2.copyMakeBorder(icons, 0, 420 - 128, 0, 0, cv2.BORDER_CONSTANT, value=(34, 34, 42))
    cv2.imwrite(os.path.join(PREV, "altar_icons.png"), cv2.cvtColor(np.concatenate([alt, icons], 1), cv2.COLOR_RGB2BGR))


if __name__ == "__main__":
    main()
