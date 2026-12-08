"""디스토션 일렉기타 3D 모델과 텍스처를 만든다 (사용자 사진과 같은 계열 슈퍼스트랫 참고, 상표 글자 없음).

설계 좌표 (1칸 ≈ 2cm): X 는 몸통 너비(-X 가 저음 현/줄감개 쪽), Y 는 길이(+Y 가 헤드),
Z 는 두께(+Z 가 앞면, 줄이 보이는 쪽). 실제 비율(스케일 33칸, 바디 22칸)을 넣으려면 마인크래프트의
좌표 한계(-16~32)를 넘으므로, 다 만든 뒤 (8,8,8)을 중심으로 0.8배 줄여 모델에 쓴다 (MODEL_SHRINK).

- 바디: 제품 정면 사진에서 뽑은 윤곽(길고 안으로 휜 저음 쪽 뿔, 깊은 U자 컷어웨이, 짧은 고음 쪽 뿔,
  넓은 하단). 앞뒤 가장자리를 한 단 깎아 둥글린 듯한 라운드오버, 무광 월넛 결
- 검은 하드웨어: 링 달린 험버커 2개(덮개), 새들 6개 고정 브릿지, 노브 2개, 비스듬한 5단 스위치,
  옆면 출력 잭, 스트랩 버튼. 뒷면: 넥 볼트 4개, 컨트롤 캐비티 덮개, 줄 관통 구멍 6개
- 넥(그대로): 어두운 지판 + 24프렛 + 샤크핀 인레이, 하얀 너트
- 헤드: 오른쪽(고음 쪽)으로 기운 뾰족한 칼날 모양, 앞면만 검정이고 옆·뒤는 메이플, 왼쪽 가장자리를
  따라 비스듬히 늘어선 6줄감개와 바깥으로 튀어나온 검은 손잡이, 거의 곧게 올라가는 줄

출력: models/item/*.json, textures/item/*.png, items/*.json, textures/entity/guitar_strap.png
사용법: python3 tools/gen_guitar.py [미리보기.png]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "soundwave")
TEX = 256
RNG = np.random.default_rng(7)
MODEL_SHRINK = 0.8

# ---------------------------------------------------------------- 치수 (설계 좌표)

BODY_Z = (7.0, 9.2)
BEVEL = 0.3            # 가장자리 라운드오버 폭
BEVEL_FRONT = 8.92     # 앞면 라운드오버가 시작하는 높이
BEVEL_BACK = 7.25
NECK_Z = (7.5, 8.95)
BOARD_Z = (8.95, 9.4)
FRET_Z = (9.4, 9.5)
STRING_Z = (9.56, 9.64)
HEAD_Z = (8.15, 8.9)
NUT_Y = 22.0
SADDLE_Y = -11.4
BOARD_END = -3.5
NECK_X = (6.85, 9.15)
STRINGS_X = [7.1 + i * 0.36 for i in range(6)]
SCALE = NUT_Y - SADDLE_Y
FRETS = [NUT_Y - SCALE * (1 - 2 ** (-n / 12)) for n in range(1, 25)]
INLAYS = [1, 3, 5, 7, 9, 12, 15, 17, 19, 21, 24]

# 제품 정면 사진에서 뽑은 바디 윤곽 (사진 1px = 1/48.7칸, 지판 끝·새들 위치로 맞춤). 반시계 방향.
BODY = [(2.95, 4.75), (2.16, 3.91), (1.75, 3.19), (1.44, 1.92), (1.44, 0.67), (1.58, -0.34), (2.47, -3.56),
        (2.61, -5.08), (2.36, -6.23), (1.64, -8.08), (1.07, -9.31), (0.49, -11.08), (0.35, -11.98),
        (0.35, -13.07), (0.49, -13.75), (0.7, -14.24), (1.48, -15.41), (2.4, -16.25), (2.75, -16.5),
        (3.82, -17.01), (4.99, -17.32), (6.2, -17.48), (7.9, -17.52), (10.74, -17.48), (12.08, -17.28),
        (13.18, -16.91), (14.13, -16.29), (14.79, -15.49), (15.16, -14.67), (15.4, -13.29), (15.36, -12.1),
        (14.95, -10.36), (14.38, -8.84), (13.55, -7.18), (13.25, -6.31), (13.29, -5.14), (13.49, -4.51),
        (14.33, -2.66), (14.58, -1.59), (14.64, -0.32), (14.38, 0.52), (13.78, 1.35), (13.6, 0.2),
        (13.49, -0.52), (13.33, -1.06), (12.92, -1.84), (12.38, -2.39), (11.67, -2.82), (11.36, -2.93),
        (10.78, -2.93), (10.49, -2.82), (10.17, -2.62), (9.88, -2.27), (9.37, -2.31), (6.55, -0.07),
        (6.26, -0.07), (5.87, -0.5), (5.57, -0.65), (4.91, -0.6), (4.58, -0.44), (4.17, -0.07), (3.62, 0.75),
        (3.31, 1.67), (3.21, 2.37), (3.21, 4.12)]
BODY_X = (0.2, 15.6)
BODY_Y = (-17.7, 5.0)

# 헤드: 사진(1px = 1/74칸, 너트·넥 폭으로 맞춤)에서 딴 윤곽. 왼쪽 아래가 넓고 위로 갈수록 오른쪽으로 기운다.
HEAD = [(6.85, 22.0), (6.24, 22.57), (5.91, 23.38), (8.11, 30.77), (9.08, 31.05), (9.38, 30.85), (9.85, 31.6),
        (9.62, 29.6), (9.49, 27.97), (9.32, 24.6), (9.15, 22.0)]
POSTS = [(STRINGS_X[i] - 0.13, 24.35 + i * (30.2 - 24.35) / 5) for i in range(6)]

# 하드웨어 (사진 위치)
PICKUPS = [-4.55, -8.75]
BRIDGE_Y = (-12.45, -10.3)
KNOBS = [(11.36, -9.62), (13.92, -11.96)]
SWITCH = (12.49, -8.22)
JACK_Y = -14.4


def head_left(y):
    """헤드 왼쪽 가장자리의 x (줄감개 손잡이 자리)"""
    (x0, y0), (x1, y1) = HEAD[2], HEAD[3]
    return x0 + (y - y0) * (x1 - x0) / (y1 - y0)


# ---------------------------------------------------------------- 텍스처 영역 (px)

R_BODY = (0, 0, 140, 200)      # 바디 앞면/뒷면
R_BOARD = (144, 0, 168, 256)   # 지판
R_HEAD = (172, 0, 232, 110)    # 헤드 앞면
R_PICKUP = (0, 228, 64, 256)
R_BRIDGE = (64, 228, 128, 256)
R_RING = (128, 228, 176, 256)  # 픽업 링
R_CAVITY = (176, 228, 208, 256)
SWATCH = {
    "black": (0, 208), "chrome": (16, 208), "neck": (32, 208), "edge": (48, 208), "white": (64, 208),
    "board": (80, 208), "knob": (96, 208), "headback": (112, 208), "strap_btn": (128, 208),
    "switch": (144, 208), "tip": (160, 208), "bevel": (176, 208), "jack": (192, 208), "metal": (208, 208),
    "button": (224, 208),
}


def body_uv(x, y):
    return (x - BODY_X[0]) / (BODY_X[1] - BODY_X[0]) * 140, (BODY_Y[1] - y) / (BODY_Y[1] - BODY_Y[0]) * 200


def head_uv(x, y):
    return (x - 5.8) * 14, (31.5 - y) * 11.5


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

    # 무광 월넛(마호가니): 세로로 길게 흐르는 결, 어두운 띠, 밝은 반점, 가장자리 그늘
    x0, y0, x1, y1 = R_BODY
    h, w = y1 - y0, x1 - x0
    xs = np.arange(w)[None, :].astype(np.float32)
    ys = np.arange(h)[:, None].astype(np.float32)
    warp = np.sin(ys * 0.035 + xs * 0.01) * 4.0 + np.sin(ys * 0.011) * 6.0
    grain = (np.sin((xs + warp) * 0.75 + RNG.normal(0, 0.2, (1, w)) * 5) * 0.5
             + np.sin((xs + warp * 0.6) * 2.1) * 0.25)
    bands = np.repeat(RNG.normal(0, 1, (1, w // 6 + 1)), 6, 1)[:, :w]
    bands = np.asarray(Image.fromarray(((bands + 3) * 40).clip(0, 255).astype(np.uint8)).resize((w, h)),
                       dtype=np.float32) / 40 - 3
    fleck = (RNG.random((h, w)) > 0.985) * 0.12
    shade = 1 + grain * 0.07 + bands * 0.06 + fleck + RNG.normal(0, 0.025, (h, w))
    # 저음 쪽 아래에 사진처럼 어두운 결 띠
    dark = np.exp(-(((xs - w * 0.2) / (w * 0.12)) ** 2 + ((ys - h * 0.85) / (h * 0.15)) ** 2))
    shade *= 1 - dark * 0.22
    base = np.array([112, 74, 50], dtype=np.float32)
    mask = Image.new("L", (w, h), 0)
    ImageDraw.Draw(mask).polygon([body_uv(x, y) for x, y in BODY], fill=255)
    blur = np.asarray(mask.filter(ImageFilter.GaussianBlur(3)), dtype=np.float32) / 255
    edge = np.clip(blur * 1.8 - 0.4, 0, 1)
    rgb = base[None, None, :] * shade[..., None] * (0.62 + 0.38 * edge[..., None])
    img[y0:y1, x0:x1, :3] = np.clip(rgb, 0, 255)
    img[y0:y1, x0:x1, 3] = 255

    # 지판: 어두운 로즈우드 + 은색 프렛 + 샤크핀 인레이 (넥은 그대로)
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
            d.polygon([(u0, v_top), (u0, v_bot), (u1, v_bot), (u1, v_bot - (v_bot - v_top) * 0.18)],
                      fill=(236, 234, 224, 255))
            d.line([(u0, v_top), (u1, v_bot - (v_bot - v_top) * 0.18)], fill=(214, 220, 216, 255))
        prev = fy
    for fy in FRETS:
        _, v = board_uv(NECK_X[0], fy)
        d.line([(x0, v), (x1 - 1, v)], fill=(214, 214, 220, 255))
        d.line([(x0, v + 1), (x1 - 1, v + 1)], fill=(120, 120, 128, 255))
    d.line([(x0, 0), (x0, 255)], fill=(70, 50, 40, 255))
    d.line([(x1 - 1, 0), (x1 - 1, 255)], fill=(70, 50, 40, 255))

    # 헤드 앞면: 무광 검정 (글자·로고 없음), 가장자리만 살짝 밝게
    hx0, hy0, hx1, hy1 = R_HEAD
    d.rectangle([hx0, hy0, hx1 - 1, hy1 - 1], fill=(22, 22, 24, 255))
    d.polygon([(hx0 + u, hy0 + v) for u, v in (head_uv(x, y) for x, y in HEAD)], outline=(44, 44, 48, 255))
    img = np.asarray(pil, dtype=np.float32).copy()
    hx0, hy0, hx1, hy1 = R_HEAD
    img[hy0:hy1, hx0:hx1, :3] += RNG.normal(0, 2.0, (hy1 - hy0, hx1 - hx0, 1))

    fill((0, 208, 16, 224), (24, 24, 26), 3)        # black
    fill((16, 208, 32, 224), (196, 198, 206), 6)    # chrome
    fill((32, 208, 48, 224), (190, 150, 98), 5)     # neck (메이플)
    fill((48, 208, 64, 224), (62, 38, 26), 3)       # edge (바디 옆면)
    fill((64, 208, 80, 224), (240, 238, 230), 2)    # white
    fill((80, 208, 96, 224), (40, 26, 21), 3)       # board side
    fill((96, 208, 112, 224), (26, 26, 28), 2)      # knob
    fill((112, 208, 128, 224), (16, 16, 18), 2)     # headback
    fill((128, 208, 144, 224), (30, 30, 33), 3)     # strap button (검은 버튼)
    fill((144, 208, 160, 224), (12, 12, 12), 1)     # switch
    fill((160, 208, 176, 224), (18, 18, 20), 2)     # tip
    fill((176, 208, 192, 224), (84, 54, 36), 3)     # bevel (둥글린 가장자리)
    fill((192, 208, 208, 224), (36, 36, 40), 2)     # jack plate
    fill((208, 208, 224, 224), (66, 66, 72), 4)     # metal (검은 크롬: 포스트·새들)
    fill((224, 208, 240, 224), (34, 34, 38), 3)     # button (줄감개 손잡이)
    pil = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(pil)
    d.rectangle([103, 209, 105, 212], fill=(150, 150, 150, 255))   # 노브 표시점
    # 험버커 덮개: 무광 검정 덮개 (폴피스가 보이지 않는 타입), 가장자리 경사
    px0, py0, px1, py1 = R_PICKUP
    d.rectangle([px0, py0, px1 - 1, py1 - 1], fill=(20, 20, 22, 255))
    d.rectangle([px0, py0, px1 - 1, py1 - 1], outline=(38, 38, 42, 255))
    d.rectangle([px0 + 2, py0 + 2, px1 - 3, py1 - 3], outline=(28, 28, 31, 255))
    # 픽업 링: 검정 + 네 귀퉁이 나사
    rx0, ry0, rx1, ry1 = R_RING
    d.rectangle([rx0, ry0, rx1 - 1, ry1 - 1], fill=(14, 14, 15, 255))
    for cx, cy in ((rx0 + 3, ry0 + 3), (rx1 - 4, ry0 + 3), (rx0 + 3, ry1 - 4), (rx1 - 4, ry1 - 4)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=(60, 60, 66, 255))
    # 브릿지 바닥판
    bx0, by0, bx1, by1 = R_BRIDGE
    d.rectangle([bx0, by0, bx1 - 1, by1 - 1], fill=(22, 22, 24, 255))
    for cx in (bx0 + 3, bx1 - 4):
        d.rectangle([cx - 1, by1 - 6, cx + 1, by1 - 4], fill=(56, 56, 62, 255))
    # 캐비티 덮개 (뒷면): 검은 판 + 나사
    cx0, cy0, cx1, cy1 = R_CAVITY
    d.rectangle([cx0, cy0, cx1 - 1, cy1 - 1], fill=(30, 30, 33, 255))
    for cx, cy in ((cx0 + 3, cy0 + 3), (cx1 - 4, cy0 + 3), (cx0 + 3, cy1 - 4), (cx1 - 4, cy1 - 4)):
        d.rectangle([cx - 1, cy - 1, cx + 1, cy + 1], fill=(120, 120, 126, 255))
    return pil


# ---------------------------------------------------------------- 모델 조립

ELEMENTS = []


def px_uv(u0, v0, u1, v1):
    return [round(u0 / 16, 4), round(v0 / 16, 4), round(u1 / 16, 4), round(v1 / 16, 4)]


def swatch(name):
    x, y = SWATCH[name]
    return px_uv(x + 2, y + 2, x + 14, y + 14)


def box(frm, to, faces, rotation=None):
    el = {"from": list(frm), "to": list(to), "faces": {}}
    for face, uv in faces.items():
        el["faces"][face] = {"uv": uv, "texture": "#t"}
    if rotation:
        el["rotation"] = rotation
    ELEMENTS.append(el)
    return el


def solid(frm, to, name, rotation=None, skip=()):
    uv = swatch(name)
    faces = {f: uv for f in ("north", "south", "east", "west", "up", "down") if f not in skip}
    return box(frm, to, faces, rotation)


RES = 40  # 윤곽을 칸당 40px 로 그려 가로 띠로 자른다.


def outline_mask(poly, inset=0.0):
    w = int((BODY_X[1] - BODY_X[0] + 2) * RES)
    h = int(56.0 * RES)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).polygon([((x - BODY_X[0] + 1) * RES, (34.0 - y) * RES) for x, y in poly], fill=255)
    if inset > 0:
        k = int(inset * RES) * 2 + 1
        m = m.filter(ImageFilter.MinFilter(k))
    return np.asarray(m) > 127


def mask_rows(mask, y0, y1, step):
    """[(y_lo, y_hi, x_lo, x_hi)]: 띠 가운데 줄에서 채워진 구간"""
    rows = []
    y = y0
    while y < y1 - 1e-6:
        mid = y + step / 2
        r = int((34.0 - mid) * RES)
        if 0 <= r < mask.shape[0]:
            line = mask[r]
            diff = np.diff(np.concatenate([[0], line.astype(np.int8), [0]]))
            starts = np.where(diff == 1)[0]
            ends = np.where(diff == -1)[0]
            for a, b in zip(starts, ends):
                xa = a / RES + BODY_X[0] - 1
                xb = b / RES + BODY_X[0] - 1
                if xb - xa > 0.08:
                    rows.append((y, min(y + step, y1), xa, xb))
        y += step
    return rows


def slab(rows, z0, z1, front, back, side):
    for (ya, yb, xa, xb) in rows:
        faces = {"east": side, "west": side, "up": side, "down": side}
        if front:
            fu0, fv1 = body_uv(xa, ya)
            fu1, fv0 = body_uv(xb, yb)
            faces["south"] = px_uv(fu0, fv0, fu1, fv1)
        if back:
            fu0, fv1 = body_uv(xa, ya)
            fu1, fv0 = body_uv(xb, yb)
            faces["north"] = px_uv(fu1, fv0, fu0, fv1)
        box((xa, ya, z0), (xb, yb, z1), faces)


def head_rows(step):
    w = 12 * RES
    m = Image.new("L", (w, 14 * RES), 0)
    ImageDraw.Draw(m).polygon([((x - 2.0) * RES, (34.0 - y) * RES) for x, y in HEAD], fill=255)
    a = np.asarray(m) > 127
    rows = []
    y = NUT_Y + 0.3
    while y < 31.6:
        r = int((34.0 - (y + step / 2)) * RES)
        diff = np.diff(np.concatenate([[0], a[r].astype(np.int8), [0]]))
        for s, e in zip(np.where(diff == 1)[0], np.where(diff == -1)[0]):
            if (e - s) / RES > 0.06:
                rows.append((y, y + step, s / RES + 2.0, e / RES + 2.0))
        y += step
    return rows


def build_guitar(model=True):
    """model=True 면 마인크래프트 모델 좌표(0.8배), False 면 설계 좌표"""
    ELEMENTS.clear()
    step = 0.3
    # 바디: 가운데 몸통 + 한 단 안쪽으로 들어간 앞·뒤 판 = 둥글린 가장자리
    side = swatch("edge")
    bevel = swatch("bevel")
    full = outline_mask(BODY)
    inner = outline_mask(BODY, BEVEL)
    slab(mask_rows(full, BODY_Y[0], BODY_Y[1], step), BEVEL_BACK, BEVEL_FRONT, True, True, side)
    slab(mask_rows(inner, BODY_Y[0], BODY_Y[1], step), BEVEL_FRONT, BODY_Z[1], True, False, bevel)
    slab(mask_rows(inner, BODY_Y[0], BODY_Y[1], step), BODY_Z[0], BEVEL_BACK, False, True, bevel)

    # 넥 (그대로): 메이플 뒷면, 지판, 프렛, 너트
    solid((NECK_X[0] + 0.1, -4.6, NECK_Z[0]), (NECK_X[1] - 0.1, NUT_Y, NECK_Z[1]), "neck")
    solid((NECK_X[0] + 0.45, -4.6, NECK_Z[0] - 0.35), (NECK_X[1] - 0.45, NUT_Y - 1.0, NECK_Z[0]), "neck")
    b0 = board_uv(NECK_X[0], NUT_Y)
    b1 = board_uv(NECK_X[1], BOARD_END)
    board = px_uv(b0[0], b0[1], b1[0], b1[1])
    bside = swatch("board")
    box((NECK_X[0], BOARD_END, BOARD_Z[0]), (NECK_X[1], NUT_Y, BOARD_Z[1]),
        {"south": board, "east": bside, "west": bside, "down": bside, "up": bside})
    for fy in FRETS:
        solid((NECK_X[0] + 0.02, fy - 0.06, FRET_Z[0]), (NECK_X[1] - 0.02, fy + 0.06, FRET_Z[1]), "chrome",
              skip=("north",))
    solid((NECK_X[0], NUT_Y - 0.05, BOARD_Z[0]), (NECK_X[1], NUT_Y + 0.35, STRING_Z[0] + 0.02), "white")

    # 헤드: 앞면만 검정, 옆·뒤는 메이플
    maple = swatch("neck")
    for (ya, yb, xa, xb) in head_rows(0.2):
        u0, v1 = head_uv(xa, ya)
        u1, v0 = head_uv(xb, yb)
        face = px_uv(R_HEAD[0] + u0, R_HEAD[1] + v0, R_HEAD[0] + u1, R_HEAD[1] + v1)
        box((xa, ya, HEAD_Z[0]), (xb, yb, HEAD_Z[1]),
            {"south": face, "north": maple, "east": maple, "west": maple, "up": maple, "down": maple})
    # 넥과 헤드 사이 볼류트 (메이플)
    solid((NECK_X[0] + 0.25, NUT_Y - 0.4, HEAD_Z[0] - 0.45), (NECK_X[1] - 0.25, NUT_Y + 1.3, HEAD_Z[0] + 0.1), "neck")
    # 줄감개: 앞면의 검은 포스트(부싱 + 기둥), 왼쪽 가장자리 밖으로 튀어나온 손잡이, 뒤의 기어 상자
    for i, (px, py) in enumerate(POSTS):
        solid((px - 0.26, py - 0.26, HEAD_Z[1]), (px + 0.26, py + 0.26, HEAD_Z[1] + 0.12), "metal")
        solid((px - 0.26, py - 0.26, HEAD_Z[1]), (px + 0.26, py + 0.26, HEAD_Z[1] + 0.12), "metal",
              {"origin": [px, py, HEAD_Z[1]], "axis": "z", "angle": 45})
        solid((px - 0.13, py - 0.13, HEAD_Z[1]), (px + 0.13, py + 0.13, HEAD_Z[1] + 0.55), "metal")
        edge = head_left(py)
        solid((edge - 0.25, py - 0.09, HEAD_Z[0] + 0.25), (px - 0.2, py + 0.09, HEAD_Z[0] + 0.45), "chrome")  # 축
        solid((edge - 1.1, py - 0.26, HEAD_Z[0] + 0.15), (edge - 0.3, py + 0.26, HEAD_Z[0] + 0.55), "button")  # 손잡이
        solid((edge - 0.95, py - 0.36, HEAD_Z[0] + 0.22), (edge - 0.45, py + 0.36, HEAD_Z[0] + 0.48), "button")
        solid((edge - 0.4, py - 0.14, HEAD_Z[0] + 0.2), (edge - 0.22, py + 0.14, HEAD_Z[0] + 0.5), "metal")
        solid((px - 0.4, py - 0.38, HEAD_Z[0] - 0.42), (px + 0.4, py + 0.38, HEAD_Z[0]), "black")             # 기어
    # 줄: 브릿지 새들에서 너트를 지나 각 줄감개까지 곧게
    for i, sx in enumerate(STRINGS_X):
        thick = 0.035 + (5 - i) * 0.007
        solid((sx - thick, SADDLE_Y - 0.15, STRING_Z[0]), (sx + thick, NUT_Y + 0.1, STRING_Z[0] + thick * 2),
              "chrome", skip=("north",))
        px, py = POSTS[i]
        solid((sx - thick, NUT_Y + 0.1, HEAD_Z[1] + 0.3), (sx + thick, py, HEAD_Z[1] + 0.3 + thick * 2),
              "chrome", skip=("north",))
    # 험버커: 검은 링 + 무광 검정 덮개
    blk = swatch("black")
    for py in PICKUPS:
        box((6.2, py - 0.95, BODY_Z[1]), (9.8, py + 0.95, BODY_Z[1] + 0.14),
            {"south": px_uv(*R_RING), "east": blk, "west": blk, "up": blk, "down": blk})
        box((6.45, py - 0.7, BODY_Z[1]), (9.55, py + 0.7, BODY_Z[1] + 0.42),
            {"south": px_uv(*R_PICKUP), "east": blk, "west": blk, "up": blk, "down": blk})
    # 고정 브릿지: 바닥판 + 줄마다 새들
    box((6.2, BRIDGE_Y[0], BODY_Z[1]), (9.8, BRIDGE_Y[1], BODY_Z[1] + 0.16),
        {"south": px_uv(*R_BRIDGE), "east": blk, "west": blk, "up": blk, "down": blk})
    solid((6.25, SADDLE_Y - 0.95, BODY_Z[1]), (9.75, SADDLE_Y - 0.6, BODY_Z[1] + 0.5), "black")  # 뒤쪽 벽
    for sx in STRINGS_X:
        solid((sx - 0.15, SADDLE_Y - 0.6, BODY_Z[1]), (sx + 0.15, SADDLE_Y + 0.25, STRING_Z[0] - 0.01), "metal")
        solid((sx - 0.05, SADDLE_Y - 0.55, BODY_Z[1] + 0.16), (sx + 0.05, SADDLE_Y + 0.85, BODY_Z[1] + 0.26),
              "black")  # 조절 나사
    # 노브 2개 (둥근 원통 느낌), 5단 스위치 (비스듬한 홈 + 손잡이)
    for kx, ky in KNOBS:
        for rot in (None, {"origin": [kx, ky, BODY_Z[1]], "axis": "z", "angle": 45},
                    {"origin": [kx, ky, BODY_Z[1]], "axis": "z", "angle": 22.5},
                    {"origin": [kx, ky, BODY_Z[1]], "axis": "z", "angle": -22.5}):
            solid((kx - 0.4, ky - 0.4, BODY_Z[1]), (kx + 0.4, ky + 0.4, BODY_Z[1] + 0.6), "knob", rot)
        solid((kx - 0.3, ky - 0.3, BODY_Z[1] + 0.6), (kx + 0.3, ky + 0.3, BODY_Z[1] + 0.66), "knob")
    sx, sy = SWITCH
    rot = {"origin": [sx, sy, BODY_Z[1]], "axis": "z", "angle": 45}
    solid((sx - 0.1, sy - 0.75, BODY_Z[1]), (sx + 0.1, sy + 0.75, BODY_Z[1] + 0.04), "black", rot)
    for dy in (-1.0, 1.0):
        solid((sx - 0.07, sy + dy - 0.07, BODY_Z[1]), (sx + 0.07, sy + dy + 0.07, BODY_Z[1] + 0.06), "chrome", rot)
    solid((sx - 0.06, sy - 0.06, BODY_Z[1]), (sx + 0.06, sy + 0.06, BODY_Z[1] + 0.55), "chrome")
    solid((sx - 0.14, sy - 0.2, BODY_Z[1] + 0.55), (sx + 0.14, sy + 0.2, BODY_Z[1] + 0.8), "tip", rot)
    # 스트랩 버튼: 저음 쪽 뿔 끝 위, 바디 아래 끝
    hx, hy = BODY[0]
    solid((hx - 0.2, hy - 0.2, 7.85), (hx + 0.2, hy + 0.25, 8.35), "strap_btn")
    solid((hx - 0.3, hy + 0.25, 7.75), (hx + 0.3, hy + 0.4, 8.45), "strap_btn")
    solid((7.7, -17.85, 7.85), (8.1, -17.5, 8.35), "strap_btn")
    solid((7.6, -18.0, 7.75), (8.2, -17.85, 8.45), "strap_btn")
    # 출력 잭: 고음 쪽 옆면 아래
    jx = max(xb for (ya, yb, xa, xb) in mask_rows(full, JACK_Y - 0.15, JACK_Y + 0.15, 0.3))
    solid((jx - 0.05, JACK_Y - 0.55, 7.55), (jx + 0.08, JACK_Y + 0.55, 8.65), "jack")
    solid((jx + 0.05, JACK_Y - 0.15, 7.95), (jx + 0.12, JACK_Y + 0.15, 8.25), "chrome")
    # 뒷면: 넥 볼트 4개, 컨트롤 캐비티 덮개, 줄 관통 구멍 6개
    back = BODY_Z[0]
    for bx in (7.35, 8.65):
        for by in (-1.6, -3.3):
            solid((bx - 0.17, by - 0.17, back - 0.06), (bx + 0.17, by + 0.17, back), "chrome")
    box((9.9, -11.2, back - 0.05), (13.3, -6.6, back),
        {"north": px_uv(*R_CAVITY), "east": blk, "west": blk, "up": blk, "down": blk})
    for sx in STRINGS_X:
        solid((sx - 0.1, SADDLE_Y - 0.6, back - 0.05), (sx + 0.1, SADDLE_Y - 0.4, back), "chrome")
    if model:
        return [shrink(e) for e in ELEMENTS]
    return list(ELEMENTS)


def shrink(e):
    """(8,8,8)을 중심으로 0.8배: 설계 좌표 → 마인크래프트 모델 좌표"""
    s = MODEL_SHRINK
    e = json.loads(json.dumps(e))
    e["from"] = [round(8 + (v - 8) * s, 4) for v in e["from"]]
    e["to"] = [round(8 + (v - 8) * s, 4) for v in e["to"]]
    if "rotation" in e:
        e["rotation"]["origin"] = [round(8 + (v - 8) * s, 4) for v in e["rotation"]["origin"]]
    return e


_D = 0.3 / MODEL_SHRINK
DISPLAY = {
    "gui": {"rotation": [0, 0, -42], "translation": [0.6, 0.8, 0], "scale": [0.33 / MODEL_SHRINK] * 3},
    "fixed": {"rotation": [0, 180, -42], "translation": [0, 0, 0], "scale": [0.36 / MODEL_SHRINK] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.22 / MODEL_SHRINK] * 3},
    "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [_D] * 3},
    "firstperson_righthand": {"rotation": [-20, 10, 62], "translation": [2.0, 2.0, -2.0], "scale": [_D] * 3},
    "firstperson_lefthand": {"rotation": [-20, 10, 62], "translation": [2.0, 2.0, -2.0], "scale": [_D] * 3},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [_D] * 3},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [_D] * 3},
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
        json.dump(data, f, ensure_ascii=False, separators=(",", ":"))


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
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": {"type": "minecraft:model", "model": "soundwave:item/gig_bag"}}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head"],
                       "model": {"type": "minecraft:empty"}}],
            "fallback": {"type": "minecraft:model", "model": "soundwave:item/distortion_guitar"}}}})
    # 긱백 (오른손에 다른 것을 들고 기타를 왼손 칸에 두면 등에 멘다)
    import gen_bag
    gen_bag.paint().save(os.path.join(ROOT, "textures", "item", "gig_bag.png"))
    bag = gen_bag.build_bag()
    check(bag)
    write_json("models/item/gig_bag.json", model({"t": "soundwave:item/gig_bag", "particle": "soundwave:item/gig_bag"},
                                                 bag, {"gui": {"rotation": [0, 0, -42], "scale": [0.3] * 3}}))
    print("gig bag elements", len(bag))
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
