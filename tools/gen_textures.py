"""건틀릿 아틀라스, 파티클, 아이콘 바탕을 만든다. 사용: python3 tools/gen_textures.py"""
import math, os
import numpy as np
from PIL import Image, ImageDraw
R = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/kinetic_ripper')
rng = np.random.default_rng(7)
C = 32  # 한 칸 크기
A = np.zeros((C * 4, C * 4, 4), np.uint8); A[..., 3] = 255

def metal(base, var=10, streak=8, wear=0.0, bevel=22):
    n = rng.normal(0, var, (C // 2, C // 2)).repeat(2, 0).repeat(2, 1)
    s = rng.normal(0, streak, (C // 2, 1)).repeat(2, 0)
    v = n + s
    out = np.array(base, float)[None, None] + v[..., None] * np.array([1, .95, .8])
    out[:2] += bevel; out[:, :2] += bevel * .7; out[-2:] -= bevel; out[:, -2:] -= bevel * .7
    if wear:
        m = rng.random((C // 2, C // 2)).repeat(2, 0).repeat(2, 1) < wear
        out[m] *= .78
    return np.clip(out, 0, 255)

def put(i, a):
    y, x = (i // 4) * C, (i % 4) * C
    A[y:y + C, x:x + C, :3] = a

put(0, metal((214, 160, 74), 7, 7, .05))
put(1, metal((140, 142, 134), 8, 4, .10))
put(2, metal((62, 62, 72), 5, 4, .05, 12))
put(3, metal((196, 108, 74), 7, 7, .08))
saw = metal((186, 192, 202), 5, 11, .03, 10); put(4, saw)
rope = np.zeros((C, C, 3))
for y in range(C):
    for x in range(C):
        rope[y, x] = np.array((126, 104, 74)) * (1.15 if ((x + y) // 3) % 2 else .72)
put(5, rope)
g = Image.new('RGB', (C * 4, C * 4), (236, 226, 196)); d = ImageDraw.Draw(g)
for k in range(11):
    a = math.radians(225 - 27 * k); c = C * 2
    col = (178, 46, 34) if k >= 8 else (70, 58, 44)
    d.line([(c + math.cos(a) * c * .62, c - math.sin(a) * c * .62), (c + math.cos(a) * c * .88, c - math.sin(a) * c * .88)], fill=col, width=7)
put(6, np.asarray(g.resize((C, C), Image.LANCZOS)))
put(7, np.full((C, C, 3), (255, 190, 90)))
put(8, metal((112, 70, 44), 7, 3, .1, 12))
put(9, metal((158, 108, 48), 7, 6, .08, 14))
put(10, metal((226, 230, 236), 4, 5, 0, 6))
put(11, np.full((C, C, 3), (206, 44, 32)))
os.makedirs(R + '/textures/entity', exist_ok=True); os.makedirs(R + '/textures/particle', exist_ok=True)
Image.fromarray(A).save(R + '/textures/entity/kinetic_ripper.png')

def particle(name, f, n=16):
    im = np.zeros((n, n, 4), np.uint8)
    for y in range(n):
        for x in range(n):
            im[y, x] = f((x + .5) / n * 2 - 1, (y + .5) / n * 2 - 1)
    Image.fromarray(im).save(f'{R}/textures/particle/{name}.png')

def spark(x, y):
    v = max(0, 1 - (abs(x) * 3.2 + abs(y) * .95)); w = max(0, 1 - (abs(y) * 3.2 + abs(x) * 1.6)) * .7
    v = max(v, w); a = min(1, v * 2.2)
    return (255, int(150 + 105 * min(1, v * 1.5)), int(40 + 200 * max(0, v * 1.8 - .6)), int(a * 255)) if a > .12 else (0, 0, 0, 0)
particle('ripper_spark', spark)
for i in range(4):
    r = .45 + i * .15; seed = np.random.default_rng(20 + i).random((5, 5))
    def steam(x, y, r=r, seed=seed, i=i):
        q = seed[int((y + 1) * 2.49), int((x + 1) * 2.49)]
        dd = math.hypot(x, y) + (q - .5) * .45
        a = max(0, min(1, (r - dd) * 5)) * (.85 - i * .16)
        s = int(208 + 40 * q); return (s, s, min(255, s + 6), int(a * 255)) if a > .05 else (0, 0, 0, 0)
    particle(f'steam_puff_{i}', steam)
for i in range(4):
    def swirl(x, y, i=i):
        r = math.hypot(x, y); a = (math.atan2(y, x) + r * 2.4 - i * math.pi / 2) % (2 * math.pi)
        k = a / (2 * math.pi); v = max(0, 1 - abs(r - .72) * 5.5) * k
        return (255, int(170 + 80 * k), int(70 + 170 * k * k), int(min(1, v * 1.5) * 255)) if v > .1 else (0, 0, 0, 0)
    particle(f'saw_swirl_{i}', swirl)
