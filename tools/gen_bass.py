"""4현 헤비 베이스 3D 모델과 텍스처 (사용자 사진의 재즈베이스 계열 4현 참고, 상표 글자·로고 없음).

기타와 같은 설계 좌표 (1칸 ≈ 2cm, X 너비(-X 저음 현/줄감개 쪽), Y 길이(+Y 헤드), Z 두께(+Z 앞면)),
기준점(두 픽업 사이 뒷면)도 기타와 같은 (8, -7, 7) 이라 몸에 메는 위치·손 위치를 함께 쓴다.
베이스는 기타보다 훨씬 길다: 스케일 44.5칸(34인치, 기타 33.4칸), 20프렛, 전체 길이 약 63칸(기타 49칸).
마인크래프트 좌표 한계(-16~32)에 넣으려고 (8,8,8)을 중심으로 0.7배 줄여 모델에 쓴다 (MODEL_SHRINK).

- 바디: 오프셋 웨이스트 재즈베이스형(긴 저음 쪽 뿔, 짧은 고음 쪽 뿔, 넓은 하단), 유광 검정 + 둥글린 가장자리
- 톨토이즈(거북등 무늬) 픽가드 + 흰 테두리, 크롬 컨트롤 판(노브 4개 + 출력 잭)
- 싱글코일 J 픽업 2개(줄마다 폴피스 2개), 크롬 브릿지 + 새들 4개, 뒷면 넥 플레이트·배터리 덮개·줄 관통 페룰
- 넥: 메이플 뒷면(너트 쪽이 좁아지는 넥), 로즈우드 지판 + 블록 인레이 + 20프렛, 흰 너트
- 헤드: 메이플 4인라인 헤드, 저음 쪽 가장자리에 늘어선 크롬 줄감개와 바깥으로 튀어나온 클로버 손잡이
출력: models/item/heavy_bass.json, bass_gig_bag.json, textures/item/heavy_bass.png, bass_gig_bag.png, items/heavy_bass.json
사용법: python3 tools/gen_bass.py [미리보기.png]
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import gen_guitar as g

ROOT = g.ROOT
TEX = 256
RNG = np.random.default_rng(44)
MODEL_SHRINK = 0.7
BAG_SHRINK = 0.66

# ---------------------------------------------------------------- 치수 (설계 좌표)

BODY_Z = (7.0, 9.3)
BEVEL = 0.35
BEVEL_FRONT = 9.0
BEVEL_BACK = 7.3
NECK_BACK = 8.2
BOARD_Z = (9.3, 9.75)
FRET_TOP = 9.86
STRING_Z = 9.98
HEAD_Z = (8.6, 9.5)
NUT_Y = 31.5
SADDLE_Y = -13.0
SCALE = NUT_Y - SADDLE_Y
FRETS = [NUT_Y - SCALE * (1 - 2 ** (-n / 12)) for n in range(1, 21)]
BOARD_END = FRETS[-1] - 0.35
NECK_END = 0.45
INLAYS = [3, 5, 7, 9, 12, 15, 17, 19]
STRINGS_X = [7.17, 7.72, 8.28, 8.83]          # E A D G (저음 → 고음)
STRING_HALF = [0.095, 0.08, 0.066, 0.054]


def neck_half(y):
    """넥 반폭: 바디 쪽 1.45칸 → 너트 1.0칸"""
    k = np.clip((y - NECK_END) / (NUT_Y - NECK_END), 0, 1)
    return 1.45 + (1.0 - 1.45) * k


# 바디 윤곽 (반시계 방향): 긴 저음 쪽 뿔(위 끝 y 7.5), 비스듬히 어긋난 허리, 넓은 하단, 짧은 고음 쪽 뿔
BODY = [(2.9, 9.3), (2.3, 8.9), (1.6, 7.9), (1.05, 6.4), (0.7, 4.6), (0.6, 2.6), (0.85, 0.6), (1.4, -1.5),
        (1.85, -3.4), (1.75, -4.6), (1.2, -6.2), (0.3, -8.2), (-0.6, -10.4), (-1.1, -12.6), (-1.2, -14.8),
        (-0.85, -17.0), (0.1, -18.9), (1.7, -20.2), (4.0, -20.95), (7.5, -21.2), (10.8, -21.0), (13.4, -20.3),
        (15.4, -18.9), (16.7, -17.1), (17.25, -15.0), (17.15, -12.8), (16.6, -10.8), (15.6, -9.0), (14.7, -7.5),
        (14.3, -6.2), (14.45, -4.8), (15.15, -3.0), (15.75, -1.2), (15.95, 0.4), (16.05, 2.2), (15.85, 3.9),
        (15.4, 5.0), (14.9, 5.4), (14.4, 5.2), (13.9, 4.5), (13.3, 3.4), (12.6, 2.4), (11.8, 1.8), (11.0, 1.6),
        (10.1, 1.9), (9.6, 2.5), (9.45, 3.0), (6.55, 3.0), (6.2, 3.15), (5.7, 3.6), (5.2, 4.5), (4.7, 5.9),
        (4.25, 7.4), (3.85, 8.6), (3.45, 9.15)]
GUARD = [(9.45, NECK_END), (6.55, NECK_END), (6.55, 2.9), (6.0, 3.05), (5.35, 3.65), (4.75, 4.6), (4.55, 5.8),
         (4.1, 7.0), (3.4, 7.5), (2.7, 6.8), (2.3, 5.2), (2.35, 2.4), (2.6, 0.4), (3.2, -1.8), (3.3, -3.6),
         (3.1, -5.2), (2.7, -6.6), (3.0, -7.8), (4.2, -8.3), (7.0, -8.2), (9.6, -8.3), (10.6, -8.4), (11.4, -8.0),
         (12.4, -7.5), (13.2, -7.0), (13.4, -5.9), (13.7, -4.4), (14.3, -2.8), (14.7, -1.2), (14.9, 0.4),
         (14.8, 2.0), (14.2, 3.0), (13.4, 2.4), (12.6, 1.7), (11.8, 1.2), (10.9, 1.1), (10.0, 1.5), (9.45, 2.1)]
# 크롬 컨트롤 판: 고음 쪽 아래로 비스듬한 길쭉한 판 (A → B), 노브 4개 + 끝에 출력 잭
PLATE_A = (12.7, -9.6)
PLATE_B = (15.1, -15.4)
PLATE_R = 1.05
HEAD = [(7.0, NUT_Y), (6.6, 32.2), (5.9, 33.0), (5.4, 34.0), (5.3, 36.0), (5.4, 39.0), (5.6, 40.4), (6.3, 41.2),
        (7.6, 41.6), (9.2, 41.9), (10.0, 41.7), (10.3, 41.0), (9.9, 39.8), (9.6, 37.5), (9.5, 34.5), (9.3, 32.5),
        (9.0, NUT_Y)]
POST_X = 6.55
POST_Y = [33.4, 35.5, 37.6, 39.7]               # E 가 너트에 가장 가깝고 G 가 끝
TAN = math.tan(math.radians(22.5))
PICKUPS = [-5.6, -10.6]
X_RANGE = (-1.4, 17.45)
Y_RANGE = (-21.4, 9.5)
HORN_BUTTON = (2.9, 9.55, 8.15)
TAIL_BUTTON = (7.5, -21.45, 8.15)


def plate_poly():
    ax, ay = PLATE_A
    bx, by = PLATE_B
    d = np.array([bx - ax, by - ay])
    d /= np.linalg.norm(d)
    n = np.array([d[1], -d[0]])
    pts = []
    base = math.atan2(n[1], n[0])
    for cx, cy, a0 in ((bx, by, base), (ax, ay, base + math.pi)):
        for i in range(10):
            a = a0 + i * math.pi / 9
            pts.append((cx + math.cos(a) * PLATE_R, cy + math.sin(a) * PLATE_R))
    return pts


def plate_point(t):
    return PLATE_A[0] + (PLATE_B[0] - PLATE_A[0]) * t, PLATE_A[1] + (PLATE_B[1] - PLATE_A[1]) * t


def head_left(y):
    pts = HEAD[:8]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        if y0 <= y <= y1:
            return x0 + (x1 - x0) * (y - y0) / (y1 - y0)
    return pts[-1][0]


# ---------------------------------------------------------------- 텍스처 영역 (px)

R_BODY = (0, 0, 120, 190)
R_GUARD = (124, 0, 196, 92)
R_PLATE = (124, 94, 164, 154)
R_NECKPLATE = (168, 94, 196, 120)
R_BATTERY = (168, 122, 196, 152)
R_PICKUP = (124, 158, 188, 170)
R_BRIDGE = (124, 172, 172, 204)
R_BOARD = (200, 0, 224, 256)
R_HEAD = (226, 0, 256, 64)
GUARD_B = (2.0, -8.7, 15.2, 7.8)
PLATE_B_ = (11.4, -16.6, 16.4, -8.4)
HEAD_B = (5.0, NUT_Y - 0.2, 10.6, 42.1)
SWATCH = {}
for i, name in enumerate(("black", "chrome", "maple", "edge", "white", "board", "knob", "headback", "strap_btn",
                          "bevel", "metal", "button", "guard_edge", "gear", "jack", "pole")):
    SWATCH[name] = ((i % 12) * 16, 208 + (i // 12) * 16)


def proj(rect, bounds):
    rx0, ry0, rx1, ry1 = rect
    bx0, by0, bx1, by1 = bounds

    def f(x, y):
        return rx0 + (x - bx0) / (bx1 - bx0) * (rx1 - rx0), ry0 + (by1 - y) / (by1 - by0) * (ry1 - ry0)
    return f


body_uv = proj(R_BODY, (X_RANGE[0], Y_RANGE[0], X_RANGE[1], Y_RANGE[1]))
guard_uv = proj(R_GUARD, GUARD_B)
plate_uv = proj(R_PLATE, PLATE_B_)
head_uv = proj(R_HEAD, HEAD_B)


def board_uv(xn, y):
    """xn: 지판 너비 안의 비율(0 저음 쪽 ~ 1 고음 쪽)"""
    return R_BOARD[0] + xn * (R_BOARD[2] - R_BOARD[0]), R_BOARD[1] + (NUT_Y - y) / (NUT_Y - BOARD_END) * (
        R_BOARD[3] - R_BOARD[1])


def poly_mask(rect, f, poly):
    x0, y0, x1, y1 = rect
    m = Image.new("L", (x1 - x0, y1 - y0), 0)
    ImageDraw.Draw(m).polygon([(u - x0, v - y0) for u, v in (f(x, y) for x, y in poly)], fill=255)
    return np.asarray(m, dtype=np.float32) / 255


def paint():
    img = np.zeros((TEX, TEX, 4), dtype=np.float32)

    def put(rect, rgb):
        x0, y0, x1, y1 = rect
        img[y0:y1, x0:x1, :3] = np.clip(rgb, 0, 255)
        img[y0:y1, x0:x1, 3] = 255

    # 유광 검정 바디: 깊은 검정 + 길게 흐르는 반사광 띠 + 가장자리 하이라이트
    x0, y0, x1, y1 = R_BODY
    h, w = y1 - y0, x1 - x0
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    shine = np.exp(-((xx * 0.55 + yy * 0.42 - w * 0.62) / 5.5) ** 2) * 0.9
    shine += np.exp(-((xx * 0.5 + yy * 0.45 - w * 1.18) / 3.0) ** 2) * 0.5
    shine *= np.clip(1.0 - np.abs(yy - h * 0.55) / (h * 0.55), 0, 1)
    mask = poly_mask(R_BODY, body_uv, BODY)
    blur = np.asarray(Image.fromarray((mask * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(2.5)),
                      dtype=np.float32) / 255
    rim = np.clip(1 - np.abs(blur - 0.62) / 0.25, 0, 1) * 0.35
    level = 13 + shine * 46 + rim * 40 + RNG.normal(0, 0.8, (h, w))
    put(R_BODY, np.stack([level, level, level * 1.08], -1))

    # 톨토이즈 픽가드: 붉은 갈색 바탕 + 주황·검정 얼룩, 흰 테두리, 나사
    x0, y0, x1, y1 = R_GUARD
    h, w = y1 - y0, x1 - x0
    n1 = np.asarray(Image.fromarray((RNG.random((h // 3 + 1, w // 3 + 1)) * 255).astype(np.uint8)).resize(
        (w, h), Image.BICUBIC).filter(ImageFilter.GaussianBlur(1.2)), dtype=np.float32) / 255
    n2 = np.asarray(Image.fromarray((RNG.random((h // 2 + 1, w // 2 + 1)) * 255).astype(np.uint8)).resize(
        (w, h), Image.BICUBIC), dtype=np.float32) / 255
    base = np.array([96, 26, 12], np.float32)
    orange = np.array([186, 72, 22], np.float32)
    dark = np.array([34, 8, 5], np.float32)
    k_or = np.clip((n1 - 0.58) * 4, 0, 1)[..., None]
    k_dk = np.clip((0.4 - n2) * 4, 0, 1)[..., None]
    tort = base * (1 - k_or) + orange * k_or
    tort = tort * (1 - k_dk * 0.85) + dark * k_dk * 0.85
    put(R_GUARD, tort)
    gm = poly_mask(R_GUARD, guard_uv, GUARD)
    inner = np.asarray(Image.fromarray((gm * 255).astype(np.uint8)).filter(ImageFilter.MinFilter(3)),
                       dtype=np.float32) / 255
    border = np.clip(gm - inner, 0, 1)[..., None]
    region = img[y0:y1, x0:x1, :3]
    img[y0:y1, x0:x1, :3] = region * (1 - border) + np.array([228, 224, 214]) * border

    # 크롬 판들
    for rect in (R_PLATE, R_NECKPLATE, R_BRIDGE):
        x0, y0, x1, y1 = rect
        h, w = y1 - y0, x1 - x0
        grad = 170 + np.linspace(-26, 30, w)[None, :] + RNG.normal(0, 3, (h, w))
        put(rect, np.stack([grad, grad, grad * 1.04], -1))
    # 배터리 덮개 (검은 플라스틱), 픽업 덮개
    put(R_BATTERY, np.full((R_BATTERY[3] - R_BATTERY[1], R_BATTERY[2] - R_BATTERY[0], 3), 22.0))
    put(R_PICKUP, np.full((R_PICKUP[3] - R_PICKUP[1], R_PICKUP[2] - R_PICKUP[0], 3), 34.0))

    # 로즈우드 지판
    x0, y0, x1, y1 = R_BOARD
    h, w = y1 - y0, x1 - x0
    streak = RNG.normal(0, 1, (1, w)) * 4 + np.sin(np.arange(h)[:, None] * 0.27) * 1.6
    wood = np.array([50, 31, 24], np.float32)
    put(R_BOARD, wood + streak[..., None] + RNG.normal(0, 3, (h, w, 1)))

    # 메이플 헤드 앞면: 밝은 메이플 결
    x0, y0, x1, y1 = R_HEAD
    h, w = y1 - y0, x1 - x0
    grain = np.sin(np.arange(w)[None, :] * 1.3 + np.sin(np.arange(h)[:, None] * 0.2) * 2.0) * 6
    put(R_HEAD, np.array([214, 172, 112], np.float32) + grain[..., None] + RNG.normal(0, 2.5, (h, w, 1)))

    def swatch_fill(name, rgb, noise):
        x, y = SWATCH[name]
        put((x, y, x + 16, y + 16), np.array(rgb, np.float32) + RNG.normal(0, noise, (16, 16, 1)))

    swatch_fill("black", (30, 30, 33), 1.5)
    swatch_fill("chrome", (200, 202, 210), 6)
    swatch_fill("maple", (206, 164, 104), 4)
    swatch_fill("edge", (20, 20, 23), 2)
    swatch_fill("white", (236, 232, 220), 2)
    swatch_fill("board", (44, 28, 22), 3)
    swatch_fill("knob", (24, 24, 26), 2)
    swatch_fill("headback", (198, 156, 98), 4)
    swatch_fill("strap_btn", (192, 194, 202), 5)
    swatch_fill("bevel", (52, 52, 58), 2)
    swatch_fill("metal", (150, 152, 160), 5)
    swatch_fill("button", (214, 216, 224), 5)
    swatch_fill("guard_edge", (226, 222, 212), 2)
    swatch_fill("gear", (178, 180, 188), 6)
    swatch_fill("jack", (140, 142, 150), 4)
    swatch_fill("pole", (120, 120, 126), 3)

    pil = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(pil)
    # 픽가드 나사
    for x, y in ((3.0, 5.0), (2.85, 1.0), (3.6, -3.0), (3.4, -7.3), (7.0, -7.75), (10.4, -7.9), (13.0, -6.3),
                 (14.2, -2.0), (14.3, 1.6), (11.2, 1.6), (5.2, 3.9)):
        u, v = guard_uv(x, y)
        d.rectangle([u - 1, v - 1, u, v], fill=(196, 196, 202, 255))
    # 컨트롤 판: 테두리 + 나사 + 노브 구멍 자리
    d.polygon([plate_uv(x, y) for x, y in plate_poly()], outline=(96, 96, 104, 255))
    for t in (0.0, 1.0):
        x, y = plate_point(t)
        u, v = plate_uv(x, y)
        d.rectangle([u - 1, v - 1, u, v], fill=(84, 84, 90, 255))
    # 넥 플레이트 나사 4개, 브릿지 나사·홈
    x0, y0, x1, y1 = R_NECKPLATE
    for u, v in ((x0 + 4, y0 + 4), (x1 - 5, y0 + 4), (x0 + 4, y1 - 5), (x1 - 5, y1 - 5)):
        d.ellipse([u - 2, v - 2, u + 2, v + 2], fill=(110, 110, 118, 255), outline=(70, 70, 76, 255))
    d.rectangle([x0, y0, x1 - 1, y1 - 1], outline=(120, 120, 128, 255))
    x0, y0, x1, y1 = R_BRIDGE
    for u in (x0 + 4, x0 + 17, x0 + 30, x1 - 5):
        d.rectangle([u - 1, y1 - 7, u + 1, y1 - 5], fill=(90, 90, 98, 255))
    d.rectangle([x0, y0, x1 - 1, y1 - 1], outline=(130, 130, 138, 255))
    # 배터리 덮개 테두리와 걸쇠
    x0, y0, x1, y1 = R_BATTERY
    d.rectangle([x0 + 1, y0 + 1, x1 - 2, y1 - 2], outline=(44, 44, 48, 255))
    d.rectangle([x0 + 10, y0 + 3, x1 - 11, y0 + 5], fill=(120, 30, 30, 255))
    # 픽업 폴피스: 줄마다 두 개
    x0, y0, x1, y1 = R_PICKUP
    for sx in STRINGS_X:
        for dx in (-0.13, 0.13):
            u = x0 + (sx + dx - 5.6) / 4.8 * (x1 - x0)
            d.rectangle([u - 1, y0 + 5, u, y0 + 6], fill=(132, 132, 138, 255))
    d.rectangle([x0, y0, x1 - 1, y1 - 1], outline=(58, 58, 62, 255))
    # 지판: 블록 인레이 + 프렛선
    prev = NUT_Y
    for n, fy in enumerate(FRETS, 1):
        if n in INLAYS:
            gap = prev - fy
            _, v0 = board_uv(0, prev - gap * 0.22)
            _, v1 = board_uv(0, fy + gap * 0.22)
            u0, _ = board_uv(0.16, 0)
            u1, _ = board_uv(0.84, 0)
            d.rectangle([u0, v0, u1, v1], fill=(234, 234, 226, 255), outline=(206, 210, 206, 255))
        prev = fy
    for fy in FRETS:
        _, v = board_uv(0, fy)
        d.line([(R_BOARD[0], v), (R_BOARD[2] - 1, v)], fill=(214, 214, 220, 255))
    # 헤드 앞면 테두리 (살짝 어두운 가장자리)
    d.polygon([head_uv(x, y) for x, y in HEAD], outline=(176, 136, 84, 255))
    return pil


# ---------------------------------------------------------------- 모델 조립

ELEMENTS = []
RES = 40
MX0, MY1 = -3.0, 44.0          # 윤곽 마스크의 왼쪽, 위


def px_uv(u0, v0, u1, v1):
    return [round(u0 / 16, 4), round(v0 / 16, 4), round(u1 / 16, 4), round(v1 / 16, 4)]


def swatch(name):
    x, y = SWATCH[name]
    return px_uv(x + 2, y + 2, x + 14, y + 14)


def box(frm, to, faces, rotation=None):
    el = {"from": [round(v, 4) for v in frm], "to": [round(v, 4) for v in to], "faces": {}}
    for face, uv in faces.items():
        el["faces"][face] = {"uv": uv, "texture": "#t"}
    if rotation:
        el["rotation"] = rotation
    ELEMENTS.append(el)
    return el


def solid(frm, to, name, rotation=None, skip=()):
    uv = swatch(name)
    return box(frm, to, {f: uv for f in ("north", "south", "east", "west", "up", "down") if f not in skip}, rotation)


def mask_of(poly, inset=0.0):
    w, h = int(23 * RES), int(68 * RES)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).polygon([((x - MX0) * RES, (MY1 - y) * RES) for x, y in poly], fill=255)
    if inset > 0:
        m = m.filter(ImageFilter.MinFilter(int(inset * RES) * 2 + 1))
    return np.asarray(m) > 127


def rows_of(mask, y0, y1, step):
    rows = []
    y = y0
    while y < y1 - 1e-6:
        r = int((MY1 - (y + step / 2)) * RES)
        if 0 <= r < mask.shape[0]:
            diff = np.diff(np.concatenate([[0], mask[r].astype(np.int8), [0]]))
            for a, b in zip(np.where(diff == 1)[0], np.where(diff == -1)[0]):
                xa, xb = a / RES + MX0, b / RES + MX0
                if xb - xa > 0.08:
                    rows.append((y, min(y + step, y1), xa, xb))
        y += step
    return rows


def flat(rows, z0, z1, uvf, side, front=True, back=False):
    for (ya, yb, xa, xb) in rows:
        faces = {"east": side, "west": side, "up": side, "down": side}
        u0, v1 = uvf(xa, ya)
        u1, v0 = uvf(xb, yb)
        if front:
            faces["south"] = px_uv(u0, v0, u1, v1)
        if back:
            faces["north"] = px_uv(u1, v0, u0, v1)
        box((xa, ya, z0), (xb, yb, z1), faces)


def build_bass(model=True):
    ELEMENTS.clear()
    step = 0.3
    # 바디: 가운데 몸통 + 한 단 들어간 앞·뒤 판 = 둥글린 가장자리
    full = mask_of(BODY)
    inner = mask_of(BODY, BEVEL)
    flat(rows_of(full, Y_RANGE[0], Y_RANGE[1], step), BEVEL_BACK, BEVEL_FRONT, body_uv, swatch("edge"), True, True)
    flat(rows_of(inner, Y_RANGE[0], Y_RANGE[1], step), BEVEL_FRONT, BODY_Z[1], body_uv, swatch("bevel"), True, False)
    flat(rows_of(inner, Y_RANGE[0], Y_RANGE[1], step), BODY_Z[0], BEVEL_BACK, body_uv, swatch("bevel"), False, True)
    top = BODY_Z[1]
    # 픽가드 (톨토이즈) 와 크롬 컨트롤 판
    flat(rows_of(mask_of(GUARD), GUARD_B[1], GUARD_B[3], 0.25), top, top + 0.09, guard_uv, swatch("guard_edge"))
    flat(rows_of(mask_of(plate_poly()), PLATE_B_[1], PLATE_B_[3], 0.25), top, top + 0.07, plate_uv, swatch("chrome"))
    # 노브 4개 (둥근 원통 느낌) + 출력 잭
    for i, t in enumerate((0.1, 0.33, 0.56, 0.79)):
        kx, ky = plate_point(t)
        r = 0.5 if i < 2 else 0.42
        hgt = 0.62 if i < 2 else 0.5
        for rot in (None, 45, 22.5, -22.5):
            solid((kx - r, ky - r, top + 0.07), (kx + r, ky + r, top + 0.07 + hgt), "knob",
                  {"origin": [kx, ky, top], "axis": "z", "angle": rot} if rot else None)
        solid((kx - r * 0.7, ky - r * 0.7, top + 0.07 + hgt), (kx + r * 0.7, ky + r * 0.7, top + 0.12 + hgt), "chrome")
    jx, jy = plate_point(1.0)
    solid((jx - 0.32, jy - 0.32, top + 0.07), (jx + 0.32, jy + 0.32, top + 0.2), "jack")
    solid((jx - 0.32, jy - 0.32, top + 0.07), (jx + 0.32, jy + 0.32, top + 0.2), "jack",
          {"origin": [jx, jy, top], "axis": "z", "angle": 45})
    solid((jx - 0.14, jy - 0.14, top + 0.2), (jx + 0.14, jy + 0.14, top + 0.24), "black")

    # 넥: 바디 쪽이 넓고 너트 쪽이 좁다 (조각마다 폭을 줄인다). 메이플 뒷면 + 로즈우드 지판
    edges = list(np.linspace(NECK_END, NUT_Y, 9))
    bside = swatch("board")
    for ya, yb in zip(edges, edges[1:]):
        hw = neck_half((ya + yb) / 2)
        solid((8 - hw + 0.08, ya, NECK_BACK), (8 + hw - 0.08, yb, BOARD_Z[0]), "maple", skip=("south",))
        solid((8 - hw + 0.42, ya, NECK_BACK - 0.36), (8 + hw - 0.42, yb, NECK_BACK), "maple", skip=("south",))
        if yb > BOARD_END:
            y0 = max(ya, BOARD_END)
            u0, v1 = board_uv(0, y0)
            u1, v0 = board_uv(1, yb)
            box((8 - hw, y0, BOARD_Z[0]), (8 + hw, yb, BOARD_Z[1]),
                {"south": px_uv(u0, v0, u1, v1), "east": bside, "west": bside, "up": bside, "down": bside})
    for fy in FRETS:
        hw = neck_half(fy)
        solid((8 - hw + 0.03, fy - 0.07, BOARD_Z[1]), (8 + hw - 0.03, fy + 0.07, FRET_TOP), "chrome", skip=("north",))
    solid((8 - 1.0, NUT_Y - 0.05, BOARD_Z[0]), (8 + 1.0, NUT_Y + 0.35, STRING_Z + 0.02), "white")
    # 너트 뒤 넥이 헤드 두께로 얇아지는 곳
    solid((7.2, NUT_Y - 1.2, 8.0), (8.8, NUT_Y + 0.9, HEAD_Z[0] + 0.1), "maple")

    # 헤드: 메이플 4인라인
    maple = swatch("headback")
    for (ya, yb, xa, xb) in rows_of(mask_of(HEAD), NUT_Y + 0.35, 42.0, 0.2):
        u0, v1 = head_uv(xa, ya)
        u1, v0 = head_uv(xb, yb)
        box((xa, ya, HEAD_Z[0]), (xb, yb, HEAD_Z[1]),
            {"south": px_uv(u0, v0, u1, v1), "north": maple, "east": maple, "west": maple, "up": maple, "down": maple})
    # 줄감개: 앞면 부싱·기둥, 뒤의 큰 크롬 기어 상자, 가장자리 밖으로 뻗은 축과 클로버 손잡이
    hz0, hz1 = HEAD_Z
    for py in POST_Y:
        px = POST_X
        solid((px - 0.3, py - 0.3, hz1), (px + 0.3, py + 0.3, hz1 + 0.1), "chrome")
        solid((px - 0.3, py - 0.3, hz1), (px + 0.3, py + 0.3, hz1 + 0.1), "chrome",
              {"origin": [px, py, hz1], "axis": "z", "angle": 45})
        solid((px - 0.16, py - 0.16, hz1), (px + 0.16, py + 0.16, hz1 + 0.7), "chrome")
        solid((px - 0.22, py - 0.22, hz1 + 0.62), (px + 0.22, py + 0.22, hz1 + 0.72), "metal")
        edge = head_left(py)
        solid((px - 0.75, py - 0.6, hz0 - 0.55), (px + 0.55, py + 0.6, hz0), "gear")             # 기어 상자
        solid((px - 0.45, py - 0.3, hz0 - 0.62), (px + 0.25, py + 0.3, hz0 - 0.55), "metal")
        solid((edge - 0.55, py - 0.12, hz0 - 0.4), (px - 0.75, py + 0.12, hz0 - 0.16), "chrome")  # 축
        kz0, kz1 = hz0 - 0.42, hz0 - 0.14
        kx = edge - 0.55
        solid((kx - 0.45, py - 0.16, kz0 + 0.03), (kx, py + 0.16, kz1 - 0.03), "button")          # 목
        solid((kx - 2.3, py - 0.58, kz0), (kx - 0.45, py + 0.58, kz1), "button")                 # 클로버
        solid((kx - 2.05, py - 0.86, kz0), (kx - 0.75, py + 0.86, kz1), "button")
        c = kx - 1.4
        solid((c - 0.62, py - 0.62, kz0 + 0.02), (c + 0.62, py + 0.62, kz1 - 0.02), "button",
              {"origin": [c, py, kz0], "axis": "z", "angle": 45})
    # 줄: 브릿지에서 너트까지 곧게, 헤드 위에서는 22.5도로 꺾여 줄감개로
    head_z = hz1 + 0.28
    for i, sx in enumerate(STRINGS_X):
        th = STRING_HALF[i]
        solid((sx - th, SADDLE_Y - 1.6, STRING_Z), (sx + th, NUT_Y + 0.1, STRING_Z + th * 2), "chrome", skip=("north",))
        dx = sx - POST_X
        dy = dx / TAN
        py = POST_Y[i]
        y_turn = py - dy
        solid((sx - th, NUT_Y + 0.1, head_z), (sx + th, y_turn, head_z + th * 2), "chrome", skip=("north",))
        length = math.hypot(dx, dy)
        mx, my = (sx + POST_X) / 2, (y_turn + py) / 2
        solid((mx - th, my - length / 2, head_z), (mx + th, my + length / 2, head_z + th * 2), "chrome",
              {"origin": [mx, my, head_z], "axis": "z", "angle": 22.5}, skip=("north",))
    # J 픽업 2개: 검은 덮개 + 양 끝 고정 귀
    blk = swatch("black")
    for py in PICKUPS:
        box((5.6, py - 0.5, top), (10.4, py + 0.5, top + 0.48),
            {"south": px_uv(*R_PICKUP), "east": blk, "west": blk, "up": blk, "down": blk})
        for ex in ((5.15, 5.6), (10.4, 10.85)):
            solid((ex[0], py - 0.22, top), (ex[1], py + 0.22, top + 0.16), "black")
            solid(((ex[0] + ex[1]) / 2 - 0.08, py - 0.08, top + 0.16), ((ex[0] + ex[1]) / 2 + 0.08, py + 0.08,
                                                                          top + 0.2), "chrome")
    # 브릿지: 크롬 바닥판 + 뒤 벽 + 새들 4개 + 조절 나사
    chrome = swatch("chrome")
    box((6.1, -15.0, top), (9.9, -12.3, top + 0.12),
        {"south": px_uv(*R_BRIDGE), "east": chrome, "west": chrome, "up": chrome, "down": chrome})
    solid((6.1, -15.0, top), (9.9, -14.6, top + 0.62), "chrome")
    for i, sx in enumerate(STRINGS_X):
        solid((sx - 0.24, -13.6, top + 0.12), (sx + 0.24, -12.6, STRING_Z - 0.01), "metal")
        solid((sx - 0.05, -14.6, top + 0.3), (sx + 0.05, -13.6, top + 0.4), "chrome")
        solid((sx - 0.2, -13.35, STRING_Z - 0.02), (sx + 0.2, -13.15, STRING_Z + 0.04), "chrome")
    # 스트랩 버튼: 저음 쪽 뿔 끝, 바디 아래 끝
    hx, hy, _ = HORN_BUTTON
    solid((hx - 0.2, hy - 0.35, 7.9), (hx + 0.2, hy, 8.4), "strap_btn")
    solid((hx - 0.3, hy, 7.8), (hx + 0.3, hy + 0.15, 8.5), "strap_btn")
    tx, ty, _ = TAIL_BUTTON
    solid((tx - 0.2, -21.45, 7.9), (tx + 0.2, -21.15, 8.4), "strap_btn")
    solid((tx - 0.3, -21.6, 7.8), (tx + 0.3, -21.45, 8.5), "strap_btn")
    # 뒷면: 넥 플레이트, 배터리 덮개, 줄 관통 페룰 4개
    back = BODY_Z[0]
    box((6.75, -0.2, back - 0.06), (9.25, 2.6, back),
        {"north": px_uv(*R_NECKPLATE), "east": chrome, "west": chrome, "up": chrome, "down": chrome})
    box((9.4, -11.6, back - 0.06), (12.4, -8.4, back),
        {"north": px_uv(*R_BATTERY), "east": blk, "west": blk, "up": blk, "down": blk})
    for sx in STRINGS_X:
        solid((sx - 0.17, -14.95, back - 0.06), (sx + 0.17, -14.61, back), "chrome")
    els = list(ELEMENTS)
    return [shrink(e, MODEL_SHRINK) for e in els] if model else els


def shrink(e, s):
    e = json.loads(json.dumps(e))
    e["from"] = [round(8 + (v - 8) * s, 4) for v in e["from"]]
    e["to"] = [round(8 + (v - 8) * s, 4) for v in e["to"]]
    if "rotation" in e:
        e["rotation"]["origin"] = [round(8 + (v - 8) * s, 4) for v in e["rotation"]["origin"]]
    return e


_D = 0.3 / MODEL_SHRINK
DISPLAY = {
    "gui": {"rotation": [0, 0, -42], "translation": [-0.1, -0.4, 0], "scale": [0.28 / MODEL_SHRINK] * 3},
    "fixed": {"rotation": [0, 180, -42], "translation": [0, -0.6, 0], "scale": [0.28 / MODEL_SHRINK] * 3},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.2 / MODEL_SHRINK] * 3},
    "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [_D] * 3},
    "firstperson_righthand": {"rotation": [-20, 10, 62], "translation": [2.0, 2.0, -2.0], "scale": [_D] * 3},
    "firstperson_lefthand": {"rotation": [-20, 10, 62], "translation": [2.0, 2.0, -2.0], "scale": [_D] * 3},
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [_D] * 3},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [_D] * 3},
}


# ---------------------------------------------------------------- 베이스 긱백: 기타 긱백을 베이스 크기로 늘린다

BAG_BOTTOM = -23.0
BAG_TOP = 44.0
BAG_ANCHOR = (8.0, BAG_BOTTOM, 5.6)


def bag_y(y):
    """기타 긱백의 y → 베이스 긱백의 y: 몸통(-19.5~4.4)은 조금, 넥(4.4~33.5)은 많이 늘린다"""
    if y <= 4.4:
        return BAG_BOTTOM + (y + 19.5) * (6.8 - BAG_BOTTOM) / (4.4 + 19.5)
    return 6.8 + (y - 4.4) * (BAG_TOP - 6.8) / (33.5 - 4.4)


def build_bag(model=True):
    import gen_bag
    els = gen_bag.build_bag(model=False)
    out = []
    for e in els:
        e = json.loads(json.dumps(e))
        for key in ("from", "to"):
            x, y, z = e[key]
            e[key] = [round(8 + (x - 8) * 1.15, 4), round(bag_y(y), 4), z]
        out.append(e)
    return [shrink(e, BAG_SHRINK) for e in out] if model else out


# ---------------------------------------------------------------- 출력

def main():
    tex = paint()
    tex.save(os.path.join(ROOT, "textures", "item", "heavy_bass.png"))
    bass = build_bass()
    g.check(bass)
    t = {"t": "soundwave:item/heavy_bass", "particle": "soundwave:item/heavy_bass"}
    g.write_json("models/item/heavy_bass.json", g.model(t, bass, DISPLAY))
    import gen_bag
    gen_bag.paint().save(os.path.join(ROOT, "textures", "item", "bass_gig_bag.png"))
    bag = build_bag()
    g.check(bag)
    g.write_json("models/item/bass_gig_bag.json",
                 g.model({"t": "soundwave:item/bass_gig_bag", "particle": "soundwave:item/bass_gig_bag"}, bag,
                         {"gui": {"rotation": [0, 0, -42], "scale": [0.26] * 3}}))
    g.write_json("items/heavy_bass.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0,
        "entries": [{"threshold": 1, "model": {"type": "minecraft:model", "model": "soundwave:item/bass_gig_bag"}}],
        "fallback": {
            "type": "minecraft:select", "property": "minecraft:display_context",
            "cases": [{"when": ["thirdperson_righthand", "thirdperson_lefthand", "head"],
                       "model": {"type": "minecraft:empty"}}],
            "fallback": {"type": "minecraft:model", "model": "soundwave:item/heavy_bass"}}}})
    print("bass elements", len(bass), "bag", len(bag))
    if len(sys.argv) > 1:
        import preview
        quads = preview.element_quads(bass, tex)
        views = [np.eye(3), preview.rot_matrix("y", 180), preview.rot_matrix("y", -90),
                 preview.rot_matrix("x", 15) @ preview.rot_matrix("y", -35)]
        tiles = [preview.render(quads, v, size=(320, 900), scale=15, center=(8, 9.75, 8)) for v in views]
        out = Image.new("RGB", (320 * 4, 900))
        for i, tile in enumerate(tiles):
            out.paste(tile, (320 * i, 0))
        out.save(sys.argv[1])


if __name__ == "__main__":
    main()
