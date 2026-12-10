#!/usr/bin/env python3
"""
3D 환영(item display) 모양 생성: 흰색·회색 반투명 텍스처 + 얇은 판 모델 + 아이템 정의.
색은 서버가 CustomModelData colors[0] 으로 칠한다 (텍스처가 희면 그 색 그대로, 어두우면 어둡게).

모양의 위쪽(+Y, 그림의 윗줄)이 Fx 의 '앞' 이다: 초승달은 위로 볼록, 칼날은 끝이 위, 잔광(streak)은 가로로 긴 띠.
결과: assets/relicblade/textures/item/phantom/<kind>.png, models/item/phantom/<kind>.json, items/phantom.json
"""
import json
import math
import os

import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), "..")
ASSETS = os.path.join(ROOT, "src/main/resources/assets/relicblade")
N = 128
KINDS = ["glow", "crescent", "ring", "clock", "rune", "void", "moon", "blade", "spark", "streak"]

yy, xx = np.mgrid[0:N, 0:N].astype(np.float32)
X = (xx + 0.5) / N * 2 - 1          # -1..1 오른쪽 +
Y = 1 - (yy + 0.5) / N * 2          # -1..1 위쪽 +
R = np.sqrt(X * X + Y * Y)
A = np.arctan2(Y, X)
rng = np.random.default_rng(7)


def smooth(edge0, edge1, v):
    t = np.clip((v - edge0) / (edge1 - edge0), 0, 1)
    return t * t * (3 - 2 * t)


def band(v, center, half, soft):
    """center 둘레 ±half 안쪽은 1, soft 만큼 부드럽게 0"""
    d = np.abs(v - center)
    return 1 - smooth(half, half + soft, d)


def img(alpha, light=None):
    """alpha 0..1, light(밝기) 0..1 → RGBA"""
    if light is None:
        light = np.ones_like(alpha)
    a = np.clip(alpha, 0, 1)
    l = np.clip(light, 0, 1)
    rgba = np.zeros((N, N, 4), np.uint8)
    rgba[..., 0] = rgba[..., 1] = rgba[..., 2] = (l * 255).astype(np.uint8)
    rgba[..., 3] = (a * 255).astype(np.uint8)
    return rgba


def noise(scale, octaves=3):
    out = np.zeros((N, N), np.float32)
    amp, total = 1.0, 0.0
    for o in range(octaves):
        s = max(2, int(scale * 2 ** o))
        g = rng.random((s + 1, s + 1)).astype(np.float32)
        im = Image.fromarray((g * 255).astype(np.uint8)).resize((N, N), Image.BICUBIC)
        out += np.asarray(im, np.float32) / 255 * amp
        total += amp
        amp *= 0.5
    return out / total


def glow():
    a = np.exp(-(R / 0.42) ** 2) * 0.95
    light = 0.75 + 0.25 * np.exp(-(R / 0.18) ** 2)
    return img(a * (R < 1), light)


def crescent():
    # 큰 원에서 아래로 내린 같은 크기 원을 뺀 초승달: 가운데(위)가 두껍고 양 끝이 가늘다
    d_out = np.sqrt(X * X + (Y + 0.3) ** 2)
    d_in = np.sqrt(X * X + (Y + 0.72) ** 2)
    outer = 1 - smooth(0.88, 0.96, d_out)
    inner = smooth(0.86, 0.96, d_in)
    body = np.clip(outer * inner, 0, 1)
    edge = 1 - smooth(0.0, 0.12, 0.92 - d_out)
    streaks = 0.88 + 0.12 * np.sin(A * 26 + noise(4) * 5)
    a = body * streaks * 0.95
    light = 0.72 + 0.28 * np.clip(edge, 0, 1)
    return img(a, light)


def ring():
    a = band(R, 0.86, 0.04, 0.08) * 0.95 + band(R, 0.86, 0.0, 0.3) * 0.25
    return img(a * (R < 1))


