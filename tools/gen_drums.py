"""풀 드럼 세트 3D 모델·텍스처 (사용자 사진의 5기통 어쿠스틱 세트 참고, 상표 글자·로고 없음).

블록 실제 크기로 만든다 (모델 1칸 = 1/16 블록 = 플레이어 1픽셀). 앉은 플레이어 기준 배치(몸 좌표: +X 왼쪽, +Y 아래, -Z 앞,
목 = 원점, 바닥 y=19)를 모델 좌표로 바꾼다: 모델 x = 8 - 몸x, 모델 y = 19 - 몸y (바닥 0), 모델 z = 8 + 몸z.
의자 가운데가 모델 (8, ·, 8.5), 앞(드럼 쪽)이 모델 -Z.

구성: 22인치 킥(+페달), 14인치 스네어, 10·12인치 랙 탐(플레이어 쪽으로 22.5도 기움), 14인치 플로어 탐, 하이햇(+페달),
크래시·라이드(붐 스탠드), 드럼 의자. 원통은 얇은 판을 나란히 세워 둥글게 만든다 (회전 축을 하나만 쓸 수 있어서).
크래시·라이드 심벌은 따로 떼어 낸 모델로 치면 흔들린다 (중심 = 모델 (8,8,8)).

출력: models/item/drum_kit.json(아이콘·바닥용 전체), drum_kit_stand.json(펼친 세트, 두 심벌 뺀 것), drum_crash.json,
drum_ride.json, drum_stick.json, textures/item/drum_kit.png, items/full_drum_kit.json
사용법: python3 tools/gen_drums.py [미리보기.png]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image

import gen_guitar as g

ROOT = g.ROOT
TEX = 64
RNG = np.random.default_rng(1404)

# ---------------------------------------------------------------- 텍스처: 8×8 견본 16칸

SW = {}
NAMES = ["shell", "head", "reso", "hoop", "chrome", "dark", "bronze", "bronze_dark", "bell", "seat", "wood", "tip",
         "felt", "rubber", "lug", "badge"]
for i, n in enumerate(NAMES):
    SW[n] = ((i % 8) * 8, (i // 8) * 8)


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)

    def fill(name, rgb, noise, sparkle=0.0, lines=False):
        x, y = SW[name]
        block = np.array(rgb, np.float32)[None, None, :] + RNG.normal(0, noise, (8, 8, 1))
        if sparkle:
            mask = RNG.random((8, 8)) < sparkle
            block[mask] += 70
        if lines:  # 심벌 선반 가공 결
            block += (np.sin(np.arange(8) * 2.2)[:, None, None] * 10)
        img[y:y + 8, x:x + 8, :3] = np.clip(block, 0, 255)
        img[y:y + 8, x:x + 8, 3] = 255

    fill("shell", (18, 18, 22), 2, sparkle=0.12)     # 검정 유광 + 은은한 반짝이
    fill("head", (232, 228, 214), 3)                 # 코팅 헤드 (살짝 거친 흰색)
    fill("reso", (24, 24, 26), 2)                    # 킥 앞 헤드 (검정, 글자 없음)
    fill("hoop", (206, 208, 216), 6)                 # 크롬 후프
    fill("chrome", (188, 190, 198), 7)               # 스탠드
    fill("dark", (52, 52, 56), 3)                    # 나사·조임쇠
    fill("bronze", (214, 168, 74), 7, lines=True)    # 심벌
    fill("bronze_dark", (168, 122, 46), 6, lines=True)
    fill("bell", (196, 150, 62), 5)
    fill("seat", (28, 26, 26), 3)                    # 의자 가죽
    fill("wood", (222, 186, 132), 5)                 # 히코리 스틱
    fill("tip", (204, 166, 112), 4)
    fill("felt", (236, 232, 222), 3)                 # 킥 비터
    fill("rubber", (20, 20, 20), 2)
    fill("lug", (214, 216, 224), 8)
    fill("badge", (150, 150, 160), 6)
    return Image.fromarray(img.astype(np.uint8), "RGBA")


def uv(name):
    x, y = SW[name]
    return [round((x + 1) / 4, 4), round((y + 1) / 4, 4), round((x + 7) / 4, 4), round((y + 7) / 4, 4)]


# ---------------------------------------------------------------- 요소

class Model:
    def __init__(self):
        self.elements = []

    def box(self, frm, to, faces, rotation=None):
        """faces: 이름 하나(모든 면) 또는 {면: 견본}"""
        f = [min(a, b) for a, b in zip(frm, to)]
        t = [max(a, b) for a, b in zip(frm, to)]
        if any(b - a < 1e-3 for a, b in zip(f, t)):
            return
        if isinstance(faces, str):
            faces = {k: faces for k in ("north", "south", "east", "west", "up", "down")}
        el = {"from": [round(v, 4) for v in f], "to": [round(v, 4) for v in t],
              "faces": {k: {"uv": uv(v), "texture": "#t"} for k, v in faces.items() if v}}
        if rotation:
            axis, angle, origin = rotation
            el["rotation"] = {"axis": axis, "angle": angle, "origin": [round(v, 4) for v in origin]}
        self.elements.append(el)

    def disk(self, c, r, y0, y1, faces, rotation=None, step=0.5, axis="y"):
        """원판·원통: axis 방향이 원통의 축. 판을 x 방향으로 나란히 세운다 (축이 x 면 y 방향으로)."""
        cx, cy, cz = c
        n = max(2, int(math.ceil(2 * r / step)))
        w = 2 * r / n
        for i in range(n):
            a = -r + i * w
            m = a + w / 2
            half = math.sqrt(max(0.0, r * r - m * m))
            if half < 0.05:
                continue
            if axis == "y":
                self.box((cx + a, y0, cz - half), (cx + a + w, y1, cz + half), faces, rotation)
            elif axis == "z":   # y0, y1 이 z 범위
                self.box((cx + a, cy - half, y0), (cx + a + w, cy + half, y1), faces, rotation)


def drum(m, c, r, y0, y1, rotation=None, head="head", bottom_head="head", lugs=6):
    """세로 축 드럼: 검정 셸 + 위·아래 크롬 후프 + 위 코팅 헤드 + 러그"""
    cx, cy, cz = c
    side = {"north": "shell", "south": "shell", "east": "shell", "west": "shell", "up": "shell", "down": "shell"}
    m.disk(c, r, y0 + 0.3, y1 - 0.3, side, rotation)
    m.disk(c, r + 0.25, y1 - 0.45, y1 - 0.05, "hoop", rotation)
    m.disk(c, r - 0.05, y1 - 0.1, y1, {"up": head, "north": head, "south": head, "east": head, "west": head},
           rotation, step=0.5)
    m.disk(c, r + 0.25, y0, y0 + 0.4, "hoop", rotation)
    if bottom_head:
        m.disk(c, r - 0.05, y0 - 0.02, y0 + 0.05, {"down": bottom_head}, rotation)
    for k in range(lugs):
        a = (k + 0.5) * 2 * math.pi / lugs
        lx, lz = cx + math.cos(a) * (r + 0.15), cz + math.sin(a) * (r + 0.15)
        mid = (y0 + y1) / 2
        m.box((lx - 0.25, mid - 0.6, lz - 0.25), (lx + 0.25, mid + 0.6, lz + 0.25), "lug", rotation)


def rod(m, x, z, y0, y1, w=0.5, name="chrome"):
    m.box((x - w / 2, y0, z - w / 2), (x + w / 2, y1, z + w / 2), name)


def tripod(m, x, z, top, spread=3.2, back=1):
    """세 다리 받침대: 왼쪽·오른쪽은 z축 둘레로, 뒤쪽은 x축 둘레로 45도 기운 막대 (한 축 회전만 쓸 수 있어서 T 자 배치)"""
    L = spread * math.sqrt(2)
    for sx in (-1, 1):
        cxm = x + sx * spread / 2
        cym = top / 2
        m.box((cxm - L / 2, cym - 0.22, z - 0.22), (cxm + L / 2, cym + 0.22, z + 0.22), "chrome",
              ("z", 45 if sx < 0 else -45, (cxm, cym, z)))
        m.box((x + sx * spread - 0.4, 0, z - 0.4), (x + sx * spread + 0.4, 0.35, z + 0.4), "rubber")
    czm = z + back * spread / 2
    m.box((x - 0.22, top / 2 - 0.22, czm - L / 2), (x + 0.22, top / 2 + 0.22, czm + L / 2), "chrome",
          ("x", -45 * back, (x, top / 2, czm)))
    m.box((x - 0.4, 0, z + back * spread - 0.4), (x + 0.4, 0.35, z + back * spread + 0.4), "rubber")
    m.box((x - 0.45, top - 0.2, z - 0.45), (x + 0.45, top + 0.6, z + 0.45), "dark")


def cymbal(m, c, r, tilt=0.0, thick=0.28):
    """심벌: 얇은 원판 + 가운데 벨 + 위 너트. tilt: x축 둘레 기울기(+ 가 앞쪽 가장자리를 들어 올림)"""
    rot = ("x", tilt, c) if tilt else None
    cx, cy, cz = c
    m.disk(c, r, cy - thick / 2, cy + thick / 2, {"up": "bronze", "down": "bronze_dark", "north": "bronze_dark",
                                                  "south": "bronze_dark", "east": "bronze_dark", "west": "bronze_dark"},
           rot, step=0.6)
    m.disk(c, r * 0.28, cy, cy + 0.55, "bell", rot, step=0.4)
    m.box((cx - 0.3, cy + 0.5, cz - 0.3), (cx + 0.3, cy + 1.0, cz + 0.3), "dark", rot)


# ---------------------------------------------------------------- 배치 (모델 좌표)

# 1.5.2: "장난감 같다" → 북·심벌을 1.1~1.2배로 키움 (위치는 팔이 닿는 거리라 거의 그대로, 탐만 킥 위로 올림)
THRONE = (8.0, 5.8, 8.5)        # 의자 가운데 (배치 기준점, 의자 자체는 build_throne)
THRONE_R = 3.9
# 1.5.3: "드럼을 조금 더 키우고 의자와 함께 높여 줘" → 아래 배치 전체를 의자 가운데·바닥 기준으로 KIT_SCALE 배 키우고,
# 의자는 엉덩이가 바닥 위 HIP 픽셀에 오도록 따로 높인다. 커진 모델이 모델 좌표 범위(-16~32) 안에 들도록 모두 +Z 로 SHIFT_Z 민다.
KIT_SCALE = 1.12
HIP = 9.5
SHIFT_Z = 2.5
SEAT_Z = THRONE[2] + SHIFT_Z     # 최종 모델에서 의자 가운데 z (DrumKitRenderer 와 같다)


def place(p):
    """배치 좌표(키우기 전) → 최종 모델 좌표"""
    return (8.0 + KIT_SCALE * (p[0] - 8.0), KIT_SCALE * p[1], THRONE[2] + KIT_SCALE * (p[2] - THRONE[2]) + SHIFT_Z)


def scaled(elements):
    """요소 전체를 place() 로 옮긴다 (회전 각도는 그대로, 고른 배율이라 모양이 같다)."""
    out = []
    for e in elements:
        e = json.loads(json.dumps(e))
        a, b = place(e["from"]), place(e["to"])
        e["from"] = [round(min(u, v), 4) for u, v in zip(a, b)]
        e["to"] = [round(max(u, v), 4) for u, v in zip(a, b)]
        if "rotation" in e:
            e["rotation"]["origin"] = [round(v, 4) for v in place(e["rotation"]["origin"])]
        out.append(e)
    return out


def build_throne():
    """드럼 의자: 엉덩이가 바닥 위 HIP 픽셀에 오도록 (허벅지 아래 = HIP - 2 에 방석)"""
    m = Model()
    top = HIP - 1.2
    r = THRONE_R * KIT_SCALE
    cx, cz = 8.0, SEAT_Z
    m.disk((cx, 0, cz), r, top - 1.5, top, {"up": "seat", "north": "seat", "south": "seat", "east": "seat", "west": "seat",
                                            "down": "dark"})
    m.disk((cx, 0, cz), r - 0.3, top, top + 0.15, {"up": "seat"})
    rod(m, cx, cz, 1.2, top - 1.5, 0.8)
    m.box((cx - 0.7, top - 3.4, cz - 0.7), (cx + 0.7, top - 2.6, cz + 0.7), "dark")      # 높이 조절 나사
    tripod(m, cx, cz, 2.6, 3.6, back=1)
    return m.elements
KICK_R = 5.5
KICK = (8.0, KICK_R + 0.3, -9.35)   # 킥 중심, 축 z: KICK_FRONT(앞, 검정) ~ KICK_BACK(플레이어 쪽, 흰 헤드)
KICK_FRONT = -13.3
KICK_BACK = -5.4
SNARE = (7.5, 10.4, -1.0)        # 윗면 가운데
SNARE_R = 4.2
SNARE_DEPTH = 3.0
HIGH_TOM = (4.4, 15.3, -6.2)    # 중심 (22.5도 기움)
MID_TOM = (11.6, 15.3, -6.2)
TOMS = ((HIGH_TOM, 2.9, 4.5), (MID_TOM, 3.35, 5.0))   # (중심, 반지름, 깊이)
FLOOR_TOM = (18.5, 9.5, -2.0)    # 윗면 가운데
FLOOR_R = 4.3
FLOOR_DEPTH = 7.0
HIHAT = (2.2, 14.4, -1.8)        # 두 심벌 사이 (1.5.3: 의자를 높이며 왼발 페달 바로 앞으로)
HIHAT_R = 4.2
CRASH = (-1.5, 20.0, -8.0)       # 크래시 중심 = 흔들리는 축
CRASH_R = 5.0
RIDE = (20.0, 18.5, -7.0)
RIDE_R = 5.8
TILT = 22.5


def build_stand(with_cymbals):
    m = Model()
    # 킥 드럼 (옆으로 누운 원통) + 스퍼 + 페달
    kx, ky, kz = KICK
    f0, b0 = KICK_FRONT, KICK_BACK
    m.disk(KICK, KICK_R, f0 + 0.45, b0 - 0.45, "shell", axis="z")
    for z0, z1 in ((f0, f0 + 0.45), (b0 - 0.45, b0)):
        m.disk(KICK, KICK_R + 0.3, z0, z1, "hoop", axis="z", step=0.6)
    m.disk(KICK, KICK_R - 0.05, f0 - 0.05, f0 + 0.05, {"north": "reso"}, axis="z")
    m.disk(KICK, KICK_R - 0.05, b0 - 0.05, b0 + 0.05, {"south": "head"}, axis="z")
    m.disk((kx, ky, 0), 1.0, f0 - 0.1, f0 - 0.02, {"north": "dark"}, axis="z", step=0.3)   # 앞 헤드 바람 구멍
    for k in range(10):
        a = (k + 0.5) * 2 * math.pi / 10
        lx, ly = kx + math.cos(a) * (KICK_R + 0.15), ky + math.sin(a) * (KICK_R + 0.15)
        if ly > 0.4:
            m.box((lx - 0.25, ly - 0.25, kz - 1.3), (lx + 0.25, ly + 0.25, kz + 1.3), "lug")
    for sx in (-1, 1):
        cxm = kx + sx * (KICK_R + 0.9)
        m.box((cxm - 1.6, 1.3, f0 + 1.6), (cxm + 1.6, 1.75, f0 + 2.05), "chrome", ("z", -45 * sx, (cxm, 1.5, f0 + 1.8)))
        m.box((kx + sx * (KICK_R + 2.0) - 0.35, 0, f0 + 1.45), (kx + sx * (KICK_R + 2.0) + 0.35, 0.4, f0 + 2.2), "rubber")
    px = 10.0
    m.box((px - 0.9, 0.0, -5.3), (px + 0.9, 0.35, -5.0), "dark")                          # 페달 앞 받침
    m.box((px - 0.8, 0.2, -5.0), (px + 0.8, 0.55, 1.6), "dark")                          # 발판 (오른발이 닿게 길게)
    m.box((px - 0.9, 0.0, 0.6), (px + 0.9, 0.3, 2.0), "chrome")                          # 뒤꿈치 판
    m.box((px - 0.95, 0.35, -5.3), (px - 0.65, 3.0, -5.0), "chrome")
    m.box((px + 0.65, 0.35, -5.3), (px + 0.95, 3.0, -5.0), "chrome")
    m.box((px - 0.12, 1.0, -5.25), (px + 0.12, 4.4, -5.05), "chrome")                   # 비터 대
    m.box((px - 0.5, 4.0, -5.4), (px + 0.5, 5.0, -4.9), "felt")                          # 비터 머리
    # 스네어 + 스탠드
    sx_, sy, sz = SNARE
    drum(m, (sx_, 0, sz), SNARE_R, sy - SNARE_DEPTH, sy, lugs=8)
    m.box((sx_ + SNARE_R + 0.2, sy - 1.6, sz - 0.4), (sx_ + SNARE_R + 0.6, sy - 0.9, sz + 0.4), "dark")   # 스트레이너
    rod(m, sx_, sz, 2.5, sy - SNARE_DEPTH - 0.1, 0.55)
    for a in (0, 2.1, 4.2):
        m.box((sx_ + math.cos(a) * 2.6 - 0.2, sy - SNARE_DEPTH - 0.4, sz + math.sin(a) * 2.6 - 0.2),
              (sx_ + math.cos(a) * 2.6 + 0.2, sy - SNARE_DEPTH + 0.05, sz + math.sin(a) * 2.6 + 0.2), "rubber")
    m.box((sx_ - 2.7, sy - SNARE_DEPTH - 0.5, sz - 0.2), (sx_ + 2.7, sy - SNARE_DEPTH - 0.2, sz + 0.2), "chrome")
    tripod(m, sx_, sz, 2.5, 2.8, back=1)
    # 랙 탐 2개: 킥 위 받침대에 꽂혀 플레이어 쪽으로 기운다
    for c, r, depth in TOMS:
        cx, cy, cz = c
        drum(m, (cx, 0, cz), r, cy - depth / 2, cy + depth / 2, rotation=("x", TILT, c), lugs=6)
        m.box((cx - 0.3, ky + KICK_R + 1.2, cz - 3.3), (cx + 0.3, cy - depth / 2 + 0.6, cz - 2.7), "chrome")
    hz_ = HIGH_TOM[2] - 3.0
    m.box((6.0, ky + KICK_R - 0.1, hz_ - 0.6), (10.0, ky + KICK_R + 0.6, hz_ + 0.6), "dark")       # 탐 홀더
    rod(m, 8.0, hz_, ky + KICK_R + 0.3, ky + KICK_R + 1.6, 0.6)
    m.box((4.0, ky + KICK_R + 1.2, hz_ - 0.3), (12.0, ky + KICK_R + 1.7, hz_ + 0.3), "chrome")
    # 플로어 탐: 다리 셋
    fx, fy, fz = FLOOR_TOM
    drum(m, (fx, 0, fz), FLOOR_R, fy - FLOOR_DEPTH, fy, lugs=8)
    for a in (0.6, 2.6, 4.6):
        lx, lz = fx + math.cos(a) * (FLOOR_R + 0.55), fz + math.sin(a) * (FLOOR_R + 0.55)
        rod(m, lx, lz, 0.0, fy - 2.0, 0.4)
        m.box((lx - 0.4, fy - 3.4, lz - 0.4), (lx + 0.4, fy - 2.6, lz + 0.4), "dark")
        m.box((lx - 0.35, 0, lz - 0.35), (lx + 0.35, 0.3, lz + 0.35), "rubber")
    # 하이햇: 두 심벌 + 막대 + 페달
    hx, hy, hz = HIHAT
    cymbal(m, (hx, hy + 0.25, hz), HIHAT_R)
    cymbal(m, (hx, hy - 0.25, hz), HIHAT_R)
    rod(m, hx, hz, 2.6, hy - 0.4, 0.6)
    rod(m, hx, hz, hy - 0.4, hy + 1.6, 0.25)
    m.box((hx - 0.5, hy + 0.5, hz - 0.5), (hx + 0.5, hy + 1.0, hz + 0.5), "dark")       # 클러치
    tripod(m, hx, hz, 2.6, 2.8, back=-1)
    m.box((hx - 0.9, 0.15, hz + 0.8), (hx + 0.9, 0.5, hz + 5.2), "dark")                # 하이햇 발판 (드러머 쪽으로, 왼발)
    m.box((hx - 1.0, 0.1, hz + 0.3), (hx + 1.0, 1.2, hz + 1.0), "chrome")
    m.box((hx - 1.0, 0.0, hz + 4.4), (hx + 1.0, 0.3, hz + 5.6), "chrome")               # 뒤꿈치 판
    # 크래시·라이드 스탠드 (곧은 기둥 + 22.5도 붐)
    for (cx, cy, cz), base_z in ((CRASH, -11.5), (RIDE, -11.0)):
        top = cy - 1.86
        rod(m, cx, base_z, 2.6, top, 0.55)
        m.box((cx - 0.4, top - 0.6, base_z - 0.4), (cx + 0.4, top + 0.1, base_z + 0.4), "dark")
        length = (cz - base_z) / math.cos(math.radians(22.5))
        mz = (cz + base_z) / 2
        my = (cy + top) / 2 - 0.2
        m.box((cx - 0.2, my - 0.2, mz - length / 2), (cx + 0.2, my + 0.2, mz + length / 2), "chrome",
              ("x", -22.5, (cx, my, mz)))
        tripod(m, cx, base_z, 2.6, 3.0, back=-1)
        if with_cymbals:
            cymbal(m, (cx, cy, cz), CRASH_R if cx == CRASH[0] else RIDE_R, TILT)
    return scaled(m.elements) + build_throne()


def build_cymbal(r):
    """흔들리는 심벌만: 중심을 (8,8,8) 에 (세트와 같은 배율)"""
    m = Model()
    cymbal(m, (8.0, 8.0, 8.0), r * KIT_SCALE, TILT)
    return m.elements


def build_stick():
    """드럼 스틱: 쥐는 곳 = (8,8,8), 끝(팁)은 -Z 로 5.3칸, 꼬리는 +Z 로 2칸"""
    m = Model()
    m.box((7.72, 7.72, 8.0 - 3.6), (8.28, 8.28, 10.0), "wood")
    m.box((7.76, 7.76, 8.0 - 4.6), (8.24, 8.24, 8.0 - 3.6), "wood")
    m.box((7.82, 7.82, 8.0 - 5.0), (8.18, 8.18, 8.0 - 4.6), "wood")
    m.box((7.74, 7.74, 8.0 - 5.35), (8.26, 8.26, 8.0 - 5.0), "tip")
    return m.elements


# ---------------------------------------------------------------- 출력

def bounds(els):
    pts = np.array([e["from"] for e in els] + [e["to"] for e in els])
    return pts.min(0), pts.max(0)


def display_for(els, gui_rot=(25, 155, 0)):
    """아이템 표시 크기·위치: 돌린 뒤 화면에 보이는 가로·세로 중 큰 쪽이 px 픽셀(칸 = 16)이 되게, 가운데로.
    (1.6.2: 예전에는 돌리기 전 크기로 맞춰 인벤토리 칸 밖으로 삐져나갔다)"""
    import preview
    lo, hi = bounds(els)
    corners = np.array([[x, y, z] for x in (lo[0], hi[0]) for y in (lo[1], hi[1]) for z in (lo[2], hi[2])])

    def fit(rot, px, extra=(0, 0, 0)):
        r = preview.rot_matrix("x", rot[0]) @ preview.rot_matrix("y", rot[1]) @ preview.rot_matrix("z", rot[2])
        p = (r @ (corners / 16 - 0.5).T).T
        ext = p.max(0) - p.min(0)
        s = min(4.0, px / 16 / max(ext[0], ext[1]))
        mid = (p.max(0) + p.min(0)) / 2
        t = -mid * s * 16 + np.array(extra)
        return {"rotation": list(rot), "translation": [round(float(v), 3) for v in np.clip(t, -80, 80)],
                "scale": [round(s, 4)] * 3}
    return {
        "gui": fit(gui_rot, 15.5),
        "fixed": fit((0, 180, 0), 15.0),
        "ground": fit((0, 0, 0), 8.0, (0, 2, 0)),
        "head": fit((0, 0, 0), 8.0, (0, 10, 0)),
        "firstperson_righthand": fit((0, 0, 0), 8.0),
        "firstperson_lefthand": fit((0, 0, 0), 8.0),
        "thirdperson_righthand": fit((0, 0, 0), 8.0),
        "thirdperson_lefthand": fit((0, 0, 0), 8.0),
    }


def main():
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "drum_kit.png"))
    t = {"t": "soundwave:item/drum_kit", "particle": "soundwave:item/drum_kit"}
    full = build_stand(True)
    stand = build_stand(False)
    crash = build_cymbal(CRASH_R)
    ride = build_cymbal(RIDE_R)
    stick = build_stick()
    for els in (full, stand, crash, ride, stick):
        g.check(els)
    disp = display_for(full)
    model = g.model(t, full, disp)
    model["gui_light"] = "side"
    g.write_json("models/item/drum_kit.json", model)
    g.write_json("models/item/drum_kit_stand.json", g.model(t, stand))
    g.write_json("models/item/drum_crash.json", g.model(t, crash))
    g.write_json("models/item/drum_ride.json", g.model(t, ride))
    g.write_json("models/item/drum_stick.json", g.model(t, stick))
    ref = lambda name: {"type": "minecraft:model", "model": "soundwave:item/" + name}   # noqa: E731
    g.write_json("items/full_drum_kit.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": ref("drum_kit_stand")}, {"threshold": 2, "model": ref("drum_stick")},
                    {"threshold": 3, "model": ref("drum_crash")}, {"threshold": 4, "model": ref("drum_ride")}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head"],
                       "model": {"type": "minecraft:empty"}},
                      {"when": ["firstperson_righthand", "firstperson_lefthand"], "model": ref("drum_stick")}],
            "fallback": ref("drum_kit")}}})
    lo, hi = bounds(full)
    print("kit elements", len(full), "stand", len(stand), "cymbal", len(crash), "stick", len(stick))
    print("bounds", lo.round(2), hi.round(2))
    if len(sys.argv) > 1:
        import preview
        q = preview.element_quads(full, tex)
        flip = np.diag([1.0, 1.0, 1.0])
        views = [preview.rot_matrix("x", 20) @ preview.rot_matrix("y", 180 + 25),   # 관객 쪽 앞에서
                 preview.rot_matrix("x", 35) @ preview.rot_matrix("y", -20),        # 드러머 뒤에서
                 preview.rot_matrix("x", 90),                                       # 위에서
                 preview.rot_matrix("y", 90)]                                       # 옆에서
        tiles = [preview.render(q, v @ flip, size=(520, 460), scale=16, center=(9, 9, -1)) for v in views]
        out = Image.new("RGB", (1040, 920))
        for i, tile in enumerate(tiles):
            out.paste(tile, ((i % 2) * 520, (i // 2) * 460))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
