#!/usr/bin/env python3
"""
'???' 검 3D 모델·텍스처·애니메이션 생성기 (GeckoLib / 블록벤치 호환).

만드는 것 (src/main/resources/assets/relicblade/):
  geo/item/relic_blade_lv1.geo.json, relic_blade_lv2.geo.json     단계별 검 모델
  textures/item/relic_blade_lv{n}.png + _glowmask.png               텍스처 (면마다 2배 해상도) + 빛나는 부분
  geo/entity/embedded_blade.geo.json + textures/entity/...          바위 거치대에 꽂힌 검
  animations/item/relic_blade.animation.json                        idle(코어 점멸), ready(진화 대기)
  animations/entity/embedded_blade.animation.json                   idle, struggle(뽑히는 중), drawn(빈 바위)
  models/item/relic_blade.json                                      손에 든 위치 (display)
  items/relic_blade.json                                            GeckoLib 특수 모델 연결

블록벤치에서 고치려면: File > Open Model 로 .geo.json 을 열면 된다 (GeckoLib 플러그인).
같은 이름으로 다시 내보내면 이 생성기 결과를 덮어쓴다. 뼈 이름 core / blade 는 애니메이션이 쓰므로 유지.

좌표: 픽셀 단위, 검은 +Y 방향 (손잡이 아래 0, 날 끝 위 30 근처). 칼날의 넓은 면은 X, 두께는 Z.
"""
import json
import math
import os

import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/relicblade")
TEXEL = 4  # 모델 1픽셀당 텍스처 4칸 (블록벤치 기본의 4배 해상도)


# ─────────────────────────────────────────── 모델 구조

class Cube:
    def __init__(self, origin, size, mat, rot=None, pivot=None, inflate=0.0, seed=0, grain="y"):
        self.origin = [float(v) for v in origin]
        self.size = [float(v) for v in size]
        self.mat = mat
        self.rot = rot
        self.pivot = pivot
        self.inflate = inflate
        self.seed = seed
        self.grain = grain
        self.uv = {}


class Bone:
    def __init__(self, name, pivot, parent=None, rot=None):
        self.name = name
        self.pivot = [float(v) for v in pivot]
        self.parent = parent
        self.rot = rot
        self.cubes = []

    def add(self, *args, **kw):
        c = Cube(*args, **kw)
        c.seed = kw.get("seed", len(self.cubes) * 17 + hash(self.name) % 1000)
        self.cubes.append(c)
        return c


class Model:
    def __init__(self, ident):
        self.ident = ident
        self.bones = []

    def bone(self, *a, **kw):
        b = Bone(*a, **kw)
        self.bones.append(b)
        return b


# ─────────────────────────────────────────── 면 배치 (선반 채우기)

FACES = ("north", "south", "east", "west", "up", "down")


def face_px(c, face):
    w, h, d = c.size
    if face in ("north", "south"):
        return w, h
    if face in ("east", "west"):
        return d, h
    return w, d


def pack(model, width):
    rects = []
    for b in model.bones:
        for c in b.cubes:
            for f in FACES:
                fw, fh = face_px(c, f)
                tw = max(1, int(math.ceil(fw * TEXEL)))
                th = max(1, int(math.ceil(fh * TEXEL)))
                rects.append((c, f, tw, th))
    rects.sort(key=lambda r: -r[3])
    x = y = shelf = 0
    pad = 1
    for c, f, tw, th in rects:
        if x + tw + pad > width:
            x = 0
            y += shelf + pad
            shelf = 0
        c.uv[f] = (x, y, tw, th)
        x += tw + pad
        shelf = max(shelf, th)
    height = 16
    while height < y + shelf + pad:
        height *= 2
    return height


# ─────────────────────────────────────────── 재질 칠하기

def hexrgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


