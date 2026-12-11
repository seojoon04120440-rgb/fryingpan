#!/usr/bin/env python3
"""염력 모드 텍스처 생성기 (16x16 픽셀아트). 실행: python3 tools/gen_textures.py"""
import math
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "telekinesis", "textures")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


METALS = {
    "brass": dict(light="#fbe39a", mid="#e0ac48", dark="#b0772c", wall="#8f5e24", wall_dark="#6a4318",
                  outline="#3a2410", rivet="#7a4e1c"),
    "netherite": dict(light="#8a7c86", mid="#564a52", dark="#40363d", wall="#30282e", wall_dark="#221c20",
                      outline="#0e0a0c", rivet="#b46cff"),
}
GEMS = {
    "amethyst": ["#f6e6ff", "#c995ff", "#9150e6", "#5a2a9c"],
    "diamond": ["#ecfffd", "#86f4ec", "#2fc4c8", "#1b7a86"],
    "netherite": ["#ffe6ff", "#e785ff", "#a83ee6", "#5d168a"],
}


def save(img, rel):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def outline(img, color):
    """불투명 픽셀 둘레에 1px 외곽선."""
    w, h = img.size
    src = img.copy()
    px = img.load()
    sp = src.load()
    for y in range(h):
        for x in range(w):
            if sp[x, y][3] != 0:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and sp[nx, ny][3] != 0:
                    px[x, y] = color
                    break


def bracelet(metal, gem, trim=None):
    m = {k: hexc(v) for k, v in METALS[metal].items()}
    g = [hexc(c) for c in GEMS[gem]]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 6.2
    orx, ory, irx, iry = 7.0, 4.6, 5.0, 2.7

    def ring(x, y):
        dx, dy = x - cx, y - cy
        o = (dx / orx) ** 2 + (dy / ory) ** 2
        i = (dx / irx) ** 2 + (dy / iry) ** 2
        return o <= 1.0 and i > 1.0

    # 앞쪽 띠 벽(두께감)
    for y in range(16):
        for x in range(16):
            fx, fy = x + 0.5, y + 0.5
            if ring(fx, fy):
                continue
            for k in (1, 2, 3):
                if ring(fx, fy - k) and fy - k > cy - 0.5:
                    px[x, y] = m["wall"] if k < 3 else m["wall_dark"]
                    break
    # 뒤쪽 안쪽 벽 (구멍 안으로 보이는 띠 안쪽)
    for y in range(16):
        for x in range(16):
            fx, fy = x + 0.5, y + 0.5
            dx, dy = fx - cx, fy - cy
            if (dx / irx) ** 2 + (dy / iry) ** 2 <= 1.0 and fy < cy + 1.2:
                if (dx / irx) ** 2 + ((fy - 1.6 - cy) / iry) ** 2 > 1.0:
                    px[x, y] = m["wall_dark"]
    # 윗면
    for y in range(16):
        for x in range(16):
            fx, fy = x + 0.5, y + 0.5
            if not ring(fx, fy):
                continue
            ang = math.atan2(fy - cy, fx - cx)
            light = -math.cos(ang + math.pi * 0.25)  # 왼쪽 위가 밝게
            c = m["light"] if light > 0.55 else m["mid"] if light > -0.35 else m["dark"]
            px[x, y] = c
    # 리벳 / 장식
    for a in (math.pi * 0.95, math.pi * 1.5, math.pi * 0.05):
        rx = cx + math.cos(a) * (orx + irx) / 2
        ry = cy + math.sin(a) * (ory + iry) / 2
        px[int(rx), int(ry)] = m["rivet"]
    if trim:
        t = hexc(trim)
        for x in range(3, 13):
            y = int(cy + ory + 1.3)
            if px[x, y][3] and px[x, y] in (m["wall"],):
                px[x, y] = t
    # 앞쪽 보석 (벽 중앙)
    gx, gy = 7, int(cy + ory)
    pattern = {(0, -1): 1, (-1, 0): 1, (0, 0): 0, (1, 0): 2, (0, 1): 3, (1, -1): 1, (1, 1): 3, (2, 0): 3, (-1, 1): 2,
               (-1, -1): 0}
    for (dx, dy), idx in pattern.items():
        x, y = gx + dx, gy + dy
        if 0 <= x < 16 and 0 <= y < 16:
            px[x, y] = g[idx]
    outline(img, m["outline"])
    return img


