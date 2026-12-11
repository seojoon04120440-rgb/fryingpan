#!/usr/bin/env python3
"""그래비티 벡터 브레이슬릿 텍스처 (16x16 픽셀아트). 실행: python3 tools/gen_textures.py"""
import math
import os
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "gravityvector")


def hexc(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


STEEL = dict(light=hexc("#d9e2ea"), mid=hexc("#9aa8b5"), dark=hexc("#66727f"), deep=hexc("#424b55"),
             outline=hexc("#1b2026"))
BRASS = dict(light=hexc("#fbe39a"), mid=hexc("#e0ac48"), dark=hexc("#b0772c"))
CORE = [hexc("#f0ffff"), hexc("#8ff6ff"), hexc("#2fc8e0"), hexc("#1a6f9c"), hexc("#140a2e")]


def save(img, rel):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)


def outline(img, color):
    w, h = img.size
    src = img.copy()
    px, sp = img.load(), src.load()
    for y in range(h):
        for x in range(w):
            if sp[x, y][3]:
                continue
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and sp[nx, ny][3]:
                    px[x, y] = color
                    break


def item_icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    cx, cy = 7.5, 7.0
    for y in range(16):
        for x in range(16):
            dx, dy = (x - cx) / 6.6, (y - cy) / 4.4
            d = math.hypot(dx, dy)
            di = math.hypot((x - cx) / 4.6, (y - cy) / 2.5)
            if d <= 1.0 and di >= 1.0:
                top = y < cy
                shade = STEEL["light"] if (top and y < cy - 2) else STEEL["mid"] if top else STEEL["dark"] if y < cy + 3 else STEEL["deep"]
                px[x, y] = shade
    # 황동 고정쇠 두 개
    for x, y in ((2, 7), (13, 7)):
        px[x, y] = BRASS["mid"]
        px[x, y - 1] = BRASS["light"]
    # 앞쪽 소용돌이 코어
    core = [(7, 10), (8, 10), (7, 11), (8, 11), (6, 11), (9, 11), (7, 12), (8, 12)]
    for (x, y) in core:
        px[x, y] = CORE[2]
    px[7, 11] = CORE[0]
    px[8, 11] = CORE[1]
    px[6, 10] = CORE[3]
    px[9, 12] = CORE[3]
    px[7, 13] = CORE[4]
    outline(img, STEEL["outline"])
    save(img, "textures/item/gravity_vector_bracelet.png")


def band():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(8):
        for x in range(16):
            c = STEEL["light"] if y == 0 else STEEL["mid"] if y < 3 else STEEL["dark"] if y < 6 else STEEL["deep"]
            if x % 5 == 2 and y in (3, 4):
                c = BRASS["mid"]
            px[x, y] = c
    # 코어 보석 (u 0..4, v 8..12)
    for y in range(8, 12):
        for x in range(0, 4):
            d = math.hypot(x - 1.5, y - 9.5)
            px[x, y] = CORE[0] if d < 0.8 else CORE[1] if d < 1.6 else CORE[2]
    save(img, "textures/entity/gravity_band.png")


def slot_icon():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot((x - 7.5) / 6, (y - 7.5) / 3.6)
            di = math.hypot((x - 7.5) / 4.2, (y - 7.5) / 1.8)
            if d <= 1 and di >= 1:
                px[x, y] = (139, 139, 139, 110)
    save(img, "textures/gui/slots/bracelet.png")


def icon():
    img = Image.new("RGBA", (64, 64), (14, 10, 30, 255))
    px = img.load()
    for y in range(64):
        for x in range(64):
            dx, dy = x - 31.5, y - 31.5
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx)
            swirl = math.sin(a * 3 + r * 0.35)
            if r < 6:
                px[x, y] = (5, 3, 12, 255)
            elif r < 28:
                k = max(0.0, swirl) * (1 - r / 28)
                px[x, y] = (int(20 + 40 * k), int(30 + 200 * k), int(60 + 195 * k), 255)
    save(img, "icon.png")


if __name__ == "__main__":
    item_icon()
    band()
    slot_icon()
    icon()
    print("ok")
