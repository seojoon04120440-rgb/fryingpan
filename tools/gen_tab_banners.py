"""크리에이티브 탭 구역 배너 (162×18, 슬롯 9칸 한 줄 크기의 픽셀 그림). 글자와 악기 아이콘은 게임이 그 위에 그린다.

- guitar: 월넛 나뭇결 그러데이션 + 하얀 고음 파형
- bass: 유광 검정 + 아래 거북등 띠 + 크고 느린 하얀 저음 파형
- drum: 검정 스파클 셸 + 금빛 심벌 두 장 + 킥처럼 뾰족한 하얀 박자 파형
"""
import math
import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "soundwave", "textures", "gui",
                   "section")
W, H = 162, 18
RNG = np.random.default_rng(162)


def base(left, right, highlight, shade):
    img = np.zeros((H, W, 4), np.float32)
    k = np.linspace(0, 1, W)[None, :, None]
    img[..., :3] = np.array(left) * (1 - k) + np.array(right) * k
    img[..., 3] = 255
    img[1, 1:-1, :3] = highlight
    img[-2, 1:-1, :3] = shade
    img[0, :, :3] = img[-1, :, :3] = img[:, 0, :3] = img[:, -1, :3] = (14, 10, 10)
    # 왼쪽 아이콘 자리: 살짝 들어간 칸
    img[2:16, 1:17, :3] *= 0.7
    img[2, 1:17, :3] = shade
    img[15, 1:17, :3] = highlight
    return img


def wave(img, x0, x1, amp, freq, color=(255, 255, 255), thick=False):
    prev = None
    for x in range(x0, x1):
        t = (x - x0) / (x1 - x0)
        env = math.sin(math.pi * t) ** 0.8
        y = 9 + amp * env * math.sin(x * freq) * (0.7 + 0.3 * math.sin(x * freq * 0.37))
        yi = int(round(y))
        lo, hi = (yi, yi) if prev is None else (min(prev, yi), max(prev, yi))
        for yy in range(lo, hi + 1):
            if 2 <= yy <= H - 3:
                img[yy, x, :3] = color
                if thick and yy + 1 <= H - 3:
                    img[yy + 1, x, :3] = np.array(color) * 0.75 + img[yy + 1, x, :3] * 0.25
        prev = yi
    # 파형 양 끝의 작은 음파 구슬
    for cx in (x0 - 3, x1 + 2):
        img[8:11, cx - 1:cx + 2, :3] = (235, 245, 255)


def guitar():
    img = base((118, 72, 46), (34, 22, 16), (176, 120, 80), (22, 14, 10))
    grain = np.sin(np.arange(W)[None, :] * 0.9 + np.arange(H)[:, None] * 0.25) * 6 + RNG.normal(0, 2, (H, W))
    img[2:-2, 17:-1, :3] += grain[2:-2, 17:-1, None]
    wave(img, 98, 156, 5.5, 0.85)
    return img


def bass():
    img = base((44, 44, 52), (10, 10, 12), (96, 96, 108), (6, 6, 8))
    # 유광 반사 줄
    for x in range(30, 70):
        img[3 + (x - 30) // 14, x, :3] += 26
    # 아래 거북등 띠
    tort = RNG.random((3, W))
    band = np.where(tort[..., None] > 0.6, (176, 70, 24), np.where(tort[..., None] > 0.3, (98, 28, 12), (40, 10, 6)))
    img[13:16, 17:-1, :3] = band[:, 17:-1]
    wave(img, 96, 156, 4.0, 0.36, thick=True)
    return img


def drum():
    img = base((30, 30, 36), (8, 8, 10), (90, 90, 100), (4, 4, 6))
    sparkle = RNG.random((H, W)) > 0.93
    img[2:-2, 17:-1, :3] += (sparkle[2:-2, 17:-1, None] * 60)
    # 금빛 심벌 두 장 (비스듬한 타원)
    for cx, cy, rx, ry in ((104, 6, 10, 2.4), (124, 10, 8, 2.0)):
        for y in range(2, H - 2):
            for x in range(18, W - 1):
                d = ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2
                if d <= 1.0:
                    shade = 1.0 - 0.35 * d + (0.12 if (x + y) % 3 == 0 else 0.0)
                    img[y, x, :3] = np.array((222, 172, 70)) * shade
        img[int(cy), cx - 1:cx + 2, :3] = (120, 84, 30)
    # 킥 박자 파형: 네 박마다 뾰족한 스파이크
    prev = 9
    for x in range(136, 157):
        k = (x - 136) % 10
        y = 9 - (6 if k == 1 else -5 if k == 2 else 2 if k == 6 else -2 if k == 7 else 0)
        for yy in range(min(prev, y), max(prev, y) + 1):
            if 2 <= yy <= H - 3:
                img[yy, x, :3] = (255, 255, 255)
        prev = y
    img[8:11, 158:160, :3] = (235, 245, 255)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (("guitar", guitar), ("bass", bass), ("drum", drum)):
        Image.fromarray(np.clip(fn(), 0, 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, name + ".png"))
        print(name)


if __name__ == "__main__":
    main()