def clock():
    a = band(R, 0.9, 0.025, 0.03) + band(R, 0.78, 0.01, 0.02) * 0.7
    for i in range(12):
        t = i / 12 * math.tau
        long = 0.14 if i % 3 == 0 else 0.07
        u = X * math.cos(t) + Y * math.sin(t)          # 시각 방향 성분
        v = -X * math.sin(t) + Y * math.cos(t)
        a = np.maximum(a, band(u, 0.86 - long / 2, long / 2, 0.01) * band(v, 0, 0.018 if i % 3 else 0.03, 0.01))
    # 시침·분침 (12시 10분 쯤에 멈춘 채)
    for t, length, w in ((math.radians(90), 0.7, 0.02), (math.radians(30), 0.45, 0.035)):
        u = X * math.cos(t) + Y * math.sin(t)
        v = -X * math.sin(t) + Y * math.cos(t)
        a = np.maximum(a, band(u, length / 2, length / 2, 0.01) * band(v, 0, w, 0.01))
    a = np.maximum(a, 1 - smooth(0.04, 0.06, R))
    return img(np.clip(a, 0, 1) * 0.95 * (R < 1))


def rune():
    a = band(R, 0.92, 0.02, 0.02) + band(R, 0.72, 0.015, 0.02) + band(R, 0.3, 0.012, 0.015)
    # 육각별: 두 삼각형의 변
    for k in range(6):
        t0 = math.pi / 2 + k * math.tau / 3 / 2 * 2 if False else math.pi / 2 + (k % 3) * math.tau / 3 + (math.pi if k >= 3 else 0)
        t1 = t0 + math.tau / 3
        p0 = np.array([math.cos(t0), math.sin(t0)]) * 0.72
        p1 = np.array([math.cos(t1), math.sin(t1)]) * 0.72
        d = p1 - p0
        L = np.linalg.norm(d)
        d /= L
        u = (X - p0[0]) * d[0] + (Y - p0[1]) * d[1]
        v = -(X - p0[0]) * d[1] + (Y - p0[1]) * d[0]
        a = np.maximum(a, band(v, 0, 0.012, 0.015) * (u > 0) * (u < L))
    # 두 원 사이의 룬 글자 (짧은 획들)
    for i in range(16):
        t = i / 16 * math.tau
        cx, cy = math.cos(t) * 0.82, math.sin(t) * 0.82
        for s in range(3):
            ang = rng.random() * math.pi
            off = (rng.random() - 0.5) * 0.06
            u = (X - cx) * math.cos(ang) + (Y - cy) * math.sin(ang)
            v = -(X - cx) * math.sin(ang) + (Y - cy) * math.cos(ang) - off
            a = np.maximum(a, band(u, 0, 0.035, 0.01) * band(v, 0, 0.008, 0.01))
    return img(np.clip(a, 0, 1) * 0.95 * (R < 1))


def void():
    # 검은 구멍: 가운데는 검고 불투명, 테두리에 밝은 고리(색이 칠해짐), 바깥으로 흐려지는 원반
    core = 1 - smooth(0.42, 0.46, R)
    rim = band(R, 0.5, 0.03, 0.06)
    disk = band(R, 0.68, 0.18, 0.2) * (0.55 + 0.45 * np.sin(A * 3 + R * 14 + noise(3) * 4) ** 2)
    a = np.clip(core + rim + disk * 0.6, 0, 1)
    light = np.clip(rim + disk * 0.8, 0, 1) * (1 - core)
    return img(a * (R < 1), light)


def moon():
    body = 1 - smooth(0.9, 0.94, R)
    crater = noise(3) * 0.35 + noise(8, 2) * 0.2
    shade = 0.75 + 0.25 * (X * -0.4 + Y * 0.5)
    light = np.clip((0.65 + 0.35 * shade) - crater * 0.6, 0.2, 1)
    halo = np.exp(-((R - 0.92) / 0.08) ** 2) * 0.5 * (R >= 0.9)
    return img(np.clip(body * 0.92 + halo, 0, 1), np.where(R < 0.92, light, 1.0))