def noise2(w, h, scale, rng, octaves=3):
    out = np.zeros((h, w), np.float32)
    amp = 1.0
    total = 0.0
    for o in range(octaves):
        sx = max(1, int(w / scale * (2 ** o)) + 2)
        sy = max(1, int(h / scale * (2 ** o)) + 2)
        g = rng.random((sy, sx)).astype(np.float32)
        img = Image.fromarray((g * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC)
        out += amp * (np.asarray(img, np.float32) / 255.0)
        total += amp
        amp *= 0.5
    return out / total


def edge_shade(rgb, w, h, strength=0.22, top_light=0.12):
    """테두리를 어둡게(가짜 AO), 위쪽 테두리는 살짝 밝게 → 블록 경계가 또렷"""
    if w < 3 or h < 3:
        return rgb
    yy, xx = np.mgrid[0:h, 0:w]
    d = np.minimum(np.minimum(xx, w - 1 - xx), np.minimum(yy, h - 1 - yy)).astype(np.float32)
    k = np.clip(1.0 - d / 2.0, 0, 1) * strength
    out = rgb * (1.0 - k[..., None])
    top = (yy == 0).astype(np.float32) * top_light
    out = out + (255 - out) * top[..., None]
    return out


def paint(mat, w, h, seed, face, grain):
    """한 면의 RGBA(색)와 빛(glow) 배열"""
    rng = np.random.default_rng(seed + hash(face) % 9973)
    rgb = np.zeros((h, w, 3), np.float32)
    glow = np.zeros((h, w, 4), np.float32)
    along_v = face not in ("up", "down") and grain == "y"
    n = noise2(w, h, 6, rng)
    fine = rng.random((h, w)).astype(np.float32)

    def grain_field(freq=1.0):
        # 결: 세로로 길게 늘어진 노이즈
        if along_v:
            base = noise2(w, max(1, h // 6), 2.0, rng)
            base = np.asarray(Image.fromarray((base * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC),
                              np.float32) / 255
        else:
            base = noise2(max(1, w // 6), h, 2.0, rng)
            base = np.asarray(Image.fromarray((base * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC),
                              np.float32) / 255
        return base

    if mat in ("rotwood", "rotwood_dark", "wood_edge", "wood_lv2"):
        base = {"rotwood": "#6a533f", "rotwood_dark": "#46362a", "wood_edge": "#9a8167", "wood_lv2": "#7a5e45"}[mat]
        dark = {"rotwood": "#2e221a", "rotwood_dark": "#1f1711", "wood_edge": "#5e4b3a", "wood_lv2": "#3a2a1f"}[mat]
        g = grain_field()
        stripes = np.sin((np.arange(w)[None, :] if along_v else np.arange(h)[:, None]) * 1.7 + g * 6.0) * 0.5 + 0.5
        t = np.clip(0.55 * g + 0.3 * stripes + 0.25 * n, 0, 1)
        rgb = hexrgb(dark) * (1 - t[..., None]) + hexrgb(base) * t[..., None]
        rgb *= (0.92 + 0.12 * fine[..., None])
        # 썩은 얼룩 (검푸른 곰팡이)
        rot = noise2(w, h, 10, rng) > 0.68
        rgb[rot] = rgb[rot] * 0.55 + hexrgb("#2b3324") * 0.45
        # 이끼 점
        if mat != "wood_edge":
            moss = (noise2(w, h, 5, rng) > 0.78) & (fine > 0.35)
            rgb[moss] = hexrgb("#4d6a2c") * (0.8 + 0.3 * fine[moss][..., None])
        # 결 따라 갈라진 틈
        if along_v and w >= 6 and h >= 12:
            for _ in range(max(1, w // 10)):
                cx = rng.integers(1, w - 1)
                y0 = rng.integers(0, h // 2)
                y1 = min(h, y0 + rng.integers(h // 4, h // 2 + 2))
                for y in range(y0, y1):
                    cx = int(np.clip(cx + rng.integers(-1, 2) * (rng.random() < 0.3), 1, w - 2))
                    rgb[y, cx] = hexrgb("#120c08")
                    if mat == "rotwood" and rng.random() < 0.07:
                        # 틈새로 새어 나오는 붉은 빛 (코어가 살아 있다)
                        glow[y, cx] = [255, 40, 26, 200]
                        rgb[y, cx] = [200, 30, 20]
        rgb = edge_shade(rgb, w, h, 0.28)
    elif mat == "cord":
        yy, xx = np.mgrid[0:h, 0:w]
        twist = ((xx + yy * 2) % 4 < 2)
        rgb = np.where(twist[..., None], hexrgb("#7a1c1a"), hexrgb("#5a1312"))
        rgb = rgb * (0.8 + 0.35 * n[..., None])
        faded = noise2(w, h, 3, rng) > 0.7
        rgb[faded] = rgb[faded] * 0.6 + hexrgb("#8a6a55") * 0.4
        rgb = edge_shade(rgb, w, h, 0.25)
    elif mat == "moss":
        rgb = hexrgb("#3e5a24") * (0.7 + 0.5 * n[..., None]) * (0.85 + 0.3 * fine[..., None])
        rgb = edge_shade(rgb, w, h, 0.2)
    elif mat == "wrap":
        # 손잡이 감은 천: 마름모 무늬 + 사이로 보이는 상어가죽
        yy, xx = np.mgrid[0:h, 0:w]
        period = 8
        dia = ((xx + yy) % period < period // 2) ^ ((xx - yy) % period < period // 2)
        rgb = np.where(dia[..., None], hexrgb("#2e2a36"), hexrgb("#1c1a22"))
        skin = ((xx + yy) % period == 0) & ((xx - yy) % period == 0)
        rgb[skin] = hexrgb("#a89f86")
        rgb = rgb * (0.85 + 0.25 * n[..., None])
        worn = noise2(w, h, 4, rng) > 0.72
        rgb[worn] = rgb[worn] * 0.6 + hexrgb("#5c4a3a") * 0.4
        rgb = edge_shade(rgb, w, h, 0.3)
    elif mat == "band":
        rgb = hexrgb("#3a2a22") * (0.8 + 0.4 * n[..., None])
        rgb[::3] *= 0.75
        rgb = edge_shade(rgb, w, h, 0.3, 0.2)
    elif mat in ("iron_old", "steel", "steel_dark", "edge_steel"):
        base = {"iron_old": "#4f4b47", "steel": "#7b838d", "steel_dark": "#3c4047", "edge_steel": "#b7c0ca"}[mat]
        rgb = hexrgb(base) * (0.85 + 0.25 * n[..., None])
        # 결 따라 긁힌 자국
        scratch = (rng.random((h, w)) > 0.93)
        if along_v:
            scratch = np.repeat(scratch[::4], 4, axis=0)[:h]
        rgb[scratch] = rgb[scratch] * 1.18
        if mat == "iron_old":
            rust = noise2(w, h, 5, rng) > 0.62
            rgb[rust] = hexrgb("#7a4626") * (0.7 + 0.5 * fine[rust][..., None])
        rgb = edge_shade(rgb, w, h, 0.32, 0.3 if mat != "iron_old" else 0.12)
    elif mat == "circuit":
        rgb = hexrgb("#15161b") * (0.9 + 0.2 * fine[..., None])
        # 회로선: 직각으로 꺾이는 선
        for _ in range(max(2, (w * h) // 90)):
            x, y = rng.integers(0, w), rng.integers(0, h)
            length = rng.integers(4, 16)
            horiz = rng.random() < (0.3 if along_v else 0.7)
            for i in range(length):
                if 0 <= x < w and 0 <= y < h:
                    rgb[y, x] = [220, 40, 34]
                    glow[y, x] = [255, 50, 40, 255]
                if horiz:
                    x += 1
                else:
                    y += 1
                if rng.random() < 0.12:
                    horiz = not horiz
            if 0 <= x < w and 0 <= y < h:
                rgb[y, x] = [255, 190, 150]
                glow[y, x] = [255, 210, 170, 255]
        rgb = edge_shade(rgb, w, h, 0.25)
    elif mat == "core":
        yy, xx = np.mgrid[0:h, 0:w]
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = np.sqrt(((xx - cx) / max(1, w / 2)) ** 2 + ((yy - cy) / max(1, h / 2)) ** 2)
        t = np.clip(1 - r, 0, 1)
        rgb = hexrgb("#7a0000") * (1 - t[..., None]) + hexrgb("#ff3a1e") * t[..., None]
        hot = t > 0.6
        rgb[hot] = hexrgb("#ffd2b0")
        glow[..., :3] = rgb
        glow[..., 3] = 255
    elif mat == "core_cyan":
        yy, xx = np.mgrid[0:h, 0:w]
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = np.sqrt(((xx - cx) / max(1, w / 2)) ** 2 + ((yy - cy) / max(1, h / 2)) ** 2)
        t = np.clip(1 - r, 0, 1)
        rgb = hexrgb("#7a1000") * (1 - t[..., None]) + hexrgb("#ff5a2a") * t[..., None]
        rgb[t > 0.55] = hexrgb("#fff0d8")
        glow[..., :3] = rgb
        glow[..., 3] = 255
    elif mat == "glowline":
        rgb = np.zeros((h, w, 3), np.float32) + hexrgb("#ff2a22")
        rgb[(np.arange(h) % 6 == 0)] = hexrgb("#ffb090")
        glow[..., :3] = rgb
        glow[..., 3] = 255
    elif mat in ("stone", "stone_dark", "stone_top"):
        base = {"stone": "#7d7c78", "stone_dark": "#5d5c59", "stone_top": "#8a8984"}[mat]
        rgb = hexrgb(base) * (0.78 + 0.4 * n[..., None]) * (0.9 + 0.18 * fine[..., None])
        spots = noise2(w, h, 3, rng) > 0.7
        rgb[spots] *= 0.82
        # 금
        for _ in range(max(1, (w + h) // 18)):
            x, y = rng.integers(0, w), rng.integers(0, h)
            for i in range(rng.integers(6, 22)):
                if 0 <= x < w and 0 <= y < h:
                    rgb[y, x] = hexrgb("#2c2b29")
                x += rng.integers(-1, 2)
                y += rng.integers(0, 2)
        moss_amt = 0.74 if mat == "stone_top" else 0.8
        moss = noise2(w, h, 7, rng) > moss_amt
        rgb[moss] = hexrgb("#4a6a2a") * (0.75 + 0.4 * fine[moss][..., None])
        lichen = (noise2(w, h, 3, rng) > 0.85) & (fine > 0.6)
        rgb[lichen] = hexrgb("#9aa06a")
        rgb = edge_shade(rgb, w, h, 0.3, 0.15)
    elif mat in ("energy_cyan", "energy_red", "energy_violet", "energy_gold"):
        # 에너지 칼날: 가장자리는 진하고 가운데로 갈수록 하얗게 (전부 빛남)
        edge, mid = {"energy_cyan": ("#1fb8ff", "#9ff8ff"), "energy_red": ("#d0101e", "#ff8a6a"),
                     "energy_violet": ("#6a1fd0", "#e0a8ff"), "energy_gold": ("#ff9a10", "#fff2b0")}[mat]
        yy, xx = np.mgrid[0:h, 0:w]
        across = np.abs((xx if along_v else yy) - ((w if along_v else h) - 1) / 2) / max(1, ((w if along_v else h) / 2))
        t = np.clip(1 - across, 0, 1) ** 1.5
        flick = 0.85 + 0.15 * noise2(w, h, 3, rng)
        rgb = (hexrgb(edge) * (1 - t[..., None]) + hexrgb(mid) * t[..., None]) * flick[..., None]
        streak = (noise2(w, h, 2, rng) > 0.78) & along_v
        rgb[streak] = rgb[streak] * 0.7 + 255 * 0.3
        glow[..., :3] = np.clip(rgb, 0, 255)
        glow[..., 3] = 255
    elif mat == "energy_white":
        rgb = np.zeros((h, w, 3), np.float32) + 255
        glow[..., :3] = 255
        glow[..., 3] = 255
    elif mat in ("glowline_cyan", "glowline_violet", "glowline_gold"):
        c = {"glowline_cyan": "#40e8ff", "glowline_violet": "#b060ff", "glowline_gold": "#ffd060"}[mat]
        rgb = np.zeros((h, w, 3), np.float32) + hexrgb(c)
        rgb[(np.arange(h) % 5 == 0)] = hexrgb("#ffffff")
        glow[..., :3] = rgb
        glow[..., 3] = 255
    elif mat in ("core_blue", "core_void", "core_red"):
        yy, xx = np.mgrid[0:h, 0:w]
        cx, cy = (w - 1) / 2, (h - 1) / 2
        r = np.sqrt(((xx - cx) / max(1, w / 2)) ** 2 + ((yy - cy) / max(1, h / 2)) ** 2)
        t = np.clip(1 - r, 0, 1)
        outer, inner, hot = {"core_blue": ("#0a3a7a", "#30d8ff", "#f0ffff"), "core_void": ("#14001e", "#8a30ff", "#2a0040"),
                             "core_red": ("#5a0008", "#ff2030", "#ffe0d0")}[mat]
        rgb = hexrgb(outer) * (1 - t[..., None]) + hexrgb(inner) * t[..., None]
        rgb[t > 0.6] = hexrgb(hot)
        glow[..., :3] = rgb
        glow[..., 3] = 255
    elif mat in ("blacksteel", "silver", "void", "gold"):
        base = {"blacksteel": "#25222a", "silver": "#c9d2dc", "void": "#0d0a14", "gold": "#c8962e"}[mat]
        rgb = hexrgb(base) * (0.85 + 0.25 * n[..., None])
        if along_v:
            brushed = (np.sin(np.arange(w)[None, :] * 2.3 + noise2(w, h, 8, rng) * 3) * 0.5 + 0.5) * 0.12
            rgb = rgb * (0.94 + brushed[..., None])
        if mat in ("silver", "gold"):
            hl = (np.arange(w)[None, :] if along_v else np.arange(h)[:, None]) == 1
            rgb = np.where(hl[..., None] if along_v else hl[..., None], np.minimum(255, rgb * 1.25), rgb) if w > 2 else rgb
        if mat == "void":
            stars = (rng.random((h, w)) > 0.965)
            rgb[stars] = hexrgb("#c080ff")
            glow[stars] = [200, 130, 255, 255]
            nebula = noise2(w, h, 6, rng) > 0.66
            rgb[nebula] = rgb[nebula] * 0.5 + hexrgb("#3a1060") * 0.5
        rgb = edge_shade(rgb, w, h, 0.3, 0.35 if mat in ("silver", "gold") else 0.15)
    elif mat in ("wrap_white", "cord_white"):
        yy, xx = np.mgrid[0:h, 0:w]
        period = 8 if mat == "wrap_white" else 4
        dia = ((xx + yy) % period < period // 2) ^ ((xx - yy) % period < period // 2)
        rgb = np.where(dia[..., None], hexrgb("#e8ecf2"), hexrgb("#a8b4c4"))
        rgb = rgb * (0.88 + 0.15 * n[..., None])
        rgb = edge_shade(rgb, w, h, 0.25)
    elif mat == "gap":
        rgb = hexrgb("#0e0b0a") * (0.8 + 0.4 * fine[..., None])
    else:
        raise ValueError(mat)
    rgba = np.concatenate([np.clip(rgb, 0, 255), np.full((h, w, 1), 255, np.float32)], axis=2)
    return rgba, glow


def build_texture(model, width):
    height = pack(model, width)
    tex = np.zeros((height, width, 4), np.float32)
    glow = np.zeros((height, width, 4), np.float32)
    for b in model.bones:
        for c in b.cubes:
            for f in FACES:
                x, y, tw, th = c.uv[f]
                rgba, g = paint(c.mat, tw, th, c.seed, f, c.grain)
                tex[y:y + th, x:x + tw] = rgba
                glow[y:y + th, x:x + tw] = g
    return height, tex.astype(np.uint8), glow.astype(np.uint8)


def geo_json(model, tw, th, bounds=(3, 3.5, 1.2)):
    bones = []
    for b in model.bones:
        bj = {"name": b.name, "pivot": b.pivot}
        if b.parent:
            bj["parent"] = b.parent
        if b.rot:
            bj["rotation"] = b.rot
        cubes = []
        for c in b.cubes:
            cj = {"origin": [round(v, 4) for v in c.origin], "size": [round(v, 4) for v in c.size]}
            if c.inflate:
                cj["inflate"] = c.inflate
            if c.rot:
                cj["pivot"] = c.pivot or [c.origin[0] + c.size[0] / 2, c.origin[1], c.origin[2] + c.size[2] / 2]
                cj["rotation"] = c.rot
            uv = {}
            for f in FACES:
                x, y, w, h = c.uv[f]
                if f in ("up", "down"):
                    uv[f] = {"uv": [x + w, y + h], "uv_size": [-w, -h]}
                else:
                    uv[f] = {"uv": [x, y], "uv_size": [w, h]}
            cj["uv"] = uv
            cubes.append(cj)
        if cubes:
            bj["cubes"] = cubes
        bones.append(bj)
    return {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": "geometry." + model.ident,
                "texture_width": tw,
                "texture_height": th,
                "visible_bounds_width": bounds[0],
                "visible_bounds_height": bounds[1],
                "visible_bounds_offset": [0, bounds[2], 0],
            },
            "bones": bones,
        }],
    }


# ─────────────────────────────────────────── 공통 부품

def octagon(bone, origin, size, mat, axis="y", seed=0, inflate=0.0):
    """같은 상자를 45도 돌려 겹쳐 팔각형 단면을 만든다 (날밑·자루 끝·쓰러진 기둥)"""
    bone.add(origin, size, mat, seed=seed, inflate=inflate)
    cx = origin[0] + size[0] / 2
    cy = origin[1] + size[1] / 2
    cz = origin[2] + size[2] / 2
    rot = {"y": [0, 45, 0], "x": [45, 0, 0], "z": [0, 0, 45]}[axis]
    k = 0.83  # 45도 돌린 쪽은 조금 작게 (모서리가 덜 튀어나오게)
    o2 = list(origin)
    s2 = list(size)
    for i, ax in enumerate("xyz"):
        if ax != axis:
            o2[i] = [cx, cy, cz][i] - size[i] * k / 2
            s2[i] = size[i] * k
    bone.add(o2, s2, mat, rot=rot, pivot=[cx, cy, cz], seed=seed + 1, inflate=inflate)


def cord(model, parent, y):
    """자루 끝에 묶인 낡은 붉은 끈 (사게오): 두 가닥이 늘어져 흔들린다"""
    c = model.bone("cord", [0, y - 2.0, 0], parent=parent)
    c.add([-0.35, y - 2.6, -0.35], [0.7, 0.8, 0.7], "cord")
    c.add([-0.2, y - 6.4, -0.2], [0.4, 4.0, 0.4], "cord", rot=[0, 0, 12], pivot=[0, y - 2.4, 0])
    c.add([-0.18, y - 5.2, -0.18], [0.36, 2.9, 0.36], "cord", rot=[8, 0, -16], pivot=[0, y - 2.4, 0], seed=3)


# ─────────────────────────────────────────── Lv.1 낡은 목검 (불량 AI 코어)

def sword_lv1(model, parent, base_y=0.0, with_cord=True):
    """Lv.1: 썩어 문드러진 목검(보쿠토). 손잡이 틈새의 작은 코어가 깜빡인다. 날 끝이 +Y"""
    y = base_y
    hilt = model.bone("hilt", [0, y, 0], parent=parent)
    # 자루 끝: 녹슨 팔각 쇠 마개
    octagon(hilt, [-1.35, y - 1.7, -1.35], [2.7, 1.7, 2.7], "iron_old", seed=1)
    hilt.add([-0.85, y - 2.2, -0.85], [1.7, 0.5, 1.7], "iron_old", seed=3)
    # 손잡이: 감은 천 (마름모) + 닳은 끈 매듭
    hilt.add([-1.0, y, -1.05], [2.0, 7.0, 2.1], "wrap")
    for i, yy in enumerate((0.55, 2.65, 4.75)):
        hilt.add([-1.12, y + yy, -1.17], [2.24, 0.62, 2.34], "band", seed=40 + i)
    # 코어가 박힌 틈 (손잡이 위쪽, 앞뒤)
    hilt.add([-0.66, y + 5.5, -1.14], [1.32, 1.4, 0.14], "gap")
    hilt.add([-0.66, y + 5.5, 1.0], [1.32, 1.4, 0.14], "gap")
    core = model.bone("core", [0, y + 6.2, 0], parent="hilt")
    core.add([-0.42, y + 5.75, -1.24], [0.84, 0.9, 0.3], "core")
    core.add([-0.42, y + 5.75, 0.94], [0.84, 0.9, 0.3], "core")
    if with_cord:
        cord(model, "hilt", y)
    # 날밑: 팔각 나무 날밑 + 쇠테, 한쪽이 깨져 나감
    guard = model.bone("guard", [0, y + 7, 0], parent="hilt")
    octagon(guard, [-2.4, y + 7.0, -2.0], [4.8, 1.1, 4.0], "rotwood_dark", seed=20)
    octagon(guard, [-2.55, y + 7.3, -2.12], [5.1, 0.45, 4.24], "iron_old", seed=22)
    guard.add([-0.9, y + 8.1, -0.75], [1.8, 0.45, 1.5], "iron_old", seed=24)       # 날 받침 (하바키)
    guard.add([1.6, y + 6.9, 0.8], [1.1, 0.7, 1.2], "rotwood_dark", rot=[0, 18, 26], pivot=[1.6, y + 6.9, 0.8], seed=25)
    # 날: 세 마디로 휘는 보쿠토
    blade = model.bone("blade", [0, y + 8.5, 0], parent="hilt")
    blade.add([-1.25, y + 8.5, -0.6], [2.5, 8.8, 1.2], "rotwood")
    blade.add([1.0, y + 8.6, -0.36], [0.5, 8.6, 0.72], "wood_edge")       # 날 쪽: 닳아서 밝음
    blade.add([-1.45, y + 8.6, -0.5], [0.45, 8.6, 1.0], "rotwood_dark")   # 등 쪽: 썩어 어두움
    blade.add([-0.9, y + 8.8, -0.7], [1.4, 0.4, 1.4], "rotwood_dark", seed=12)
    # 썩은 껍질 사이로 비치는 쇠 갈비 (다음 단계의 복선) + 새어 나오는 빛
    blade.add([-0.32, y + 9.6, -0.67], [0.64, 3.4, 0.1], "steel_dark")
    blade.add([-0.06, y + 9.9, -0.7], [0.12, 2.6, 0.06], "glowline")
    # 이끼 덩어리, 일어난 껍질, 삐져나온 가시
    blade.add([-1.72, y + 11.0, -0.74], [0.62, 1.9, 1.48], "moss")
    blade.add([-1.1, y + 14.2, 0.55], [1.4, 2.2, 0.22], "rotwood_dark", rot=[-14, 0, 0], pivot=[0, y + 14.2, 0.55])
    blade.add([1.42, y + 13.6, -0.22], [0.55, 1.5, 0.48], "rotwood", rot=[0, 0, -30], pivot=[1.42, y + 13.6, 0])
    mid = model.bone("blade_mid", [0, y + 17.3, 0], parent="blade", rot=[0, 0, -3])
    mid.add([-1.18, y + 17.3, -0.56], [2.36, 7.4, 1.12], "rotwood", seed=3)
    mid.add([0.95, y + 17.4, -0.34], [0.46, 7.2, 0.68], "wood_edge", seed=4)
    mid.add([-1.38, y + 17.4, -0.46], [0.42, 7.2, 0.92], "rotwood_dark", seed=5)
    mid.add([-1.0, y + 21.4, 0.48], [1.25, 1.7, 0.26], "moss", seed=6)
    mid.add([0.9, y + 19.5, -0.5], [0.6, 0.5, 1.0], "rotwood_dark", rot=[0, 0, 20], pivot=[0.9, y + 19.5, 0], seed=13)
    tip = model.bone("blade_tip", [0, y + 24.7, 0], parent="blade_mid", rot=[0, 0, -4.5])
    tip.add([-1.08, y + 24.7, -0.52], [2.12, 3.0, 1.04], "rotwood", seed=7)
    tip.add([0.82, y + 24.8, -0.32], [0.42, 2.8, 0.64], "wood_edge", seed=8)
    # 비스듬히 깎인 끝 (마름모로 돌린 조각 = 칼끝 경사)
    tip.add([-0.75, y + 27.0, -0.48], [1.5, 1.5, 0.96], "rotwood", rot=[0, 0, 45], pivot=[0, y + 27.75, 0], seed=9)
    tip.add([-0.45, y + 27.6, -0.4], [0.9, 0.9, 0.8], "wood_edge", rot=[0, 0, 45], pivot=[0.1, y + 28.6, 0], seed=10)
    tip.add([0.3, y + 26.4, -0.2], [0.4, 1.6, 0.4], "rotwood_dark", rot=[0, 0, -24], pivot=[0.3, y + 26.4, 0], seed=11)


def sword_lv2(model, parent, base_y=0.0):
    """Lv.2: 나무 껍질이 세로로 갈라져 벌어지고, 그 사이로 금속 프레임과 붉은 회로가 드러난 보강 목검"""
    y = base_y
    hilt = model.bone("hilt", [0, y, 0], parent=parent)
    octagon(hilt, [-1.4, y - 1.7, -1.4], [2.8, 1.7, 2.8], "steel_dark", seed=1)
    hilt.add([-0.9, y - 2.3, -0.9], [1.8, 0.6, 1.8], "steel", seed=3)
    hilt.add([-1.0, y, -1.05], [2.0, 7.0, 2.1], "wrap")
    for i, yy in enumerate((0.4, 3.0, 5.4)):
        octagon(hilt, [-1.16, y + yy, -1.2], [2.32, 0.5, 2.4], "steel", seed=50 + i * 2)
    # 커진 코어: 손잡이 위를 두른 링에 네 방향 창
    octagon(hilt, [-1.25, y + 5.95, -1.3], [2.5, 1.05, 2.6], "steel_dark", seed=60)
    core = model.bone("core", [0, y + 6.45, 0], parent="hilt")
    core.add([-0.58, y + 5.9, -1.46], [1.16, 1.1, 0.34], "core_cyan")
    core.add([-0.58, y + 5.9, 1.12], [1.16, 1.1, 0.34], "core_cyan")
    core.add([-1.42, y + 6.0, -0.42], [0.3, 0.9, 0.84], "core_cyan")
    core.add([1.12, y + 6.0, -0.42], [0.3, 0.9, 0.84], "core_cyan")
    cord(model, "hilt", y)
    # 날밑: 팔각 쇠 날밑 + 아직 붙어 있는 나무 조각 + 방열 핀
    guard = model.bone("guard", [0, y + 7, 0], parent="hilt")
    octagon(guard, [-2.5, y + 7.0, -2.1], [5.0, 0.9, 4.2], "steel_dark", seed=70)
    octagon(guard, [-2.1, y + 7.75, -1.8], [4.2, 0.35, 3.6], "steel", seed=72)
    guard.add([-2.2, y + 6.95, -1.6], [1.7, 0.95, 1.4], "wood_lv2", rot=[0, -20, 0], pivot=[-1.35, y + 7, -0.9], seed=74)
    guard.add([-0.95, y + 8.05, -0.75], [1.9, 0.55, 1.5], "steel", seed=75)
    for i in range(3):
        guard.add([-3.4, y + 6.3 + i * 0.5, -0.55], [0.75, 0.22, 1.1], "steel", seed=76 + i)
    blade = model.bone("blade", [0, y + 8.6, 0], parent="hilt")
    blade.add([-1.55, y + 8.6, -0.42], [0.72, 20.4, 0.84], "steel_dark")      # 등뼈 프레임
    blade.add([-0.85, y + 8.6, -0.3], [1.72, 20.2, 0.6], "circuit")           # 회로판
    blade.add([0.85, y + 8.6, -0.24], [0.62, 20.6, 0.48], "edge_steel")       # 벼린 날
    blade.add([0.78, y + 9.2, -0.27], [0.1, 19.0, 0.54], "glowline")         # 날 따라 새는 빛
    # 세로로 갈라져 벌어진 나무 껍질: 앞뒤 면마다 3마디 x 좌우 2장. 가운데 틈으로 회로가 보인다
    # (시작 높이, 길이, 왼쪽 벌어짐, 오른쪽 벌어짐(None 이면 떨어져 나감))
    segs = ((8.9, 5.4, 12, 10), (14.7, 4.6, 17, 14), (19.7, 4.2, 22, None), (24.3, 2.4, 9, None))
    for side, z in ((-1, -0.74), (1, 0.32)):
        for i, (yy, hh, left, right) in enumerate(segs):
            blade.add([-1.5, y + yy, z], [0.98, hh, 0.42], "wood_lv2", rot=[0, -left * side, 0],
                      pivot=[-1.5, y + yy, z + 0.21], seed=80 + i * 4 + (side > 0))
            if right is not None and not (side > 0 and i == 1):
                blade.add([-0.05, y + yy + 0.4, z], [0.86, hh - 0.8, 0.42], "wood_lv2", rot=[0, right * side, 0],
                          pivot=[0.81, y + yy, z + 0.21], seed=82 + i * 4 + (side > 0))
    tip = model.bone("blade_tip", [0, y + 29.0, 0], parent="blade", rot=[0, 0, -5])
    tip.add([-1.5, y + 29.0, -0.4], [0.7, 1.6, 0.8], "steel_dark", seed=90)
    tip.add([-0.85, y + 29.0, -0.3], [1.7, 1.5, 0.6], "circuit", seed=91)
    tip.add([0.85, y + 29.0, -0.24], [0.62, 1.8, 0.48], "edge_steel", seed=92)
    # 칼끝: 마름모로 돌린 강철 조각 두 개로 뾰족하게
    tip.add([-0.95, y + 29.6, -0.34], [1.9, 1.9, 0.68], "steel", rot=[0, 0, 45], pivot=[0, y + 30.55, 0], seed=93)
    tip.add([-0.5, y + 30.9, -0.26], [1.0, 1.0, 0.52], "edge_steel", rot=[0, 0, 45], pivot=[0.2, y + 31.4, 0], seed=94)


def hilt_common(model, parent, y, wrap, metal, accent, core_mat, cord_mat="cord"):
    """Lv.3·Lv.4 공용 손잡이: 팔각 자루 끝, 감은 손잡이, 링 3개, 코어 링 (core 뼈)"""
    hilt = model.bone("hilt", [0, y, 0], parent=parent)
    octagon(hilt, [-1.4, y - 1.8, -1.4], [2.8, 1.8, 2.8], metal, seed=1)
    hilt.add([-0.8, y - 2.5, -0.8], [1.6, 0.7, 1.6], accent, seed=3)
    hilt.add([-1.0, y, -1.05], [2.0, 7.0, 2.1], wrap)
    for i, yy in enumerate((0.4, 3.0, 5.4)):
        octagon(hilt, [-1.16, y + yy, -1.2], [2.32, 0.5, 2.4], accent, seed=50 + i * 2)
    octagon(hilt, [-1.3, y + 5.95, -1.35], [2.6, 1.1, 2.7], metal, seed=60)
    core = model.bone("core", [0, y + 6.5, 0], parent="hilt")
    core.add([-0.6, y + 5.9, -1.5], [1.2, 1.2, 0.36], core_mat)
    core.add([-0.6, y + 5.9, 1.14], [1.2, 1.2, 0.36], core_mat)
    core.add([-1.46, y + 6.0, -0.45], [0.32, 1.0, 0.9], core_mat)
    core.add([1.14, y + 6.0, -0.45], [0.32, 1.0, 0.9], core_mat)
    c = model.bone("cord", [0, y - 2.0, 0], parent="hilt")
    c.add([-0.35, y - 2.9, -0.35], [0.7, 0.8, 0.7], cord_mat)
    c.add([-0.2, y - 6.8, -0.2], [0.4, 4.1, 0.4], cord_mat, rot=[0, 0, 12], pivot=[0, y - 2.7, 0])
    c.add([-0.18, y - 5.6, -0.18], [0.36, 3.0, 0.36], cord_mat, rot=[8, 0, -16], pivot=[0, y - 2.7, 0], seed=3)
    return hilt


def sword_lv3(model, parent, y=0.0):
    """Lv.3 오버드라이브: 금속 등뼈 위에 청록 에너지 칼날이 형성된 고출력 블레이드"""
    hilt_common(model, parent, y, "wrap", "steel_dark", "steel", "core_blue")
    guard = model.bone("guard", [0, y + 7, 0], parent="hilt")
    octagon(guard, [-2.4, y + 7.0, -2.0], [4.8, 0.9, 4.0], "steel_dark", seed=70)
    octagon(guard, [-2.0, y + 7.2, -1.7], [4.0, 0.5, 3.4], "glowline_cyan", seed=72)
    guard.add([-0.95, y + 7.9, -0.75], [1.9, 0.6, 1.5], "steel", seed=74)
    # 칼날을 만드는 방출구 두 갈래
    guard.add([-1.9, y + 7.8, -0.4], [0.7, 2.4, 0.8], "steel_dark", rot=[0, 0, -12], pivot=[-1.55, y + 7.8, 0], seed=75)
    guard.add([1.2, y + 7.8, -0.4], [0.7, 2.0, 0.8], "steel_dark", rot=[0, 0, 12], pivot=[1.55, y + 7.8, 0], seed=76)
    blade = model.bone("blade", [0, y + 8.5, 0], parent="hilt")
    blade.add([-1.6, y + 8.5, -0.38], [0.6, 13.0, 0.76], "steel_dark")           # 실제 쇠 등뼈 (절반만)
    for i in range(5):
        blade.add([-1.75, y + 9.5 + i * 2.4, -0.2], [0.2, 0.8, 0.4], "glowline_cyan", seed=77 + i)
    energy = model.bone("energy", [0, y + 8.5, 0], parent="blade")
    energy.add([-1.0, y + 8.6, -0.24], [2.3, 19.6, 0.48], "energy_cyan")
    energy.add([-0.1, y + 9.0, -0.27], [0.25, 19.0, 0.54], "energy_white")
    energy.add([-1.0, y + 8.6, -0.24], [2.3, 19.6, 0.48], "energy_cyan", inflate=0.12, seed=5)
    tip = model.bone("blade_tip", [0, y + 28.2, 0], parent="energy", rot=[0, 0, -4])
    tip.add([-0.85, y + 27.6, -0.22], [1.7, 1.7, 0.44], "energy_cyan", rot=[0, 0, 45], pivot=[0.0, y + 28.45, 0], seed=9)
    tip.add([-0.45, y + 28.9, -0.2], [0.9, 0.9, 0.4], "energy_white", rot=[0, 0, 45], pivot=[0.1, y + 29.4, 0], seed=10)


def sword_lv4_fury(model, parent, y=0.0):
    """Lv.4 극딜·돌진 [적혈]: 넓고 무거운 흑강 대검, 톱니 날, 붉은 균열과 붉은 에너지 날"""
    hilt_common(model, parent, y, "wrap", "blacksteel", "blacksteel", "core_red")
    guard = model.bone("guard", [0, y + 7, 0], parent="hilt")
    octagon(guard, [-2.8, y + 7.0, -2.1], [5.6, 1.0, 4.2], "blacksteel", seed=70)
    # 위로 치솟은 뿔 날밑
    for side in (-1, 1):
        guard.add([side * 2.3 - 0.4, y + 7.4, -0.45], [0.8, 3.0, 0.9], "blacksteel", rot=[0, 0, -side * 28],
                  pivot=[side * 2.3, y + 7.4, 0], seed=71 + side)
        guard.add([side * 2.9 - 0.15, y + 9.4, -0.2], [0.3, 1.2, 0.4], "energy_red", rot=[0, 0, -side * 40],
                  pivot=[side * 2.9, y + 9.4, 0], seed=73 + side)
    blade = model.bone("blade", [0, y + 8.0, 0], parent="hilt")
    blade.add([-1.9, y + 8.0, -0.5], [3.4, 20.0, 1.0], "blacksteel")
    blade.add([1.45, y + 8.3, -0.3], [0.55, 19.6, 0.6], "energy_red")             # 붉은 에너지 날
    blade.add([-2.1, y + 8.3, -0.55], [0.4, 19.4, 1.1], "blacksteel", seed=6)
    # 붉은 균열 (앞뒤)
    for i, (yy, ang) in enumerate(((10.5, 20), (13.8, -15), (17.2, 25), (21.0, -20), (24.2, 10))):
        for z in (-0.56, 0.5):
            blade.add([-1.2, y + yy, z], [2.0, 0.22, 0.06], "glowline", rot=[0, 0, ang], pivot=[-0.2, y + yy, z], seed=80 + i)
    # 등 쪽 톱니
    for i in range(7):
        blade.add([-2.35, y + 10.0 + i * 2.5, -0.35], [0.8, 0.8, 0.7], "blacksteel", rot=[0, 0, 45],
                  pivot=[-1.95, y + 10.4 + i * 2.5, 0], seed=90 + i)
    tip = model.bone("blade_tip", [0, y + 28.0, 0], parent="blade", rot=[0, 0, -3])
    tip.add([-1.6, y + 27.0, -0.48], [2.6, 2.6, 0.96], "blacksteel", rot=[0, 0, 45], pivot=[-0.3, y + 28.3, 0], seed=99)
    tip.add([0.2, y + 28.0, -0.28], [1.2, 1.2, 0.56], "energy_red", rot=[0, 0, 45], pivot=[0.8, y + 28.6, 0], seed=98)


def sword_lv4_tempo(model, parent, y=0.0):
    """Lv.4 패링·기동 [정적]: 가늘고 길게 휜 은빛 태도, 청록 날빛, 날밑 둘레를 도는 시계 고리"""
    hilt_common(model, parent, y, "wrap_white", "silver", "steel", "core_blue", cord_mat="cord_white")
    guard = model.bone("guard", [0, y + 7, 0], parent="hilt")
    octagon(guard, [-2.0, y + 7.0, -1.7], [4.0, 0.7, 3.4], "silver", seed=70)
    guard.add([-0.85, y + 7.7, -0.7], [1.7, 0.6, 1.4], "silver", seed=72)
    orbit = model.bone("orbit", [0, y + 7.3, 0], parent="guard")
    for i in range(12):
        a = i / 12 * math.tau
        r = 3.4
        cx, cz = math.cos(a) * r, math.sin(a) * r
        mat = "energy_cyan" if i % 3 == 0 else "silver"
        size = 0.55 if i % 3 == 0 else 0.35
        orbit.add([cx - size / 2, y + 7.3 - size / 2, cz - size / 2], [size, size, size], mat, seed=73 + i)
    blade = model.bone("blade", [0, y + 8.3, 0], parent="hilt")
    blade.add([-1.0, y + 8.3, -0.36], [1.75, 9.0, 0.72], "silver")
    blade.add([0.75, y + 8.4, -0.18], [0.4, 9.0, 0.36], "energy_cyan")
    blade.add([-1.15, y + 8.4, -0.3], [0.3, 8.8, 0.6], "steel", seed=5)
    mid = model.bone("blade_mid", [0, y + 17.3, 0], parent="blade", rot=[0, 0, -3.5])
    mid.add([-0.95, y + 17.3, -0.34], [1.65, 8.2, 0.68], "silver", seed=6)
    mid.add([0.7, y + 17.4, -0.17], [0.38, 8.0, 0.34], "energy_cyan", seed=7)
    tip = model.bone("blade_tip", [0, y + 25.5, 0], parent="blade_mid", rot=[0, 0, -6])
    tip.add([-0.9, y + 25.5, -0.32], [1.55, 3.4, 0.64], "silver", seed=8)
    tip.add([0.65, y + 25.6, -0.16], [0.36, 3.2, 0.32], "energy_cyan", seed=9)
    tip.add([-0.6, y + 28.0, -0.3], [1.3, 1.3, 0.6], "silver", rot=[0, 0, 45], pivot=[0.05, y + 28.65, 0], seed=10)
    tip.add([0.1, y + 28.5, -0.15], [0.7, 0.7, 0.3], "energy_white", rot=[0, 0, 45], pivot=[0.45, y + 28.85, 0], seed=11)


def sword_lv4_absorb(model, parent, y=0.0):
    """Lv.4 속성 흡수 [공허]: 별이 비치는 칠흑 칼날, 보랏빛 룬, 날밑의 공허 구슬과 둘레를 도는 파편"""
    hilt_common(model, parent, y, "wrap", "blacksteel", "blacksteel", "core_void")
    guard = model.bone("guard", [0, y + 7, 0], parent="hilt")
    octagon(guard, [-2.5, y + 7.0, -2.0], [5.0, 0.8, 4.0], "blacksteel", seed=70)
    orb = model.bone("orb", [0, y + 8.4, 0], parent="guard")
    octagon(orb, [-1.0, y + 7.4, -1.0], [2.0, 2.0, 2.0], "core_void", seed=71)
    octagon(orb, [-1.25, y + 8.2, -1.25], [2.5, 0.35, 2.5], "glowline_violet", seed=73)
    blade = model.bone("blade", [0, y + 9.4, 0], parent="hilt")
    blade.add([-1.5, y + 9.4, -0.45], [2.8, 18.6, 0.9], "void")
    blade.add([1.25, y + 9.6, -0.25], [0.5, 18.2, 0.5], "energy_violet")
    blade.add([-1.75, y + 9.6, -0.5], [0.4, 18.0, 1.0], "blacksteel", seed=5)
    # 룬 (앞뒤에 짧은 빛 줄)
    for i in range(6):
        yy = 11.0 + i * 2.7
        for z in (-0.5, 0.44):
            blade.add([-0.6, y + yy, z], [0.9 if i % 2 else 0.5, 0.25, 0.06], "glowline_violet", seed=80 + i)
            blade.add([-0.25, y + yy - 0.6, z], [0.2, 0.9, 0.06], "glowline_violet", seed=86 + i)
    tip = model.bone("blade_tip", [0, y + 28.0, 0], parent="blade", rot=[0, 0, -2])
    tip.add([-1.1, y + 27.4, -0.43], [2.2, 2.2, 0.86], "void", rot=[0, 0, 45], pivot=[-0.1, y + 28.5, 0], seed=9)
    tip.add([0.3, y + 28.0, -0.24], [0.9, 0.9, 0.48], "energy_violet", rot=[0, 0, 45], pivot=[0.75, y + 28.45, 0], seed=10)
    # 칼날 둘레를 도는 공허 파편
    orbit = model.bone("orbit", [0, y + 18.0, 0], parent="blade")
    for i, (yy, ang) in enumerate(((14.0, 0), (19.0, 120), (24.0, 240))):
        a = math.radians(ang)
        cx, cz = math.cos(a) * 3.0, math.sin(a) * 3.0
        orbit.add([cx - 0.4, y + yy, cz - 0.3], [0.8, 1.6, 0.6], "void", rot=[20, ang, 35], pivot=[cx, y + yy + 0.8, cz],
                  seed=95 + i)
        orbit.add([cx - 0.15, y + yy + 0.5, cz - 0.15], [0.3, 0.6, 0.3], "energy_violet", seed=98 + i)


# ─────────────────────────────────────────── Lv.5 극점: Lv.4 분기 검이 각성해 금빛 장식, 뒤쪽 광륜(halo), 두 번째 궤도(orbit2)

def halo(model, parent, y, r, mats, count=16, name="halo"):
    """칼날 평면(XY)에 선 고리. halo 뼈가 Z 축으로 돈다"""
    h = model.bone(name, [0, y, 0], parent=parent)
    for i in range(count):
        a = i / count * math.tau
        cx, cy = math.cos(a) * r, y + math.sin(a) * r
        mat = mats[i % len(mats)]
        big = i % 4 == 0
        sz = 0.9 if big else 0.5
        h.add([cx - sz / 2, cy - sz / 2, -0.25], [sz, sz, 0.5], mat, rot=[0, 0, 45 + math.degrees(a)], pivot=[cx, cy, 0],
              seed=200 + i)
    return h


def gold_trim(model, y, blade_x0, blade_x1, top):
    """날 양면의 금빛 상감 줄과 날밑의 금관"""
    trim = model.bone("trim", [0, y + 8, 0], parent="blade")
    for i in range(4):
        yy = y + 10.0 + i * (top - 12.0) / 4
        for z in (-0.62, 0.56):
            trim.add([blade_x0 + 0.3, yy, z], [blade_x1 - blade_x0 - 0.6, 0.18, 0.06], "glowline_gold", seed=210 + i)
    crown = model.bone("crown", [0, y + 7.6, 0], parent="guard")
    for side in (-1, 1):
        crown.add([side * 1.6 - 0.25, y + 7.6, -0.3], [0.5, 1.6, 0.6], "gold", rot=[0, 0, -side * 18],
                  pivot=[side * 1.6, y + 7.6, 0], seed=220 + side)
    octagon(crown, [-1.5, y + 6.85, -1.5], [3.0, 0.35, 3.0], "gold", seed=223)


def sword_lv5_fury(model, parent, y=0.0):
    """Lv.5 [핏빛 달]: 적혈 대검 위로 금빛 상감, 등 뒤 초승달 광륜, 칼날 둘레를 도는 붉은 파편"""
    sword_lv4_fury(model, parent, y)
    gold_trim(model, y, -1.9, 1.5, 28.0)
    hl = model.bone("halo", [0, y + 18.0, 0], parent="blade")
    # 초승달: 반지름이 다른 두 원의 차 (큰 원의 오른쪽 호만)
    for i in range(22):
        a = math.radians(-80 + i * 160 / 21)
        r = 7.0
        cx, cy = math.cos(a) * r - 1.5, y + 18.0 + math.sin(a) * r
        thick = 0.4 + 1.0 * math.cos(a)
        hl.add([cx - thick / 2, cy - 0.7, 1.0], [thick, 1.4, 0.3], "energy_gold" if i % 7 == 3 else "energy_red",
               rot=[0, 0, math.degrees(a)], pivot=[cx, cy, 1.15], seed=230 + i)
    o2 = model.bone("orbit2", [0, y + 20.0, 0], parent="blade")
    for i in range(4):
        a = i / 4 * math.tau + 0.4
        cx, cz = math.cos(a) * 4.2, math.sin(a) * 4.2
        o2.add([cx - 0.25, y + 18.5 + i * 1.3, cz - 0.25], [0.5, 2.2, 0.5], "energy_red", rot=[0, 0, 25],
               pivot=[cx, y + 19.6 + i * 1.3, cz], seed=240 + i)


def sword_lv5_tempo(model, parent, y=0.0):
    """Lv.5 [이름 없는 섬광]: 은빛 태도가 백금으로 물들고, 등 뒤에 금·청록 시계 광륜, 반대로 도는 작은 고리"""
    sword_lv4_tempo(model, parent, y)
    gold_trim(model, y, -1.0, 0.75, 26.0)
    halo(model, "blade", y + 16.0, 6.2, ["energy_gold", "silver", "energy_cyan", "silver"], count=24)
    o2 = model.bone("orbit2", [0, y + 7.3, 0], parent="guard")
    for i in range(8):
        a = i / 8 * math.tau
        cx, cz = math.cos(a) * 2.4, math.sin(a) * 2.4
        o2.add([cx - 0.2, y + 7.3 - 0.2 + 0.9, cz - 0.2], [0.4, 0.4, 0.4], "energy_gold" if i % 2 else "silver",
               seed=250 + i)


def sword_lv5_absorb(model, parent, y=0.0):
    """Lv.5 [사건의 지평선]: 공허 칼날의 구슬이 검은 구멍이 되고, 둘레에 금빛 강착 원반, 바깥 궤도에 더 많은 파편"""
    sword_lv4_absorb(model, parent, y)
    gold_trim(model, y, -1.5, 1.3, 28.0)
    disk = model.bone("halo", [0, y + 8.4, 0], parent="orb")
    for i in range(20):
        a = i / 20 * math.tau
        r = 2.6 + (0.25 if i % 2 else 0)
        cx, cz = math.cos(a) * r, math.sin(a) * r
        disk.add([cx - 0.35, y + 8.25, cz - 0.35], [0.7, 0.3, 0.7], "energy_gold" if i % 3 else "energy_violet",
                 rot=[0, -math.degrees(a), 0], pivot=[cx, y + 8.4, cz], seed=260 + i)
    o2 = model.bone("orbit2", [0, y + 18.0, 0], parent="blade")
    for i in range(5):
        a = i / 5 * math.tau + 0.6
        cx, cz = math.cos(a) * 4.6, math.sin(a) * 4.6
        yy = y + 12.0 + i * 3.4
        o2.add([cx - 0.3, yy, cz - 0.3], [0.6, 1.2, 0.6], "void", rot=[30, i * 72, 20], pivot=[cx, yy + 0.6, cz],
               seed=270 + i)
        o2.add([cx - 0.12, yy + 0.4, cz - 0.12], [0.24, 0.4, 0.24], "energy_gold", seed=275 + i)


BUILDERS = {
    "relic_blade_lv1": sword_lv1,
    "relic_blade_lv2": sword_lv2,
    "relic_blade_lv3": sword_lv3,
    "relic_blade_lv4_fury": sword_lv4_fury,
    "relic_blade_lv4_tempo": sword_lv4_tempo,
    "relic_blade_lv4_absorb": sword_lv4_absorb,
    "relic_blade_lv5_fury": sword_lv5_fury,
    "relic_blade_lv5_tempo": sword_lv5_tempo,
    "relic_blade_lv5_absorb": sword_lv5_absorb,
}


def item_model(level_or_key):
    key = level_or_key if isinstance(level_or_key, str) else "relic_blade_lv%d" % level_or_key
    m = Model(key)
    m.bone("root", [0, 0, 0])
    BUILDERS[key](m, "root")
    return m


# ─────────────────────────────────────────── 바위에 꽂힌 검 (엔티티)

def boulder(bone, origin, size, mat, rot, seed):
    cx = origin[0] + size[0] / 2
    cz = origin[2] + size[2] / 2
    bone.add(origin, size, mat, rot=rot, pivot=[cx, origin[1], cz], seed=seed)


def embedded_model():
    m = Model("embedded_blade")
    m.bone("root", [0, 0, 0])
    rock = m.bone("rock", [0, 0, 0], parent="root")
    # 낮게 깔린 판석과 그 위의 큰 바위 (서로 다른 각도로 비틀어 네모난 느낌을 없앤다)
    boulder(rock, [-6.5, 0, -5.5], [13, 2.4, 11], "stone_dark", [0, 12, 0], 100)
    boulder(rock, [-4.8, 1.2, -4.2], [9.4, 4.4, 8.2], "stone", [4, -9, 3], 101)
    boulder(rock, [-3.4, 4.6, -3.0], [6.6, 1.6, 6.0], "stone_top", [-3, 21, -2], 102)
    # 둘레 바위들
    boulder(rock, [3.4, 0, -6.4], [4.2, 3.8, 4.4], "stone", [0, 31, -7], 103)
    boulder(rock, [-8.4, 0, -2.4], [4.6, 3.0, 5.2], "stone_dark", [6, -22, 5], 104)
    boulder(rock, [-3.2, 0, 4.0], [5.2, 2.3, 4.0], "stone", [-7, 14, 0], 105)
    boulder(rock, [4.0, 0, 2.4], [3.4, 2.8, 3.8], "stone_top", [0, -36, 9], 106)
    boulder(rock, [-1.0, 0, -7.8], [3.0, 1.8, 2.6], "stone", [5, 10, -4], 107)
    # 자갈
    boulder(rock, [7.2, 0, 4.8], [1.6, 1.0, 1.4], "stone", [0, 25, 0], 108)
    boulder(rock, [-7.6, 0, 5.4], [1.3, 0.8, 1.7], "stone_dark", [0, -12, 0], 109)
    boulder(rock, [1.4, 0, -9.4], [1.9, 1.1, 1.5], "stone", [0, -18, 6], 110)
    boulder(rock, [8.4, 0, -1.6], [1.2, 0.9, 1.2], "stone_top", [0, 40, 0], 111)
    # 쓰러진 옛 돌기둥 조각 (팔각)
    pillar = m.bone("pillar", [-9, 1.3, -6], parent="rock", rot=[0, 38, 0])
    octagon(pillar, [-10.3, 0.0, -9.5], [2.6, 2.6, 7.0], "stone_dark", axis="z", seed=120)
    pillar.add([-10.6, -0.2, -3.0], [3.2, 3.0, 1.0], "stone", seed=122)
    # 이끼
    boulder(rock, [-4.0, 5.95, -2.6], [2.8, 0.3, 2.6], "moss", [-3, 21, -2], 130)
    boulder(rock, [4.2, 3.7, -6.0], [2.6, 0.3, 2.4], "moss", [0, 31, -7], 131)
    boulder(rock, [-8.0, 2.95, -1.6], [2.4, 0.3, 3.0], "moss", [6, -22, 5], 132)
    # 검이 박힌 자리에서 퍼지는 붉은 균열
    for i, ang in enumerate((15, 128, 236, 300)):
        r = math.radians(ang)
        cx, cz = math.cos(r) * 2.1, math.sin(r) * 2.1
        rock.add([cx - 1.5, 6.28, cz - 0.14], [3.0, 0.1, 0.28], "glowline", rot=[0, -ang, 0], pivot=[cx, 6.28, cz],
                 seed=140 + i)
    # 갈라진 위쪽 덩어리 (뽑힐 때 들썩인다)
    chunk_a = m.bone("chunk_a", [-1.8, 6, 0], parent="rock")
    chunk_a.add([-3.8, 5.6, -2.2], [2.8, 1.5, 3.4], "stone_top", rot=[3, 12, 9], pivot=[-1.8, 5.6, 0], seed=150)
    chunk_b = m.bone("chunk_b", [1.8, 6, 0], parent="rock")
    chunk_b.add([1.0, 5.5, -1.4], [2.6, 1.4, 2.8], "stone_top", rot=[7, -18, -11], pivot=[1.8, 5.5, 0], seed=151)
    chunk_b.add([0.6, 6.4, 1.2], [1.2, 0.7, 1.0], "stone", rot=[0, 30, -20], pivot=[1.2, 6.4, 1.7], seed=152)
    # 꽂힌 검: 날이 아래(바위 속), 손잡이가 위. 뽑기 애니메이션이 sword 뼈를 움직인다.
    # sword_flip 이 y=8 을 축으로 뒤집으므로, 원래 높이 y 는 16 - y 가 된다:
    # 날 끝 -> 바위 속, 날밑 -> 약 14.5, 손잡이 -> 15.7~22.7 (허리~가슴 높이)
    m.bone("sword", [0, 6, 0], parent="root")
    m.bone("sword_flip", [0, 8, 0], parent="sword", rot=[0, 0, 180])
    sword_lv1(m, "sword_flip", base_y=-6.7, with_cord=False)
    return m


# ─────────────────────────────────────────── 손에 든 위치 (vanilla handheld 와 같은 자리)

def rot_xyz(rx, ry, rz):
    rx, ry, rz = map(math.radians, (rx, ry, rz))
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return Rx @ Ry @ Rz  # JOML rotationXYZ


def euler_xyz(R):
    """R = Rx Ry Rz 의 각도 (도)"""
    sy = max(-1.0, min(1.0, R[0, 2]))
    ry = math.asin(sy)
    if abs(sy) < 0.9999:
        rx = math.atan2(-R[1, 2], R[2, 2])
        rz = math.atan2(-R[0, 1], R[0, 0])
    else:
        rx = math.atan2(R[2, 1], R[1, 1])
        rz = 0.0
    return [round(math.degrees(v), 2) for v in (rx, ry, rz)]


def display_for(vanilla_rot, vanilla_tr, vanilla_scale, my_scale, grip_v, grip_m_bedrock, extra=None):
    """vanilla 손잡이 자리와 날 방향에 맞춘 내 모델의 display (각도, 이동, 크기)"""
    Rv = rot_xyz(*vanilla_rot)
    Rm = Rv @ rot_xyz(0, 0, -45)
    if extra is not None:
        Rm = Rm @ extra
    gv = np.array(grip_v) / 16.0 - 0.5
    # GeckoLib: 모델 원점이 (0.5, 0.51, 0.5), x 는 거울
    gm = np.array([-grip_m_bedrock[0], grip_m_bedrock[1] + 0.16, grip_m_bedrock[2]]) / 16.0
    target = np.array(vanilla_tr) / 16.0 + Rv @ (vanilla_scale * gv)
    tm = (target - Rm @ (my_scale * gm)) * 16.0
    return {"rotation": euler_xyz(Rm), "translation": [round(v, 2) for v in tm],
            "scale": [my_scale] * 3}


def centered(rot_matrix, scale, center_bedrock, offset=(0, 0, 0)):
    c = np.array([-center_bedrock[0], center_bedrock[1] + 0.16, center_bedrock[2]]) / 16.0
    t = (np.array(offset) / 16.0 - rot_matrix @ (scale * c)) * 16.0
    return {"rotation": euler_xyz(rot_matrix), "translation": [round(v, 2) for v in t], "scale": [scale] * 3}


def model_points(models):
    """GeckoLib 렌더 좌표(픽셀, x 거울)의 모든 꼭짓점 (preview.py 와 같은 계산)"""
    import preview
    pts = []
    for m in models:
        th = pack(m, 256)
        geo = geo_json(m, 256, th)["minecraft:geometry"][0]
        pts.append(np.concatenate([q[0] for q in preview.quads(geo)]))
    return np.concatenate(pts)


def fit(rot_matrix, pts, fill, offset=(0, 0, 0)):
    """item 공간(가운데 0)에서 모델이 fill 만큼 차고 가운데 오도록 크기·이동을 정한다"""
    item = (pts + np.array([8.0, 8.16, 8.0])) / 16.0 - 0.5
    rotated = item @ rot_matrix.T
    lo, hi = rotated.min(0), rotated.max(0)
    scale = fill / max(hi[0] - lo[0], hi[1] - lo[1])
    mid = (lo + hi) / 2 * scale
    t = (np.array(offset) / 16.0 - mid) * 16.0
    t[2] = 0.0
    return {"rotation": euler_xyz(rot_matrix), "translation": [round(float(v), 2) for v in t],
            "scale": [round(float(scale), 3)] * 3}


def item_display(models):
    grip = [0, 3.4, 0]   # 손잡이 가운데 (bedrock 좌표)
    grip_vanilla = [3.4, 3.4, 8.0]
    pts = model_points(models)
    tp = display_for([0, -90, 55], [0, 4.0, 0.5], 0.85, 0.66, grip_vanilla, grip)
    fp = display_for([0, -90, 25], [1.13, 3.2, 1.13], 0.68, 0.5, grip_vanilla, grip)
    return {
        "thirdperson_righthand": tp,
        "firstperson_righthand": fp,
        "gui": fit(rot_xyz(0, 0, -45) @ rot_xyz(0, 28, 0), pts, 0.98),
        "fixed": fit(rot_xyz(0, 180, 0) @ rot_xyz(0, 0, -45), pts, 0.9),
        "ground": fit(np.eye(3), pts, 0.55, offset=(0, -1, 0)),
        "head": fit(rot_xyz(0, 0, -45), pts, 0.9, offset=(0, 5, 0)),
    }


# ─────────────────────────────────────────── 애니메이션

def vec(v):
    return [round(x, 4) for x in v]


def item_animations():
    idle = {
        "loop": True,
        "animation_length": 2.4,
        "bones": {
            "core": {"scale": {
                "0.0": vec([1, 1, 1]), "0.2": vec([1.3, 1.3, 1.3]), "0.45": vec([1, 1, 1]),
                "1.5": vec([1, 1, 1]), "1.58": vec([0.55, 0.55, 0.55]), "1.66": vec([1.05, 1.05, 1.05]),
                "1.74": vec([0.6, 0.6, 0.6]), "1.85": vec([1, 1, 1]), "2.4": vec([1, 1, 1])}},
            # Lv.3+ 에너지 칼날의 떨림, Lv.4 의 도는 고리·파편 (그 뼈가 없는 모델은 건너뛴다)
            "energy": {"scale": {"0.0": vec([1, 1, 1]), "0.3": vec([1.05, 1, 1.1]), "0.6": vec([0.97, 1, 0.95]),
                                 "1.0": vec([1.03, 1, 1.06]), "1.6": vec([1, 1, 1]), "1.66": vec([0.9, 1, 0.8]),
                                 "1.72": vec([1.06, 1, 1.1]), "2.4": vec([1, 1, 1])}},
            "orbit": {"rotation": {"0.0": vec([0, 0, 0]), "2.4": vec([0, 360, 0])}},
            "orb": {"scale": {"0.0": vec([1, 1, 1]), "1.2": vec([1.12, 1.12, 1.12]), "2.4": vec([1, 1, 1])}},
            # Lv.5: 광륜은 천천히 돌고 숨쉬듯 커졌다 작아진다, 두 번째 궤도는 반대로
            "halo": {"rotation": {"0.0": vec([0, 0, 0]), "2.4": vec([0, 0, 90])},
                     "scale": {"0.0": vec([1, 1, 1]), "1.2": vec([1.06, 1.06, 1.06]), "2.4": vec([1, 1, 1])}},
            "orbit2": {"rotation": {"0.0": vec([0, 0, 0]), "2.4": vec([0, -360, 0])}},
            "trim": {"scale": {"0.0": vec([1, 1, 1]), "0.6": vec([1, 1, 1.4]), "1.2": vec([1, 1, 1]), "2.4": vec([1, 1, 1])}},
        },
    }
    ready = {
        "loop": True,
        "animation_length": 0.6,
        "bones": {
            "core": {"scale": {"0.0": vec([1.1] * 3), "0.15": vec([1.55] * 3), "0.3": vec([1.0] * 3),
                               "0.45": vec([1.45] * 3), "0.6": vec([1.1] * 3)}},
            "blade": {"position": {"0.0": vec([0, 0, 0]), "0.1": vec([0.06, 0, 0]), "0.2": vec([-0.05, 0.02, 0]),
                                   "0.3": vec([0.04, 0, 0.03]), "0.45": vec([-0.06, 0, 0]), "0.6": vec([0, 0, 0])}},
            "energy": {"scale": {"0.0": vec([1, 1, 1]), "0.15": vec([1.12, 1, 1.2]), "0.3": vec([0.95, 1, 0.9]),
                                 "0.45": vec([1.1, 1, 1.18]), "0.6": vec([1, 1, 1])}},
            "orbit": {"rotation": {"0.0": vec([0, 0, 0]), "0.6": vec([0, 180, 0])}},
            "halo": {"rotation": {"0.0": vec([0, 0, 0]), "0.6": vec([0, 0, 90])},
                     "scale": {"0.0": vec([1.05] * 3), "0.3": vec([1.18] * 3), "0.6": vec([1.05] * 3)}},
            "orbit2": {"rotation": {"0.0": vec([0, 0, 0]), "0.6": vec([0, -270, 0])}},
        },
    }
    return {"format_version": "1.8.0", "animations": {"idle": idle, "ready": ready}, "geckolib_format_version": 2}


def entity_animations(struggle_seconds):
    idle = {
        "loop": True,
        "animation_length": 3.0,
        "bones": {
            "core": {"scale": {"0.0": vec([1] * 3), "0.25": vec([1.35] * 3), "0.5": vec([1] * 3), "2.0": vec([1] * 3),
                               "2.08": vec([0.5] * 3), "2.16": vec([1.1] * 3), "2.24": vec([0.6] * 3),
                               "2.4": vec([1] * 3), "3.0": vec([1] * 3)}},
            "sword": {"rotation": {"0.0": vec([0, 0, 0]), "2.0": vec([0, 0, 0]), "2.06": vec([0.6, 0, -0.5]),
                                   "2.12": vec([-0.5, 0, 0.4]), "2.18": vec([0, 0, 0]), "3.0": vec([0, 0, 0])}},
        },
    }
    # 뽑히는 중: 점점 세게 떨리며 조금씩 올라온다, 위쪽 바위 조각이 들썩
    s = struggle_seconds
    rot = {}
    pos = {}
    steps = 24
    for i in range(steps + 1):
        t = s * i / steps
        k = (i / steps) ** 1.6
        amp = 0.4 + 3.2 * k
        rot["%.3f" % t] = vec([amp * math.sin(i * 2.3), 0, amp * math.sin(i * 1.7 + 1.0)])
        pos["%.3f" % t] = vec([0, 1.4 * k, 0])
    struggle = {
        "loop": "hold_on_last_frame",
        "animation_length": s,
        "bones": {
            "sword": {"rotation": rot, "position": pos},
            "core": {"scale": {"0.0": vec([1.2] * 3), "%.3f" % (s * 0.5): vec([1.5] * 3), "%.3f" % s: vec([1.9] * 3)}},
            "chunk_a": {"rotation": {"0.0": vec([0, 0, 0]), "%.3f" % (s * 0.6): vec([0, 0, 3]),
                                     "%.3f" % s: vec([0, 0, 7])},
                        "position": {"0.0": vec([0, 0, 0]), "%.3f" % s: vec([0.3, 0.5, 0])}},
            "chunk_b": {"rotation": {"0.0": vec([0, 0, 0]), "%.3f" % (s * 0.7): vec([2, 0, -4]),
                                     "%.3f" % s: vec([4, 0, -9])},
                        "position": {"0.0": vec([0, 0, 0]), "%.3f" % s: vec([-0.2, 0.4, 0])}},
        },
    }
    drawn = {
        "loop": True,
        "animation_length": 1.0,
        "bones": {
            "sword": {"scale": {"0.0": vec([0, 0, 0])}},
            "chunk_a": {"rotation": {"0.0": vec([0, 0, 12])}, "position": {"0.0": vec([0.6, 0.2, 0])}},
            "chunk_b": {"rotation": {"0.0": vec([6, 0, -14])}, "position": {"0.0": vec([-0.4, 0.1, 0])}},
        },
    }
    return {"format_version": "1.8.0", "animations": {"idle": idle, "struggle": struggle, "drawn": drawn},
            "geckolib_format_version": 2}


# ─────────────────────────────────────────── 쓰기

def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=1)


def write_model(model, kind, width, bounds):
    th, tex, glow = build_texture(model, width)
    write_json(os.path.join(ASSETS, "geo", kind, model.ident + ".geo.json"), geo_json(model, width, th, bounds))
    os.makedirs(os.path.join(ASSETS, "textures", kind), exist_ok=True)
    Image.fromarray(tex, "RGBA").save(os.path.join(ASSETS, "textures", kind, model.ident + ".png"))
    Image.fromarray(glow, "RGBA").save(os.path.join(ASSETS, "textures", kind, model.ident + "_glowmask.png"))
    cubes = sum(len(b.cubes) for b in model.bones)
    print("%-22s %3d cubes, texture %dx%d" % (model.ident, cubes, width, th))
    return model


def java_int(path, name):
    import re
    src = open(os.path.join(ROOT, "src/main/java/kr/relic", path), encoding="utf-8").read()
    m = re.search(r"static final int %s = (\d+);" % name, src)
    return int(m.group(1))


def main():
    lv1 = write_model(item_model(1), "item", 256, (3, 3.5, 1.0))
    lv2 = write_model(item_model(2), "item", 256, (3, 3.5, 1.0))
    for key in ("relic_blade_lv3", "relic_blade_lv4_fury", "relic_blade_lv4_tempo", "relic_blade_lv4_absorb",
                "relic_blade_lv5_fury", "relic_blade_lv5_tempo", "relic_blade_lv5_absorb"):
        write_model(item_model(key), "item", 256, (3, 3.5, 1.0))
    write_model(embedded_model(), "entity", 256, (2.5, 3, 0.8))
    write_json(os.path.join(ASSETS, "animations/item/relic_blade.animation.json"), item_animations())
    yank = java_int("cutscene/DrawScript.java", "YANK")
    write_json(os.path.join(ASSETS, "animations/entity/embedded_blade.animation.json"), entity_animations(yank / 20.0))
    write_json(os.path.join(ASSETS, "models/item/relic_blade.json"), {
        "textures": {"particle": "relicblade:item/relic_blade_lv1"},
        "gui_light": "front",
        "display": item_display([lv1, lv2]),
    })
    write_json(os.path.join(ASSETS, "items/relic_blade.json"), {
        "model": {"type": "minecraft:special", "base": "relicblade:item/relic_blade",
                  "model": {"type": "geckolib:geckolib"}}})


if __name__ == "__main__":
    main()
