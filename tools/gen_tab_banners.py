"""크리에이티브 탭 구역 배너 (162×18, 슬롯 9칸 한 줄 크기의 픽셀 그림). 글자와 악기 아이콘은 게임이 그 위에 그린다.

- guitar: 월넛 나뭇결 그러데이션 + 하얀 고음 파형
- bass: 유광 검정 + 아래 거북등 띠 + 크고 느린 하얀 저음 파형
- drum: 검정 스파클 셸 + 금빛 심벌 두 장 + 킥처럼 뾰족한 하얀 박자 파형
- synth: 무광 검정 패널 + 흰·검은 건반 줄 + 파란 화면 + 하얀 사인 파형
- violin: 붉은 호박색 니스 그러데이션 + 단풍 불꽃무늬 + 가는 현 네 줄 위로 하얀 선율 파형
- alto_sax: 금빛 래커 그러데이션 + 오른쪽에 흰 펄 키 줄 + 굵게 출렁이는 하얀 파형
- vocal: 짙은 남색 무대 + 스포트라이트 + 은빛 마이크 머리 + 넓게 퍼지는 하얀 파형
- dj: 검은 섀시 + 오른쪽에 무지개 패드 격자 + 조그 휠 둘 + 킥처럼 뛰는 하얀 파형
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


def synth():
    img = base((34, 34, 40), (12, 12, 16), (88, 88, 98), (4, 4, 6))
    # 아래쪽 건반 줄 (흰 건반 + 검은 건반)
    for x in range(86, 160):
        k = (x - 86) % 4
        img[12:16, x, :3] = (236, 234, 228) if k != 3 else (70, 70, 76)
    for x in range(86, 160):
        w = (x - 86) // 4
        if w % 7 in (0, 1, 3, 4, 5) and (x - 86) % 4 in (2, 3, 0) and ((x - 86) % 4 != 0 or True):
            if (x - 86) % 4 in (3,):
                img[12:14, x - 1:x + 1, :3] = (14, 14, 16)
    # 파란 화면
    img[3:7, 100:116, :3] = (60, 140, 225)
    img[4, 102:110, :3] = (230, 240, 255)
    # 하얀 사인 파형 (위쪽)
    prev = None
    for x in range(120, 158):
        y = int(round(6 + 2.6 * math.sin((x - 120) * 0.42)))
        lo, hi = (y, y) if prev is None else (min(prev, y), max(prev, y))
        for yy in range(lo, hi + 1):
            img[yy, x, :3] = (255, 255, 255)
        prev = y
    img[5:8, 158:160, :3] = (235, 245, 255)
    return img


def violin():
    img = base((150, 62, 26), (58, 20, 10), (196, 112, 60), (30, 10, 4))
    yy, xx = np.mgrid[0:H, 0:W]
    flame = np.sin((xx + yy * 1.4) * 0.55) * 10 + RNG.normal(0, 2, (H, W))
    img[2:-2, 17:-1, :3] += flame[2:-2, 17:-1, None]
    # 오른쪽 끝: 현 네 줄이 파형 뒤로 지나간다 (글자 자리는 비운다)
    for y in (6, 8, 10, 12):
        img[y, 98:158, :3] = img[y, 98:158, :3] * 0.55 + np.array((214, 214, 220)) * 0.45
    wave(img, 100, 156, 4.5, 0.62)
    return img


def alto_sax():
    img = base((214, 160, 52), (96, 62, 18), (246, 212, 120), (54, 32, 8))
    yy, xx = np.mgrid[0:H, 0:W]
    shine = np.exp(-((yy - 5.0) ** 2) / 3.0) * 26 + RNG.normal(0, 2, (H, W))
    img[2:-2, 17:-1, :3] += shine[2:-2, 17:-1, None]
    for k, x in enumerate(range(100, 158, 9)):     # 펄 키 줄 (아래쪽)
        img[13:15, x:x + 3, :3] = (244, 240, 230)
        img[12, x:x + 3, :3] = (250, 222, 140)
    wave(img, 100, 156, 4.0, 0.5, thick=True)
    return img


def dj():
    img = base((30, 30, 36), (8, 8, 10), (90, 90, 100), (4, 4, 6))
    cols = [(60, 120, 255), (255, 120, 30), (230, 60, 230), (240, 230, 60), (60, 230, 220), (90, 160, 255),
            (170, 220, 255), (60, 220, 90)]
    for c, rgb in enumerate(cols):                 # 오른쪽 위: 8열 무지개 패드 (2줄)
        for r in range(2):
            x, y = 96 + c * 4, 3 + r * 4
            img[y:y + 3, x:x + 3, :3] = rgb
    for cx in (136, 150):                          # 조그 휠 둘 (은빛 테)
        for y in range(2, H - 2):
            for x in range(129, 158):
                d = ((x - cx) ** 2 + (y - 9) ** 2) ** 0.5
                if 4.6 <= d <= 5.6:
                    img[y, x, :3] = (196, 200, 208)
                elif d < 4.6:
                    img[y, x, :3] = (20, 20, 24)
        img[9, cx - 1:cx + 1, :3] = (90, 160, 255)
    prev = 14
    for x in range(98, 128):                       # 아래: 킥처럼 뛰는 하얀 파형
        k = (x - 98) % 8
        y = 14 - (3 if k == 1 else -1 if k == 2 else 0)
        for yy in range(min(prev, y), max(prev, y) + 1):
            img[yy, x, :3] = (255, 255, 255)
        prev = y
    return img


def vocal():
    img = base((30, 34, 60), (8, 8, 18), (80, 90, 140), (4, 4, 10))
    yy, xx = np.mgrid[0:H, 0:W]
    spot = np.clip(1 - np.abs(xx - 130 - (yy - 2) * 0.6) / (3 + yy * 0.9), 0, 1) * 70
    img[2:-2, 17:-1, :3] += spot[2:-2, 17:-1, None]
    for y in range(4, 10):                         # 은빛 마이크 머리 + 손잡이
        for x in range(146, 156):
            if (x - 151) ** 2 + (y - 6.5) ** 2 <= 9:
                img[y, x, :3] = (200, 204, 210) if (x + y) % 2 else (150, 154, 160)
    img[10:15, 150:153, :3] = (60, 62, 66)
    for amp, x0 in ((2.0, 104), (3.2, 116), (4.4, 128)):   # 넓게 퍼지는 파형 고리
        for y in range(2, H - 2):
            dx = int(round(amp * ((y - 9) / 7.0) ** 2))
            if 0 <= x0 - dx < W:
                img[y, x0 - dx, :3] = (255, 255, 255)
    return img


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, fn in (("guitar", guitar), ("bass", bass), ("drum", drum), ("synth", synth),
                     ("violin", violin), ("alto_sax", alto_sax), ("dj", dj),
                     ("vocal", vocal)):
        Image.fromarray(np.clip(fn(), 0, 255).astype(np.uint8), "RGBA").save(os.path.join(OUT, name + ".png"))
        print(name)


if __name__ == "__main__":
    main()
