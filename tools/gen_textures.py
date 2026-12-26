"""환도 텍스처를 코드로 그린다. 외부 이미지는 쓰지 않는다.
  textures/entity/hwando.png  256x256  곡면 메시용 (1인칭·3인칭)
  textures/item/hwando.png     64x64   JSON 모델용 (인벤토리·바닥·액자)
"""
import numpy as np
from pathlib import Path
from PIL import Image
from scipy.ndimage import gaussian_filter, zoom

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/hwando_art/textures"
rng = np.random.default_rng(1592)


def fbm(h, w, base=4, octaves=4, stretch=(1, 1)):
    out = np.zeros((h, w)); amp = 1.0; total = 0
    for o in range(octaves):
        gh = max(2, int(base * 2 ** o / stretch[0])); gw = max(2, int(base * 2 ** o / stretch[1]))
        g = rng.random((gh + 1, gw + 1))
        out += amp * zoom(g, (h / (gh + 1), w / (gw + 1)), order=3, mode="nearest", grid_mode=True)[:h, :w]
        total += amp; amp *= 0.55
    out /= total
    return (out - out.mean()) / (out.std() + 1e-6)


def paint(img, x, y, rgb):
    h, w = rgb.shape[:2]
    img[y:y + h, x:x + w, :3] = np.clip(rgb, 0, 255)
    img[y:y + h, x:x + w, 3] = 255


def col(c, l):
    return np.array(c, float)[None, None, :] * l[..., None]


def scratches(l, n, strength, lo=3, hi=14, angle=None):
    h, w = l.shape
    for _ in range(n):
        x, y = rng.integers(0, w), rng.integers(0, h)
        a = rng.uniform(0, np.pi) if angle is None else rng.normal(angle, .25)
        s = rng.uniform(-.35, 1) * strength
        for k in range(rng.integers(lo, hi)):
            i, j = int(y + np.sin(a) * k), int(x + np.cos(a) * k)
            if 0 <= i < h and 0 <= j < w:
                l[i, j] *= 1 + s
    return l


tex = np.zeros((256, 256, 4))

# ---- 칼날 옆면: 가로 = 칼등(왼쪽)→날(오른쪽), 세로 = 위가 칼끝
H, W = 256, 48
v, u = np.mgrid[0:H, 0:W]
f = (u - 1) / 46.0
l = 1 + .055 * fbm(H, W, 5, 4) + .05 * fbm(H, W, 12, 3, (4, 1))
base = np.where(f < .16, .80, np.where(f < .375, .50, np.where(f < .60, .74, .90)))
# 담금질 경계: 물결치는 선 아래는 밝고 고운 날
wave = .735 + .028 * np.sin(v / 9.0) + .018 * np.sin(v / 3.7 + 1) + .02 * gaussian_filter(rng.normal(size=(H, 1)), (2, 0)) * 4
hard = 1 / (1 + np.exp(-(f - wave) * 70))
base = base * (1 - hard) + 1.17 * hard
base += .13 * np.exp(-((f - wave) / .018) ** 2)
base = np.where(f > .945, 1.62, base)
base = np.where((np.abs(f - .60) < .012), base * 1.18, base)       # 능선
base = np.where((np.abs(f - .155) < .012) | (np.abs(f - .375) < .012), base * 1.15, base)
l *= base
# 메질 자국과 그을음
ham = fbm(H, W, 9, 1)
l *= 1 + .07 * np.clip(ham, -1.2, 1.2) * (1 - hard)
soot = np.clip((v - 205) / 55.0, 0, 1) ** 1.4
l *= 1 - .30 * soot * (1 - hard * .5)
l = scratches(l, 120, .22, 3, 12)
l = scratches(l, 60, .18, 4, 16, np.pi / 2.6)
# 이 빠진 자리
for _ in range(12):
    y = rng.integers(16, 220); l[y, 46:48] *= .72