def blade():
    # 끝이 위인 긴 칼날 실루엣: 가운데 밝은 심, 가장자리 흐림
    width = 0.16 * (1 - smooth(0.55, 0.98, Y)) + 0.02
    body = 1 - smooth(width * 0.8, width, np.abs(X + 0.02 * Y))
    body *= (Y > -0.95) * (Y < 0.98)
    hilt = band(Y, -0.72, 0.025, 0.02) * band(X, 0, 0.32, 0.03)
    core = 1 - smooth(0.0, width * 0.5, np.abs(X + 0.02 * Y))
    a = np.clip(body * 0.85 + hilt, 0, 1)
    light = 0.7 + 0.3 * np.clip(core, 0, 1)
    return img(a, light)


def spark():
    star = np.zeros_like(R)
    for t, L in ((0, 0.95), (math.pi / 2, 0.95), (math.pi / 4, 0.45), (-math.pi / 4, 0.45)):
        u = X * math.cos(t) + Y * math.sin(t)
        v = -X * math.sin(t) + Y * math.cos(t)
        width = 0.06 * (1 - np.clip(np.abs(u) / L, 0, 1)) ** 1.5
        star = np.maximum(star, (1 - smooth(width * 0.5, width + 0.005, np.abs(v))) * (np.abs(u) < L))
    a = np.clip(star + np.exp(-(R / 0.12) ** 2), 0, 1)
    return img(a)


def streak():
    # 가로로 긴 띠, 앞쪽(+X)이 진하고 뒤로 가며 사라짐
    thick = 0.1 * (0.4 + 0.6 * smooth(-1, 0.6, X))
    a = (1 - smooth(thick * 0.3, thick, np.abs(Y))) * smooth(-1.0, 0.2, X) * (1 - smooth(0.85, 1.0, X))
    light = 0.8 + 0.2 * (1 - smooth(0, thick * 0.5, np.abs(Y)))
    return img(a * 0.9, light)


def main():
    tex_dir = os.path.join(ASSETS, "textures/item/phantom")
    model_dir = os.path.join(ASSETS, "models/item/phantom")
    os.makedirs(tex_dir, exist_ok=True)
    os.makedirs(model_dir, exist_ok=True)
    for kind in KINDS:
        Image.fromarray(globals()[kind](), "RGBA").save(os.path.join(tex_dir, kind + ".png"))
        tex = "relicblade:item/phantom/" + kind
        face = {"uv": [0, 0, 16, 16], "texture": "#0", "tintindex": 0}
        with open(os.path.join(model_dir, kind + ".json"), "w") as f:
            json.dump({
                "textures": {"0": tex, "particle": tex},
                "elements": [{"from": [0, 0, 8], "to": [16, 16, 8], "shade": False, "light_emission": 15,
                              "faces": {"north": face, "south": face}}],
            }, f, indent=1)
    cases = [{"when": k, "model": {"type": "minecraft:model", "model": "relicblade:item/phantom/" + k,
                                   "tints": [{"type": "minecraft:custom_model_data", "index": 0, "default": 16777215}]}}
             for k in KINDS]
    with open(os.path.join(ASSETS, "items/phantom.json"), "w") as f:
        json.dump({"model": {"type": "minecraft:select", "property": "minecraft:custom_model_data", "index": 0,
                             "cases": cases,
                             "fallback": {"type": "minecraft:model", "model": "relicblade:item/phantom/glow",
                                          "tints": [{"type": "minecraft:custom_model_data", "index": 0,
                                                     "default": 16777215}]}}}, f, indent=1)
    sheet = Image.new("RGBA", (N * len(KINDS), N), (40, 10, 10, 255))
    for i, kind in enumerate(KINDS):
        im = Image.open(os.path.join(tex_dir, kind + ".png"))
        sheet.alpha_composite(im, (N * i, 0))
    os.makedirs(os.path.join(os.path.dirname(__file__), "out"), exist_ok=True)
    sheet.save(os.path.join(os.path.dirname(__file__), "out/phantoms.png"))
    print("phantoms:", ", ".join(KINDS))


if __name__ == "__main__":
    main()
