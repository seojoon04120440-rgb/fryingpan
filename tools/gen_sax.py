"""알토 색소폰·하드케이스 3D 모델 (사용자 사진: 금빛 래커 알토 색소폰, 갈색 메시 원단 셰이프 케이스. 상표 없음).

설계 좌표는 2배 크기 (손에 들 때 Java 가 0.5배): 색소폰 높이 약 34 (= 실제 17픽셀).
색소폰: 위(+Y), 플레이어 쪽(뒤, +Z), 펄 키·벨 입구가 있는 앞(-Z), 벨은 +X 쪽 (몸에서는 플레이어의 오른쪽).
- 원뿔관 몸통 (x=8, z=8, 아래가 굵다) → U 자 보우 → 벨 관 → 앞으로 기운 벨 (안은 어두운 금)
- 넥: 몸통 위에서 위로 올라가 플레이어 쪽으로 휘고, 끝에 검은 마우스피스 + 은빛 리가처 + 리드 (끝 = MOUTH)
- 앞쪽 펄 키 6개 (왼손 위 3, 오른손 아래 3), 톤홀 컵 11개, 키 막대, 팜 키, 사이드 키, 엄지 받침·고리, 스트랩 고리,
  옥타브 키, 보우 아래 키 가드, 몸통-벨 받침
하드케이스: 긴 축 Z (좁은 넥 쪽 -Z, 넓은 벨 쪽 +Z), 손잡이 +Y. 갈색 메시, 검은 테두리, 지퍼, 앞주머니, 금빛 장식(글자 없음).
출력: models/item/alto_sax.json(CMD 1), alto_sax_case.json(CMD 2), alto_sax_icon.json, textures/item/alto_sax.png,
items/alto_saxophone.json
사용법: python3 tools/gen_sax.py [미리보기.png]
"""
import math
import os
import sys

import numpy as np
from PIL import Image

import gen_guitar as g

ROOT = g.ROOT
TEX = 64
RNG = np.random.default_rng(4545)

NAMES = ["brass", "light", "dark", "engr", "pearl", "black", "silver", "reed",
         "fabric", "fabric2", "trim", "zip", "gold", "felt", "guard", "handle"]