rgb = col((131, 135, 143), l)
warm = np.clip(fbm(H, W, 7, 3) - .9, 0, 1.4)[..., None] * (1 - hard)[..., None]
rgb = rgb * (1 - .30 * warm) + np.array([92, 66, 48]) * .30 * warm   # 옅은 녹
paint(tex, 0, 0, rgb)

# ---- 칼등
l = (.82 + .06 * fbm(256, 8, 8, 3, (1, 4)))
l = scratches(l, 30, .25, 2, 6)
paint(tex, 48, 0, col((122, 126, 134), l))

# ---- 가죽 감은 자루: 가로 = 둘레, 세로 = 길이. 감긴 간격은 HwandoMesh.grip 과 맞춘다.
H, W = 128, 64
v, u = np.mgrid[0:H, 0:W]
y = (v - 1) / 126.0 * (6.08 - .84)
turn = y / .66 + (u - 1) / 62.0
wr = turn - np.floor(turn)
e = 2 * wr - 1
l = .60 + .52 * (1 - np.abs(e) ** 3.2) + .10 * e
l += .07 * fbm(H, W, 8, 4) + .05 * rng.normal(size=(H, W))
l = np.where((np.abs(wr - .13) < .05) & ((u + 2 * v) % 5 < 2), l * 1.45, l)  # 바느질 땀
strand = np.floor(turn)
l *= 1 + .08 * np.sin(strand * 12.9898)
l *= 1 + .16 * np.exp(-((v - 62) / 34.0) ** 2) * np.clip(np.cos((u - 32) / 64 * 2 * np.pi), 0, 1)  # 손때
l = scratches(l, 70, .3, 2, 7)
paint(tex, 64, 0, col((58, 42, 34), l))

# ---- 붉은 끈은 아래, 여기는 못 쓰는 칸을 어두운 가죽으로 채움
paint(tex, 64, 128, col((40, 28, 22), .9 + .1 * fbm(128, 64, 6, 3)))

# ---- 코등이 면 (위에서 본 모습)
S = 64
yy, xx = np.mgrid[0:S, 0:S]
px, pz = (xx - 32) / 13.6 / .92, (yy - 32) / 13.6
r = np.hypot(px / 2.30, pz / 1.92); a = np.arctan2(pz / 1.92, px / 2.30)
l = .80 + .09 * fbm(S, S, 6, 4) + .08 * np.clip(fbm(S, S, 11, 1), -1.3, 1.3)
l = np.where(r > .82, l * 1.12, l)
l = np.where((r > .73) & (r < .80), l * .74, l)                      # 테 안쪽 골
l = np.where((r > .955), l * 1.22, l)
petal = np.abs(np.sin(a * 8)) > .93
l = np.where((r > .32) & (r < .46) & petal, l * .62, l)              # 안쪽 잔 새김
l = np.where((r > .30) & (r < .33), l * 1.25, l)
l = scratches(l, 60, .3, 2, 9)
paint(tex, 128, 0, col((104, 104, 108), l))
# 코등이 테
l = .90 + .10 * fbm(16, 64, 5, 3)
l[7:9] *= 1.18
l = scratches(l, 26, .35, 2, 6)
paint(tex, 128, 64, col((112, 112, 116), l))

# ---- 붉은 끈 (꼬임)
v, u = np.mgrid[0:16, 0:64]
tw = np.sin((u * 1.0 + v * 1.6) * np.pi / 3.0)
paint(tex, 128, 80, col((108, 28, 26), .82 + .22 * tw + .06 * rng.normal(size=(16, 64))))
# 술: 세로 실
v, u = np.mgrid[0:32, 0:64]
th = np.repeat(rng.uniform(.62, 1.15, (1, 64)), 32, 0) * (1.05 - .28 * v / 32) + .05 * rng.normal(size=(32, 64))
paint(tex, 128, 96, col((110, 27, 26), th))