def diamond_core():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    g = [hexc(c) for c in GEMS["diamond"]]
    v = [hexc(c) for c in GEMS["amethyst"]]
    brass = hexc("#e0ac48")
    brass_d = hexc("#9a6626")
    c = 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            d = abs(dx) + abs(dy)
            if d <= 6.0:
                facet = 0 if (dx < 0 and dy < 0) else 1 if dy < 0 else 2 if dx < 0 else 3
                px[x, y] = g[[0, 1, 2, 3][facet]] if d > 2.6 else v[1]
            if d <= 1.6:
                px[x, y] = v[0]
    # 황동 갈퀴 4개
    for (x, y) in ((7, 0), (8, 0), (7, 15), (8, 15), (0, 7), (0, 8), (15, 7), (15, 8)):
        px[x, y] = brass
    for (x, y) in ((7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8)):
        px[x, y] = brass_d
    outline(img, hexc("#0f3a40"))
    return img


def netherite_core():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    dark, mid, light = hexc("#2c2429"), hexc("#4d4148"), hexc("#7a6c76")
    p = [hexc(c) for c in GEMS["netherite"]]
    c = 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - c, y + 0.5 - c
            # 육각 케이스
            if abs(dy) <= 6.5 and abs(dx) * 0.87 + abs(dy) * 0.5 <= 6.0:
                px[x, y] = light if (dx + dy) < -5 else mid if (dx + dy) < 3 else dark
            r = math.hypot(dx, dy)
            if r <= 3.4:
                px[x, y] = p[2]
            if r <= 2.3:
                px[x, y] = p[1]
            if r <= 1.1:
                px[x, y] = p[0]
    # 균열처럼 새는 빛
    for (x, y) in ((3, 4), (4, 5), (11, 11), (12, 12), (12, 4), (11, 5), (4, 11)):
        px[x, y] = p[1]
    outline(img, hexc("#0a0608"))
    return img


def band(metal, gem):
    """손목 밴드 텍스처: 위쪽 16x8 = 밴드, (0,8)-(4,12) = 보석."""
    m = {k: hexc(v) for k, v in METALS[metal].items()}
    g = [hexc(c) for c in GEMS[gem]]
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for x in range(16):
        px[x, 0] = m["outline"]
        px[x, 1] = m["light"]
        for y in (2, 3, 4, 5):
            px[x, y] = m["mid"]
        px[x, 6] = m["dark"]
        px[x, 7] = m["outline"]
    for x in (1, 5, 9, 13):
        px[x, 3] = m["rivet"]
        px[x, 4] = m["dark"]
    for x in range(16):
        if x % 4 == 3:
            px[x, 2] = m["dark"]
    inlay = g[2]
    for x in range(16):
        if x % 4 in (2, 3):
            px[x, 5] = inlay
    gem_px = [[3, 1, 1, 3], [1, 0, 1, 2], [1, 1, 2, 3], [3, 2, 3, 3]]
    for y in range(4):
        for x in range(4):
            px[x, 8 + y] = g[gem_px[y][x]]
    return img


def slot_icon():
    bg, line = hexc("#8b8b8b"), hexc("#555555")
    img = Image.new("RGBA", (16, 16), bg)
    px = img.load()
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            o = (dx / 5.6) ** 2 + (dy / 3.6) ** 2
            if 0.62 <= o <= 1.0:
                px[x, y] = line
    for (x, y) in ((7, 11), (8, 11), (7, 12), (8, 12)):
        px[x, y] = line
    return img


def icon(base):
    big = base.resize((128, 128), Image.NEAREST)
    out = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    gp = glow.load()
    for y in range(128):
        for x in range(128):
            r = math.hypot(x - 64, y - 70) / 64
            a = max(0.0, 1 - r) ** 2
            gp[x, y] = (150, 80, 255, int(170 * a))
    out.alpha_composite(glow)
    out.alpha_composite(big)
    return out


if __name__ == "__main__":
    b1 = bracelet("brass", "amethyst")
    save(b1, "item/telekinetic_bracelet.png")
    save(bracelet("brass", "diamond", trim="#9150e6"), "item/diamond_telekinetic_bracelet.png")
    save(bracelet("netherite", "netherite", trim="#a83ee6"), "item/netherite_telekinetic_bracelet.png")
    save(diamond_core(), "item/diamond_psy_core.png")
    save(netherite_core(), "item/netherite_psy_core.png")
    save(band("brass", "amethyst"), "entity/bracelet_band_amethyst.png")
    save(band("brass", "diamond"), "entity/bracelet_band_diamond.png")
    save(band("netherite", "netherite"), "entity/bracelet_band_netherite.png")
    save(slot_icon(), "gui/slots/bracelet.png")
    ic = icon(b1)
    ic.save(os.path.join(ROOT, "..", "icon.png"))
    print("ok")