SW = {n: ((i % 8) * 8, (i // 8) * 8) for i, n in enumerate(NAMES)}

BODY_X, BODY_Z = 8.0, 8.0
BODY_Y0, BODY_Y1 = -9.0, 13.0        # 몸통 관 (보우 이음 → 넥 이음)
BELL_X = 13.4
BOW_C = (10.7, -9.0)                 # U 자 보우의 가운데
BOW_R = 2.7
FLARE_Y0, FLARE_Y1 = 2.0, 7.0
NECK = [(8.0, 13.0, 8.0), (8.0, 15.5, 8.6), (8.0, 17.3, 10.0), (8.0, 18.2, 12.0), (8.0, 18.4, 14.0)]
MOUTH = (8.0, 18.1, 17.7)            # 마우스피스 끝 (입에 무는 곳)
LEFT_KEYS = (10.2, 8.6, 7.0)         # 왼손 펄 키 높이
RIGHT_KEYS = (1.6, 0.0, -1.6)        # 오른손 펄 키 높이


def paint():
    img = np.zeros((TEX, TEX, 4), np.float32)

    def fill(name, rgb, noise, pattern=None):
        x, y = SW[name]
        block = np.array(rgb, np.float32)[None, None, :] + RNG.normal(0, noise, (8, 8, 1))
        yy, xx = np.mgrid[0:8, 0:8]
        if pattern == "shine":       # 금 래커: 세로 반사 줄
            block += (np.exp(-((xx - 2.5) ** 2) / 2.0) * 34)[:, :, None]
        elif pattern == "engr":      # 벨 조각: 소용돌이 선
            block += ((np.sin(xx * 1.3 + np.sin(yy * 1.1) * 2.2) > 0.75) * 40)[:, :, None]
        elif pattern == "mesh":      # 메시 원단: 체크 점
            block += (((xx + yy) % 2 == 0) * 16 - 8)[:, :, None]
        elif pattern == "guard":     # 키 가드: 구멍 줄
            block -= ((xx % 3 == 1) * 70)[:, :, None]
        img[y:y + 8, x:x + 8, :3] = np.clip(block, 0, 255)
        img[y:y + 8, x:x + 8, 3] = 255

    fill("brass", (212, 160, 52), 5, "shine")
    fill("light", (240, 204, 104), 5, "shine")
    fill("dark", (112, 70, 20), 4)
    fill("engr", (206, 154, 50), 4, "engr")
    fill("pearl", (242, 238, 228), 5)
    fill("black", (18, 18, 20), 2)
    fill("silver", (204, 206, 214), 6)
    fill("reed", (222, 192, 124), 5)
    fill("fabric", (118, 82, 66), 5, "mesh")
    fill("fabric2", (98, 66, 54), 5, "mesh")
    fill("trim", (20, 18, 18), 2)
    fill("zip", (58, 56, 60), 4)
    fill("gold", (214, 172, 82), 6)
    fill("felt", (64, 44, 34), 3)
    fill("guard", (226, 186, 84), 4, "guard")
    fill("handle", (26, 24, 24), 3)
    return Image.fromarray(img.astype(np.uint8), "RGBA")


def uv(name):
    x, y = SW[name]
    return [round((x + 1) / 4, 4), round((y + 1) / 4, 4), round((x + 7) / 4, 4), round((y + 7) / 4, 4)]


class Model:
    def __init__(self):
        self.elements = []

    def box(self, frm, to, faces):
        f = [min(a, b) for a, b in zip(frm, to)]
        t = [max(a, b) for a, b in zip(frm, to)]
        if any(b - a < 1e-3 for a, b in zip(f, t)):
            return
        if isinstance(faces, str):
            faces = {k: faces for k in ("north", "south", "east", "west", "up", "down")}
        self.elements.append({"from": [round(v, 4) for v in f], "to": [round(v, 4) for v in t],
                              "faces": {k: {"uv": uv(v), "texture": "#t"} for k, v in faces.items() if v}})

    def round_slab(self, c, r, y0, y1, name, top=None):
        """세로 원기둥 한 칸: 가로·세로로 긴 상자 둘을 겹쳐 팔각형 단면"""
        x, z = c
        k = 0.72
        faces = {s: name for s in ("north", "south", "east", "west", "down")}
        faces["up"] = top or name
        self.box((x - r, y0, z - r * k), (x + r, y1, z + r * k), faces)
        self.box((x - r * k, y0, z - r), (x + r * k, y1, z + r), faces)

    def blob(self, p, r, name):
        """굽은 관 위의 한 점: 세 방향으로 긴 상자 셋 (둥근 덩어리)"""
        x, y, z = p
        k = 0.72
        self.box((x - r, y - r * k, z - r * k), (x + r, y + r * k, z + r * k), name)
        self.box((x - r * k, y - r, z - r * k), (x + r * k, y + r, z + r * k), name)
        self.box((x - r * k, y - r * k, z - r), (x + r * k, y + r * k, z + r), name)


def body_r(y):
    return 2.0 - (y - BODY_Y0) / (BODY_Y1 - BODY_Y0) * 0.95


def polyline(points, step):
    pts = [np.array(p, float) for p in points]
    out = []
    for a, b in zip(pts, pts[1:]):
        n = max(1, int(math.ceil(np.linalg.norm(b - a) / step)))
        for i in range(n):
            out.append(a + (b - a) * i / n)
    out.append(pts[-1])
    return out


def build_sax():
    m = Model()
    # 몸통 관 (원뿔)
    y = BODY_Y0
    while y < BODY_Y1 - 1e-6:
        y1 = min(BODY_Y1, y + 1.0)
        m.round_slab((BODY_X, BODY_Z), body_r((y + y1) / 2), y, y1, "brass")
        y = y1
    m.round_slab((BODY_X, BODY_Z), body_r(BODY_Y0) + 0.25, BODY_Y0 - 0.3, BODY_Y0 + 0.4, "light")     # 보우 이음 띠
    m.round_slab((BODY_X, BODY_Z), body_r(BODY_Y1) + 0.2, BODY_Y1 - 0.6, BODY_Y1, "light")             # 넥 이음 띠
    # U 자 보우
    for k in range(0, 13):
        a = math.pi + math.pi * k / 12
        p = (BOW_C[0] + BOW_R * math.cos(a), BOW_C[1] + BOW_R * math.sin(a), BODY_Z)
        m.blob(p, 2.15 + 0.15 * k / 12, "brass")
    # 벨 관
    y = BODY_Y0
    while y < FLARE_Y0 - 1e-6:
        y1 = min(FLARE_Y0, y + 1.0)
        m.round_slab((BELL_X, BODY_Z), 2.35 + 0.35 * (y - BODY_Y0) / (FLARE_Y0 - BODY_Y0), y, y1, "brass")
        y = y1
    # 벨 (앞·바깥으로 기울며 넓어진다): 아래 3칸은 꽉 찬 관, 위 3칸은 고리 (안이 보인다)
    steps = 6
    for i in range(steps):
        k0, k1 = i / steps, (i + 1) / steps
        km = (k0 + k1) / 2
        r = 2.7 + 1.9 * km ** 2
        cx, cz = BELL_X + 0.6 * km ** 2, BODY_Z - 1.8 * km ** 2
        y0 = FLARE_Y0 + (FLARE_Y1 - FLARE_Y0) * k0
        y1 = FLARE_Y0 + (FLARE_Y1 - FLARE_Y0) * k1
        if i < 3:
            m.round_slab((cx, cz), r, y0, y1, "engr", top="dark")
        else:
            w = 0.55
            for dx, dz, sx, sz in ((r - w, 0, w, r * 0.72), (-(r - w), 0, w, r * 0.72), (0, r - w, r * 0.72, w),
                                   (0, -(r - w), r * 0.72, w)):
                m.box((cx + dx - sx, y0, cz + dz - sz), (cx + dx + sx, y1, cz + dz + sz), "engr")
            for sx, sz in ((1, 1), (1, -1), (-1, 1), (-1, -1)):
                ox, oz = cx + sx * r * 0.62, cz + sz * r * 0.62
                m.box((ox - 0.6, y0, oz - 0.6), (ox + 0.6, y1, oz + 0.6), "engr")
    kt = 1.0
    r = 2.7 + 1.9 * kt ** 2
    cx, cz = BELL_X + 0.6, BODY_Z - 1.8
    for dx, dz, sx, sz in ((r, 0, 0.35, r * 0.75), (-r, 0, 0.35, r * 0.75), (0, r, r * 0.75, 0.35), (0, -r, r * 0.75, 0.35)):
        m.box((cx + dx - sx, FLARE_Y1 - 0.1, cz + dz - sz), (cx + dx + sx, FLARE_Y1 + 0.35, cz + dz + sz), "light")  # 벨 테
    # 넥 + 마우스피스 + 리가처 + 리드
    for p in polyline(NECK, 0.55):
        t = (p[1] - NECK[0][1]) / (NECK[-1][1] - NECK[0][1] + 1e-6)
        m.blob(p, 1.0 - 0.3 * max(0.0, min(1.0, t)), "brass")
    mp = polyline([NECK[-1], MOUTH], 0.5)
    for i, p in enumerate(mp):
        k = i / (len(mp) - 1)
        m.blob(p, 0.85 - 0.3 * k, "black")
    lig = np.array(NECK[-1]) + (np.array(MOUTH) - np.array(NECK[-1])) * 0.28
    m.blob(lig, 0.98, "silver")
    rd0 = np.array(NECK[-1]) + (np.array(MOUTH) - np.array(NECK[-1])) * 0.1
    m.box((7.55, rd0[1] - 0.95, rd0[2]), (8.45, MOUTH[1] - 0.6, MOUTH[2] - 0.05), "reed")
    # 옥타브 키 (넥 위를 따라 가는 막대) + 뒤쪽 엄지 레버
    for p in polyline([(8.0, 15.0, 7.6), (8.0, 17.5, 9.2), (8.0, 19.0, 11.6)], 0.6):
        m.box((7.8, p[1] + 0.2, p[2] - 0.25), (8.2, p[1] + 0.55, p[2] + 0.25), "light")
    rb = body_r(9.0)
    m.box((7.4, 8.7, BODY_Z + rb), (8.6, 9.5, BODY_Z + rb + 0.5), "light")
    # 앞쪽 펄 키 (왼손 위 3, 오른손 아래 3): 금 받침 + 흰 자개
    for yy in LEFT_KEYS + RIGHT_KEYS:
        r = body_r(yy)
        zf = BODY_Z - r
        m.box((7.2, yy - 0.75, zf - 0.35), (8.8, yy + 0.75, zf + 0.2), "light")
        m.box((7.45, yy - 0.55, zf - 0.6), (8.55, yy + 0.55, zf - 0.35), "pearl")
    m.box((7.6, 9.3, BODY_Z - body_r(9.4) - 0.45), (8.4, 9.6, BODY_Z - body_r(9.4)), "pearl")       # 바이스 키
    # 톤홀 컵 (오른쪽 앞, 아래로 갈수록 크다)
    for i, yy in enumerate((11.5, 9.5, 7.8, 6.0, 4.2, 2.6, 0.8, -1.0, -2.8, -4.6, -6.4)):
        r = body_r(yy)
        s = 0.75 + 0.05 * i
        cx, cz = BODY_X + r * 0.75, BODY_Z - r * 0.75
        m.box((cx - s * 0.6, yy - s, cz - s * 0.6), (cx + s * 0.6, yy + s, cz + s * 0.6), "light")
        m.box((cx - s * 0.75, yy - s * 0.8, cz - s * 0.25), (cx + s * 0.75, yy + s * 0.8, cz + s * 0.25), "light")
    # 키 막대 (오른쪽 옆으로 세로)
    m.box((BODY_X + 1.6, -6.5, BODY_Z - 0.9), (BODY_X + 1.95, 12.0, BODY_Z - 0.55), "light")
    m.box((BODY_X + 1.3, -5.0, BODY_Z - 1.5), (BODY_X + 1.6, 3.0, BODY_Z - 1.2), "light")
    # 팜 키 (왼쪽 위), 사이드 키 (오른쪽), 왼손 새끼 테이블 키
    for yy in (12.4, 11.6, 10.8):
        r = body_r(yy)
        m.box((BODY_X - r - 0.5, yy - 0.3, BODY_Z - 0.9), (BODY_X - r + 0.1, yy + 0.3, BODY_Z + 0.3), "light")
    for yy in (3.0, 4.0, 5.0):
        r = body_r(yy)
        m.box((BODY_X + r - 0.1, yy - 0.35, BODY_Z - 0.6), (BODY_X + r + 0.55, yy + 0.35, BODY_Z + 0.6), "light")
    m.box((BODY_X - 2.6, 4.8, BODY_Z - 1.8), (BODY_X - 1.2, 5.6, BODY_Z - 0.6), "light")
    m.box((BODY_X - 2.7, 3.9, BODY_Z - 1.6), (BODY_X - 1.3, 4.6, BODY_Z - 0.6), "light")
    # 뒤쪽: 엄지 받침 (왼손), 엄지 고리 (오른손), 스트랩 고리
    m.box((7.3, 6.0, BODY_Z + body_r(6.0) - 0.1), (8.7, 6.9, BODY_Z + body_r(6.0) + 0.5), "black")
    m.box((7.4, -2.9, BODY_Z + body_r(-2.5) - 0.1), (8.6, -2.1, BODY_Z + body_r(-2.5) + 0.7), "light")
    m.box((7.4, -2.9, BODY_Z + body_r(-2.5) + 0.5), (8.6, -2.5, BODY_Z + body_r(-2.5) + 0.8), "light")
    m.box((7.7, 4.3, BODY_Z + body_r(4.5) - 0.1), (8.3, 5.2, BODY_Z + body_r(4.5) + 0.6), "silver")
    # 벨 쪽 낮은 키 컵 둘 + 보우 앞 키 가드 + 몸통-벨 받침
    for yy in (-3.5, -6.0):
        m.box((BELL_X - 1.2, yy - 1.0, BODY_Z - 2.9), (BELL_X + 1.2, yy + 1.0, BODY_Z - 2.3), "light")
    m.box((BODY_X - 0.5, -8.6, BODY_Z - 2.9), (BELL_X - 1.0, -5.2, BODY_Z - 2.5), "guard")
    m.box((BODY_X + 1.5, -1.3, BODY_Z - 0.3), (BELL_X - 2.0, -0.7, BODY_Z + 0.3), "light")
    m.box((BODY_X + 1.5, -7.5, BODY_Z - 0.3), (BELL_X - 2.0, -6.9, BODY_Z + 0.3), "light")
    return m.elements


# ---------------------------------------------------------------- 셰이프 케이스

CASE_Z0, CASE_Z1 = -15.5, 19.5
CASE_X0, CASE_X1 = 4.5, 11.5
CASE_BASE = 0.0                 # 아랫선 (들었을 때 아래)
CASE_HANDLE_U = 0.5


def case_u(z):
    return (z - CASE_Z0) / (CASE_Z1 - CASE_Z0)


def case_profile(z):
    """(아래, 위) 높이: 넥 쪽(-Z)이 좁고 벨 쪽(+Z)이 넓다, 위쪽(손잡이 쪽)은 벨 자리가 불룩"""
    u = case_u(z)
    w = 7.0 + 4.0 * u ** 1.2
    bump = 1.8 * math.exp(-((u - 0.74) / 0.13) ** 2)
    end = min(u, 1 - u) * (CASE_Z1 - CASE_Z0)
    shrink = 1.0 if end > 2.4 else 0.55 + 0.45 * math.sqrt(max(0.0, end / 2.4))
    mid = CASE_BASE + w / 2
    half = w / 2 * shrink
    return mid - half, mid + half + bump * shrink


def case_handle():
    z = CASE_Z0 + (CASE_Z1 - CASE_Z0) * CASE_HANDLE_U
    return (8.0, case_profile(z)[1] + 1.9, z)


def build_case():
    m = Model()
    step = 1.5
    z = CASE_Z0
    while z < CASE_Z1 - 1e-6:
        z1 = min(CASE_Z1, z + step)
        lo, hi = case_profile((z + z1) / 2)
        m.box((CASE_X0, lo, z), (CASE_X1, hi, z1), "fabric")
        # 지퍼 (두께 가운데 둘레) + 두 큰 면 가장자리 검은 테두리
        m.box((7.8, lo - 0.15, z), (8.2, hi + 0.15, z1), "zip")
        for x0, x1 in ((CASE_X0 - 0.15, CASE_X0 + 0.35), (CASE_X1 - 0.35, CASE_X1 + 0.15)):
            m.box((x0, lo - 0.15, z), (x1, lo + 0.35, z1), "trim")
            m.box((x0, hi - 0.35, z), (x1, hi + 0.15, z1), "trim")
        z = z1
    for zz, x0, x1 in ((CASE_Z0 - 0.15, CASE_X0, CASE_X1), (CASE_Z1, CASE_X0, CASE_X1)):
        lo, hi = case_profile(CASE_Z0 + 0.7 if zz < 0 else CASE_Z1 - 0.7)
        m.box((x0, lo, zz), (x1, hi, zz + 0.15), "trim")
    # 앞주머니 (바깥 면 = -X): 둥근 네모 + 검은 테두리 + 금빛 장식 (글자 없음)
    pz0, pz1 = CASE_Z0 + 17.0, CASE_Z1 - 3.0
    lo, hi = case_profile((pz0 + pz1) / 2)
    py0, py1 = lo + 1.2, hi - 1.6
    m.box((CASE_X0 - 0.45, py0, pz0), (CASE_X0, py1, pz1), "fabric2")
    for a, b in (((CASE_X0 - 0.6, py0 - 0.2, pz0 - 0.2), (CASE_X0 - 0.3, py0 + 0.15, pz1 + 0.2)),
                 ((CASE_X0 - 0.6, py1 - 0.15, pz0 - 0.2), (CASE_X0 - 0.3, py1 + 0.2, pz1 + 0.2)),
                 ((CASE_X0 - 0.6, py0, pz0 - 0.2), (CASE_X0 - 0.3, py1, pz0 + 0.15)),
                 ((CASE_X0 - 0.6, py0, pz1 - 0.15), (CASE_X0 - 0.3, py1, pz1 + 0.2))):
        m.box(a, b, "trim")
    gc = ((py0 + py1) / 2, (pz0 + pz1) / 2)
    m.box((CASE_X0 - 0.7, gc[0] - 0.5, gc[1] - 1.6), (CASE_X0 - 0.45, gc[0] + 0.5, gc[1] + 1.6), "gold")
    m.box((CASE_X0 - 0.7, gc[0] - 1.1, gc[1] - 0.5), (CASE_X0 - 0.45, gc[0] + 1.1, gc[1] + 0.5), "gold")
    # 손잡이 (위 가운데) + 작은 끈 고리 (벨 쪽) + D 고리
    hx, hy, hz = case_handle()
    top = case_profile(hz)[1]
    for zz in (hz - 1.8, hz + 1.8):
        m.box((7.3, top - 0.2, zz - 0.5), (8.7, top + 1.6, zz + 0.5), "handle")
    m.box((7.4, top + 1.3, hz - 2.3), (8.6, top + 2.4, hz + 2.3), "handle")
    for zz in (CASE_Z0 + 2.5, CASE_Z1 - 2.5):
        t2 = case_profile(zz)[1]
        m.box((7.6, t2 - 0.1, zz - 0.35), (8.4, t2 + 0.55, zz + 0.35), "silver")
    return m.elements


def main():
    import gen_drums
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "alto_sax.png"))
    t = {"t": "soundwave:item/alto_sax", "particle": "soundwave:item/alto_sax"}
    sax, case = build_sax(), build_case()
    for els in (sax, case):
        g.check(els)
    g.write_json("models/item/alto_sax.json", g.model(t, sax))
    g.write_json("models/item/alto_sax_case.json", g.model(t, case))
    im = g.model(t, sax, gen_drums.display_for(sax, (0, -35, 0)))
    im["gui_light"] = "side"
    g.write_json("models/item/alto_sax_icon.json", im)
    ref = lambda name: {"type": "minecraft:model", "model": "soundwave:item/" + name}   # noqa: E731
    g.write_json("items/alto_saxophone.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": ref("alto_sax")}, {"threshold": 2, "model": ref("alto_sax_case")}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head", "firstperson_righthand",
                                "firstperson_lefthand"], "model": {"type": "minecraft:empty"}}],
            "fallback": ref("alto_sax_icon")}}})
    print("sax", len(sax), "case", len(case))
    if len(sys.argv) > 1:
        import preview
        out = Image.new("RGB", (1040, 920))
        qs = preview.element_quads(sax, tex)
        qc = preview.element_quads(case, tex)
        flip = np.eye(3)
        views = [(qs, preview.rot_matrix("x", 8) @ preview.rot_matrix("y", 200) @ flip, 11, (10, 3, 8)),
                 (qs, preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 110) @ flip, 11, (10, 3, 8)),
                 (qs, preview.rot_matrix("x", 10) @ preview.rot_matrix("y", 330) @ flip, 11, (10, 3, 8)),
                 (qc, preview.rot_matrix("x", 15) @ preview.rot_matrix("y", 240) @ flip, 11, (8, 6, 2))]
        for i, (q, v, sc, c) in enumerate(views):
            out.paste(preview.render(q, v, size=(520, 460), scale=sc, center=c), ((i % 2) * 520, (i // 2) * 460))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
