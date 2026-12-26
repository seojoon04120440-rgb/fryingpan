"""건틀릿 아틀라스와 파티클 그림. 사용: python3 tools/gen_textures.py"""
import math, os
import numpy as np
from PIL import Image
R = os.path.join(os.path.dirname(__file__), '..', 'src/main/resources/assets/forearm_saw_gauntlet')
rng = np.random.default_rng(3); C = 32
A = np.zeros((C * 4, C * 4, 4), np.uint8); A[..., 3] = 255
up = lambda a: a.repeat(2, 0).repeat(2, 1)
def metal(base, var=6, streak=6, wear=.04, bevel=18):
    v = up(rng.normal(0, var, (C // 2, C // 2))) + rng.normal(0, streak, (C // 2, 1)).repeat(2, 0)
    o = np.array(base, float)[None, None] + v[..., None] * np.array([1, .96, .88])
    o[:2] += bevel; o[:, :2] += bevel * .7; o[-2:] -= bevel; o[:, -2:] -= bevel * .7
    o[up(rng.random((C // 2, C // 2)) < wear)] *= .78
    return np.clip(o, 0, 255)
def put(i, a):
    y, x = (i // 4) * C, (i % 4) * C; A[y:y + C, x:x + C, :3] = a
put(0, metal((205, 152, 70)))
put(1, metal((46, 48, 58), 4, 3, .05, 12))
p = metal((74, 78, 92), 5, 4, .05, 16); p[14:16] *= .55; p[16:18] = np.clip(p[16:18] + 20, 0, 255); put(2, p)
put(3, metal((104, 110, 124), 4, 9, .02, 10))
put(4, metal((222, 226, 234), 4, 6, 0, 6))
put(5, np.full((C, C, 3), (255, 58, 38)))
put(6, np.full((C, C, 3), (70, 230, 240)))
put(7, metal((92, 58, 38), 6, 3, .08, 10))
put(8, metal((188, 104, 72), 6, 6))
put(9, metal((146, 100, 46), 6, 5, .07, 12))
for d in ('entity', 'particle'): os.makedirs(f'{R}/textures/{d}', exist_ok=True)
Image.fromarray(A).save(R + '/textures/entity/gauntlet.png')
def particle(name, f, n=16):
    im = np.zeros((n, n, 4), np.uint8)
    for y in range(n):
        for x in range(n): im[y, x] = f((x + .5) / n * 2 - 1, (y + .5) / n * 2 - 1)
    Image.fromarray(im).save(f'{R}/textures/particle/{name}.png')
def spark(x, y):
    v = max(max(0, 1 - abs(x) * 3.4 - abs(y) * .95), max(0, 1 - abs(y) * 3.4 - abs(x) * 1.7) * .7); a = min(1, v * 2.2)
    return (255, int(150 + 105 * min(1, v * 1.5)), int(50 + 190 * max(0, v * 1.8 - .6)), int(a * 255)) if a > .12 else (0, 0, 0, 0)
particle('saw_spark', spark)
for i in range(4):
    sd = np.random.default_rng(20 + i).random((5, 5)); r = .45 + i * .15
    def steam(x, y):
        q = sd[int((y + 1) * 2.49), int((x + 1) * 2.49)]; a = max(0, min(1, (r - math.hypot(x, y) - (q - .5) * .45) * 5)) * (.85 - i * .16)
        s = int(205 + 42 * q); return (s, s, min(255, s + 6), int(a * 255)) if a > .05 else (0, 0, 0, 0)
    particle(f'steam_puff_{i}', steam)
