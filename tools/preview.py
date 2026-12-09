"""게임 밖 미리보기: geo + animation 을 GeckoLib 과 같은 규칙으로 계산해 PNG 로 그린다.

python3 tools/preview.py out.png entity/chainsaw_form idle:0 walk:0.25 ...
(GeckoLib 규칙: 피벗·위치 x 부호 반전, 회전 x·y 부호 반전, Z→Y→X 순서)
"""
import json
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "assets", "chainsawman")
PALETTE = {"head": (230, 200, 170), "body": (90, 120, 200), "right_arm": (220, 80, 80), "right_forearm": (150, 40, 40),
           "left_arm": (80, 200, 90), "left_forearm": (30, 120, 40), "right_leg": (200, 170, 60),
           "right_shin": (130, 100, 20), "left_leg": (60, 190, 200), "left_shin": (20, 110, 130)}


def rot(axis, a):
    c, s = math.cos(a), math.sin(a)
    m = np.eye(4)
    if axis == "x":
        m[1:3, 1:3] = [[c, -s], [s, c]]
    elif axis == "y":
        m[0, 0], m[0, 2], m[2, 0], m[2, 2] = c, s, -s, c
    else:
        m[0:2, 0:2] = [[c, -s], [s, c]]
    return m


def trans(x, y, z):
    m = np.eye(4)
    m[:3, 3] = [x, y, z]
    return m


def lerp_keys(frames, t):
    if isinstance(frames, list):
        return frames
    items = sorted((float(k), v if isinstance(v, list) else v.get("vector", v.get("post"))) for k, v in frames.items())
    if t <= items[0][0]:
        return items[0][1]
    for (t0, v0), (t1, v1) in zip(items, items[1:]):
        if t0 <= t <= t1:
            k = (t - t0) / (t1 - t0) if t1 > t0 else 0
            return [a + (b - a) * k for a, b in zip(v0, v1)]
    return items[-1][1]


def pose(model, anim, t):
    geo = json.load(open(os.path.join(ROOT, "geo", model + ".geo.json")))["minecraft:geometry"][0]
    anims = json.load(open(os.path.join(ROOT, "animations", model + ".animation.json")))["animations"]
    a = anims[anim]["bones"] if anim else {}
    bones = {b["name"]: b for b in geo["bones"]}
    mats = {}

    def world(name):
        if name in mats:
            return mats[name]
        b = bones[name]
        parent = world(b["parent"]) if "parent" in b else np.eye(4)
        px, py, pz = b["pivot"]
        px = -px
        ba = a.get(name, {})
        pos = lerp_keys(ba["position"], t) if "position" in ba else [0, 0, 0]
        r = lerp_keys(ba["rotation"], t) if "rotation" in ba else [0, 0, 0]
        sc = lerp_keys(ba["scale"], t) if "scale" in ba else [1, 1, 1]
        m = parent @ trans(-pos[0], pos[1], pos[2]) @ trans(px, py, pz)
        m = m @ rot("z", math.radians(r[2])) @ rot("y", math.radians(-r[1])) @ rot("x", math.radians(-r[0]))
        m = m @ np.diag([sc[0], sc[1], sc[2], 1]) @ trans(-px, -py, -pz)
        mats[name] = m
        return m

    quads = []
    for name, b in bones.items():
        m = world(name)
        color = PALETTE.get(name, (170, 170, 170))
        for c in b.get("cubes", []):
            (ox, oy, oz), (sx, sy, sz) = c["origin"], c["size"]
            x0, x1 = -(ox + sx), -ox
            corners = np.array([[x, y, z, 1] for x in (x0, x1) for y in (oy, oy + sy) for z in (oz, oz + sz)]).T
            w = (m @ corners)[:3].T
            faces = [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)]
            for f in faces:
                quads.append((w[list(f)], color))
    return quads


def draw(quads, size=260, yaw=200, pitch=-12, label=""):
    img = Image.new("RGB", (size, size), (245, 245, 245))
    d = ImageDraw.Draw(img)
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
    light = np.array([0.4, 0.8, -0.45])
    light /= np.linalg.norm(light)
    out = []
    for q, color in quads:
        v = q.copy()
        x = v[:, 0] * cy - v[:, 2] * sy
        z = v[:, 0] * sy + v[:, 2] * cy
        y = v[:, 1] * cp - z * sp
        z2 = v[:, 1] * sp + z * cp
        n = np.cross(q[1] - q[0], q[2] - q[0])
        nn = np.linalg.norm(n)
        k = 0.55 + 0.45 * abs(np.dot(n / nn, light)) if nn > 0 else 0.6
        out.append((z2.mean(), list(zip(size / 2 + x * 5.2, size * 0.82 - y * 5.2)), tuple(int(c * k) for c in color)))
    for _, pts, col in sorted(out, key=lambda o: -o[0]):
        d.polygon(pts, fill=col, outline=(40, 40, 40))
    d.text((6, 6), label, fill=(0, 0, 0))
    return img


if __name__ == "__main__":
    out, model, *shots = sys.argv[1:]
    tiles = []
    for shot in shots:
        anim, _, t = shot.partition(":")
        yaw = 200
        if "@" in t:
            t, yaw = t.split("@")
        tiles.append(draw(pose(model, anim or None, float(t or 0)), yaw=float(yaw), label=f"{anim} {t}"))
    cols = min(5, len(tiles))
    rows = (len(tiles) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * 260, rows * 260), (255, 255, 255))
    for i, tile in enumerate(tiles):
        sheet.paste(tile, ((i % cols) * 260, (i // cols) * 260))
    sheet.save(out)
