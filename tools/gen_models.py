"""인벤토리·바닥·액자에서 쓰는 JSON 모델을 만든다. 곡률과 치수는 HwandoMesh 와 같은 식이다.
칼은 +Y 로 서 있고 +X 가 날. 모델 중심(8,8,8)에 칼 가운데가 온다."""
import json
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/hwando_art/models/item"
TEX = 64 / 16.0


def curve(y):
    return -.0058 * y * y if y >= 0 else .0085 * y * y


def tip(y, L=17.2):
    s = max(0, (y - (L - 3.1)) / 3.1)
    return max(0, 1 - min(1, s) ** 1.9) ** .92


class Model:
    def __init__(self, cy):
        self.e = []; self.cy = cy

    def box(self, x0, y0, z0, x1, y1, z1, uv, ends=True, name=None):
        """uv: 텍스처 64x64 안의 (u0, v0, u1, v1)"""
        u = [round(c / TEX, 4) for c in uv]
        f = {}
        for side in ("north", "south", "east", "west") + (("up", "down") if ends else ()):
            f[side] = {"uv": u, "texture": "#0"}
        e = {"from": [round(8 + x0, 4), round(8 + y0 - self.cy, 4), round(8 + z0, 4)],
             "to": [round(8 + x1, 4), round(8 + y1 - self.cy, 4), round(8 + z1, 4)], "faces": f}
        if name:
            e = {"name": name, **e}
        self.e.append(e)

    def slab(self, y0, y1, rx, rz, uv, name=None, steps=((1.0, .55), (.86, .84), (.6, 1.0))):
        """둥근 단면을 상자 셋으로 흉내 낸다."""
        x = curve((y0 + y1) / 2)
        for a, b in steps:
            self.box(x - rx * a, y0, -rz * b, x + rx * a, y1, rz * b, uv, True, name)

    def save(self, name, display):
        data = {"credit": "tools/gen_models.py", "gui_light": "front", "texture_size": [64, 64],
                "textures": {"particle": "hwando_art:item/hwando", "0": "hwando_art:item/hwando"},
                "elements": self.e, "display": display}
        for e in self.e:
            for c in e["from"] + e["to"]:
                assert -16 <= c <= 32, (name, e)
        OUT.mkdir(parents=True, exist_ok=True)
        (OUT / f"{name}.json").write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
        print(name, len(self.e), "elements")


def display(gui, first):
    r = {"thirdperson_righthand": {"rotation": [90, 0, 90], "translation": [0, 7, 1.3], "scale": [.92] * 3},
         "firstperson_righthand": first,
         "gui": {"rotation": [18, -24, -45], "translation": [0, 0, 0], "scale": [gui] * 3},
         "ground": {"rotation": [0, 0, 90], "translation": [0, 2, 0], "scale": [.6] * 3},
         "fixed": {"rotation": [0, 180, 45], "translation": [0, 0, -.5], "scale": [gui * 1.15] * 3}}
    r["thirdperson_lefthand"] = r["thirdperson_righthand"]
    r["firstperson_lefthand"] = first
    return r


# ---------------------------------------------------------------- 칼
m = Model(5.0)
N = 34
for i in range(N):
    y0 = .2 + 17.0 * i / N; y1 = .2 + 17.0 * (i + 1) / N; y = (y0 + y1) / 2
    k = tip(y)
    if k < .06:
        continue
    w = (1.72 - .021 * y) * k; t = (.50 - .0095 * y) * (.3 + .7 * k ** .5)
    s = curve(y) - (1.72 - .021 * y) / 2
    v0 = 64 - 64 * y1 / 17.4; v1 = 64 - 64 * y0 / 17.4
    groove = 1.9 < y < 11
    m.box(s, y0, -t * .42, s + w * .17, y1, t * .42, (12, v0, 14, v1), k < 1 or i == 0, "blade")
    m.box(s + w * .16, y0, -t * (.30 if groove else .5), s + w * .38, y1, t * (.30 if groove else .5), (0 if groove else 4, v0, 3, v1), k < 1, "blade")
    m.box(s + w * .37, y0, -t * .5, s + w * .64, y1, t * .5, (4, v0, 7, v1), k < 1, "blade")
    m.box(s + w * .63, y0, -t * .33, s + w * .86, y1, t * .33, (8, v0, 10, v1), k < 1, "blade")
    m.box(s + w * .85, y0, -t * .13, s + w, y1, t * .13, (10, v0, 12, v1), k < 1, "blade")
