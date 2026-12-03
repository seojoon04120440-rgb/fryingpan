"""기타 긱백 3D 모델 (사용자 사진 참고: 검은 나일론 패딩 긱백, 상표 패치는 글자 없이).

- 기타 모양을 둥글게 감싼 몸통 + 긴 넥 부분, 가장자리 파이핑과 둥글린 모서리
- 앞면: 겹친 지퍼 주머니 2개(큰 주머니 위에 앞 주머니), 넥 부분의 길쭉한 주머니, 지퍼 손잡이 고무 탭,
  어깨 높이를 가로지르는 웨빙 띠, 아래쪽 인조가죽 바닥, 글자 없는 작은 패치
- 저음 쪽 옆면의 패딩 손잡이. 등에 메는 어깨끈은 Java(GuitarFeatureRenderer)에서 몸을 따라 그린다.

설계 좌표(기타와 같은 축, +Z 가 앞면)로 만든 뒤 기타처럼 0.8배 줄인다.
"""
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

import gen_guitar as g

TEX = 256
RNG = np.random.default_rng(11)

BOTTOM = -19.5
TOP = 33.5
X_RANGE = (-1.0, 17.0)
BACK_ANCHOR = (8.0, BOTTOM, 5.6)   # 등에 닿는 아래쪽 가운데 (Java GuitarPose.BAG_ANCHOR)

_LEFT = [(8.0, -19.5), (3.0, -19.4), (1.0, -18.6), (-0.3, -17.0), (-0.7, -14.5), (-0.7, -8.0), (-0.4, -3.0),
         (0.3, -0.5), (1.6, 1.5), (3.3, 3.0), (4.6, 4.4), (4.75, 8.0), (4.8, 29.5), (5.15, 31.6), (6.0, 32.9),
         (7.0, 33.4), (8.0, 33.5)]
OUTLINE = _LEFT + [(16.0 - x, y) for x, y in reversed(_LEFT[1:-1])]


def thickness(y):
    """(뒤, 앞) z: 몸통은 두껍고(4.8칸) 넥 부분은 얇다(3.4칸)"""
    k = np.clip((y - 1.0) / 4.0, 0.0, 1.0)
    return 5.6 + 0.7 * k, 10.4 - 0.7 * k


def rounded_rect(x0, y0, x1, y1, r, top_r=None):
    """모서리가 둥근 사각형 (윗모서리 반지름은 따로 줄 수 있다)"""
    import math
    tr = top_r or r
    pts = []
    for cx, cy, start, rr in ((x1 - tr, y1 - tr, 0, tr), (x0 + tr, y1 - tr, 90, tr),
                              (x0 + r, y0 + r, 180, r), (x1 - r, y0 + r, 270, r)):
        for i in range(7):
            a = math.radians(start + i * 15)
            pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    return pts


POCKET_A = rounded_rect(2.6, -16.2, 13.4, 0.8, 1.2)
POCKET_B = rounded_rect(3.0, -15.8, 13.0, -5.4, 1.0)
NECK_POCKET = rounded_rect(5.5, 13.5, 10.5, 29.2, 0.8, 2.4)

# 텍스처 영역
R_FRONT = (0, 0, 96, 256)
R_PA = (96, 0, 160, 112)
R_PB = (160, 0, 224, 72)
R_NP = (96, 112, 128, 208)
SW = {"fabric": (224, 0), "piping": (240, 0), "zip": (224, 16), "rubber": (240, 16), "leather": (224, 32),
      "pad": (240, 32), "metal": (224, 48)}


def proj(rect, bounds):
    """설계 (x, y) → 텍스처 픽셀: bounds = (x0, y0, x1, y1)"""
    rx0, ry0, rx1, ry1 = rect
    bx0, by0, bx1, by1 = bounds

    def f(x, y):
        return rx0 + (x - bx0) / (bx1 - bx0) * (rx1 - rx0), ry0 + (by1 - y) / (by1 - by0) * (ry1 - ry0)
    return f


FRONT_B = (X_RANGE[0], BOTTOM - 0.1, X_RANGE[1], TOP + 0.1)
PA_B = (2.6, -16.2, 13.4, 0.8)
PB_B = (3.0, -15.8, 13.0, -5.4)
NP_B = (5.5, 13.5, 10.5, 29.2)


def fabric(w, h, base=40, twill=True):
    a = np.full((h, w), float(base)) + RNG.normal(0, 1.6, (h, w))
    if twill:
        yy, xx = np.mgrid[0:h, 0:w]
        a += ((xx + yy) % 3 == 0) * 2.5
    return a