# ---- 무쇠 장식
l = .86 + .09 * fbm(64, 64, 6, 4) + .09 * np.clip(fbm(64, 64, 13, 1), -1.4, 1.4)
l = scratches(l, 90, .3, 2, 10)
rgb = col((106, 107, 112), l)
rust = np.clip(fbm(64, 64, 6, 3) - .8, 0, 1.3)[..., None]
paint(tex, 192, 0, rgb * (1 - .28 * rust) + np.array([96, 64, 44]) * .28 * rust)

# ---- 오래된 놋쇠
l = .90 + .10 * fbm(64, 64, 6, 4)
l = scratches(l, 60, .3, 2, 8)
rgb = col((122, 101, 72), l)
pat = np.clip(fbm(64, 64, 5, 4) - .3, 0, 1.3)[..., None]
paint(tex, 192, 64, rgb * (1 - .42 * pat) + np.array([58, 50, 40]) * .42 * pat)

# ---- 옻칠 칼집: 세로 = 길이(아래가 입구)
H, W = 128, 128
v, u = np.mgrid[0:H, 0:W]
l = 1 + .06 * fbm(H, W, 4, 4) + .05 * fbm(H, W, 24, 2, (6, 1))
rgb = col((47, 40, 42), l)
under = np.clip(fbm(H, W, 7, 4) - 1.35, 0, 1)[..., None]              # 닳아 드러난 밑칠
rgb = rgb * (1 - .75 * under) + np.array([92, 38, 28]) * .75 * under
s = scratches(np.ones((H, W)), 90, .55, 3, 14)
paint(tex, 128, 128, rgb * s[..., None])

out = ASSETS / "entity/hwando.png"; out.parent.mkdir(parents=True, exist_ok=True)
Image.fromarray(tex.astype(np.uint8), "RGBA").save(out)

# ================= JSON 모델용 64x64
t = np.zeros((64, 64, 4))
big = tex


def shrink(x0, y0, x1, y1, w, h, gain=1.0, contrast=1.0):
    im = Image.fromarray(big[y0:y1, x0:x1, :3].astype(np.uint8)).resize((w, h), Image.BOX)
    a = np.asarray(im, float); m = a.mean((0, 1))
    return (m + (a - m) * contrast) * gain


paint(t, 0, 0, shrink(8, 0, 17, 256, 4, 64, .62, 1.5))      # 홈
paint(t, 4, 0, shrink(18, 0, 28, 256, 4, 64, .72, 1.6))     # 옆면
paint(t, 8, 0, shrink(34, 0, 45, 256, 4, 64, .98, 1.5))     # 날
paint(t, 12, 0, shrink(1, 0, 8, 256, 4, 64, .80, 1.5))      # 칼등
paint(t, 16, 0, shrink(192, 0, 256, 64, 16, 16, .82, 2.0))  # 무쇠
paint(t, 16, 16, shrink(192, 64, 256, 128, 16, 16, .95, 1.6))  # 놋쇠
paint(t, 16, 32, shrink(128, 80, 192, 96, 16, 8, 1.1, 1.2))  # 붉은 끈
v, u = np.mgrid[0:32, 0:16]
w = (v + u * .5) % 4
paint(t, 32, 0, col((66, 47, 37), np.where(w < 1, .55, np.where(w < 2, .92, 1.15)) + .06 * rng.normal(size=(32, 16))))  # 가죽
paint(t, 48, 0, shrink(128, 128, 256, 256, 16, 32, 1.15, 1.8))  # 옻칠
paint(t, 32, 32, shrink(128, 0, 192, 64, 32, 32, .95, 1.6))  # 코등이
paint(t, 16, 40, col((30, 26, 28), 1 + .1 * rng.normal(size=(24, 16))))
out = ASSETS / "item/hwando.png"; out.parent.mkdir(parents=True, exist_ok=True)
Image.fromarray(t.astype(np.uint8), "RGBA").save(out)
print("ok")