m.box(-.98, .2, -.36, .98, 1.25, .36, (16, 16, 24, 20), True, "collar")
# 코등이: 여덟모 + 테 + 투각
g = (34, 34, 62, 62)
for a, b in ((2.30, .78), (2.12, 1.22), (1.72, 1.62), (1.05, 1.92)):
    m.box(-a, -.19, -b, a, .19, b, (33, 33, 63, 63), True, "guard")
for x0, z0, x1, z1 in ((1.98, -.78, 2.34, .78), (-2.34, -.78, -1.98, .78), (-1.05, 1.60, 1.05, 1.96), (-1.05, -1.96, 1.05, -1.60)):
    m.box(x0, -.30, z0, x1, .30, z1, (16, 0, 28, 4), True, "guard_rim")
for x0, z0, x1, z1 in ((.95, .45, 1.55, 1.05), (-1.55, .45, -.95, 1.05), (.95, -1.05, 1.55, -.45), (-1.55, -1.05, -.95, -.45)):
    m.box(x0, -.205, z0, x1, .205, z1, (17, 42, 20, 45), True, "guard_slot")
m.slab(-.88, -.19, .92, .72, (16, 0, 30, 5), "ferrule")
for i in range(10):
    y1 = -.86 - .52 * i; y0 = y1 - .52; t = i / 10
    b = .07 if i % 2 == 0 else 0
    m.slab(y0, y1, .82 - .10 * (1 if .25 < t < .8 else 0) + b, .62 - .05 * (1 if .25 < t < .8 else 0) + b, (32, 3 * i, 46, 3 * i + 3), "grip")
for y in (-1.95, -4.95):
    m.box(-.18, y - .18, -.80, .18, y + .18, .80, (18, 18, 20, 20), True, "stud")
m.slab(-6.35, -6.0, 1.06, .84, (16, 0, 30, 3), "pommel")
m.slab(-7.10, -6.35, 1.00, .80, (16, 4, 30, 10), "pommel")
m.slab(-7.38, -7.10, .80, .62, (16, 10, 30, 13), "pommel")
# 끈과 매듭
for i, (x, y, r) in enumerate(((1.12, -6.75, .13), (1.34, -7.0, .13), (1.54, -7.3, .22), (1.70, -7.62, .13), (1.84, -7.92, .13))):
    m.box(x - r, y - r - .06, -r, x + r, y + r + .06, r, (17, 33, 21, 37), True, "cord")
m.box(1.70, -9.1, -.26, 2.24, -8.0, .26, (16, 32, 22, 40), True, "tassel")
m.save("hwando", display(.76, {"rotation": [10, 60, -8], "translation": [1.5, 6, 1], "scale": [.8] * 3}))

# ---------------------------------------------------------------- 칼집
m = Model(9.2)
N = 26
for i in range(N):
    y0 = 1.5 + 13.9 * i / N; y1 = 1.5 + 13.9 * (i + 1) / N; y = (y0 + y1) / 2
    v = i * 30 / N
    m.slab(y0, y1, 1.18 - .013 * y, .64 - .007 * y, (48, v, 62, v + 1.4), "lacquer")
m.slab(.60, 1.6, 1.34, .80, (16, 0, 30, 6), "throat"); m.slab(.32, .60, 1.42, .87, (16, 6, 30, 8), "throat")
for y in (4.1, 8.7):
    m.slab(y - .42, y + .42, 1.27, .74, (16, 16, 30, 20), "band")
    x = curve(y) - 1.20
    for a in ((-.62, -.10, -.46, .10), (-.46, .10, -.10, .24), (-.46, -.24, -.10, -.10)):
        m.box(x + a[0], y + a[1] * 1.6, -.09, x + a[2], y + a[3] * 1.6, .09, (18, 18, 22, 20), True, "ring")
for k in range(5):
    y = 4.86 + .34 * k
    m.slab(y - .15, y + .15, 1.24 + .03 * (k % 2), .70 + .03 * (k % 2), (16, 32 + k, 30, 34 + k), "cord")
for i in range(5):
    y0 = 15.2 + .46 * i
    m.slab(y0, y0 + .46, 1.10 + .04 * (i == 0), .66 + .04 * (i == 0), (16, 2 * i, 30, 2 * i + 3), "chape")
m.slab(17.5, 17.85, .92, .54, (16, 10, 30, 13), "chape"); m.slab(17.85, 18.12, .64, .36, (16, 12, 30, 15), "chape")
m.save("hwando_scabbard", display(.80, {"rotation": [10, 60, -8], "translation": [1.5, 4, 1], "scale": [.7] * 3}))