def paint():
    img = np.zeros((TEX, TEX, 4), dtype=np.float32)

    def put(rect, gray, tint=(1.0, 1.0, 1.06)):
        x0, y0, x1, y1 = rect
        for c in range(3):
            img[y0:y1, x0:x1, c] = gray * tint[c]
        img[y0:y1, x0:x1, 3] = 255

    for rect in (R_FRONT, R_PA, R_PB, R_NP):
        x0, y0, x1, y1 = rect
        put(rect, fabric(x1 - x0, y1 - y0))
    pil = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA")
    d = ImageDraw.Draw(pil)
    f = proj(R_FRONT, FRONT_B)
    # 파이핑 (가장자리 안쪽 선)
    d.polygon([f(x, y) for x, y in OUTLINE], outline=(12, 12, 13, 255))
    # 인조가죽 바닥
    for yy in np.arange(BOTTOM, -16.7, 0.2):
        d.line([f(X_RANGE[0], yy), f(X_RANGE[1], yy)], fill=(26, 26, 29, 255))
    d.line([f(X_RANGE[0], -16.7), f(X_RANGE[1], -16.7)], fill=(40, 40, 44, 255))
    # 어깨를 가로지르는 웨빙 띠
    for yy in np.arange(0.6, 1.8, 0.2):
        d.line([f(X_RANGE[0], yy), f(X_RANGE[1], yy)], fill=(30, 30, 33, 255))
    d.line([f(X_RANGE[0], 1.8), f(X_RANGE[1], 1.8)], fill=(40, 40, 44, 255))
    d.line([f(X_RANGE[0], 0.55), f(X_RANGE[1], 0.55)], fill=(40, 40, 44, 255))
    # 주머니 A: 윗변 지퍼 + 파이핑
    fa = proj(R_PA, PA_B)
    d.polygon([fa(x, y) for x, y in POCKET_A], outline=(10, 10, 11, 255))
    d.line([fa(3.0, -0.2), fa(13.0, -0.2)], fill=(8, 8, 9, 255), width=2)
    # 주머니 B: 윗변 지퍼 두 줄(겹친 지퍼) + 작은 패치
    fb = proj(R_PB, PB_B)
    d.polygon([fb(x, y) for x, y in POCKET_B], outline=(10, 10, 11, 255))
    d.line([fb(3.4, -6.3), fb(12.6, -6.3)], fill=(8, 8, 9, 255), width=2)
    d.line([fb(3.6, -7.4), fb(12.4, -7.4)], fill=(8, 8, 9, 255), width=1)
    d.rectangle([fb(10.3, -13.6), fb(12.0, -15.0)], fill=(14, 14, 15, 255), outline=(150, 150, 150, 255))
    # 넥 주머니
    fn = proj(R_NP, NP_B)
    d.polygon([fn(x, y) for x, y in NECK_POCKET], outline=(10, 10, 11, 255))
    d.line([fn(5.9, 27.4), fn(10.0, 28.2)], fill=(8, 8, 9, 255), width=2)
    img = np.asarray(pil, dtype=np.float32).copy()
    put((224, 0, 240, 16), fabric(16, 16))                      # fabric
    put((240, 0, 256, 16), fabric(16, 16, 20, False))           # piping
    put((224, 16, 240, 32), fabric(16, 16, 9, False))           # zip
    put((240, 16, 256, 32), fabric(16, 16, 30, False), (1, 1, 1.02))  # rubber
    put((224, 32, 240, 48), fabric(16, 16, 26, False) + np.linspace(0, 10, 16)[None, :])  # leather
    put((240, 32, 256, 48), fabric(16, 16, 34))                 # pad
    put((224, 48, 240, 64), fabric(16, 16, 120, False), (1, 1, 1.05))  # metal snap
    return Image.fromarray(np.clip(img, 0, 255).astype(np.uint8), "RGBA")


def sw(name):
    x, y = SW[name]
    return g.px_uv(x + 2, y + 2, x + 14, y + 14)


def mask(poly, inset=0.0):
    res = g.RES
    w = int((X_RANGE[1] - X_RANGE[0] + 2) * res)
    h = int((TOP - BOTTOM + 4) * res)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).polygon([((x - X_RANGE[0] + 1) * res, (TOP + 2 - y) * res) for x, y in poly], fill=255)
    if inset > 0:
        k = int(inset * res) * 2 + 1
        m = m.filter(ImageFilter.MinFilter(k))
    return np.asarray(m) > 127


