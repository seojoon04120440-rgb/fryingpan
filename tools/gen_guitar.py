"""디스토션 일렉기타 3D 모델과 텍스처를 만든다 (사진 속 슈퍼스트랫 참고, 상표 글자 없음).

모델 좌표 (1칸 = 1/16 블록): X 는 몸통 너비(-X 가 저음 현/줄감개 쪽), Y 는 길이(+Y 가 헤드),
Z 는 두께(+Z 가 앞면, 줄이 보이는 쪽). 전체 길이 48칸 (y -16 ~ 32).

- 무광 갈색 마호가니 바디, 비대칭 더블 컷어웨이 (저음 쪽 뿔이 길다)
- 검은 하드웨어: 험버커 2개, 고정 브릿지, 노브 2개, 5단 스위치, 스트랩 버튼
- 어두운 지판 + 24프렛 + 샤크핀 인레이, 하얀 너트, 6줄
- 뾰족한 검은 헤드스톡, 한쪽 6줄감개

출력: models/item/*.json, textures/item/*.png, items/*.json, textures/entity/guitar_strap.png
사용법: python3 tools/gen_guitar.py [미리보기.png]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "soundwave")
TEX = 256
RNG = np.random.default_rng(7)

# ---------------------------------------------------------------- 치수

BODY_Z = (7.0, 9.2)
NECK_Z = (7.5, 8.95)
BOARD_Z = (8.95, 9.4)
FRET_Z = (9.4, 9.5)
STRING_Z = (9.56, 9.64)
HEAD_Z = (8.15, 8.95)
NUT_Y = 22.0
SADDLE_Y = -11.4
BOARD_END = -3.5
NECK_X = (6.85, 9.15)
STRINGS_X = [7.1 + i * 0.36 for i in range(6)]
SCALE = NUT_Y - SADDLE_Y
FRETS = [NUT_Y - SCALE * (1 - 2 ** (-n / 12)) for n in range(1, 25)]
INLAYS = [1, 3, 5, 7, 9, 12, 15, 17, 19, 21, 24]

# 사진에서 따온 바디 윤곽 (사진 픽셀 → 모델 좌표)
_PHOTO = [(395, 1378), (420, 1395), (468, 1440), (515, 1530), (556, 1622), (578, 1700), (648, 1700),
          (690, 1690), (735, 1640), (790, 1570), (830, 1520), (852, 1500), (862, 1540), (855, 1620),
          (840, 1700), (860, 1800), (895, 1900), (890, 2000), (860, 2100), (790, 2175), (700, 2205),
          (600, 2210), (500, 2190), (420, 2140), (350, 2050), (325, 1950), (335, 1850), (370, 1760),
          (365, 1680), (340, 1600), (335, 1520), (350, 1450), (375, 1395)]


def photo(px, py):
    return 8 + (px - 612) * 0.02388, 32.7 - (py - 190) * 0.02388


BODY = [photo(*p) for p in _PHOTO]
HEAD = [(6.85, 22.0), (5.9, 23.1), (5.9, 29.3), (8.2, 30.5), (10.9, 32.0), (10.35, 30.6), (9.95, 28.8),
        (9.55, 26.6), (9.3, 24.4), (9.15, 22.0)]
PICKUPS = [-5.7, -8.9]
KNOBS = [photo(752, 1937), photo(850, 2000)]
SWITCH = photo(815, 1880)
TUNER_X = 6.35


def tuner_y(i):
    """i 번째 줄(0=저음)의 줄감개: 줄이 너트에서 22.5도로 꺾여 들어가는 자리"""
    return NUT_Y + (STRINGS_X[i] - TUNER_X) / math.tan(math.radians(22.5))


# ---------------------------------------------------------------- 텍스처 영역 (px)

R_BODY = (0, 0, 140, 200)      # 바디 앞면/뒷면: x 1..15, y 3.8..-16.2 → 10px/칸
R_BOARD = (144, 0, 168, 256)   # 지판
R_HEAD = (172, 0, 232, 110)    # 헤드 앞면
R_PICKUP = (0, 228, 64, 256)
R_BRIDGE = (64, 228, 128, 256)
SWATCH = {
    "black": (0, 208), "chrome": (16, 208), "neck": (32, 208), "edge": (48, 208), "white": (64, 208),
    "board": (80, 208), "knob": (96, 208), "headback": (112, 208), "strap_btn": (128, 208),
    "switch": (144, 208), "tip": (160, 208),
}


def body_uv(x, y):
    return (x - 1.0) * 10, (3.8 - y) * 10


def head_uv(x, y):
    return (x - 5.9) * 12, (32.0 - y) * 11


def board_uv(x, y):
    return (x - NECK_X[0]) / (NECK_X[1] - NECK_X[0]) * 24 + 144, (NUT_Y - y) / (NUT_Y - BOARD_END) * 256


def paint():
    img = np.zeros((TEX, TEX, 4), dtype=np.float32)

    def fill(rect, rgb, noise=0.0):
        x0, y0, x1, y1 = rect
        h, w = y1 - y0, x1 - x0
        base = np.array(rgb, dtype=np.float32)
        n = RNG.normal(0, noise, (h, w, 1)) if noise else 0
        img[y0:y1, x0:x1, :3] = np.clip(base + n, 0, 255)
        img[y0:y1, x0:x1, 3] = 255

    # 무광 마호가니: 세로 결 + 미세한 얼룩 + 가장자리로 갈수록 살짝 어둡게
    x0, y0, x1, y1 = R_BODY
    h, w = y1 - y0, x1 - x0
    xs = np.arange(w)[None, :]
    ys = np.arange(h)[:, None]
    grain = (np.sin(xs * 0.9 + np.sin(ys * 0.045) * 3.0 + RNG.normal(0, 0.15, (1, w)) * 6) * 0.5
             + np.sin(xs * 2.3 + ys * 0.02) * 0.2)
    blotch = np.repeat(np.repeat(RNG.normal(0, 1, (h // 10 + 1, w // 10 + 1)), 10, 0), 10, 1)[:h, :w]
    shade = 1 + grain * 0.06 + blotch * 0.025 + RNG.normal(0, 0.03, (h, w))
    base = np.array([104, 60, 40], dtype=np.float32)
    # 가장자리 그늘(윤곽선과의 거리)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).polygon([body_uv(x, y) for x, y in BODY], fill=255)
    from PIL import ImageFilter
    blur = np.asarray(mask.filter(ImageFilter.GaussianBlur(5)), dtype=np.float32) / 255
    edge = np.clip(blur * 1.6 - 0.25, 0, 1)
    rgb = base[None, None, :] * shade[..., None] * (0.72 + 0.28 * edge[..., None])
    img[y0:y1, x0:x1, :3] = np.clip(rgb, 0, 255)
    img[y0:y1, x0:x1, 3] = 255

    # 지판: 어두운 로즈우드 + 은색 프렛 + 샤크핀 인레이
    x0, y0, x1, y1 = R_BOARD
    h, w = y1 - y0, x1 - x0
    wood = np.array([46, 30, 24], dtype=np.float32)
    streak = RNG.normal(0, 1, (1, w)) * 4 + np.sin(np.arange(h)[:, None] * 0.3) * 1.5
    img[y0:y1, x0:x1, :3] = np.clip(wood + streak[..., None] + RNG.normal(0, 3, (h, w, 1)), 0, 255)
    img[y0:y1, x0:x1, 3] = 255
    pil = Image.fromarray(img.astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(pil)
    prev = NUT_Y
    for n, fy in enumerate(FRETS, 1):
        if n in INLAYS:
            u0, v_top = board_uv(NECK_X[0] + 0.25, prev)
            u1, v_bot = board_uv(NECK_X[1] - 0.25, fy)
            v_top += (v_bot - v_top) * 0.18
            v_bot -= (v_bot - v_top) * 0.12
            # 저음 쪽이 높고 고음 쪽으로 갈수록 낮아지는 상어 지느러미
            d.polygon([(u0, v_top), (u0, v_bot), (u1, v_bot), (u1, v_bot - (v_bot - v_top) * 0.18)],
                      fill=(236, 234, 224, 255))
            d.line([(u0, v_top), (u1, v_bot - (v_bot - v_top) * 0.18)], fill=(214, 220, 216, 255))
        prev = fy
    for fy in FRETS:
        _, v = board_uv(NECK_X[0], fy)
        d.line([(x0, v), (x1 - 1, v)], fill=(214, 214, 220, 255))
        d.line([(x0, v + 1), (x1 - 1, v + 1)], fill=(120, 120, 128, 255))
    # 지판 가장자리 바인딩처럼 살짝 밝게
    d.line([(x0, 0), (x0, 255)], fill=(70, 50, 40, 255))
    d.line([(x1 - 1, 0), (x1 - 1, 255)], fill=(70, 50, 40, 255))

    # 헤드 앞면: 검은 유광 + 추상적인 흰 줄무늬 (글자 없음)
    hx0, hy0, hx1, hy1 = R_HEAD
    d.rectangle([hx0, hy0, hx1 - 1, hy1 - 1], fill=(20, 20, 22, 255))
    for i in range(0, 60, 3):
        d.line([(hx0 + i, hy0), (hx0 + i + 20, hy1)], fill=(26, 26, 30, 255))
    sw = [head_uv(x, y) for x, y in [(8.0, 29.6), (9.3, 30.15), (10.4, 31.2), (9.4, 30.5), (8.2, 30.0)]]
    d.polygon([(hx0 + u, hy0 + v) for u, v in sw], fill=(225, 225, 228, 255))
    sw2 = [head_uv(x, y) for x, y in [(8.6, 28.2), (9.5, 28.9), (8.7, 28.5)]]
    d.polygon([(hx0 + u, hy0 + v) for u, v in sw2], fill=(200, 200, 205, 255))
    img = np.asarray(pil, dtype=np.float32).copy()

    fill((0, 208, 16, 224), (24, 24, 26), 3)        # black
    fill((16, 208, 32, 224), (196, 198, 206), 6)    # chrome
    fill((32, 208, 48, 224), (168, 120, 70), 5)     # neck (메이플 뒷면)
    fill((48, 208, 64, 224), (70, 38, 26), 3)       # edge
    fill((64, 208, 80, 224), (240, 238, 230), 2)    # white
    fill((80, 208, 96, 224), (40, 26, 21), 3)       # board side
    fill((96, 208, 112, 224), (30, 30, 32), 2)      # knob
    fill((112, 208, 128, 224), (16, 16, 18), 2)     # headback
    fill((128, 208, 144, 224), (150, 152, 160), 4)  # strap button
    fill((144, 208, 160, 224), (12, 12, 12), 1)     # switch
    fill((160, 208, 176, 224), (236, 236, 238), 2)  # tip
    pil = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(pil)
    # 노브 윗면 흰 점
    d.rectangle([103, 209, 105, 212], fill=(230, 230, 230, 255))
    # 험버커 윗면: 코일 두 개 × 폴피스 6개
    px0, py0, px1, py1 = R_PICKUP
    d.rectangle([px0, py0, px1 - 1, py1 - 1], fill=(18, 18, 20, 255))
    d.rectangle([px0, py0, px1 - 1, py1 - 1], outline=(34, 34, 38, 255))
    for row in (py0 + 8, py0 + 19):
        d.rectangle([px0 + 3, row - 5, px1 - 4, row + 4], fill=(26, 26, 30, 255))
        for i in range(6):
            cx = px0 + 7 + i * 10
            d.ellipse([cx - 2, row - 2, cx + 2, row + 2], fill=(170, 172, 180, 255))
    # 브릿지 윗면: 새들 6개
    bx0, by0, bx1, by1 = R_BRIDGE
    d.rectangle([bx0, by0, bx1 - 1, by1 - 1], fill=(22, 22, 24, 255))
    for i in range(6):
        cx = bx0 + 8 + i * 9.6
        d.rectangle([cx - 3, by0 + 6, cx + 3, by0 + 20], fill=(46, 46, 52, 255))
        d.line([(cx - 3, by0 + 12), (cx + 3, by0 + 12)], fill=(90, 90, 98, 255))
    return pil


# ---------------------------------------------------------------- 모델 조립

ELEMENTS = []


def px_uv(u0, v0, u1, v1):
    return [round(u0 / 16, 4), round(v0 / 16, 4), round(u1 / 16, 4), round(v1 / 16, 4)]


def swatch(name):
    x, y = SWATCH[name]
    return px_uv(x + 2, y + 2, x + 14, y + 14)


def box(frm, to, faces, rotation=None, name=None):
    el = {"from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": {}}
    for face, uv in faces.items():
        el["faces"][face] = {"uv": uv, "texture": "#t"}
    if rotation:
        el["rotation"] = rotation
    if name:
        el["name"] = name
    ELEMENTS.append(el)
    return el


def solid(frm, to, name, rotation=None, skip=()):
    uv = swatch(name)
    faces = {f: uv for f in ("north", "south", "east", "west", "up", "down") if f not in skip}
    return box(frm, to, faces, rotation)


def polygon_rows(poly, y0, y1, step):
    """다각형을 높이 step 짜리 가로 띠로 자른다: [(y_lo, y_hi, x_lo, x_hi), ...]"""
    rows = []
    y = y0
    while y < y1 - 1e-6:
        mid = y + step / 2
        xs = []
        for (ax, ay), (bx, by) in zip(poly, poly[1:] + poly[:1]):
            if (ay <= mid < by) or (by <= mid < ay):
                xs.append(ax + (mid - ay) * (bx - ax) / (by - ay))
        xs.sort()
        for a, b in zip(xs[0::2], xs[1::2]):
            if b - a > 0.05:
                rows.append((y, min(y + step, y1), a, b))
        y += step
    return rows


def build_guitar():
    ELEMENTS.clear()
    # 바디: 0.5칸 띠. 앞뒤 면은 하나의 나뭇결 텍스처를 나눠 쓴다.
    ys = [p[1] for p in BODY]
    for (ya, yb, xa, xb) in polygon_rows(BODY, min(ys), max(ys), 0.5):
        fu0, fv1 = body_uv(xa, ya)
        fu1, fv0 = body_uv(xb, yb)
        front = px_uv(fu0, fv0, fu1, fv1)
        back = px_uv(fu1, fv0, fu0, fv1)
        edge = swatch("edge")
        box((xa, ya, BODY_Z[0]), (xb, yb, BODY_Z[1]),
            {"south": front, "north": back, "east": edge, "west": edge, "up": edge, "down": edge})
    # 앞면 가장자리를 살짝 깎은 듯한 테두리 (윤곽 안쪽으로 0.25 얇은 판)
    # 넥: 뒷면(메이플), 지판(어두운 나무 + 프렛 + 인레이)
    solid((NECK_X[0] + 0.1, -4.6, NECK_Z[0]), (NECK_X[1] - 0.1, NUT_Y, NECK_Z[1]), "neck")
    solid((NECK_X[0] + 0.45, -4.6, NECK_Z[0] - 0.35), (NECK_X[1] - 0.45, NUT_Y - 1.0, NECK_Z[0]), "neck")
    b0 = board_uv(NECK_X[0], NUT_Y)
    b1 = board_uv(NECK_X[1], BOARD_END)
    board = px_uv(b0[0], b0[1], b1[0], b1[1])
    side = swatch("board")
    box((NECK_X[0], BOARD_END, BOARD_Z[0]), (NECK_X[1], NUT_Y, BOARD_Z[1]),
        {"south": board, "east": side, "west": side, "down": side, "up": side})
    for fy in FRETS:  # 살짝 솟은 프렛
        solid((NECK_X[0] + 0.02, fy - 0.06, FRET_Z[0]), (NECK_X[1] - 0.02, fy + 0.06, FRET_Z[1]), "chrome",
              skip=("north",))
    # 너트
    solid((NECK_X[0], NUT_Y - 0.05, BOARD_Z[0]), (NECK_X[1], NUT_Y + 0.35, STRING_Z[0] + 0.02), "white")
    # 헤드스톡
    for (ya, yb, xa, xb) in polygon_rows(HEAD, NUT_Y + 0.3, 32.0, 0.25):
        u0, v1 = head_uv(xa, ya)
        u1, v0 = head_uv(xb, yb)
        face = px_uv(R_HEAD[0] + u0, R_HEAD[1] + v0, R_HEAD[0] + u1, R_HEAD[1] + v1)
        dark = swatch("headback")
        box((xa, ya, HEAD_Z[0]), (xb, yb, HEAD_Z[1]),
            {"south": face, "north": dark, "east": dark, "west": dark, "up": dark, "down": dark})
    # 헤드와 넥 사이 볼류트
    solid((NECK_X[0] + 0.3, NUT_Y - 0.2, HEAD_Z[0] - 0.4), (NECK_X[1] - 0.3, NUT_Y + 1.2, HEAD_Z[0] + 0.2), "neck")
    # 줄감개: 앞면의 포스트 + 옆으로 튀어나온 손잡이
    for i in range(6):
        ty = tuner_y(i)
        solid((TUNER_X - 0.22, ty - 0.22, HEAD_Z[1]), (TUNER_X + 0.22, ty + 0.22, HEAD_Z[1] + 0.55), "chrome")
        solid((TUNER_X - 0.3, ty - 0.3, HEAD_Z[1]), (TUNER_X + 0.3, ty + 0.3, HEAD_Z[1] + 0.18), "black")
        solid((5.0, ty - 0.12, HEAD_Z[0] + 0.25), (5.95, ty + 0.12, HEAD_Z[0] + 0.55), "chrome")  # 축
        solid((4.25, ty - 0.42, HEAD_Z[0] + 0.15), (5.0, ty + 0.42, HEAD_Z[0] + 0.65), "black")    # 손잡이
        solid((5.7, ty - 0.35, HEAD_Z[0] - 0.45), (6.6, ty + 0.35, HEAD_Z[0]), "black")           # 뒤쪽 기어 박스
    # 줄: 브릿지에서 너트까지 곧게, 너트에서 줄감개까지 22.5도로 꺾여 올라간다.
    for i, sx in enumerate(STRINGS_X):
        thick = 0.035 + (5 - i) * 0.007
        solid((sx - thick, SADDLE_Y - 0.2, STRING_Z[0]), (sx + thick, NUT_Y + 0.1, STRING_Z[0] + thick * 2),
              "chrome", skip=("north",))
        ty = tuner_y(i)
        length = math.hypot(sx - TUNER_X, ty - NUT_Y)
        cx, cy = (sx + TUNER_X) / 2, (NUT_Y + ty) / 2
        solid((cx - thick, cy - length / 2, HEAD_Z[1] + 0.32), (cx + thick, cy + length / 2, HEAD_Z[1] + 0.32 + thick * 2),
              "chrome", rotation={"origin": [cx, cy, HEAD_Z[1] + 0.35], "axis": "z", "angle": 22.5}, skip=("north",))
    # 험버커 2개 (검은 커버 + 폴피스), 검은 링
    for py in PICKUPS:
        top = px_uv(*R_PICKUP)
        solid((6.25, py - 0.85, BODY_Z[1]), (9.75, py + 0.85, BODY_Z[1] + 0.12), "black")
        blk = swatch("black")
        box((6.45, py - 0.68, BODY_Z[1]), (9.55, py + 0.68, BODY_Z[1] + 0.42),
            {"south": top, "east": blk, "west": blk, "up": blk, "down": blk})
    # 고정 브릿지
    blk = swatch("black")
    box((6.4, SADDLE_Y - 0.95, BODY_Z[1]), (9.6, SADDLE_Y + 0.45, BODY_Z[1] + 0.48),
        {"south": px_uv(*R_BRIDGE), "east": blk, "west": blk, "up": blk, "down": blk})
    solid((6.2, SADDLE_Y - 1.25, BODY_Z[1]), (9.8, SADDLE_Y - 0.85, BODY_Z[1] + 0.2), "black")
    # 노브 2개 (사각 + 45도 돌린 사각으로 둥글게), 5단 스위치
    for kx, ky in KNOBS:
        solid((kx - 0.42, ky - 0.42, BODY_Z[1]), (kx + 0.42, ky + 0.42, BODY_Z[1] + 0.55), "knob")
        solid((kx - 0.42, ky - 0.42, BODY_Z[1]), (kx + 0.42, ky + 0.42, BODY_Z[1] + 0.55), "knob",
              rotation={"origin": [kx, ky, BODY_Z[1]], "axis": "z", "angle": 45})
    sx, sy = SWITCH
    solid((sx - 0.08, sy - 0.55, BODY_Z[1]), (sx + 0.08, sy + 0.55, BODY_Z[1] + 0.05), "black",
          rotation={"origin": [sx, sy, BODY_Z[1]], "axis": "z", "angle": -45})
    solid((sx - 0.1, sy - 0.1, BODY_Z[1]), (sx + 0.1, sy + 0.1, BODY_Z[1] + 0.6), "switch")
    solid((sx - 0.16, sy - 0.16, BODY_Z[1] + 0.6), (sx + 0.16, sy + 0.16, BODY_Z[1] + 0.85), "tip")
    # 스트랩 버튼: 저음 쪽 뿔 끝과 바디 아래 끝
    hx, hy = BODY[0]
    solid((hx - 0.22, hy - 0.1, 7.85), (hx + 0.22, hy + 0.4, 8.35), "strap_btn")
    solid((7.78, -15.95, 7.85), (8.22, -15.4, 8.35), "strap_btn")
    return list(ELEMENTS)


DISPLAY = {
    "gui": {"rotation": [0, 0, -42], "translation": [0.6, -0.4, 0], "scale": [0.33, 0.33, 0.33]},
    "fixed": {"rotation": [0, 180, -42], "translation": [0, 0, 0], "scale": [0.36, 0.36, 0.36]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.22, 0.22, 0.22]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [-20, 10, 62], "translation": [2.0, 2.0, -2.0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_lefthand": {"rotation": [-20, 10, 62], "translation": [2.0, 2.0, -2.0], "scale": [0.3, 0.3, 0.3]},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
}


# ---------------------------------------------------------------- 음파 구슬과 충격파 고리

def build_orb():
    """하얀 공명 구체: 정육면체 셋을 세 축으로 45도 돌려 겹쳐 둥글게 만든다."""
    els = []
    uv_core = [0, 0, 8, 8]
    uv_shell = [8, 0, 16, 8]

    def b(frm, to, uv, rot=None):
        e = {"from": frm, "to": to, "faces": {f: {"uv": uv, "texture": "#t"}
                                                 for f in ("north", "south", "east", "west", "up", "down")}}
        if rot:
            e["rotation"] = rot
        els.append(e)

    # 빛나는 속(작고 진함)
    b([5, 5, 5], [11, 11, 11], uv_core)
    # 둥근 겉껍질 (반투명)
    long = (1.5, 14.5)
    short = (4.6, 11.4)
    for axis in ("x", "y", "z"):
        if axis == "x":
            frm, to = [long[0], short[0], short[0]], [long[1], short[1], short[1]]
        elif axis == "y":
            frm, to = [short[0], long[0], short[0]], [short[1], long[1], short[1]]
        else:
            frm, to = [short[0], short[0], long[0]], [short[1], short[1], long[1]]
        b(frm, to, uv_shell)
        b(frm, to, uv_shell, {"origin": [8, 8, 8], "axis": axis, "angle": 45})
    return els


def build_ring():
    """얇게 퍼져 나가는 하얀 충격파 고리 (반지름 7.5, 16조각)"""
    els = []
    r = 7.4
    half = 1.5
    t = 0.35
    uv = [0, 8, 16, 10]
    sides = {"south": (0, 1), "north": (0, -1), "east": (1, 0), "west": (-1, 0)}
    for name, (dx, dz) in sides.items():
        cx, cz = 8 + dx * r, 8 + dz * r
        if dx == 0:
            frm, to = [8 - half, 7.75, cz - t], [8 + half, 8.25, cz + t]
        else:
            frm, to = [cx - t, 7.75, 8 - half], [cx + t, 8.25, 8 + half]
        for ang in (-22.5, 0, 22.5) + ((45,) if name in ("south", "north") else ()):
            e = {"from": frm, "to": to,
                 "faces": {f: {"uv": uv, "texture": "#t"} for f in ("north", "south", "east", "west", "up", "down")}}
            if ang:
                e["rotation"] = {"origin": [8, 8, 8], "axis": "y", "angle": ang}
            els.append(e)
    return els


def wave_texture():
    """반투명 흰빛: 속은 진하고 겉껍질은 옅다. 고리는 가운데가 밝다."""
    img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    a = np.zeros((64, 64, 4), dtype=np.uint8)
    yy, xx = np.mgrid[0:32, 0:32]
    r = np.hypot(xx - 15.5, yy - 15.5) / 22
    a[0:32, 0:32] = np.stack([np.full_like(r, 255), np.full_like(r, 255), np.full_like(r, 255),
                              np.clip(235 - r * 60, 180, 235)], -1).astype(np.uint8)
    a[0:32, 32:64] = np.stack([np.full_like(r, 242), np.full_like(r, 248), np.full_like(r, 255),
                               np.clip(120 - r * 50, 70, 120)], -1).astype(np.uint8)
    yy, xx = np.mgrid[0:8, 0:64]
    glow = 1 - np.abs(yy - 3.5) / 4
    a[32:40, 0:64] = np.stack([np.full_like(glow, 255), np.full_like(glow, 255), np.full_like(glow, 255),
                               np.clip(90 + glow * 150, 60, 240)], -1).astype(np.uint8)
    return Image.fromarray(a, "RGBA")


def strap_texture():
    """검은 나일론 스트랩: 가는 짜임 줄무늬 + 가장자리 박음질"""
    w, h = 16, 64
    a = np.zeros((h, w, 4), dtype=np.float32)
    base = 26 + RNG.normal(0, 2.5, (h, w))
    base += (np.arange(h)[:, None] % 2) * 3
    a[..., 0] = base
    a[..., 1] = base
    a[..., 2] = base + 2
    a[..., 3] = 255
    a[:, 0, :3] = 14
    a[:, -1, :3] = 14
    a[::3, 1, :3] = 70
    a[::3, -2, :3] = 70
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")


# ---------------------------------------------------------------- 출력

def model(textures, elements, display=None):
    m = {"textures": textures, "elements": elements}
    if display:
        m["display"] = display
        m["gui_light"] = "front"
    return m


def write_json(rel, data):
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=1)


def check(elements):
    """마인크래프트 모델 규칙: 좌표 -16~32, 회전은 22.5도 단위로 -45~45"""
    for e in elements:
        for v in e["from"] + e["to"]:
            assert -16 <= v <= 32, e
        if "rotation" in e:
            assert e["rotation"]["angle"] in (-45, -22.5, 0, 22.5, 45), e
            for v in e["rotation"]["origin"]:
                assert -16 <= v <= 32, e


def main():
    tex = paint()
    os.makedirs(os.path.join(ROOT, "textures", "item"), exist_ok=True)
    os.makedirs(os.path.join(ROOT, "textures", "entity"), exist_ok=True)
    tex.save(os.path.join(ROOT, "textures", "item", "distortion_guitar.png"))
    wave_texture().save(os.path.join(ROOT, "textures", "item", "resonance_wave.png"))
    strap_texture().save(os.path.join(ROOT, "textures", "entity", "guitar_strap.png"))

    guitar = build_guitar()
    orb = build_orb()
    ring = build_ring()
    for els in (guitar, orb, ring):
        check(els)
    t = {"t": "soundwave:item/distortion_guitar", "particle": "soundwave:item/distortion_guitar"}
    w = {"t": "soundwave:item/resonance_wave", "particle": "soundwave:item/resonance_wave"}
    write_json("models/item/distortion_guitar.json", model(t, guitar, DISPLAY))
    write_json("models/item/wave_orb.json", model(w, orb, {"gui": {"rotation": [30, 45, 0], "scale": [0.6] * 3}}))
    write_json("models/item/wave_ring.json", model(w, ring, {"gui": {"rotation": [30, 45, 0], "scale": [0.6] * 3}}))

    # 3인칭 손에는 아무것도 그리지 않는다 (몸에 멘 기타는 따로 그린다).
    write_json("items/distortion_guitar.json", {"model": {
        "type": "minecraft:select", "property": "minecraft:display_context",
        "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head"],
                   "model": {"type": "minecraft:empty"}}],
        "fallback": {"type": "minecraft:model", "model": "soundwave:item/distortion_guitar"}}})
    write_json("items/resonance_wave.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "fallback": {"type": "minecraft:model", "model": "soundwave:item/wave_orb"},
        "entries": [{"threshold": 1, "model": {"type": "minecraft:model", "model": "soundwave:item/wave_ring"}}]}})
    print("guitar elements", len(guitar), "orb", len(orb), "ring", len(ring))
    if len(sys.argv) > 1:
        import preview
        preview.front(guitar, tex, sys.argv[1])


if __name__ == "__main__":
    main()