def rows(m, y0, y1, step):
    res = g.RES
    out = []
    y = y0
    while y < y1 - 1e-6:
        r = int((TOP + 2 - (y + step / 2)) * res)
        if 0 <= r < m.shape[0]:
            diff = np.diff(np.concatenate([[0], m[r].astype(np.int8), [0]]))
            for a, b in zip(np.where(diff == 1)[0], np.where(diff == -1)[0]):
                xa, xb = a / res + X_RANGE[0] - 1, b / res + X_RANGE[0] - 1
                if xb - xa > 0.08:
                    out.append((y, min(y + step, y1), xa, xb))
        y += step
    return out


def build_bag(model=True):
    g.ELEMENTS.clear()
    step = 0.4
    edge = sw("piping")
    pad = sw("fabric")
    f = proj(R_FRONT, FRONT_B)
    full = mask(OUTLINE)
    inner = mask(OUTLINE, 0.45)

    def face(fn, xa, ya, xb, yb, flip=False):
        u0, v1 = fn(xa, ya)
        u1, v0 = fn(xb, yb)
        return g.px_uv(u1, v0, u0, v1) if flip else g.px_uv(u0, v0, u1, v1)

    for (ya, yb, xa, xb) in rows(full, BOTTOM, TOP, step):
        back, front = thickness((ya + yb) / 2)
        g.box((xa, ya, back + 0.4), (xb, yb, front - 0.4),
              {"east": edge, "west": edge, "up": edge, "down": edge,
               "south": face(f, xa, ya, xb, yb), "north": face(f, xa, ya, xb, yb, True)})
    for (ya, yb, xa, xb) in rows(inner, BOTTOM, TOP, step):
        back, front = thickness((ya + yb) / 2)
        g.box((xa, ya, front - 0.4), (xb, yb, front),
              {"east": pad, "west": pad, "up": pad, "down": pad, "south": face(f, xa, ya, xb, yb)})
        g.box((xa, ya, back), (xb, yb, back + 0.4),
              {"east": pad, "west": pad, "up": pad, "down": pad, "north": face(f, xa, ya, xb, yb, True)})
    # 주머니: 큰 주머니 A 위에 앞 주머니 B, 넥 주머니
    front_body = thickness(-8)[1]
    for poly, bounds, region, z0, z1 in ((POCKET_A, PA_B, R_PA, front_body, front_body + 0.55),
                                          (POCKET_B, PB_B, R_PB, front_body + 0.55, front_body + 1.15),
                                          (NECK_POCKET, NP_B, R_NP, thickness(20)[1], thickness(20)[1] + 0.35)):
        fn = proj(region, bounds)
        for (ya, yb, xa, xb) in rows(mask(poly), bounds[1], bounds[3], 0.3):
            g.box((xa, ya, z0), (xb, yb, z1),
                  {"east": edge, "west": edge, "up": edge, "down": edge, "south": face(fn, xa, ya, xb, yb)})
    # 지퍼 손잡이 고무 탭 (매달린 모양)
    for x, y, z in ((3.4, -6.3, front_body + 1.15), (3.9, -6.3, front_body + 1.15), (3.2, -0.2, front_body + 0.55),
                    (5.9, 27.4, thickness(20)[1] + 0.35), (6.6, 33.0, 8.0)):
        g.box((x - 0.07, y - 0.85, z - 0.02), (x + 0.07, y + 0.05, z + 0.08), {k: sw("zip") for k in
                                                                             ("north", "south", "east", "west", "up", "down")})
        g.box((x - 0.22, y - 1.55, z - 0.04), (x + 0.22, y - 0.85, z + 0.16), {k: sw("rubber") for k in
                                                                             ("north", "south", "east", "west", "up", "down")})
    # 저음 쪽 옆면의 패딩 손잡이 (고리)
    hz0, hz1 = 7.4, 8.6
    for y0, y1 in ((-3.2, -2.4), (3.4, 4.2)):
        g.box((-1.55, y0, hz0), (-0.45, y1, hz1), {k: sw("pad") for k in ("north", "south", "east", "west", "up", "down")})
    g.box((-2.25, -3.2, hz0), (-1.45, 4.2, hz1), {k: sw("pad") for k in ("north", "south", "east", "west", "up", "down")})
    g.box((-1.6, 0.0, hz0 + 0.1), (-1.0, 0.6, hz1 - 0.1), {k: sw("metal") for k in ("north", "south", "east", "west", "up", "down")})
    els = list(g.ELEMENTS)
    return [g.shrink(e) for e in els] if model else els
